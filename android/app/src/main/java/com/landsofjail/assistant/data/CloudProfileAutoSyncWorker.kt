package com.landsofjail.assistant.data

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.BackoffPolicy
import androidx.work.Data
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Account-pinned background sync. It reads a durable local snapshot and never
 * adopts unclaimed profiles or overwrites local data.
 */
/**
 * Do not turn process/runtime failures into an ordinary WorkManager result.
 * Cancellation is handled separately by the worker so coroutine cancellation propagates.
 */
internal fun rethrowFatalCloudSyncFailure(error: Throwable) {
    when (error) {
        is VirtualMachineError, is ThreadDeath, is LinkageError -> throw error
    }
}

internal fun isCloudSyncConflict(error: Throwable): Boolean {
    // Keep conflict classification consistent for retry policy and persisted UI state.
    return generateSequence(error) { it.cause }.take(8).any { failure ->
        val message = failure.message.orEmpty()
        message.contains("conflit", ignoreCase = true) ||
            message.contains("conflict", ignoreCase = true) ||
            message.contains("concurrent", ignoreCase = true) ||
            message.contains("compte a changé", ignoreCase = true) ||
            message.contains("account changed", ignoreCase = true)
    }
}

internal fun shouldSyncCloudProfile(status: CloudProfileSyncStatusStore.Status?): Boolean =
    status == null || status.state == CloudProfileSyncStatusStore.State.QUEUED

/**
 * A prepared payload may be sent only while both its durable local contents and
 * the exact SYNCING claim still match. Call this while holding BackupStorageCoordinator's
 * exclusive lock so a local profile commit cannot slip between validation and PATCH.
 */
internal fun isClaimedCloudUploadCurrent(
    preparedPayload: String,
    currentPayload: String?,
    status: CloudProfileSyncStatusStore.Status?,
    claimedAtMs: Long
): Boolean = currentPayload == preparedPayload &&
    status != null &&
    status.state == CloudProfileSyncStatusStore.State.SYNCING &&
    status.updatedAtMs == claimedAtMs

internal fun isRetryableCloudSyncFailure(error: Throwable): Boolean {
    // Inspect wrapped causes too: repositories and HTTP clients may wrap the original
    // network or compare-and-swap failure in another exception.
    val failures = generateSequence(error) { it.cause }.take(8).toList()
    val messages = failures.map { it.message.orEmpty() }
    // A revision/account conflict is terminal even when wrapped in IOException:
    // retrying it cannot make the stale snapshot safe to write.
    if (isCloudSyncConflict(error)) return false

    val knownNetworkFailure = failures.any {
        it is java.net.SocketTimeoutException ||
            it is java.net.UnknownHostException ||
            it is java.net.ConnectException ||
            it is java.net.SocketException
    }
    val transientNetworkMessage = messages.any { message ->
        Regex("HTTP (?:408|425|429|5[0-9]{2})", RegexOption.IGNORE_CASE).containsMatchIn(message) ||
            listOf("timeout", "timed out", "unable to resolve host", "failed to connect",
                "connection reset", "network unavailable", "temporary failure")
                .any { message.contains(it, ignoreCase = true) }
    }
    // IOException alone is not proof of a transient network failure: local file,
    // serialization and permission errors must not enter an endless WorkManager retry.
    return knownNetworkFailure || transientNetworkMessage
}

internal enum class CloudSyncSessionStatus {
    VALID,
    ACCOUNT_CHANGED,
    EXPIRED
}

internal fun cloudSyncSessionStatus(
    expectedUserId: String,
    currentUserId: String?,
    accessTokenValid: Boolean
): CloudSyncSessionStatus = when {
    currentUserId != expectedUserId -> CloudSyncSessionStatus.ACCOUNT_CHANGED
    accessTokenValid -> CloudSyncSessionStatus.VALID
    else -> CloudSyncSessionStatus.EXPIRED
}

private data class CloudProfileUploadSnapshot(
    val profileId: String,
    val profileName: String,
    val stateJson: String,
    val observedStatusUpdatedAtMs: Long?
)

class CloudProfileAutoSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    private suspend fun validateOrRefreshSession(
        auth: SupabaseAuthRepository,
        expectedUserId: String
    ): CloudSyncSessionStatus {
        var current = auth.currentSession()
        var status = cloudSyncSessionStatus(
            expectedUserId,
            current?.user_id,
            current?.let {
                isSupabaseAccessTokenValid(it.access_token, System.currentTimeMillis())
            } == true
        )
        if (status != CloudSyncSessionStatus.EXPIRED) return status

        // An expired access token must be refreshed before even reading player profiles.
        // If the network is down, a still-valid old token can be used; otherwise retry later.
        auth.refreshSession()
        current = auth.currentSession()
        status = cloudSyncSessionStatus(
            expectedUserId,
            current?.user_id,
            current?.let {
                isSupabaseAccessTokenValid(it.access_token, System.currentTimeMillis())
            } == true
        )
        return status
    }

    override suspend fun doWork(): Result {
        val expectedUserId = inputData.getString(KEY_ACCOUNT_ID)
            ?.takeIf(::isValidSupabaseUserId) ?: return Result.failure()
        val auth = SupabaseAuthRepository(applicationContext)
        try {
            when (validateOrRefreshSession(auth, expectedUserId)) {
                CloudSyncSessionStatus.ACCOUNT_CHANGED -> return Result.success()
                CloudSyncSessionStatus.EXPIRED -> return Result.retry()
                CloudSyncSessionStatus.VALID -> Unit
            }
        } catch (error: Throwable) {
            if (error is kotlinx.coroutines.CancellationException) throw error
            rethrowFatalCloudSyncFailure(error)
            return if (isRetryableCloudSyncFailure(error)) Result.retry() else Result.failure()
        }

        val prefs = applicationContext.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val ownership = ProfileOwnershipStore(prefs)
        val codec = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        val statusStore = CloudProfileSyncStatusStore(
            applicationContext.getSharedPreferences(
                CloudProfileSyncStatusStore.PREFERENCES_NAME,
                Context.MODE_PRIVATE
            )
        )

        return try {
            val snapshot = withContext(Dispatchers.IO) {
                BackupStorageCoordinator.withExclusive {
                    val profiles = codec.decodeFromString<List<com.landsofjail.assistant.model.SavedPlayerProfile>>(
                        prefs.getString("player_profiles_v1", "[]") ?: "[]"
                    )
                    require(profiles.size <= 100) { "Trop de profils pour la synchronisation automatique." }
                    require(profiles.map { it.id }.distinct().size == profiles.size) {
                        "Identifiants de profils dupliqués : synchronisation automatique bloquée."
                    }
                    // WorkManager is the sole sender for account-owned profiles, including
                    // the active profile. Keep the durable outbox semantics: a missing
                    // status is a first-sync candidate; only QUEUED profiles are pending.
                    // SYNCED profiles must not be uploaded again on unrelated edits.
                    profiles
                        // Legacy and guest profiles are intentionally left untouched.
                        .filter { ownership.canSync(it.id, expectedUserId) }
                        .mapNotNull { profile ->
                            // A previous process may have died after claiming this profile.
                            // Recover abandoned SYNCING state here, so login-triggered work
                            // can resume without requiring the backup screen to be opened.
                            val staleBeforeMs = System.currentTimeMillis() - STALE_SYNC_TIMEOUT_MS
                            statusStore.requeueStaleSyncing(profile.id, expectedUserId, staleBeforeMs)
                            val observedStatus = statusStore.read(profile.id, expectedUserId)
                            if (!shouldSyncCloudProfile(observedStatus)) return@mapNotNull null
                            require(profile.id.matches(Regex("[A-Za-z0-9_-]{8,80}")))
                            val progression = runBlocking(Dispatchers.IO) {
                                ProgressionProfileMigration.loadForBackup(applicationContext, profile.id)
                            }
                            require(progression.profileId == profile.id)
                            val cloudSafe = profile.copy(
                                analyses = profile.analyses.map { it.copy(imageUriString = "") }
                            )
                            require(CloudProfilePayloadValidator.validate(cloudSafe) == null) {
                                "Le profil « ${profile.name} » contient des données cloud invalides."
                            }
                            require(CloudProfilePayloadValidator.validateProgression(progression) == null) {
                                "La progression du profil « ${profile.name} » est invalide."
                            }
                            val state = codec.encodeToString(
                                CloudGameAccountProfilePayload(
                                    playerProfile = cloudSafe,
                                    progressionProfile = progression
                                )
                            )
                            require(state.toByteArray(Charsets.UTF_8).size <= 750_000) {
                                "Le profil « ${profile.name} » dépasse la limite cloud."
                            }
                            CloudProfileUploadSnapshot(
                                cloudSafe.id,
                                cloudSafe.name.trim(),
                                state,
                                observedStatus?.updatedAtMs
                            )
                        }
                }
            }

            for (upload in snapshot) {
                val profileId = upload.profileId
                val profileName = upload.profileName
                val stateJson = upload.stateJson
                when (validateOrRefreshSession(auth, expectedUserId)) {
                    CloudSyncSessionStatus.ACCOUNT_CHANGED -> return Result.success()
                    CloudSyncSessionStatus.EXPIRED -> return Result.retry()
                    CloudSyncSessionStatus.VALID -> Unit
                }
                // Carry forward the last cloud revision acknowledged by this device.
                // A missing baseline is safe only for a first upload to an empty cloud slot.
                val expectedRemoteUpdatedAt = statusStore.read(profileId, expectedUserId)?.remoteRevision
                // Claim only the exact status observed alongside the snapshot. A newer
                // QUEUED edit means this payload is stale and must not reach the server.
                val syncClaimedAt = statusStore.claimQueuedIfUnchanged(
                    profileId,
                    expectedUserId,
                    upload.observedStatusUpdatedAtMs
                ) ?: continue
                // Serialize the final ownership check and remote write with ZIP restore.
                // Restore clears ownership under this same lock. Holding it through the
                // request closes the window where a prepared snapshot could be uploaded
                // after the profile has been imported and detached from this account.
                val sync = withContext(Dispatchers.IO) {
                    BackupStorageCoordinator.withExclusive {
                        if (!ownership.canSync(profileId, expectedUserId)) {
                            null
                        } else {
                            // Rebuild the exact cloud envelope from durable storage while
                            // holding the same lock as local autosaves/restores. If an edit
                            // committed after the worker's first snapshot, abandon this
                            // stale payload and let the queued follow-up upload it instead.
                            val durableProfiles = codec.decodeFromString<List<com.landsofjail.assistant.model.SavedPlayerProfile>>(
                                prefs.getString("player_profiles_v1", "[]") ?: "[]"
                            )
                            val durableProfile = durableProfiles.singleOrNull { it.id == profileId }
                            val currentPayload = durableProfile?.let { currentProfile ->
                                val currentProgression = runBlocking(Dispatchers.IO) {
                                    ProgressionProfileMigration.loadForBackup(applicationContext, profileId)
                                }
                                require(currentProgression.profileId == profileId)
                                val cloudSafeCurrent = currentProfile.copy(
                                    analyses = currentProfile.analyses.map { it.copy(imageUriString = "") }
                                )
                                codec.encodeToString(
                                    CloudGameAccountProfilePayload(
                                        playerProfile = cloudSafeCurrent,
                                        progressionProfile = currentProgression
                                    )
                                )
                            }
                            val currentClaim = statusStore.read(profileId, expectedUserId)
                            if (!isClaimedCloudUploadCurrent(
                                    preparedPayload = stateJson,
                                    currentPayload = currentPayload,
                                    status = currentClaim,
                                    claimedAtMs = syncClaimedAt
                                )
                            ) {
                                // If the local commit won the race before its QUEUED
                                // marker was persisted, release only our own claim. Never
                                // overwrite a newer claim/queued edit from another run.
                                if (currentClaim?.state == CloudProfileSyncStatusStore.State.SYNCING &&
                                    currentClaim.updatedAtMs == syncClaimedAt
                                ) {
                                    statusStore.writeIfClaimUnchanged(
                                        profileId,
                                        expectedUserId,
                                        syncClaimedAt,
                                        CloudProfileSyncStatusStore.State.QUEUED,
                                        "Snapshot local modifié avant l'envoi ; nouvelle synchronisation requise."
                                    )
                                }
                                null
                            } else {
                                // The local snapshot and claim are now proven current;
                                // keep the shared storage lock through the compare-and-swap.
                                runBlocking {
                                    auth.syncGameAccountProfile(
                                        profileId = profileId,
                                        profileName = profileName,
                                        stateJson = stateJson,
                                        expectedUserId = expectedUserId,
                                        expectedRemoteUpdatedAt = expectedRemoteUpdatedAt
                                    )
                                }
                            }
                        }
                    }
                } ?: continue
                val syncError = sync.exceptionOrNull()
                if (syncError != null) {
                    val state = if (isCloudSyncConflict(syncError)) {
                        CloudProfileSyncStatusStore.State.CONFLICT
                    } else if (isRetryableCloudSyncFailure(syncError)) {
                        CloudProfileSyncStatusStore.State.QUEUED
                    } else {
                        CloudProfileSyncStatusStore.State.ERROR
                    }
                    // Preserve the original network/conflict error if status persistence also fails.
                    statusStore.writeIfClaimUnchanged(
                        profileId, expectedUserId, syncClaimedAt, state,
                        syncError.message.orEmpty().take(240)
                    )
                    throw syncError
                }
                // Persist the exact remote revision committed by this upload. Future
                // writes must compare against it rather than adopting an unseen revision.
                val committedRevision = sync.getOrThrow()
                if (!statusStore.writeSyncedIfClaimUnchanged(
                    profileId, expectedUserId,
                    claimedAtMs = syncClaimedAt,
                    remoteRevision = committedRevision
                )) {
                    // A newer local edit has already queued another run. Do not
                    // overwrite its QUEUED marker with this older upload's success.
                    return Result.success()
                }
            }
            Result.success()
        } catch (error: Throwable) {
            if (error is kotlinx.coroutines.CancellationException) throw error
            rethrowFatalCloudSyncFailure(error)
            if (isRetryableCloudSyncFailure(error)) Result.retry() else Result.failure()
        }
    }

    companion object {
        const val KEY_ACCOUNT_ID = "expected_account_id"
        private const val UNIQUE_PREFIX = "cloud-profile-auto-sync:"
        private const val STALE_SYNC_TIMEOUT_MS = 15L * 60L * 1000L

        /** Enqueue only an account ID; never persist access/refresh tokens in WorkManager input. */
        fun enqueue(context: Context, accountId: String): Boolean {
            if (!isValidSupabaseUserId(accountId)) return false
            val request = OneTimeWorkRequestBuilder<CloudProfileAutoSyncWorker>()
                .setInputData(Data.Builder().putString(KEY_ACCOUNT_ID, accountId).build())
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .build()
                )
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()
            return try {
                WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
                    UNIQUE_PREFIX + accountId,
                    // Preserve a follow-up run when another enqueue arrives during an active sync.
                    // KEEP could silently discard that newer durable snapshot request.
                    ExistingWorkPolicy.APPEND_OR_REPLACE,
                    request
                )
                true
            } catch (error: Exception) {
                // A failed enqueue must not crash a Compose effect or erase the durable
                // QUEUED marker. The stale-QUEUED recovery path will retry scheduling.
                false
            }
        }
    }
}

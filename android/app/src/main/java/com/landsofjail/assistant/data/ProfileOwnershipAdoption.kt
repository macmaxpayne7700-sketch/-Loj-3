package com.landsofjail.assistant.data

import android.content.Context
import android.net.Uri
import com.landsofjail.assistant.model.SavedPlayerProfile
import com.landsofjail.assistant.data.CloudProfileAutoSyncWorker
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json

/**
 * The only supported path for converting a local legacy/guest profile into an
 * account-owned profile. All mutable facts are re-read under the backup lock.
 */
object ProfileOwnershipAdoption {
    private const val PREFS = "loj_assistant"
    private const val PROFILES_KEY = "player_profiles_v1"

    private val profileJson = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    /**
     * [currentUserId] is deliberately invoked inside the exclusive section so a
     * session switch while the document picker is open cannot adopt for a stale user.
     * The caller must pass true only from an explicit confirmation action.
     */
    fun adoptAfterVerifiedBackup(
        context: Context,
        profileId: String,
        backupUri: Uri,
        approvedArchiveSha256: String,
        approvedProfileFingerprint: String,
        explicitlyConfirmed: Boolean,
        currentUserId: () -> String?
    ): AdoptionResult = BackupStorageCoordinator.withExclusive {
        if (!explicitlyConfirmed) {
            return@withExclusive AdoptionResult.Blocked(AdoptionBlock.CONFIRMATION_REQUIRED)
        }
        val userId = runCatching { currentUserId() }.getOrElse { error ->
            rethrowFatalOwnershipFailure(error)
            null
        } ?: return@withExclusive AdoptionResult.Blocked(AdoptionBlock.SESSION_UNAVAILABLE)
        val app = context.applicationContext
        if (!PlayerProfileBackupArchive.verifyExportedArchive(
                app, backupUri, approvedArchiveSha256
            )
        ) {
            return@withExclusive AdoptionResult.Blocked(AdoptionBlock.BACKUP_NOT_VERIFIED)
        }

        val preferences = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val profiles = runCatching {
            val raw = preferences.getString(PROFILES_KEY, "[]") ?: "[]"
            profileJson.decodeFromString<List<SavedPlayerProfile>>(raw)
        }.getOrElse { error ->
            rethrowFatalOwnershipFailure(error)
            null
        } ?: return@withExclusive AdoptionResult.Blocked(AdoptionBlock.INVALID_PROFILE)
        val profile = profiles.singleOrNull { it.id == profileId }
            ?: return@withExclusive AdoptionResult.Blocked(AdoptionBlock.PROFILE_NOT_FOUND)

        val currentFingerprint = PlayerProfileBackupArchive.fingerprintProfile(profile)
        val ownershipStore = ProfileOwnershipStore(preferences)
        val currentRegistry = ownershipStore.read()
        val decision = currentRegistry.adoptLegacyProfile(
            profileId = profileId,
            targetUserId = userId,
            currentSnapshotFingerprint = currentFingerprint,
            approvedSnapshotFingerprint = approvedProfileFingerprint,
            backupVerified = true,
            explicitlyConfirmed = true
        )
        if (decision !is AdoptionResult.Accepted || decision.alreadyOwned) {
            return@withExclusive decision
        }

        // Revalidate both mutable inputs immediately before the durable ownership write.
        // The session or local profile may have changed while the archive was verified.
        val latestUserId = runCatching { currentUserId() }.getOrElse { error ->
            rethrowFatalOwnershipFailure(error)
            null
        } ?: return@withExclusive AdoptionResult.Blocked(AdoptionBlock.SESSION_UNAVAILABLE)
        if (!latestUserId.equals(userId, ignoreCase = true)) {
            return@withExclusive AdoptionResult.Blocked(AdoptionBlock.SESSION_MISMATCH)
        }
        val latestProfiles = runCatching {
            val raw = preferences.getString(PROFILES_KEY, "[]") ?: "[]"
            profileJson.decodeFromString<List<SavedPlayerProfile>>(raw)
        }.getOrElse { error ->
            rethrowFatalOwnershipFailure(error)
            null
        } ?: return@withExclusive AdoptionResult.Blocked(AdoptionBlock.INVALID_PROFILE)
        val latestProfile = latestProfiles.singleOrNull { it.id == profileId }
            ?: return@withExclusive AdoptionResult.Blocked(AdoptionBlock.PROFILE_NOT_FOUND)
        if (PlayerProfileBackupArchive.fingerprintProfile(latestProfile) != approvedProfileFingerprint) {
            return@withExclusive AdoptionResult.Blocked(AdoptionBlock.SNAPSHOT_CHANGED)
        }

        // The profile payload is deliberately not rewritten here; only its ownership
        // marker changes. A failed durable commit leaves the old marker authoritative.
        val committed = runCatching {
            ownershipStore.writeTo(preferences.edit(), decision.registry).commit()
        }.getOrElse { error ->
            rethrowFatalOwnershipFailure(error)
            false
        }
        if (!committed) {
            AdoptionResult.Blocked(AdoptionBlock.STORAGE_WRITE_FAILED)
        } else {
            // Persist QUEUED before enqueueing. This closes the crash window between the
            // ownership commit and WorkManager accepting the request: the stale-queued
            // recovery path can later schedule the account-pinned worker.
            val statusStore = CloudProfileSyncStatusStore(
                app.getSharedPreferences(
                    CloudProfileSyncStatusStore.PREFERENCES_NAME,
                    Context.MODE_PRIVATE
                )
            )
            val queued = runCatching {
                statusStore.write(
                    profileId,
                    userId,
                    CloudProfileSyncStatusStore.State.QUEUED,
                    "Profil adopté ; synchronisation en attente."
                )
            }.getOrElse { error ->
                rethrowFatalOwnershipFailure(error)
                false
            }

            // Never enqueue if QUEUED could not be persisted. Otherwise an older SYNCED
            // marker for this same profile/account could make the worker skip the newly
            // adopted snapshot. A later normal enqueue/recovery can retry after storage works.
            val enqueued = if (queued) {
                runCatching { CloudProfileAutoSyncWorker.enqueue(app, userId) }
                    .getOrElse { error ->
                        rethrowFatalOwnershipFailure(error)
                        false
                    }
            } else {
                false
            }
            if (!queued || !enqueued) {
                // Ownership remains committed; failing closed is safer than uploading
                // against an unconfirmed or stale account-scoped sync status.
            }
            decision
        }
    }
}

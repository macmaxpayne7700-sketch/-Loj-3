package com.landsofjail.assistant.data

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

/**
 * Resumes an explicit decision for a committed multi-profile cloud restore.
 *
 * The profile list, Coach progress, migration flags, ownership registry and batch
 * marker are changed in one profile-preferences commit. Cloud sync statuses are in
 * another preferences file, so the journal is retained until every status is verified.
 */
internal class CloudProfileBatchRestoreRecoveryCoordinator(
    context: Context,
    private val profilePreferences: SharedPreferences,
    private val syncStatusPreferences: SharedPreferences,
    private val clock: () -> Long = System::currentTimeMillis
) {
    private val appContext = context.applicationContext

    fun restoreLocalCopy(operationId: String, accountId: String): Boolean =
        BackupStorageCoordinator.withExclusive {
            BackupStorageCoordinator.invalidatePendingAutosaves()
            val store = CloudProfileBatchRestoreRecoveryStore(appContext)
            var snapshot = store.read(operationId, accountId) ?: return@withExclusive false
            if (snapshot.state == CloudProfileBatchRestoreRecoveryStore.State.RESOLUTION_APPLIED) {
                return@withExclusive store.resolve(operationId, accountId)
            }
            if (snapshot.state == CloudProfileBatchRestoreRecoveryStore.State.PREPARED) {
                val marker = readMarker(operationId) ?: run {
                    return@withExclusive store.discardPreparedIfMarkerAbsent(
                        operationId, accountId, null
                    )
                }
                snapshot = store.reconcileCommitted(operationId, accountId, marker)
                    ?: return@withExclusive false
            }
            if (snapshot.state != CloudProfileBatchRestoreRecoveryStore.State.COMMITTED) {
                return@withExclusive false
            }
            if (!applyLocalRollback(snapshot)) return@withExclusive false
            if (!restoreSyncStatuses(snapshot)) return@withExclusive false
            if (readMarker(operationId) != null && !removeMarker(operationId)) {
                return@withExclusive false
            }
            if (store.markResolutionApplied(operationId, accountId) == null) {
                return@withExclusive false
            }
            store.resolve(operationId, accountId)
        }

    fun keepCloudCopy(operationId: String, accountId: String): Boolean =
        BackupStorageCoordinator.withExclusive {
            BackupStorageCoordinator.invalidatePendingAutosaves()
            val store = CloudProfileBatchRestoreRecoveryStore(appContext)
            var snapshot = store.read(operationId, accountId) ?: return@withExclusive false
            if (snapshot.state == CloudProfileBatchRestoreRecoveryStore.State.RESOLUTION_APPLIED) {
                return@withExclusive store.resolve(operationId, accountId)
            }
            if (snapshot.state == CloudProfileBatchRestoreRecoveryStore.State.PREPARED) {
                val marker = readMarker(operationId) ?: run {
                    return@withExclusive store.discardPreparedIfMarkerAbsent(
                        operationId, accountId, null
                    )
                }
                snapshot = store.reconcileCommitted(operationId, accountId, marker)
                    ?: return@withExclusive false
            }
            if (snapshot.state != CloudProfileBatchRestoreRecoveryStore.State.COMMITTED) {
                return@withExclusive false
            }
            if (!verifyCloudProfilesAndOwnership(snapshot)) return@withExclusive false
            if (!writeCloudSyncStatuses(snapshot)) return@withExclusive false
            if (readMarker(operationId) != null && !removeMarker(operationId)) {
                return@withExclusive false
            }
            if (store.markResolutionApplied(operationId, accountId) == null) {
                return@withExclusive false
            }
            store.resolve(operationId, accountId)
        }

    private fun applyLocalRollback(
        snapshot: CloudProfileBatchRestoreRecoveryStore.Snapshot
    ): Boolean = runCatching {
        val currentRaw = profilePreferences.getString(PROFILES_KEY, "[]") ?: "[]"
        val current = JSONArray(currentRaw)
        val targetIds = snapshot.entries.map { it.profileId }.toSet()
        val merged = JSONArray()
        for (index in 0 until current.length()) {
            val item = current.getJSONObject(index)
            val id = item.getString("id")
            if (id !in targetIds) merged.put(item)
        }
        // Batch restore currently adds only missing profiles, so previousProfileJson
        // is normally null. Supporting a captured prior row keeps rollback exact if
        // the planner later permits replacement, while preserving all non-target rows.
        snapshot.entries.forEach { entry ->
            entry.previousProfileJson?.let { merged.put(JSONObject(it)) }
        }
        require(merged.length() <= MAX_PROFILES)
        require((0 until merged.length()).map { merged.getJSONObject(it).getString("id") }
            .distinct().size == merged.length())

        val ownershipStore = ProfileOwnershipStore(profilePreferences)
        val currentOwnership = ownershipStore.read()
        require(!currentOwnership.corrupt)
        var mergedOwnership = currentOwnership
        snapshot.entries.forEach { entry ->
            mergedOwnership = if (entry.previousOwnershipMarker == null) {
                mergedOwnership.copy(markers = mergedOwnership.markers - entry.profileId)
            } else {
                val marker = entry.previousOwnershipMarker
                val candidate = ProfileOwnershipRegistry(mapOf(entry.profileId to marker))
                require(candidate.ownerOf(entry.profileId, hasLocalData = false) != PlayerProfileOwnership.Invalid)
                mergedOwnership.copy(markers = mergedOwnership.markers + (entry.profileId to marker))
            }
        }

        val editor = profilePreferences.edit().putString(PROFILES_KEY, merged.toString())
        snapshot.entries.forEach { entry ->
            val progressionKey = "progression_profile_${entry.profileId}"
            if (entry.previousProgressionJson == null) editor.remove(progressionKey)
            else editor.putString(progressionKey, entry.previousProgressionJson)
            val migrationKey = "progression_profile_migrated_${entry.profileId}"
            when (entry.previousProgressionMigrationFlag) {
                null -> editor.remove(migrationKey)
                true -> editor.putBoolean(migrationKey, true)
                false -> editor.putBoolean(migrationKey, false)
            }
        }
        ownershipStore.writeTo(editor, mergedOwnership)
        editor.remove(markerKey(snapshot.operationId))
        if (!editor.commit()) return false

        val committed = JSONArray(profilePreferences.getString(PROFILES_KEY, "[]") ?: "[]")
        val committedIds = (0 until committed.length()).map { committed.getJSONObject(it).getString("id") }
        val expectedIds = (0 until merged.length()).map { merged.getJSONObject(it).getString("id") }
        if (committedIds != expectedIds) return false
        snapshot.entries.all { entry ->
            val progressionKey = "progression_profile_${entry.profileId}"
            val progressionMatches = if (entry.previousProgressionJson == null) {
                !profilePreferences.contains(progressionKey)
            } else profilePreferences.getString(progressionKey, null) == entry.previousProgressionJson
            val migrationKey = "progression_profile_migrated_${entry.profileId}"
            val migrationMatches = when (entry.previousProgressionMigrationFlag) {
                null -> !profilePreferences.contains(migrationKey)
                else -> profilePreferences.contains(migrationKey) &&
                    profilePreferences.getBoolean(migrationKey, !entry.previousProgressionMigrationFlag) ==
                    entry.previousProgressionMigrationFlag
            }
            progressionMatches && migrationMatches
        } && !ProfileOwnershipStore(profilePreferences).read().corrupt &&
            ProfileOwnershipStore(profilePreferences).read().markers == mergedOwnership.markers &&
            profilePreferences.getString(markerKey(snapshot.operationId), null) == null
    }.getOrElse { error ->
        rethrowFatalOwnershipFailure(error)
        false
    }

    private fun verifyCloudProfilesAndOwnership(
        snapshot: CloudProfileBatchRestoreRecoveryStore.Snapshot
    ): Boolean = runCatching {
        val raw = profilePreferences.getString(PROFILES_KEY, "[]") ?: "[]"
        val profiles = JSONArray(raw)
        val byId = (0 until profiles.length()).associate { index ->
            val profile = profiles.getJSONObject(index)
            profile.getString("id") to profile
        }
        if (byId.size != profiles.length()) return false
        val ownership = ProfileOwnershipStore(profilePreferences).read()
        if (ownership.corrupt) return false
        snapshot.entries.all { entry ->
            val profile = byId[entry.profileId] ?: return@all false
            // Compare stable identity and cloud payload content, ignoring JSON key order.
            canonicalJson(profile) == canonicalJson(JSONObject(entry.cloudProfileJson)) &&
                (ownership.ownerOf(entry.profileId) as? PlayerProfileOwnership.Account)
                    ?.userId?.equals(entry.cloudOwnerUserId, ignoreCase = true) == true
        }
    }.getOrElse { error ->
        rethrowFatalOwnershipFailure(error)
        false
    }

    private fun canonicalJson(value: Any?): String = when (value) {
        is JSONObject -> value.keys().asSequence().toList().sorted().joinToString(
            prefix = "{", postfix = "}"
        ) { key -> JSONObject.quote(key) + ":" + canonicalJson(value.get(key)) }
        is JSONArray -> (0 until value.length()).joinToString(prefix = "[", postfix = "]") {
            canonicalJson(value.get(it))
        }
        null, JSONObject.NULL -> "null"
        is String -> JSONObject.quote(value)
        is Number, is Boolean -> value.toString()
        else -> JSONObject.quote(value.toString())
    }

    private fun writeCloudSyncStatuses(
        snapshot: CloudProfileBatchRestoreRecoveryStore.Snapshot
    ): Boolean {
        val statusStore = CloudProfileSyncStatusStore(syncStatusPreferences)
        return snapshot.entries.all { entry ->
            statusStore.writeExact(
                CloudProfileSyncStatusStore.Status(
                    profileId = entry.profileId,
                    accountId = snapshot.accountId,
                    state = CloudProfileSyncStatusStore.State.SYNCED,
                    updatedAtMs = clock().coerceAtLeast(0L),
                    remoteRevision = entry.cloudRevision
                )
            ) && verifySyncedStatus(statusStore, entry, snapshot.accountId)
        }
    }

    private fun restoreSyncStatuses(
        snapshot: CloudProfileBatchRestoreRecoveryStore.Snapshot
    ): Boolean {
        val statusStore = CloudProfileSyncStatusStore(syncStatusPreferences)
        return snapshot.entries.all { entry ->
            statusStore.restoreCapturedRaw(
                entry.profileId,
                snapshot.accountId,
                entry.previousScopedSyncStatusRaw,
                entry.previousLegacySyncStatusRaw
            ) && verifyRestoredStatus(entry, snapshot.accountId)
        }
    }

    private fun verifySyncedStatus(
        store: CloudProfileSyncStatusStore,
        entry: CloudProfileBatchRestoreRecoveryStore.Entry,
        accountId: String
    ): Boolean {
        val status = store.readScopedWithoutMigration(entry.profileId, accountId) ?: return false
        return status.accountId == accountId &&
            status.state == CloudProfileSyncStatusStore.State.SYNCED &&
            status.remoteRevision == entry.cloudRevision
    }

    private fun verifyRestoredStatus(
        entry: CloudProfileBatchRestoreRecoveryStore.Entry,
        accountId: String
    ): Boolean {
        val scopedKey = "profile:${entry.profileId}:account:$accountId"
        val legacyKey = "profile:${entry.profileId}"
        return rawPreferenceEquals(syncStatusPreferences, scopedKey, entry.previousScopedSyncStatusRaw) &&
            rawPreferenceEquals(syncStatusPreferences, legacyKey, entry.previousLegacySyncStatusRaw)
    }

    private fun rawPreferenceEquals(preferences: SharedPreferences, key: String, expected: String?): Boolean =
        try {
            preferences.contains(key) == (expected != null) &&
                (expected == null || preferences.getString(key, null) == expected)
        } catch (_: ClassCastException) {
            false
        }

    private fun readMarker(operationId: String): String? {
        val key = markerKey(operationId)
        if (!profilePreferences.contains(key)) return null
        return try {
            profilePreferences.getString(key, null) ?: INVALID_MARKER
        } catch (_: ClassCastException) {
            INVALID_MARKER
        }
    }

    private fun removeMarker(operationId: String): Boolean =
        profilePreferences.edit().remove(markerKey(operationId)).commit() &&
            !profilePreferences.contains(markerKey(operationId))

    private fun markerKey(operationId: String) = "cloud_profile_batch_restore_operation_$operationId"

    private companion object {
        const val PROFILES_KEY = "player_profiles_v1"
        const val MAX_PROFILES = 100
        const val INVALID_MARKER = "\u0000invalid-batch-marker"
    }
}

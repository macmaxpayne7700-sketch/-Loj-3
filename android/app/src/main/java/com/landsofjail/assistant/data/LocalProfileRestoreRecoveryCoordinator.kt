package com.landsofjail.assistant.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import com.landsofjail.assistant.model.SavedPlayerProfile
import org.json.JSONObject

/**
 * Applies the user's explicit "restore local copy" decision for one committed
 * cloud-restore journal. Every operation is repeatable until the journal is resolved.
 *
 * The profile/Coach/ownership/preferences are committed together in the profile
 * preferences file. Cloud sync status lives in a separate file and is restored
 * afterwards; the journal remains durable across that boundary.
 */
internal class LocalProfileRestoreRecoveryCoordinator(
    context: Context,
    private val profilePreferences: SharedPreferences,
    private val syncStatusPreferences: SharedPreferences,
    private val json: Json,
    private val restoreCapturedSyncStatusForTest: ((String, String, String?, String?) -> Boolean)? = null
) {
    private val appContext = context.applicationContext

    fun restoreLocalCopy(profileId: String, accountId: String): Boolean =
        BackupStorageCoordinator.withExclusive {
            BackupStorageCoordinator.invalidatePendingAutosaves()
            val recoveryStore = LocalProfileRestoreRecoveryStore(appContext)
            var snapshot = recoveryStore.read(profileId, accountId) ?: return@withExclusive false
            if (snapshot.state == LocalProfileRestoreRecoveryStore.State.RESOLUTION_APPLIED) {
                return@withExclusive recoveryStore.resolve(profileId, accountId, snapshot.operationId)
            }
            if (snapshot.state == LocalProfileRestoreRecoveryStore.State.PREPARED) {
                val marker = try {
                    profilePreferences.getString(
                        recoveryStore.operationMarkerPreferenceKey(profileId), null
                    )
                } catch (_: ClassCastException) {
                    return@withExclusive false
                }
                snapshot = recoveryStore.reconcileCommitted(
                    profileId, accountId, snapshot.operationId, marker
                ) ?: return@withExclusive false
            }
            if (snapshot.state != LocalProfileRestoreRecoveryStore.State.COMMITTED ||
                !snapshot.preferenceStateCaptured || !snapshot.imageManifestCaptured ||
                !snapshot.cloudSnapshotCaptured
            ) return@withExclusive false

            val ownershipStore = ProfileOwnershipStore(profilePreferences)
            val currentOwnership = ownershipStore.read()
            if (currentOwnership.corrupt) return@withExclusive false
            val previousMarker = readPreviousTargetMarker(snapshot, profileId)

            val restoredImages = LocalProfileRestoreImageStore(appContext)
                .materializeForRestore(profileId, accountId, snapshot.operationId)
                ?: return@withExclusive false

            val previousTarget = snapshot.profileJson?.let { raw ->
                val decoded = json.decodeFromString<List<SavedPlayerProfile>>(raw)
                require(decoded.map { it.id }.distinct().size == decoded.size) {
                    "Le snapshot local contient des profils dupliqués."
                }
                decoded.singleOrNull { it.id == profileId }
            }

            val restoredTarget = previousTarget?.let { profile ->
                val missingImage = profile.analyses.any {
                    it.imageUriString.isNotBlank() && it.id !in restoredImages
                }
                require(!missingImage) {
                    "Une image du profil local n'est pas présente dans l'archive de récupération."
                }
                profile.copy(
                    analyses = profile.analyses.map { analysis ->
                        analysis.copy(imageUriString = restoredImages[analysis.id].orEmpty())
                    }
                )
            }

            val currentRaw = profilePreferences.getString(PROFILES_KEY, "[]") ?: "[]"
            val currentProfiles = json.decodeFromString<List<SavedPlayerProfile>>(currentRaw)
            require(currentProfiles.map { it.id }.distinct().size == currentProfiles.size) {
                "La liste actuelle des profils contient des doublons."
            }
            val targetIndex = currentProfiles.indexOfFirst { it.id == profileId }
            val mergedProfiles = when {
                restoredTarget == null -> currentProfiles.filterNot { it.id == profileId }
                targetIndex >= 0 -> currentProfiles.toMutableList().apply {
                    this[targetIndex] = restoredTarget
                }
                else -> currentProfiles + restoredTarget
            }
            require(mergedProfiles.size <= MAX_PROFILES) {
                "La restauration dépasserait la limite de profils."
            }
            val mergedJson = json.encodeToString(mergedProfiles)

            val progressionKey = "progression_profile_$profileId"
            val profileEditor = profilePreferences.edit().putString(PROFILES_KEY, mergedJson)
            if (snapshot.progressionJson == null) profileEditor.remove(progressionKey)
            else profileEditor.putString(progressionKey, snapshot.progressionJson)
            recoveryStore.writeCapturedProfilePreferencesTo(profileEditor, snapshot)
            ownershipStore.writeTargetMarkerTo(profileEditor, profileId, previousMarker)

            if (!profileEditor.commit()) return@withExclusive false

            val committedProfiles = runCatching {
                json.decodeFromString<List<SavedPlayerProfile>>(
                    profilePreferences.getString(PROFILES_KEY, "[]") ?: "[]"
                )
            }.getOrNull() ?: return@withExclusive false
            val targetMatches = committedProfiles.singleOrNull { it.id == profileId } == restoredTarget
            val otherProfilesPreserved = committedProfiles.filterNot { it.id == profileId } ==
                mergedProfiles.filterNot { it.id == profileId }
            val progressionMatches = try {
                if (snapshot.progressionJson == null) !profilePreferences.contains(progressionKey)
                else profilePreferences.getString(progressionKey, null) == snapshot.progressionJson
            } catch (_: ClassCastException) {
                false
            }
            val ownershipMatches = !ownershipStore.read().corrupt &&
                ownershipStore.read().markers[profileId] == previousMarker
            if (!targetMatches || !otherProfilesPreserved || !progressionMatches ||
                !ownershipMatches ||
                !recoveryStore.verifyCapturedProfilePreferences(profilePreferences, snapshot)
            ) return@withExclusive false

            val scopedKey = "${CloudProfileSyncStatusStore.PREFERENCES_NAME}:profile:$profileId:account:$accountId"
            val legacyKey = "${CloudProfileSyncStatusStore.PREFERENCES_NAME}:profile:$profileId"
            if (!snapshot.additionalPreferences.containsKey(scopedKey) ||
                !snapshot.additionalPreferences.containsKey(legacyKey)
            ) return@withExclusive false
            val scopedRaw = snapshot.additionalPreferences.getValue(scopedKey).asCapturedString()
            val legacyRaw = snapshot.additionalPreferences.getValue(legacyKey).asCapturedString()
            val statusStore = CloudProfileSyncStatusStore(syncStatusPreferences)
            val syncStatusRestored = restoreCapturedSyncStatusForTest?.invoke(
                profileId, accountId, scopedRaw, legacyRaw
            ) ?: statusStore.restoreCapturedRaw(profileId, accountId, scopedRaw, legacyRaw)
            if (!syncStatusRestored) {
                return@withExclusive false
            }

            recoveryStore.markResolutionApplied(profileId, accountId, snapshot.operationId)
                ?: return@withExclusive false
            recoveryStore.resolve(profileId, accountId, snapshot.operationId)
        }

    /**
     * Safely abandons an uncommitted PREPARED restore while retaining the local
     * copy. A missing operation marker alone is insufficient: every captured
     * local value and both raw sync-status values must still match exactly.
     */
    fun keepLocalCopyWhenPrepared(profileId: String, accountId: String): Boolean =
        BackupStorageCoordinator.withExclusive {
            BackupStorageCoordinator.invalidatePendingAutosaves()
            val recoveryStore = LocalProfileRestoreRecoveryStore(appContext)
            val snapshot = recoveryStore.read(profileId, accountId) ?: return@withExclusive false
            if (snapshot.state != LocalProfileRestoreRecoveryStore.State.PREPARED ||
                !snapshot.preferenceStateCaptured || !snapshot.imageManifestCaptured ||
                !snapshot.cloudSnapshotCaptured
            ) return@withExclusive false

            val markerKey = recoveryStore.operationMarkerPreferenceKey(profileId)
            val marker = try {
                profilePreferences.getString(markerKey, null)
            } catch (_: ClassCastException) {
                return@withExclusive false
            }
            // Any marker means this profile has a restore decision to reconcile;
            // only a truly absent marker permits the no-commit local-retention path.
            if (marker != null) return@withExclusive false

            fun matchesRawString(
                preferences: SharedPreferences,
                key: String,
                expected: String?
            ): Boolean = try {
                if (expected == null) !preferences.contains(key)
                else preferences.contains(key) && preferences.getString(key, null) == expected
            } catch (_: ClassCastException) {
                false
            }

            // The profile list, target Coach value and ownership registry are
            // compared byte-for-byte to the captured raw preferences.
            if (!matchesRawString(profilePreferences, PROFILES_KEY, snapshot.profileJson)) {
                return@withExclusive false
            }
            val progressionKey = "progression_profile_$profileId"
            if (!matchesRawString(profilePreferences, progressionKey, snapshot.progressionJson) ||
                !matchesRawString(profilePreferences, ProfileOwnershipStore.KEY, snapshot.ownershipRegistryJson)
            ) return@withExclusive false

            // All captured profile preferences except active_profile_id must be
            // unchanged. The active selection is a live UI choice and may move.
            if (!recoveryStore.verifyCapturedProfilePreferences(profilePreferences, snapshot)) {
                return@withExclusive false
            }

            // Sync status lives in a separate preferences file; verify exact
            // presence, type and raw value before declaring the operation aborted.
            val scopedKey = "${CloudProfileSyncStatusStore.PREFERENCES_NAME}:profile:$profileId:account:$accountId"
            val legacyKey = "${CloudProfileSyncStatusStore.PREFERENCES_NAME}:profile:$profileId"
            for (key in listOf(scopedKey, legacyKey)) {
                val expected = snapshot.additionalPreferences[key] ?: return@withExclusive false
                val raw = when (expected.type) {
                    LocalProfileRestoreRecoveryStore.PreferenceType.ABSENT -> null
                    LocalProfileRestoreRecoveryStore.PreferenceType.STRING -> expected.stringValue
                    LocalProfileRestoreRecoveryStore.PreferenceType.BOOLEAN -> return@withExclusive false
                }
                if (!matchesRawString(syncStatusPreferences, key.removePrefix(
                        CloudProfileSyncStatusStore.PREFERENCES_NAME + ":"
                    ), raw)) return@withExclusive false
            }

            val retained = recoveryStore.markPreparedLocalCopyRetained(
                profileId, accountId, snapshot.operationId
            ) ?: return@withExclusive false
            retained.state == LocalProfileRestoreRecoveryStore.State.RESOLUTION_APPLIED &&
                recoveryStore.resolve(profileId, accountId, snapshot.operationId)
        }

    /**
     * Finalizes an interrupted cloud restore only when the exact cloud profile,
     * Coach progression and account ownership are still present. Sync status is
     * written and verified before the operation marker and journal are removed.
     */
    fun keepCloudCopy(profileId: String, accountId: String): Boolean =
        BackupStorageCoordinator.withExclusive {
            BackupStorageCoordinator.invalidatePendingAutosaves()
            val recoveryStore = LocalProfileRestoreRecoveryStore(appContext)
            var snapshot = recoveryStore.read(profileId, accountId) ?: return@withExclusive false
            if (snapshot.state == LocalProfileRestoreRecoveryStore.State.RESOLUTION_APPLIED) {
                return@withExclusive recoveryStore.resolve(profileId, accountId, snapshot.operationId)
            }
            if (snapshot.state == LocalProfileRestoreRecoveryStore.State.PREPARED) {
                val marker = try {
                    profilePreferences.getString(
                        recoveryStore.operationMarkerPreferenceKey(profileId), null
                    )
                } catch (_: ClassCastException) {
                    return@withExclusive false
                }
                snapshot = recoveryStore.reconcileCommitted(
                    profileId, accountId, snapshot.operationId, marker
                ) ?: return@withExclusive false
            }
            if (snapshot.state != LocalProfileRestoreRecoveryStore.State.COMMITTED ||
                !snapshot.cloudSnapshotCaptured
            ) return@withExclusive false

            val currentProfiles = runCatching {
                json.decodeFromString<List<SavedPlayerProfile>>(
                    profilePreferences.getString(PROFILES_KEY, "[]") ?: "[]"
                )
            }.getOrNull() ?: return@withExclusive false
            val currentProfile = currentProfiles.singleOrNull { it.id == profileId }
                ?: return@withExclusive false
            val cloudProfile = runCatching {
                json.decodeFromString<SavedPlayerProfile>(snapshot.cloudProfileJson ?: return@runCatching null)
            }.getOrNull() ?: return@withExclusive false
            if (currentProfile != cloudProfile) return@withExclusive false

            val progressionKey = "progression_profile_$profileId"
            val currentProgression = try {
                profilePreferences.getString(progressionKey, null)
            } catch (_: ClassCastException) {
                return@withExclusive false
            }
            if (currentProgression != snapshot.cloudProgressionJson) return@withExclusive false

            val ownership = ProfileOwnershipStore(profilePreferences).read()
            if (ownership.corrupt) return@withExclusive false
            val owner = ownership.ownerOf(profileId) as? PlayerProfileOwnership.Account
                ?: return@withExclusive false
            if (!owner.userId.equals(snapshot.cloudOwnerUserId, ignoreCase = true) ||
                !owner.userId.equals(accountId, ignoreCase = true)
            ) return@withExclusive false

            val revision = snapshot.cloudUpdatedAt ?: return@withExclusive false
            val statusStore = CloudProfileSyncStatusStore(syncStatusPreferences)
            val statusWritten = statusStore.writeExact(
                CloudProfileSyncStatusStore.Status(
                    profileId = profileId,
                    accountId = accountId,
                    state = CloudProfileSyncStatusStore.State.SYNCED,
                    updatedAtMs = System.currentTimeMillis().coerceAtLeast(0L),
                    remoteRevision = revision
                )
            )
            if (!statusWritten) return@withExclusive false
            val verifiedStatus = statusStore.readScopedWithoutMigration(profileId, accountId)
                ?: return@withExclusive false
            if (verifiedStatus.accountId != accountId ||
                verifiedStatus.state != CloudProfileSyncStatusStore.State.SYNCED ||
                verifiedStatus.remoteRevision != revision
            ) return@withExclusive false

            val markerKey = recoveryStore.operationMarkerPreferenceKey(profileId)
            val marker = try {
                profilePreferences.getString(markerKey, null)
            } catch (_: ClassCastException) {
                return@withExclusive false
            }
            val expectedMarker = recoveryStore.operationMarkerValue(
                profileId, accountId, snapshot.operationId
            )
            if (marker != null && marker != expectedMarker) return@withExclusive false
            if (marker == expectedMarker) {
                if (!profilePreferences.edit().remove(markerKey).commit() ||
                    profilePreferences.contains(markerKey)
                ) return@withExclusive false
            }

            recoveryStore.markResolutionApplied(profileId, accountId, snapshot.operationId)
                ?: return@withExclusive false
            recoveryStore.resolve(profileId, accountId, snapshot.operationId)
        }

    private fun readPreviousTargetMarker(
        snapshot: LocalProfileRestoreRecoveryStore.Snapshot,
        profileId: String
    ): String? {
        val raw = snapshot.ownershipRegistryJson ?: return null
        val jsonObject = JSONObject(raw)
        if (!jsonObject.has(profileId)) return null
        val marker = jsonObject.get(profileId) as? String
            ?: error("Marqueur de propriété local invalide.")
        val candidate = ProfileOwnershipRegistry(mapOf(profileId to marker))
        require(candidate.ownerOf(profileId, hasLocalData = false) != PlayerProfileOwnership.Invalid) {
            "Marqueur de propriété local invalide."
        }
        return marker
    }

    private fun LocalProfileRestoreRecoveryStore.PreferenceValue.asCapturedString(): String? {
        val value = this
        return when (value.type) {
            LocalProfileRestoreRecoveryStore.PreferenceType.ABSENT -> null
            LocalProfileRestoreRecoveryStore.PreferenceType.STRING -> value.stringValue
            LocalProfileRestoreRecoveryStore.PreferenceType.BOOLEAN ->
                error("Type de préférence cloud inattendu dans le journal.")
        }
    }

    private companion object {
        const val PROFILES_KEY = "player_profiles_v1"
        const val MAX_PROFILES = 100
    }
}

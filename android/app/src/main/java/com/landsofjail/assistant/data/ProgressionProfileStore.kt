package com.landsofjail.assistant.data

import android.content.Context
import com.landsofjail.assistant.model.ProgressionPlayerProfile
import com.landsofjail.assistant.model.ProgressionProfileCodec
import com.landsofjail.assistant.model.BuildingLevelObservation
import com.landsofjail.assistant.model.ResourceRecord
import com.landsofjail.assistant.model.addConfirmedBuildingObjectivesAutomatically

/**
 * Single durable write boundary for Coach progression data.
 *
 * All writes share BackupStorageCoordinator's lock with profile backup/import,
 * validate profile ownership and timestamps before touching persistent storage,
 * and use commit() so callers never report success for an uncommitted snapshot.
 */
object ProgressionProfileStore {
    private const val PREFERENCES_NAME = "loj_assistant"
    private val profileIdPattern = Regex("[A-Za-z0-9_-]{8,80}")

    /**
     * Atomically reload and update one player's Coach snapshot.
     *
     * Migration runs first (and preserves its historical sources); the latest
     * target snapshot is then re-read while holding the shared storage lock.
     * The transform must be pure and must return the same profileId.
     */
    suspend fun update(
        context: Context,
        profileId: String,
        transform: (ProgressionPlayerProfile) -> ProgressionPlayerProfile
    ): ProgressionPlayerProfile {
        require(profileIdPattern.matches(profileId)) {
            "Identifiant de profil invalide."
        }
        ProgressionProfileMigration.load(context, profileId)
        val appContext = context.applicationContext
        val prefs = appContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
        return BackupStorageCoordinator.withExclusive {
            val key = "progression_profile_$profileId"
            val encoded = prefs.getString(key, null)
            val current = if (encoded == null) {
                ProgressionPlayerProfile(profileId = profileId)
            } else {
                ProgressionProfileCodec.decodeOrNull(encoded, profileId)
                    ?: error("Profil Coach invalide ou associé à un autre compte.")
            }
            val updated = transform(current)
            require(updated.profileId == profileId) {
                "La mise à jour ne peut pas changer le propriétaire du profil."
            }
            require(updated.updatedAtEpochMillis >= current.updatedAtEpochMillis) {
                "Une mise à jour ancienne ne peut pas remplacer le profil actuel."
            }
            validate(updated)
            check(
                prefs.edit()
                    .putString(key, ProgressionProfileCodec.encode(updated))
                    .putBoolean("progression_profile_migrated_$profileId", true)
                    .commit()
            ) { "Impossible d'enregistrer le Coach." }
            updated
        }
    }

    /**
     * Capture entry point shared by screenshot review and Coach refresh.
     * Stores uncertain OCR first, then derives active goals only from confirmed
     * levels already present in the latest profile snapshot.
     */
    suspend fun updateAfterApprovedCapture(
        context: Context,
        profileId: String,
        buildingObservations: List<BuildingLevelObservation>,
        resources: List<ResourceRecord>,
        capturedAtEpochMillis: Long
    ): ProgressionPlayerProfile = update(context, profileId) { latest ->
        val withBuildings = latest.recordBuildingLevelCapture(
            buildingObservations,
            capturedAtEpochMillis
        )
        val withResources = withBuildings.recordResourceCaptureBatch(
            resources,
            capturedAtEpochMillis
        )
        addConfirmedBuildingObjectivesAutomatically(withResources, capturedAtEpochMillis)
    }

    private fun validate(profile: ProgressionPlayerProfile) {
        require(profile.updatedAtEpochMillis >= 0L)
        require(profile.objectives.all { it.createdAtEpochMillis >= 0L })
        require(profile.levels.all { it.updatedAtEpochMillis >= 0L })
        require(profile.resourceStocks.all { it.updatedAtEpochMillis >= 0L })
        require(profile.calculatorObservations.all { it.updatedAtEpochMillis >= 0L })
    }

    fun save(context: Context, profile: ProgressionPlayerProfile) {
        require(profileIdPattern.matches(profile.profileId)) {
            "Identifiant de profil invalide."
        }
        require(profile.updatedAtEpochMillis >= 0L) { "Date de profil invalide." }
        require(profile.objectives.all { it.createdAtEpochMillis >= 0L }) {
            "Date d'objectif invalide."
        }
        require(profile.levels.all { it.updatedAtEpochMillis >= 0L }) {
            "Date de niveau invalide."
        }
        require(profile.resourceStocks.all { it.updatedAtEpochMillis >= 0L }) {
            "Date de ressource invalide."
        }
        require(profile.calculatorObservations.all { it.updatedAtEpochMillis >= 0L }) {
            "Date d'observation invalide."
        }

        val appContext = context.applicationContext
        val prefs = appContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
        val encoded = ProgressionProfileCodec.encode(profile)
        BackupStorageCoordinator.withExclusive {
            val key = "progression_profile_${profile.profileId}"
            val currentEncoded = prefs.getString(key, null)
            val current = currentEncoded?.let {
                ProgressionProfileCodec.decodeOrNull(it, profile.profileId)
                    ?: error("Profil Coach invalide ou associé à un autre compte.")
            }
            require(
                current == null ||
                    profile == current ||
                    profile.updatedAtEpochMillis > current.updatedAtEpochMillis
            ) {
                "Une sauvegarde ancienne ou concurrente ne peut pas remplacer le profil Coach actuel."
            }
            check(
                prefs.edit()
                    .putString(key, encoded)
                    .putBoolean("progression_profile_migrated_${profile.profileId}", true)
                    .commit()
            ) {
                "Impossible d'enregistrer le Coach."
            }
        }
    }
}

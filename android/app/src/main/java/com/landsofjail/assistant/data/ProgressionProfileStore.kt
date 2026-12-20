package com.landsofjail.assistant.data

import android.content.Context
import com.landsofjail.assistant.model.ProgressionPlayerProfile
import com.landsofjail.assistant.model.ProgressionProfileCodec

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
            check(
                prefs.edit()
                    .putString("progression_profile_${profile.profileId}", encoded)
                    .putBoolean("progression_profile_migrated_${profile.profileId}", true)
                    .commit()
            ) {
                "Impossible d'enregistrer le Coach."
            }
        }
    }
}

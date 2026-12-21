package com.landsofjail.assistant.data

import android.content.Context
import com.landsofjail.assistant.model.AllianceWorkspace
import com.landsofjail.assistant.model.GorillaDamageRecord
import com.landsofjail.assistant.model.HeroRecord
import com.landsofjail.assistant.model.PowerMetric
import com.landsofjail.assistant.model.ResourceRecord
import com.landsofjail.assistant.model.RobotRecord
import com.landsofjail.assistant.model.SavedPlayerProfile
import com.landsofjail.assistant.model.ScreenshotAnalysis
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * One-time, non-destructive bridge from the older flat preference model to the
 * current multi-profile model. Legacy preferences are deliberately left in place.
 */
internal fun mergeLegacyProfileProgress(
    profile: SavedPlayerProfile,
    legacyChecks: List<Boolean>,
    legacyPower: String,
    legacyTroops: String,
    legacyResources: String
): SavedPlayerProfile {
    require(legacyChecks.size == 5) { "Les cinq étapes historiques SvS sont requises." }
    return profile.copy(
        svsPreparationChecks = if (profile.svsPreparationChecks.all { !it }) {
            legacyChecks
        } else profile.svsPreparationChecks,
        objectivePower = profile.objectivePower.ifBlank { legacyPower },
        objectiveTroops = profile.objectiveTroops.ifBlank { legacyTroops },
        objectiveResources = profile.objectiveResources.ifBlank { legacyResources }
    )
}

object LegacyProfileMigration {
    private const val LEGACY_PREFS = "lands_of_jail_account_v1"

    fun validateProfileCollection(profiles: List<SavedPlayerProfile>) {
        require(profiles.size <= 100) {
            "Le registre local contient trop de profils ; aucune donnée ne sera fusionnée."
        }
        val ids = HashSet<String>(profiles.size)
        profiles.forEach { profile ->
            require(profile.id.matches(Regex("[A-Za-z0-9_-]{8,80}"))) {
                "Un profil possède un identifiant invalide ; aucune donnée ne sera fusionnée."
            }
            require(ids.add(profile.id)) {
                "Plusieurs profils partagent le même identifiant ; aucune donnée ne sera fusionnée."
            }
        }
    }

    fun migrateIfNeeded(
        context: Context,
        currentProfiles: List<SavedPlayerProfile>,
        json: Json
    ): List<SavedPlayerProfile> {
        // A ZIP restore is authoritative for the destination device. Never merge its
        // pre-existing flat legacy preferences into the restored source profiles.
        val profilePreferences = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val migrationCompleteKey = "legacy_profile_migration_complete_v1"
        val migrationCompleteValue = profilePreferences.all[migrationCompleteKey]
        if (profilePreferences.contains(migrationCompleteKey) && migrationCompleteValue !is Boolean) {
            error("Marqueur de migration historique invalide ; aucune donnée ne sera fusionnée.")
        }
        if (migrationCompleteValue == true) return currentProfiles

        val migrationBlockedKey = "legacy_profile_migration_blocked_v1"
        val migrationBlockedValue = profilePreferences.all[migrationBlockedKey]
        if (profilePreferences.contains(migrationBlockedKey) && migrationBlockedValue !is Boolean) {
            error("Marqueur de protection de restauration invalide ; migration historique interrompue sans fusion.")
        }
        if (migrationBlockedValue == true) return currentProfiles

        val legacy = context.getSharedPreferences(LEGACY_PREFS, Context.MODE_PRIVATE)
        val allianceWorkspace = decode(
            legacy,
            "alliance_workspace",
            json,
            safeGetString(legacy, "alliance_workspace", "{}"),
            AllianceWorkspace()
        )

        val profilesWithWorkspace = if (
            allianceWorkspace != AllianceWorkspace() &&
            currentProfiles.none { it.allianceWorkspace != AllianceWorkspace() } &&
            currentProfiles.isNotEmpty()
        ) {
            currentProfiles.mapIndexed { index, profile ->
                if (index == 0) profile.copy(allianceWorkspace = allianceWorkspace) else profile
            }
        } else currentProfiles

        // Merge legacy fields independently into the first profile. A partially populated
        // current profile must not prevent unrelated legacy fields from being recovered.
        val analyses = decode(legacy, "analyses", json, safeGetString(legacy, "analyses", "[]"), emptyList<ScreenshotAnalysis>())
        val pending = decode(
            legacy,
            "pending_background_analyses",
            json,
            safeGetString(legacy, "pending_background_analyses", "[]"),
            emptyList<ScreenshotAnalysis>()
        )
        val combinedAnalyses = (analyses + pending).distinctBy { analysis ->
            analysis.id.ifBlank { "${analysis.analyzedAtIso}_${analysis.resumeCapture.hashCode()}" }
        }
        val heroes = decode(legacy, "heroes", json, safeGetString(legacy, "heroes", "[]"), emptyList<HeroRecord>())
        val resources = decode(legacy, "resources", json, safeGetString(legacy, "resources", "[]"), emptyList<ResourceRecord>())
        val power = decodeNullablePower(legacy, json, safeGetString(legacy, "current_power", "null"))
        val robots = combinedAnalyses.flatMap { it.robots }
            .distinctBy { it.nom.trim().lowercase() }
        val gorillaRuns = decode(
            legacy,
            "gorilla_damage_log_v1",
            json,
            safeGetString(legacy, "gorilla_damage_log_v1", "[]"),
            emptyList<GorillaDamageRecord>()
        )

        // A wrong SharedPreferences type is safely skipped after safeGetString has
        // preserved a typed copy; the original preference also remains untouched.
        // Malformed JSON strings are different: they may contain recoverable player
        // data, so a previously quarantined string still blocks automatic migration.
        val quarantinedKeys = legacy.all.keys.filter { it.startsWith("legacy_corrupt_") }
        val unrecoverableJsonKeys = quarantinedKeys.filter { key ->
            val backup = legacy.all[key] as? String
            val originalType = runCatching {
                org.json.JSONObject(backup.orEmpty()).optString("original_type")
            }.getOrNull()
            originalType == "java.lang.String" || originalType.isNullOrBlank()
        }
        check(unrecoverableJsonKeys.isEmpty()) {
            "Des données historiques JSON illisibles sont en quarantaine : " +
                unrecoverableJsonKeys.joinToString().take(240) +
                ". Les valeurs sources sont conservées ; récupère ces données avant de poursuivre."
        }

        val hasLegacyData = combinedAnalyses.isNotEmpty() || heroes.isNotEmpty() ||
            resources.isNotEmpty() || power != null || robots.isNotEmpty() ||
            gorillaRuns.isNotEmpty() || allianceWorkspace != AllianceWorkspace()
        if (!hasLegacyData) return currentProfiles

        val existing = profilesWithWorkspace.firstOrNull()
        val targetWorkspace = existing?.allianceWorkspace
            ?.takeIf { it != AllianceWorkspace() }
            ?: allianceWorkspace
        val profileName = existing?.name
            ?: targetWorkspace.ownProfile.playerName.takeIf { it.isNotBlank() }
            ?: "Compte principal"

        val migrated = (existing ?: SavedPlayerProfile(
            id = "profile-main",
            name = profileName
        )).copy(
            analyses = existing?.analyses?.takeIf { it.isNotEmpty() } ?: combinedAnalyses,
            heroes = existing?.heroes?.takeIf { it.isNotEmpty() } ?: heroes,
            robots = existing?.robots?.takeIf { it.isNotEmpty() } ?: robots,
            resources = existing?.resources?.takeIf { it.isNotEmpty() } ?: resources,
            currentPower = existing?.currentPower ?: power,
            gorillaRuns = existing?.gorillaRuns?.takeIf { it.isNotEmpty() } ?: gorillaRuns,
            allianceWorkspace = targetWorkspace
        )
        val result = listOf(migrated) + profilesWithWorkspace.drop(1)
        // Persist the migrated profile and its one-time checkpoint together. If the
        // process dies before this commit, the old source remains available and the
        // migration can safely retry; after it succeeds, cleared fields stay cleared.
        check(profilePreferences.edit()
            .putString("player_profiles_v1", json.encodeToString(result))
            .putBoolean(migrationCompleteKey, true)
            .commit()) {
            "Impossible d'enregistrer atomiquement les profils historiques migrés."
        }
        return result
    }

    private fun safeGetString(
        preferences: android.content.SharedPreferences,
        key: String,
        fallback: String
    ): String {
        val raw = preferences.all[key] ?: return fallback
        if (raw !is String) {
            // A legacy key with an unexpected SharedPreferences type must not be
            // silently discarded. Keep a typed quarantine copy before using fallback.
            val backupKey = "legacy_corrupt_${key}_backup_v1"
            if (!preferences.contains(backupKey)) {
                val preserved = org.json.JSONObject()
                    .put("original_type", raw.javaClass.name)
                    .put("original_value", raw.toString())
                    .toString()
                check(preferences.edit().putString(backupKey, preserved).commit()) {
                    "Impossible de préserver l’ancienne valeur invalide de $key."
                }
            }
            return fallback
        }
        return raw
    }

    private inline fun <reified T> decode(
        preferences: android.content.SharedPreferences,
        key: String,
        json: Json,
        raw: String?,
        fallback: T
    ): T {
        if (raw == null) return fallback
        return runCatching { json.decodeFromString<T>(raw) }
            .getOrElse {
                rethrowFatalMigrationFailure(it)
                quarantineMalformedJson(preferences, key, raw)
                fallback
            }
    }

    private fun decodeNullablePower(
        preferences: android.content.SharedPreferences,
        json: Json,
        raw: String?
    ): PowerMetric? {
        if (raw == null) return null
        return runCatching { json.decodeFromString<PowerMetric?>(raw) }
            .getOrElse {
                rethrowFatalMigrationFailure(it)
                quarantineMalformedJson(preferences, "current_power", raw)
                null
            }
    }

    private fun rethrowFatalMigrationFailure(error: Throwable) {
        if (error is VirtualMachineError || error is ThreadDeath || error is LinkageError) {
            throw error
        }
    }

    private fun quarantineMalformedJson(
        preferences: android.content.SharedPreferences,
        key: String,
        raw: String
    ) {
        val backupKey = "legacy_corrupt_${key}_backup_v1"
        if (!preferences.contains(backupKey)) {
            val preserved = org.json.JSONObject()
                .put("original_type", "java.lang.String")
                .put("original_value", raw)
                .toString()
            check(preferences.edit().putString(backupKey, preserved).commit()) {
                "Impossible de préserver les anciennes données JSON invalides de $key."
            }
        }
    }
}

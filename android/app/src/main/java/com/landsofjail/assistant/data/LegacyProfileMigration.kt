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
import kotlinx.serialization.json.Json

/**
 * One-time, non-destructive bridge from the older flat preference model to the
 * current multi-profile model. Legacy preferences are deliberately left in place.
 */
object LegacyProfileMigration {
    private const val LEGACY_PREFS = "lands_of_jail_account_v1"

    fun migrateIfNeeded(
        context: Context,
        currentProfiles: List<SavedPlayerProfile>,
        json: Json
    ): List<SavedPlayerProfile> {
        // A ZIP restore is authoritative for the destination device. Never merge its
        // pre-existing flat legacy preferences into the restored source profiles.
        val profilePreferences = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        if (profilePreferences.getBoolean("legacy_profile_migration_blocked_v1", false)) {
            return currentProfiles
        }

        val allianceWorkspace = decode(
            json,
            safeGetString(context.getSharedPreferences(LEGACY_PREFS, Context.MODE_PRIVATE), "alliance_workspace", "{}"),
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

        // An existing Alliance workspace alone must not short-circuit migration of the
        // other legacy fields (heroes, resources, power and analysis history).
        if (profilesWithWorkspace.any { profile ->
                profile.analyses.isNotEmpty() || profile.heroes.isNotEmpty() ||
                    profile.robots.isNotEmpty() || profile.resources.isNotEmpty() ||
                    profile.currentPower != null || profile.forticladLevel != 0 ||
                    profile.forticladBuildings.isNotEmpty() || profile.forticladLabProgress.isNotEmpty() ||
                    profile.gorillaRuns.isNotEmpty()
            }
        ) return profilesWithWorkspace

        val legacy = context.getSharedPreferences(LEGACY_PREFS, Context.MODE_PRIVATE)
        val analyses = decode(json, safeGetString(legacy, "analyses", "[]"), emptyList<ScreenshotAnalysis>())
        val pending = decode(
            json,
            safeGetString(legacy, "pending_background_analyses", "[]"),
            emptyList<ScreenshotAnalysis>()
        )
        val combinedAnalyses = (analyses + pending).distinctBy { analysis ->
            analysis.id.ifBlank { "${analysis.analyzedAtIso}_${analysis.resumeCapture.hashCode()}" }
        }
        val heroes = decode(json, safeGetString(legacy, "heroes", "[]"), emptyList<HeroRecord>())
        val resources = decode(json, safeGetString(legacy, "resources", "[]"), emptyList<ResourceRecord>())
        val power = decodeNullablePower(json, safeGetString(legacy, "current_power", "null"))
        val robots = combinedAnalyses.flatMap { it.robots }
            .distinctBy { it.nom.trim().lowercase() }
        val gorillaRuns = decode(
            json,
            safeGetString(legacy, "gorilla_damage_log_v1", "[]"),
            emptyList<GorillaDamageRecord>()
        )

        val hasLegacyData = combinedAnalyses.isNotEmpty() || heroes.isNotEmpty() ||
            resources.isNotEmpty() || power != null || robots.isNotEmpty() ||
            gorillaRuns.isNotEmpty() || allianceWorkspace != AllianceWorkspace()
        if (!hasLegacyData) return currentProfiles

        val targetWorkspace = profilesWithWorkspace.firstOrNull()?.allianceWorkspace ?: allianceWorkspace
        val profileName = targetWorkspace.ownProfile.playerName
            .takeIf { it.isNotBlank() }
            ?: profilesWithWorkspace.firstOrNull()?.name
            ?: "Compte principal"

        val migrated = SavedPlayerProfile(
            id = profilesWithWorkspace.firstOrNull()?.id ?: "profile-main",
            name = profileName,
            analyses = combinedAnalyses,
            heroes = heroes,
            robots = robots,
            resources = resources,
            currentPower = power,
            gorillaRuns = gorillaRuns,
            allianceWorkspace = targetWorkspace
        )
        return listOf(migrated) + profilesWithWorkspace.drop(1)
    }

    private fun safeGetString(
        preferences: android.content.SharedPreferences,
        key: String,
        fallback: String
    ): String = runCatching { preferences.getString(key, fallback) }.getOrNull() ?: fallback

    private inline fun <reified T> decode(json: Json, raw: String?, fallback: T): T =
        runCatching { json.decodeFromString<T>(raw ?: "") }.getOrDefault(fallback)

    private fun decodeNullablePower(json: Json, raw: String?): PowerMetric? =
        runCatching { json.decodeFromString<PowerMetric?>(raw ?: "null") }.getOrNull()
}

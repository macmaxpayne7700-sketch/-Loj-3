package com.landsofjail.assistant.data

import com.landsofjail.assistant.model.ProgressionPlayerProfile
import com.landsofjail.assistant.model.SavedPlayerProfile
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonObject

/**
 * Versioned cloud envelope for one game account profile.
 *
 * The nullable progression field keeps old cloud rows (which stored only
 * SavedPlayerProfile JSON) readable without erasing any destination progress.
 */
@Serializable
internal data class CloudGameAccountProfilePayload(
    val version: Int = 1,
    val playerProfile: SavedPlayerProfile,
    val progressionProfile: ProgressionPlayerProfile? = null
) {
    init {
        require(version == 1)
        require(progressionProfile == null || progressionProfile.profileId == playerProfile.id)
    }
}

/**
 * Decode current envelopes and legacy direct-profile rows.
 *
 * Some early cloud rows omitted the profile identity inside state_json even
 * though Supabase stores the authoritative profile_id/profile_name beside it.
 * Only missing identity keys may be backfilled from those row columns; explicit
 * values are never overwritten, and the caller still validates exact equality.
 */
internal fun decodeCloudGameAccountProfilePayload(
    raw: String,
    json: Json,
    expectedProfileId: String? = null,
    expectedProfileName: String? = null
): CloudGameAccountProfilePayload {
    val root = json.parseToJsonElement(raw).jsonObject
    val hasEnvelopeMarker = "version" in root || "playerProfile" in root || "progressionProfile" in root
    val identityId = expectedProfileId?.takeIf { it.matches(Regex("[A-Za-z0-9_-]{8,80}")) }
    val identityName = expectedProfileName?.trim()?.takeIf { it.length in 1..32 }

    return if (hasEnvelopeMarker) {
        // Once an envelope marker is present, never reinterpret a malformed or newer
        // envelope as a legacy profile. Doing so could silently discard cloud progression.
        val profileObject = root["playerProfile"]?.let { it as? JsonObject }
        val normalizedRoot = if (profileObject != null) {
            val normalizedProfile = profileObject.toMutableMap().apply {
                if ("id" !in this && identityId != null) put("id", JsonPrimitive(identityId))
                if ("name" !in this && identityName != null) put("name", JsonPrimitive(identityName))
            }
            JsonObject(root.toMutableMap().apply { put("playerProfile", JsonObject(normalizedProfile)) })
        } else root
        json.decodeFromJsonElement<CloudGameAccountProfilePayload>(normalizedRoot)
    } else {
        // Backward compatibility: older cloud rows stored the player profile directly.
        val normalizedProfile = root.toMutableMap().apply {
            if ("id" !in this && identityId != null) put("id", JsonPrimitive(identityId))
            if ("name" !in this && identityName != null) put("name", JsonPrimitive(identityName))
        }
        CloudGameAccountProfilePayload(
            playerProfile = json.decodeFromJsonElement<SavedPlayerProfile>(JsonObject(normalizedProfile))
        )
    }
}

/**
 * Add-only restore plan for a signed-in account. Existing local profiles are
 * never overwritten automatically: they may contain edits newer than cloud.
 * Invalid, oversized, foreign-owner, or mismatched rows are skipped.
 */
internal data class CloudProfileRestorePlan(
    val profilesToAdd: List<CloudGameAccountProfilePayload>,
    val skippedCount: Int
)

internal fun planCloudProfileRestore(
    cloudRows: List<SupabaseAuthRepository.GameAccountProfileCloud>,
    localProfiles: List<SavedPlayerProfile>,
    expectedUserId: String,
    json: Json
): CloudProfileRestorePlan {
    require(expectedUserId.isNotBlank()) { "Compte attendu absent." }
    val localIds = localProfiles.mapTo(mutableSetOf()) { it.id }
    val duplicateCloudIds = cloudRows.groupingBy { it.profileId }
        .eachCount()
        .filterValues { it > 1 }
        .keys
    val accepted = linkedMapOf<String, CloudGameAccountProfilePayload>()
    var skipped = 0
    cloudRows.forEach { row ->
        // Never restore an arbitrary "first" version when the cloud listing contains
        // multiple rows for one profile ID. The order of server rows is not a conflict policy.
        if (row.profileId in duplicateCloudIds) {
            skipped++
            return@forEach
        }
        val candidate = runCatching {
            require(row.ownerUserId == expectedUserId) { "Propriétaire cloud différent." }
            require(row.updatedAt.isNotBlank() && row.updatedAt.length <= 80) {
                "Révision cloud absente ou invalide."
            }
            require(row.profileId.matches(Regex("[A-Za-z0-9_-]{8,80}"))) { "Identifiant cloud invalide." }
            require(row.stateJson.toByteArray(Charsets.UTF_8).size <= 750_000) {
                "Profil cloud trop volumineux."
            }
            require(row.profileName.trim().length in 1..32) {
                "Nom du profil cloud invalide."
            }
            val payload = decodeCloudGameAccountProfilePayload(
                raw = row.stateJson,
                json = json,
                expectedProfileId = row.profileId,
                expectedProfileName = row.profileName
            )
            require(payload.playerProfile.id == row.profileId) { "Identifiant du profil incohérent." }
            require(payload.playerProfile.name.trim() == row.profileName.trim()) {
                "Nom du profil cloud incohérent."
            }
            require(CloudProfilePayloadValidator.validate(payload.playerProfile) == null) {
                "Contenu du profil cloud invalide."
            }
            require(payload.progressionProfile?.let { CloudProfilePayloadValidator.validateProgression(it) == null } != false) {
                "Progression cloud invalide."
            }
            payload
        }.getOrNull()
        if (candidate == null || row.profileId in localIds || row.profileId in accepted) {
            skipped++
        } else {
            accepted[row.profileId] = candidate
        }
    }
    return CloudProfileRestorePlan(accepted.values.toList(), skipped)
}

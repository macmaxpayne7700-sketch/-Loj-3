package com.landsofjail.assistant.data

import com.landsofjail.assistant.model.ProgressionPlayerProfile
import com.landsofjail.assistant.model.SavedPlayerProfile
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.parseToJsonElement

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

internal fun decodeCloudGameAccountProfilePayload(
    raw: String,
    json: Json
): CloudGameAccountProfilePayload {
    val root = json.parseToJsonElement(raw).jsonObject
    // Once an envelope marker is present, never reinterpret a malformed or newer
    // envelope as a legacy profile. Doing so could silently discard cloud progression.
    return if ("version" in root || "playerProfile" in root || "progressionProfile" in root) {
        json.decodeFromString<CloudGameAccountProfilePayload>(raw)
    } else {
        // Backward compatibility: older cloud rows stored the player profile directly.
        CloudGameAccountProfilePayload(playerProfile = json.decodeFromString<SavedPlayerProfile>(raw))
    }
}

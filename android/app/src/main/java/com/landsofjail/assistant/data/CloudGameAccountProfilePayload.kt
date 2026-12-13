package com.landsofjail.assistant.data

import com.landsofjail.assistant.model.ProgressionPlayerProfile
import com.landsofjail.assistant.model.SavedPlayerProfile
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json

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
    return runCatching {
        json.decodeFromString<CloudGameAccountProfilePayload>(raw)
    }.getOrElse {
        // Backward compatibility: older cloud backups stored the player profile directly.
        CloudGameAccountProfilePayload(playerProfile = json.decodeFromString<SavedPlayerProfile>(raw))
    }
}

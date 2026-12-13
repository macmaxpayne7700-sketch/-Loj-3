package com.landsofjail.assistant.data

import com.landsofjail.assistant.model.ProgressionPlayerProfile
import com.landsofjail.assistant.model.SavedPlayerProfile
import kotlinx.serialization.Serializable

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

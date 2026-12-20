package com.landsofjail.assistant.data

import com.landsofjail.assistant.model.ProgressionPlayerProfile
import com.landsofjail.assistant.model.SavedPlayerProfile
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CloudGameAccountProfilePayloadTest {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    @Test
    fun roundTripKeepsPlayerAndCoachProgressionTogether() {
        val player = SavedPlayerProfile(id = "profile-main", name = "Main")
        val progression = ProgressionPlayerProfile(
            profileId = player.id,
            updatedAtEpochMillis = 5678L
        )
        val encoded = json.encodeToString(
            CloudGameAccountProfilePayload(
                playerProfile = player,
                progressionProfile = progression
            )
        )

        val decoded = decodeCloudGameAccountProfilePayload(encoded, json)

        assertEquals(player, decoded.playerProfile)
        assertEquals(progression, decoded.progressionProfile)
    }

    @Test
    fun legacyCloudRowsRemainReadableWithoutInventingProgressionData() {
        val player = SavedPlayerProfile(id = "profile-main", name = "Main")
        val legacyJson = json.encodeToString(player)

        val decoded = decodeCloudGameAccountProfilePayload(legacyJson, json)

        assertEquals(player, decoded.playerProfile)
        assertNull(decoded.progressionProfile)
    }

    @Test
    fun mismatchedProgressionProfileIdIsRejected() {
        val player = SavedPlayerProfile(id = "profile-main", name = "Main")
        val progression = ProgressionPlayerProfile(profileId = "profile-other")

        val result = runCatching {
            CloudGameAccountProfilePayload(
                playerProfile = player,
                progressionProfile = progression
            )
        }

        assertEquals(true, result.isFailure)
    }
    @Test
    fun unsupportedEnvelopeVersionIsRejectedInsteadOfDowngraded() {
        val player = SavedPlayerProfile(id = "profile-main", name = "Main")
        val raw = json.encodeToString(player).let { playerJson ->
            """{"version":2,"playerProfile":$playerJson}"""
        }

        val result = runCatching { decodeCloudGameAccountProfilePayload(raw, json) }

        assertEquals(true, result.isFailure)
    }

    @Test
    fun malformedEnvelopeMarkerIsNotTreatedAsLegacyProfile() {
        val raw = """{"version":"invalid","playerProfile":{}}"""

        val result = runCatching { decodeCloudGameAccountProfilePayload(raw, json) }

        assertEquals(true, result.isFailure)
    }

}

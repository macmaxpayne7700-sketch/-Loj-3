package com.landsofjail.assistant.model

import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AllianceUnknownRankCompatibilityTest {
    private val json = Json

    @Test
    fun legacyProfileWithoutRankRemainsUnknownInsteadOfBecomingR1() {
        val profile = json.decodeFromString<AlliancePlayerProfile>(
            """{"id":"legacy-player","playerName":"Legacy"}"""
        )

        assertNull(profile.rank)
    }

    @Test
    fun explicitR1InLegacyProfileIsPreserved() {
        val profile = json.decodeFromString<AlliancePlayerProfile>(
            """{"id":"r1-player","rank":"R1"}"""
        )

        assertEquals(AllianceRank.R1, profile.rank)
    }

    @Test
    fun explicitHigherRanksRemainUnchanged() {
        AllianceRank.entries.forEach { rank ->
            val profile = json.decodeFromString<AlliancePlayerProfile>(
                """{"id":"ranked-player","rank":"${rank.name}"}"""
            )
            assertEquals(rank, profile.rank)
        }
    }

    @Test
    fun newlyCreatedWorkspaceDoesNotInventOwnRank() {
        assertNull(AllianceWorkspace().ownProfile.rank)
    }
}

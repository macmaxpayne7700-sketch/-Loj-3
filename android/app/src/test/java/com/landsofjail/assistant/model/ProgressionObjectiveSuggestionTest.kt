package com.landsofjail.assistant.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgressionObjectiveSuggestionTest {
    @Test
    fun confirmedBuildingLevelProducesOnlyTheNextExactCatalogStep() {
        val profile = ProgressionPlayerProfile(profileId = "profile-main")
            .recordManualLevelValue("lab", 4, 100L)

        val suggestion = suggestNextBuildingObjectives(profile).single {
            it.buildingId == "lab"
        }

        assertEquals(4, suggestion.currentLevel)
        assertEquals(5, suggestion.targetLevel)
        assertTrue(suggestion.levelConfirmed)
        assertEquals(100L, suggestion.observedAtEpochMillis)
    }

    @Test
    fun unconfirmedOcrLevelIsSuggestedButRemainsUnconfirmed() {
        val profile = ProgressionPlayerProfile(
            profileId = "profile-main",
            levels = listOf(ProgressionLevelRecord("gate", 2, false, 200L))
        )

        val suggestion = suggestNextBuildingObjectives(profile).single {
            it.buildingId == "gate"
        }

        assertEquals(2, suggestion.currentLevel)
        assertEquals(3, suggestion.targetLevel)
        assertFalse(suggestion.levelConfirmed)
        assertEquals(200L, suggestion.observedAtEpochMillis)
        assertTrue(profile.confirmedLevel("gate") == null)
    }

    @Test
    fun suggestionIsSuppressedWhenBuildingAlreadyHasAnObjective() {
        val profile = ProgressionPlayerProfile(
            profileId = "profile-main",
            objectives = listOf(
                ProgressionObjective("gate-goal", ProgressionDomain.BUILDING, "gate", 7)
            ),
            levels = listOf(ProgressionLevelRecord("gate", 2, false, 200L))
        )

        assertTrue(suggestNextBuildingObjectives(profile).none { it.buildingId == "gate" })
    }

    @Test
    fun unknownOrRoundedCatalogLevelsNeverProduceEstimatedTargets() {
        val profile = ProgressionPlayerProfile(
            profileId = "profile-main",
            levels = listOf(
                ProgressionLevelRecord("gate", 7, false, 200L),
                ProgressionLevelRecord("playground", 6, false, 201L),
                ProgressionLevelRecord("lab", 30, false, 202L)
            )
        )

        val suggestions = suggestNextBuildingObjectives(profile)

        assertTrue(suggestions.none { it.buildingId in setOf("gate", "playground", "lab") })
    }

    @Test
    fun ambiguousLatestOcrLevelsDoNotProduceSuggestions() {
        val profile = ProgressionPlayerProfile(
            profileId = "profile-main",
            levels = listOf(
                ProgressionLevelRecord("gate", 2, false, 200L),
                ProgressionLevelRecord("gate", 3, false, 200L)
            )
        )

        assertTrue(suggestNextBuildingObjectives(profile).none { it.buildingId == "gate" })
    }
}

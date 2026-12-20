package com.landsofjail.assistant.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgressionObjectiveSuggestionsTest {

    @Test
    fun confirmedBuildingLevelProducesNextCatalogLevel() {
        val profile = ProgressionPlayerProfile(
            profileId = "profile-test-01",
            levels = listOf(ProgressionLevelRecord("warden_office", 1, true, 100L))
        )

        val suggestion = suggestNextBuildingObjectives(profile).single {
            it.buildingId == "warden_office"
        }

        assertEquals(1, suggestion.currentLevel)
        assertEquals(2, suggestion.targetLevel)
        assertTrue(suggestion.levelConfirmed)
        assertEquals(100L, suggestion.observedAtEpochMillis)
    }

    @Test
    fun unconfirmedOcrLevelIsMarkedForReviewRatherThanConfirmed() {
        val profile = ProgressionPlayerProfile(
            profileId = "profile-test-02",
            levels = listOf(ProgressionLevelRecord("warden_office", 1, false, 200L))
        )

        val suggestion = suggestNextBuildingObjectives(profile).single {
            it.buildingId == "warden_office"
        }

        assertEquals(1, suggestion.currentLevel)
        assertEquals(2, suggestion.targetLevel)
        assertFalse(suggestion.levelConfirmed)
        assertEquals(200L, suggestion.observedAtEpochMillis)
    }

    @Test
    fun existingBuildingObjectiveSuppressesDuplicateSuggestion() {
        val profile = ProgressionPlayerProfile(
            profileId = "profile-test-03",
            objectives = listOf(
                ProgressionObjective(
                    id = "existing-warden-objective",
                    domain = ProgressionDomain.BUILDING,
                    targetId = "warden_office",
                    targetLevel = 2
                )
            ),
            levels = listOf(ProgressionLevelRecord("warden_office", 1, true, 300L))
        )

        assertTrue(suggestNextBuildingObjectives(profile).none {
            it.buildingId == "warden_office"
        })
    }

    @Test
    fun conflictingLatestOcrLevelsDoNotProduceAnArbitrarySuggestion() {
        val profile = ProgressionPlayerProfile(
            profileId = "profile-test-04",
            levels = listOf(
                ProgressionLevelRecord("warden_office", 1, false, 400L),
                ProgressionLevelRecord("warden_office", 2, false, 400L)
            )
        )

        assertTrue(suggestNextBuildingObjectives(profile).none {
            it.buildingId == "warden_office"
        })
    }
}

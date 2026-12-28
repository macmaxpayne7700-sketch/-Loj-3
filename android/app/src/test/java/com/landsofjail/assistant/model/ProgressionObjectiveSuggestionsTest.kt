package com.landsofjail.assistant.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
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
    @Test
    fun confirmedLevelCreatesObjectiveWithoutExtraConfirmationTap() {
        val profile = ProgressionPlayerProfile(
            profileId = "auto-confirmed",
            levels = listOf(ProgressionLevelRecord("warden_office", 1, true, 500L))
        )

        val updated = addConfirmedBuildingObjectivesAutomatically(profile, 600L)
        val objective = updated.objectives.single { it.targetId == "warden_office" }

        assertEquals(2, objective.targetLevel)
        assertEquals(ProgressionDomain.BUILDING, objective.domain)
        assertEquals(600L, objective.createdAtEpochMillis)
    }

    @Test
    fun approvedCaptureExposesUncertainBuildingLevelForCoachReviewWithoutActivatingGoal() {
        val profile = ProgressionPlayerProfile(profileId = "capture-review-01")
            .recordBuildingLevelCapture(
                listOf(BuildingLevelObservation("warden_office", 1, confidence = 0.62f)),
                capturedAtEpochMillis = 750L
            )

        val suggestion = suggestNextBuildingObjectives(profile).single {
            it.buildingId == "warden_office"
        }
        val updated = addConfirmedBuildingObjectivesAutomatically(profile, 800L)

        assertEquals(1, suggestion.currentLevel)
        assertEquals(2, suggestion.targetLevel)
        assertFalse(suggestion.levelConfirmed)
        assertEquals(750L, suggestion.observedAtEpochMillis)
        assertTrue(updated.objectives.isEmpty())
    }

    @Test
    fun confirmingCapturedLevelRemovesReviewSuggestionAndPreservesExistingPrimaryGoal() {
        val primary = ProgressionObjective(
            id = "existing-primary-power",
            domain = ProgressionDomain.HERO,
            targetId = "hero_progress",
            targetLevel = 12,
            isPrimary = true
        )
        val captured = ProgressionPlayerProfile(
            profileId = "capture-confirm-flow",
            objectives = listOf(primary)
        ).recordBuildingLevelCapture(
            listOf(BuildingLevelObservation("warden_office", 1, confidence = 0.62f)),
            capturedAtEpochMillis = 1_000L
        )
        val review = suggestNextBuildingObjectives(captured).single {
            it.buildingId == "warden_office"
        }

        val confirmed = captured.recordManualLevelValue(
            review.buildingId, review.currentLevel, 1_100L
        )
        val objective = ProgressionObjective(
            id = "building-warden_office-2",
            domain = ProgressionDomain.BUILDING,
            targetId = review.buildingId,
            targetLevel = review.targetLevel,
            createdAtEpochMillis = 1_100L
        )
        val saved = confirmed.copy(
            objectives = upsertProgressionObjective(confirmed.objectives, objective)
        )

        assertTrue(suggestNextBuildingObjectives(saved).none {
            it.buildingId == "warden_office"
        })
        assertEquals(2, saved.objectives.single {
            it.targetId == "warden_office"
        }.targetLevel)
        assertEquals("existing-primary-power", saved.primaryObjective?.id)
    }

    @Test
    fun uncertainOcrLevelNeverCreatesAnActiveObjectiveAutomatically() {
        val profile = ProgressionPlayerProfile(
            profileId = "auto-uncertain",
            levels = listOf(ProgressionLevelRecord("warden_office", 1, false, 700L))
        )

        val updated = addConfirmedBuildingObjectivesAutomatically(profile, 800L)

        assertEquals(profile, updated)
        assertTrue(updated.objectives.isEmpty())
    }

    @Test
    fun automaticObjectiveCreationIsIdempotentAndPreservesExistingPrimaryGoal() {
        val primary = ProgressionObjective(
            id = "manual-primary",
            domain = ProgressionDomain.HERO,
            targetId = "hero_progress",
            targetLevel = 10,
            isPrimary = true
        )
        val profile = ProgressionPlayerProfile(
            profileId = "auto-idempotent",
            objectives = listOf(primary),
            levels = listOf(ProgressionLevelRecord("warden_office", 1, true, 900L))
        )

        val first = addConfirmedBuildingObjectivesAutomatically(profile, 1_000L)
        val second = addConfirmedBuildingObjectivesAutomatically(first, 1_100L)

        assertEquals(first, second)
        assertEquals("manual-primary", second.primaryObjective?.id)
        assertEquals(2, second.objectives.single { it.targetId == "warden_office" }.targetLevel)
    }


    @Test
    fun confirmedSuggestionsArePrioritizedAheadOfReviewOnlyHints() {
        val profile = ProgressionPlayerProfile(
            profileId = "coach-priority-order",
            levels = listOf(
                ProgressionLevelRecord("gate", 2, false, 1_200L),
                ProgressionLevelRecord("warden_office", 1, true, 1_100L)
            )
        )

        val suggestions = suggestNextBuildingObjectives(profile)
        val confirmedIndex = suggestions.indexOfFirst { it.buildingId == "warden_office" }
        val reviewIndex = suggestions.indexOfFirst { it.buildingId == "gate" }

        assertTrue(confirmedIndex >= 0)
        assertTrue(reviewIndex >= 0)
        assertTrue("Confirmed progression must appear before review-only OCR hints", confirmedIndex < reviewIndex)
        assertTrue(suggestions[confirmedIndex].levelConfirmed)
        assertFalse(suggestions[reviewIndex].levelConfirmed)
    }

    @Test
    fun newerConfirmedLevelSupersedesAnOlderUncertainCapture() {
        val profile = ProgressionPlayerProfile(profileId = "coach-stale-hint")
            .recordBuildingLevelCapture(
                listOf(BuildingLevelObservation("warden_office", 1, confidence = 0.62f)),
                capturedAtEpochMillis = 1_300L
            )
            .recordManualLevelValue("warden_office", 2, 1_400L)

        val suggestion = suggestNextBuildingObjectives(profile).single {
            it.buildingId == "warden_office"
        }

        assertEquals(2, suggestion.currentLevel)
        assertEquals(3, suggestion.targetLevel)
        assertTrue(suggestion.levelConfirmed)
        assertEquals(1_400L, suggestion.observedAtEpochMillis)
    }


    @Test
    fun automaticGoalsDoNotBecomePrimaryWhenPlayerHasNotChosenAPriority() {
        val existingSecondary = ProgressionObjective(
            id = "player-goal-secondary",
            domain = ProgressionDomain.TROOPS,
            targetId = "troop_power",
            targetLevel = 10
        )
        val profile = ProgressionPlayerProfile(
            profileId = "no-player-priority",
            objectives = listOf(existingSecondary),
            levels = listOf(ProgressionLevelRecord("warden_office", 1, true, 1_500L))
        )

        val updated = addConfirmedBuildingObjectivesAutomatically(profile, 1_600L)

        assertTrue(updated.objectives.all { !it.isPrimary })
        assertFalse(updated.primaryObjective?.isPrimary == true)
        assertTrue(updated.objectives.any { it.id == "player-goal-secondary" })
        assertTrue(updated.objectives.any { it.targetId == "warden_office" })
    }

    @Test
    fun firstAutomaticallyCreatedGoalIsNotSilentlyMarkedAsPrimary() {
        val profile = ProgressionPlayerProfile(
            profileId = "first-auto-goal",
            levels = listOf(ProgressionLevelRecord("warden_office", 1, true, 1_700L))
        )

        val updated = addConfirmedBuildingObjectivesAutomatically(profile, 1_800L)

        assertEquals(1, updated.objectives.size)
        assertFalse(updated.objectives.single().isPrimary)
        assertEquals(updated.objectives.single().id, updated.primaryObjective?.id)
    }


    @Test
    fun dismissedAutomaticallyGeneratedObjectiveIsNotRecreated() {
        val profile = ProgressionPlayerProfile(
            profileId = "dismissed-objective",
            levels = listOf(
                ProgressionLevelRecord("lab", 2, true, 1_000L)
            )
        )

        val generated = addConfirmedBuildingObjectivesAutomatically(profile, 1_100L)
        val generatedObjective = generated.objectives.single {
            it.domain == ProgressionDomain.BUILDING &&
                it.targetId == "lab"
        }

        val dismissed = dismissProgressionObjective(generated, generatedObjective.id)
        assertTrue("Dismissal is persisted", "building:lab:3" in dismissed.dismissedAutomaticBuildingObjectiveKeys)

        val refreshed = addConfirmedBuildingObjectivesAutomatically(
            dismissed,
            1_200L
        )

        assertTrue(
            "A dismissed building objective must not be recreated automatically",
            refreshed.objectives.none {
                it.domain == ProgressionDomain.BUILDING &&
                    it.targetId == "lab"
            }
        )
    }

    @Test
    fun reachedBuildingObjectiveDoesNotBlockSuggestionForNextCatalogLevel() {
        val profile = ProgressionPlayerProfile(
            profileId = "reached-building-objective",
            objectives = listOf(
                ProgressionObjective(
                    id = "existing-lab-level-3",
                    domain = ProgressionDomain.BUILDING,
                    targetId = "lab",
                    targetLevel = 3
                )
            ),
            levels = listOf(
                ProgressionLevelRecord("lab", 3, true, 1_300L)
            )
        )

        val suggestion = suggestNextBuildingObjectives(profile).singleOrNull {
            it.buildingId == "lab"
        }

        assertNotNull(
            "A reached level-3 objective must not block the level-4 suggestion",
            suggestion
        )
        assertEquals(3, suggestion!!.currentLevel)
        assertEquals(4, suggestion.targetLevel)
        assertTrue(suggestion.levelConfirmed)
    }

    @Test
    fun activeFutureBuildingObjectiveStillBlocksDuplicateSuggestion() {
        val profile = ProgressionPlayerProfile(
            profileId = "future-building-objective",
            objectives = listOf(ProgressionObjective("existing-lab-level-5", ProgressionDomain.BUILDING, "lab", 5)),
            levels = listOf(ProgressionLevelRecord("lab", 3, true, 1_400L))
        )
        assertTrue(suggestNextBuildingObjectives(profile).none { it.buildingId == "lab" })
    }

    @Test
    fun deletingManualObjectiveDoesNotCreateAutomaticDismissal() {
        val profile = ProgressionPlayerProfile(
            profileId = "manual-delete",
            objectives = listOf(ProgressionObjective("player-created-goal", ProgressionDomain.BUILDING, "lab", 3))
        )
        val deleted = dismissProgressionObjective(profile, "player-created-goal")
        assertTrue(deleted.objectives.isEmpty())
        assertTrue(deleted.dismissedAutomaticBuildingObjectiveKeys.isEmpty())
    }


    @Test
    fun automaticBuildingObjectivesNeverExceedThreeAcrossRefreshes() {
        val profile = ProgressionPlayerProfile(
            profileId = "automatic-objective-global-cap",
            objectives = listOf(
                ProgressionObjective(
                    id = "building-lab-3",
                    domain = ProgressionDomain.BUILDING,
                    targetId = "lab",
                    targetLevel = 3
                ),
                ProgressionObjective(
                    id = "building-warehouse-2",
                    domain = ProgressionDomain.BUILDING,
                    targetId = "warehouse",
                    targetLevel = 2
                ),
                ProgressionObjective(
                    id = "building-warden_office-2",
                    domain = ProgressionDomain.BUILDING,
                    targetId = "warden_office",
                    targetLevel = 2
                )
            ),
            levels = listOf(
                ProgressionLevelRecord("lab", 2, true, 2_000L),
                ProgressionLevelRecord("warehouse", 1, true, 2_000L),
                ProgressionLevelRecord("warden_office", 1, true, 2_000L),
                ProgressionLevelRecord("gate", 1, true, 2_000L)
            )
        )

        val refreshed = addConfirmedBuildingObjectivesAutomatically(profile, 2_100L)
        val automaticBuildingGoals = refreshed.objectives.filter {
            it.domain == ProgressionDomain.BUILDING &&
                it.id.startsWith("building-")
        }

        assertTrue(
            "The global automatic-building-goal count must never exceed three",
            automaticBuildingGoals.size <= 3
        )
    }

    @Test
    fun playerCreatedObjectivesDoNotConsumeAutomaticBuildingObjectiveLimit() {
        val profile = ProgressionPlayerProfile(
            profileId = "manual-goals-do-not-consume-auto-quota",
            objectives = listOf(
                ProgressionObjective("manual-hero", ProgressionDomain.HERO, "hero", 10),
                ProgressionObjective("manual-troops", ProgressionDomain.TROOPS, "troops", 10),
                ProgressionObjective("manual-power", ProgressionDomain.HERO, "player_power", 10),
                ProgressionObjective("player-custom-building-goal", ProgressionDomain.BUILDING, "cell", 9)
            ),
            levels = listOf(
                ProgressionLevelRecord("gate", 1, true, 2_200L),
                ProgressionLevelRecord("warden_office", 1, true, 2_200L)
            )
        )

        val refreshed = addConfirmedBuildingObjectivesAutomatically(profile, 2_300L)

        assertTrue(
            "A manual objective must not consume the automatic-building quota",
            refreshed.objectives.any { it.id == "building-gate-2" }
        )
        assertEquals(4, refreshed.objectives.count { !it.id.startsWith("building-") })
        assertTrue(
            "A player-created building objective must be preserved and must not consume the automatic quota",
            refreshed.objectives.any { it.id == "player-custom-building-goal" }
        )
    }

    @Test
    fun automaticBuildingQuotaFillsOnlyRemainingSlotsAndPreservesExistingGoals() {
        val existingAutomaticGoals = listOf(
            ProgressionObjective("building-lab-3", ProgressionDomain.BUILDING, "lab", 3),
            ProgressionObjective("building-warehouse-2", ProgressionDomain.BUILDING, "warehouse", 2)
        )
        val profile = ProgressionPlayerProfile(
            profileId = "automatic-objective-remaining-slots",
            objectives = existingAutomaticGoals + ProgressionObjective(
                "player-custom-building-goal", ProgressionDomain.BUILDING, "cell", 9
            ),
            levels = listOf(
                ProgressionLevelRecord("gate", 1, true, 2_350L),
                ProgressionLevelRecord("warden_office", 1, true, 2_350L)
            )
        )

        val refreshed = addConfirmedBuildingObjectivesAutomatically(profile, 2_400L)
        val automaticGoals = refreshed.objectives.filter {
            it.domain == ProgressionDomain.BUILDING &&
                it.id == "building-${canonicalProgressionBuildingId(it.targetId)}-${it.targetLevel}"
        }

        assertEquals(3, automaticGoals.size)
        assertTrue(existingAutomaticGoals.all { existing ->
            refreshed.objectives.any { it.id == existing.id }
        })
        assertTrue(refreshed.objectives.any { it.id == "player-custom-building-goal" })
    }

    @Test
    fun dismissingOneBuildingDoesNotBlockAutomaticSuggestionForAnotherBuilding() {
        val profile = ProgressionPlayerProfile(
            profileId = "dismissal-is-isolated-per-building",
            levels = listOf(
                ProgressionLevelRecord("lab", 2, true, 2_400L),
                ProgressionLevelRecord("warden_office", 1, true, 2_400L)
            )
        )
        val withLabGoal = addConfirmedBuildingObjectivesAutomatically(profile, 2_500L)
        val labGoal = withLabGoal.objectives.single { it.targetId == "lab" }
        val dismissedLab = dismissProgressionObjective(withLabGoal, labGoal.id)

        val refreshed = addConfirmedBuildingObjectivesAutomatically(dismissedLab, 2_600L)

        assertTrue(
            "The dismissed lab goal must remain dismissed",
            refreshed.objectives.none { it.targetId == "lab" }
        )
        assertTrue(
            "A different eligible building must still receive its automatic objective",
            refreshed.objectives.any {
                it.domain == ProgressionDomain.BUILDING &&
                    it.targetId == "warden_office" &&
                    it.targetLevel == 2
            }
        )
    }

    @Test
    fun reachedAutomaticBuildingObjectivesDoNotConsumeGlobalQuota() {
        val profile = ProgressionPlayerProfile(
            profileId = "reached-automatic-goals-free-quota",
            objectives = listOf(
                ProgressionObjective("building-lab-3", ProgressionDomain.BUILDING, "lab", 3),
                ProgressionObjective("building-warehouse-2", ProgressionDomain.BUILDING, "warehouse", 2),
                ProgressionObjective("building-warden_office-2", ProgressionDomain.BUILDING, "warden_office", 2)
            ),
            levels = listOf(
                ProgressionLevelRecord("lab", 3, true, 3_000L),
                ProgressionLevelRecord("warehouse", 2, true, 3_000L),
                ProgressionLevelRecord("warden_office", 2, true, 3_000L),
                ProgressionLevelRecord("gate", 1, true, 3_000L)
            )
        )

        val refreshed = addConfirmedBuildingObjectivesAutomatically(profile, 3_100L)

        assertTrue(
            "Three reached automatic goals must not block a new eligible building objective",
            refreshed.objectives.any {
                it.id == "building-gate-2" &&
                    it.domain == ProgressionDomain.BUILDING &&
                    it.targetId == "gate" &&
                    it.targetLevel == 2
            }
        )
        assertTrue(
            "Reached goals must remain visible as history",
            listOf("building-lab-3", "building-warehouse-2", "building-warden_office-2")
                .all { id -> refreshed.objectives.any { it.id == id } }
        )
    }

}

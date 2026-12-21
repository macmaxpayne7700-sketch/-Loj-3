package com.landsofjail.assistant.data

import android.content.Context
import com.landsofjail.assistant.model.ProgressionProfileCodec
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ProgressionProfileStoreIsolationTest {
    private lateinit var context: Context

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
            .edit()
            .remove("progression_profile_player_a")
            .remove("progression_profile_player_b")
            .remove("progression_profile_migrated_player_a")
            .remove("progression_profile_migrated_player_b")
            .commit()
    }

    @Test
    fun sameBuildingAndResourceKeysRemainIsolatedAcrossPersistedProfiles() = runBlocking {
        ProgressionProfileStore.update(context, "player_a") { profile ->
            profile.recordManualLevelValue("warden_office", 14, 100L)
                .recordManualResourceValue("wood", 1_400L, 110L)
        }
        ProgressionProfileStore.update(context, "player_b") { profile ->
            profile.recordManualLevelValue("warden_office", 7, 100L)
                .recordManualResourceValue("wood", 700L, 110L)
        }

        val prefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val playerA = ProgressionProfileCodec.decodeOrNull(
            prefs.getString("progression_profile_player_a", null), "player_a"
        )!!
        val playerB = ProgressionProfileCodec.decodeOrNull(
            prefs.getString("progression_profile_player_b", null), "player_b"
        )!!

        assertEquals(14, playerA.confirmedLevel("warden_office"))
        assertEquals(1_400L, playerA.confirmedStock("wood"))
        assertEquals(7, playerB.confirmedLevel("warden_office"))
        assertEquals(700L, playerB.confirmedStock("wood"))
        assertNotEquals(
            prefs.getString("progression_profile_player_a", null),
            prefs.getString("progression_profile_player_b", null)
        )
    }

    @Test
    fun updateCannotWriteAnotherProfilesSnapshotUnderRequestedProfileKey() = runBlocking {
        val failure = runCatching {
            ProgressionProfileStore.update(context, "player_a") { profile ->
                profile.copy(profileId = "player_b")
            }
        }

        assertTrue(failure.isFailure)
        val prefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        assertEquals(null, prefs.getString("progression_profile_player_a", null))
        assertEquals(null, prefs.getString("progression_profile_player_b", null))
    }

    @Test
    fun saveRejectsOlderSnapshotInsteadOfReplacingNewerProfileData() = runBlocking {
        val latest = ProgressionProfileStore.update(context, "player_a") { profile ->
            profile.recordManualLevelValue("warden_office", 14, 200L)
                .copy(updatedAtEpochMillis = 200L)
        }
        val staleSnapshot = latest.copy(
            updatedAtEpochMillis = 100L,
            levels = emptyList()
        )

        val failure = runCatching {
            ProgressionProfileStore.save(context, staleSnapshot)
        }

        assertTrue(failure.isFailure)
        val persisted = ProgressionProfileCodec.decodeOrNull(
            context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
                .getString("progression_profile_player_a", null),
            "player_a"
        )!!
        assertEquals(14, persisted.confirmedLevel("warden_office"))
        assertEquals(200L, persisted.updatedAtEpochMillis)
    }

    @Test
    fun automaticResourceRefreshUsesLatestProfileAndPreservesManualPrimaryGoal() = runBlocking {
        ProgressionProfileStore.update(context, "player_a") { profile ->
            profile.copy(
                objectives = listOf(
                    com.landsofjail.assistant.model.ProgressionObjective(
                        id = "player-choice",
                        domain = com.landsofjail.assistant.model.ProgressionDomain.RESEARCH,
                        targetId = "main_lab",
                        targetLevel = 12,
                        isPrimary = true,
                        createdAtEpochMillis = 300L
                    )
                ),
                updatedAtEpochMillis = 300L
            )
        }

        // Model the resource/OCR refresh as a store transaction: its transform
        // receives the latest persisted profile, not a Compose snapshot captured earlier.
        ProgressionProfileStore.update(context, "player_a") { latest ->
            latest.copy(
                resourceStocks = listOf(
                    com.landsofjail.assistant.model.PlayerResourceStock(
                        resourceId = "wood",
                        quantity = 1_500L,
                        confirmed = true,
                        updatedAtEpochMillis = 400L
                    )
                ),
                updatedAtEpochMillis = 400L
            )
        }

        val persisted = ProgressionProfileCodec.decodeOrNull(
            context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
                .getString("progression_profile_player_a", null),
            "player_a"
        )!!
        assertEquals("player-choice", persisted.primaryObjective?.id)
        assertEquals(1_500L, persisted.confirmedStock("wood"))
        assertEquals(400L, persisted.updatedAtEpochMillis)
    }

    @Test
    fun saveRejectsChangedSnapshotWithEqualTimestampInsteadOfOverwritingManualPriority() = runBlocking {
        val selected = ProgressionProfileStore.update(context, "player_a") { profile ->
            profile.copy(
                objectives = listOf(
                    com.landsofjail.assistant.model.ProgressionObjective(
                        id = "goal-selected",
                        domain = com.landsofjail.assistant.model.ProgressionDomain.RESEARCH,
                        targetId = "main_lab",
                        targetLevel = 12,
                        isPrimary = true,
                        createdAtEpochMillis = 300L
                    )
                ),
                updatedAtEpochMillis = 300L
            )
        }
        val staleConcurrentSnapshot = selected.copy(
            objectives = listOf(
                selected.objectives.single().copy(isPrimary = false),
                com.landsofjail.assistant.model.ProgressionObjective(
                    id = "goal-stale",
                    domain = com.landsofjail.assistant.model.ProgressionDomain.BUILDING,
                    targetId = "warden_office",
                    targetLevel = 20,
                    isPrimary = true,
                    createdAtEpochMillis = 300L
                )
            )
        )

        val failure = runCatching {
            ProgressionProfileStore.save(context, staleConcurrentSnapshot)
        }

        assertTrue(failure.isFailure)
        val persisted = ProgressionProfileCodec.decodeOrNull(
            context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
                .getString("progression_profile_player_a", null),
            "player_a"
        )!!
        assertEquals("goal-selected", persisted.primaryObjective?.id)
        assertEquals(selected.objectives, persisted.objectives)
        assertEquals(300L, persisted.updatedAtEpochMillis)
    }
    @Test
    fun manualConfirmationAfterAmbiguousCaptureUsesLatestProfileAndPreservesCaptureHistory() = runBlocking {
        val captured = ProgressionProfileStore.update(context, "player_a") { profile ->
            profile.recordCalculatorObservation(
                com.landsofjail.assistant.model.CalculatorFieldObservation(
                    fieldKey = "progression:level:warden_office",
                    value = "18",
                    source = com.landsofjail.assistant.model.CalculatorValueSource.AUTOMATIC_VALIDATED,
                    updatedAtEpochMillis = 500L,
                    confidence = 0.96f,
                    manualOverride = false
                )
            ).recordCalculatorObservation(
                com.landsofjail.assistant.model.CalculatorFieldObservation(
                    fieldKey = "progression:level:warden_office",
                    value = "19",
                    source = com.landsofjail.assistant.model.CalculatorValueSource.AUTOMATIC_VALIDATED,
                    updatedAtEpochMillis = 500L,
                    confidence = 0.96f,
                    manualOverride = false
                )
            ).copy(updatedAtEpochMillis = 500L)
        }
        assertEquals(null, captured.confirmedLevel("warden_office"))

        // Simulate an automatic refresh committing after the UI first rendered
        // the ambiguous capture but before the player taps Confirm.
        ProgressionProfileStore.update(context, "player_a") { latest ->
            latest.copy(
                resourceStocks = listOf(
                    com.landsofjail.assistant.model.PlayerResourceStock(
                        "wood", 1_200L, true, 600L
                    )
                ),
                updatedAtEpochMillis = 600L
            )
        }

        val confirmed = ProgressionProfileStore.update(context, "player_a") { latest ->
            latest.recordManualLevelValue("warden_office", 19, 700L)
                .copy(updatedAtEpochMillis = 700L)
        }

        assertEquals(19, confirmed.confirmedLevel("warden_office"))
        assertEquals(1_200L, confirmed.confirmedStock("wood"))
        assertTrue(confirmed.calculatorObservations.any {
            it.value == "18" && it.updatedAtEpochMillis == 500L
        })
        assertTrue(confirmed.calculatorObservations.any {
            it.value == "19" &&
                it.source == com.landsofjail.assistant.model.CalculatorValueSource.AUTOMATIC_VALIDATED &&
                it.updatedAtEpochMillis == 500L
        })
        assertTrue(confirmed.calculatorObservations.any {
            it.value == "19" &&
                it.source == com.landsofjail.assistant.model.CalculatorValueSource.MANUAL_CONFIRMATION &&
                it.manualOverride &&
                it.updatedAtEpochMillis == 700L
        })
    }

    @Test
    fun manualPrimaryGoalChangeMergesWithLatestAutomaticProfileRefresh() = runBlocking {
        val initial = ProgressionProfileStore.update(context, "player_a") { profile ->
            profile.copy(
                objectives = listOf(
                    com.landsofjail.assistant.model.ProgressionObjective(
                        "goal-a", com.landsofjail.assistant.model.ProgressionDomain.BUILDING,
                        "warden_office", 20, true, 100L
                    ),
                    com.landsofjail.assistant.model.ProgressionObjective(
                        "goal-b", com.landsofjail.assistant.model.ProgressionDomain.RESEARCH,
                        "main_lab", 12, false, 100L
                    )
                ),
                updatedAtEpochMillis = 100L
            )
        }

        // A background refresh commits after the goal list was rendered.
        ProgressionProfileStore.update(context, "player_a") { latest ->
            latest.copy(
                resourceStocks = listOf(
                    com.landsofjail.assistant.model.PlayerResourceStock("wood", 2_000L, true, 200L)
                ),
                updatedAtEpochMillis = 200L
            )
        }

        val selected = ProgressionProfileStore.update(context, "player_a") { latest ->
            latest.copy(
                objectives = com.landsofjail.assistant.model.selectPrimaryProgressionObjective(
                    latest.objectives, "goal-b"
                ),
                updatedAtEpochMillis = 300L
            )
        }

        assertEquals("goal-b", selected.primaryObjective?.id)
        assertEquals(2_000L, selected.confirmedStock("wood"))
        assertEquals(initial.objectives.map { it.id }, selected.objectives.map { it.id })
    }

    @Test
    fun deletingGoalUsesLatestListAndDoesNotDiscardConcurrentProfileChanges() = runBlocking {
        ProgressionProfileStore.update(context, "player_a") { profile ->
            profile.copy(
                objectives = listOf(
                    com.landsofjail.assistant.model.ProgressionObjective(
                        "goal-a", com.landsofjail.assistant.model.ProgressionDomain.BUILDING,
                        "warden_office", 20, true, 100L
                    ),
                    com.landsofjail.assistant.model.ProgressionObjective(
                        "goal-b", com.landsofjail.assistant.model.ProgressionDomain.RESEARCH,
                        "main_lab", 12, false, 100L
                    )
                ),
                updatedAtEpochMillis = 100L
            )
        }
        ProgressionProfileStore.update(context, "player_a") { latest ->
            latest.copy(
                resourceStocks = listOf(
                    com.landsofjail.assistant.model.PlayerResourceStock("food", 900L, true, 200L)
                ),
                updatedAtEpochMillis = 200L
            )
        }

        val deleted = ProgressionProfileStore.update(context, "player_a") { latest ->
            latest.copy(
                objectives = com.landsofjail.assistant.model.removeProgressionObjective(
                    latest.objectives, "goal-a"
                ),
                updatedAtEpochMillis = 300L
            )
        }

        assertEquals(listOf("goal-b"), deleted.objectives.map { it.id })
        assertEquals("goal-b", deleted.primaryObjective?.id)
        assertEquals(900L, deleted.confirmedStock("food"))
    }

    @Test
    fun addingGoalUsesLatestObjectivesAndKeepsExistingPlayerPriority() = runBlocking {
        ProgressionProfileStore.update(context, "player_a") { profile ->
            profile.copy(
                objectives = listOf(
                    com.landsofjail.assistant.model.ProgressionObjective(
                        "player-primary", com.landsofjail.assistant.model.ProgressionDomain.RESEARCH,
                        "main_lab", 15, true, 100L
                    )
                ),
                updatedAtEpochMillis = 100L
            )
        }
        ProgressionProfileStore.update(context, "player_a") { latest ->
            latest.copy(
                resourceStocks = listOf(
                    com.landsofjail.assistant.model.PlayerResourceStock("steel", 400L, true, 200L)
                ),
                updatedAtEpochMillis = 200L
            )
        }

        val added = ProgressionProfileStore.update(context, "player_a") { latest ->
            latest.copy(
                objectives = com.landsofjail.assistant.model.upsertProgressionObjective(
                    latest.objectives,
                    com.landsofjail.assistant.model.ProgressionObjective(
                        "new-goal", com.landsofjail.assistant.model.ProgressionDomain.BUILDING,
                        "gate", 10, createdAtEpochMillis = 300L
                    )
                ),
                updatedAtEpochMillis = 300L
            )
        }

        assertEquals("player-primary", added.primaryObjective?.id)
        assertEquals(setOf("player-primary", "new-goal"), added.objectives.map { it.id }.toSet())
        assertEquals(400L, added.confirmedStock("steel"))
    }

}

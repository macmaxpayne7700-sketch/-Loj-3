package com.landsofjail.assistant.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class CalculatorDataPolicyTest {
    @Test
    fun automaticModeUsesValidatedOrManualValuesButNeverUncertainOcr() {
        val observations = listOf(
            CalculatorFieldObservation(
                "player.power", "100", CalculatorValueSource.AUTOMATIC_UNCERTAIN, 300L
            ),
            CalculatorFieldObservation(
                "player.power", "90", CalculatorValueSource.AUTOMATIC_VALIDATED, 200L
            ),
            CalculatorFieldObservation(
                "player.power", "80", CalculatorValueSource.MANUAL_ENTRY, 100L
            )
        )

        val resolved = CalculatorDataResolver.resolve(
            "player.power", observations, CalculatorDataMode.AUTOMATIC
        )

        assertEquals(CalculatorResolutionStatus.SELECTED, resolved.status)
        assertEquals("90", resolved.value)
    }

    @Test
    fun mixedModeManualOverrideWinsEvenWhenAutomaticObservationIsNewer() {
        val observations = listOf(
            CalculatorFieldObservation(
                "player.power", "120", CalculatorValueSource.AUTOMATIC_VALIDATED, 500L
            ),
            CalculatorFieldObservation(
                "player.power", "100", CalculatorValueSource.MANUAL_CONFIRMATION, 100L
            )
        )

        val resolved = CalculatorDataResolver.resolve(
            "player.power", observations, CalculatorDataMode.MIXED
        )

        assertEquals(CalculatorResolutionStatus.SELECTED, resolved.status)
        assertEquals("100", resolved.value)
        assertTrue(resolved.observation!!.manualOverride)
    }

    @Test
    fun equalTimestampDisagreementIsAConflictNotAnArbitraryChoice() {
        val observations = listOf(
            CalculatorFieldObservation(
                "player.power", "100", CalculatorValueSource.MANUAL_ENTRY, 200L
            ),
            CalculatorFieldObservation(
                "player.power", "110", CalculatorValueSource.AUTOMATIC_VALIDATED, 200L
            )
        )

        val resolved = CalculatorDataResolver.resolve(
            "player.power", observations, CalculatorDataMode.AUTOMATIC
        )

        assertEquals(CalculatorResolutionStatus.CONFLICT, resolved.status)
        assertNull(resolved.value)
    }

    @Test
    fun releasingManualOverrideKeepsHistoryAndAllowsLatestValidatedValueToWin() {
        val observations = listOf(
            CalculatorFieldObservation(
                "player.power", "100", CalculatorValueSource.MANUAL_ENTRY, 100L
            ),
            CalculatorFieldObservation(
                "player.power", "120", CalculatorValueSource.AUTOMATIC_VALIDATED, 500L
            )
        )
        val released = CalculatorDataResolver.releaseManualOverride("player.power", observations)

        assertEquals(2, released.size)
        assertTrue(released.none { it.manualOverride })
        assertEquals(
            "120",
            CalculatorDataResolver.resolve(
                "player.power", released, CalculatorDataMode.MIXED
            ).value
        )
    }

    @Test
    fun duplicateObservationKeepsTheHighestKnownConfidence() {
        val first = CalculatorFieldObservation(
            "player.power", "100", CalculatorValueSource.AUTOMATIC_VALIDATED,
            100L, confidence = 0.6f, manualOverride = false
        )
        val better = first.copy(confidence = 0.95f)
        val weaker = first.copy(confidence = 0.4f)

        val initial = CalculatorObservationHistory.upsert(emptyList(), first)
        val improved = CalculatorObservationHistory.upsert(initial, better)
        val unchanged = CalculatorObservationHistory.upsert(improved, weaker)

        assertEquals(1, improved.size)
        assertEquals(0.95f, improved.single().confidence!!, 0f)
        assertEquals(0.95f, unchanged.single().confidence!!, 0f)
        assertSame(improved, unchanged)
    }

    @Test
    fun duplicateObservationReplacesUnknownConfidenceWithKnownConfidence() {
        val unknown = CalculatorFieldObservation(
            "player.power", "100", CalculatorValueSource.AUTOMATIC_VALIDATED,
            100L, confidence = null, manualOverride = false
        )
        val known = unknown.copy(confidence = 0.8f)

        val initial = CalculatorObservationHistory.upsert(emptyList(), unknown)
        val improved = CalculatorObservationHistory.upsert(initial, known)

        assertEquals(1, improved.size)
        assertEquals(0.8f, improved.single().confidence!!, 0f)
    }

    @Test
    fun upsertCollapsesLegacyExactDuplicatesAndKeepsBestConfidence() {
        val observation = CalculatorFieldObservation(
            "player.power", "100", CalculatorValueSource.AUTOMATIC_VALIDATED,
            100L, confidence = 0.6f, manualOverride = false
        )
        val duplicate = observation.copy(confidence = 0.8f)
        val unrelated = CalculatorFieldObservation(
            "player.level", "20", CalculatorValueSource.MANUAL_ENTRY, 90L
        )

        val result = CalculatorObservationHistory.upsert(
            listOf(observation, unrelated, duplicate),
            observation.copy(confidence = 0.7f)
        )

        assertEquals(2, result.size)
        assertEquals(0.8f, result.single { it.fieldKey == "player.power" }.confidence!!, 0f)
        assertEquals(unrelated, result.single { it.fieldKey == "player.level" })
    }

    @Test
    fun observationHistoryIsIdempotentButRetainsDistinctProvenance() {
        val first = CalculatorFieldObservation(
            "player.power", "100", CalculatorValueSource.MANUAL_ENTRY, 100L
        )
        val same = first.copy()
        val validated = first.copy(
            source = CalculatorValueSource.AUTOMATIC_VALIDATED,
            manualOverride = false
        )
        val once = CalculatorObservationHistory.upsert(emptyList(), first)
        val twice = CalculatorObservationHistory.upsert(once, same)
        val withValidated = CalculatorObservationHistory.upsert(twice, validated)

        assertSame(once, twice)
        assertEquals(2, withValidated.size)
        assertTrue(withValidated.any { it.source == CalculatorValueSource.MANUAL_ENTRY })
        assertTrue(withValidated.any { it.source == CalculatorValueSource.AUTOMATIC_VALIDATED })
    }
}

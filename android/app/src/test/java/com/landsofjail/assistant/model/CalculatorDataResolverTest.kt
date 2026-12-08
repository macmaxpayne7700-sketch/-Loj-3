package com.landsofjail.assistant.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class CalculatorDataResolverTest {
    private fun value(
        text: String,
        source: CalculatorValueSource,
        time: Long,
        override: Boolean = source == CalculatorValueSource.MANUAL_ENTRY ||
            source == CalculatorValueSource.MANUAL_CONFIRMATION
    ) = CalculatorFieldObservation(
        fieldKey = "research:steel",
        value = text,
        source = source,
        updatedAtEpochMillis = time,
        confidence = if (source == CalculatorValueSource.AUTOMATIC_VALIDATED) 0.98f else null,
        manualOverride = override
    )

    @Test
    fun manualModeIgnoresEveryAutomaticObservation() {
        val records = listOf(
            value("120", CalculatorValueSource.AUTOMATIC_VALIDATED, 20, false),
            value("100", CalculatorValueSource.MANUAL_ENTRY, 10)
        )
        assertEquals("100", CalculatorDataResolver.resolve("research:steel", records, CalculatorDataMode.MANUAL).value)
    }

    @Test
    fun manualModeDoesNotPromoteUncertainCapture() {
        val records = listOf(value("120", CalculatorValueSource.AUTOMATIC_UNCERTAIN, 20, false))
        val result = CalculatorDataResolver.resolve("research:steel", records, CalculatorDataMode.MANUAL)
        assertEquals(CalculatorResolutionStatus.UNKNOWN, result.status)
        assertNull(result.value)
    }

    @Test
    fun automaticModeSelectsNewestValidatedObservation() {
        val records = listOf(
            value("100", CalculatorValueSource.AUTOMATIC_VALIDATED, 10, false),
            value("120", CalculatorValueSource.AUTOMATIC_VALIDATED, 20, false)
        )
        assertEquals("120", CalculatorDataResolver.resolve("research:steel", records, CalculatorDataMode.AUTOMATIC).value)
    }

    @Test
    fun automaticModeStillAllowsManualCorrections() {
        val records = listOf(
            value("120", CalculatorValueSource.AUTOMATIC_VALIDATED, 20, false),
            value("110", CalculatorValueSource.MANUAL_CONFIRMATION, 10)
        )
        assertEquals("120", CalculatorDataResolver.resolve("research:steel", records, CalculatorDataMode.AUTOMATIC).value)
    }

    @Test
    fun mixedModeManualOverrideWinsOverNewerCapture() {
        val records = listOf(
            value("100", CalculatorValueSource.MANUAL_ENTRY, 10),
            value("130", CalculatorValueSource.AUTOMATIC_VALIDATED, 30, false)
        )
        assertEquals("100", CalculatorDataResolver.resolve("research:steel", records, CalculatorDataMode.MIXED).value)
    }

    @Test
    fun mixedModeCaptureFillsUnknownField() {
        val records = listOf(value("130", CalculatorValueSource.AUTOMATIC_VALIDATED, 30, false))
        assertEquals("130", CalculatorDataResolver.resolve("research:steel", records, CalculatorDataMode.MIXED).value)
    }

    @Test
    fun equalTimestampDisagreementIsConflict() {
        val records = listOf(
            value("100", CalculatorValueSource.AUTOMATIC_VALIDATED, 30, false),
            value("130", CalculatorValueSource.AUTOMATIC_VALIDATED, 30, false)
        )
        assertEquals(CalculatorResolutionStatus.CONFLICT,
            CalculatorDataResolver.resolve("research:steel", records, CalculatorDataMode.AUTOMATIC).status)
    }

    @Test
    fun explicitResetReleasesOverrideWithoutDeletingHistory() {
        val manual = value("100", CalculatorValueSource.MANUAL_ENTRY, 10)
        val captured = value("130", CalculatorValueSource.AUTOMATIC_VALIDATED, 30, false)
        val original = listOf(manual, captured)
        val reset = CalculatorDataResolver.releaseManualOverride("research:steel", original)
        assertEquals(2, reset.size)
        assertEquals("100", original.first().value)
        assertEquals("130", CalculatorDataResolver.resolve("research:steel", reset, CalculatorDataMode.MIXED).value)
    }

    @Test
    fun modeChangesDoNotMutateObservationHistory() {
        val records = listOf(
            value("100", CalculatorValueSource.MANUAL_ENTRY, 10),
            value("130", CalculatorValueSource.AUTOMATIC_UNCERTAIN, 30, false)
        )
        CalculatorDataResolver.resolve("research:steel", records, CalculatorDataMode.MANUAL)
        CalculatorDataResolver.resolve("research:steel", records, CalculatorDataMode.AUTOMATIC)
        assertEquals(2, records.size)
        assertEquals(CalculatorValueSource.AUTOMATIC_UNCERTAIN, records.last().source)
    }

    @Test
    fun profilesCanResolveIndependentFieldKeys() {
        val records = listOf(
            CalculatorFieldObservation("player-a:research:steel", "100", CalculatorValueSource.MANUAL_ENTRY, 10),
            CalculatorFieldObservation("player-b:research:steel", "150", CalculatorValueSource.MANUAL_ENTRY, 10)
        )
        assertEquals("100", CalculatorDataResolver.resolve("player-a:research:steel", records, CalculatorDataMode.MIXED).value)
        assertEquals("150", CalculatorDataResolver.resolve("player-b:research:steel", records, CalculatorDataMode.MIXED).value)
    }
}

package com.landsofjail.assistant.ocr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class OcrLegacySafetyRegressionTest {
    @Test
    fun namedResourceAmountIsNotPromotedToPlayerPower() {
        val result = LandsOfJailOcrParser.parseLocalOcrText("Food 8,450,120")

        assertEquals(8_450_120.0, result.resources.single().quantiteNumerique!!, 0.0)
        assertNull(result.power?.puissanceTotaleNumerique)
    }

    @Test
    fun eliminationCounterContextBlocksUnlabelledPowerGuess() {
        val result = LandsOfJailOcrParser.parseLocalOcrText(
            "504.5M\nEliminations · 2M"
        )

        assertNull(result.power?.puissanceTotaleNumerique)
    }

    @Test
    fun explicitPowerLabelStillParsesWhenOtherCountersArePresent() {
        val result = LandsOfJailOcrParser.parseLocalOcrText(
            "Power: 504.5M\nFood: 8,450,120\nEliminations · 2M"
        )

        assertNotNull(result.power)
        assertEquals("504.5M", result.power?.puissanceTotaleTexte)
        assertEquals(504_500_000L, result.power?.puissanceTotaleNumerique)
        assertEquals(8_450_120.0, result.resources.single().quantiteNumerique!!, 0.0)
    }

    @Test
    fun standaloneTopHudNumberRemainsExplicitlyUncertain() {
        val result = LandsOfJailOcrParser.parseLocalOcrText("Player Profile\n12.4M")

        assertEquals(12_400_000L, result.power?.puissanceTotaleNumerique)
        assertEquals(true, result.power?.incertain)
    }
    @Test
    fun outOfMemoryAndNativeLinkageFailuresAreNeverDowngradedToPartialOcr() {
        assertEquals(true, shouldRethrowFatalOcrError(OutOfMemoryError("memory")))
        assertEquals(true, shouldRethrowFatalOcrError(LinkageError("native runtime")))
        assertEquals(false, shouldRethrowFatalOcrError(IllegalStateException("optional OCR unavailable")))
    }

}

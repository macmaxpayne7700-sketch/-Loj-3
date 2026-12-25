package com.landsofjail.assistant.model

import org.junit.Assert.assertEquals
import org.junit.Test

class PowerMetricMergeTest {
    @Test
    fun uncertainCaptureCannotReplaceReviewedPower() {
        val reviewed = PowerMetric("12.4M", 12_400_000L, "18", incertain = false)
        val uncertain = PowerMetric("8.1M", 8_100_000L, "16", incertain = true)

        assertEquals(reviewed, mergePowerMetric(reviewed, uncertain))
    }

    @Test
    fun tacticalPowerTextIsUnavailableForUncertainCapture() {
        assertEquals(null, trustedPowerText(PowerMetric("8.1M", 8_100_000L, incertain = true)))
    }

    @Test
    fun tacticalPowerTextUsesOnlyReviewedNonBlankValue() {
        assertEquals("12.4M", trustedPowerText(PowerMetric(" 12.4M ", 12_400_000L)))
        assertEquals(null, trustedPowerText(PowerMetric("   ", incertain = false)))
        assertEquals(null, trustedPowerText(null))
    }

    @Test
    fun trustedButUnparseableIncomingPowerCannotEraseLastTrustedTotal() {
        val previous = PowerMetric("13.2M", 13_200_000L, "18", incertain = false)
        val incoming = PowerMetric("unreadable", null, "19", incertain = false)

        val merged = mergePowerMetric(previous, incoming)

        assertEquals("13.2M", merged.puissanceTotaleTexte)
        assertEquals(13_200_000L, merged.puissanceTotaleNumerique)
        assertEquals("19", merged.niveauPrisonOuQG)
    }

    @Test
    fun trustedCaptureUpdatesPowerAndRetainsFieldsNotVisibleOnScreen() {
        val previous = PowerMetric("12.4M", 12_400_000L, "18", incertain = false)
        val fresh = PowerMetric("13.2M", 13_200_000L, null, incertain = false)

        val merged = mergePowerMetric(previous, fresh)

        assertEquals("13.2M", merged.puissanceTotaleTexte)
        assertEquals(13_200_000L, merged.puissanceTotaleNumerique)
        assertEquals("18", merged.niveauPrisonOuQG)
        assertEquals(false, merged.incertain)
    }
}

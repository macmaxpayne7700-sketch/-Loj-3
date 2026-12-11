package com.landsofjail.assistant.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenshotBitmapDecoderTest {
    @Test
    fun smallScreenshotsAreDecodedAtFullResolution() {
        assertEquals(1, screenshotDecodeSampleSize(1440, 3200))
    }

    @Test
    fun oversizedScreenshotsAreDownsampledBelowPixelAndDimensionLimits() {
        val sample = screenshotDecodeSampleSize(12000, 9000)
        assertTruePowerOfTwo(sample)
        assertTrue((12000L / sample) * (9000L / sample) <= 12_000_000L)
        assertTrue(12000 / sample <= 4096)
        assertTrue(9000 / sample <= 4096)
    }

    @Test
    fun extremePanoramaIsDownsampledEvenWhenPixelCountIsModerate() {
        val sample = screenshotDecodeSampleSize(20000, 500)
        assertTruePowerOfTwo(sample)
        assertTrue(20000 / sample <= 4096)
    }

    @Test
    fun invalidDimensionsAreRejected() {
        assertTrue(runCatching { screenshotDecodeSampleSize(0, 100) }.exceptionOrNull() is IllegalArgumentException)
        assertTrue(runCatching { screenshotDecodeSampleSize(100, -1) }.exceptionOrNull() is IllegalArgumentException)
    }

    private fun assertTruePowerOfTwo(value: Int) {
        assertTrue(value > 0 && (value and (value - 1)) == 0)
    }
}

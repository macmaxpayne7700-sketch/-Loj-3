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
        assertTrue(ceilDiv(12000, sample) * ceilDiv(9000, sample) <= 12_000_000L)
        assertTrue(ceilDiv(12000, sample) <= 4096L)
        assertTrue(ceilDiv(9000, sample) <= 4096L)
    }

    @Test
    fun extremePanoramaIsDownsampledEvenWhenPixelCountIsModerate() {
        val sample = screenshotDecodeSampleSize(20000, 500)
        assertTruePowerOfTwo(sample)
        assertTrue(ceilDiv(20000, sample) <= 4096L)
    }

    @Test
    fun dimensionsJustAboveLimitUseCeilingRatherThanFloorDivision() {
        val sample = screenshotDecodeSampleSize(
            width = 8193,
            height = 1,
            maxPixels = Long.MAX_VALUE,
            maxDimension = 4096
        )
        assertEquals(4, sample)
        assertTrue(ceilDiv(8193, sample) <= 4096L)
    }

    @Test
    fun pixelLimitUsesRoundedUpDecodedDimensions() {
        val sample = screenshotDecodeSampleSize(
            width = 4001,
            height = 3001,
            maxPixels = 3_000_000L,
            maxDimension = 10_000
        )
        assertTrue(ceilDiv(4001, sample) * ceilDiv(3001, sample) <= 3_000_000L)
    }

    @Test
    fun invalidDimensionsAreRejected() {
        assertTrue(runCatching { screenshotDecodeSampleSize(0, 100) }.exceptionOrNull() is IllegalArgumentException)
        assertTrue(runCatching { screenshotDecodeSampleSize(100, -1) }.exceptionOrNull() is IllegalArgumentException)
    }

    private fun ceilDiv(value: Int, divisor: Int): Long =
        (value.toLong() + divisor.toLong() - 1L) / divisor.toLong()

    private fun assertTruePowerOfTwo(value: Int) {
        assertTrue(value > 0 && (value and (value - 1)) == 0)
    }
}

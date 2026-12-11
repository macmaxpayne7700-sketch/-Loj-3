package com.landsofjail.assistant.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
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
        assert((12000 / sample) * (9000 / sample) <= 12_000_000L)
        assert(12000 / sample <= 4096)
        assert(9000 / sample <= 4096)
    }

    @Test
    fun extremePanoramaIsDownsampledEvenWhenPixelCountIsModerate() {
        val sample = screenshotDecodeSampleSize(20000, 500)
        assertTruePowerOfTwo(sample)
        assert(20000 / sample <= 4096)
    }

    @Test
    fun invalidDimensionsAreRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            screenshotDecodeSampleSize(0, 100)
        }
        assertThrows(IllegalArgumentException::class.java) {
            screenshotDecodeSampleSize(100, -1)
        }
    }

    private fun assertTruePowerOfTwo(value: Int) {
        assert(value > 0 && value and (value - 1) == 0)
    }
}

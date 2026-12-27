package com.landsofjail.assistant.ui

import android.graphics.Bitmap
import android.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ScreenshotExifNormalizationTest {
    @Test
    fun orientationWithoutRotationOrMirrorKeepsOriginalBitmap() {
        val source = Bitmap.createBitmap(2, 1, Bitmap.Config.ARGB_8888)
        assertSame(source, normalizeScreenshotBitmap(source, 0, false))
        assertTrue(!source.isRecycled)
        source.recycle()
    }

    @Test
    fun quarterTurnSwapsBitmapDimensions() {
        val source = Bitmap.createBitmap(2, 3, Bitmap.Config.ARGB_8888)
        val normalized = normalizeScreenshotBitmap(source, 90, false)
        assertEquals(3, normalized.width)
        assertEquals(2, normalized.height)
        if (normalized !== source) assertTrue(source.isRecycled)
        normalized.recycle()
    }

    @Test
    fun mirroredOrientationReversesHorizontalPixels() {
        val source = Bitmap.createBitmap(2, 1, Bitmap.Config.ARGB_8888)
        source.setPixel(0, 0, Color.RED)
        source.setPixel(1, 0, Color.BLUE)

        val normalized = normalizeScreenshotBitmap(source, 0, true)
        assertEquals(Color.BLUE, normalized.getPixel(0, 0))
        assertEquals(Color.RED, normalized.getPixel(1, 0))
        if (normalized !== source) assertTrue(source.isRecycled)
        normalized.recycle()
    }

    @Test
    fun mirroredQuarterTurnAlsoSwapsDimensions() {
        val source = Bitmap.createBitmap(2, 3, Bitmap.Config.ARGB_8888)
        val normalized = normalizeScreenshotBitmap(source, 90, true)
        assertEquals(3, normalized.width)
        assertEquals(2, normalized.height)
        normalized.recycle()
    }
}

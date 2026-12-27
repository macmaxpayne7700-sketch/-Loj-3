package com.landsofjail.assistant.ocr

import android.graphics.Bitmap
import android.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class OcrImagePreprocessorRegressionTest {

    @Test
    fun enhancedOcrCarriesExactRoundedScaleForImagesAbove1600Pixels() {
        val source = Bitmap.createBitmap(1_801, 901, Bitmap.Config.ARGB_8888)
        try {
            val enhanced = OcrImagePreprocessor.enhanceForOcrWithTransform(source)
            try {
                assertEquals(2_400, enhanced.processedWidth)
                assertEquals(1_201, enhanced.processedHeight)
                assertEquals(
                    enhanced.processedWidth.toFloat() / source.width,
                    enhanced.scaleX,
                    0f
                )
                assertEquals(
                    enhanced.processedHeight.toFloat() / source.height,
                    enhanced.scaleY,
                    0f
                )
                val mapped = OcrImagePreprocessor.mapBoxesToOriginal(
                    listOf(OcrTextBox("anchor", 1_200, 600, 2_400, 1_201)),
                    enhanced
                )
                assertEquals(
                    listOf(OcrTextBox("anchor", 901, 450, 1_801, 901)),
                    mapped
                )
            } finally {
                enhanced.bitmap.recycle()
            }
        } finally {
            source.recycle()
        }
    }

    @Test
    fun allCoordinateMappingPathsPreserveWordLineAndBlockGranularity() {
        val source = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888)
        val cropBitmap = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
        try {
            val boxes = OcrTextGranularity.values().mapIndexed { index, granularity ->
                OcrTextBox("box-$index", 12, 18, 60, 90, granularity)
            }
            val cropMapped = OcrImagePreprocessor.mapPowerBadgeBoxesToOriginal(
                boxes,
                PowerBadgeOcrCrop(cropBitmap, 5, 7, 3f)
            )
            val enhancedMapped = OcrImagePreprocessor.mapBoxesToOriginal(
                boxes,
                EnhancedOcrBitmap(source, 100, 100, 150, 150)
            )
            val legacyMapped = OcrImagePreprocessor.mapBoxesToOriginal(boxes, 2f)

            assertEquals(boxes.map { it.granularity }, cropMapped.map { it.granularity })
            assertEquals(boxes.map { it.granularity }, enhancedMapped.map { it.granularity })
            assertEquals(boxes.map { it.granularity }, legacyMapped.map { it.granularity })
        } finally {
            cropBitmap.recycle()
            source.recycle()
        }
    }

    @Test
    fun powerBadgeScanPixelCountRejectsOverflowAndOversizedAreas() {
        assertEquals(6, boundedPowerBadgeScanPixelCount(2, 3))
        assertEquals(null, boundedPowerBadgeScanPixelCount(0, 3))
        assertEquals(null, boundedPowerBadgeScanPixelCount(1_000, 301))
        assertEquals(null, boundedPowerBadgeScanPixelCount(Int.MAX_VALUE, 2))
    }



    @Test
    fun powerBadgeBoxMappingRejectsNonPositiveOrNonFiniteScaleFactors() {
        val bitmap = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
        try {
            val boxes = listOf(OcrTextBox("123", 3, 6, 30, 60))
            listOf(0f, -1f, Float.NaN, Float.POSITIVE_INFINITY).forEach { scale ->
                val crop = PowerBadgeOcrCrop(bitmap, 10, 20, scale)
                try {
                    OcrImagePreprocessor.mapPowerBadgeBoxesToOriginal(boxes, crop)
                    throw AssertionError("Expected invalid scale factor $scale to be rejected")
                } catch (_: IllegalArgumentException) {
                    // Expected: invalid crop geometry must never produce misleading coordinates.
                }
            }
        } finally {
            bitmap.recycle()
        }
    }

    @Test
    fun powerBadgeBoxMappingUsesValidatedCropScaleAndOrigin() {
        val bitmap = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
        try {
            val crop = PowerBadgeOcrCrop(bitmap, 100, 200, 3f)
            val mapped = OcrImagePreprocessor.mapPowerBadgeBoxesToOriginal(
                listOf(OcrTextBox("123", 3, 6, 30, 60)),
                crop
            )
            assertEquals(listOf(OcrTextBox("123", 101, 202, 110, 220)), mapped)
        } finally {
            bitmap.recycle()
        }
    }

    @Test
    fun powerBadgeCropRejectsMalformedOrOutOfBoundsVipGeometry() {
        val source = Bitmap.createBitmap(720, 400, Bitmap.Config.ARGB_8888)
        try {
            val invalidBoxes = listOf(
                OcrTextBox("VIP", 800, 100, 850, 130),
                OcrTextBox("VIP", -20, 100, 30, 130),
                OcrTextBox("VIP", 330, -10, 380, 30),
                OcrTextBox("VIP", 330, 100, 380, 450),
                OcrTextBox("VIP", 330, 100, 320, 130),
                OcrTextBox("VIP", 330, 130, 380, 100),
                OcrTextBox("VIP", Int.MIN_VALUE, Int.MIN_VALUE, Int.MAX_VALUE, Int.MAX_VALUE)
            )
            invalidBoxes.forEach { box ->
                assertEquals(null, OcrImagePreprocessor.createHomePowerBadgeCrop(source, box))
            }
        } finally {
            source.recycle()
        }
    }

    @Test
    fun powerCropKeepsPaleRightEdgeAndRejectsBlueBackgroundAsWhiteInk() {
        val source = Bitmap.createBitmap(720, 400, Bitmap.Config.ARGB_8888)
        try {
            source.eraseColor(Color.BLACK)

            for (x in 100 until 291) {
                for (y in 90 until 141) source.setPixel(x, y, Color.rgb(80, 130, 220))
            }
            for (x in 291 until 328) {
                for (y in 90 until 141) source.setPixel(x, y, Color.rgb(222, 232, 248))
            }
            for (x in 260 until 281) {
                for (y in 104 until 127) source.setPixel(x, y, Color.WHITE)
            }

            val crop = OcrImagePreprocessor.createHomePowerBadgeCrop(
                source,
                OcrTextBox("VIP4", 330, 100, 380, 130)
            )
            assertNotNull("Le crop du badge doit être détecté", crop)
            val badgeCrop = crop ?: error("Le crop du badge doit être détecté")
            try {
                assertEquals(555, badgeCrop.bitmap.width)
                val paleGradientPixel = badgeCrop.bitmap.getPixel(
                    (310 - badgeCrop.sourceLeft) * 3,
                    (115 - badgeCrop.sourceTop) * 3
                )
                val whiteDigitPixel = badgeCrop.bitmap.getPixel(
                    (270 - badgeCrop.sourceLeft) * 3,
                    (115 - badgeCrop.sourceTop) * 3
                )
                assertEquals("Le dégradé bleu pâle doit rester du papier blanc", Color.WHITE, paleGradientPixel)
                assertEquals("Les chiffres blancs doivent devenir de l'encre noire", Color.BLACK, whiteDigitPixel)
            } finally {
                badgeCrop.bitmap.recycle()
            }
        } finally {
            source.recycle()
        }
    }
}

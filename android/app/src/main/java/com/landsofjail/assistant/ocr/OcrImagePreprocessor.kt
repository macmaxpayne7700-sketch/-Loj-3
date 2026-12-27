package com.landsofjail.assistant.ocr

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Rect
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * Prepares a second OCR pass for small or low-contrast game UI text.
 *
 * The original screenshot is always kept as the primary source. The enhanced
 * bitmap is an OCR aid only: all returned coordinates are mapped back to the
 * original screenshot before they are merged with the primary OCR result.
 */
data class EnhancedOcrBitmap(
    val bitmap: Bitmap,
    val sourceWidth: Int,
    val sourceHeight: Int,
    val processedWidth: Int,
    val processedHeight: Int
) {
    // Derive the transform from the actual rounded bitmap dimensions. The
    // nominal scale can differ slightly on each axis after ceil() rounding.
    val scaleX: Float get() = processedWidth.toFloat() / sourceWidth
    val scaleY: Float get() = processedHeight.toFloat() / sourceHeight
}

data class PowerBadgeOcrCrop(
    val bitmap: Bitmap,
    val sourceLeft: Int,
    val sourceTop: Int,
    val scaleFactor: Float
)

internal fun boundedPowerBadgeScanPixelCount(width: Int, height: Int): Int? {
    if (width <= 0 || height <= 0) return null
    val count = try {
        Math.multiplyExact(width, height)
    } catch (_: ArithmeticException) {
        return null
    }
    // This scan is optional OCR assistance. Skip unusually large areas rather
    // than allocate a multi-megabyte pixel array on memory-constrained devices.
    return count.takeIf { it <= 300_000 }
}

object OcrImagePreprocessor {
    const val UPSCALE_FACTOR = 1.5f
    const val POWER_BADGE_UPSCALE_FACTOR = 3f

    /**
     * Isolates the blue home-screen power pill immediately left of the VIP label.
     * The fist icon is deliberately excluded; only the right-hand number area is
     * enlarged and thresholded for a dedicated OCR pass.
     */
    fun createHomePowerBadgeCrop(source: Bitmap, vip: OcrTextBox): PowerBadgeOcrCrop? {
        if (source.width <= 1 || source.height <= 1) return null
        // OCR boxes can be malformed or partially outside the bitmap. Validate the
        // complete VIP rectangle before arithmetic/coerceIn so invalid geometry
        // skips this optional pass instead of throwing (or overflowing Int math).
        if (vip.left !in 1 until source.width ||
            vip.top !in 0 until source.height ||
            vip.right <= vip.left || vip.right > source.width ||
            vip.bottom <= vip.top || vip.bottom > source.height
        ) return null
        val vipHeight = (vip.bottom - vip.top).coerceAtLeast(1)
        val top = (vip.top - vipHeight / 3).coerceIn(0, source.height - 1)
        val bottom = (vip.bottom + vipHeight / 3).coerceIn(top + 1, source.height)
        val scanLeft = (vip.left - source.width * 0.48f).toInt().coerceAtLeast(0)
        val scanRight = vip.left.coerceIn(scanLeft + 1, source.width)
        val sampleStep = maxOf(1, (bottom - top) / 9)
        val sampleYs = (top until bottom step sampleStep).toList()
        val xStep = maxOf(1, source.width / 1200)
        val scanWidth = scanRight - scanLeft
        val scanHeight = bottom - top
        val scanPixelCount = boundedPowerBadgeScanPixelCount(scanWidth, scanHeight) ?: return null
        val scanPixels = IntArray(scanPixelCount)
        source.getPixels(scanPixels, 0, scanWidth, scanLeft, top, scanWidth, scanHeight)
        val blueColumns = mutableListOf<Int>()

        for (x in scanLeft until scanRight step xStep) {
            val localX = x - scanLeft
            val blueSamples = sampleYs.count { y ->
                val pixel = scanPixels[(y - top) * scanWidth + localX]
                val red = Color.red(pixel)
                val green = Color.green(pixel)
                val blue = Color.blue(pixel)
                blue >= 70 && blue - red >= 28 && blue >= green * 0.88
            }
            if (blueSamples >= maxOf(2, (sampleYs.size * 0.30f).toInt())) {
                blueColumns += x
            }
        }
        if (blueColumns.isEmpty()) return null

        // Keep the contiguous blue run nearest VIP; unrelated blue UI elements
        // farther left (avatar, buttons) cannot be mistaken for this pill.
        val runs = mutableListOf<IntRange>()
        var runStart = blueColumns.first()
        var previous = runStart
        for (x in blueColumns.drop(1)) {
            if (x - previous > xStep * 4) {
                runs += runStart..previous
                runStart = x
            }
            previous = x
        }
        runs += runStart..previous
        val pill = runs.lastOrNull { it.last >= vip.left - source.width * 0.06f && it.last - it.first >= source.width * 0.07f }
            ?: return null
        val pillWidth = pill.last - pill.first
        if (pillWidth < 45 || pillWidth > source.width * 0.48f) return null

        val cropLeft = (pill.first + pillWidth * 0.24f).toInt().coerceAtMost(pill.last - 12)
        // The blue gradient can become too pale for the colour scan near the
        // right edge. VIP is a stronger geometric boundary: include everything
        // up to just before it so the final power digits are never clipped.
        val cropRight = scanRight.coerceIn(cropLeft + 1, source.width)
        val cropWidth = cropRight - cropLeft
        val cropHeight = bottom - top
        if (cropWidth < 24 || cropHeight < 8) return null

        val scale = POWER_BADGE_UPSCALE_FACTOR
        val outWidth = (cropWidth * scale).toInt().coerceAtLeast(1)
        val outHeight = (cropHeight * scale).toInt().coerceAtLeast(1)
        // Bilinear enlargement preserves antialiased strokes before thresholding.
        // Work on the small badge crop only; never resample the full screenshot here.
        val sourceCrop = Bitmap.createBitmap(source, cropLeft, top, cropWidth, cropHeight)
        val sourcePixels: IntArray
        val scaledCrop = try {
            Bitmap.createScaledBitmap(sourceCrop, outWidth, outHeight, true)
        } finally {
            // createScaledBitmap may throw; the crop is always locally owned.
            if (!sourceCrop.isRecycled) sourceCrop.recycle()
        }
        try {
            sourcePixels = IntArray(Math.multiplyExact(outWidth, outHeight))
            scaledCrop.getPixels(sourcePixels, 0, outWidth, 0, 0, outWidth, outHeight)
        } finally {
            // Release the enlarged native bitmap even if allocation or pixel copy fails.
            if (!scaledCrop.isRecycled) scaledCrop.recycle()
        }

        val outputPixels = IntArray(sourcePixels.size)
        for (index in sourcePixels.indices) {
            val pixel = sourcePixels[index]
            val red = Color.red(pixel)
            val green = Color.green(pixel)
            val blue = Color.blue(pixel)
            val saturation = maxOf(red, green, blue) - minOf(red, green, blue)
            // Keep the conservative colour test for now: a looser global threshold
            // would turn the pale-blue gradient into false black strokes.
            val ink = red >= 195 && green >= 195 && blue >= 200 && saturation <= 18
            outputPixels[index] = if (ink) Color.BLACK else Color.WHITE
        }
        val thresholded = Bitmap.createBitmap(outWidth, outHeight, Bitmap.Config.ARGB_8888)
        try {
            thresholded.setPixels(outputPixels, 0, outWidth, 0, 0, outWidth, outHeight)
            return PowerBadgeOcrCrop(thresholded, cropLeft, top, scale)
        } catch (failure: Throwable) {
            if (!thresholded.isRecycled) thresholded.recycle()
            throw failure
        }
    }

    fun mapPowerBadgeBoxesToOriginal(
        boxes: List<OcrTextBox>,
        crop: PowerBadgeOcrCrop
    ): List<OcrTextBox> {
        require(crop.scaleFactor > 0f && crop.scaleFactor.isFinite())
        return boxes.map { box ->
        OcrTextBox(
            text = box.text,
            left = crop.sourceLeft + (box.left / crop.scaleFactor).roundToInt(),
            top = crop.sourceTop + (box.top / crop.scaleFactor).roundToInt(),
            right = crop.sourceLeft + (box.right / crop.scaleFactor).roundToInt(),
            bottom = crop.sourceTop + (box.bottom / crop.scaleFactor).roundToInt(),
            granularity = box.granularity
        )
        }
    }

    fun enhanceForOcr(source: Bitmap): Bitmap = enhanceForOcrWithTransform(source).bitmap

    fun enhanceForOcrWithTransform(source: Bitmap): EnhancedOcrBitmap {
        require(source.width > 0 && source.height > 0)
        // Keep the helper bitmap bounded to at most 2400 px on its longest side.
        // The caller skips this second pass for larger screenshots, preserving their
        // original resolution and avoiding a second full-size allocation.
        val maxDimension = maxOf(source.width, source.height)
        val boundedScale = minOf(UPSCALE_FACTOR, 2400f / maxDimension)
        val width = ceil(source.width * boundedScale).toInt().coerceAtLeast(1)
        val height = ceil(source.height * boundedScale).toInt().coerceAtLeast(1)
        val enhanced = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        try {
            val grayscale = ColorMatrix().apply { setSaturation(0f) }
            val contrast = 1.18f
            val offset = 128f * (1f - contrast)
            val contrastMatrix = ColorMatrix(
                floatArrayOf(
                    contrast, 0f, 0f, 0f, offset,
                    0f, contrast, 0f, 0f, offset,
                    0f, 0f, contrast, 0f, offset,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            grayscale.postConcat(contrastMatrix)

            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                colorFilter = ColorMatrixColorFilter(grayscale)
            }
            Canvas(enhanced).drawBitmap(
                source,
                null,
                Rect(0, 0, width, height),
                paint
            )
            return EnhancedOcrBitmap(
                bitmap = enhanced,
                sourceWidth = source.width,
                sourceHeight = source.height,
                processedWidth = width,
                processedHeight = height
            )
        } catch (failure: Throwable) {
            // If preprocessing fails before ownership reaches the caller, release
            // the allocation here instead of leaking a full-size native bitmap.
            if (!enhanced.isRecycled) enhanced.recycle()
            throw failure
        }
    }

    /** Map geometry using the exact dimensions of the bitmap actually processed. */
    fun mapBoxesToOriginal(
        boxes: List<OcrTextBox>,
        enhanced: EnhancedOcrBitmap
    ): List<OcrTextBox> {
        require(enhanced.sourceWidth > 0 && enhanced.sourceHeight > 0)
        require(enhanced.processedWidth > 0 && enhanced.processedHeight > 0)
        return boxes.map { box ->
            OcrTextBox(
                text = box.text,
                left = (box.left / enhanced.scaleX).roundToInt(),
                top = (box.top / enhanced.scaleY).roundToInt(),
                right = (box.right / enhanced.scaleX).roundToInt(),
                bottom = (box.bottom / enhanced.scaleY).roundToInt(),
                granularity = box.granularity
            )
        }
    }

    /** Convert OCR boxes from the enlarged bitmap back to source-image pixels. */
    fun mapBoxesToOriginal(
        boxes: List<OcrTextBox>,
        scaleFactor: Float = UPSCALE_FACTOR
    ): List<OcrTextBox> {
        require(scaleFactor > 0f && scaleFactor.isFinite())
        return boxes.map { box ->
            OcrTextBox(
                text = box.text,
                left = (box.left / scaleFactor).roundToInt(),
                top = (box.top / scaleFactor).roundToInt(),
                right = (box.right / scaleFactor).roundToInt(),
                bottom = (box.bottom / scaleFactor).roundToInt(),
                granularity = box.granularity
            )
        }
    }
}

package com.landsofjail.assistant.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.net.Uri
import androidx.exifinterface.media.ExifInterface

private const val MAX_SCREENSHOT_DECODE_PIXELS = 12_000_000L
private const val MAX_SCREENSHOT_DECODE_DIMENSION = 4096

/** Calculates a power-of-two sample size before allocating a decoded screenshot bitmap. */
internal fun screenshotDecodeSampleSize(
    width: Int,
    height: Int,
    maxPixels: Long = MAX_SCREENSHOT_DECODE_PIXELS,
    maxDimension: Int = MAX_SCREENSHOT_DECODE_DIMENSION
): Int {
    require(width > 0 && height > 0) { "Dimensions d'image invalides." }
    require(maxPixels > 0L && maxDimension > 0)
    var sample = 1
    while (true) {
        val divisor = sample.toLong()
        // BitmapFactory may round sampled dimensions up, so floor division can
        // underestimate both the decoded side lengths and total pixel count.
        val sampledWidth = (width.toLong() + divisor - 1L) / divisor
        val sampledHeight = (height.toLong() + divisor - 1L) / divisor
        val exceedsPixelLimit = sampledWidth > maxPixels / sampledHeight
        if (
            sampledWidth <= maxDimension.toLong() &&
            sampledHeight <= maxDimension.toLong() &&
            !exceedsPixelLimit
        ) {
            return sample
        }
        check(sample <= (1 shl 29)) { "Dimensions d'image trop importantes." }
        sample *= 2
    }
}

/** Applies EXIF rotation/mirroring while keeping the decoded bitmap alive on failure. */
internal fun normalizeScreenshotBitmap(
    decoded: Bitmap,
    rotationDegrees: Int,
    isFlipped: Boolean
): Bitmap {
    val normalizedRotation = ((rotationDegrees % 360) + 360) % 360
    require(normalizedRotation in setOf(0, 90, 180, 270)) {
        "Rotation EXIF non prise en charge."
    }
    if (normalizedRotation == 0 && !isFlipped) return decoded

    return runCatching {
        val swapsDimensions = normalizedRotation == 90 || normalizedRotation == 270
        val outputWidth = if (swapsDimensions) decoded.height else decoded.width
        val outputHeight = if (swapsDimensions) decoded.width else decoded.height
        val output = Bitmap.createBitmap(outputWidth, outputHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val paint = Paint().apply {
            isAntiAlias = false
            isFilterBitmap = false
            isDither = false
        }
        canvas.translate(outputWidth / 2f, outputHeight / 2f)
        canvas.rotate(normalizedRotation.toFloat())
        if (isFlipped) canvas.scale(-1f, 1f)
        canvas.translate(-decoded.width / 2f, -decoded.height / 2f)
        canvas.drawBitmap(decoded, 0f, 0f, paint)
        decoded.recycle()
        output
    }.getOrElse { decoded }
}

/** Uses a bounds-only pass first, preventing oversized images from exhausting app memory. */
internal fun decodeScreenshotBitmap(context: Context, uri: Uri): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        ?: return null
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

    // Read EXIF independently: many phone screenshots/photos carry orientation
    // metadata while the compressed pixel matrix remains in sensor orientation.
    val exifTransform = runCatching {
        context.contentResolver.openInputStream(uri)?.use { input ->
            ExifInterface(input).let { it.rotationDegrees to it.isFlipped }
        }
    }.getOrNull() ?: (0 to false)

    val options = BitmapFactory.Options().apply {
        inSampleSize = screenshotDecodeSampleSize(bounds.outWidth, bounds.outHeight)
        inPreferredConfig = Bitmap.Config.ARGB_8888
    }
    val decoded = context.contentResolver.openInputStream(uri)?.use {
        BitmapFactory.decodeStream(it, null, options)
    } ?: return null

    val (rotationDegrees, isFlipped) = exifTransform
    return normalizeScreenshotBitmap(decoded, rotationDegrees, isFlipped)
}

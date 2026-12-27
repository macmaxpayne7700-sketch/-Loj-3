package com.landsofjail.assistant.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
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

    val swapsDimensions = normalizedRotation == 90 || normalizedRotation == 270
    val outputWidth = if (swapsDimensions) decoded.height else decoded.width
    val outputHeight = if (swapsDimensions) decoded.width else decoded.height
    val output = runCatching {
        Bitmap.createBitmap(outputWidth, outputHeight, Bitmap.Config.ARGB_8888)
    }.getOrElse { return decoded }

    return try {
        // Use explicit integer pixel coordinates rather than a graphics matrix.
        // This keeps mirrored one-pixel edges deterministic on all Android APIs
        // and in the JVM/Robolectric test renderer.
        for (sourceY in 0 until decoded.height) {
            for (sourceX in 0 until decoded.width) {
                val mirroredX = if (isFlipped) decoded.width - 1 - sourceX else sourceX
                val (targetX, targetY) = when (normalizedRotation) {
                    0 -> mirroredX to sourceY
                    90 -> decoded.height - 1 - sourceY to mirroredX
                    180 -> decoded.width - 1 - mirroredX to decoded.height - 1 - sourceY
                    270 -> sourceY to decoded.width - 1 - mirroredX
                    else -> error("Rotation EXIF non prise en charge.")
                }
                output.setPixel(targetX, targetY, decoded.getPixel(sourceX, sourceY))
            }
        }
        decoded.recycle()
        output
    } catch (failure: Throwable) {
        output.recycle()
        decoded
    }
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

package com.landsofjail.assistant.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri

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

/** Uses a bounds-only pass first, preventing oversized images from exhausting app memory. */
internal fun decodeScreenshotBitmap(context: Context, uri: Uri): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        ?: return null
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

    val options = BitmapFactory.Options().apply {
        inSampleSize = screenshotDecodeSampleSize(bounds.outWidth, bounds.outHeight)
        inPreferredConfig = Bitmap.Config.ARGB_8888
    }
    return context.contentResolver.openInputStream(uri)?.use {
        BitmapFactory.decodeStream(it, null, options)
    }
}

package com.landsofjail.assistant.service

import android.graphics.Bitmap
import java.nio.ByteBuffer
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CaptureBitmapCopyTest {
    @Test
    fun paddedBitmapIsRecycledWhenPixelCopyFails() {
        val source = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888)

        try {
            copyAndCropCaptureBitmap(source, ByteBuffer.allocate(1), 2, 2)
            throw AssertionError("An undersized pixel buffer must fail")
        } catch (_: RuntimeException) {
            assertTrue(source.isRecycled)
        }
    }

    @Test
    fun paddedBitmapIsRecycledAfterSuccessfulCrop() {
        val source = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888)
        val cropped = copyAndCropCaptureBitmap(
            source,
            ByteBuffer.allocate(2 * 2 * 4),
            2,
            2
        )

        assertTrue(source.isRecycled)
        assertTrue(!cropped.isRecycled)
        cropped.recycle()
    }
}

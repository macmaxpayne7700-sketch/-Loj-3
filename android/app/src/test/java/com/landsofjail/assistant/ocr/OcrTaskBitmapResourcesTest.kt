package com.landsofjail.assistant.ocr

import android.graphics.Bitmap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class OcrTaskBitmapResourcesTest {
    @Test
    fun cancellationKeepsTaskBitmapAliveUntilTaskFinishes() {
        val source = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888)
        val taskBitmap = source.copy(Bitmap.Config.ARGB_8888, false)
        var closeCount = 0
        val resources = OcrTaskBitmapResources(taskBitmap) { closeCount++ }

        resources.cancel()
        source.recycle()

        assertFalse("La copie utilisée par ML Kit doit rester vivante après annulation", taskBitmap.isRecycled)
        assertTrue("La source appelante peut être libérée indépendamment", source.isRecycled)
        resources.finish()

        assertTrue("La copie doit être libérée à la fin de la tâche", taskBitmap.isRecycled)
        assertEquals("Le recognizer doit être fermé une seule fois", 1, closeCount)
    }

    @Test
    fun bitmapIsReleasedEvenWhenRecognizerCloseFails() {
        val bitmap = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888)
        val resources = OcrTaskBitmapResources(bitmap) {
            throw IllegalStateException("close failed")
        }

        resources.finish()

        assertTrue("Une erreur de fermeture ne doit pas fuir le bitmap", bitmap.isRecycled)
        resources.finish()
        assertTrue(bitmap.isRecycled)
    }
}

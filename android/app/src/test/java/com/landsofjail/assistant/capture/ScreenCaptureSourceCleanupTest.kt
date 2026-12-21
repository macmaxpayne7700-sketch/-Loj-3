package com.landsofjail.assistant.capture

import android.content.Context
import android.net.Uri
import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class ScreenCaptureSourceCleanupTest {
    private lateinit var context: Context

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
    }

    @Test
    fun deletesOnlyCaptureSourceOwnedByAppAfterStaging() {
        val captureDirectory = File(context.filesDir, "captures").apply { mkdirs() }
        val source = File(captureDirectory, "capture_123456_987654.jpg").apply { writeBytes(byteArrayOf(1, 2, 3)) }

        assertTrue(ScreenCaptureConsentActivity.deleteStagedCaptureSource(context, Uri.fromFile(source).toString()))
        assertFalse(source.exists())
    }

    @Test
    fun refusesToDeleteFilesOutsideCaptureDirectory() {
        val external = File(context.cacheDir, "do-not-delete.jpg").apply { writeBytes(byteArrayOf(4, 5, 6)) }

        assertFalse(ScreenCaptureConsentActivity.deleteStagedCaptureSource(context, Uri.fromFile(external).toString()))
        assertTrue(external.exists())
    }

    @Test
    fun refusesFileUrisWithRemoteAuthorityQueryOrFragment() {
        val captureDirectory = File(context.filesDir, "captures").apply { mkdirs() }
        val source = File(captureDirectory, "ambiguous.jpg").apply { writeBytes(byteArrayOf(7, 8, 9)) }
        val path = source.absolutePath
        val ambiguousUris = listOf(
            "file://remote-host$path",
            "file:$path?download=1",
            "file:$path#preview"
        )

        ambiguousUris.forEach { uri ->
            assertFalse("Must refuse ambiguous URI: $uri",
                ScreenCaptureConsentActivity.deleteStagedCaptureSource(context, uri))
        }
        assertTrue("Ambiguous URIs must never delete the local source", source.exists())
    }

    @Test
    fun refusesNonFileUris() {
        assertFalse(ScreenCaptureConsentActivity.deleteStagedCaptureSource(context, "content://picker/capture.jpg"))
    }

    @Test
    fun refusesToDeleteUnrecognizedFileEvenInsidePrivateCaptureDirectory() {
        val captureDirectory = File(context.filesDir, "captures").apply { mkdirs() }
        val unrelated = File(captureDirectory, "personal-photo.jpg").apply { writeBytes(byteArrayOf(9, 8, 7)) }

        assertFalse(
            ScreenCaptureConsentActivity.deleteStagedCaptureSource(context, Uri.fromFile(unrelated).toString())
        )
        assertTrue(unrelated.exists())
    }

}

package com.landsofjail.assistant.capture

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class CaptureTempFileCleanupTest {
    @Test
    fun deletesOnlyOldCaptureTemporaryFiles() {
        val directory = File(RuntimeEnvironment.getApplication().cacheDir, "capture-cleanup").apply {
            mkdirs()
        }
        val now = 2_000_000_000_000L
        val oldTemporary = File(directory, "capture_old.tmp").apply {
            writeText("partial")
            setLastModified(now - 48L * 60L * 60L * 1000L - 1L)
        }
        val recentTemporary = File(directory, "capture_recent.tmp").apply {
            writeText("partial")
            setLastModified(now - 60L * 60L * 1000L)
        }
        val finalizedImage = File(directory, "capture_final.jpg").apply {
            writeBytes(byteArrayOf(1, 2, 3))
            setLastModified(now - 48L * 60L * 60L * 1000L)
        }
        val unrelatedTemporary = File(directory, "other.tmp").apply {
            writeText("keep")
            setLastModified(now - 48L * 60L * 60L * 1000L)
        }

        assertEquals(1, CaptureTempFileCleanup.deleteAbandoned(directory, now))

        assertFalse(oldTemporary.exists())
        assertTrue(recentTemporary.exists())
        assertTrue(finalizedImage.exists())
        assertTrue(unrelatedTemporary.exists())
    }

    @Test
    fun leavesRecentTemporaryFileForPossibleOngoingWrite() {
        val directory = File(RuntimeEnvironment.getApplication().cacheDir, "capture-cleanup-recent").apply {
            mkdirs()
        }
        val now = 2_000_000_000_000L
        val recent = File(directory, "capture_active.tmp").apply {
            writeText("partial")
            setLastModified(now - 1_000L)
        }

        assertEquals(0, CaptureTempFileCleanup.deleteAbandoned(directory, now))
        assertTrue(recent.exists())
    }
    @Test
    fun clockUnderflowDoesNotTurnIntoAnAggressiveCleanupCutoff() {
        val directory = File(RuntimeEnvironment.getApplication().cacheDir, "capture-cleanup-underflow").apply {
            mkdirs()
        }
        val file = File(directory, "capture_preserve.tmp").apply {
            writeText("keep")
            setLastModified(1L)
        }

        val deleted = CaptureTempFileCleanup.deleteAbandoned(
            directory = directory,
            nowMillis = Long.MIN_VALUE + 1_000L,
            maxAgeMillis = 2_000L
        )

        assertEquals(0, deleted)
        assertTrue("A clock underflow must not make a recent file eligible for deletion", file.exists())
    }

    @Test(expected = OutOfMemoryError::class)
    fun fatalMemoryFailuresAreRethrownByCaptureCleanup() {
        rethrowFatalCaptureTempCleanupFailure(OutOfMemoryError("test"))
    }

    @Test(expected = ThreadDeath::class)
    fun threadDeathIsRethrownByCaptureCleanup() {
        rethrowFatalCaptureTempCleanupFailure(ThreadDeath())
    }

    @Test(expected = LinkageError::class)
    fun nativeLinkageFailuresAreRethrownByCaptureCleanup() {
        rethrowFatalCaptureTempCleanupFailure(LinkageError("test"))
    }

}

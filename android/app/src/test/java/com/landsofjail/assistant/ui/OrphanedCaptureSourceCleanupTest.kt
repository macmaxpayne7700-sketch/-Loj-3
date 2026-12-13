package com.landsofjail.assistant.ui

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OrphanedCaptureSourceCleanupTest {
    @Test
    fun deletesOnlyOldUnreferencedGeneratedCaptureJpegs() {
        val directory = createTempDir(prefix = "capture-sources-test")
        try {
            val now = System.currentTimeMillis() + 100_000L
            val oldOrphan = File(directory, "capture_123456_987654.jpg").apply {
                writeBytes(byteArrayOf(1))
                setLastModified(now - 48L * 60L * 60L * 1000L)
            }
            val oldReferenced = File(directory, "capture_123457_987655.jpg").apply {
                writeBytes(byteArrayOf(2))
                setLastModified(now - 48L * 60L * 60L * 1000L)
            }
            val recent = File(directory, "capture_123458_987656.jpg").apply {
                writeBytes(byteArrayOf(3))
                setLastModified(now - 60_000L)
            }
            val unrelated = File(directory, "personal-photo.jpg").apply {
                writeBytes(byteArrayOf(4))
                setLastModified(now - 48L * 60L * 60L * 1000L)
            }

            val deleted = OrphanedCaptureSourceCleanup.deleteUnreferenced(
                directory = directory,
                referencedPaths = setOf(oldReferenced.canonicalPath),
                nowMillis = now
            )

            assertEquals(1, deleted)
            assertFalse(oldOrphan.exists())
            assertTrue(oldReferenced.exists())
            assertTrue(recent.exists())
            assertTrue(unrelated.exists())
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun preservesRecentGeneratedCaptureJpegs() {
        val directory = createTempDir(prefix = "capture-sources-recent")
        try {
            val now = System.currentTimeMillis() + 100_000L
            val recent = File(directory, "capture_123459_987657.jpg").apply {
                writeBytes(byteArrayOf(1))
                setLastModified(now - 23L * 60L * 60L * 1000L)
            }

            assertEquals(
                0,
                OrphanedCaptureSourceCleanup.deleteUnreferenced(
                    directory = directory,
                    referencedPaths = emptySet(),
                    nowMillis = now
                )
            )
            assertTrue(recent.exists())
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun fatalCaptureSourceCleanupFailuresAreNotConvertedToSkippedFiles() {
        val failures = listOf(
            OutOfMemoryError("cleanup allocation failed"),
            ThreadDeath(),
            LinkageError("native linkage failed")
        )
        failures.forEach { expected ->
            try {
                rethrowFatalCaptureCleanupFailure(expected)
                throw AssertionError("Fatal cleanup failure was swallowed: $expected")
            } catch (actual: Throwable) {
                assertTrue(actual === expected)
            }
        }
        rethrowFatalCaptureCleanupFailure(IllegalStateException("ordinary cleanup failure"))
    }

}

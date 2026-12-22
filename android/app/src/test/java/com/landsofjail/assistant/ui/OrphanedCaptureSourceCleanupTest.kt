package com.landsofjail.assistant.ui

import android.content.Context
import java.io.File
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@RunWith(RobolectricTestRunner::class)
class OrphanedCaptureSourceCleanupTest {
    @Test
    fun deletesOnlyOldUnreferencedGeneratedCaptureJpegs() {
        val directory = createTempDir(prefix = "capture-sources-test")
        try {
            val now = System.currentTimeMillis() + 100_000L
            val oldOrphan = File(directory, "capture_123456_987654.jpg").apply {
                writeBytes(byteArrayOf(1))
                setLastModified(now - 48L * 60L * 60L * 1000L - 1L)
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
    fun clockUnderflowDoesNotDeleteOrphanedCaptureSource() {
        val directory = createTempDir(prefix = "capture-sources-underflow")
        try {
            val preserved = File(directory, "capture_123460_987658.jpg").apply {
                writeBytes(byteArrayOf(9, 8, 7))
                setLastModified(1L)
            }

            val deleted = OrphanedCaptureSourceCleanup.deleteUnreferenced(
                directory = directory,
                referencedPaths = emptySet(),
                nowMillis = Long.MIN_VALUE + 1_000L,
                maxAgeMillis = 2_000L
            )

            assertEquals(0, deleted)
            assertTrue("An underflowed cutoff must preserve the capture", preserved.exists())
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun contextCleanupPreservesOldCaptureReferencedByPendingInbox() {
        val context = RuntimeEnvironment.getApplication()
        val preferences = context.getSharedPreferences("orphaned_capture_source_inbox_test", Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        val directory = File(context.filesDir, "captures").apply { mkdirs() }
        val now = System.currentTimeMillis() + 100_000L
        val referenced = File(directory, "capture_223456_887654.jpg").apply {
            writeBytes(byteArrayOf(1, 2, 3))
            setLastModified(now - 48L * 60L * 60L * 1000L)
        }
        try {
            val inbox = org.json.JSONArray().put(referenced.toURI().toString()).toString()
            preferences.edit().putString("pending_screen_captures_profile-main", inbox).commit()

            assertEquals(0, OrphanedCaptureSourceCleanup.deleteAbandoned(context, preferences, now))
            assertTrue(referenced.exists())
        } finally {
            preferences.edit().clear().commit()
            referenced.delete()
        }
    }

    @Test
    fun contextCleanupAbstainsWhenPendingInboxIsMalformed() {
        val context = RuntimeEnvironment.getApplication()
        val preferences = context.getSharedPreferences("orphaned_capture_source_malformed_test", Context.MODE_PRIVATE)
        preferences.edit().clear().putString("pending_screen_captures_profile-main", "{broken").commit()
        val directory = File(context.filesDir, "captures").apply { mkdirs() }
        val now = System.currentTimeMillis() + 100_000L
        val orphan = File(directory, "capture_223457_887655.jpg").apply {
            writeBytes(byteArrayOf(4, 5, 6))
            setLastModified(now - 48L * 60L * 60L * 1000L)
        }
        try {
            assertEquals(0, OrphanedCaptureSourceCleanup.deleteAbandoned(context, preferences, now))
            assertTrue(orphan.exists())
        } finally {
            preferences.edit().clear().commit()
            orphan.delete()
        }
    }

    @Test
    fun contextCleanupAbstainsWhenInboxHasCorruptionQuarantine() {
        val context = RuntimeEnvironment.getApplication()
        val preferences = context.getSharedPreferences("orphaned_capture_source_quarantine_test", Context.MODE_PRIVATE)
        preferences.edit().clear()
            .putString("pending_screen_captures_corrupt_backup_profile-main", "preserved")
            .commit()
        val directory = File(context.filesDir, "captures").apply { mkdirs() }
        val now = System.currentTimeMillis() + 100_000L
        val orphan = File(directory, "capture_223458_887656.jpg").apply {
            writeBytes(byteArrayOf(7, 8, 9))
            setLastModified(now - 48L * 60L * 60L * 1000L)
        }
        try {
            assertEquals(0, OrphanedCaptureSourceCleanup.deleteAbandoned(context, preferences, now))
            assertTrue(orphan.exists())
        } finally {
            preferences.edit().clear().commit()
            orphan.delete()
        }
    }

    @Test
    fun contextCleanupAbstainsWhenInboxReferencesMissingCapture() {
        val context = RuntimeEnvironment.getApplication()
        val preferences = context.getSharedPreferences("orphaned_capture_source_missing_test", Context.MODE_PRIVATE)
        val directory = File(context.filesDir, "captures").apply { mkdirs() }
        val now = System.currentTimeMillis() + 100_000L
        val orphan = File(directory, "capture_223459_887657.jpg").apply {
            writeBytes(byteArrayOf(1, 2, 3))
            setLastModified(now - 48L * 60L * 60L * 1000L)
        }
        val missing = File(directory, "capture_223460_887658.jpg")
        try {
            val inbox = org.json.JSONArray().put(missing.toURI().toString()).toString()
            preferences.edit().clear()
                .putString("pending_screen_captures_profile-main", inbox)
                .commit()

            assertEquals(0, OrphanedCaptureSourceCleanup.deleteAbandoned(context, preferences, now))
            assertTrue(orphan.exists())
        } finally {
            preferences.edit().clear().commit()
            orphan.delete()
        }
    }

    @Test
    fun contextCleanupAbstainsWhenInboxReferencesFileOutsideCaptureDirectory() {
        val context = RuntimeEnvironment.getApplication()
        val preferences = context.getSharedPreferences("orphaned_capture_source_external_test", Context.MODE_PRIVATE)
        val directory = File(context.filesDir, "captures").apply { mkdirs() }
        val externalDirectory = File(context.cacheDir, "capture-external-reference").apply { mkdirs() }
        val now = System.currentTimeMillis() + 100_000L
        val orphan = File(directory, "capture_223461_887659.jpg").apply {
            writeBytes(byteArrayOf(4, 5, 6))
            setLastModified(now - 48L * 60L * 60L * 1000L)
        }
        val external = File(externalDirectory, "outside.jpg").apply { writeBytes(byteArrayOf(7)) }
        try {
            val inbox = org.json.JSONArray().put(external.toURI().toString()).toString()
            preferences.edit().clear()
                .putString("pending_screen_captures_profile-main", inbox)
                .commit()

            assertEquals(0, OrphanedCaptureSourceCleanup.deleteAbandoned(context, preferences, now))
            assertTrue(orphan.exists())
            assertTrue(external.exists())
        } finally {
            preferences.edit().clear().commit()
            orphan.delete()
            external.delete()
            externalDirectory.delete()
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

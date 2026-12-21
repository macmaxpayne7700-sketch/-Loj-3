package com.landsofjail.assistant.ui

import java.io.File
import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class OrphanedAnalysisCaptureCleanupTest {
    @Test
    fun expiresOnlyOldProcessedImagesAndKeepsOcrDataAndQueuedImages() {
        val context = org.robolectric.RuntimeEnvironment.getApplication()
        val dir = File(context.filesDir, "analysis-captures").apply { mkdirs() }
        val prefs = context.getSharedPreferences("loj_assistant", 0)
        val queues = context.getSharedPreferences("capture_analysis_queue_v1", 0)
        val now = System.currentTimeMillis()
        val oldFile = File(dir, "${UUID.randomUUID()}.jpg").apply { writeBytes(byteArrayOf(1)) }
        val queuedFile = File(dir, "${UUID.randomUUID()}.jpg").apply { writeBytes(byteArrayOf(2)) }
        val oldIso = java.time.Instant.ofEpochMilli(now - 49L * 60L * 60L * 1000L).toString()
        val raw = org.json.JSONArray().put(org.json.JSONObject().put("id","p1").put("analyses",
            org.json.JSONArray()
                .put(org.json.JSONObject().put("analyzedAtIso",oldIso).put("imageUriString",oldFile.toURI().toString()).put("resumeCapture","OCR OK"))
                .put(org.json.JSONObject().put("analyzedAtIso",oldIso).put("imageUriString",queuedFile.toURI().toString()).put("resumeCapture","Queued OCR"))
        )).toString()
        prefs.edit().putString("player_profiles_v1",raw).commit()
        queues.edit().putString("queue_profile-123",org.json.JSONArray().put(org.json.JSONObject().put("uri",queuedFile.toURI().toString())).toString()).commit()
        try {
            val deleted = OrphanedAnalysisCaptureCleanup.purgeExpiredAnalysisImages(context,queues,prefs,now)
            assertEquals(1,deleted)
            assertFalse(oldFile.exists())
            assertTrue(queuedFile.exists())
            val stored = org.json.JSONArray(prefs.getString("player_profiles_v1","[]")!!)
                .getJSONObject(0).getJSONArray("analyses")
            assertEquals("",stored.getJSONObject(0).getString("imageUriString"))
            assertEquals("OCR OK",stored.getJSONObject(0).getString("resumeCapture"))
            assertEquals(queuedFile.toURI().toString(),stored.getJSONObject(1).getString("imageUriString"))
        } finally {
            oldFile.delete(); queuedFile.delete(); dir.deleteRecursively()
            prefs.edit().remove("player_profiles_v1").commit()
            queues.edit().clear().commit()
        }
    }

    @Test
    fun deletesOnlyOldUnreferencedFilesCreatedByCaptureStaging() {
        val directory = createTempDir(prefix = "analysis-captures-test")
        try {
            val now = System.currentTimeMillis() + 100_000L
            val oldOrphan = File(directory, "${UUID.randomUUID()}.jpg").apply {
                writeBytes(byteArrayOf(1))
                setLastModified(now - 48L * 60L * 60L * 1000L)
            }
            val oldReferenced = File(directory, "${UUID.randomUUID()}.png").apply {
                writeBytes(byteArrayOf(2))
                setLastModified(now - 48L * 60L * 60L * 1000L)
            }
            val recent = File(directory, "${UUID.randomUUID()}.webp").apply {
                writeBytes(byteArrayOf(3))
                setLastModified(now - 60_000L)
            }
            val unrelated = File(directory, "manual-image.jpg").apply {
                writeBytes(byteArrayOf(4))
                setLastModified(now - 48L * 60L * 60L * 1000L)
            }

            val deleted = OrphanedAnalysisCaptureCleanup.deleteUnreferenced(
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
    fun doesNotDeleteFilesWhenTheyAreNotOlderThanRetentionWindow() {
        val directory = createTempDir(prefix = "analysis-captures-recent")
        try {
            val now = System.currentTimeMillis() + 100_000L
            val recent = File(directory, "${UUID.randomUUID()}.jpg").apply {
                writeBytes(byteArrayOf(1))
                setLastModified(now - 23L * 60L * 60L * 1000L)
            }

            assertEquals(
                0,
                OrphanedAnalysisCaptureCleanup.deleteUnreferenced(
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
    fun profileAnalysisImageReferencesProtectOldStagedFilesFromCleanup() {
        val directory = createTempDir(prefix = "analysis-profile-references")
        try {
            val referenced = File(directory, "${UUID.randomUUID()}.jpg").apply { writeBytes(byteArrayOf(1)) }
            val raw = org.json.JSONArray()
                .put(org.json.JSONObject().put(
                    "analyses",
                    org.json.JSONArray().put(org.json.JSONObject().put("imageUriString", referenced.toURI().toString()))
                )).toString()

            val paths = collectPersistedAnalysisImagePaths(raw, directory.canonicalFile)
            assertEquals(setOf(referenced.canonicalPath), paths)
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun malformedProfileSnapshotAbortsImageReferenceCollection() {
        val directory = createTempDir(prefix = "analysis-profile-malformed")
        try {
            assertEquals(null, collectPersistedAnalysisImagePaths("{broken", directory.canonicalFile))
            assertEquals(null, collectPersistedAnalysisImagePaths(true, directory.canonicalFile))
            assertEquals(null, collectPersistedAnalysisImagePaths(
                """[{"analyses":[{"imageUriString":42}]}]""", directory.canonicalFile
            ))
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun rejectsAmbiguousOrRemoteFileUrisInPersistedAnalysisReferences() {
        val directory = createTempDir(prefix = "analysis-profile-uri-validation")
        try {
            val local = File(directory, "saved.jpg").apply { writeBytes(byteArrayOf(1)) }
            val path = local.absolutePath
            val invalidUris = listOf(
                "file://remote-host$path", "file://$path?download=1",
                "file://$path#preview", "file:relative.jpg"
            )
            invalidUris.forEach { uri ->
                val raw = org.json.JSONArray().put(org.json.JSONObject().put(
                    "analyses",
                    org.json.JSONArray().put(org.json.JSONObject().put("imageUriString", uri))
                )).toString()
                assertEquals(null, collectPersistedAnalysisImagePaths(raw, directory.canonicalFile))
            }
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun queuedImageReferencesRejectAmbiguousUrisAndPreserveCleanupSafety() {
        val directory = createTempDir(prefix = "analysis-queue-uri-validation")
        try {
            val local = File(directory, "queued.jpg").apply { writeBytes(byteArrayOf(1)) }
            val path = local.absolutePath
            val invalidUris = listOf(
                "file://remote-host$path", "file://$path?download=1",
                "file://$path#preview", "file:relative.jpg", "file://$path\\u0001"
            )
            invalidUris.forEach { uri ->
                val queue = org.json.JSONArray().put(org.json.JSONObject().put("uri", uri)).toString()
                assertEquals(null, collectQueuedAnalysisImagePaths(queue, directory.canonicalFile))
            }
            val validQueue = org.json.JSONArray().put(org.json.JSONObject().put("uri", local.toURI().toString())).toString()
            assertEquals(setOf(local.canonicalPath), collectQueuedAnalysisImagePaths(validQueue, directory.canonicalFile))
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun clockUnderflowDoesNotDeleteOrphanedAnalysisCapture() {
        val directory = createTempDir(prefix = "analysis-captures-underflow")
        try {
            val preserved = File(directory, "${UUID.randomUUID()}.jpg").apply {
                writeBytes(byteArrayOf(9, 8, 7))
                setLastModified(1L)
            }
            val deleted = OrphanedAnalysisCaptureCleanup.deleteUnreferenced(
                directory = directory,
                referencedPaths = emptySet(),
                nowMillis = Long.MIN_VALUE + 1_000L,
                maxAgeMillis = 2_000L
            )
            assertEquals(0, deleted)
            assertTrue("An underflowed cutoff must preserve the staged image", preserved.exists())
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun fatalCleanupFailuresAreRethrownInsteadOfTreatedAsSkippedFiles() {
        val failures = listOf(
            OutOfMemoryError("cleanup allocation failed"), ThreadDeath(),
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

    @Test
    fun malformedQueueOrProfileSnapshotAbortsRetentionWithoutDeletingImages() {
        val context = org.robolectric.RuntimeEnvironment.getApplication()
        val dir = File(context.filesDir, "analysis-captures").apply { mkdirs() }
        val prefs = context.getSharedPreferences("loj_assistant", 0)
        val queues = context.getSharedPreferences("capture_analysis_queue_v1", 0)
        val now = System.currentTimeMillis()
        val file = File(dir, "${UUID.randomUUID()}.jpg").apply { writeBytes(byteArrayOf(7, 6, 5)) }
        val oldIso = java.time.Instant.ofEpochMilli(now - 49L * 60L * 60L * 1000L).toString()
        val profile = org.json.JSONArray().put(
            org.json.JSONObject().put("analyses", org.json.JSONArray().put(
                org.json.JSONObject().put("analyzedAtIso", oldIso)
                    .put("imageUriString", file.toURI().toString())
                    .put("resumeCapture", "OCR conservé")
            ))
        ).toString()
        try {
            prefs.edit().putString("player_profiles_v1", profile).commit()
            queues.edit().putString("queue_profile-1", "{broken").commit()
            assertEquals(0, OrphanedAnalysisCaptureCleanup.purgeExpiredAnalysisImages(context, queues, prefs, now))
            assertTrue("A malformed queue must prevent image deletion", file.exists())
            assertEquals(profile, prefs.getString("player_profiles_v1", null))

            queues.edit().clear().commit()
            prefs.edit().putString("player_profiles_v1", "{broken").commit()
            assertEquals(0, OrphanedAnalysisCaptureCleanup.purgeExpiredAnalysisImages(context, queues, prefs, now))
            assertTrue("A malformed profile snapshot must prevent image deletion", file.exists())
            assertEquals("{broken", prefs.getString("player_profiles_v1", null))
        } finally {
            file.delete()
            dir.deleteRecursively()
            prefs.edit().remove("player_profiles_v1").commit()
            queues.edit().clear().commit()
        }
    }
}

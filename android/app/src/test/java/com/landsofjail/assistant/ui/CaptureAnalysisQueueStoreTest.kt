package com.landsofjail.assistant.ui

import android.content.Context
import android.net.Uri
import java.io.File
import java.io.ByteArrayOutputStream
import java.io.InputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class CaptureAnalysisQueueStoreTest {
    private lateinit var context: Context
    private lateinit var preferences: android.content.SharedPreferences

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        preferences = context.getSharedPreferences("capture_analysis_queue_test", Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
    }

    @Test
    fun retryResetsOnlyFailedItemsAndPreservesCompletedSkippedAndWaitingEntries() {
        val queue = listOf(
            AndroidQueuedUri("failed", Uri.parse("file:///failed.jpg"), "Failed", 73, "error", "Network error"),
            AndroidQueuedUri("done", Uri.parse("file:///done.jpg"), "Done", 100, "done", "Validated"),
            AndroidQueuedUri("skipped", Uri.parse("file:///skipped.jpg"), "Skipped", 100, "skipped", "Ignored"),
            AndroidQueuedUri("waiting", Uri.parse("file:///waiting.jpg"), "Waiting", 0, "waiting")
        )

        val retried = resetFailedCaptureQueueItems(queue)

        assertEquals("waiting", retried[0].status)
        assertEquals(0, retried[0].progress)
        assertEquals(null, retried[0].summary)
        assertEquals(queue[0].id, retried[0].id)
        assertEquals(queue[0].uri, retried[0].uri)
        assertEquals(queue[0].sourceUriString, retried[0].sourceUriString)
        assertEquals(queue.drop(1), retried.drop(1))
    }

    @Test
    fun failedTerminalQueueWriteLeavesOnlyTheReviewedItemRetryable() {
        val queue = listOf(
            AndroidQueuedUri(
                "reviewed", Uri.parse("file:///reviewed.jpg"), "Reviewed",
                82, "analyzing", "In review", "content://source/reviewed"
            ),
            AndroidQueuedUri("other", Uri.parse("file:///other.jpg"), "Other", 100, "done", "Saved")
        )

        val retryable = markCaptureQueueItemRetryable(
            queue, "reviewed", "Final state could not be saved"
        )

        assertEquals("error", retryable[0].status)
        assertEquals(0, retryable[0].progress)
        assertEquals("Final state could not be saved", retryable[0].summary)
        assertEquals(queue[0].id, retryable[0].id)
        assertEquals(queue[0].uri, retryable[0].uri)
        assertEquals(queue[0].sourceUriString, retryable[0].sourceUriString)
        assertEquals(queue[1], retryable[1])
        assertEquals("waiting", resetFailedCaptureQueueItems(retryable)[0].status)
    }

    @Test
    fun captureCopyHandlesStreamsThatReturnZeroBeforeData() {
        val bytes = byteArrayOf(4, 5, 6, 7)
        val source = object : InputStream() {
            private var index = 0
            private var firstBulkRead = true
            override fun read(): Int = if (index < bytes.size) bytes[index++].toInt() and 0xff else -1
            override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
                if (firstBulkRead) {
                    firstBulkRead = false
                    return 0
                }
                if (index >= bytes.size) return -1
                val count = minOf(length, bytes.size - index)
                bytes.copyInto(buffer, offset, index, index + count)
                index += count
                return count
            }
        }
        val output = ByteArrayOutputStream()

        val copied = copyCaptureStreamBounded(source, output, maxBytes = 4)

        assertEquals(4L, copied)
        assertTrue(bytes.contentEquals(output.toByteArray()))
    }

    @Test
    fun captureCopyRejectsDataBeyondConfiguredLimit() {
        val source = byteArrayOf(1, 2, 3).inputStream()
        val output = ByteArrayOutputStream()

        try {
            copyCaptureStreamBounded(source, output, maxBytes = 2)
            throw AssertionError("Expected the capture size limit to reject the stream.")
        } catch (_: IllegalArgumentException) {
            assertEquals(0, output.size())
        }
    }

    @Test
    fun captureCopyRejectsEmptyStreams() {
        try {
            copyCaptureStreamBounded(byteArrayOf().inputStream(), ByteArrayOutputStream())
            throw AssertionError("Expected an empty capture to be rejected.")
        } catch (_: IllegalArgumentException) {
            assertTrue(true)
        }
    }

    @Test
    fun emptyPersistedCaptureFileIsQuarantinedAndNotRestored() {
        val captureDir = File(context.filesDir, "analysis-captures").apply { mkdirs() }
        val empty = File(captureDir, "empty.jpg").apply { writeBytes(byteArrayOf()) }
        val raw = """[{"id":"empty","uri":"${Uri.fromFile(empty)}","status":"waiting"}]"""
        preferences.edit().putString("queue_profile-main", raw).commit()

        assertTrue(loadPersistedAnalysisQueue(context, preferences, "profile-main").isEmpty())
        assertEquals(raw, preferences.getString("queue_corrupt_backup_profile-main", null))
    }

    @Test
    fun oversizedPersistedCaptureFileIsQuarantinedAndNotRestored() {
        val captureDir = File(context.filesDir, "analysis-captures").apply { mkdirs() }
        val oversized = File(captureDir, "oversized.jpg").apply {
            java.io.RandomAccessFile(this, "rw").use { it.setLength(32L * 1024L * 1024L + 1L) }
        }
        val raw = """[{"id":"oversized","uri":"${Uri.fromFile(oversized)}","status":"waiting"}]"""
        preferences.edit().putString("queue_profile-main", raw).commit()

        assertTrue(loadPersistedAnalysisQueue(context, preferences, "profile-main").isEmpty())
        assertEquals(raw, preferences.getString("queue_corrupt_backup_profile-main", null))
    }

    @Test
    fun missingPersistedCaptureFileIsQuarantinedInsteadOfRestored() {
        val captureDir = File(context.filesDir, "analysis-captures").apply { mkdirs() }
        val missing = File(captureDir, "missing.jpg")
        val raw = """[{"id":"missing","uri":"${Uri.fromFile(missing)}","status":"waiting"}]"""
        preferences.edit().putString("queue_profile-main", raw).commit()

        assertTrue(loadPersistedAnalysisQueue(context, preferences, "profile-main").isEmpty())
        assertEquals(raw, preferences.getString("queue_corrupt_backup_profile-main", null))
    }

    @Test
    fun interruptedAnalysisIsRestoredAsWaitingFromPrivateFile() {
        val captureDir = File(context.filesDir, "analysis-captures").apply { mkdirs() }
        val image = File(captureDir, "resume.jpg").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        val original = AndroidQueuedUri(
            id = "capture-1",
            uri = Uri.fromFile(image),
            label = "Capture à reprendre",
            progress = 55,
            status = "analyzing",
            sourceUriString = "content://picker/original-capture"
        )

        assertTrue(persistAnalysisQueue(preferences, "profile-main", listOf(original)))
        val restored = loadPersistedAnalysisQueue(context, preferences, "profile-main")

        assertEquals(1, restored.size)
        assertEquals("capture-1", restored.single().id)
        assertEquals(Uri.fromFile(image), restored.single().uri)
        assertEquals("waiting", restored.single().status)
        assertEquals(0, restored.single().progress)
        assertEquals("content://picker/original-capture", restored.single().sourceUriString)
    }


    @Test
    fun sourceCaptureTimestampSurvivesQueuePersistenceAndRecovery() {
        val captureDir = File(context.filesDir, "analysis-captures").apply { mkdirs() }
        val image = File(captureDir, "dated.jpg").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        val capturedAt = 1_798_000_000_000L
        val original = AndroidQueuedUri(
            id = "dated-capture",
            uri = Uri.fromFile(image),
            label = "Capture datée",
            status = "analyzing",
            sourceUriString = "content://picker/dated",
            sourceCapturedAtEpochMillis = capturedAt
        )

        assertTrue(persistAnalysisQueue(preferences, "profile-main", listOf(original)))
        val restored = loadPersistedAnalysisQueue(context, preferences, "profile-main")

        assertEquals(capturedAt, restored.single().sourceCapturedAtEpochMillis)
        assertEquals("waiting", restored.single().status)
    }

    @Test
    fun legacyQueueWithoutSourceCaptureTimestampRemainsReadableAsUnknown() {
        val captureDir = File(context.filesDir, "analysis-captures").apply { mkdirs() }
        val image = File(captureDir, "legacy-queue.jpg").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        val raw = """[{"id":"legacy","uri":"${Uri.fromFile(image)}","status":"waiting","source_uri":"content://picker/legacy"}]"""
        preferences.edit().putString("queue_profile-main", raw).commit()

        val restored = loadPersistedAnalysisQueue(context, preferences, "profile-main")

        assertEquals(1, restored.size)
        assertEquals(null, restored.single().sourceCapturedAtEpochMillis)
        assertEquals("content://picker/legacy", restored.single().sourceUriString)
    }


    @Test
    fun exifOriginalDateUsesEmbeddedOffsetWhenAvailable() {
        val timestamp = parseExifCaptureTimestamp("2026:08:15 14:30:00", "+02:00")

        assertEquals(java.time.Instant.parse("2026-08-15T12:30:00Z").toEpochMilli(), timestamp)
    }

    @Test
    fun exifOriginalDateWithoutOffsetUsesExplicitDeviceZone() {
        val timestamp = parseExifCaptureTimestamp(
            "2026:08:15 14:30:00",
            null,
            java.time.ZoneId.of("Europe/Brussels")
        )

        assertEquals(java.time.Instant.parse("2026-08-15T12:30:00Z").toEpochMilli(), timestamp)
    }

    @Test
    fun invalidExifDateOrOffsetIsNotInvented() {
        assertEquals(null, parseExifCaptureTimestamp("not-a-date", "+02:00"))
        assertEquals(null, parseExifCaptureTimestamp("2026:08:15 14:30:00", "invalid"))
    }

    @Test
    fun queueDoesNotRestoreFilesOutsidePrivateCaptureDirectory() {
        val external = File(context.cacheDir, "not-owned.jpg").apply { writeBytes(byteArrayOf(4, 5, 6)) }
        val item = AndroidQueuedUri(
            id = "external",
            uri = Uri.fromFile(external),
            label = "External",
            status = "waiting"
        )

        assertTrue(persistAnalysisQueue(preferences, "profile-main", listOf(item)))
        assertTrue(loadPersistedAnalysisQueue(context, preferences, "profile-main").isEmpty())
    }

    @Test
    fun malformedQueuePreferencesAreQuarantinedBeforeRecovery() {
        val malformed = "{not-json"
        preferences.edit().putString("queue_profile-main", malformed).commit()

        assertTrue(loadPersistedAnalysisQueue(context, preferences, "profile-main").isEmpty())
        assertEquals(malformed, preferences.getString("queue_corrupt_backup_profile-main", null))
        assertEquals(malformed, preferences.getString("queue_profile-main", null))
    }

    @Test
    fun partiallyCorruptQueueIsQuarantinedBeforeValidEntriesAreRewritten() {
        val captureDir = File(context.filesDir, "analysis-captures").apply { mkdirs() }
        val image = File(captureDir, "valid.jpg").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        val raw = """[{"id":"valid","uri":"${Uri.fromFile(image)}","status":"waiting"},{"id":"broken","uri":"content://temporary/not-owned","status":"waiting"}]"""
        preferences.edit().putString("queue_profile-main", raw).commit()

        val restored = loadPersistedAnalysisQueue(context, preferences, "profile-main")

        assertEquals(1, restored.size)
        assertEquals("valid", restored.single().id)
        assertEquals(raw, preferences.getString("queue_corrupt_backup_profile-main", null))
        assertEquals(raw, preferences.getString("queue_profile-main", null))
    }

    @Test
    fun duplicateQueueIdsAreQuarantinedAndOnlyFirstEntryIsRecovered() {
        val captureDir = File(context.filesDir, "analysis-captures").apply { mkdirs() }
        val first = File(captureDir, "first.jpg").apply { writeBytes(byteArrayOf(1)) }
        val second = File(captureDir, "second.jpg").apply { writeBytes(byteArrayOf(2)) }
        val raw = """[{"id":"duplicate","uri":"${Uri.fromFile(first)}","status":"waiting"},{"id":"duplicate","uri":"${Uri.fromFile(second)}","status":"waiting"}]"""
        preferences.edit().putString("queue_profile-main", raw).commit()

        val restored = loadPersistedAnalysisQueue(context, preferences, "profile-main")

        assertEquals(1, restored.size)
        assertEquals("duplicate", restored.single().id)
        assertEquals(Uri.fromFile(first), restored.single().uri)
        assertEquals(raw, preferences.getString("queue_corrupt_backup_profile-main", null))
    }

    @Test
    fun sharedScreenshotsAreConsumedOnlyWhenEverySourceIsDurablyQueued() {
        val first = Uri.parse("content://share/first")
        val second = Uri.parse("content://share/second")
        val queued = listOf(
            AndroidQueuedUri(
                id = "first",
                uri = Uri.parse("file:///data/first.jpg"),
                label = "First",
                sourceUriString = first.toString()
            )
        )

        assertTrue(!areSharedScreenshotUrisDurablyQueued(listOf(first, second), queued))
        assertTrue(areSharedScreenshotUrisDurablyQueued(listOf(first), queued))
    }

    @Test
    fun emptySharedScreenshotBatchIsAlreadyDurable() {
        assertTrue(areSharedScreenshotUrisDurablyQueued(emptyList(), emptyList()))
    }

    @Test
    fun queuePreferenceWithUnexpectedTypeIsRejectedWithoutOverwritingIt() {
        preferences.edit().putInt("queue_profile-main", 42).commit()

        val restored = loadPersistedAnalysisQueue(context, preferences, "profile-main")

        assertTrue(restored.isEmpty())
        assertEquals(42, preferences.getInt("queue_profile-main", -1))
        val quarantined = preferences.getString("queue_corrupt_backup_profile-main", null).orEmpty()
        assertTrue(quarantined.contains("java.lang.Integer"))
        assertTrue(quarantined.contains("42"))
    }
    @Test
    fun firstQueueQuarantineIsPreservedWhenAnotherCorruptionAppears() {
        val firstCorruption = "{first-invalid-json"
        val laterCorruption = "{later-invalid-json"
        preferences.edit().putString("queue_profile-main", firstCorruption).commit()

        assertTrue(loadPersistedAnalysisQueue(context, preferences, "profile-main").isEmpty())
        assertEquals(
            firstCorruption,
            preferences.getString("queue_corrupt_backup_profile-main", null)
        )

        preferences.edit().putString("queue_profile-main", laterCorruption).commit()
        assertTrue(loadPersistedAnalysisQueue(context, preferences, "profile-main").isEmpty())

        assertEquals(
            firstCorruption,
            preferences.getString("queue_corrupt_backup_profile-main", null)
        )
        assertEquals(
            laterCorruption,
            preferences.getString("queue_profile-main", null)
        )
    }

    @Test
    fun oversizedPersistedQueueIsRejectedBeforeJsonParsingAndOriginalIsPreserved() {
        val oversized = " ".repeat(1_048_577)
        preferences.edit().putString("queue_profile-main", oversized).commit()

        val restored = loadPersistedAnalysisQueue(context, preferences, "profile-main")

        assertTrue(restored.isEmpty())
        assertEquals(oversized, preferences.getString("queue_profile-main", null))
        val quarantine = org.json.JSONObject(
            preferences.getString("queue_corrupt_backup_profile-main", null)!!
        )
        assertEquals("oversized_capture_queue", quarantine.getString("reason"))
        assertEquals(1_048_577, quarantine.getInt("original_length_chars"))
    }

    @Test
    fun oversizedQueueDoesNotOverwriteAnEarlierQuarantineCopy() {
        val firstQuarantine = "{first-corrupt-copy"
        preferences.edit()
            .putString("queue_corrupt_backup_profile-main", firstQuarantine)
            .putString("queue_profile-main", " ".repeat(1_048_577))
            .commit()

        assertTrue(loadPersistedAnalysisQueue(context, preferences, "profile-main").isEmpty())
        assertEquals(
            firstQuarantine,
            preferences.getString("queue_corrupt_backup_profile-main", null)
        )
        assertEquals(1_048_577, preferences.getString("queue_profile-main", null)!!.length)
    }

    @Test
    fun oversizedQueueWriteIsRejectedWithoutReplacingPreviouslySavedQueue() {
        val existing = """[{"id":"safe","uri":"file:///data/safe.jpg","status":"waiting"}]"""
        preferences.edit().putString("queue_profile-main", existing).commit()
        val oversized = AndroidQueuedUri(
            id = "large",
            uri = Uri.parse("file:///data/large.jpg"),
            label = "x".repeat(200_000),
            status = "waiting"
        )

        assertTrue(!persistAnalysisQueue(preferences, "profile-main", listOf(oversized)))
        assertEquals(existing, preferences.getString("queue_profile-main", null))
    }

    @Test
    fun queueWriteWithinConservativeSerializationBoundIsPersisted() {
        val item = AndroidQueuedUri(
            id = "small",
            uri = Uri.parse("file:///data/small.jpg"),
            label = "Capture",
            status = "waiting"
        )

        assertTrue(persistAnalysisQueue(preferences, "profile-main", listOf(item)))
        assertTrue(preferences.getString("queue_profile-main", null)!!.length < 1_048_576)
    }

    @Test
    fun unsupportedQueueStatusIsQuarantinedInsteadOfSilentlyResumed() {
        val captureDir = File(context.filesDir, "analysis-captures").apply { mkdirs() }
        val image = File(captureDir, "unsupported-status.jpg").apply { writeBytes(byteArrayOf(7, 8, 9)) }
        val raw = """[{"id":"unknown-status","uri":"${Uri.fromFile(image)}","status":"processing"}]"""
        preferences.edit().putString("queue_profile-main", raw).commit()

        val restored = loadPersistedAnalysisQueue(context, preferences, "profile-main")

        assertTrue(restored.isEmpty())
        assertEquals(
            raw,
            preferences.getString("queue_corrupt_backup_profile-main", null)
        )
        assertEquals(raw, preferences.getString("queue_profile-main", null))
    }

    @Test
    fun invalidProfileIdsCannotReadOrWriteCaptureQueues() {
        val existing = """[{"id":"keep","uri":"file:///data/keep.jpg","status":"waiting"}]"""
        preferences.edit().putString("queue_profile-main", existing).commit()

        assertTrue(!persistAnalysisQueue(preferences, "", emptyList()))
        assertTrue(!persistAnalysisQueue(preferences, "short", emptyList()))
        assertTrue(!persistAnalysisQueue(preferences, "corrupt_backup_profile-main", emptyList()))
        assertTrue(loadPersistedAnalysisQueue(context, preferences, "").isEmpty())
        assertTrue(loadPersistedAnalysisQueue(context, preferences, "short").isEmpty())
        assertTrue(loadPersistedAnalysisQueue(context, preferences, "corrupt_backup_profile-main").isEmpty())
        assertEquals(existing, preferences.getString("queue_profile-main", null))
        assertTrue(!preferences.contains("queue_"))
        assertTrue(!preferences.contains("queue_short"))
        assertTrue(!preferences.contains("queue_corrupt_backup_profile-main"))
    }

    @Test
    fun captureQueueProfileIdsAcceptNormalStableIds() {
        assertTrue(isValidCaptureQueueProfileId("profile-main"))
        assertTrue(isValidCaptureQueueProfileId("12345678"))
        assertTrue(!isValidCaptureQueueProfileId("corrupt_backup_profile-main"))
    }

    @Test
    fun unsupportedQueuePreferenceTypeIsNotStringifiedAndSourceIsPreserved() {
        val unsupported = setOf("large-value".repeat(20_000))
        preferences.edit().putStringSet("queue_profile-main", unsupported).commit()

        assertTrue(loadPersistedAnalysisQueue(context, preferences, "profile-main").isEmpty())
        assertEquals(unsupported, preferences.getStringSet("queue_profile-main", null))
        val metadata = org.json.JSONObject(
            preferences.getString("queue_corrupt_backup_profile-main", null)!!
        )
        assertEquals(preferences.all["queue_profile-main"]!!.javaClass.name, metadata.getString("original_type"))
        assertTrue(metadata.getBoolean("original_value_omitted"))
        assertTrue(!metadata.has("original_value"))
    }

    @Test
    fun queueWriteCannotOverwriteSourceWhileQuarantineIsUnresolved() {
        val damaged = "[{not-valid]"
        val quarantine = """{"reason":"malformed_queue"}"""
        preferences.edit()
            .putString("queue_profile-main", damaged)
            .putString("queue_corrupt_backup_profile-main", quarantine)
            .commit()

        assertTrue(!persistAnalysisQueue(preferences, "profile-main", emptyList()))
        assertEquals(damaged, preferences.getString("queue_profile-main", null))
        assertEquals(quarantine, preferences.getString("queue_corrupt_backup_profile-main", null))
    }

}

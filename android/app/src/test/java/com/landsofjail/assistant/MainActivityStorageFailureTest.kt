package com.landsofjail.assistant

import android.net.Uri
import com.landsofjail.assistant.ui.rollbackUncommittedScreenshotFiles

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

@RunWith(RobolectricTestRunner::class)
class MainActivityStorageFailureTest {

    @Test
    fun onlySuccessfullyPersistedUriGrantsAreEligibleForDurableInbox() {
        val incoming = listOf(
            Uri.parse("content://share/persisted"),
            Uri.parse("content://share/transient"),
            Uri.parse("content://share/persisted")
        )
        assertEquals(
            listOf(Uri.parse("content://share/persisted")),
            persistableSharedScreenshotUris(incoming, setOf("content://share/persisted"))
        )
    }

    @Test
    fun transientSharesRemainInMemoryWithoutBeingPromotedToDurableUris() {
        val current = listOf(Uri.parse("content://share/first"))
        val incoming = listOf(
            Uri.parse("content://share/second"),
            Uri.parse("content://share/first")
        )
        assertEquals(
            listOf(Uri.parse("content://share/first"), Uri.parse("content://share/second")),
            pendingSharedScreenshotUris(current, incoming)
        )
    }

    @Test
    fun fatalFailuresAreRethrownFromOptionalUriGrantHandling() {
        val outOfMemory = OutOfMemoryError("test")
        val threadDeath = ThreadDeath()
        val linkage = LinkageError("test")

        assertSame(outOfMemory, captureFailure { rethrowFatalShareIntentFailure(outOfMemory) })
        assertSame(threadDeath, captureFailure { rethrowFatalShareIntentFailure(threadDeath) })
        assertSame(linkage, captureFailure { rethrowFatalShareIntentFailure(linkage) })
    }

    @Test
    fun consumingOneShareBatchPreservesCapturesReceivedDuringStaging() {
        val firstBatch = listOf("content://share/first", "content://share/second")
        val inboxAfterConcurrentShare = firstBatch + "content://share/arrived-later"

        assertEquals(
            listOf("content://share/arrived-later"),
            remainingSharedScreenshotUris(inboxAfterConcurrentShare, firstBatch)
        )
    }

    @Test
    fun consumingBatchRemovesOnlyMatchingUrisAndPreservesUnrelatedEntries() {
        assertEquals(
            listOf("content://share/keep"),
            remainingSharedScreenshotUris(
                listOf("content://share/remove", "content://share/keep"),
                listOf("content://share/remove")
            )
        )
    }

    @Test
    fun consumingUnknownBatchDoesNotClearInbox() {
        val inbox = listOf("content://share/pending")
        assertEquals(inbox, remainingSharedScreenshotUris(inbox, listOf("content://share/other")))
    }

    @Test
    fun ordinaryUriGrantFailureRemainsOptional() {
        val failure = SecurityException("URI grant not persistable")
        rethrowFatalShareIntentFailure(failure)
        assertEquals("URI grant not persistable", failure.message)
    }

    @Test
    fun stagingRollbackDeletesOnlyFilesCreatedByTheUncommittedAttempt() {
        val directory = createTempDir(prefix = "share-staging-rollback-")
        try {
            val firstAttemptFile = File(directory, "first.jpg").apply { writeText("first") }
            val secondAttemptFile = File(directory, "second.jpg").apply { writeText("second") }
            val alreadyQueuedFile = File(directory, "already-queued.jpg").apply { writeText("keep") }

            val failedDeletes = rollbackUncommittedScreenshotFiles(listOf(firstAttemptFile, secondAttemptFile))

            assertEquals(emptyList<File>(), failedDeletes)
            assertEquals(false, firstAttemptFile.exists())
            assertEquals(false, secondAttemptFile.exists())
            assertEquals(true, alreadyQueuedFile.exists())
            assertEquals("keep", alreadyQueuedFile.readText())
        } finally {
            directory.deleteRecursively()
        }
    }


    @Test
    fun stagingRollbackReportsFilesWhoseDeletionWasRefused() {
        val directory = createTempDir(prefix = "share-staging-delete-refused-")
        try {
            val refusedFile = File(directory, "refused-capture.jpg").apply { writeText("keep for retry") }
            val missingFile = File(directory, "already-missing-capture.jpg")

            val failedDeletes = rollbackUncommittedScreenshotFiles(
                listOf(refusedFile, missingFile),
                deleteFile = { file -> file == missingFile }
            )

            assertEquals(listOf(refusedFile), failedDeletes)
            assertEquals(true, refusedFile.exists())
            assertEquals("keep for retry", refusedFile.readText())
        } finally {
            directory.deleteRecursively()
        }
    }

    private fun captureFailure(block: () -> Unit): Throwable {
        try {
            block()
        } catch (failure: Throwable) {
            return failure
        }
        throw AssertionError("Expected fatal failure to be rethrown")
    }
}

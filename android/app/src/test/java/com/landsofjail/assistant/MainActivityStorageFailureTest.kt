package com.landsofjail.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class MainActivityStorageFailureTest {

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

    private fun captureFailure(block: () -> Unit): Throwable {
        try {
            block()
        } catch (failure: Throwable) {
            return failure
        }
        throw AssertionError("Expected fatal failure to be rethrown")
    }
}

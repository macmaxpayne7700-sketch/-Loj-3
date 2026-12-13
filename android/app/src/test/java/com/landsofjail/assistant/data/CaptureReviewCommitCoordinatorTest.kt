package com.landsofjail.assistant.data

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CaptureReviewCommitCoordinatorTest {
    @Test
    fun queueItemProducesStableAnalysisIdentity() {
        assertEquals("capture-queue-123", captureAnalysisIdForQueueItem("queue-123"))
        assertEquals(
            captureAnalysisIdForQueueItem("queue-123"),
            captureAnalysisIdForQueueItem("queue-123")
        )
    }

    @Test
    fun blankQueueItemIdentityIsRejected() {
        try {
            captureAnalysisIdForQueueItem(" ")
            throw AssertionError("Expected a blank queue ID to be rejected.")
        } catch (failure: IllegalArgumentException) {
            assertTrue(failure.message.orEmpty().contains("ID"))
        }
    }

    @Test
    fun profileCommitAlwaysPrecedesReviewCompletion() = runBlocking {
        val events = mutableListOf<String>()

        val completed = commitProfileBeforeCompletingReview(
            persistProfile = {
                events += "profile-commit"
                true
            },
            completeReview = { events += "queue-review-complete" }
        )

        assertTrue(completed)
        assertEquals(listOf("profile-commit", "queue-review-complete"), events)
    }

    @Test
    fun failedProfileCommitLeavesReviewPending() = runBlocking {
        var reviewCompleted = false

        val completed = commitProfileBeforeCompletingReview(
            persistProfile = { false },
            completeReview = { reviewCompleted = true }
        )

        assertFalse(completed)
        assertFalse(reviewCompleted)
    }

    @Test
    fun profileCommitExceptionDoesNotCompleteReview() = runBlocking {
        var reviewCompleted = false

        try {
            commitProfileBeforeCompletingReview(
                persistProfile = { throw IllegalStateException("disk failure") },
                completeReview = { reviewCompleted = true }
            )
            throw AssertionError("Expected the profile commit exception to propagate.")
        } catch (failure: IllegalStateException) {
            assertEquals("disk failure", failure.message)
            assertFalse(reviewCompleted)
        }
    }
}

package com.landsofjail.assistant.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class FcmMessagingServiceTest {

    @Test
    fun fatalRuntimeFailuresAreNeverDowngradedToPushUnavailable() {
        val outOfMemory = OutOfMemoryError("test")
        val threadDeath = ThreadDeath()
        val linkage = LinkageError("test")

        assertSame(outOfMemory, captureFailure { rethrowFatalFcmFailure(outOfMemory) })
        assertSame(threadDeath, captureFailure { rethrowFatalFcmFailure(threadDeath) })
        assertSame(linkage, captureFailure { rethrowFatalFcmFailure(linkage) })
    }

    @Test
    fun ordinaryPushFailureRemainsRecoverable() {
        val failure = IllegalStateException("Firebase temporarily unavailable")
        rethrowFatalFcmFailure(failure)
        assertEquals("Firebase temporarily unavailable", failure.message)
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

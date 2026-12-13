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

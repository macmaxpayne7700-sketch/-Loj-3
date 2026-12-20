package com.landsofjail.assistant.capture

import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse

class ScreenCaptureSourceCleanupFailureTest {
    @Test
    fun fatalMemoryFailureIsRethrown() {
        val failure = OutOfMemoryError("simulated")
        assertFailsWith<OutOfMemoryError> {
            rethrowFatalCaptureSourceDeleteFailure(failure)
        }
    }

    @Test
    fun threadDeathIsRethrown() {
        val failure = ThreadDeath()
        assertFailsWith<ThreadDeath> {
            rethrowFatalCaptureSourceDeleteFailure(failure)
        }
    }

    @Test
    fun nativeLinkageFailureIsRethrown() {
        val failure = UnsatisfiedLinkError("simulated")
        assertFailsWith<UnsatisfiedLinkError> {
            rethrowFatalCaptureSourceDeleteFailure(failure)
        }
    }

    @Test
    fun ordinaryFileFailureIsNotPromotedToFatal() {
        assertFalse(IllegalStateException("ordinary I/O failure").let {
            runCatching { rethrowFatalCaptureSourceDeleteFailure(it) }.isFailure
        })
    }
}

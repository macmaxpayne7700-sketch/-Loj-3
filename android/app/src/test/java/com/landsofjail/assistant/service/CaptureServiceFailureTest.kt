package com.landsofjail.assistant.service

import kotlin.test.Test
import kotlin.test.assertFailsWith

class CaptureServiceFailureTest {
    @Test
    fun outOfMemoryIsRethrown() {
        assertFailsWith<OutOfMemoryError> {
            rethrowFatalCaptureServiceFailure(OutOfMemoryError("simulated"))
        }
    }

    @Test
    fun threadDeathIsRethrown() {
        assertFailsWith<ThreadDeath> {
            rethrowFatalCaptureServiceFailure(ThreadDeath())
        }
    }

    @Test
    fun nativeLinkageFailureIsRethrown() {
        assertFailsWith<UnsatisfiedLinkError> {
            rethrowFatalCaptureServiceFailure(UnsatisfiedLinkError("simulated"))
        }
    }

    @Test
    fun ordinaryFailureIsNotPromotedToFatal() {
        rethrowFatalCaptureServiceFailure(IllegalStateException("ordinary failure"))
    }
}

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
    fun captureResolutionGuardAcceptsAtLimitAndRejectsAboveLimit() {
        kotlin.test.assertTrue(isCaptureResolutionWithinLimit(4000, 3000))
        kotlin.test.assertFalse(isCaptureResolutionWithinLimit(4001, 3000))
        kotlin.test.assertFalse(isCaptureResolutionWithinLimit(0, 100))
        kotlin.test.assertFalse(isCaptureResolutionWithinLimit(-1, 100))
        kotlin.test.assertFalse(isCaptureResolutionWithinLimit(100, 100, maxPixels = 0L))
        kotlin.test.assertFalse(isCaptureResolutionWithinLimit(Int.MAX_VALUE, Int.MAX_VALUE))
    }

    @Test
    fun ordinaryFailureIsNotPromotedToFatal() {
        rethrowFatalCaptureServiceFailure(IllegalStateException("ordinary failure"))
    }
}

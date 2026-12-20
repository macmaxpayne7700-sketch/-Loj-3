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
    fun paddedCaptureBufferMustFitMemoryLimitAndValidRowLayout() {
        kotlin.test.assertEquals(100, boundedCaptureBufferWidth(100, 100, 4, 400))
        kotlin.test.assertEquals(102, boundedCaptureBufferWidth(100, 100, 4, 408))
        kotlin.test.assertNull(boundedCaptureBufferWidth(100, 100, 4, 399))
        kotlin.test.assertNull(boundedCaptureBufferWidth(100, 100, 0, 400))
        kotlin.test.assertNull(boundedCaptureBufferWidth(4000, 3000, 4, 16_400))
    }

    @Test
    fun captureRequiresAnExplicitNonBlankOriginatingProfile() {
        kotlin.test.assertEquals("profile-main", resolveCaptureProfileId("profile-main"))
        kotlin.test.assertEquals("profile-2", resolveCaptureProfileId("profile-2"))
        kotlin.test.assertNull(resolveCaptureProfileId(null))
        kotlin.test.assertNull(resolveCaptureProfileId(""))
        kotlin.test.assertNull(resolveCaptureProfileId("   "))
        kotlin.test.assertNull(resolveCaptureProfileId(" profile-2"))
        kotlin.test.assertNull(resolveCaptureProfileId("profile-2 "))
    }

    @Test
    fun ordinaryFailureIsNotPromotedToFatal() {
        rethrowFatalCaptureServiceFailure(IllegalStateException("ordinary failure"))
    }
}

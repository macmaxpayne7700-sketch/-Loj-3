package com.landsofjail.assistant.service

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class CaptureOperationGuardTest {
    @Test
    fun currentCaptureRequiresSameGenerationAndSameAuthenticatedUser() {
        val guard = CaptureOperationGuard()
        val token = assertNotNull(guard.begin("user-a"))

        assertTrue(guard.isCurrent(token, "user-a", "user-a", false))
        assertFalse(guard.isCurrent(token, "user-a", "user-b", false))
        assertFalse(guard.isCurrent(token, "user-a", null, false))
        assertFalse(guard.isCurrent(token, "user-a", "user-a", true))
    }

    @Test
    fun invalidationRejectsDelayedCallbacksAndCannotBeReused() {
        val guard = CaptureOperationGuard()
        val oldToken = assertNotNull(guard.begin("user-a"))
        guard.invalidate()

        assertFalse(guard.isCurrent(oldToken, "user-a", "user-a", false))
        val newToken = assertNotNull(guard.begin("user-a"))
        assertTrue(newToken > oldToken)
        assertFalse(guard.isCurrent(oldToken, "user-a", "user-a", false))
        assertTrue(guard.isCurrent(newToken, "user-a", "user-a", false))
    }

    @Test
    fun accountSwitchAndBlankIdentityAreRejected() {
        val guard = CaptureOperationGuard()
        assertFalse(guard.begin(" ").let { it != null })
        val token = assertNotNull(guard.begin("user-a"))
        assertFalse(guard.isCurrent(token, "user-a", "user-b", false))
        assertFalse(guard.isCurrent(token, "user-b", "user-a", false))
    }
}

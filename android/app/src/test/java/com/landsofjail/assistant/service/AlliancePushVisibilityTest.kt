package com.landsofjail.assistant.service

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AlliancePushVisibilityTest {
    @Test
    fun signedOutDeviceDoesNotShowAlliancePush() {
        assertFalse(shouldDisplayAlliancePush(true, null, "user-a", true))
    }

    @Test
    fun pushForAnotherAccountIsSuppressedAfterAccountSwitch() {
        assertFalse(shouldDisplayAlliancePush(true, "user-b", "user-a", true))
    }

    @Test
    fun missingRecipientIdentityIsRejected() {
        assertFalse(shouldDisplayAlliancePush(true, "user-a", null, true))
        assertFalse(shouldDisplayAlliancePush(true, "user-a", "", true))
    }

    @Test
    fun deniedNotificationPermissionSuppressesPush() {
        assertFalse(shouldDisplayAlliancePush(false, "user-a", "user-a", true))
    }

    @Test
    fun missingMessageBodySuppressesPush() {
        assertFalse(shouldDisplayAlliancePush(true, "user-a", "user-a", false))
    }

    @Test
    fun onlyTheMatchingActiveAccountCanShowPush() {
        assertTrue(shouldDisplayAlliancePush(true, "user-a", "user-a", true))
    }
}

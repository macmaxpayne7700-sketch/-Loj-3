package com.landsofjail.assistant.service

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AlliancePushVisibilityTest {
    @Test
    fun signedOutDeviceDoesNotShowAlliancePush() {
        assertFalse(shouldDisplayAlliancePush(true, false, true))
    }

    @Test
    fun deniedNotificationPermissionSuppressesPush() {
        assertFalse(shouldDisplayAlliancePush(false, true, true))
    }

    @Test
    fun missingMessageBodySuppressesPush() {
        assertFalse(shouldDisplayAlliancePush(true, true, false))
    }

    @Test
    fun signedInDeviceWithPermissionAndBodyCanShowPush() {
        assertTrue(shouldDisplayAlliancePush(true, true, true))
    }
}

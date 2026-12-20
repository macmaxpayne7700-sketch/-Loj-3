package com.landsofjail.assistant

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AllianceNotificationNavigationTest {
    @Test
    fun onlyExplicitAlliancePushWithMessageIdRequestsAllianceNavigation() {
        assertTrue(isAllianceNotificationIntent(true, "message-123"))
        assertFalse(isAllianceNotificationIntent(false, "message-123"))
        assertFalse(isAllianceNotificationIntent(true, null))
        assertFalse(isAllianceNotificationIntent(true, ""))
        assertFalse(isAllianceNotificationIntent(false, null))
    }
}

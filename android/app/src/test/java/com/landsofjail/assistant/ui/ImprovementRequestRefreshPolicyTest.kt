package com.landsofjail.assistant.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ImprovementRequestRefreshPolicyTest {
    @Test
    fun skipsLifecycleRefreshWhenAnotherRefreshIsRunning() {
        assertFalse(shouldStartImprovementRequestRefresh(isLoading = true, force = false))
    }

    @Test
    fun startsRefreshWhenIdle() {
        assertTrue(shouldStartImprovementRequestRefresh(isLoading = false, force = false))
    }

    @Test
    fun explicitRefreshCanSupersedeAnInFlightRead() {
        assertTrue(shouldStartImprovementRequestRefresh(isLoading = true, force = true))
    }
}

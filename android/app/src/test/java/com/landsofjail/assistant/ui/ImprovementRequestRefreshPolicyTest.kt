package com.landsofjail.assistant.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ImprovementRequestRefreshPolicyTest {
    @Test
    fun skipsLifecycleRefreshWhenSameAccountIsAlreadyLoading() {
        assertFalse(shouldStartImprovementRequestRefresh(isLoading = true, sameAccount = true, force = false))
    }

    @Test
    fun startsRefreshWhenIdle() {
        assertTrue(shouldStartImprovementRequestRefresh(isLoading = false, sameAccount = false, force = false))
    }

    @Test
    fun accountSwitchCanStartWhilePreviousAccountIsLoading() {
        assertTrue(shouldStartImprovementRequestRefresh(isLoading = true, sameAccount = false, force = false))
    }

    @Test
    fun explicitRefreshCanSupersedeAnInFlightRead() {
        assertTrue(shouldStartImprovementRequestRefresh(isLoading = true, sameAccount = true, force = true))
    }
}

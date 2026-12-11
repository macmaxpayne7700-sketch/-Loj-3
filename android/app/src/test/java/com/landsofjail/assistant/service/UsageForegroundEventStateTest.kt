package com.landsofjail.assistant.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UsageForegroundEventStateTest {
    @Test
    fun backgroundTransitionClearsPreviouslyForegroundPackage() {
        val state = UsageForegroundEventState()

        state.record("com.justgame.jails", 100L, true)
        assertEquals("com.justgame.jails", state.currentPackage())

        state.record("com.justgame.jails", 200L, false)
        assertNull(state.currentPackage())
    }

    @Test
    fun mostRecentPackageTransitionWinsAcrossApplications() {
        val state = UsageForegroundEventState()

        state.record("com.justgame.jails", 100L, true)
        state.record("com.android.launcher", 150L, true)

        assertEquals("com.android.launcher", state.currentPackage())
    }

    @Test
    fun olderEventsCannotOverwriteNewerForegroundState() {
        val state = UsageForegroundEventState()

        state.record("com.android.launcher", 200L, true)
        state.record("com.justgame.jails", 100L, true)

        assertEquals("com.android.launcher", state.currentPackage())
    }

    @Test
    fun gameCanReturnToForegroundAfterBackgroundTransition() {
        val state = UsageForegroundEventState()

        state.record("com.justgame.jails", 100L, true)
        state.record("com.justgame.jails", 200L, false)
        state.record("com.justgame.jails", 300L, true)

        assertEquals("com.justgame.jails", state.currentPackage())
    }
}

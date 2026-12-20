package com.landsofjail.assistant.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UsageForegroundEventStateTest {
    @Test
    fun revokedUsageAccessReturnsUnavailableInsteadOfCrashingCaller() {
        val result = queryUsageEventsSafely<String> {
            throw SecurityException("Usage access revoked")
        }

        assertNull(result)
    }

    @Test
    fun successfulUsageEventsQueryPreservesItsResult() {
        val result = queryUsageEventsSafely { "events" }

        assertEquals("events", result)
    }

    @Test
    fun usageEventsWindowIsAlwaysOrderedAndHandlesClockRollback() {
        assertEquals(
            UsageEventsQueryWindow(7_000L, 10_000L),
            usageEventsQueryWindow(9_000L, 10_000L, 86_400_000L)
        )
        assertEquals(
            UsageEventsQueryWindow(0L, 10_000L),
            usageEventsQueryWindow(10_000L, 10_000L, 86_400_000L)
        )
        assertEquals(
            UsageEventsQueryWindow(0L, 5_000L),
            usageEventsQueryWindow(10_000L, 5_000L, 86_400_000L)
        )
        assertEquals(
            UsageEventsQueryWindow(0L, 1L),
            usageEventsQueryWindow(0L, 1L, Long.MAX_VALUE)
        )
        assertEquals(null, usageEventsQueryWindow(0L, 0L, 1L))
    }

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

    @Test
    fun conflictingTransitionsAtSameTimestampClearForegroundState() {
        val state = UsageForegroundEventState()

        state.record("com.justgame.jails", 100L, true)
        state.record("com.justgame.jails", 100L, false)

        assertNull(state.currentPackage())
    }

    @Test
    fun conflictingSameTimestampTransitionsAreAmbiguousRegardlessOfOrder() {
        val foregroundThenBackground = UsageForegroundEventState()
        foregroundThenBackground.record("com.justgame.jails", 100L, true)
        foregroundThenBackground.record("com.justgame.jails", 100L, false)

        val backgroundThenForeground = UsageForegroundEventState()
        backgroundThenForeground.record("com.justgame.jails", 100L, false)
        backgroundThenForeground.record("com.justgame.jails", 100L, true)

        assertNull(foregroundThenBackground.currentPackage())
        assertNull(backgroundThenForeground.currentPackage())
    }

    @Test
    fun repeatedIdenticalTransitionAtSameTimestampIsIdempotent() {
        val state = UsageForegroundEventState()

        state.record("com.justgame.jails", 100L, true)
        state.record("com.justgame.jails", 100L, true)

        assertEquals("com.justgame.jails", state.currentPackage())
    }

    @Test
    fun strictlyNewerTransitionResolvesPreviousTimestampAmbiguity() {
        val state = UsageForegroundEventState()

        state.record("com.justgame.jails", 100L, true)
        state.record("com.justgame.jails", 100L, false)
        assertNull(state.currentPackage())

        state.record("com.justgame.jails", 101L, true)

        assertEquals("com.justgame.jails", state.currentPackage())
    }

    @Test
    fun resetClearsCachedPackageAndTimestampForNextMonitoringSession() {
        val state = UsageForegroundEventState()

        state.record("com.justgame.jails", 500L, true)
        state.reset()

        assertNull(state.currentPackage())
        state.record("com.android.launcher", 100L, true)

        assertEquals("com.android.launcher", state.currentPackage())
    }
}

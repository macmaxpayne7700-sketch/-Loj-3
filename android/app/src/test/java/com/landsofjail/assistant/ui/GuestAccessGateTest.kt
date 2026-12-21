package com.landsofjail.assistant.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class GuestAccessGateTest {
    @Test
    fun sameBootUsesMonotonicElapsedTime() {
        assertEquals(
            75_000L,
            guestAccessRemainingMillis(
                storedRemainingMillis = 100_000L,
                elapsedSinceBaselineMillis = 25_000L,
                wallSinceLastCheckMillis = 25_000L,
                rebootDetected = false
            )
        )
    }

    @Test
    fun rebootUsesWallClockDeltaToBridgeTheGap() {
        assertEquals(
            40_000L,
            guestAccessRemainingMillis(
                storedRemainingMillis = 100_000L,
                elapsedSinceBaselineMillis = 0L,
                wallSinceLastCheckMillis = 60_000L,
                rebootDetected = true
            )
        )
    }

    @Test
    fun fullTwoMinuteWindowExpiresAtItsExactBoundary() {
        assertEquals(
            0L,
            guestAccessRemainingMillis(
                storedRemainingMillis = GuestAccessGate.DURATION_MILLIS,
                elapsedSinceBaselineMillis = GuestAccessGate.DURATION_MILLIS,
                wallSinceLastCheckMillis = GuestAccessGate.DURATION_MILLIS,
                rebootDetected = false
            )
        )
    }

    @Test
    fun clockRollbackExpiresRatherThanExtendingGuestAccess() {
        assertEquals(
            0L,
            guestAccessRemainingMillis(
                storedRemainingMillis = 100_000L,
                elapsedSinceBaselineMillis = 10_000L,
                wallSinceLastCheckMillis = -1L,
                rebootDetected = false
            )
        )
    }

    @Test
    fun elapsedTimeCannotIncreaseTheRemainingWindow() {
        assertEquals(
            0L,
            guestAccessRemainingMillis(
                storedRemainingMillis = 10_000L,
                elapsedSinceBaselineMillis = -1L,
                wallSinceLastCheckMillis = 0L,
                rebootDetected = false
            )
        )
    }
}

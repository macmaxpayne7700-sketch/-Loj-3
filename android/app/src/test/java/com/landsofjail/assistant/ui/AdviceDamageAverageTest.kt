package com.landsofjail.assistant.ui

import java.math.BigInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class AdviceDamageAverageTest {
    @Test
    fun emptyDamageHistoryHasNoAverage() {
        assertNull(averageGorillaDamage(emptyList()))
    }

    @Test
    fun averageDoesNotOverflowWhenDamageTotalsExceedLongRange() {
        val maximum = Long.MAX_VALUE
        assertEquals(
            BigInteger.valueOf(maximum),
            averageGorillaDamage(listOf(maximum, maximum))
        )
    }

    @Test
    fun fractionalAverageUsesIntegerFloor() {
        assertEquals(
            BigInteger.valueOf(10L),
            averageGorillaDamage(listOf(10L, 11L))
        )
    }

    @Test
    fun negativeDamageIsRejected() {
        assertFailsWith<IllegalArgumentException> {
            averageGorillaDamage(listOf(100L, -1L))
        }
    }
}

    @Test
    fun trialCageAcceptsOnlyLeaderAndJoinerPositions() {
        assertTrue(isTrialCagePositionSupported("leader"))
        assertTrue(isTrialCagePositionSupported("joiner"))
        assertFalse(isTrialCagePositionSupported("solo"))
        assertFalse(isTrialCagePositionSupported(""))
        assertFalse(isTrialCagePositionSupported("garrison"))
    }


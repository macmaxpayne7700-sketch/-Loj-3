package com.landsofjail.assistant.model

import org.junit.Assert.assertEquals
import org.junit.Test

class RallyTroopRatioTest {
    @Test
    fun mixedCageRatioProducesExactCountsForCapacity() {
        val allocation = calculateRallyTroopAllocation(
            100_001L,
            RallyTroopRatio(shieldPercent = 0, bomberPercent = 10, shooterPercent = 90)
        )

        assertEquals(0L, allocation.shield)
        assertEquals(10_000L, allocation.bomber)
        assertEquals(90_001L, allocation.shooter)
        assertEquals(100_001L, allocation.total())
    }

    @Test
    fun adaCandidateRatioProducesExpectedCounts() {
        val allocation = calculateRallyTroopAllocation(
            100_000L,
            RallyTroopRatio(shieldPercent = 1, bomberPercent = 9, shooterPercent = 90)
        )

        assertEquals(1_000L, allocation.shield)
        assertEquals(9_000L, allocation.bomber)
        assertEquals(90_000L, allocation.shooter)
    }

    @Test
    fun largestRemainderIsDeterministicForSmallMarches() {
        val allocation = calculateRallyTroopAllocation(
            1L,
            RallyTroopRatio(shieldPercent = 0, bomberPercent = 50, shooterPercent = 50)
        )

        assertEquals(0L, allocation.shield)
        assertEquals(1L, allocation.bomber)
        assertEquals(0L, allocation.shooter)
        assertEquals(1L, allocation.total())
    }

    @Test
    fun allocationSupportsMaximumLongCapacityWithoutOverflow() {
        val allocation = calculateRallyTroopAllocation(
            Long.MAX_VALUE,
            RallyTroopRatio(shieldPercent = 1, bomberPercent = 9, shooterPercent = 90)
        )

        assertEquals(Long.MAX_VALUE, allocation.total())
    }

    @Test(expected = IllegalArgumentException::class)
    fun allocationConstructorRejectsOverflowingTroopTotal() {
        RallyTroopAllocation(
            shield = Long.MAX_VALUE,
            bomber = 1L,
            shooter = 0L
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun allocationConstructorRejectsOverflowInFinalAddition() {
        RallyTroopAllocation(
            shield = Long.MAX_VALUE - 1L,
            bomber = 0L,
            shooter = 2L
        )
    }

    @Test
    fun zeroCapacityProducesZeroCounts() {
        val allocation = calculateRallyTroopAllocation(
            0L,
            RallyTroopRatio(shieldPercent = 0, bomberPercent = 0, shooterPercent = 100)
        )

        assertEquals(0L, allocation.total())
    }

    @Test(expected = IllegalArgumentException::class)
    fun invalidPercentageTotalIsRejected() {
        RallyTroopRatio(shieldPercent = 0, bomberPercent = 10, shooterPercent = 89)
    }

    @Test(expected = IllegalArgumentException::class)
    fun negativeCapacityIsRejected() {
        calculateRallyTroopAllocation(
            -1L,
            RallyTroopRatio(shieldPercent = 0, bomberPercent = 10, shooterPercent = 90)
        )
    }
}

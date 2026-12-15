package com.landsofjail.assistant.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UsageEventsQueryWindowTest {
    @Test
    fun rejectsNonPositiveEndTime() {
        assertNull(usageEventsQueryWindow(0L, 0L, 86_400_000L))
        assertNull(usageEventsQueryWindow(0L, -1L, 86_400_000L))
    }

    @Test
    fun initialQueryUsesBoundedHistoryWindow() {
        assertEquals(
            UsageEventsQueryWindow(40_000L, 50_000L),
            usageEventsQueryWindow(0L, 50_000L, 10_000L)
        )
    }

    @Test
    fun incrementalQueryIncludesTwoSecondOverlap() {
        assertEquals(
            UsageEventsQueryWindow(48_000L, 60_000L),
            usageEventsQueryWindow(50_000L, 60_000L, 86_400_000L)
        )
    }

    @Test
    fun clockRollbackResetsToFallbackWindow() {
        assertEquals(
            UsageEventsQueryWindow(40_000L, 50_000L),
            usageEventsQueryWindow(60_000L, 50_000L, 10_000L)
        )
    }

    @Test
    fun extremeTimestampsDoNotOverflowWindowArithmetic() {
        assertEquals(
            UsageEventsQueryWindow(0L, Long.MAX_VALUE),
            usageEventsQueryWindow(0L, Long.MAX_VALUE, Long.MAX_VALUE)
        )
    }

    @Test
    fun nonPositiveWindowIsClampedToOneMillisecond() {
        assertEquals(
            UsageEventsQueryWindow(49_999L, 50_000L),
            usageEventsQueryWindow(0L, 50_000L, 0L)
        )
    }
}

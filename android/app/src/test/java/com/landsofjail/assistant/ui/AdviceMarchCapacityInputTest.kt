package com.landsofjail.assistant.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AdviceMarchCapacityInputTest {
    @Test fun acceptsPositiveWholeNumbersIncludingLongMaximum() {
        assertEquals(1L, parsePositiveMarchCapacity("1"))
        assertEquals(Long.MAX_VALUE, parsePositiveMarchCapacity(Long.MAX_VALUE.toString()))
        assertEquals(123L, parsePositiveMarchCapacity(" 123 "))
    }
    @Test fun rejectsEmptyZeroNegativeDecimalAndSeparators() {
        listOf("", " ", "0", "-12", "1.5", "1,500", "1 500", "１２３").forEach {
            assertNull("input=$it", parsePositiveMarchCapacity(it))
        }
    }
    @Test fun rejectsValuesOutsideLongRangeWithoutTruncating() {
        assertNull(parsePositiveMarchCapacity("9223372036854775808"))
        assertNull(parsePositiveMarchCapacity("1234567890123456789012345"))
    }
}

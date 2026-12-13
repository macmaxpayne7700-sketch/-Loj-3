package com.landsofjail.assistant.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ResourceQuantityTest {
    @Test
    fun acceptsWholeNonNegativeResourceCounts() {
        assertEquals(0L, 0.0.toNonNegativeWholeLongOrNull())
        assertEquals(1500L, 1500.0.toNonNegativeWholeLongOrNull())
    }

    @Test
    fun rejectsFractionalNegativeAndNonFiniteValues() {
        assertNull(1.5.toNonNegativeWholeLongOrNull())
        assertNull((-1.0).toNonNegativeWholeLongOrNull())
        assertNull(Double.NaN.toNonNegativeWholeLongOrNull())
        assertNull(Double.POSITIVE_INFINITY.toNonNegativeWholeLongOrNull())
    }

    @Test
    fun rejectsValuesOutsideLongRange() {
        assertNull(9_223_372_036_854_775_808.0.toNonNegativeWholeLongOrNull())
    }

    @Test
    fun nullableOcrQuantityRemainsUnknown() {
        val missing: Double? = null
        assertNull(missing.toNonNegativeWholeLongOrNull())
    }
}

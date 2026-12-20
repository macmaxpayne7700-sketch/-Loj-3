package com.landsofjail.assistant.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProgressionLegacyStockParsingTest {
    @Test
    fun acceptsNonNegativeWholeLegacyNumbersWithinLongRange() {
        assertEquals(0L, parseLegacyInventoryStockValue(0))
        assertEquals(42L, parseLegacyInventoryStockValue(42L))
        assertEquals(125L, parseLegacyInventoryStockValue(125f))
    }

    @Test
    fun rejectsNegativeFractionalAndNonFiniteLegacyNumbers() {
        assertNull(parseLegacyInventoryStockValue(-1))
        assertNull(parseLegacyInventoryStockValue(-1f))
        assertNull(parseLegacyInventoryStockValue(1.5f))
        assertNull(parseLegacyInventoryStockValue(Float.NaN))
        assertNull(parseLegacyInventoryStockValue(Float.POSITIVE_INFINITY))
    }

    @Test
    fun rejectsFloatValuesThatWouldSaturateLong() {
        assertNull(parseLegacyInventoryStockValue(9.223372E18f))
    }

    @Test
    fun rejectsUnexpectedLegacyTypes() {
        assertNull(parseLegacyInventoryStockValue("123"))
        assertNull(parseLegacyInventoryStockValue(12.0))
        assertNull(parseLegacyInventoryStockValue(null))
    }
}

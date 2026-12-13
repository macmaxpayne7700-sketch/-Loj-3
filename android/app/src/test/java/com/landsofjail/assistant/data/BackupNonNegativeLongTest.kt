package com.landsofjail.assistant.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BackupNonNegativeLongTest {
    @Test
    fun acceptsRepresentableNonNegativeIntegralNumbers() {
        assertEquals(0L, parseBackupNonNegativeLong(0))
        assertEquals(42L, parseBackupNonNegativeLong(42L))
        assertEquals(123L, parseBackupNonNegativeLong(123.0))
        assertEquals(1_000L, parseBackupNonNegativeLong(1_000.0))
    }

    @Test
    fun rejectsNegativeFractionalAndNonFiniteNumbers() {
        assertNull(parseBackupNonNegativeLong(-1L))
        assertNull(parseBackupNonNegativeLong(-0.5))
        assertNull(parseBackupNonNegativeLong(1.25))
        assertNull(parseBackupNonNegativeLong(Double.NaN))
        assertNull(parseBackupNonNegativeLong(Double.POSITIVE_INFINITY))
    }

    @Test
    fun rejectsLongOverflowBeforeConversionCanSaturate() {
        assertNull(parseBackupNonNegativeLong(9_223_372_036_854_775_808.0))
        assertNull(parseBackupNonNegativeLong(Double.MAX_VALUE))
    }

    @Test
    fun rejectsUnexpectedJsonTypes() {
        assertNull(parseBackupNonNegativeLong("123"))
        assertNull(parseBackupNonNegativeLong(true))
        assertNull(parseBackupNonNegativeLong(null))
    }
}

package com.landsofjail.assistant.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class SeasonalThemeTest {
    @Test
    fun mapsAllMonthsToTheExpectedSeasonalAccent() {
        val expected = mapOf(
            1 to 0xFF60A5FA,
            2 to 0xFF60A5FA,
            3 to 0xFF4ADE80,
            4 to 0xFF4ADE80,
            5 to 0xFF4ADE80,
            6 to 0xFFFBBF24,
            7 to 0xFFFBBF24,
            8 to 0xFFFBBF24,
            9 to 0xFFF97316,
            10 to 0xFFF97316,
            11 to 0xFFF97316,
            12 to 0xFF60A5FA
        )

        expected.forEach { (month, color) ->
            assertEquals("Unexpected accent for month $month", color, seasonalAccentArgbForMonth(month))
        }
    }

    @Test
    fun rejectsMonthsOutsideCalendarRange() {
        listOf(-1, 0, 13).forEach { month ->
            assertThrows(IllegalArgumentException::class.java) {
                seasonalAccentArgbForMonth(month)
            }
        }
    }
}

package com.landsofjail.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class SeasonalLauncherIconTest {
    @Test
    fun mapsEveryCalendarMonthToTheExpectedSeasonalIcon() {
        val expected = mapOf(
            1 to "MainActivityWinter",
            2 to "MainActivityWinter",
            3 to "MainActivitySpring",
            4 to "MainActivitySpring",
            5 to "MainActivitySpring",
            6 to "MainActivitySummer",
            7 to "MainActivitySummer",
            8 to "MainActivitySummer",
            9 to "MainActivityAutumn",
            10 to "MainActivityAutumn",
            11 to "MainActivityAutumn",
            12 to "MainActivityWinter"
        )

        expected.forEach { (month, alias) ->
            assertEquals("Unexpected seasonal launcher for month $month", alias, SeasonalLauncherIcon.aliasForMonth(month))
        }
    }
    @Test
    fun rejectsMonthsOutsideCalendarRange() {
        assertThrows(IllegalArgumentException::class.java) {
            SeasonalLauncherIcon.aliasForMonth(0)
        }
        assertThrows(IllegalArgumentException::class.java) {
            SeasonalLauncherIcon.aliasForMonth(13)
        }
        assertThrows(IllegalArgumentException::class.java) {
            SeasonalLauncherIcon.aliasForMonth(-1)
        }
    }

}

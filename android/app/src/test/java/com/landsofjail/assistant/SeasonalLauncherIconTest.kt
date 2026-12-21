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

    @Test
    fun everyMonthEnablesExactlyOneKnownLauncherAlias() {
        val knownAliases = setOf(
            "MainActivityWinter",
            "MainActivitySpring",
            "MainActivitySummer",
            "MainActivityAutumn"
        )

        for (month in 1..12) {
            val enabled = SeasonalLauncherIcon.enabledAliasesForMonth(month)
            assertEquals("Month $month must enable one launcher alias", 1, enabled.size)
            assertEquals(
                "Month $month must enable the alias for its season",
                setOf(SeasonalLauncherIcon.aliasForMonth(month)),
                enabled
            )
            assertEquals("Month $month must not return unknown aliases", true, knownAliases.containsAll(enabled))
        }
    }

    @Test
    fun enabledAliasSelectionRejectsInvalidMonths() {
        assertThrows(IllegalArgumentException::class.java) {
            SeasonalLauncherIcon.enabledAliasesForMonth(0)
        }
        assertThrows(IllegalArgumentException::class.java) {
            SeasonalLauncherIcon.enabledAliasesForMonth(13)
        }
    }

    @Test
    fun coachMascotUsesTheMatchingSeasonalWolfDrawable() {
        assertEquals(com.landsofjail.assistant.R.drawable.wolf_launcher_winter, SeasonalLauncherIcon.drawableForMonth(12))
        assertEquals(com.landsofjail.assistant.R.drawable.wolf_launcher_winter, SeasonalLauncherIcon.drawableForMonth(1))
        assertEquals(com.landsofjail.assistant.R.drawable.wolf_launcher_spring, SeasonalLauncherIcon.drawableForMonth(4))
        assertEquals(com.landsofjail.assistant.R.drawable.wolf_launcher_summer, SeasonalLauncherIcon.drawableForMonth(7))
        assertEquals(com.landsofjail.assistant.R.drawable.wolf_launcher_autumn, SeasonalLauncherIcon.drawableForMonth(10))
    }

}

package com.landsofjail.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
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
    fun seasonalRefreshEnablesTheNewAliasBeforeDisablingPreviousAliases() {
        for (month in 1..12) {
            val order = SeasonalLauncherIcon.aliasUpdateOrderForMonth(month)
            assertEquals(4, order.size)
            assertEquals(4, order.toSet().size)
            assertEquals(SeasonalLauncherIcon.aliasForMonth(month), order.first())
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
    fun manifestRegistersFourSeasonalLauncherAliasesWithOneDefaultAndRefreshesOnResume() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }.take(6)
        val project = roots.firstOrNull {
            java.io.File(it, "android/app/src/main/AndroidManifest.xml").isFile
        } ?: error("Cannot locate Android manifest")
        val manifest = java.io.File(project, "android/app/src/main/AndroidManifest.xml").readText()
        val aliases = Regex("""<activity-alias\b[^>]*>""").findAll(manifest).map { it.value }.toList()
        assertEquals("All four seasonal launcher aliases must be registered", 4, aliases.size)
        val enabled = aliases.filter { it.contains("android:enabled=" + "\"true\"") }
        assertEquals("Exactly one seasonal launcher must be enabled in the manifest by default", 1, enabled.size)
        assertTrue("Winter must be the default launcher icon in December", enabled.single().contains(".MainActivityWinter") && enabled.single().contains("@mipmap/ic_launcher_winter"))
        val seasons = listOf("winter" to "Winter", "spring" to "Spring", "summer" to "Summer", "autumn" to "Autumn")
        seasons.forEach { (season, alias) ->
            assertTrue("Missing launcher alias for $season", aliases.any {
                it.contains(".MainActivity$alias") && it.contains("@mipmap/ic_launcher_$season")
            })
        }
        val activity = java.io.File(project, "android/app/src/main/java/com/landsofjail/assistant/MainActivity.kt").readText()
        assertEquals("Seasonal icon must refresh at startup and when the app returns to foreground", 2,
            Regex("""SeasonalLauncherIcon\.refresh\(this\)""").findAll(activity).count())
    }

    @Test
    fun coachMascotUsesTheMatchingSeasonalWolfDrawable() {
        assertEquals(com.landsofjail.assistant.R.drawable.wolf_launcher_winter, SeasonalLauncherIcon.drawableForMonth(12))
        assertEquals(com.landsofjail.assistant.R.drawable.wolf_launcher_winter, SeasonalLauncherIcon.drawableForMonth(1))
        assertEquals(com.landsofjail.assistant.R.drawable.wolf_launcher_spring, SeasonalLauncherIcon.drawableForMonth(4))
        assertEquals(com.landsofjail.assistant.R.drawable.wolf_launcher_summer, SeasonalLauncherIcon.drawableForMonth(7))
        assertEquals(com.landsofjail.assistant.R.drawable.wolf_launcher_autumn, SeasonalLauncherIcon.drawableForMonth(10))
    }

    @Test
    fun eachLauncherAliasReferencesItsOwnDetailedSeasonalArtwork() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }
            .take(6)
        val project = roots.firstOrNull {
            java.io.File(it, "android/app/src/main/res/mipmap-anydpi-v26").isDirectory
        } ?: error("Cannot locate Android resources")
        listOf("winter", "spring", "summer", "autumn").forEach { season ->
            val adaptiveIcon = java.io.File(
                project,
                "android/app/src/main/res/mipmap-anydpi-v26/ic_launcher_${season}.xml"
            ).readText()
            val artwork = java.io.File(
                project,
                "android/app/src/main/res/drawable-nodpi/wolf_launcher_${season}.webp"
            )
            assertEquals(
                "Launcher alias must use its matching seasonal wolf",
                true,
                adaptiveIcon.contains("@drawable/wolf_launcher_${season}")
            )
            assertEquals("Seasonal wolf artwork must be present", true, artwork.isFile)
            assertEquals("Seasonal wolf artwork must not be empty", true, artwork.length() > 1000L)
        }
    }

}

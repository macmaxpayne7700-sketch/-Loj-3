package com.landsofjail.assistant.ui

import com.landsofjail.assistant.SeasonalLauncherIcon
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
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
    fun mapsAllMonthsToTheCoordinatedSeasonalSecondaryHighlight() {
        val expected = mapOf(
            1 to 0xFF8DDCFF,
            2 to 0xFF8DDCFF,
            3 to 0xFFA7F3D0,
            4 to 0xFFA7F3D0,
            5 to 0xFFA7F3D0,
            6 to 0xFFFFE7A3,
            7 to 0xFFFFE7A3,
            8 to 0xFFFFE7A3,
            9 to 0xFFFDBA74,
            10 to 0xFFFDBA74,
            11 to 0xFFFDBA74,
            12 to 0xFF8DDCFF
        )

        expected.forEach { (month, color) ->
            assertEquals("Unexpected secondary highlight for month $month", color, seasonalSecondaryArgbForMonth(month))
        }
    }

    @Test
    fun dashboardAccentAndLauncherIconAlwaysRepresentTheSameSeason() {
        val expectedAccentByAlias = mapOf(
            "MainActivityWinter" to 0xFF60A5FA,
            "MainActivitySpring" to 0xFF4ADE80,
            "MainActivitySummer" to 0xFFFBBF24,
            "MainActivityAutumn" to 0xFFF97316
        )
        val expectedSecondaryByAlias = mapOf(
            "MainActivityWinter" to 0xFF8DDCFF,
            "MainActivitySpring" to 0xFFA7F3D0,
            "MainActivitySummer" to 0xFFFFE7A3,
            "MainActivityAutumn" to 0xFFFDBA74
        )

        (1..12).forEach { month ->
            val alias = SeasonalLauncherIcon.aliasForMonth(month)
            assertEquals(
                "Dashboard primary accent and launcher icon disagree for month $month",
                expectedAccentByAlias.getValue(alias),
                seasonalAccentArgbForMonth(month)
            )
            assertEquals(
                "Dashboard secondary highlight and launcher icon disagree for month $month",
                expectedSecondaryByAlias.getValue(alias),
                seasonalSecondaryArgbForMonth(month)
            )
        }
    }

    @Test
    fun globalAppThemeUsesBothSeasonalAccentsForItsPrimaryAndTertiaryRoles() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }
            .take(6)
        val app = roots.map {
            java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/LandsOfJailApp.kt")
        }.firstOrNull { it.isFile }?.readText()
            ?: error("Cannot locate LandsOfJailApp.kt")
        assertTrue("Primary theme role must use the seasonal accent", app.contains("primary = seasonalAccent"))
        assertTrue("Tertiary theme role must use the coordinated seasonal secondary", app.contains("tertiary = seasonalSecondary"))
    }

    @Test
    fun adviceSourceLinksUseTheSeasonalThemeAccent() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }
            .take(6)
        val advice = roots.map {
            java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/AdviceScreen.kt")
        }.firstOrNull { it.isFile }?.readText()
            ?: error("Cannot locate AdviceScreen.kt")
        val sources = advice.substringAfter("Sources Internet, Photos & Dates")
        assertTrue("Advice source links must follow the active seasonal accent", sources.contains("color = MaterialTheme.colorScheme.primary"))
        assertTrue("The source-link title must not keep a fixed gold accent", !sources.contains("color = Color(0xFFFBBF24)"))
    }

    @Test
    fun improvementSignInPromptUsesTheSeasonalThemeAccent() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }
            .take(6)
        val screen = roots.map {
            java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/ImprovementRequestsScreen.kt")
        }.firstOrNull { it.isFile }?.readText()
            ?: error("Cannot locate ImprovementRequestsScreen.kt")
        val signInPrompt = screen.substringAfter("if (session == null) {").substringBefore("} else {")
        assertTrue("The sign-in prompt must follow the active seasonal accent", signInPrompt.contains("color = MaterialTheme.colorScheme.primary"))
        assertTrue("The sign-in prompt must not use a fixed gold accent", !signInPrompt.contains("Color(0xFFFBBF24)"))
    }

    @Test
    fun rejectsMonthsOutsideCalendarRange() {
        listOf(-1, 0, 13).forEach { month ->
            assertThrows(IllegalArgumentException::class.java) {
                seasonalAccentArgbForMonth(month)
            }
            assertThrows(IllegalArgumentException::class.java) {
                seasonalSecondaryArgbForMonth(month)
            }
        }
    }

    @Test
    fun everySeasonalAccentMeetsTextContrastOnActualDashboardSurfaces() {
        // Keep these values aligned with DashboardScreenExtracted's navy background
        // and standard card surface; the old generic test color was not used by the UI.
        val dashboardSurfaces = listOf(
            "dashboard navy" to 0xFF081E36,
            "dashboard card" to 0xFF103456
        )
        val minimumTextContrast = 4.5

        (1..12).forEach { month ->
            listOf(
                "primary accent" to seasonalAccentArgbForMonth(month),
                "secondary highlight" to seasonalSecondaryArgbForMonth(month)
            ).forEach { (label, color) ->
                dashboardSurfaces.forEach { (surfaceName, surface) ->
                    val ratio = contrastRatio(color, surface)
                    assertTrue(
                        "Month $month $label contrast on $surfaceName was $ratio:1; expected at least $minimumTextContrast:1",
                        ratio >= minimumTextContrast
                    )
                }
            }
        }
    }

    private fun contrastRatio(firstArgb: Long, secondArgb: Long): Double {
        val first = relativeLuminance(firstArgb)
        val second = relativeLuminance(secondArgb)
        return (maxOf(first, second) + 0.05) / (minOf(first, second) + 0.05)
    }

    private fun relativeLuminance(argb: Long): Double {
        fun linear(channel: Int): Double {
            val normalized = channel / 255.0
            return if (normalized <= 0.04045) normalized / 12.92
            else Math.pow((normalized + 0.055) / 1.055, 2.4)
        }

        val red = linear(((argb shr 16) and 0xFF).toInt())
        val green = linear(((argb shr 8) and 0xFF).toInt())
        val blue = linear((argb and 0xFF).toInt())
        return 0.2126 * red + 0.7152 * green + 0.0722 * blue
    }

    @Test
    fun heroRarityAndStarHighlightsFollowTheSeasonalThemeAccent() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }
            .take(6)
        val screen = roots.map {
            java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/HeroesScreen.kt")
        }.firstOrNull { it.isFile }?.readText()
            ?: error("Cannot locate HeroesScreen.kt")
        assertTrue("Hero rarity must use the active seasonal accent", screen.contains("Text(entry.rarete ?: \"—\", color = MaterialTheme.colorScheme.primary"))
        assertTrue("Hero star count must use the active seasonal accent", screen.contains("Text(owned.etoiles, color = MaterialTheme.colorScheme.primary"))
    }

    @Test
    fun forticladRemainingCostsFollowTheSeasonalThemeAccent() {
        val roots = generateSequence(java.io.File(System.getProperty("user.dir"))) { it.parentFile }
            .take(6)
        val screen = roots.map {
            java.io.File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/ResourcesScreen.kt")
        }.firstOrNull { it.isFile }?.readText()
            ?: error("Cannot locate ResourcesScreen.kt")
        val marker = "\${forticladCostLabels[8]} : FC"
        assertTrue("Forticlad remaining-cost row must be present", screen.contains(marker))
        val remainingCosts = screen.substringAfter(marker)
        assertTrue("Forticlad remaining-cost highlight must use the active seasonal accent", remainingCosts.substringBefore("fontWeight = FontWeight.Medium").contains("color = MaterialTheme.colorScheme.primary"))
    }
}

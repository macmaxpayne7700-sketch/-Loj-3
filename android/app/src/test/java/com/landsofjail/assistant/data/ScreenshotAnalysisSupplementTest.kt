package com.landsofjail.assistant.data

import com.landsofjail.assistant.model.HeroRecord
import com.landsofjail.assistant.model.PowerMetric
import com.landsofjail.assistant.model.ResourceRecord
import com.landsofjail.assistant.model.RobotRecord
import com.landsofjail.assistant.model.ScreenshotAnalysis
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenshotAnalysisSupplementTest {
    @Test
    fun keepsBackendValuesAndAddsMissingLocalCategories() {
        val remote = ScreenshotAnalysis(
            typeCapture = "profil",
            resumeCapture = "Analyse serveur",
            puissance = PowerMetric("663.9M", 663_900_000L, incertain = false),
            heros = listOf(HeroRecord("Ada", 80, "Niv. 80", incertain = false)),
            ressources = listOf(ResourceRecord("Food", "10M", 10_000_000.0, incertain = false))
        )
        val local = ScreenshotAnalysis(
            typeCapture = "ressources",
            resumeCapture = "OCR local",
            puissance = PowerMetric("600M", 600_000_000L, incertain = true),
            heros = listOf(
                HeroRecord("Ada", 70, "Niv. 70", incertain = true),
                HeroRecord("Marcus", 80, "Niv. 80", incertain = true)
            ),
            ressources = listOf(
                ResourceRecord("Nourriture", "9M", 9_000_000.0, incertain = true),
                ResourceRecord("Bois", "5M", 5_000_000.0, incertain = true)
            ),
            robots = listOf(RobotRecord("Phantom Cat", incertain = true))
        )

        val merged = supplementScreenshotAnalysis(remote, local)

        assertEquals("663.9M", merged.puissance?.puissanceTotaleTexte)
        assertEquals("10M", merged.ressources.first { it.nom == "Food" }.quantiteTexte)
        assertEquals(2, merged.heros.size)
        assertEquals("Niv. 80", merged.heros.first { it.nom == "Ada" }.niveauTexte)
        assertTrue(merged.heros.any { it.nom == "Marcus" && it.incertain })
        assertEquals(1, merged.robots.size)
        assertEquals("profil", merged.typeCapture)
        assertTrue(merged.resumeCapture.contains("Complément OCR local"))
    }

    @Test
    fun localOnlyAnalysisRemainsReviewableAndUncertain() {
        val local = ScreenshotAnalysis(
            typeCapture = "heros",
            resumeCapture = "OCR local",
            puissance = PowerMetric("12M", 12_000_000L, incertain = true),
            heros = listOf(HeroRecord("Edwin", null, "Niveau non lu", incertain = true))
        )

        val merged = supplementScreenshotAnalysis(ScreenshotAnalysis(), local)

        assertEquals("12M", merged.puissance?.puissanceTotaleTexte)
        assertTrue(merged.puissance?.incertain == true)
        assertTrue(merged.heros.single().incertain)
        assertFalse(merged.heros.single().niveau != null)
    }
}

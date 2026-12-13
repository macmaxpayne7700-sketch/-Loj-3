package com.landsofjail.assistant.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import org.junit.Test

class ProfileAnalysisMergeTest {
    @Test
    fun confirmedAnalysisMergesIntoProfileWithoutLosingExistingRecords() {
        val original = SavedPlayerProfile(
            id = "profile-main",
            name = "Main",
            analyses = listOf(ScreenshotAnalysis(id = "older")),
            heroes = listOf(HeroRecord(nom = "Ada", niveauTexte = "80")),
            robots = listOf(RobotRecord(nom = "Alpha", niveau = "5", puissance = "100")),
            resources = listOf(ResourceRecord(nom = "Food", quantiteTexte = "100", quantiteNumerique = 100.0)),
            currentPower = PowerMetric("1.2M")
        )
        val confirmed = ScreenshotAnalysis(
            id = "capture-1",
            resumeCapture = "Confirmed capture",
            puissance = PowerMetric("1.5M"),
            heros = listOf(HeroRecord(nom = "Edwin", niveauTexte = "70")),
            robots = listOf(RobotRecord(nom = "Beta", niveau = "3")),
            ressources = listOf(ResourceRecord(nom = "Wood", quantiteTexte = "250", quantiteNumerique = 250.0))
        )

        val merged = mergeScreenshotAnalysisIntoProfile(original, confirmed)

        assertEquals(listOf("capture-1", "older"), merged.analyses.map { it.id })
        assertEquals(setOf("Ada", "Edwin"), merged.heroes.map { it.nom }.toSet())
        assertEquals(setOf("Alpha", "Beta"), merged.robots.map { it.nom }.toSet())
        assertEquals(setOf("Food", "Wood"), merged.resources.map { it.nom }.toSet())
        assertEquals("1.5M", merged.currentPower?.puissanceTotaleTexte)
    }

    @Test
    fun replayingSameAnalysisReplacesHistoryEntryInsteadOfDuplicatingIt() {
        val original = SavedPlayerProfile(id = "profile-main", name = "Main")
        val first = ScreenshotAnalysis(id = "capture-1", resumeCapture = "First")
        val replay = first.copy(resumeCapture = "Confirmed")

        val once = mergeScreenshotAnalysisIntoProfile(original, first)
        val twice = mergeScreenshotAnalysisIntoProfile(once, replay)

        assertEquals(1, twice.analyses.size)
        assertEquals("Confirmed", twice.analyses.single().resumeCapture)
    }

    @Test
    fun unreviewedReplayCannotOverwriteCommittedReview() {
        val reviewedHero = HeroRecord(nom = "Ada", niveauTexte = "90", puissanceHero = "1.5M")
        val reviewedAnalysis = ScreenshotAnalysis(
            id = "capture-queue-1",
            imageUriString = "file:///capture-queue-1.jpg",
            resumeCapture = "Valeurs corrigées par le joueur",
            heros = listOf(reviewedHero),
            reviewConfirmed = true
        )
        val profile = SavedPlayerProfile(
            id = "profile-main",
            name = "Main",
            analyses = listOf(reviewedAnalysis),
            heroes = listOf(reviewedHero)
        )
        val replayedOcr = ScreenshotAnalysis(
            id = "capture-queue-1",
            imageUriString = "file:///capture-queue-1.jpg",
            resumeCapture = "Raw OCR replay",
            heros = listOf(HeroRecord(nom = "Ada", niveauTexte = "80")),
            reviewConfirmed = false
        )

        val merged = mergeScreenshotAnalysisIntoProfile(profile, replayedOcr)

        assertEquals(reviewedAnalysis, merged.analyses.single())
        assertEquals(reviewedHero, merged.heroes.single())
        assertEquals(reviewedAnalysis, findConfirmedScreenshotAnalysis(
            merged,
            "capture-queue-1",
            "file:///capture-queue-1.jpg"
        ))
    }

    @Test
    fun confirmedAnalysisCanBeRecoveredByImageUriForOlderQueueItems() {
        val confirmed = ScreenshotAnalysis(
            id = "legacy-random-id",
            imageUriString = "file:///staged-capture.jpg",
            reviewConfirmed = false
        )
        val profile = SavedPlayerProfile(
            id = "profile-main",
            name = "Main",
            analyses = listOf(confirmed)
        )

        assertEquals(
            confirmed,
            findConfirmedScreenshotAnalysis(profile, "new-stable-queue-id", "file:///staged-capture.jpg")
        )
    }

    @Test
    fun legacyScreenshotAnalysisDefaultsToNotConfirmed() {
        val legacy = Json.decodeFromString<ScreenshotAnalysis>(
            """{"id":"legacy-id","imageUriString":"file:///legacy.jpg","resumeCapture":"Legacy"}"""
        )

        assertFalse(legacy.reviewConfirmed)
    }

    @Test
    fun uncertainIncomingResourceDoesNotReplaceConfirmedStock() {
        val original = SavedPlayerProfile(
            id = "profile-main",
            name = "Main",
            resources = listOf(ResourceRecord("Food", "100", 100.0, incertain = false))
        )
        val incoming = ScreenshotAnalysis(
            id = "capture-2",
            ressources = listOf(ResourceRecord("Nourriture", "999", 999.0, incertain = true))
        )

        val merged = mergeScreenshotAnalysisIntoProfile(original, incoming)

        assertEquals(1, merged.resources.size)
        assertEquals("100", merged.resources.single().quantiteTexte)
        assertFalse(merged.resources.single().incertain)
        assertTrue(merged.analyses.any { it.id == "capture-2" })
    }
}

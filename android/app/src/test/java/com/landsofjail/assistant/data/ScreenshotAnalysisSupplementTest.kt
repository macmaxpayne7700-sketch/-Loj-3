package com.landsofjail.assistant.data

import com.landsofjail.assistant.model.BuildingLevelObservation
import com.landsofjail.assistant.model.HeroRecord
import com.landsofjail.assistant.model.PowerMetric
import com.landsofjail.assistant.model.ResourceRecord
import com.landsofjail.assistant.model.ResourceOrigin
import com.landsofjail.assistant.model.RobotRecord
import com.landsofjail.assistant.model.ScreenshotAnalysis
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlinx.serialization.json.Json

class ScreenshotAnalysisSupplementTest {

    @Test
    fun screenshotAnalysisSerializationRoundTripPreservesSourceCaptureTimestamp() {
        val original = ScreenshotAnalysis(
            id = "capture-serialization",
            analyzedAtIso = "2026-12-27T10:00:00Z",
            sourceCapturedAtEpochMillis = 1_798_000_000_123L,
            imageUriString = "file:///private/capture.jpg",
            resumeCapture = "Données OCR conservées"
        )

        val encoded = Json.encodeToString(ScreenshotAnalysis.serializer(), original)
        val restored = Json.decodeFromString(ScreenshotAnalysis.serializer(), encoded)

        assertEquals(original.sourceCapturedAtEpochMillis, restored.sourceCapturedAtEpochMillis)
        assertEquals(original.id, restored.id)
        assertEquals(original.resumeCapture, restored.resumeCapture)
    }

    @Test
    fun mergesStructuredBuildingLevelsWithoutPromotingOcrToConfirmed() {
        val remote = ScreenshotAnalysis()
        val local = ScreenshotAnalysis(
            niveauxBatiments = listOf(
                BuildingLevelObservation(
                    buildingId = "warden_office",
                    level = 18,
                    confirmed = false,
                    reason = "OCR à vérifier"
                )
            )
        )

        val merged = supplementScreenshotAnalysis(remote, local)

        assertEquals(1, merged.niveauxBatiments.size)
        assertEquals("warden_office", merged.niveauxBatiments.single().buildingId)
        assertEquals(18, merged.niveauxBatiments.single().level)
        assertFalse(merged.niveauxBatiments.single().confirmed)
        assertEquals("OCR à vérifier", merged.niveauxBatiments.single().reason)
    }

    @Test
    fun confirmedBuildingLevelCannotBeReplacedByUnverifiedOcr() {
        val remote = ScreenshotAnalysis(
            niveauxBatiments = listOf(
                BuildingLevelObservation("warden_office", 18, confirmed = true)
            )
        )
        val local = ScreenshotAnalysis(
            niveauxBatiments = listOf(
                BuildingLevelObservation("WARDEN_OFFICE", 20, confirmed = false)
            )
        )

        val level = supplementScreenshotAnalysis(remote, local).niveauxBatiments.single()

        assertEquals(18, level.level)
        assertTrue(level.confirmed)
    }

    @Test
    fun confirmedBuildingLevelReplacesEarlierUnverifiedObservation() {
        val remote = ScreenshotAnalysis(
            niveauxBatiments = listOf(
                BuildingLevelObservation("warden_office", 18, confirmed = false)
            )
        )
        val local = ScreenshotAnalysis(
            niveauxBatiments = listOf(
                BuildingLevelObservation("warden_office", 20, confirmed = true)
            )
        )

        val level = supplementScreenshotAnalysis(remote, local).niveauxBatiments.single()

        assertEquals(20, level.level)
        assertTrue(level.confirmed)
    }

    @Test
    fun conflictingConfirmedBuildingLevelsAreDowngradedForReview() {
        val remote = ScreenshotAnalysis(
            niveauxBatiments = listOf(
                BuildingLevelObservation("warden_office", 18, confirmed = true)
            )
        )
        val local = ScreenshotAnalysis(
            niveauxBatiments = listOf(
                BuildingLevelObservation("warden_office", 20, confirmed = true)
            )
        )

        val level = supplementScreenshotAnalysis(remote, local).niveauxBatiments.single()

        assertEquals(18, level.level)
        assertFalse(level.confirmed)
        assertTrue(level.reason.orEmpty().contains("Conflicting"))
    }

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
    fun chineseResourceNamesArePreservedAndCanonicalizedDuringMerge() {
        val remote = ScreenshotAnalysis(
            ressources = listOf(ResourceRecord("Wood", "5M", 5_000_000.0, incertain = false))
        )
        val local = ScreenshotAnalysis(
            ressources = listOf(
                ResourceRecord("木材", "6M", 6_000_000.0, incertain = true),
                ResourceRecord("钢材", "2M", 2_000_000.0, incertain = true),
                ResourceRecord("食物", "8M", 8_000_000.0, incertain = true),
                ResourceRecord("汽油", "1M", 1_000_000.0, incertain = true),
                ResourceRecord("钻石", "3K", 3_000.0, incertain = true)
            )
        )

        val merged = supplementScreenshotAnalysis(remote, local)

        assertEquals(5, merged.ressources.size)
        assertEquals("Wood", merged.ressources.first { it.nom == "Wood" }.nom)
        assertTrue(merged.ressources.any { it.nom == "钢材" })
        assertTrue(merged.ressources.any { it.nom == "食物" })
        assertTrue(merged.ressources.any { it.nom == "汽油" })
        assertTrue(merged.ressources.any { it.nom == "钻石" })
    }

    @Test
    fun resourceIdentityKeepsUnicodeAndAvoidsShortAliasFalseMatches() {
        assertEquals("fuel", canonicalScreenshotResourceIdentity("Essence (Gasoline)"))
        assertEquals("fuel", canonicalScreenshotResourceIdentity("Бензин"))
        assertEquals("fuel", canonicalScreenshotResourceIdentity("汽油"))
        assertEquals("food", canonicalScreenshotResourceIdentity("食物"))
        assertEquals("laboratory", canonicalScreenshotResourceIdentity("Laboratory"))
    }

    @Test
    fun identicalResourceNamesRemainSeparateWhenCaptureOriginsDiffer() {
        val bag = ResourceRecord(
            "Food", "1.2B", 1_200_000_000.0, incertain = false,
            origin = ResourceOrigin.BAG
        )
        val mainDisplay = ResourceRecord(
            "Nourriture", "31.8", 31.8, incertain = false,
            origin = ResourceOrigin.MAIN_DISPLAY
        )

        val merged = supplementScreenshotAnalysis(
            ScreenshotAnalysis(ressources = listOf(bag)),
            ScreenshotAnalysis(ressources = listOf(mainDisplay))
        )

        assertEquals(2, merged.ressources.size)
        assertEquals(setOf(ResourceOrigin.BAG, ResourceOrigin.MAIN_DISPLAY), merged.ressources.map { it.origin }.toSet())
        assertEquals(1_200_000_000.0, merged.ressources.single { it.origin == ResourceOrigin.BAG }.quantiteNumerique!!, 0.0)
        assertEquals(31.8, merged.ressources.single { it.origin == ResourceOrigin.MAIN_DISPLAY }.quantiteNumerique!!, 0.0)
    }

    @Test
    fun unknownResourceOriginStaysUnknownAndDoesNotMergeIntoKnownOrigin() {
        val unknown = ResourceRecord("Food", "100", 100.0, incertain = false)
        val bag = ResourceRecord("Food", "200", 200.0, incertain = false, origin = ResourceOrigin.BAG)

        val merged = supplementScreenshotAnalysis(
            ScreenshotAnalysis(ressources = listOf(unknown)),
            ScreenshotAnalysis(ressources = listOf(bag))
        )

        assertEquals(2, merged.ressources.size)
        assertTrue(merged.ressources.any { it.origin == ResourceOrigin.UNKNOWN && it.quantiteNumerique == 100.0 })
        assertTrue(merged.ressources.any { it.origin == ResourceOrigin.BAG && it.quantiteNumerique == 200.0 })
    }

    @Test
    fun canonicalizesRemoteResourceDuplicatesEvenWithoutLocalSupplement() {
        val remote = ScreenshotAnalysis(
            typeCapture = "ressources",
            ressources = listOf(
                ResourceRecord("Essence (Gasoline)", "100", 100.0, incertain = false),
                ResourceRecord("Gasoline", "90", 90.0, incertain = false),
                ResourceRecord("Essence", "80", 80.0, incertain = false)
            )
        )

        val normalized = supplementScreenshotAnalysis(remote, ScreenshotAnalysis())

        assertEquals(1, normalized.ressources.size)
        assertEquals("Essence (Gasoline)", normalized.ressources.single().nom)
        assertEquals("100", normalized.ressources.single().quantiteTexte)
    }

    @Test
    fun canonicalizesFuelAliasesAcrossSupportedLanguages() {
        val remote = ScreenshotAnalysis(
            ressources = listOf(
                ResourceRecord("Gasoline", "100", 100.0, incertain = false),
                ResourceRecord("Бензин", "90", 90.0, incertain = true),
                ResourceRecord("Benzin", "80", 80.0, incertain = true),
                ResourceRecord("汽油", "70", 70.0, incertain = true)
            )
        )

        val normalized = supplementScreenshotAnalysis(remote, ScreenshotAnalysis())

        assertEquals(1, normalized.ressources.size)
        assertEquals("Gasoline", normalized.ressources.single().nom)
    }

    @Test
    fun trustedLocalPowerCanReplaceUnverifiedRemotePowerDuringSupplement() {
        val remote = ScreenshotAnalysis(
            puissance = PowerMetric("8.1M", 8_100_000L, incertain = true)
        )
        val local = ScreenshotAnalysis(
            puissance = PowerMetric("12.4M", 12_400_000L, incertain = false)
        )

        val power = supplementScreenshotAnalysis(remote, local).puissance

        assertEquals("12.4M", power?.puissanceTotaleTexte)
        assertEquals(12_400_000L, power?.puissanceTotaleNumerique)
        assertFalse(power?.incertain == true)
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

    @Test
    fun confirmedResourceReadingWinsOverEarlierUncertainAlias() {
        val remote = ScreenshotAnalysis(
            ressources = listOf(
                ResourceRecord("Essence", "80", 80.0, incertain = true),
                ResourceRecord("Gasoline", "100", 100.0, incertain = false)
            )
        )

        val normalized = supplementScreenshotAnalysis(remote, ScreenshotAnalysis())

        assertEquals(1, normalized.ressources.size)
        assertEquals("Gasoline", normalized.ressources.single().nom)
        assertEquals(100.0, normalized.ressources.single().quantiteNumerique!!, 0.0)
        assertFalse(normalized.ressources.single().incertain)
    }

    @Test
    fun conflictingConfirmedResourceReadingsAreFlaggedForReview() {
        val remote = ScreenshotAnalysis(
            ressources = listOf(
                ResourceRecord("Essence", "100", 100.0, incertain = false),
                ResourceRecord("Gasoline", "90", 90.0, incertain = false)
            )
        )

        val normalized = supplementScreenshotAnalysis(remote, ScreenshotAnalysis())

        assertEquals(1, normalized.ressources.size)
        assertTrue(normalized.ressources.single().incertain)
        assertTrue(normalized.ressources.single().raisonIncertitude.orEmpty().contains("Conflicting"))
    }

    @Test
    fun supplementReturnsMergedResourceListFromCanonicalMerge() {
        val remote = ScreenshotAnalysis(
            ressources = listOf(ResourceRecord("Food", "10M", 10_000_000.0, incertain = false))
        )
        val local = ScreenshotAnalysis(
            ressources = listOf(
                ResourceRecord("Nourriture", "9M", 9_000_000.0, incertain = true),
                ResourceRecord("Bois", "5M", 5_000_000.0, incertain = true)
            )
        )

        val merged = supplementScreenshotAnalysis(remote, local)

        assertEquals(2, merged.ressources.size)
        assertEquals("10M", merged.ressources.first { it.nom == "Food" }.quantiteTexte)
        assertTrue(merged.ressources.any { it.nom == "Bois" && it.quantiteTexte == "5M" })
    }

    @Test
    fun fillsMissingRemoteHeroAndRobotFieldsFromLocalOcrWithoutReplacingTrustedValues() {
        val remote = ScreenshotAnalysis(
            heros = listOf(HeroRecord("Ada", niveau = null, niveauTexte = "Niveau non lu")),
            robots = listOf(RobotRecord("Yokozuna", niveau = null))
        )
        val local = ScreenshotAnalysis(
            heros = listOf(HeroRecord(
                "Ada", niveau = 80, niveauTexte = "Niv. 80",
                rarete = "SSR", incertain = true,
                competences = listOf(com.landsofjail.assistant.model.HeroSkill(
                    "War skill", "10", incertain = true
                ))
            )),
            robots = listOf(RobotRecord(
                "Yokozuna", niveau = "10", puissance = "900M",
                rarete = "5", incertain = true
            ))
        )

        val merged = supplementScreenshotAnalysis(remote, local)

        val hero = merged.heros.single()
        assertEquals(80, hero.niveau)
        assertEquals("SSR", hero.rarete)
        assertTrue(hero.incertain)
        assertTrue(hero.competences.single().incertain)
        val robot = merged.robots.single()
        assertEquals("10", robot.niveau)
        assertEquals("900M", robot.puissance)
        assertEquals("5", robot.rarete)
        assertTrue(robot.incertain)
    }

    @Test
    fun localOcrCannotReplaceTrustedRemoteHeroOrRobotValues() {
        val remote = ScreenshotAnalysis(
            heros = listOf(HeroRecord("Ada", niveau = 90, niveauTexte = "Niv. 90", incertain = false)),
            robots = listOf(RobotRecord("Yokozuna", niveau = "12", puissance = "1B", incertain = false))
        )
        val local = ScreenshotAnalysis(
            heros = listOf(HeroRecord("Ada", niveau = 80, niveauTexte = "Niv. 80", incertain = true)),
            robots = listOf(RobotRecord("Yokozuna", niveau = "10", puissance = "900M", incertain = true))
        )

        val merged = supplementScreenshotAnalysis(remote, local)

        assertEquals(90, merged.heros.single().niveau)
        assertEquals("12", merged.robots.single().niveau)
        assertEquals("1B", merged.robots.single().puissance)
    }


    @Test
    fun uncertainDuplicateOcrDoesNotDowngradeTrustedHero() {
        val remote = ScreenshotAnalysis(
            heros = listOf(HeroRecord(
                "Ada", niveau = 90, niveauTexte = "Niv. 90",
                rarete = "SSR", incertain = false,
                competences = listOf(com.landsofjail.assistant.model.HeroSkill("War", "10"))
            ))
        )
        val local = ScreenshotAnalysis(
            heros = listOf(HeroRecord(
                "Ada", niveau = 80, niveauTexte = "Niv. 80",
                rarete = "Unknown", incertain = true,
                competences = listOf(com.landsofjail.assistant.model.HeroSkill(
                    "War", "8", incertain = true, raisonIncertitude = "OCR ambigu"
                ))
            ))
        )

        val hero = supplementScreenshotAnalysis(remote, local).heros.single()

        assertEquals(90, hero.niveau)
        assertEquals("SSR", hero.rarete)
        assertEquals("10", hero.competences.single().niveau)
        assertFalse(hero.incertain)
        assertFalse(hero.competences.single().incertain)
    }

    @Test
    fun placeholderTextDoesNotBlockUsefulLocalOcrValue() {
        val remote = ScreenshotAnalysis(
            heros = listOf(HeroRecord("Ada", niveau = null, niveauTexte = "Niveau non lu", rarete = "Unknown"))
        )
        val local = ScreenshotAnalysis(
            heros = listOf(HeroRecord("Ada", niveau = 80, niveauTexte = "Niv. 80", rarete = "SSR", incertain = true))
        )

        val hero = supplementScreenshotAnalysis(remote, local).heros.single()

        assertEquals(80, hero.niveau)
        assertEquals("SSR", hero.rarete)
        assertTrue(hero.incertain)
    }


    @Test
    fun staleLocalOcrCannotReplaceExplicitlyManualConfirmedHeroAndRobotFields() {
        val remote = ScreenshotAnalysis(
            heros = listOf(HeroRecord(
                nom = "Ada",
                niveau = 90,
                niveauTexte = "Niv. 90",
                incertain = false,
                niveauProvenance = com.landsofjail.assistant.model.FieldProvenance.MANUAL_CONFIRMED,
                competences = listOf(com.landsofjail.assistant.model.HeroSkill(
                    nom = "War",
                    niveau = "10",
                    incertain = false,
                    niveauProvenance = com.landsofjail.assistant.model.FieldProvenance.MANUAL_CONFIRMED
                ))
            )),
            robots = listOf(RobotRecord(
                nom = "Yokozuna",
                niveau = "12",
                puissance = "1B",
                rarete = "5",
                incertain = false,
                niveauProvenance = com.landsofjail.assistant.model.FieldProvenance.MANUAL_CONFIRMED,
                puissanceProvenance = com.landsofjail.assistant.model.FieldProvenance.MANUAL_CONFIRMED,
                rareteProvenance = com.landsofjail.assistant.model.FieldProvenance.MANUAL_CONFIRMED,
                competences = listOf(com.landsofjail.assistant.model.RobotSkill(
                    nom = "Defense",
                    niveau = "10",
                    incertain = false,
                    niveauProvenance = com.landsofjail.assistant.model.FieldProvenance.MANUAL_CONFIRMED
                ))
            ))
        )
        val staleLocalOcr = ScreenshotAnalysis(
            heros = listOf(HeroRecord(
                nom = "Ada",
                niveau = 70,
                niveauTexte = "Niv. 70",
                incertain = true,
                niveauProvenance = com.landsofjail.assistant.model.FieldProvenance.OCR_UNVERIFIED,
                competences = listOf(com.landsofjail.assistant.model.HeroSkill(
                    nom = "War",
                    niveau = "7",
                    incertain = true,
                    niveauProvenance = com.landsofjail.assistant.model.FieldProvenance.OCR_UNVERIFIED
                ))
            )),
            robots = listOf(RobotRecord(
                nom = "Yokozuna",
                niveau = "9",
                puissance = "700M",
                rarete = "3",
                incertain = true,
                niveauProvenance = com.landsofjail.assistant.model.FieldProvenance.OCR_UNVERIFIED,
                puissanceProvenance = com.landsofjail.assistant.model.FieldProvenance.OCR_UNVERIFIED,
                rareteProvenance = com.landsofjail.assistant.model.FieldProvenance.OCR_UNVERIFIED,
                competences = listOf(com.landsofjail.assistant.model.RobotSkill(
                    nom = "Defense",
                    niveau = "7",
                    incertain = true,
                    niveauProvenance = com.landsofjail.assistant.model.FieldProvenance.OCR_UNVERIFIED
                ))
            ))
        )

        val merged = supplementScreenshotAnalysis(remote, staleLocalOcr)

        val hero = merged.heros.single()
        assertEquals(90, hero.niveau)
        assertEquals("10", hero.competences.single().niveau)
        assertEquals(
            com.landsofjail.assistant.model.FieldProvenance.MANUAL_CONFIRMED,
            hero.niveauProvenance
        )
        val robot = merged.robots.single()
        assertEquals("12", robot.niveau)
        assertEquals("1B", robot.puissance)
        assertEquals("5", robot.rarete)
        assertEquals("10", robot.competences.single().niveau)
        assertEquals(
            com.landsofjail.assistant.model.FieldProvenance.MANUAL_CONFIRMED,
            robot.puissanceProvenance
        )
    }
}

package com.landsofjail.assistant.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TacticalAdviceRosterGuardTest {
    private fun advice(vararg targets: String) = TacticalAdviceResult(
        recommandations = listOf(
            AdviceRecommendation(
                titre = "Test",
                detail = "Recommendation detail",
                herosCibles = targets.toList()
            )
        )
    )

    @Test
    fun removesTargetsThatAreNotInSelectedProfile() {
        val owned = HeroRecord(
            nom = "Émilie",
            niveauTexte = "50",
            competences = listOf(HeroSkill(nom = "Skill 1", niveau = "5"))
        )

        val result = constrainAdviceTargetsToOwnedRoster(
            advice("Emilie", "Unowned Hero"),
            listOf(owned),
            AppLanguage.FR
        )

        assertEquals(listOf("Emilie"), result.recommandations.single().herosCibles)
        assertTrue(result.recommandations.single().incertain)
        assertTrue(result.informationsIncertaines.isNotEmpty())
    }

    @Test
    fun hidesRobotRecommendationAndFreeTextWhenRobotIsMissing() {
        val input = TacticalAdviceResult(
            synthese = "Use Phantom Cat for this event",
            compositionRecommandee = "Recommended robot: Phantom Cat",
            robotRecommande = "Phantom Cat"
        )
        val result = constrainAdviceTargetsToOwnedRoster(input, emptyList(), AppLanguage.FR)
        assertNull(result.robotRecommande)
        assertFalse(result.synthese.contains("Phantom Cat"))
        assertFalse(result.compositionRecommandee.contains("Phantom Cat"))
        assertTrue(result.synthese.contains("Robot non recommandé"))
    }

    @Test
    fun hidesRobotRecommendationWhenItsSkillsAreUnverified() {
        val input = TacticalAdviceResult(
            synthese = "Use Phantom Cat",
            robotRecommande = "Phantom Cat"
        )
        val ownedRobot = RobotRecord(
            nom = "Phantom Cat",
            competences = listOf(RobotSkill(nom = "Skill", niveau = "Inconnu", incertain = true))
        )
        val result = constrainAdviceTargetsToOwnedRoster(input, emptyList(), AppLanguage.FR, listOf(ownedRobot))
        assertNull(result.robotRecommande)
        assertFalse(result.synthese.contains("Phantom Cat"))
        assertTrue(result.synthese.contains("Robot non recommandé"))
    }

    @Test
    fun masksFreeTextWhenOwnedHeroSkillsAreUnverified() {
        val owned = HeroRecord(
            nom = "ADA",
            niveauTexte = "80",
            competences = listOf(HeroSkill("Skill", "Inconnu", incertain = true))
        )
        val input = TacticalAdviceResult(
            recommandations = listOf(
                AdviceRecommendation(
                    titre = "Use ADA first",
                    detail = "ADA should lead the attack",
                    herosCibles = listOf("ADA")
                )
            )
        )
        val result = constrainAdviceTargetsToOwnedRoster(input, listOf(owned), AppLanguage.FR)
        val recommendation = result.recommandations.single()
        assertFalse(recommendation.titre.contains("ADA"))
        assertFalse(recommendation.detail.contains("ADA"))
        assertTrue(recommendation.titre.contains("vérifier", ignoreCase = true))
        assertTrue(recommendation.incertain)
    }

    @Test
    fun masksRobotNameFromRecommendationCardsWhenRobotIsUnverified() {
        val input = TacticalAdviceResult(
            robotRecommande = "Phantom Cat",
            recommandations = listOf(
                AdviceRecommendation(
                    titre = "Choose Phantom Cat",
                    detail = "Phantom Cat has the best bonus"
                )
            )
        )
        val robot = RobotRecord(
            nom = "Phantom Cat",
            competences = listOf(RobotSkill("Skill", "Inconnu", incertain = true))
        )
        val result = constrainAdviceTargetsToOwnedRoster(input, emptyList(), AppLanguage.FR, listOf(robot))
        val recommendation = result.recommandations.single()
        assertFalse(recommendation.titre.contains("Phantom Cat"))
        assertFalse(recommendation.detail.contains("Phantom Cat"))
        assertTrue(recommendation.incertain)
    }

    @Test
    fun removesImageFromRecommendationWhenHeroTargetNeedsReview() {
        val hero = HeroRecord(
            nom = "ADA",
            niveauTexte = "80",
            competences = listOf(HeroSkill("Skill", "Inconnu", incertain = true))
        )
        val input = TacticalAdviceResult(
            recommandations = listOf(
                AdviceRecommendation(
                    titre = "ADA",
                    detail = "Use ADA",
                    herosCibles = listOf("ADA"),
                    imageUrl = "https://example.com/ada.png"
                )
            )
        )
        val result = constrainAdviceTargetsToOwnedRoster(input, listOf(hero), AppLanguage.EN)
        assertNull(result.recommandations.single().imageUrl)
    }

    @Test
    fun removesImageFromRecommendationWhenRobotIsUnverified() {
        val robot = RobotRecord(
            nom = "Phantom Cat",
            competences = listOf(RobotSkill("Skill", "Inconnu", incertain = true))
        )
        val input = TacticalAdviceResult(
            robotRecommande = "Phantom Cat",
            recommandations = listOf(
                AdviceRecommendation(
                    titre = "Phantom Cat",
                    detail = "Use Phantom Cat",
                    imageUrl = "https://example.com/phantom.png"
                )
            )
        )
        val result = constrainAdviceTargetsToOwnedRoster(input, emptyList(), AppLanguage.EN, listOf(robot))
        assertNull(result.recommandations.single().imageUrl)
    }

    @Test
    fun tacticalRequestExcludesHeroesWithUnverifiedSkills() {
        val verified = HeroRecord(
            nom = "ADA",
            niveauTexte = "80",
            competences = listOf(HeroSkill("Skill", "5"))
        )
        val uncertain = verified.copy(
            nom = "EDWIN",
            competences = listOf(HeroSkill("Skill", "Inconnu", incertain = true)),
            incertain = true
        )
        assertEquals(listOf(verified), trustedHeroesForTacticalAdvice(listOf(verified, uncertain)))
    }

    @Test
    fun tacticalRequestExcludesRobotsWithMissingOrUnverifiedSkills() {
        val verified = RobotRecord(
            nom = "Hercules Alpha",
            niveau = "10",
            competences = listOf(RobotSkill("Skill", "5"))
        )
        val uncertain = verified.copy(
            nom = "Phantom Cat",
            competences = listOf(RobotSkill("Skill", "Inconnu", incertain = true))
        )
        val missing = verified.copy(nom = "Missing Skill", competences = emptyList())
        assertEquals(listOf(verified), trustedRobotsForTacticalAdvice(listOf(verified, uncertain, missing)))
    }

    @Test
    fun hidesFreeTextRecommendationWhenItTargetsUnownedHero() {
        val input = TacticalAdviceResult(
            recommandations = listOf(
                AdviceRecommendation(
                    titre = "Test",
                    detail = "Use an unowned hero in the front row",
                    herosCibles = listOf("Unknown Hero")
                )
            )
        )
        val result = constrainAdviceTargetsToOwnedRoster(input, emptyList(), AppLanguage.FR)
        val recommendation = result.recommandations.single()
        assertTrue(recommendation.herosCibles.isEmpty())
        assertFalse(recommendation.detail.contains("unowned hero", ignoreCase = true))
        assertTrue(recommendation.detail.contains("Recommandation masquée"))
        assertTrue(recommendation.incertain)
    }

    @Test
    fun removesTargetWhenMultipleRosterRowsNormalizeToSameHeroName() {
        val heroes = listOf(
            HeroRecord(nom = "Émilie", niveauTexte = "50", competences = listOf(HeroSkill(nom = "Skill", niveau = "5"))),
            HeroRecord(nom = "Emilie", niveauTexte = "60", competences = listOf(HeroSkill(nom = "Skill", niveau = "6")))
        )
        val result = constrainAdviceTargetsToOwnedRoster(advice("EMILIE"), heroes, AppLanguage.FR)
        assertTrue(result.recommandations.single().herosCibles.isEmpty())
        assertTrue(result.recommandations.single().incertain)
        assertTrue(result.informationsIncertaines.any { it.contains("ambigus") })
    }

    @Test
    fun marksOwnedHeroTargetUncertainWhenSkillsAreMissing() {
        val owned = HeroRecord(nom = "ADA", niveauTexte = "80")

        val result = constrainAdviceTargetsToOwnedRoster(
            advice("ada"),
            listOf(owned),
            AppLanguage.IT
        )

        assertEquals(listOf("ada"), result.recommandations.single().herosCibles)
        assertTrue(result.recommandations.single().incertain)
        assertTrue(result.recommandations.single().raisonIncertitude.orEmpty().contains("abilità"))
    }

    @Test
    fun keepsVerifiedOwnedHeroTargetWithoutAddingWarning() {
        val owned = HeroRecord(
            nom = "EDWIN",
            niveauTexte = "80",
            competences = listOf(
                HeroSkill(nom = "War skill 1", niveau = "10"),
                HeroSkill(nom = "War skill 2", niveau = "10")
            )
        )

        val result = constrainAdviceTargetsToOwnedRoster(
            advice("Edwin"),
            listOf(owned),
            AppLanguage.EN
        )

        assertEquals(listOf("Edwin"), result.recommandations.single().herosCibles)
        assertFalse(result.recommandations.single().incertain)
        assertTrue(result.informationsIncertaines.isEmpty())
    }

    @Test
    fun emptyRosterRemovesEveryExplicitHeroTarget() {
        val result = constrainAdviceTargetsToOwnedRoster(
            advice("ADA", "EDWIN"),
            emptyList(),
            AppLanguage.DE
        )

        assertTrue(result.recommandations.single().herosCibles.isEmpty())
        assertTrue(result.recommandations.single().incertain)
        assertTrue(result.informationsIncertaines.isNotEmpty())
    }

    @Test
    fun uncertaintyDoesNotLeakIntoFollowingRecommendations() {
        val heroes = listOf(
            HeroRecord(nom = "ADA", niveauTexte = "80"),
            HeroRecord(
                nom = "EDWIN",
                niveauTexte = "80",
                competences = listOf(HeroSkill(nom = "War skill", niveau = "10"))
            )
        )
        val input = TacticalAdviceResult(
            recommandations = listOf(
                AdviceRecommendation(titre = "First", detail = "Review", herosCibles = listOf("ADA")),
                AdviceRecommendation(titre = "Second", detail = "Verified", herosCibles = listOf("EDWIN"))
            )
        )

        val result = constrainAdviceTargetsToOwnedRoster(input, heroes, AppLanguage.EN)

        assertTrue(result.recommandations[0].incertain)
        assertFalse(result.recommandations[1].incertain)
    }

    @Test
    fun removesRecommendedRobotThatIsNotOwned() {
        val result = constrainAdviceTargetsToOwnedRoster(
            TacticalAdviceResult(robotRecommande = "Phantom Cat"),
            emptyList(),
            AppLanguage.FR,
            listOf(RobotRecord(nom = "Hercules"))
        )
        assertEquals(null, result.robotRecommande)
        assertTrue(result.informationsIncertaines.any { it.contains("Robot recommandé retiré") })
    }

    @Test
    fun suppressesOwnedRobotRecommendationWhenSkillsAreUnverified() {
        val result = constrainAdviceTargetsToOwnedRoster(
            TacticalAdviceResult(
                robotRecommande = "Hercules Alpha",
                synthese = "Use Hercules Alpha",
                compositionRecommandee = "Hercules Alpha"
            ),
            emptyList(),
            AppLanguage.IT,
            listOf(RobotRecord(
                nom = "Hercules α",
                competences = listOf(RobotSkill(nom = "Skill 1", niveau = "Inconnu"))
            ))
        )
        assertEquals(null, result.robotRecommande)
        assertFalse(result.synthese.contains("Hercules Alpha"))
        assertTrue(result.synthese.contains("Robot non consigliato"))
        assertTrue(result.informationsIncertaines.any { it.contains("abilità") })
    }

    @Test
    fun removesAmbiguousRobotNameInsteadOfChoosingOne() {
        val result = constrainAdviceTargetsToOwnedRoster(
            TacticalAdviceResult(robotRecommande = "Hercules"),
            emptyList(),
            AppLanguage.EN,
            listOf(RobotRecord(nom = "Hercules"), RobotRecord(nom = "Hercules"))
        )
        assertEquals(null, result.robotRecommande)
        assertTrue(result.informationsIncertaines.any { it.contains("ambiguous") })
    }

    @Test
    fun preservesVerifiedOwnedRobotRecommendation() {
        val result = constrainAdviceTargetsToOwnedRoster(
            TacticalAdviceResult(robotRecommande = "Hercules"),
            emptyList(),
            AppLanguage.EN,
            listOf(RobotRecord(
                nom = "Hercules",
                competences = listOf(RobotSkill(nom = "Skill 1", niveau = "10"))
            ))
        )
        assertEquals("Hercules", result.robotRecommande)
        assertTrue(result.informationsIncertaines.isEmpty())
    }

    @Test
    fun excludesPlaceholderHeroSkillLevelsFromTacticalRequests() {
        val hero = HeroRecord(
            nom = "ADA",
            niveauTexte = "80",
            competences = listOf(HeroSkill("Skill", "N/A"))
        )
        assertTrue(trustedHeroesForTacticalAdvice(listOf(hero)).isEmpty())
    }

    @Test
    fun excludesPlaceholderRobotAndSkillLevelsFromTacticalRequests() {
        val validSkill = RobotSkill("Skill", "5")
        val placeholderRobotLevel = RobotRecord(
            nom = "Hercules",
            niveau = "-",
            competences = listOf(validSkill)
        )
        val placeholderSkillLevel = RobotRecord(
            nom = "Phantom Cat",
            niveau = "10",
            competences = listOf(RobotSkill("Skill", "N/A"))
        )
        assertTrue(trustedRobotsForTacticalAdvice(listOf(placeholderRobotLevel, placeholderSkillLevel)).isEmpty())
    }

    @Test
    fun marksOwnedHeroWithPlaceholderSkillLevelAsUnverified() {
        val owned = HeroRecord(
            nom = "ADA",
            niveauTexte = "80",
            competences = listOf(HeroSkill("Skill", "—"))
        )
        val result = constrainAdviceTargetsToOwnedRoster(advice("ADA"), listOf(owned), AppLanguage.FR)
        assertTrue(result.recommandations.single().incertain)
        assertTrue(result.informationsIncertaines.isNotEmpty())
    }

    @Test
    fun suppressesRobotRecommendationWhenRobotLevelIsPlaceholder() {
        val robot = RobotRecord(
            nom = "Hercules",
            niveau = "N/A",
            competences = listOf(RobotSkill("Skill", "5"))
        )
        val result = constrainAdviceTargetsToOwnedRoster(
            TacticalAdviceResult(robotRecommande = "Hercules", synthese = "Use Hercules"),
            emptyList(),
            AppLanguage.FR,
            listOf(robot)
        )
        assertNull(result.robotRecommande)
        assertFalse(result.synthese.contains("Hercules"))
        assertTrue(result.synthese.contains("Robot non recommandé"))
    }


}

package com.landsofjail.assistant.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EventStrategyGuidanceTest {
    @Test
    fun frenchTrialCageAdvicePrioritizesDamageAndClarifiesAdaAndEdwin() {
        val advice = AdviceMode.TRIAL_CAGE.briefFor(AppLanguage.FR)

        assertTrue(advice.contains("course aux dégâts"))
        assertTrue(advice.contains("Ada est un soutien offensif de ralliement"))
        assertTrue(advice.contains("Edwin est un Shooter"))
        assertTrue(advice.contains("bonus Solo catalogué est PV +16 %"))
        assertTrue(advice.contains("Ne pas choisir des bonus PV/DEF/survie"))
        assertTrue(advice.contains("la létalité seule n’est pas comptée dans le score Cage"))
        assertFalse(advice.contains("Prioriser ATQ, létalité"))
        assertTrue(advice.contains("0/10/90"))
        assertTrue(advice.contains("1/9/90"))
        assertTrue(advice.contains("0/0/100"))
    }

    @Test
    fun trialCageScoreRejectsGenericWarBonusesWithoutCageSkillProvenance() {
        val highPowerDefender = AlliancePlayerProfile(
            playerName = "Défenseur",
            powerText = "900000000",
            heroSkillSummary = "PV +16 %, DEF +20 %, soins, Défense · ATK +16 %"
        )
        val adaRallyEquipment = AlliancePlayerProfile(
            playerName = "Ada",
            heroSkillSummary = "Ada · bonus ATK +16 % en ralliement"
        )
        val edwinSoloEquipment = AlliancePlayerProfile(
            playerName = "Edwin",
            heroSkillSummary = "Edwin · bonus Solo PV +16 %"
        )

        assertEquals(0, trialCageOffensiveScore(highPowerDefender))
        assertEquals(0, trialCageOffensiveScore(adaRallyEquipment))
        assertEquals(0, trialCageOffensiveScore(edwinSoloEquipment))
    }

    @Test
    fun trialCageScoreRequiresAndReadsAnExplicitCageWarSkill() {
        val adaCageSkill = AlliancePlayerProfile(
            heroSkillSummary = "1er héros : Ada — Cage W1 niv. 5: réduit la DEF et les PV ennemis"
        )
        val unrelatedDamage = AlliancePlayerProfile(
            heroSkillSummary = "Bonus général : dégâts +25 %"
        )
        val robotOnlyDamage = AlliancePlayerProfile(
            robotSummary = "Cage W1: dégâts +25 %"
        )

        assertTrue(trialCageOffensiveScore(adaCageSkill) > 0)
        assertEquals(0, trialCageOffensiveScore(unrelatedDamage))
        assertEquals(0, trialCageOffensiveScore(robotOnlyDamage))
    }

    @Test
    fun trialCageParticipantsUseFirstHeroWarSkillLevelAndKeepFormationOrderForTies() {
        val low = AlliancePlayerProfile(
            id = "low",
            playerName = "Niveau 3",
            heroSkillSummary = "1er héros : Tyronn — Cage W1 niv. 3: dégâts ennemis reçus +25 %"
        )
        val high = AlliancePlayerProfile(
            id = "high",
            playerName = "Niveau 5",
            heroSkillSummary = "1er héros : Phoenix — Cage W1 niv. 5: dégâts alliés +25 %"
        )
        val tied = AlliancePlayerProfile(
            id = "tied",
            playerName = "Égalité niveau 5",
            heroSkillSummary = "1er héros : Koschevoi — Cage W1 niv. 5: dégâts alliés +25 %"
        )
        val unconfirmed = AlliancePlayerProfile(
            id = "unknown",
            playerName = "Non confirmé",
            heroSkillSummary = "Phoenix W1 niv. 5: dégâts alliés +25 %"
        )

        val selected = trialCageParticipantCandidates(
            listOf(low, high, tied, unconfirmed),
            leaderId = null
        )

        assertEquals(listOf("high", "tied"), selected.map { it.id })
        assertEquals(5, trialCageFirstWarSkillLevel(high))
        assertEquals(0, trialCageFirstWarSkillLevel(unconfirmed))
    }

    @Test
    fun trialCageLeaderScoreUsesAllThreeConfirmedHeroWarSkillsButNotUnconfirmedLines() {
        val leader = AlliancePlayerProfile(
            heroSkillSummary = """
                1er héros : Défenseur — Cage W1 niv. 5: PV alliés +25 %
                2e héros : Phoenix — Cage W1 niv. 5: dégâts infligés par les troupes alliées +25 %
                3e héros : Lofili — Cage W1 niv. 5: ATK des troupes alliées +25 %
            """.trimIndent()
        )
        val oneHeroOnly = AlliancePlayerProfile(
            heroSkillSummary = """
                1er héros : Défenseur — Cage W1 niv. 5: PV alliés +25 %
                2e héros : Phoenix — W1 niv. 5: dégâts alliés +25 %
                3e héros : Lofili — compétence non confirmée
            """.trimIndent()
        )

        assertEquals(7, trialCageLeaderOffensiveScore(leader))
        assertEquals(0, trialCageOffensiveScore(leader))
        assertEquals(0, trialCageLeaderOffensiveScore(oneHeroOnly))
    }

    @Test
    fun trialCageLeaderCountsAllConfirmedWarSkillsButJoinerStillUsesOnlyFirstHeroW1() {
        val leader = AlliancePlayerProfile(
            heroSkillSummary = """
                1er héros : Tyronn — Cage W1 niv. 5: dégâts infligés +25 %
                1er héros : Tyronn — Cage W2 niv. 5: ATK alliée +20 %
                2e héros : Phoenix — Cage W1 niv. 5: PV alliés +25 %
                2e héros : Phoenix — Cage W2 niv. 5: létalité alliée +20 %
                3e héros : Lofili — Cage W1 niv. 5: dégâts alliés +25 %
                3e héros : Lofili — Cage W3 niv. 5: ATK alliée +10 %
            """.trimIndent()
        )
        val participant = AlliancePlayerProfile(
            heroSkillSummary = """
                1er héros : Tyronn — Cage W2 niv. 5: dégâts alliés +25 %
                1er héros : Tyronn — Cage W1 niv. 5: PV alliés +25 %
            """.trimIndent()
        )

        assertEquals(14, trialCageLeaderOffensiveScore(leader))
        assertTrue(trialCageOffensiveScore(leader) > 0)
        assertEquals(0, trialCageOffensiveScore(participant))
    }
    @Test
    fun trialCageParticipantSelectionExcludesLeaderAndCapsAtFour() {
        val roster = (1..6).map { level ->
            AlliancePlayerProfile(
                id = "p$level",
                playerName = "Joueur $level",
                heroSkillSummary = "1er héros : Héros $level — Cage W1 niv. $level: dégâts alliés +25 %"
            )
        }

        val selected = trialCageParticipantCandidates(roster, leaderId = "p6")

        assertEquals(listOf("p5", "p4", "p3", "p2"), selected.map { it.id })
    }

    @Test
    fun trialCageRecognizesDistinctConfirmedWarEffectsAcrossHeroFamilies() {
        val confirmedEffects = listOf(
            "1er héros : Tyronn — Cage W1 niv. 5: les troupes ennemies subissent +25 % de dégâts",
            "1er héros : Phoenix — Cage W1 niv. 5: les troupes alliées infligent +25 % de dégâts",
            "1er héros : Lee — Cage W1 niv. 5: la cible subit +50 % de dégâts tactiques",
            "1er héros : Koschevoi — Cage W1 niv. 5: dégâts des troupes alliées +25 %",
            "1er héros : Whisper — Cage W1 niv. 5: DEF ennemie réduite de 20 %"
        )

        confirmedEffects.forEach { summary ->
            assertTrue(
                "Effet Cage confirmé non reconnu : $summary",
                trialCageOffensiveScore(AlliancePlayerProfile(heroSkillSummary = summary)) > 0
            )
        }
    }

    @Test
    fun trialCageRecognizesDocumentedFirstWarSkillDamageEffectsAcrossHeroFamilies() {
        val offensiveWarSkills = listOf(
            "1er héros : Lunarl — Cage W1 niv. 5: augmente les dégâts infligés par toutes les troupes alliées de 25 %",
            "1er héros : Lofili — Cage W1 niv. 5: augmente l'ATK de toutes les troupes alliées de 25 %",
            "1er héros : Samir — Cage W1 niv. 5: augmente l'ATK des troupes de 14 % et la létalité de 12 %",
            "1er héros : Tyronn — Cage W1 niv. 5: augmente les dégâts subis par toutes les troupes ennemies de 25 %",
            "1er héros : Phoenix — Cage W1 niv. 5: augmente les dégâts infligés par toutes les troupes alliées de 25 %",
            "1er héros : Lee — Cage W1 niv. 5: chaque attaque de Bomber augmente les dégâts tactiques subis par la cible de 50 %",
            "1er héros : ADA — Cage W1 niv. 5: réduit la DEF ennemie de 10 % et les PV de 15 %",
            "1er héros : Koschevoi — Cage W1 niv. 5: augmente les dégâts de toutes les troupes alliées de 25 %",
            "1er héros : Whisper — Cage W1 niv. 5: réduit la DEF des troupes ennemies de 20 %",
            "1er héros : Drake — Cage W1 niv. 5: les Shooters lancent une attaque tactique supplémentaire tous les 3 tours",
            "1er héros : Veronica — Cage W1 niv. 5: 50 % de chance d'augmenter les dégâts subis par l'ennemi de 50 %",
        )

        offensiveWarSkills.forEach { summary ->
            assertTrue(
                "Compétence offensive documentée non reconnue : $summary",
                trialCageOffensiveScore(AlliancePlayerProfile(heroSkillSummary = summary)) > 0
            )
        }
    }

    @Test
    fun trialCageDoesNotPromoteCriticalChanceWithoutConfirmedDamageBonus() {
        val criticalChanceOnly = AlliancePlayerProfile(
            heroSkillSummary = "1er héros : Ryuichi Ito — Cage W1 niv. 5: 5 % de chance de déclencher un coup critique lors des attaques de base"
        )

        assertEquals(0, trialCageOffensiveScore(criticalChanceOnly))
    }

    @Test
    fun trialCageRecognizesReviewedSeasonSixAndSevenOffensiveJoinerSkills() {
        val documentedCandidates = listOf(
            "1er héros : Kate — Cage W1 niv. 5: augmente l'ATK de toutes les troupes alliées de 25 %",
            "1er héros : Worrell — Cage W1 niv. 5: augmente les dégâts des attaques de base de 25 %",
            "1er héros : Rex — Cage W1 niv. 5: augmente les dégâts des Shooters de 25 %",
            "1er héros : Minyeon & Taehun — Cage W1 niv. 5: augmente les dégâts contre les bêtes et en Cage de 30 %"
        )

        documentedCandidates.forEach { summary ->
            assertTrue(
                "Compétence saisonnière documentée non reconnue : $summary",
                trialCageOffensiveScore(AlliancePlayerProfile(heroSkillSummary = summary)) > 0
            )
        }
    }
    @Test
    fun trialCageRejectsDefensiveAndUnresolvedConditionalWarSkills() {
        val defensiveOnly = listOf(
            "1er héros : Mireya — Cage W1 niv. 5: réduit l'ATK des troupes ennemies de 20 %",
            "1er héros : Sawyer — Cage W1 niv. 5: réduit les PV des troupes ennemies de 20 %",
            "1er héros : Alph — Cage W1 niv. 5: réduit la létalité des troupes ennemies de 20 %",
            "1er héros : Lanchester — Cage W1 niv. 5: si la puissance initiale des troupes ennemies dépasse la nôtre, les PV alliés augmentent de 25 %, sinon la létalité alliée augmente de 30 %",
            "1er héros : Lanchester — Cage W1 niv. 5: augmente la létalité alliée de 30 % si la puissance ennemie initiale est supérieure"
        )

        defensiveOnly.forEach { summary ->
            assertEquals(
                "Compétence défensive ou conditionnelle non résolue reconnue à tort : $summary",
                0,
                trialCageOffensiveScore(AlliancePlayerProfile(heroSkillSummary = summary))
            )
        }
    }

    @Test
    fun trialCageDoesNotScoreLethalityAsDirectDamage() {
        val lethalityOnly = AlliancePlayerProfile(
            heroSkillSummary = "1er héros : Xuanming — Cage W1 niv. 5: augmente la létalité de toutes les troupes alliées de 25 %"
        )
        val attackAndLethality = AlliancePlayerProfile(
            heroSkillSummary = "1er héros : Samir — Cage W1 niv. 5: augmente l'ATK des troupes de 14 % et la létalité de 12 %"
        )

        assertEquals(0, trialCageOffensiveScore(lethalityOnly))
        assertTrue(trialCageOffensiveScore(attackAndLethality) > 0)
    }

    @Test
    fun trialCageRejectsCompactEnemyBuffAndAlliedDebuffNotation() {
        val nonOffensiveShortForms = listOf(
            "1er héros : Héros — Cage W1 niv. 5: DEF ennemie +20 %",
            "1er héros : Héros — Cage W1 niv. 5: ATK ennemie +20 %",
            "1er héros : Héros — Cage W1 niv. 5: Enemy DEF +20%",
            "1er héros : Héros — Cage W1 niv. 5: Enemy DEF 20%",
            "1er héros : Héros — Cage W1 niv. 5: Enemy defense 20%",
            "1er héros : Héros — Cage W1 niv. 5: DEF ennemie 20 %",
            "1er héros : Héros — Cage W1 niv. 5: Enemy ATK +20%",
            "1er héros : Héros — Cage W1 niv. 5: ATK alliée -20 %",
            "1er héros : Héros — Cage W1 niv. 5: Létalité alliée -20 %"
        )

        nonOffensiveShortForms.forEach { summary ->
            assertEquals(
                "Notation courte défensive reconnue à tort : $summary",
                0,
                trialCageOffensiveScore(AlliancePlayerProfile(heroSkillSummary = summary))
            )
        }

        val enemyDefenseReduced = AlliancePlayerProfile(
            heroSkillSummary = "1er héros : Héros — Cage W1 niv. 5: DEF ennemie -20 %"
        )
        val enemyDefenseReducedEnglish = AlliancePlayerProfile(
            heroSkillSummary = "1st hero: Hero — Cage W1 level 5: enemy defense reduced by 20%"
        )
        assertTrue(trialCageOffensiveScore(enemyDefenseReduced) > 0)
        assertTrue(trialCageOffensiveScore(enemyDefenseReducedEnglish) > 0)
    }

    @Test
    fun trialCageRecognizesDamageExplicitlyReceivedByEnemyTroops() {
        val enemyDamage = AlliancePlayerProfile(
            heroSkillSummary = "1st hero: Tyronn — Cage W1 level 5: damage received by enemy troops +25%"
        )
        assertTrue(trialCageOffensiveScore(enemyDamage) > 0)
    }

    @Test
    fun trialCageDoesNotScoreDamageReceivedByOurOwnTroopsAsOffense() {
        val alliedDamageReceived = AlliancePlayerProfile(
            heroSkillSummary = "1er héros : Tyronn — Cage W1 niv. 3: dégâts ennemis reçus +25 %"
        )
        val alliedTroopsTakeDamage = AlliancePlayerProfile(
            heroSkillSummary = "1er héros : Héros — Cage W1 niv. 5: dégâts subis par les troupes alliées +25 %"
        )
        val enemyTakesDamage = AlliancePlayerProfile(
            heroSkillSummary = "1er héros : Tyronn — Cage W1 niv. 5: les troupes ennemies subissent +25 % de dégâts"
        )
        val ourTroopsTakeEnemyDamageEnglish = AlliancePlayerProfile(
            heroSkillSummary = "1st hero: Hero — Cage W1 level 5: enemy damage received +25%"
        )
        val alliedDamageDealtReduced = AlliancePlayerProfile(
            heroSkillSummary = "1er héros : Héros — Cage W1 niv. 5: réduit les dégâts infligés par les troupes alliées de 20 %"
        )
        val alliedDamageDealtReducedEnglish = AlliancePlayerProfile(
            heroSkillSummary = "1st hero: Hero — Cage W1 level 5: reduces damage dealt by allied troops by 20%"
        )
        val enemyDefenseIncreased = AlliancePlayerProfile(
            heroSkillSummary = "1er héros : Héros — Cage W1 niv. 5: augmente la DEF des troupes ennemies de 20 %"
        )
        val enemyAttackIncreased = AlliancePlayerProfile(
            heroSkillSummary = "1er héros : Héros — Cage W1 niv. 5: augmente l'ATK des troupes ennemies de 20 %"
        )
        val alliedAttackReduced = AlliancePlayerProfile(
            heroSkillSummary = "1er héros : Héros — Cage W1 niv. 5: réduit l'ATK des troupes alliées de 20 %"
        )
        val alliedLethalityReduced = AlliancePlayerProfile(
            heroSkillSummary = "1er héros : Héros — Cage W1 niv. 5: réduit la létalité des troupes alliées de 20 %"
        )
        val enemyAttackReducedEnglish = AlliancePlayerProfile(
            heroSkillSummary = "1st hero: Hero — Cage W1 level 5: decreases enemy troops' attack by 20%"
        )
        val enemyDefenseIncreasedEnglish = AlliancePlayerProfile(
            heroSkillSummary = "1st hero: Hero — Cage W1 level 5: increases enemy troops' defense by 20%"
        )
        val alliedLethalityReducedEnglish = AlliancePlayerProfile(
            heroSkillSummary = "1st hero: Hero — Cage W1 level 5: reduces allied troops' lethality by 20%"
        )

        assertEquals(0, trialCageOffensiveScore(alliedDamageReceived))
        assertEquals(0, trialCageOffensiveScore(alliedTroopsTakeDamage))
        assertEquals(0, trialCageOffensiveScore(ourTroopsTakeEnemyDamageEnglish))
        assertEquals(0, trialCageOffensiveScore(alliedDamageDealtReduced))
        assertEquals(0, trialCageOffensiveScore(alliedDamageDealtReducedEnglish))
        assertEquals(0, trialCageOffensiveScore(enemyDefenseIncreased))
        assertEquals(0, trialCageOffensiveScore(enemyAttackIncreased))
        assertEquals(0, trialCageOffensiveScore(alliedAttackReduced))
        assertEquals(0, trialCageOffensiveScore(alliedLethalityReduced))
        assertEquals(0, trialCageOffensiveScore(enemyAttackReducedEnglish))
        assertEquals(0, trialCageOffensiveScore(enemyDefenseIncreasedEnglish))
        assertEquals(0, trialCageOffensiveScore(alliedLethalityReducedEnglish))
        assertTrue(trialCageOffensiveScore(enemyTakesDamage) > 0)
    }

    @Test
    fun trialCageDoesNotPromoteConditionalSurvivalOrUnconfirmedSkillText() {
        val alliedSurvival = AlliancePlayerProfile(
            heroSkillSummary = "1er héros : Héros — Cage W1 niv. 5: PV alliés +25 % et DEF +20 %"
        )
        val genericHeroSkill = AlliancePlayerProfile(
            heroSkillSummary = "1er héros : Phoenix — W1 niv. 5: dégâts alliés +25 %"
        )
        val robotOnlyCageEffect = AlliancePlayerProfile(
            heroSkillSummary = "1er héros : Phoenix — compétences War non renseignées",
            robotSummary = "Cage W1 niv. 5: dégâts alliés +25 %"
        )

        assertEquals(0, trialCageOffensiveScore(alliedSurvival))
        assertEquals(0, trialCageOffensiveScore(genericHeroSkill))
        assertEquals(0, trialCageOffensiveScore(robotOnlyCageEffect))
    }

    @Test
    fun trialCageScoreDoesNotInventEvidenceForEmptyProfiles() {
        assertEquals(0, trialCageOffensiveScore(AlliancePlayerProfile()))
    }

    @Test
    fun frenchTrialCageEventNameIsLocalized() {
        assertEquals("Cage d’essai", AdviceMode.TRIAL_CAGE.titleFor(AppLanguage.FR))
    }

    @Test
    fun everyEventModeHasFrenchGuidance() {
        AdviceMode.values().forEach { mode ->
            assertFalse("${mode.name} has no French event guidance", mode.briefFor(AppLanguage.FR).isBlank())
        }
    }


    @Test
    fun trialCageAcceptsExplicitEnglishFirstHeroSkillAndRejectsGenericWarText() {
        val confirmed = AlliancePlayerProfile(
            heroSkillSummary = "1st hero: Tyronn — Cage W1 level 5: damage received by enemy troops +25%"
        )
        val generic = AlliancePlayerProfile(
            heroSkillSummary = "First hero: Phoenix — W1 level 5: allied damage +25%"
        )
        assertTrue(trialCageOffensiveScore(confirmed) > 0)
        assertEquals(0, trialCageOffensiveScore(generic))
        assertEquals(5, trialCageFirstWarSkillLevel(confirmed))
    }

    @Test
    fun heroNamesAndEquipmentNotesNeverReplaceExplicitCageSkillEvidence() {
        val equipmentOnly = listOf(
            AlliancePlayerProfile(playerName = "Ada", heroSkillSummary = "Ada · Rally · ATK +16%"),
            AlliancePlayerProfile(playerName = "Edwin", heroSkillSummary = "Edwin · Solo · PV +16%"),
            AlliancePlayerProfile(playerName = "Phoenix", heroSkillSummary = "Phoenix · War bonus · dégâts +25%")
        )
        equipmentOnly.forEach { assertEquals(0, trialCageOffensiveScore(it)) }

        val confirmed = AlliancePlayerProfile(
            playerName = "Ada",
            heroSkillSummary = "1er héros : Ada — Cage W1 niv. 5 : réduit la DEF ennemie de 20 %"
        )
        assertTrue(trialCageOffensiveScore(confirmed) > 0)
    }

}

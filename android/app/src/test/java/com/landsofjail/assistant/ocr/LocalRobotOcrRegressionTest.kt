package com.landsofjail.assistant.ocr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import com.landsofjail.assistant.model.RobotRecord
import com.landsofjail.assistant.model.RobotSkill
import com.landsofjail.assistant.model.applyManualRobotEdit
import org.junit.Test

class LocalRobotOcrRegressionTest {
    @Test
    fun extractsKnownRobotAndOnlyLevelExplicitOnSameLine() {
        val result = LandsOfJailOcrParser.parseLocalOcrText("Yokozuna Level 10")

        assertEquals(1, result.robots.size)
        assertEquals("Yokozuna", result.robots.single().nom)
        assertEquals("10", result.robots.single().niveau)
        assertTrue(result.robots.single().incertain)
        assertTrue(result.robots.single().raisonIncertitude.orEmpty().contains("puissance"))
    }

    @Test
    fun doesNotAttachLevelFromFollowingLineToRobot() {
        val result = LandsOfJailOcrParser.parseLocalOcrText("Yokozuna\nLevel 10")

        assertEquals(1, result.robots.size)
        assertEquals(null, result.robots.single().niveau)
        assertTrue(result.robots.single().incertain)
    }

    @Test
    fun robotPowerLabelIsNeverPromotedToPlayerPower() {
        val result = LandsOfJailOcrParser.parseLocalOcrText(
            "Yokozuna Level 10 Power 900000"
        )

        assertEquals(null, result.power)
        assertEquals("900000", result.robots.single().puissance)
    }

    @Test
    fun compactRobotPowerIsExcludedFromPlayerPowerFallback() {
        val result = LandsOfJailOcrParser.parseLocalOcrText(
            "Yokozuna Level 10 Power 900M"
        )

        assertEquals(null, result.power)
        assertEquals("900M", result.robots.single().puissance)
    }

    @Test
    fun explicitPlayerPowerOnSeparateLineRemainsAvailableBesideRobotCard() {
        val result = LandsOfJailOcrParser.parseLocalOcrText(
            "Yokozuna Level 10 Power 900000\\nPlayer Power 12M"
        )

        assertEquals("12M", result.power?.puissanceTotaleTexte)
        assertEquals("900000", result.robots.single().puissance)
    }

    @Test
    fun doesNotCreateRobotFromGenericBuildingOrUnknownName() {
        val building = LandsOfJailOcrParser.parseLocalOcrText("Robot Center Level 12")
        val unknown = LandsOfJailOcrParser.parseLocalOcrText("Unknown Bot Level 30")

        assertTrue(building.robots.isEmpty())
        assertTrue(unknown.robots.isEmpty())
    }

    @Test
    fun canonicalizesKnownRobotAliasAndAvoidsDuplicates() {
        val result = LandsOfJailOcrParser.parseLocalOcrText(
            "Phantom Cat Level 8\nChat Fantôme Level 9"
        )

        assertEquals(1, result.robots.size)
        assertEquals("Phantom Cat", result.robots.single().nom)
        assertEquals("8", result.robots.single().niveau)
    }

    @Test
    fun doesNotInventRobotStatsOrSkillsFromNearbyNumbers() {
        val result = LandsOfJailOcrParser.parseLocalOcrText(
            "Yokozuna Level 10\nPower 900000\nRare 5\nSkill 3"
        )

        val robot = result.robots.single()
        assertEquals(null, robot.puissance)
        assertEquals(null, robot.rarete)
        assertTrue(robot.competences.isEmpty())
        assertTrue(robot.incertain)
    }
    @Test
    fun extractsOnlyExplicitlyLabelledRobotStatsFromIdentityLine() {
        val result = LandsOfJailOcrParser.parseLocalOcrText(
            "Yokozuna Level 10 Power 900000 Rarity 5"
        )

        val robot = result.robots.single()
        assertEquals("10", robot.niveau)
        assertEquals("900000", robot.puissance)
        assertEquals("5", robot.rarete)
        assertTrue(robot.incertain)
    }

    @Test
    fun doesNotShareSameLineStatsAcrossTwoRobotIdentities() {
        val result = LandsOfJailOcrParser.parseLocalOcrText(
            "Yokozuna Ranger Level 10 Power 900000 Rarity 5"
        )

        assertEquals(2, result.robots.size)
        result.robots.forEach { robot ->
            assertEquals(null, robot.niveau)
            assertEquals(null, robot.puissance)
            assertEquals(null, robot.rarete)
            assertTrue(robot.incertain)
            assertTrue(robot.raisonIncertitude.orEmpty().contains("Plusieurs robots"))
        }
    }

    @Test
    fun doesNotAttachRobotStatsFromFollowingLines() {
        val result = LandsOfJailOcrParser.parseLocalOcrText(
            "Yokozuna Level 10\nPower 900000\nRarity 5"
        )

        val robot = result.robots.single()
        assertEquals("10", robot.niveau)
        assertEquals(null, robot.puissance)
        assertEquals(null, robot.rarete)
        assertTrue(robot.incertain)
    }

    @Test
    fun doesNotMergeRepeatedRobotIdentityWithoutLayoutEvidence() {
        val result = LandsOfJailOcrParser.parseLocalOcrText(
            "Yokozuna Level 10\nYokozuna Power 900000 Rarity 5\nPower 777777"
        )

        assertEquals(1, result.robots.size)
        val robot = result.robots.single()
        assertEquals("10", robot.niveau)
        assertEquals(null, robot.puissance)
        assertEquals(null, robot.rarete)
        assertTrue(robot.incertain)
    }

    @Test
    fun keepsNameOnlyRobotUncertainAfterRepeatedIdentity() {
        val result = LandsOfJailOcrParser.parseLocalOcrText("Yokozuna\nYokozuna")

        assertEquals(1, result.robots.size)
        assertTrue(result.robots.single().incertain)
    }


    @Test
    fun parsesExplicitRobotStatsWithChineseJapaneseAndKoreanLabels() {
        val samples = listOf(
            "Yokozuna 等级 10 战力 900000 稀有度 5",
            "Yokozuna レベル 10 戦力 900000 レアリティ 5",
            "Yokozuna 레벨 10 전투력 900000 희귀도 5"
        )

        samples.forEach { sample ->
            val robot = LandsOfJailOcrParser.parseLocalOcrText(sample).robots.single()
            assertEquals("10", robot.niveau)
            assertEquals("900000", robot.puissance)
            assertEquals("5", robot.rarete)
            assertTrue(robot.incertain)
        }
    }

    @Test
    fun parsesExplicitRobotStatsWithRussianLabels() {
        val robot = LandsOfJailOcrParser.parseLocalOcrText(
            "Yokozuna уровень 10 мощь 900000 редкость 5"
        ).robots.single()

        assertEquals("10", robot.niveau)
        assertEquals("900000", robot.puissance)
        assertEquals("5", robot.rarete)
        assertTrue(robot.incertain)
    }


    @Test
    fun parsesExplicitRobotStatsWithGermanItalianAndTurkishLabels() {
        val samples = listOf(
            "Yokozuna Stufe 10 Kampfkraft 900000 Seltenheit 5",
            "Yokozuna livello 10 potenza 900000 rarità 5",
            "Yokozuna seviye 10 güç 900000 nadirlik 5"
        )

        samples.forEach { sample ->
            val robot = LandsOfJailOcrParser.parseLocalOcrText(sample).robots.single()
            assertEquals("10", robot.niveau)
            assertEquals("900000", robot.puissance)
            assertEquals("5", robot.rarete)
            assertTrue(robot.incertain)
        }
    }


    @Test
    fun manualRobotWithoutExplicitReviewRemainsUncertain() {
        val robot = applyManualRobotEdit(
            previous = null,
            name = "Yokozuna",
            level = "10",
            power = "900000",
            rarity = "5",
            skills = listOf(RobotSkill(nom = "Impact", niveau = "3")),
            confirmAllData = false
        )

        assertTrue(robot.incertain)
        assertTrue(robot.raisonIncertitude.orEmpty().contains("vérification"))
    }

    @Test
    fun explicitManualRobotReviewClearsUncertainty() {
        val robot = applyManualRobotEdit(
            previous = RobotRecord(
                nom = "Yokozuna",
                niveau = "10",
                incertain = true,
                raisonIncertitude = "OCR à vérifier",
                competences = listOf(RobotSkill(nom = "Impact", niveau = "3", incertain = true))
            ),
            name = "Yokozuna",
            level = "10",
            power = "900000",
            rarity = "5",
            skills = listOf(RobotSkill(nom = "Impact", niveau = "3")),
            confirmAllData = true
        )

        assertTrue(!robot.incertain)
        assertTrue(robot.competences.none { it.incertain })
    }

}
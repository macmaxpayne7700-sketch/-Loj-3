package com.landsofjail.assistant.ocr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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
    fun mergesExplicitStatsFromRepeatedIdentityLineWithoutUsingUnlabelledNeighbors() {
        val result = LandsOfJailOcrParser.parseLocalOcrText(
            "Yokozuna Level 10\nYokozuna Power 900000 Rarity 5\nPower 777777"
        )

        assertEquals(1, result.robots.size)
        val robot = result.robots.single()
        assertEquals("10", robot.niveau)
        assertEquals("900000", robot.puissance)
        assertEquals("5", robot.rarete)
        assertTrue(robot.incertain)
    }

    @Test
    fun keepsNameOnlyRobotUncertainAfterRepeatedObservationMerge() {
        val result = LandsOfJailOcrParser.parseLocalOcrText("Yokozuna\\nYokozuna")

        assertEquals(1, result.robots.size)
        assertTrue(result.robots.single().incertain)
    }

}
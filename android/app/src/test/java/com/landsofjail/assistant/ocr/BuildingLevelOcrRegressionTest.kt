package com.landsofjail.assistant.ocr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BuildingLevelOcrRegressionTest {

    @Test
    fun recognizesExplicitBuildingLabelsAcrossSupportedLanguages() {
        val samples = listOf(
            "Laboratoire niv. 30" to ("lab" to 30),
            "Command Center Level 22" to ("command_center" to 22),
            "Küche 18" to ("kitchen" to 18),
            "Fabbrica 20" to ("factory" to 20),
            "Kapı 9" to ("gate" to 9),
            "Склад 12" to ("warehouse" to 12),
            "实验室 30" to ("lab" to 30)
        )

        samples.forEach { (text, expected) ->
            val observations = LandsOfJailOcrParser.parseLocalOcrText(text).buildingLevels
            assertEquals("Unexpected building parse for: $text", 1, observations.size)
            assertEquals("Unexpected building ID for: $text", expected.first, observations.single().buildingId)
            assertEquals("Unexpected building level for: $text", expected.second, observations.single().level)
            assertEquals(false, observations.single().confirmed)
        }
    }

    @Test
    fun recognizesLevelMarkerBeforeAnExplicitBuildingLabel() {
        val observations = LandsOfJailOcrParser.parseLocalOcrText("Niv. 30 laboratoire").buildingLevels

        assertEquals(1, observations.size)
        assertEquals("lab", observations.single().buildingId)
        assertEquals(30, observations.single().level)
    }

    @Test
    fun doesNotInferBuildingFromGenericOrUnlabelledLevelText() {
        val result = LandsOfJailOcrParser.parseLocalOcrText(
            "Barracks Level 30\nLevel 30\nUpgrade 18"
        )

        assertTrue(result.buildingLevels.isEmpty())
    }
    @Test
    fun recognizesItalianAndTurkishLevelMarkersAfterBuildingNames() {
        val italian = LandsOfJailOcrParser.parseLocalOcrText("Magazzino livello 30")
        val turkish = LandsOfJailOcrParser.parseLocalOcrText("Depo seviye 28")

        assertEquals(1, italian.buildingLevels.size)
        assertEquals("warehouse", italian.buildingLevels.single().buildingId)
        assertEquals(30, italian.buildingLevels.single().level)
        assertEquals(1, turkish.buildingLevels.size)
        assertEquals("warehouse", turkish.buildingLevels.single().buildingId)
        assertEquals(28, turkish.buildingLevels.single().level)
        assertEquals(false, italian.buildingLevels.single().confirmed)
        assertEquals(false, turkish.buildingLevels.single().confirmed)
    }

}

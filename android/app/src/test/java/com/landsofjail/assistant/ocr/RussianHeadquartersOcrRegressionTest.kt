package com.landsofjail.assistant.ocr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class RussianHeadquartersOcrRegressionTest {
    @Test
    fun readsRussianPowerAndAbbreviatedHeadquartersLevelWhenLevelPrecedesName() {
        val result = LandsOfJailOcrParser.parseLocalOcrText(
            "Мощь: 8.6M\nУр. 18 Офис начальника"
        )

        assertNotNull(result.power)
        assertEquals(8_600_000L, result.power?.puissanceTotaleNumerique)
        assertEquals("Niv. 18", result.power?.niveauPrisonOuQG)
    }

    @Test
    fun readsRussianHeadquartersLevelWhenAbbreviationFollowsName() {
        val result = LandsOfJailOcrParser.parseLocalOcrText(
            "Мощь: 8.6M\nОфис начальника Ур. 18"
        )

        assertEquals("Niv. 18", result.power?.niveauPrisonOuQG)
    }

    @Test
    fun doesNotAssignRussianOtherBuildingLevelToHeadquarters() {
        val result = LandsOfJailOcrParser.parseLocalOcrText(
            "Мощь: 8.6M\nКухня\nУр. 6"
        )

        assertEquals(null, result.power?.niveauPrisonOuQG)
    }
    @Test
    fun doesNotTreatGenericPrisonTextAsHeadquartersLevel() {
        val result = LandsOfJailOcrParser.parseLocalOcrText(
            "Мощь: 8.6M\nPrison 8"
        )

        assertEquals(null, result.power?.niveauPrisonOuQG)
    }

}

package com.landsofjail.assistant.ocr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class PlayerPowerOcrRegressionTest {
    @Test
    fun recognizesFrenchFullPlayerPowerLabels() {
        val total = LandsOfJailOcrParser.parseLocalOcrText("Puissance totale : 12,4M")
        val account = LandsOfJailOcrParser.parseLocalOcrText("Puissance du compte : 12,4M")

        assertNotNull(total.power)
        assertEquals(12_400_000L, total.power?.puissanceTotaleNumerique)
        assertNotNull(account.power)
        assertEquals(12_400_000L, account.power?.puissanceTotaleNumerique)
    }

    @Test
    fun recognizesItalianGermanTurkishAndRussianPowerLabels() {
        val italian = LandsOfJailOcrParser.parseLocalOcrText("Potenza totale: 12,4M")
        val german = LandsOfJailOcrParser.parseLocalOcrText("Macht des Kontos: 12.4M")
        val turkish = LandsOfJailOcrParser.parseLocalOcrText("Hesap Gücü: 12,4M")
        val russian = LandsOfJailOcrParser.parseLocalOcrText("Мощь аккаунта: 8.6M")

        assertEquals(12_400_000L, italian.power?.puissanceTotaleNumerique)
        assertEquals(12_400_000L, german.power?.puissanceTotaleNumerique)
        assertEquals(12_400_000L, turkish.power?.puissanceTotaleNumerique)
        assertEquals(8_600_000L, russian.power?.puissanceTotaleNumerique)
    }

    @Test
    fun robotPowerStillCannotBecomePlayerPower() {
        val result = LandsOfJailOcrParser.parseLocalOcrText("Yokozuna Level 10 Power 900M")

        assertEquals(null, result.power)
        assertEquals("900M", result.robots.single().puissance)
    }
}

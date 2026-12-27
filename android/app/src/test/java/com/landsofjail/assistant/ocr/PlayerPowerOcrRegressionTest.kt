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
    fun billionSuffixIsParsedButRemainsUnverifiedForPowerAndResources() {
        val result = LandsOfJailOcrParser.parseLocalOcrText(
            "Puissance totale: 1.2B\nNourriture: 1.2B"
        )

        assertEquals(1_200_000_000L, result.power?.puissanceTotaleNumerique)
        assertEquals(true, result.power?.incertain)
        val food = result.resources.single()
        assertEquals(1_200_000_000.0, food.quantiteNumerique!!, 0.0)
        assertEquals(true, food.incertain)
    }

    @Test
    fun robotPowerStillCannotBecomePlayerPower() {
        val result = LandsOfJailOcrParser.parseLocalOcrText("Yokozuna Level 10 Power 900M")

        assertEquals(null, result.power)
        assertEquals("900M", result.robots.single().puissance)
    }
    @Test
    fun doesNotInferPlayerPowerFromUnlabelledNumberOnNonProfileScreen() {
        val result = LandsOfJailOcrParser.parseLocalOcrText(
            "Heroes\nTyronn Level 10\nUpgrade 12,400,000"
        )

        assertEquals("heros", result.detectedCategory)
        assertEquals(null, result.power)
    }

    @Test
    fun permitsUnlabelledPowerFallbackOnRecognizedPlayerProfile() {
        val result = LandsOfJailOcrParser.parseLocalOcrText(
            "Profile\nEugene\n12,400,000"
        )

        assertEquals("profil", result.detectedCategory)
        assertEquals(12_400_000L, result.power?.puissanceTotaleNumerique)
    }

    @Test
    fun parsesThePlayerProfilePowerValueWithoutConfusingItWithOtherStats() {
        val result = LandsOfJailOcrParser.parseLocalOcrText(
            "Player Profile\\nPower: 509 256 511"
        )

        assertEquals("profil", result.detectedCategory)
        assertEquals(509_256_511L, result.power?.puissanceTotaleNumerique)
    }

    @Test
    fun phantomCatCombatPowerRemainsRobotPowerAndNeverAccountPower() {
        val result = LandsOfJailOcrParser.parseLocalOcrText(
            "Phantom Cat Combat Power: 12.5M"
        )

        assertEquals(null, result.power)
        assertEquals(1, result.robots.size)
        assertEquals("12.5M", result.robots.single().puissance)
    }

}

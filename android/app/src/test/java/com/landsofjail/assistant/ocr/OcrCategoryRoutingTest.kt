package com.landsofjail.assistant.ocr

import org.junit.Assert.assertEquals
import org.junit.Test

class OcrCategoryRoutingTest {
    @Test
    fun parserUsesFullClassifierForRobotScreens() {
        assertEquals("robots", LandsOfJailOcrParser.parseLocalOcrText("Yokozuna Level 10").detectedCategory)
    }

    @Test
    fun parserUsesFullClassifierForForticladLabScreens() {
        assertEquals(
            "forticlad_lab",
            LandsOfJailOcrParser.parseLocalOcrText("Forticlad Lab Hyperalloy").detectedCategory
        )
    }

    @Test
    fun parserDoesNotForceAmbiguousFelonScreenIntoOneCategory() {
        assertEquals("ocr_local", LandsOfJailOcrParser.parseLocalOcrText("Felon").detectedCategory)
    }

    @Test
    fun parserRecognizesTrialCageDamageScreen() {
        assertEquals(
            "trial_cage",
            LandsOfJailOcrParser.parseLocalOcrText("Trial Cage Damage Ranking").detectedCategory
        )
    }
}

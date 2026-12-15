package com.landsofjail.assistant.ui

import com.landsofjail.assistant.model.AppLanguage
import com.landsofjail.assistant.model.AdviceMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DashboardBannerTitleTest {
    @Test
    fun italianIsRegisteredAsTheSeventhSupportedLanguage() {
        assertEquals(7, AppLanguage.entries.size)
        assertEquals("it", AppLanguage.IT.code)
        assertEquals("IT", AppLanguage.IT.label)
    }

    @Test
    fun italianCoachGuidanceUsesItalianText() {
        assertTrue(AdviceMode.TURMOIL_SURGE.briefFor(AppLanguage.IT).startsWith("Difesa dell'alleanza"))
    }

    @Test
    fun bannerTitleIsLocalizedForEverySupportedLanguage() {
        assertEquals("ASSISTANT LAND OF JAIL", dashboardBannerTitle(AppLanguage.FR))
        assertEquals("LAND OF JAIL ASSISTANT", dashboardBannerTitle(AppLanguage.EN))
        assertEquals("LAND-OF-JAIL-ASSISTENT", dashboardBannerTitle(AppLanguage.DE))
        assertEquals("LAND OF JAIL ASİSTANI", dashboardBannerTitle(AppLanguage.TR))
        assertEquals("ПОМОЩНИК LAND OF JAIL", dashboardBannerTitle(AppLanguage.RU))
        assertEquals("LAND OF JAIL 助手", dashboardBannerTitle(AppLanguage.ZH))
        assertEquals("ASSISTENTE LAND OF JAIL", dashboardBannerTitle(AppLanguage.IT))
    }
}

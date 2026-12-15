package com.landsofjail.assistant.ui

import com.landsofjail.assistant.model.AppLanguage
import org.junit.Assert.assertEquals
import org.junit.Test

class DashboardBannerTitleTest {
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

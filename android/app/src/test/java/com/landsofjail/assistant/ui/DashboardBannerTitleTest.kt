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
    fun dashboardTextSelectsExplicitItalianTranslationInsteadOfEnglishFallback() {
        assertEquals(
            "Accesso italiano",
            dashboardText(
                AppLanguage.IT,
                "Accès français",
                "English access",
                "Deutscher Zugriff",
                "Erişim Türkçe",
                "Доступ по-русски",
                "中文访问",
                "Accesso italiano"
            )
        )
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

    @Test
    fun prisonBannerUsesCompactHeightBelowTabletBreakpoint() {
        assertEquals(112, dashboardBannerHeightDp(320))
        assertEquals(112, dashboardBannerHeightDp(360))
        assertEquals(112, dashboardBannerHeightDp(719))
    }

    @Test
    fun prisonBannerUsesExpandedHeightAtTabletBreakpointAndAbove() {
        assertEquals(144, dashboardBannerHeightDp(720))
        assertEquals(144, dashboardBannerHeightDp(900))
        assertEquals(144, dashboardBannerHeightDp(1200))
    }

    @Test
    fun prisonBannerKeepsCompactHeightForZeroOrNegativeWidth() {
        assertEquals(112, dashboardBannerHeightDp(0))
        assertEquals(112, dashboardBannerHeightDp(-1))
    }

    @Test
    fun monitoringStartActionIsLocalizedForAllSevenLanguages() {
        assertEquals("Démarrer sur le jeu", dashboardMonitoringActionLabel(AppLanguage.FR, false))
        assertEquals("Start on Game", dashboardMonitoringActionLabel(AppLanguage.EN, false))
        assertEquals("Im Spiel starten", dashboardMonitoringActionLabel(AppLanguage.DE, false))
        assertEquals("Oyunda Başlat", dashboardMonitoringActionLabel(AppLanguage.TR, false))
        assertEquals("Запуск в игре", dashboardMonitoringActionLabel(AppLanguage.RU, false))
        assertEquals("游戏内启动", dashboardMonitoringActionLabel(AppLanguage.ZH, false))
        assertEquals("Avvia nel gioco", dashboardMonitoringActionLabel(AppLanguage.IT, false))
    }

    @Test
    fun monitoringStopActionIsLocalizedForAllSevenLanguages() {
        assertEquals("Arrêter la détection", dashboardMonitoringActionLabel(AppLanguage.FR, true))
        assertEquals("Stop detection", dashboardMonitoringActionLabel(AppLanguage.EN, true))
        assertEquals("Stoppen", dashboardMonitoringActionLabel(AppLanguage.DE, true))
        assertEquals("Algılamayı Durdur", dashboardMonitoringActionLabel(AppLanguage.TR, true))
        assertEquals("Остановить", dashboardMonitoringActionLabel(AppLanguage.RU, true))
        assertEquals("停止检测", dashboardMonitoringActionLabel(AppLanguage.ZH, true))
        assertEquals("Interrompi rilevamento", dashboardMonitoringActionLabel(AppLanguage.IT, true))
    }

    @Test
    fun usageAccessRequiredStatusIsLocalizedForAllSevenLanguages() {
        assertEquals("1. Statistiques d’utilisation : À autoriser", dashboardUsageAccessStatusLabel(AppLanguage.FR, false))
        assertEquals("1. Usage access: Required", dashboardUsageAccessStatusLabel(AppLanguage.EN, false))
        assertEquals("1. Nutzungszugriff: Erforderlich", dashboardUsageAccessStatusLabel(AppLanguage.DE, false))
        assertEquals("1. Kullanım erişimi: Gerekli", dashboardUsageAccessStatusLabel(AppLanguage.TR, false))
        assertEquals("1. Доступ к статистике: требуется", dashboardUsageAccessStatusLabel(AppLanguage.RU, false))
        assertEquals("1. 使用情况访问权限：需要授权", dashboardUsageAccessStatusLabel(AppLanguage.ZH, false))
        assertEquals("1. Accesso ai dati di utilizzo: necessario", dashboardUsageAccessStatusLabel(AppLanguage.IT, false))
    }

    @Test
    fun usageAccessGrantedStatusIsLocalizedForAllSevenLanguages() {
        assertEquals("1. Statistiques d’utilisation : Autorisées", dashboardUsageAccessStatusLabel(AppLanguage.FR, true))
        assertEquals("1. Usage access: Allowed", dashboardUsageAccessStatusLabel(AppLanguage.EN, true))
        assertEquals("1. Nutzungszugriff: Erlaubt", dashboardUsageAccessStatusLabel(AppLanguage.DE, true))
        assertEquals("1. Kullanım erişimi: İzin verildi", dashboardUsageAccessStatusLabel(AppLanguage.TR, true))
        assertEquals("1. Доступ к статистике: разрешён", dashboardUsageAccessStatusLabel(AppLanguage.RU, true))
        assertEquals("1. 使用情况访问权限：已允许", dashboardUsageAccessStatusLabel(AppLanguage.ZH, true))
        assertEquals("1. Accesso ai dati di utilizzo: consentito", dashboardUsageAccessStatusLabel(AppLanguage.IT, true))
    }
}

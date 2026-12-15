package com.landsofjail.assistant.ui

import com.landsofjail.assistant.model.AppLanguage
import org.junit.Assert.assertEquals
import org.junit.Test

class DashboardCaptureSetupTitleTest {
    @Test
    fun readyTitleIsLocalizedInAllSevenLanguages() {
        assertEquals("Capture & Détection prêtes", dashboardCaptureSetupTitle(AppLanguage.FR, true))
        assertEquals("Capture & Detection Ready", dashboardCaptureSetupTitle(AppLanguage.EN, true))
        assertEquals("Erfassung & Erkennung bereit", dashboardCaptureSetupTitle(AppLanguage.DE, true))
        assertEquals("Yakalama ve Algılama Hazır", dashboardCaptureSetupTitle(AppLanguage.TR, true))
        assertEquals("Захват и поиск готовы", dashboardCaptureSetupTitle(AppLanguage.RU, true))
        assertEquals("截图与检测已就绪", dashboardCaptureSetupTitle(AppLanguage.ZH, true))
        assertEquals("Cattura e rilevamento pronti", dashboardCaptureSetupTitle(AppLanguage.IT, true))
    }

    @Test
    fun setupTitleIsLocalizedInAllSevenLanguages() {
        assertEquals("Configuration requise (1 fois)", dashboardCaptureSetupTitle(AppLanguage.FR, false))
        assertEquals("Required Setup (once)", dashboardCaptureSetupTitle(AppLanguage.EN, false))
        assertEquals("Einmalige Einrichtung", dashboardCaptureSetupTitle(AppLanguage.DE, false))
        assertEquals("İlk Kurulum Gerekli", dashboardCaptureSetupTitle(AppLanguage.TR, false))
        assertEquals("Требуется настройка", dashboardCaptureSetupTitle(AppLanguage.RU, false))
        assertEquals("需要初始授权", dashboardCaptureSetupTitle(AppLanguage.ZH, false))
        assertEquals("Configurazione iniziale richiesta", dashboardCaptureSetupTitle(AppLanguage.IT, false))
    }
}

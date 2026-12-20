package com.landsofjail.assistant.ui

import com.landsofjail.assistant.model.AppLanguage
import org.junit.Assert.assertEquals
import org.junit.Test

class DashboardCaptureActionLabelTest {
    @Test
    fun analyzeScreenActionIsLocalizedInAllSevenLanguages() {
        assertEquals("Analyser l’écran", dashboardAnalyzeScreenLabel(AppLanguage.FR))
        assertEquals("Scan screen", dashboardAnalyzeScreenLabel(AppLanguage.EN))
        assertEquals("Bildschirm scannen", dashboardAnalyzeScreenLabel(AppLanguage.DE))
        assertEquals("Ekranı Tara", dashboardAnalyzeScreenLabel(AppLanguage.TR))
        assertEquals("Сканировать", dashboardAnalyzeScreenLabel(AppLanguage.RU))
        assertEquals("扫描屏幕", dashboardAnalyzeScreenLabel(AppLanguage.ZH))
        assertEquals("Analizza schermata", dashboardAnalyzeScreenLabel(AppLanguage.IT))
    }

    @Test
    fun importImageActionIsLocalizedInAllSevenLanguages() {
        assertEquals("Importer image", dashboardImportImageLabel(AppLanguage.FR))
        assertEquals("Import image", dashboardImportImageLabel(AppLanguage.EN))
        assertEquals("Bild wählen", dashboardImportImageLabel(AppLanguage.DE))
        assertEquals("Resim Seç", dashboardImportImageLabel(AppLanguage.TR))
        assertEquals("Загрузить фото", dashboardImportImageLabel(AppLanguage.RU))
        assertEquals("导入图片", dashboardImportImageLabel(AppLanguage.ZH))
        assertEquals("Importa immagine", dashboardImportImageLabel(AppLanguage.IT))
    }
}

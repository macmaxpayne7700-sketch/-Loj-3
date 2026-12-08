package com.landsofjail.assistant.service

import org.junit.Assert.assertEquals
import org.junit.Test

class ServiceLocalizationTest {

    private fun resolve(languageCode: String?) = resolveServiceText(
        languageCode = languageCode,
        fr = "Analyser l’écran",
        en = "Analyze screen",
        de = "Bildschirm analysieren",
        tr = "Ekranı analiz et",
        ru = "Анализировать экран",
        zh = "分析屏幕",
        it = "Analizza schermo"
    )

    @Test
    fun selectsItalianServiceText() {
        assertEquals("Analizza schermo", resolve("it"))
    }

    @Test
    fun preservesExistingLanguageSelection() {
        assertEquals("Analyze screen", resolve("en"))
        assertEquals("Bildschirm analysieren", resolve("de"))
        assertEquals("Ekranı analiz et", resolve("tr"))
        assertEquals("Анализировать экран", resolve("ru"))
        assertEquals("分析屏幕", resolve("zh-CN"))
    }

    @Test
    fun unknownOrMissingLanguageFallsBackToFrench() {
        assertEquals("Analyser l’écran", resolve("ja"))
        assertEquals("Analyser l’écran", resolve("ko"))
        assertEquals("Analyser l’écran", resolve(null))
    }
}

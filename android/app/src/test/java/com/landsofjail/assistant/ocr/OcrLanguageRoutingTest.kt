package com.landsofjail.assistant.ocr

import org.junit.Assert.assertEquals
import org.junit.Test

class OcrLanguageRoutingTest {
    @Test
    fun chineseRegionalLocaleSelectsChineseRecognizer() {
        assertEquals("ZH", normalizeOcrLanguageCode("zh-CN"))
    }

    @Test
    fun russianLocaleSelectsRussianFallback() {
        assertEquals("RU", normalizeOcrLanguageCode("ru"))
    }

    @Test
    fun otherRegionalLocalesKeepTheirPrimaryLanguage() {
        assertEquals("EN", normalizeOcrLanguageCode("en-GB"))
        assertEquals("DE", normalizeOcrLanguageCode("de-DE"))
        assertEquals("TR", normalizeOcrLanguageCode("tr"))
    }

    @Test
    fun languageCodeIsTrimmedAndCaseNormalized() {
        assertEquals("JA", normalizeOcrLanguageCode("  ja-JP "))
    }
}

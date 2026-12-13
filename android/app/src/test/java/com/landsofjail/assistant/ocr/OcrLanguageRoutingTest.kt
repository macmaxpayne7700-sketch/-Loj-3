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

    @Test
    fun enhancedOcrPassMergesDistinctLinesWithoutRepeatingPrimaryText() {
        assertEquals(
            "POWER 12.5M\\nVIP 4\\nPuissance 12,5M",
            mergeOcrPasses("POWER 12.5M\\nVIP 4", "power 12.5m\\nPuissance 12,5M")
        )
    }
}

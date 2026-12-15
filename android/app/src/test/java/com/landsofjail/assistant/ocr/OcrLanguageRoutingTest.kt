package com.landsofjail.assistant.ocr

import org.junit.Assert.assertEquals
import org.junit.Test
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking

class OcrLanguageRoutingTest {
    @Test
    fun unavailablePrimaryOcrReturnsEmptyTextSoOptionalFallbackCanRun() = runBlocking {
        assertEquals("", runPrimaryOcrPassSafely { throw IllegalStateException("ML Kit unavailable") })
    }

    @Test(expected = CancellationException::class)
    fun primaryOcrCancellationIsNotConvertedIntoAnEmptyResult() {
        runBlocking {
            runPrimaryOcrPassSafely { throw CancellationException("OCR cancelled") }
        }
    }

    @Test(expected = OutOfMemoryError::class)
    fun fatalMemoryErrorsAreNotHiddenByPrimaryOcrFallback() {
        runBlocking {
            runPrimaryOcrPassSafely { throw OutOfMemoryError("memory exhausted") }
        }
    }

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

    @Test
    fun italianJapaneseAndKoreanCodesRemainAvailableToTheirOcrRoutes() {
        assertEquals("IT", normalizeOcrLanguageCode("it-IT"))
        assertEquals("JA", normalizeOcrLanguageCode("ja-JP"))
        assertEquals("KO", normalizeOcrLanguageCode("ko-KR"))
    }

    @Test
    fun unsupportedLanguageCodeIsPreservedForTheLatinFallback() {
        assertEquals("PT", normalizeOcrLanguageCode("pt-BR"))
    }
}

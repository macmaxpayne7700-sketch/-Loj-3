package com.landsofjail.assistant.ocr

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class StructuredOcrResultTest {

    @Test
    fun structuredPassFailureUsesFallbackWithoutLosingCancellationSemantics() = runBlocking {
        val fallback = StructuredOcrPass(
            engine = OcrEngine.ML_KIT,
            pass = OcrPassKind.ENHANCED,
            text = "",
            boxes = emptyList(),
            sourceWidth = 720,
            sourceHeight = 1280
        )

        val recovered = runStructuredOcrPassSafely(fallback) {
            throw IllegalStateException("simulated recognizer failure")
        }
        assertEquals(fallback, recovered)

        val cancellation = CancellationException("cancel structured OCR")
        try {
            runStructuredOcrPassSafely(fallback) {
                throw cancellation
            }
            throw AssertionError("Cancellation must propagate")
        } catch (actual: CancellationException) {
            assertSame(cancellation, actual)
        }
    }

    @Test
    fun structuredResultRetainsEnginePassSourceDimensionsAndBoxGranularity() {
        val word = OcrTextBox("509", 40, 80, 90, 112, OcrTextGranularity.WORD)
        val line = OcrTextBox("Niveau 30", 300, 500, 520, 548, OcrTextGranularity.LINE)
        val block = OcrTextBox("Ressources", 12, 4, 240, 42, OcrTextGranularity.BLOCK)
        val original = StructuredOcrPass(
            engine = OcrEngine.ML_KIT,
            pass = OcrPassKind.ORIGINAL,
            text = "509\nNiveau 30",
            boxes = listOf(word, line),
            sourceWidth = 720,
            sourceHeight = 1280
        )
        val enhanced = StructuredOcrPass(
            engine = OcrEngine.ML_KIT,
            pass = OcrPassKind.ENHANCED,
            text = "Ressources",
            boxes = listOf(block),
            sourceWidth = 720,
            sourceHeight = 1280
        )

        val result = StructuredOcrResult(
            text = "509\nNiveau 30\nRessources",
            boxes = listOf(word, line, block),
            passes = listOf(original, enhanced),
            sourceWidth = 720,
            sourceHeight = 1280
        )

        assertEquals(720, result.sourceWidth)
        assertEquals(1280, result.sourceHeight)
        assertEquals(listOf(OcrPassKind.ORIGINAL, OcrPassKind.ENHANCED), result.passes.map { it.pass })
        assertEquals(listOf(OcrEngine.ML_KIT, OcrEngine.ML_KIT), result.passes.map { it.engine })
        assertEquals(
            listOf(OcrTextGranularity.WORD, OcrTextGranularity.LINE, OcrTextGranularity.BLOCK),
            result.boxes.map { it.granularity }
        )
        assertEquals(720, result.passes[1].sourceWidth)
        assertEquals(1280, result.passes[1].sourceHeight)
    }
}

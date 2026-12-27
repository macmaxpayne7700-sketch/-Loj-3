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
    fun geometryMergeCollapsesShiftedCrossPassBoxesButKeepsRepeatedValuesAtDifferentPositions() {
        val topBar = OcrTextBox("Food 1.2B", 20, 12, 180, 44, OcrTextGranularity.LINE)
        val bagCopy = OcrTextBox("Food 1.2B", 20, 620, 180, 652, OcrTextGranularity.LINE)
        val shiftedTopBar = OcrTextBox("Food 1.2B", 24, 14, 184, 46, OcrTextGranularity.LINE)
        val original = StructuredOcrPass(
            OcrEngine.ML_KIT, OcrPassKind.ORIGINAL, "Food 1.2B\\nFood 1.2B",
            listOf(topBar, bagCopy), 720, 1280
        )
        val enhanced = StructuredOcrPass(
            OcrEngine.ML_KIT, OcrPassKind.ENHANCED, "Food 1.2B",
            listOf(shiftedTopBar), 720, 1280
        )

        val merged = mergeStructuredOcrBoxes(listOf(original, enhanced))

        assertEquals(2, merged.size)
        assertEquals(listOf(12, 620), merged.map { it.top })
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

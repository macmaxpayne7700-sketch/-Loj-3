package com.landsofjail.assistant.ocr

import org.junit.Assert.assertEquals
import org.junit.Test

class OcrTextBoxGranularityTest {
    @Test
    fun legacyBoxesDefaultToWordGranularity() {
        val box = OcrTextBox("123", 1, 2, 30, 40)
        assertEquals(OcrTextGranularity.WORD, box.granularity)
    }

    @Test
    fun tesseractLineBoxesCanBeDeclaredWithoutChangingCoordinates() {
        val box = OcrTextBox("уровень 30", 10, 20, 200, 55, OcrTextGranularity.LINE)
        assertEquals(OcrTextGranularity.LINE, box.granularity)
        assertEquals(10, box.left)
        assertEquals(200, box.right)
    }
}

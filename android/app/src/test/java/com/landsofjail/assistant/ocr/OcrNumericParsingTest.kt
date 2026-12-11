package com.landsofjail.assistant.ocr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OcrNumericParsingTest {
    @Test
    fun parsesRepeatedThousandsSeparators() {
        assertEquals(8_450_120.0, parseCompactOcrNumeric("8,450,120")!!, 0.0)
        assertEquals(8_450_120.0, parseCompactOcrNumeric("8.450.120")!!, 0.0)
    }

    @Test
    fun parsesSpaceGroupedValues() {
        assertEquals(8_450_120.0, parseCompactOcrNumeric("8 450 120")!!, 0.0)
        assertEquals(8_450_120.0, parseCompactOcrNumeric("8\u202f450\u202f120")!!, 0.0)
    }

    @Test
    fun preservesDecimalCompactSuffixes() {
        assertEquals(12_400_000.0, parseCompactOcrNumeric("12,4M")!!, 0.0)
        assertEquals(12_400_000.0, parseCompactOcrNumeric("12.4m")!!, 0.0)
        assertEquals(850_000.0, parseCompactOcrNumeric("850K")!!, 0.0)
    }

    @Test
    fun parsesMixedLocaleSeparators() {
        assertEquals(1_234_567.89, parseCompactOcrNumeric("1,234,567.89")!!, 0.0001)
        assertEquals(1_234_567.89, parseCompactOcrNumeric("1.234.567,89")!!, 0.0001)
    }

    @Test
    fun rejectsMalformedNumericText() {
        assertNull(parseCompactOcrNumeric(""))
        assertNull(parseCompactOcrNumeric("12..4M"))
        assertNull(parseCompactOcrNumeric("abc"))
    }
}

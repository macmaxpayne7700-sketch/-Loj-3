package com.landsofjail.assistant.ocr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OcrNumericParsingTest {
    @Test fun parsesRepeatedThousandsSeparators() {
        assertEquals(8_450_120.0, LandsOfJailOcrParser.parseCompactNumeric("8,450,120")!!, 0.0)
        assertEquals(8_450_120.0, LandsOfJailOcrParser.parseCompactNumeric("8.450.120")!!, 0.0)
    }
    @Test fun parsesSpaceGroupedValues() {
        assertEquals(8_450_120.0, LandsOfJailOcrParser.parseCompactNumeric("8 450 120")!!, 0.0)
        assertEquals(8_450_120.0, LandsOfJailOcrParser.parseCompactNumeric("8\u202f450\u202f120")!!, 0.0)
    }
    @Test fun preservesDecimalCompactSuffixes() {
        assertEquals(12_400_000.0, LandsOfJailOcrParser.parseCompactNumeric("12,4M")!!, 0.0)
        assertEquals(12_400_000.0, LandsOfJailOcrParser.parseCompactNumeric("12.4m")!!, 0.0)
        assertEquals(850_000.0, LandsOfJailOcrParser.parseCompactNumeric("850K")!!, 0.0)
    }
    @Test fun parsesMixedLocaleSeparators() {
        assertEquals(1_234_567.89, LandsOfJailOcrParser.parseCompactNumeric("1,234,567.89")!!, 0.0001)
        assertEquals(1_234_567.89, LandsOfJailOcrParser.parseCompactNumeric("1.234.567,89")!!, 0.0001)
    }
    @Test fun parserKeepsFullGroupedResourceQuantity() {
        val result = LandsOfJailOcrParser.parseLocalOcrText("Food 8,450,120")
        assertEquals(8_450_120.0, result.resources.single().quantiteNumerique!!, 0.0)
    }
    @Test fun groupedResourceKeepsCompactSuffix() {
        val result = LandsOfJailOcrParser.parseLocalOcrText("Food 1,234K")
        assertEquals(1_234_000.0, result.resources.single().quantiteNumerique!!, 0.0)
    }
    @Test fun rejectsMalformedNumericText() {
        assertNull(LandsOfJailOcrParser.parseCompactNumeric(""))
        assertNull(LandsOfJailOcrParser.parseCompactNumeric("12..4M"))
        assertNull(LandsOfJailOcrParser.parseCompactNumeric("abc"))
    }
    @Test fun rejectsValuesThatOverflowToNonFiniteDouble() {
        assertNull(LandsOfJailOcrParser.parseCompactNumeric("9".repeat(400) + "M"))
        assertNull(LandsOfJailOcrParser.parseCompactNumeric("9".repeat(400)))
    }
}

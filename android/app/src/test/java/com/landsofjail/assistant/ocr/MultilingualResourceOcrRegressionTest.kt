package com.landsofjail.assistant.ocr

import org.junit.Assert.assertEquals
import org.junit.Test

class MultilingualResourceOcrRegressionTest {
    @Test
    fun recognizesRussianResourceLabelsWithoutInventingPower() {
        val result = LandsOfJailOcrParser.parseLocalOcrText(
            "Еда: 1200\nДерево: 2300\nСталь: 3400\nБензин: 4500\nАлмазы: 5600\nЗолото: 6700"
        )

        assertEquals(6, result.resources.size)
        assertEquals(
            listOf(1200.0, 2300.0, 3400.0, 4500.0, 5600.0, 6700.0),
            result.resources.map { it.quantiteNumerique }
        )
        assertEquals(null, result.power)
    }

    @Test
    fun recognizesSpanishAndItalianResourceLabels() {
        val result = LandsOfJailOcrParser.parseLocalOcrText(
            "Comida: 100\nMadera: 200\nAcero: 300\nGasolina: 400\nDiamantes: 500\nOro: 600\nCibo: 700\nLegno: 800\nAcciaio: 900\nBenzina: 1000\nDiamanti: 1100"
        )

        assertEquals(6, result.resources.size)
        assertEquals(
            listOf(100.0, 200.0, 300.0, 400.0, 500.0, 600.0),
            result.resources.map { it.quantiteNumerique }
        )
    }

    @Test
    fun keepsExplicitPowerSeparateFromMultilingualResources() {
        val result = LandsOfJailOcrParser.parseLocalOcrText(
            "Мощь: 8.6M\nЕда: 1200\nДерево: 2300"
        )

        assertEquals(8_600_000L, result.power?.puissanceTotaleNumerique)
        assertEquals(2, result.resources.size)
    }
    @Test
    fun recognizesGermanResourceLabels() {
        val result = LandsOfJailOcrParser.parseLocalOcrText(
            "Nahrung: 10\nHolz: 20\nStahl: 30\nBenzin: 40\nDiamanten: 50\nGold: 60"
        )

        assertEquals(6, result.resources.size)
        assertEquals(
            listOf(10.0, 20.0, 30.0, 40.0, 50.0, 60.0),
            result.resources.map { it.quantiteNumerique }
        )
    }


    @Test
    fun recognizesTurkishResourceLabels() {
        val result = LandsOfJailOcrParser.parseLocalOcrText(
            "Yiyecek: 11\nOdun: 22\nÇelik: 33\nBenzin: 44\nElmas: 55\nAltın: 66"
        )

        assertEquals(6, result.resources.size)
        assertEquals(
            listOf(11.0, 22.0, 33.0, 44.0, 55.0, 66.0),
            result.resources.map { it.quantiteNumerique }
        )
        assertEquals(null, result.power)
    }

}

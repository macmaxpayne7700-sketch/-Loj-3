package com.landsofjail.assistant.ocr

import com.landsofjail.assistant.model.ResourceOrigin

import org.junit.Assert.assertEquals
import org.junit.Test

class MultilingualResourceOcrRegressionTest {
    @Test
    fun mergeOcrPassesPreservesRepeatedLinesWithinPassButAvoidsCrossPassDuplicates() {
        val merged = mergeOcrPasses(
            "Inventory\nFood: 1200\nFood: 1200",
            "Inventory\nFood: 1200\nFood: 1200",
            "Inventory\nFood: 1200\nFood: 1200\nFood: 1200"
        )

        assertEquals(
            listOf("Inventory", "Food: 1200", "Food: 1200", "Food: 1200"),
            merged.lines()
        )
    }


    @Test
    fun explicitCaptureOriginIsAttachedToEveryParsedResource() {
        val bag = LandsOfJailOcrParser.parseLocalOcrText(
            "Food: 1200\nWood: 2300",
            resourceOrigin = ResourceOrigin.BAG
        )
        val main = LandsOfJailOcrParser.parseLocalOcrText(
            "Food: 31.8",
            resourceOrigin = ResourceOrigin.MAIN_DISPLAY
        )
        val legacyCall = LandsOfJailOcrParser.parseLocalOcrText("Food: 5")

        assertEquals(2, bag.resources.size)
        assertEquals(setOf(ResourceOrigin.BAG), bag.resources.map { it.origin }.toSet())
        assertEquals(setOf(ResourceOrigin.MAIN_DISPLAY), main.resources.map { it.origin }.toSet())
        assertEquals(ResourceOrigin.UNKNOWN, legacyCall.resources.single().origin)
    }

    @Test
    fun structuredTopBarResourceLinesAreMarkedMainDisplayAndUnknownZonesStayUnknown() {
        val topBar = OcrTextBox("Food: 31.8", 20, 12, 180, 38, OcrTextGranularity.LINE)
        val lower = OcrTextBox("Wood: 2400", 30, 620, 180, 650, OcrTextGranularity.LINE)
        val result = StructuredOcrResult(
            text = "Food: 31.8\nWood: 2400",
            boxes = listOf(topBar, lower),
            passes = emptyList(),
            sourceWidth = 720,
            sourceHeight = 1280
        )

        val parsed = LandsOfJailOcrParser.parseStructuredOcrResult(result)

        assertEquals(ResourceOrigin.MAIN_DISPLAY, parsed.resources.first { it.nom.startsWith("Nourriture") }.origin)
        assertEquals(ResourceOrigin.UNKNOWN, parsed.resources.first { it.nom.startsWith("Bois") }.origin)
    }

    @Test
    fun structuredBagContextMarksResourceValuesAsBagNotMainDisplay() {
        val resource = OcrTextBox("Food: 1200", 40, 400, 180, 430, OcrTextGranularity.LINE)
        val result = StructuredOcrResult(
            text = "Inventory\nFood: 1200",
            boxes = listOf(resource),
            passes = emptyList(),
            sourceWidth = 720,
            sourceHeight = 1280
        )

        val parsed = LandsOfJailOcrParser.parseStructuredOcrResult(result)

        assertEquals(ResourceOrigin.BAG, parsed.resources.single().origin)
    }

    @Test
    fun topResourceBarRemainsMainDisplayWhileBagIsOpen() {
        val top = OcrTextBox("Food: 31.8", 20, 12, 180, 38, OcrTextGranularity.LINE)
        val bag = OcrTextBox("Food: 1200", 40, 400, 180, 430, OcrTextGranularity.LINE)
        val result = StructuredOcrResult(
            text = "Inventory\nFood: 31.8\nFood: 1200",
            boxes = listOf(top, bag),
            passes = emptyList(),
            sourceWidth = 720,
            sourceHeight = 1280
        )

        val parsed = LandsOfJailOcrParser.parseStructuredOcrResult(result)

        assertEquals(
            ResourceOrigin.MAIN_DISPLAY,
            parsed.resources.single { it.quantiteTexte == "31.8" }.origin
        )
        assertEquals(
            ResourceOrigin.BAG,
            parsed.resources.single { it.quantiteTexte == "1200" }.origin
        )
    }

    @Test
    fun identicalResourceLinesAtDifferentPositionsKeepBothOrigins() {
        val top = OcrTextBox("Food: 1200", 20, 12, 180, 38, OcrTextGranularity.LINE)
        val bag = OcrTextBox("Food: 1200", 40, 400, 180, 430, OcrTextGranularity.LINE)
        val result = StructuredOcrResult(
            text = "Inventory\nFood: 1200\nFood: 1200",
            boxes = listOf(top, bag),
            passes = emptyList(),
            sourceWidth = 720,
            sourceHeight = 1280
        )

        val parsed = LandsOfJailOcrParser.parseStructuredOcrResult(result)

        assertEquals(2, parsed.resources.size)
        assertEquals(
            setOf(ResourceOrigin.MAIN_DISPLAY, ResourceOrigin.BAG),
            parsed.resources.map { it.origin }.toSet()
        )
    }

    @Test
    fun chineseBagLabelsRouteResourcesToBagWithoutAsciiWordBoundaries() {
        val resource = OcrTextBox("食物: 1200", 40, 400, 180, 430, OcrTextGranularity.LINE)
        val result = StructuredOcrResult(
            text = "背包\n食物: 1200",
            boxes = listOf(resource),
            passes = emptyList(),
            sourceWidth = 720,
            sourceHeight = 1280
        )

        val parsed = LandsOfJailOcrParser.parseStructuredOcrResult(result)

        assertEquals(ResourceOrigin.BAG, parsed.resources.single().origin)
    }


    @Test
    fun chineseInventoryLabelRoutesResourcesToBag() {
        val resource = OcrTextBox("食物: 1200", 40, 400, 180, 430, OcrTextGranularity.LINE)
        val result = StructuredOcrResult(
            text = "库存\n食物: 1200",
            boxes = listOf(resource),
            passes = emptyList(),
            sourceWidth = 720,
            sourceHeight = 1280
        )

        val parsed = LandsOfJailOcrParser.parseStructuredOcrResult(result)

        assertEquals(ResourceOrigin.BAG, parsed.resources.single().origin)
    }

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

    @Test
    fun recognizesSimplifiedAndTraditionalChineseResourceLabels() {
        val result = LandsOfJailOcrParser.parseLocalOcrText(
            "粮食: 101\n木材: 202\n钢材: 303\n汽油: 404\n钻石: 505\n黄金: 606"
        )

        assertEquals(6, result.resources.size)
        assertEquals(
            listOf(101.0, 202.0, 303.0, 404.0, 505.0, 606.0),
            result.resources.map { it.quantiteNumerique }
        )
        assertEquals(null, result.power)
    }

    @Test
    fun recognizesTraditionalChineseResourceLabels() {
        val result = LandsOfJailOcrParser.parseLocalOcrText(
            "食物: 11\n木材: 22\n鋼材: 33\n汽油: 44\n鑽石: 55\n黃金: 66"
        )

        assertEquals(6, result.resources.size)
        assertEquals(
            listOf(11.0, 22.0, 33.0, 44.0, 55.0, 66.0),
            result.resources.map { it.quantiteNumerique }
        )
    }


    @Test
    fun strayInventoryWordOnPlayerProfileDoesNotMarkResourcesAsBag() {
        val resource = OcrTextBox("Food: 31.8", 40, 400, 180, 430, OcrTextGranularity.LINE)
        val result = StructuredOcrResult(
            text = "Player Profile\nInventory\nFood: 31.8",
            boxes = listOf(resource),
            passes = emptyList(),
            sourceWidth = 720,
            sourceHeight = 1280
        )

        val parsed = LandsOfJailOcrParser.parseStructuredOcrResult(result)

        assertEquals(ResourceOrigin.UNKNOWN, parsed.resources.single().origin)
    }
    @Test
    fun localizedBagHeadingsInItalianTurkishRussianAndChineseKeepResourcesInBag() {
        val headings = listOf("Inventario", "Envanter", "Инвентарь", "物品", "道具")
        headings.forEach { heading ->
            val resource = OcrTextBox("Food: 1200", 40, 400, 180, 430, OcrTextGranularity.LINE)
            val result = StructuredOcrResult(
                text = "$heading\nFood: 1200",
                boxes = listOf(resource),
                passes = emptyList(),
                sourceWidth = 720,
                sourceHeight = 1280
            )

            val parsed = LandsOfJailOcrParser.parseStructuredOcrResult(result)
            assertEquals("Bag heading '$heading'", ResourceOrigin.BAG, parsed.resources.single().origin)
        }
    }

}

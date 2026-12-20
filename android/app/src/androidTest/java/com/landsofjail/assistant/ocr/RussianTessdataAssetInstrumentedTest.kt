package com.landsofjail.assistant.ocr

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RussianTessdataAssetInstrumentedTest {

    @Test
    fun pinnedRussianModelIsPackagedForOfflineOcr() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val modelBytes = context.assets.open("tessdata/rus.traineddata").use { it.readBytes() }
        assertEquals(3_861_738, modelBytes.size)
        assertTrue(modelBytes.isNotEmpty())
    }

    @Test
    fun tesseractRecognizesCyrillicLocallyWithoutNetwork() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val bitmap = Bitmap.createBitmap(1200, 220, Bitmap.Config.ARGB_8888)
        try {
            val canvas = Canvas(bitmap)
            canvas.drawColor(Color.WHITE)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 76f
                typeface = android.graphics.Typeface.create(
                    "sans-serif",
                    android.graphics.Typeface.NORMAL
                )
            }
            canvas.drawText("Герой Альянс Магазин", 24f, 130f, paint)

            val recognized = RussianTesseractOcr.recognize(context, bitmap)
                .joinToString(" ") { it.text }
                .lowercase()
            assertFalse("Tesseract doit retourner du texte cyrillique : $recognized", recognized.isBlank())
            assertTrue(
                "Au moins un libellé russe doit être reconnu : $recognized",
                listOf("герой", "альянс", "магазин").any(recognized::contains)
            )
        } finally {
            bitmap.recycle()
        }
    }

    @Test
    fun detailedRecognitionPipelineIncludesOfflineRussianFallback() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val bitmap = Bitmap.createBitmap(1200, 220, Bitmap.Config.ARGB_8888)
        try {
            val canvas = Canvas(bitmap)
            canvas.drawColor(Color.WHITE)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 76f
                typeface = android.graphics.Typeface.create(
                    "sans-serif",
                    android.graphics.Typeface.NORMAL
                )
            }
            canvas.drawText("Герой Альянс Магазин", 24f, 130f, paint)

            val recognized = LandsOfJailOcrParser.recognizeBitmap(context, bitmap, "ru").lowercase()
            assertTrue(
                "Le pipeline complet doit conserver le fallback russe hors ligne : $recognized",
                listOf("герой", "альянс", "магазин").any(recognized::contains)
            )
        } finally {
            bitmap.recycle()
        }
    }

    @Test
    fun russianResourceLabelsReachTheCurrentSixCategoryParser() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val bitmap = Bitmap.createBitmap(1800, 760, Bitmap.Config.ARGB_8888)
        try {
            val canvas = Canvas(bitmap)
            canvas.drawColor(Color.WHITE)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 66f
                typeface = android.graphics.Typeface.create(
                    "sans-serif",
                    android.graphics.Typeface.NORMAL
                )
            }
            val rows = listOf(
                "Еда: 12500",
                "Дерево: 8200",
                "Сталь: 4100",
                "Бензин: 2300",
                "Алмазы: 750",
                "Золото: 90"
            )
            rows.forEachIndexed { index, row ->
                canvas.drawText(row, 24f, 100f + index * 110f, paint)
            }

            val recognized = RussianTesseractOcr.recognize(context, bitmap)
                .joinToString("\n") { it.text }
            val parsed = LandsOfJailOcrParser.parseLocalOcrText(recognized)
            val values = parsed.resources.associate { it.nom to it.quantiteNumerique }

            assertEquals(6, values.size)
            assertEquals(12500.0, values["Nourriture (Food)"] ?: Double.NaN, 0.1)
            assertEquals(8200.0, values["Bois (Wood)"] ?: Double.NaN, 0.1)
            assertEquals(4100.0, values["Acier (Steel)"] ?: Double.NaN, 0.1)
            assertEquals(2300.0, values["Essence (Gasoline)"] ?: Double.NaN, 0.1)
            assertEquals(750.0, values["Diamants (Gems)"] ?: Double.NaN, 0.1)
            assertEquals(90.0, values["Cash / Or"] ?: Double.NaN, 0.1)
        } finally {
            bitmap.recycle()
        }
    }
}

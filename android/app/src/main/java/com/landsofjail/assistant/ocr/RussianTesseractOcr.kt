package com.landsofjail.assistant.ocr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Rect
import com.googlecode.tesseract.android.TessBaseAPI
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream


/**
 * Russian Cyrillic fallback. The traineddata file is optional at build time:
 * when it is not packaged, this engine returns no boxes and ML Kit remains authoritative.
 *
 * Expected asset: app/src/main/assets/tessdata/rus.traineddata
 */
internal fun rethrowFatalTesseractFailure(error: Throwable) {
    if (error is VirtualMachineError || error is ThreadDeath || error is LinkageError) {
        throw error
    }
}

internal object RussianTesseractOcr {
    private const val DATA_DIR = "tesseract"
    private const val LANGUAGE = "rus"
    private const val MIN_LINE_CONFIDENCE = 35f
    private val lock = Any()
    @Volatile private var api: TessBaseAPI? = null
    @Volatile private var unavailable = false

    suspend fun recognize(context: Context, bitmap: Bitmap): List<OcrTextBox> =
        withContext(Dispatchers.IO) {
            val engine = synchronized(lock) {
                api ?: initialize(context.applicationContext)
            } ?: return@withContext emptyList()

            synchronized(lock) {
                runCatching {
                    try {
                        engine.setPageSegMode(TessBaseAPI.PageSegMode.PSM_AUTO)
                        engine.setImage(bitmap)
                        // Forces recognition before requesting line-level geometry.
                        engine.getUTF8Text()
                        val iterator = engine.resultIterator
                        if (iterator == null) {
                            emptyList()
                        } else {
                            try {
                                val boxes = mutableListOf<OcrTextBox>()
                                iterator.begin()
                                do {
                                    val line = iterator.getUTF8Text(TessBaseAPI.PageIteratorLevel.RIL_TEXTLINE)
                                        ?.trim().orEmpty()
                                    val confidence = iterator.confidence(TessBaseAPI.PageIteratorLevel.RIL_TEXTLINE)
                                    val rect: Rect = iterator.getBoundingRect(TessBaseAPI.PageIteratorLevel.RIL_TEXTLINE)
                                    if (line.isNotEmpty() && confidence >= MIN_LINE_CONFIDENCE &&
                                        rect.width() > 0 && rect.height() > 0
                                    ) {
                                        boxes += OcrTextBox(line, rect.left, rect.top, rect.right, rect.bottom, OcrTextGranularity.LINE)
                                    }
                                } while (iterator.next(TessBaseAPI.PageIteratorLevel.RIL_TEXTLINE))
                                boxes
                            } finally {
                                iterator.delete()
                            }
                        }
                    } finally {
                        // Keep the expensive language model initialized, but release
                        // native page/image buffers after every screenshot.
                        engine.clear()
                    }
                }.getOrElse { error ->
                    rethrowFatalTesseractFailure(error)
                    emptyList()
                }
            }
        }

    private fun initialize(context: Context): TessBaseAPI? {
        if (unavailable) return null
        val root = File(context.filesDir, DATA_DIR)
        val tessdata = File(root, "tessdata")
        val model = File(tessdata, "$LANGUAGE.traineddata")
        if (!model.isFile || model.length() == 0L) {
            // A packaged model is copied once to app-private storage. No external
            // storage permission or network request is needed at runtime.
            val copied = runCatching {
                tessdata.mkdirs()
                context.assets.open("tessdata/$LANGUAGE.traineddata").use { input ->
                    val temporary = File(tessdata, "$LANGUAGE.traineddata.tmp")
                    FileOutputStream(temporary).use { output -> input.copyTo(output) }
                    if (!temporary.renameTo(model)) {
                        temporary.delete()
                        error("Unable to install Russian OCR model")
                    }
                }
                model.isFile && model.length() > 0L
            }.getOrElse { error ->
                rethrowFatalTesseractFailure(error)
                false
            }
            if (!copied) {
                unavailable = true
                return null
            }
        }
        val candidate = runCatching {
            TessBaseAPI().also { instance ->
                if (!instance.init(root.absolutePath, LANGUAGE, TessBaseAPI.OEM_LSTM_ONLY)) {
                    instance.recycle()
                    error("Unable to initialize Russian Tesseract model")
                }
            }
        }.getOrElse { error ->
            rethrowFatalTesseractFailure(error)
            null
        }
        api = candidate
        if (candidate == null) unavailable = true
        return candidate
    }
}

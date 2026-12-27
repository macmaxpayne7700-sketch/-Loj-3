package com.landsofjail.assistant.ocr

/** Granularity of the rectangle returned by an OCR engine. */
enum class OcrTextGranularity {
    WORD,
    LINE,
    BLOCK
}

/** OCR geometry in source-image pixel coordinates. */
data class OcrTextBox(
    val text: String,
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
    val granularity: OcrTextGranularity = OcrTextGranularity.WORD
)

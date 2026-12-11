package com.landsofjail.assistant.ocr

/** Word-level OCR geometry in source-image pixel coordinates. */
data class OcrTextBox(
    val text: String,
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int
)

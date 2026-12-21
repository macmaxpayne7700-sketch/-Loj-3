package com.landsofjail.assistant.ui

import org.junit.Assert.assertFalse
import org.junit.Test
import java.io.File

class CaptureHistoryPrivacyTest {
    @Test
    fun ocrCaptureHistoryIsNotAnAccessibleAppDestination() {
        val roots = generateSequence(File(System.getProperty("user.dir"))) { it.parentFile }
            .take(6)
        val app = roots.map {
            File(it, "android/app/src/main/java/com/landsofjail/assistant/ui/LandsOfJailApp.kt")
        }.firstOrNull { it.isFile }?.readText()
            ?: error("Cannot locate LandsOfJailApp.kt")

        assertFalse("OCR history must not be a navigation destination", app.contains("HISTORIQUE"))
        assertFalse("OCR history screen must not be routed from the app", app.contains("HistoryScreenExtracted"))
    }
}

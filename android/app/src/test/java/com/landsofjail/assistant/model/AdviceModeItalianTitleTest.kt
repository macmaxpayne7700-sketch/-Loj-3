package com.landsofjail.assistant.model

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AdviceModeItalianTitleTest {
    @Test
    fun everyAdviceModeHasAnItalianTitleInsteadOfEnglishFallback() {
        AdviceMode.entries.forEach { mode ->
            val title = mode.titleFor(AppLanguage.IT)
            assertTrue(title.isNotBlank(), "Missing Italian title for $mode")
            assertFalse(title == mode.labelEn, "English fallback still used for $mode")
        }
    }
}

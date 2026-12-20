package com.landsofjail.assistant.data

import com.landsofjail.assistant.model.AppLanguage
import kotlin.test.Test
import kotlin.test.assertTrue

class DirectGuideFallbackWarningTest {
    @Test
    fun warningIsPresentAndLocalizedForEveryActiveLanguage() {
        AppLanguage.entries.forEach { language ->
            val warning = directGuideFallbackWarning(language)
            assertTrue(warning.isNotBlank(), "Missing fallback warning for $language")
            assertTrue(warning.length > 80, "Fallback warning is too short for $language")
        }
    }
}

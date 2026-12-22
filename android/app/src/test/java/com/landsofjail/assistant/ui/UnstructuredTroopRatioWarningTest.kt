package com.landsofjail.assistant.ui

import com.landsofjail.assistant.model.AppLanguage
import kotlin.test.Test
import kotlin.test.assertTrue

class UnstructuredTroopRatioWarningTest {
    @Test
    fun warningIsLocalizedForEveryActiveLanguage() {
        AppLanguage.entries.forEach { language ->
            val warning = unstructuredTroopRatioWarning(language)
            assertTrue(warning.isNotBlank(), "Missing warning for $language")
            assertTrue(warning.length > if (language == AppLanguage.ZH) 10 else 40, "Warning is too short for $language")
        }
    }
}

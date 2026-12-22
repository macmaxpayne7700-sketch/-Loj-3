package com.landsofjail.assistant.data

import com.landsofjail.assistant.model.AppLanguage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DirectGuideFallbackWarningTest {
    @Test
    fun warningIsPresentAndLocalizedForEveryActiveLanguage() {
        AppLanguage.entries.forEach { language ->
            val warning = directGuideFallbackWarning(language)
            assertTrue(warning.isNotBlank(), "Missing fallback warning for $language")
            assertTrue(warning.length > if (language == AppLanguage.ZH) 10 else 80, "Fallback warning is too short for $language")
        }
    }

    @Test
    fun fallbackSynthesisDoesNotPresentTheSelectedRoleAsPersonalized() {
        val synthesis = directGuideFallbackSynthesis("Cage", "General advice.")
        assertEquals("Cage — General advice.", synthesis)
        assertTrue(!synthesis.contains("Rally leader"))
    }
}

package com.landsofjail.assistant.ui

import com.landsofjail.assistant.model.AppLanguage
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthGateTextTest {
    @Test
    fun everySupportedUiLanguageHasAnAccountRequiredMessage() {
        AppLanguage.entries.forEach { language ->
            val message = authGateMessage(language)
            assertTrue("$language must have a non-empty sign-in instruction", message.isNotBlank())
            assertFalse("$language must not advertise guest access", message.contains("guest", ignoreCase = true))
            assertFalse("$language must not advertise a discovery period", message.contains("discovery", ignoreCase = true))
        }
    }

    @Test
    fun frenchGateClearlyRequiresRegistrationOrSignIn() {
        val message = authGateMessage(AppLanguage.FR)
        assertTrue(message.contains("Connecte-toi"))
        assertTrue(message.contains("crée un compte"))
    }
}

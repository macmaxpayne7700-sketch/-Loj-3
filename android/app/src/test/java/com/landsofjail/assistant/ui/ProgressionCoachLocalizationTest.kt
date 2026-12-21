package com.landsofjail.assistant.ui

import com.landsofjail.assistant.model.AppLanguage
import java.text.NumberFormat
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class ProgressionCoachLocalizationTest {
    @Test
    fun progressionNumberFormattingFollowsSelectedAppLanguage() {
        val value = 1_234_567L
        val expected = mapOf(
            AppLanguage.FR to Locale.FRANCE,
            AppLanguage.EN to Locale.US,
            AppLanguage.DE to Locale.GERMANY,
            AppLanguage.TR to Locale.forLanguageTag("tr-TR"),
            AppLanguage.RU to Locale.forLanguageTag("ru-RU"),
            AppLanguage.ZH to Locale.SIMPLIFIED_CHINESE,
            AppLanguage.IT to Locale.ITALY
        )
        expected.forEach { (language, locale) ->
            assertEquals(
                NumberFormat.getIntegerInstance(locale).format(value),
                progressionNumberFormat(language).format(value),
                "Wrong number format for $language"
            )
        }
        assertNotEquals(
            progressionNumberFormat(AppLanguage.EN).format(value),
            progressionNumberFormat(AppLanguage.DE).format(value)
        )
    }

    @Test
    fun progressionLoadFailureIsLocalizedInAllSevenLanguages() {
        val messages = AppLanguage.entries.map(::progressionLoadFailureMessage)
        assertEquals(7, messages.size)
        assertEquals(7, messages.distinct().size)
        assertEquals(
            "Impossibile caricare i dati del Coach. I dati precedenti sono stati conservati.",
            progressionLoadFailureMessage(AppLanguage.IT)
        )
    }

    @Test
    fun prerequisiteVerificationLimitationIsExplicitInAllSevenLanguages() {
        val messages = AppLanguage.entries.map(::progressionPrerequisiteDisclaimer)
        assertEquals(7, messages.size)
        assertEquals(7, messages.distinct().size)
        assertEquals(
            "Ces prérequis sont des indications de référence ; leurs niveaux ne sont pas encore vérifiés automatiquement sur votre profil.",
            progressionPrerequisiteDisclaimer(AppLanguage.FR)
        )
        assertEquals(
            "These prerequisites are reference notes; their levels are not yet checked automatically against your profile.",
            progressionPrerequisiteDisclaimer(AppLanguage.EN)
        )
    }

}

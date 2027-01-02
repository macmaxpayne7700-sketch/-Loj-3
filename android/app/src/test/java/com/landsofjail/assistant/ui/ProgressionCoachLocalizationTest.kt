package com.landsofjail.assistant.ui

import com.landsofjail.assistant.model.AppLanguage
import java.text.NumberFormat
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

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
        assertTrue(progressionPrerequisiteDisclaimer(AppLanguage.FR).contains("profil"))
        assertTrue(progressionPrerequisiteDisclaimer(AppLanguage.EN).contains("profile"))
    }

    @Test
    fun coachPriorityUsesReviewFirstThenGoalsThenCreateGoalInAllLanguages() {
        val reviewMessages = AppLanguage.entries.map { progressionCoachPriorityMessage(it, pendingReviews = 2, objectiveCount = 0) }
        val goalMessages = AppLanguage.entries.map { progressionCoachPriorityMessage(it, pendingReviews = 0, objectiveCount = 3) }
        val emptyMessages = AppLanguage.entries.map { progressionCoachPriorityMessage(it, pendingReviews = 0, objectiveCount = 0) }
        assertEquals(7, reviewMessages.distinct().size)
        assertEquals(7, goalMessages.distinct().size)
        assertEquals(7, emptyMessages.distinct().size)
        assertTrue(progressionCoachPriorityMessage(AppLanguage.FR, 2, 3).contains("Confirmer"))
        assertTrue(progressionCoachPriorityMessage(AppLanguage.FR, 0, 3).contains("objectifs"))
        assertTrue(progressionCoachPriorityMessage(AppLanguage.FR, 0, 0).contains("premier objectif"))
    }

    @Test
    fun goalProgressRequiresConfirmedLevelAndClampsToTarget() {
        assertEquals(null, progressionGoalProgress(null, 10))
        assertEquals(null, progressionGoalProgress(5, 0))
        assertEquals(0.5f, progressionGoalProgress(5, 10)!!, 0.0001f)
        assertEquals(1f, progressionGoalProgress(10, 10)!!, 0.0001f)
        assertEquals(1f, progressionGoalProgress(15, 10)!!, 0.0001f)
        assertEquals(0f, progressionGoalProgress(0, 10)!!, 0.0001f)
    }

}

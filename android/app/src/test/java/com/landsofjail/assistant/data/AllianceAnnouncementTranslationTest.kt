package com.landsofjail.assistant.data

import com.landsofjail.assistant.model.AppLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AllianceAnnouncementTranslationTest {

    @Test
    fun selectsOnlyAConfidentUnambiguousSourceLanguage() {
        assertEquals(
            "ru",
            selectConfidentAnnouncementSourceLanguage(
                listOf("ru" to 0.91f, "en" to 0.08f)
            )
        )
        assertNull(
            selectConfidentAnnouncementSourceLanguage(
                listOf("ru" to 0.58f, "en" to 0.20f)
            )
        )
        assertNull(
            selectConfidentAnnouncementSourceLanguage(
                listOf("ru" to 0.73f, "en" to 0.66f)
            )
        )
    }

    @Test
    fun unsupportedDominantLanguageDoesNotFallBackToAWeakerSupportedGuess() {
        assertNull(
            selectConfidentAnnouncementSourceLanguage(
                listOf("xx" to 0.94f, "en" to 0.76f)
            )
        )
    }

    @Test
    fun regionalAliasesOfTheSameLanguageDoNotCreateFalseAmbiguity() {
        assertEquals(
            "zh",
            selectConfidentAnnouncementSourceLanguage(
                listOf("zh-CN" to 0.82f, "zh" to 0.78f, "en" to 0.12f)
            )
        )
    }

    @Test
    fun normalizesRegionalSourceTagsBeforeTranslation() {
        assertEquals("zh", normalizeAnnouncementSourceLanguage("zh-CN"))
        assertEquals("ja", normalizeAnnouncementSourceLanguage("ja-JP"))
        assertEquals("ko", normalizeAnnouncementSourceLanguage("ko-KR"))
        assertEquals("en", normalizeAnnouncementSourceLanguage(" en-GB "))
    }

    @Test
    fun unsupportedOrUndeterminedSourceLanguageFallsBackToOriginal() {
        assertNull(normalizeAnnouncementSourceLanguage("und"))
        assertNull(normalizeAnnouncementSourceLanguage("xx-YY"))
        assertNull(
            selectConfidentAnnouncementSourceLanguage(
                listOf("und" to 0.99f, "xx" to 0.98f)
            )
        )
    }

    @Test
    fun originalTextRemainsTheDisplayFallbackWhenTranslationIsUnavailable() {
        val result = AllianceAnnouncementTranslation(
            originalTitle = "Alliance meeting",
            originalBody = "Please join us.",
            translatedTitle = null,
            translatedBody = null,
            sourceLanguage = null,
            targetLanguage = AppLanguage.FR.code,
            status = AllianceTranslationStatus.SOURCE_UNDETERMINED
        )

        assertEquals(result.originalTitle, result.displayTitle)
        assertEquals(result.originalBody, result.displayBody)
        assertTrue(!result.hasTranslation)
    }

    @Test
    fun translatedTextDoesNotReplaceTheOriginalSourceFields() {
        val result = AllianceAnnouncementTranslation(
            originalTitle = "Alliance meeting",
            originalBody = "Please join us.",
            translatedTitle = "Réunion de l'alliance",
            translatedBody = "Veuillez nous rejoindre.",
            sourceLanguage = "en",
            targetLanguage = AppLanguage.FR.code,
            status = AllianceTranslationStatus.TRANSLATED
        )

        assertEquals("Alliance meeting", result.originalTitle)
        assertEquals("Please join us.", result.originalBody)
        assertEquals("Réunion de l'alliance", result.displayTitle)
        assertEquals("Veuillez nous rejoindre.", result.displayBody)
        assertTrue(result.hasTranslation)
    }

    @Test
    fun allSevenGlobalAppLanguagesAreAvailableAsTranslationTargets() {
        assertEquals(
            setOf("fr", "en", "de", "tr", "ru", "zh-CN", "it"),
            AppLanguage.entries.map { it.code }.toSet()
        )
    }
}

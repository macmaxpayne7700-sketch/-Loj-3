package com.landsofjail.assistant.data

import com.google.mlkit.nl.translate.TranslateLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OnDeviceIdeaTranslatorTest {
    @Test
    fun mapsTheThreeActiveIdeaLanguagesToMlKit() {
        assertEquals(TranslateLanguage.FRENCH, OnDeviceIdeaTranslator.mlKitLanguage("fr"))
        assertEquals(TranslateLanguage.ITALIAN, OnDeviceIdeaTranslator.mlKitLanguage("it"))
        assertEquals(TranslateLanguage.RUSSIAN, OnDeviceIdeaTranslator.mlKitLanguage("ru"))
    }

    @Test
    fun languageMappingIsCaseInsensitive() {
        assertEquals(TranslateLanguage.FRENCH, OnDeviceIdeaTranslator.mlKitLanguage("FR"))
        assertEquals(TranslateLanguage.ITALIAN, OnDeviceIdeaTranslator.mlKitLanguage("IT"))
        assertEquals(TranslateLanguage.RUSSIAN, OnDeviceIdeaTranslator.mlKitLanguage("RU"))
    }

    @Test
    fun equivalentLanguageTagsAreRecognizedAsTheSameLanguage() {
        assertEquals(true, OnDeviceIdeaTranslator.areSameLanguage("FR", "fr"))
        assertEquals(true, OnDeviceIdeaTranslator.areSameLanguage("zh", "zh-CN"))
        assertEquals(false, OnDeviceIdeaTranslator.areSameLanguage("fr", "it"))
        assertEquals(false, OnDeviceIdeaTranslator.areSameLanguage("xx", "fr"))
    }

    @Test
    fun statusOnlyReviewPreservesTheOriginalReplyLanguage() {
        assertEquals(
            "fr",
            OnDeviceIdeaTranslator.resolveReplyLanguage("Réponse existante", "fr", "Réponse existante", "ru")
        )
    }

    @Test
    fun editedReplyUsesTheDevelopersCurrentAppLanguage() {
        assertEquals(
            "ru",
            OnDeviceIdeaTranslator.resolveReplyLanguage("Existing reply", "fr", "Новый ответ", "ru")
        )
    }

    @Test
    fun emptyUnchangedReplyKeepsItsStoredLanguage() {
        assertEquals("it", OnDeviceIdeaTranslator.resolveReplyLanguage("", "it", "", "ru"))
    }

    @Test
    fun unsupportedLanguageDoesNotSilentlyChooseAnotherLanguage() {
        assertNull(OnDeviceIdeaTranslator.mlKitLanguage("xx"))
    }
}

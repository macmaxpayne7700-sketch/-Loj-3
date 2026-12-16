package com.landsofjail.assistant.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TranslatedIdeaTextTest {
    @Test
    fun acceptsTranslationOnlyForTheExactSourceAndTargetPair() {
        val state = IdeaTranslationState(
            text = "Traduzione precedente",
            failed = false,
            originalText = "Idea A",
            sourceLanguage = "fr",
            targetLanguage = "it"
        )

        assertTrue(isIdeaTranslationStateCurrent(state, "Idea A", "fr", "it"))
    }

    @Test
    fun rejectsPreviousProposalAfterOriginalTextChanges() {
        val state = IdeaTranslationState(
            text = "Traduzione dell'idea A",
            failed = false,
            originalText = "Idea A",
            sourceLanguage = "fr",
            targetLanguage = "it"
        )

        assertFalse(isIdeaTranslationStateCurrent(state, "Idea B", "fr", "it"))
    }

    @Test
    fun rejectsPreviousTranslationAfterLanguagePairChanges() {
        val state = IdeaTranslationState(
            text = "Traduzione italiana",
            failed = false,
            originalText = "Same idea",
            sourceLanguage = "fr",
            targetLanguage = "it"
        )

        assertFalse(isIdeaTranslationStateCurrent(state, "Same idea", "fr", "de"))
        assertFalse(isIdeaTranslationStateCurrent(state, "Same idea", "en", "it"))
    }
}

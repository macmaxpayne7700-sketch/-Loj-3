package com.landsofjail.assistant.ui

import com.landsofjail.assistant.model.AppLanguage
import org.junit.Assert.assertEquals
import org.junit.Test

class HistoryScreenLocalizationTest {
    @Test
    fun emptyHistoryLabelIsAvailableInEverySupportedLanguage() {
        AppLanguage.values().forEach { language ->
            assertEquals(language.name, false, historyEmptyLabel(language).isBlank())
        }
    }

    @Test
    fun uncertainFieldCountIsIncludedAndNeverNegative() {
        AppLanguage.values().forEach { language ->
            val label = historyUncertainFieldsLabel(language, 3)
            assertEquals(language.name, true, label.contains("3"))
            assertEquals(language.name, true, historyUncertainFieldsLabel(language, -2).contains("0"))
        }
    }

    @Test
    fun frenchAndEnglishLabelsRemainDistinct() {
        assertEquals(
            "History is empty. Tap “Analyze screen” to save your first capture.",
            historyEmptyLabel(AppLanguage.EN)
        )
        assertEquals(
            "Historique vide. Appuyez sur « Analyser l’écran » pour enregistrer votre première capture.",
            historyEmptyLabel(AppLanguage.FR)
        )
    }
}

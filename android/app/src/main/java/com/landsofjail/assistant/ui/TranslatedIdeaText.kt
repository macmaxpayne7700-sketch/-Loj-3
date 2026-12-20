package com.landsofjail.assistant.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.CancellationException
import com.landsofjail.assistant.data.OnDeviceIdeaTranslator
import com.landsofjail.assistant.model.AppLanguage

private fun translatedIdeaUiText(
    language: AppLanguage, fr: String, en: String, de: String, tr: String, ru: String, zh: String, it: String, ja: String = en, ko: String = en
): String = when (language) {
    AppLanguage.FR -> fr
    AppLanguage.EN -> en
    AppLanguage.DE -> de
    AppLanguage.TR -> tr
    AppLanguage.RU -> ru
    AppLanguage.ZH -> zh
    AppLanguage.IT -> it
}

internal data class IdeaTranslationState(
    val text: String,
    val failed: Boolean,
    val originalText: String,
    val sourceLanguage: String,
    val targetLanguage: String
)

internal fun isIdeaTranslationStateCurrent(
    state: IdeaTranslationState,
    originalText: String,
    sourceLanguage: String,
    targetLanguage: String
): Boolean =
    state.originalText == originalText &&
        state.sourceLanguage == sourceLanguage &&
        state.targetLanguage == targetLanguage

/**
 * Displays an idea in the recipient's selected app language while retaining
 * a one-tap way to inspect the exact text submitted by its author.
 */
@Composable
internal fun TranslatedIdeaText(
    originalText: String,
    sourceLanguage: String,
    targetLanguage: AppLanguage,
    style: TextStyle,
    modifier: Modifier = Modifier
) {
    val targetCode = targetLanguage.code
    val translation by produceState(
        initialValue = IdeaTranslationState(originalText, false, originalText, sourceLanguage, targetCode),
        originalText,
        sourceLanguage,
        targetCode
    ) {
        // Never keep a previous proposal's translated text while a new
        // source/target pair is being translated.
        value = IdeaTranslationState(originalText, false, originalText, sourceLanguage, targetCode)
        value = if (OnDeviceIdeaTranslator.areSameLanguage(sourceLanguage, targetCode)) {
            IdeaTranslationState(originalText, false, originalText, sourceLanguage, targetCode)
        } else {
            try {
                IdeaTranslationState(
                    OnDeviceIdeaTranslator.translate(originalText, sourceLanguage, targetCode),
                    false,
                    originalText,
                    sourceLanguage,
                    targetCode
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                IdeaTranslationState(originalText, true, originalText, sourceLanguage, targetCode)
            }
        }
    }
    var showOriginal by remember(originalText, sourceLanguage, targetCode) {
        mutableStateOf(false)
    }

    val translationIsCurrent = isIdeaTranslationStateCurrent(
        translation,
        originalText,
        sourceLanguage,
        targetCode
    )

    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = if (showOriginal || !translationIsCurrent) originalText else translation.text,
            style = style
        )
        if (!OnDeviceIdeaTranslator.areSameLanguage(sourceLanguage, targetCode)) {
            TextButton(onClick = { showOriginal = !showOriginal }) {
                Text(
                    if (showOriginal) {
                        translatedIdeaUiText(targetLanguage, "Afficher la traduction", "Show translation", "Übersetzung anzeigen", "Çeviriyi göster", "Показать перевод", "显示译文", "Mostra traduzione")
                    } else {
                        translatedIdeaUiText(targetLanguage, "Voir le texte original", "Show original text", "Originaltext anzeigen", "Orijinal metni göster", "Показать оригинал", "显示原文", "Mostra testo originale")
                    },
                    style = androidx.compose.material3.MaterialTheme.typography.labelSmall
                )
            }
        }
        if (translationIsCurrent && translation.failed) {
            Text(
                text = translatedIdeaUiText(
                    targetLanguage,
                    "Traduction indisponible — texte original affiché",
                    "Translation unavailable — showing original text",
                    "Übersetzung nicht verfügbar — Originaltext wird angezeigt",
                    "Çeviri kullanılamıyor — orijinal metin gösteriliyor",
                    "Перевод недоступен — показан исходный текст",
                    "翻译不可用 — 当前显示原文",
                    "Traduzione non disponibile — viene mostrato il testo originale"
                ),
                style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                color = Color(0xFFFBBF24)
            )
        }
    }
}

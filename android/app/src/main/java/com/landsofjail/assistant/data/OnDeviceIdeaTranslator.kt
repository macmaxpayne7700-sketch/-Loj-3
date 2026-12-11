package com.landsofjail.assistant.data

import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.android.gms.tasks.Task
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Translates idea text locally on the device. Source text is never modified or uploaded.
 * Models are downloaded by ML Kit when first needed and then reused by its local cache.
 */
object OnDeviceIdeaTranslator {

    suspend fun translate(text: String, sourceLanguage: String, targetLanguage: String): String {
        if (text.isBlank()) return text

        val source = mlKitLanguage(sourceLanguage)
            ?: throw IllegalArgumentException("Langue source non prise en charge : $sourceLanguage")
        val target = mlKitLanguage(targetLanguage)
            ?: throw IllegalArgumentException("Langue de destination non prise en charge : $targetLanguage")

        // Compare ML Kit's canonical language IDs, not raw app language tags.
        // This also avoids asking ML Kit to translate a language into itself
        // when equivalent tags use different casing or aliases.
        if (areSameLanguage(sourceLanguage, targetLanguage)) return text

        val translator = Translation.getClient(
            TranslatorOptions.Builder()
                .setSourceLanguage(source)
                .setTargetLanguage(target)
                .build()
        )
        return try {
            translator.downloadModelIfNeeded().awaitUnit()
            translator.translate(text).awaitValue()
        } finally {
            translator.close()
        }
    }

    internal fun resolveReplyLanguage(
        originalReply: String,
        originalLanguage: String,
        editedReply: String,
        selectedLanguage: String
    ): String = if (editedReply == originalReply) originalLanguage else selectedLanguage

    internal fun areSameLanguage(sourceCode: String, targetCode: String): Boolean =
        mlKitLanguage(sourceCode) != null && mlKitLanguage(sourceCode) == mlKitLanguage(targetCode)

    internal fun mlKitLanguage(code: String): String? = when (code.lowercase()) {
        "zh-cn", "zh" -> TranslateLanguage.CHINESE
        "fr" -> TranslateLanguage.FRENCH
        "it" -> TranslateLanguage.ITALIAN
        "ru" -> TranslateLanguage.RUSSIAN
        "en" -> TranslateLanguage.ENGLISH
        "de" -> TranslateLanguage.GERMAN
        "tr" -> TranslateLanguage.TURKISH
        "ja" -> TranslateLanguage.JAPANESE
        "ko" -> TranslateLanguage.KOREAN
        else -> TranslateLanguage.fromLanguageTag(code)
    }
}

private suspend fun Task<Void>.awaitUnit() {
    suspendCancellableCoroutine<Unit> { continuation ->
        addOnSuccessListener {
            if (continuation.isActive) continuation.resume(Unit)
        }
        addOnFailureListener { error ->
            if (continuation.isActive) continuation.resumeWithException(error)
        }
    }
}

private suspend fun Task<String>.awaitValue(): String =
    suspendCancellableCoroutine { continuation ->
        addOnSuccessListener { value ->
            if (continuation.isActive) continuation.resume(value)
        }
        addOnFailureListener { error ->
            if (continuation.isActive) continuation.resumeWithException(error)
        }
    }

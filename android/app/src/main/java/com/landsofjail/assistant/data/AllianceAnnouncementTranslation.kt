package com.landsofjail.assistant.data

import com.google.android.gms.tasks.Task
import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.languageid.LanguageIdentificationOptions
import com.landsofjail.assistant.model.AppLanguage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import java.security.MessageDigest
import java.util.LinkedHashMap
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

internal enum class AllianceTranslationStatus {
    TRANSLATED,
    SAME_LANGUAGE,
    SOURCE_UNDETERMINED,
    FAILED
}

/**
 * Original text is immutable. A translation is an optional local presentation
 * value and is never written back to the Supabase announcement or inbox row.
 */
internal data class AllianceAnnouncementTranslation(
    val originalTitle: String,
    val originalBody: String,
    val translatedTitle: String?,
    val translatedBody: String?,
    val sourceLanguage: String?,
    val targetLanguage: String,
    val status: AllianceTranslationStatus
) {
    val displayTitle: String get() = translatedTitle ?: originalTitle
    val displayBody: String get() = translatedBody ?: originalBody
    val hasTranslation: Boolean get() = status == AllianceTranslationStatus.TRANSLATED
}

internal fun normalizeAnnouncementSourceLanguage(rawTag: String): String? {
    val normalized = rawTag.trim()
        .replace('_', '-')
        .substringBefore('-')
        .lowercase(Locale.ROOT)
    if (normalized.isBlank()) return null
    return normalized.takeIf { OnDeviceIdeaTranslator.mlKitLanguage(it) != null }
}

/**
 * Refuse weak or ambiguous language guesses. A false positive would translate
 * an announcement into nonsense, so the caller falls back to the untouched source.
 */
internal fun selectConfidentAnnouncementSourceLanguage(
    candidates: List<Pair<String, Float>>,
    minimumConfidence: Float = 0.65f,
    minimumMargin: Float = 0.15f
): String? {
    require(minimumConfidence in 0f..1f)
    require(minimumMargin in 0f..1f)
    // Rank every syntactically valid language before checking translator support.
    // Never discard an unsupported top candidate and silently translate using a weaker one.
    val rankedByTag = candidates.mapNotNull { (tag, confidence) ->
        if (!confidence.isFinite() || confidence !in 0f..1f) return@mapNotNull null
        val normalizedTag = tag.trim()
            .replace('_', '-')
            .substringBefore('-')
            .lowercase(Locale.ROOT)
            .takeIf { it.isNotBlank() }
            ?: return@mapNotNull null
        normalizedTag to confidence
    }.groupBy({ it.first }, { it.second })
        .map { (tag, scores) -> tag to scores.maxOrNull()!! }
        .sortedByDescending { it.second }

    val best = rankedByTag.firstOrNull() ?: return null
    if (best.second < minimumConfidence) return null
    val secondConfidence = rankedByTag.getOrNull(1)?.second
    if (secondConfidence != null && best.second - secondConfidence < minimumMargin) return null
    // An unsupported dominant language means fallback to the original, not to
    // a lower-confidence supported language.
    return normalizeAnnouncementSourceLanguage(best.first)
}

internal object AllianceAnnouncementTranslationService {
    private const val MIN_DETECTION_TEXT_LENGTH = 12
    private const val MAX_CACHE_ENTRIES = 128

    private val cache = object : LinkedHashMap<String, AllianceAnnouncementTranslation>(32, 0.75f, true) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<String, AllianceAnnouncementTranslation>?
        ): Boolean = size > MAX_CACHE_ENTRIES
    }

    /**
     * Detects the source language on-device, then translates title/body to the
     * active profile language. Failures return the original unchanged.
     */
    suspend fun translate(
        title: String,
        body: String,
        targetLanguage: AppLanguage
    ): AllianceAnnouncementTranslation {
        val cacheKey = cacheKey(title, body, targetLanguage.code)
        synchronized(cache) { cache[cacheKey]?.let { return it } }

        val combinedText = listOf(title, body).filter { it.isNotBlank() }.joinToString("\n")
        val result = try {
            if (combinedText.length < MIN_DETECTION_TEXT_LENGTH) {
                originalOnly(title, body, targetLanguage, null, AllianceTranslationStatus.SOURCE_UNDETERMINED)
            } else {
                val sourceLanguage = detectSourceLanguage(combinedText)
                when {
                    sourceLanguage == null ->
                        originalOnly(title, body, targetLanguage, null, AllianceTranslationStatus.SOURCE_UNDETERMINED)
                    OnDeviceIdeaTranslator.areSameLanguage(sourceLanguage, targetLanguage.code) ->
                        originalOnly(title, body, targetLanguage, sourceLanguage, AllianceTranslationStatus.SAME_LANGUAGE)
                    else -> {
                        val translatedTitle = if (title.isBlank()) "" else
                            OnDeviceIdeaTranslator.translate(title, sourceLanguage, targetLanguage.code)
                        val translatedBody = if (body.isBlank()) "" else
                            OnDeviceIdeaTranslator.translate(body, sourceLanguage, targetLanguage.code)
                        AllianceAnnouncementTranslation(
                            originalTitle = title,
                            originalBody = body,
                            translatedTitle = translatedTitle,
                            translatedBody = translatedBody,
                            sourceLanguage = sourceLanguage,
                            targetLanguage = targetLanguage.code,
                            status = AllianceTranslationStatus.TRANSLATED
                        )
                    }
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            originalOnly(title, body, targetLanguage, null, AllianceTranslationStatus.FAILED)
        }

        if (result.status != AllianceTranslationStatus.FAILED) {
            synchronized(cache) { cache[cacheKey] = result }
        }
        return result
    }

    private suspend fun detectSourceLanguage(text: String): String? {
        val identifier = LanguageIdentification.getClient(
            LanguageIdentificationOptions.Builder()
                .setConfidenceThreshold(0.01f)
                .build()
        )
        return try {
            val candidates = identifier.identifyPossibleLanguages(text).awaitValue()
            selectConfidentAnnouncementSourceLanguage(
                candidates.map { it.languageTag to it.confidence }
            )
        } finally {
            identifier.close()
        }
    }

    private fun originalOnly(
        title: String,
        body: String,
        targetLanguage: AppLanguage,
        sourceLanguage: String?,
        status: AllianceTranslationStatus
    ) = AllianceAnnouncementTranslation(
        originalTitle = title,
        originalBody = body,
        translatedTitle = null,
        translatedBody = null,
        sourceLanguage = sourceLanguage,
        targetLanguage = targetLanguage.code,
        status = status
    )

    private fun cacheKey(title: String, body: String, targetLanguage: String): String {
        val bytes = "$targetLanguage\u0000$title\u0000$body".toByteArray(Charsets.UTF_8)
        return MessageDigest.getInstance("SHA-256")
            .digest(bytes)
            .joinToString("") { byte -> "%02x".format(byte) }
    }
}

private suspend fun <T> Task<T>.awaitValue(): T =
    suspendCancellableCoroutine { continuation ->
        addOnSuccessListener { value ->
            if (continuation.isActive) continuation.resume(value)
        }
        addOnFailureListener { failure ->
            if (continuation.isActive) continuation.resumeWithException(failure)
        }
    }

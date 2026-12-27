package com.landsofjail.assistant.ui

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import org.json.JSONArray
import java.io.File
import java.time.Instant
import java.time.format.DateTimeParseException

private const val ANALYSIS_IMAGE_RETENTION_MILLIS = 48L * 60L * 60L * 1000L

/** Accept only exact, non-negative integer timestamps from JSON values. */
internal fun parseSourceCaptureTimestamp(value: Any?): Long? = when (value) {
    is Byte -> value.toLong().takeIf { it >= 0L }
    is Short -> value.toLong().takeIf { it >= 0L }
    is Int -> value.toLong().takeIf { it >= 0L }
    is Long -> value.takeIf { it >= 0L }
    is java.math.BigInteger -> runCatching { value.longValueExact() }.getOrNull()?.takeIf { it >= 0L }
    is java.math.BigDecimal -> runCatching { value.longValueExact() }.getOrNull()?.takeIf { it >= 0L }
    is Double -> value.takeIf {
        it.isFinite() && it >= 0.0 && it < 9.223372036854776E18 && it % 1.0 == 0.0
    }?.toLong()
    is Float -> value.takeIf {
        it.isFinite() && it >= 0f && it < 9.223372E18f && it % 1f == 0f
    }?.toLong()
    else -> null
}

internal fun rethrowFatalCaptureCleanupFailure(error: Throwable) {
    if (error is VirtualMachineError || error is ThreadDeath || error is LinkageError) throw error
}

/**
 * Returns every existing local analysis image under the staging directory.
 * A malformed profile snapshot aborts cleanup rather than risking deletion.
 */
internal fun collectPersistedAnalysisImagePaths(
    rawProfiles: Any?,
    canonicalDirectory: File
): Set<String>? {
    if (rawProfiles == null) return emptySet()
    if (rawProfiles !is String) return null
    val profiles = try {
        JSONArray(rawProfiles)
    } catch (_: Exception) {
        return null
    }
    val referenced = linkedSetOf<String>()
    for (profileIndex in 0 until profiles.length()) {
        val profile = profiles.optJSONObject(profileIndex) ?: return null
        if (!profile.has("analyses")) continue
        val analyses = profile.opt("analyses") as? JSONArray ?: return null
        for (analysisIndex in 0 until analyses.length()) {
            val analysis = analyses.optJSONObject(analysisIndex) ?: return null
            if (!analysis.has("imageUriString")) continue
            val uriText = analysis.opt("imageUriString") as? String ?: return null
            if (uriText.isBlank()) continue
            val uri = try {
                Uri.parse(uriText)
            } catch (_: Exception) {
                return null
            }
            if (uri.scheme != "file") continue
            if (!uri.isHierarchical || uri.authority != null ||
                uri.query != null || uri.fragment != null ||
                uriText.any { it.isISOControl() } ||
                uri.path.isNullOrBlank() || !uri.path!!.startsWith("/")
            ) return null
            val file = try {
                File(uri.path!!).canonicalFile
            } catch (_: Exception) {
                return null
            }
            if (file.parentFile == canonicalDirectory && file.isFile) {
                referenced += file.path
            }
        }
    }
    return referenced
}

/**
 * Collects queued staged-image references only when every URI is a plain,
 * absolute local file URI inside the private staging directory.
 * A single ambiguous row aborts cleanup for the whole queue.
 */
internal fun collectQueuedAnalysisImagePaths(
    rawQueue: Any?,
    canonicalDirectory: File
): Set<String>? {
    if (rawQueue !is String) return null
    val entries = try {
        JSONArray(rawQueue)
    } catch (_: Exception) {
        return null
    }
    val referenced = linkedSetOf<String>()
    for (index in 0 until entries.length()) {
        val item = entries.optJSONObject(index) ?: return null
        val uriText = item.opt("uri") as? String ?: return null
        if (!com.landsofjail.assistant.capture.CaptureInboxValueParser.isValidFileUri(uriText)) {
            return null
        }
        val status = when (val rawStatus = item.opt("status")) {
            null, org.json.JSONObject.NULL -> "waiting" // Legacy rows are conservatively active.
            is String -> rawStatus
            else -> return null
        }
        if (status !in setOf("waiting", "analyzing", "done", "skipped", "error")) return null
        val file = try {
            File(Uri.parse(uriText).path!!).canonicalFile
        } catch (_: Exception) {
            return null
        }
        if (file.parentFile != canonicalDirectory) return null
        // Terminal rows must not pin image files forever. They are pruned from
        // persisted queues by purgeExpiredAnalysisImages before files are deleted.
        if (status == "done" || status == "skipped") continue
        if (!file.isFile) return null
        referenced += file.path
    }
    return referenced
}

/**
 * Removes only old UUID-named files staged by copyScreenshotToPrivateStorage.
 *
 * A cleanup pass is deliberately all-or-nothing: if any persisted queue is malformed,
 * quarantined, or points outside the private staging directory, no file is deleted.
 * The age threshold also protects files from an in-flight staging operation.
 */
internal object OrphanedAnalysisCaptureCleanup {
    private const val DIRECTORY = "analysis-captures"
    private const val DEFAULT_MAX_AGE_MILLIS = 48L * 60L * 60L * 1000L
    private val ownedFileName = Regex(
        "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\.(jpg|jpeg|png|webp|heic|heif|gif|bmp|avif|img)"
    )

    fun deleteAbandoned(
        context: Context,
        preferences: SharedPreferences,
        profilePreferences: SharedPreferences,
        nowMillis: Long = System.currentTimeMillis(),
        maxAgeMillis: Long = DEFAULT_MAX_AGE_MILLIS
    ): Int {
        require(maxAgeMillis > 0L)
        val all = preferences.all
        if (all.keys.any { it.startsWith("queue_corrupt_backup_") }) return 0

        val directory = File(context.filesDir, DIRECTORY)
        if (!directory.isDirectory) return 0
        val canonicalDirectory = runCatching { directory.canonicalFile }.getOrElse { error ->
            rethrowFatalCaptureCleanupFailure(error)
            return 0
        }
        val referencedPaths = mutableSetOf<String>()
        val profileSnapshot = profilePreferences.all["player_profiles_v1"]
        val profileReferences = collectPersistedAnalysisImagePaths(profileSnapshot, canonicalDirectory)
            ?: return 0
        referencedPaths += profileReferences

        all.keys.filter { it.startsWith("queue_") && !it.startsWith("queue_corrupt_backup_") }
            .forEach { key ->
                val queueReferences = collectQueuedAnalysisImagePaths(all[key], canonicalDirectory) ?: return 0
                referencedPaths += queueReferences
            }

        return deleteUnreferenced(
            directory = canonicalDirectory,
            referencedPaths = referencedPaths,
            nowMillis = nowMillis,
            maxAgeMillis = maxAgeMillis
        )
    }

    /**
     * Clears only the stored image pointer for completed analyses older than 48 h.
     * OCR fields remain untouched. Queue references and malformed snapshots abort
     * the pass; profile JSON is committed before owned image files are deleted.
     */
    fun purgeExpiredAnalysisImages(
        context: Context,
        queuePreferences: SharedPreferences,
        profilePreferences: SharedPreferences,
        nowMillis: Long = System.currentTimeMillis(),
        maxAgeMillis: Long = ANALYSIS_IMAGE_RETENTION_MILLIS
    ): Int {
        require(maxAgeMillis > 0L)
        val queueSnapshot = queuePreferences.all
        if (queueSnapshot.keys.any { it.startsWith("queue_corrupt_backup_") }) return 0
        val directory = File(context.filesDir, DIRECTORY)
        if (!directory.isDirectory) return 0
        val canonicalDirectory = runCatching { directory.canonicalFile }.getOrElse { error ->
            rethrowFatalCaptureCleanupFailure(error); return 0
        }
        val cutoff = if (nowMillis < Long.MIN_VALUE + maxAgeMillis) Long.MIN_VALUE else nowMillis - maxAgeMillis
        if (cutoff == Long.MIN_VALUE) return 0
        val queued = linkedSetOf<String>()
        val queueEdits = linkedMapOf<String, String>()
        queueSnapshot.keys.filter { it.startsWith("queue_") && !it.startsWith("queue_corrupt_backup_") }
            .forEach { key ->
                val rawQueue = queueSnapshot[key] as? String ?: return 0
                val entries = runCatching { JSONArray(rawQueue) }.getOrElse { return 0 }
                val retained = JSONArray()
                var queueChanged = false
                for (index in 0 until entries.length()) {
                    val item = entries.optJSONObject(index) ?: return 0
                    val uriText = item.opt("uri") as? String ?: return 0
                    if (!com.landsofjail.assistant.capture.CaptureInboxValueParser.isValidFileUri(uriText)) return 0
                    val status = when (val rawStatus = item.opt("status")) {
                        null, org.json.JSONObject.NULL -> "waiting"
                        is String -> rawStatus
                        else -> return 0
                    }
                    if (status !in setOf("waiting", "analyzing", "done", "skipped", "error")) return 0
                    val file = runCatching { File(Uri.parse(uriText).path!!).canonicalFile }.getOrElse { return 0 }
                    if (file.parentFile != canonicalDirectory) return 0
                    val terminal = status == "done" || status == "skipped"
                    val modifiedAt = if (file.isFile) file.lastModified() else 0L
                    val expiredTerminal = terminal && (
                        !file.isFile || (modifiedAt > 0L && modifiedAt < cutoff)
                    )
                    if (expiredTerminal) {
                        queueChanged = true
                    } else {
                        retained.put(item)
                        if (!terminal) {
                            if (!file.isFile) return 0
                            queued += file.path
                        }
                    }
                }
                if (queueChanged) queueEdits[key] = retained.toString()
            }
        val raw = profilePreferences.all["player_profiles_v1"] as? String ?: return 0
        val profiles = runCatching { JSONArray(raw) }.getOrElse { return 0 }
        val filesToDelete = linkedSetOf<File>()
        val retainedPaths = linkedSetOf<String>()
        var changed = false
        for (profileIndex in 0 until profiles.length()) {
            val profile = profiles.optJSONObject(profileIndex) ?: return 0
            val analyses = profile.opt("analyses") as? JSONArray ?: if (profile.has("analyses")) return 0 else continue
            for (analysisIndex in 0 until analyses.length()) {
                val analysis = analyses.optJSONObject(analysisIndex) ?: return 0
                val uriText = analysis.opt("imageUriString") as? String ?: if (analysis.has("imageUriString")) return 0 else continue
                if (uriText.isBlank()) continue
                val uri = Uri.parse(uriText)
                if (uri.scheme != "file" || !uri.isHierarchical || !uri.authority.isNullOrEmpty() ||
                    uri.query != null || uri.fragment != null || uri.path.isNullOrBlank() ||
                    uriText.any { it.isISOControl() }) continue
                val file = runCatching { File(uri.path!!).canonicalFile }.getOrElse { return 0 }
                if (file.parentFile != canonicalDirectory || !file.isFile ||
                    !ownedFileName.matches(file.name)) continue
                val capturedAt = parseSourceCaptureTimestamp(analysis.opt("sourceCapturedAtEpochMillis"))
                // Legacy/malformed/future timestamps are retained: never infer capture age
                // from the later OCR analysis time.
                if (capturedAt == null || capturedAt > nowMillis ||
                    capturedAt >= cutoff || file.path in queued
                ) {
                    retainedPaths += file.path
                    continue
                }
                analysis.put("imageUriString", "")
                filesToDelete += file
                changed = true
            }
        }
        if (!changed && queueEdits.isEmpty()) return 0
        // Remove expired terminal queue rows before clearing profile pointers or
        // deleting files. If the following profile commit fails, profile references
        // still protect the files and a later worker pass can retry safely.
        if (queueEdits.isNotEmpty()) {
            val queueEditor = queuePreferences.edit()
            queueEdits.forEach { (key, value) -> queueEditor.putString(key, value) }
            if (!queueEditor.commit()) return 0
        }
        if (!changed) return 0
        val committed = profilePreferences.edit().putString("player_profiles_v1", profiles.toString()).commit()
        if (!committed) return 0
        return filesToDelete.filterNot { it.path in retainedPaths }.count { file ->
            runCatching { file.delete() }.getOrElse { error ->
                rethrowFatalCaptureCleanupFailure(error); false
            }
        }
    }

    internal fun deleteUnreferenced(
        directory: File,
        referencedPaths: Set<String>,
        nowMillis: Long,
        maxAgeMillis: Long = DEFAULT_MAX_AGE_MILLIS
    ): Int {
        require(maxAgeMillis > 0L)
        val canonicalDirectory = runCatching { directory.canonicalFile }.getOrElse { error ->
            rethrowFatalCaptureCleanupFailure(error)
            return 0
        }
        // Saturate on underflow: an invalid/extreme clock must never turn
        // recent staged images into eligible cleanup candidates.
        val cutoff = if (nowMillis < Long.MIN_VALUE + maxAgeMillis) {
            Long.MIN_VALUE
        } else {
            nowMillis - maxAgeMillis
        }
        if (cutoff == Long.MIN_VALUE) return 0
        return directory.listFiles()
            ?.asSequence()
            ?.filter { file ->
                if (!file.isFile || !ownedFileName.matches(file.name)) return@filter false
                val canonical = runCatching { file.canonicalFile }.getOrElse { error ->
                    rethrowFatalCaptureCleanupFailure(error)
                    return@filter false
                }
                val modifiedAt = file.lastModified()
                canonical.parentFile == canonicalDirectory &&
                    canonical.path !in referencedPaths &&
                    modifiedAt > 0L && modifiedAt < cutoff
            }
            ?.count { file -> runCatching { file.delete() }.getOrElse { error ->
                rethrowFatalCaptureCleanupFailure(error)
                false
            } }
            ?: 0
    }
}

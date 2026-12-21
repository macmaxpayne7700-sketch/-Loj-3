package com.landsofjail.assistant.ui

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import com.landsofjail.assistant.capture.CaptureInboxValueParser
import java.io.File

/**
 * Reclaims finalized MediaProjection JPEGs left behind if the process died after
 * the atomic file rename but before the durable pending-capture inbox was committed.
 */
internal object OrphanedCaptureSourceCleanup {
    private const val DIRECTORY = "captures"
    private const val DEFAULT_MAX_AGE_MILLIS = 48L * 60L * 60L * 1000L
    private val ownedFileName = Regex("capture_[0-9]+_[0-9]+\\.jpg")

    fun deleteAbandoned(
        context: Context,
        preferences: SharedPreferences,
        nowMillis: Long = System.currentTimeMillis(),
        maxAgeMillis: Long = DEFAULT_MAX_AGE_MILLIS
    ): Int {
        require(maxAgeMillis > 0L)
        val all = preferences.all
        if (all.keys.any { it.startsWith("pending_screen_captures_corrupt_backup_") }) return 0

        val directory = File(context.filesDir, DIRECTORY)
        if (!directory.isDirectory) return 0
        val canonicalDirectory = runCatching { directory.canonicalFile }.getOrElse { error ->
            rethrowFatalCaptureCleanupFailure(error)
            return 0
        }
        val referencedPaths = mutableSetOf<String>()
        val pendingKeys = all.keys.filter {
            it.startsWith("pending_screen_captures_") ||
                it.startsWith("pending_screen_capture_")
        }

        for (key in pendingKeys) {
            val parsed = CaptureInboxValueParser.parse(all[key])
            if (parsed.isCorrupt) return 0
            for (uriText in parsed.uris) {
                val file = runCatching {
                    if (!CaptureInboxValueParser.isValidFileUri(uriText)) return 0
                    val uri = Uri.parse(uriText)
                    File(uri.path!!).canonicalFile
                }.getOrElse { error ->
                    rethrowFatalCaptureCleanupFailure(error)
                    return 0
                }
                if (file.parentFile != canonicalDirectory || !file.isFile) return 0
                referencedPaths += file.path
            }
        }

        return deleteUnreferenced(
            directory = canonicalDirectory,
            referencedPaths = referencedPaths,
            nowMillis = nowMillis,
            maxAgeMillis = maxAgeMillis
        )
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
        // Saturate on underflow: an invalid/extreme clock must never make
        // otherwise recent files appear old enough to delete.
        val cutoff = if (nowMillis < Long.MIN_VALUE + maxAgeMillis) {
            Long.MIN_VALUE
        } else {
            nowMillis - maxAgeMillis
        }
        return directory.listFiles()
            ?.asSequence()
            ?.filter { file ->
                if (!file.isFile || !ownedFileName.matches(file.name)) return@filter false
                val canonical = runCatching { file.canonicalFile }.getOrElse { error ->
                    rethrowFatalCaptureCleanupFailure(error)
                    return@filter false
                }
                canonical.parentFile == canonicalDirectory &&
                    canonical.path !in referencedPaths &&
                    file.lastModified().let { modifiedAt -> modifiedAt > 0L && modifiedAt < cutoff }
            }
            ?.count { file -> runCatching { file.delete() }.getOrElse { error ->
                rethrowFatalCaptureCleanupFailure(error)
                false
            } }
            ?: 0
    }
}

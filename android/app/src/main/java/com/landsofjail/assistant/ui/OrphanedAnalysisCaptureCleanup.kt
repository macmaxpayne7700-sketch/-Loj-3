package com.landsofjail.assistant.ui

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import org.json.JSONArray
import java.io.File

/**
 * Removes only old UUID-named files staged by copyScreenshotToPrivateStorage.
 *
 * A cleanup pass is deliberately all-or-nothing: if any persisted queue is malformed,
 * quarantined, or points outside the private staging directory, no file is deleted.
 * The age threshold also protects files from an in-flight staging operation.
 */
internal object OrphanedAnalysisCaptureCleanup {
    private const val DIRECTORY = "analysis-captures"
    private const val DEFAULT_MAX_AGE_MILLIS = 24L * 60L * 60L * 1000L
    private val ownedFileName = Regex(
        "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\.(jpg|jpeg|png|webp|heic|heif|gif|bmp|avif|img)"
    )

    fun deleteAbandoned(
        context: Context,
        preferences: SharedPreferences,
        nowMillis: Long = System.currentTimeMillis(),
        maxAgeMillis: Long = DEFAULT_MAX_AGE_MILLIS
    ): Int {
        require(maxAgeMillis > 0L)
        val all = preferences.all
        if (all.keys.any { it.startsWith("queue_corrupt_backup_") }) return 0

        val directory = File(context.filesDir, DIRECTORY)
        if (!directory.isDirectory) return 0
        val canonicalDirectory = runCatching { directory.canonicalFile }.getOrNull() ?: return 0
        val referencedPaths = mutableSetOf<String>()

        all.keys.filter { it.startsWith("queue_") && !it.startsWith("queue_corrupt_backup_") }
            .forEach { key ->
                val raw = all[key] as? String ?: return 0
                val entries = runCatching { JSONArray(raw) }.getOrNull() ?: return 0
                for (index in 0 until entries.length()) {
                    val item = entries.optJSONObject(index) ?: return 0
                    val uriText = item.optString("uri").takeIf { it.isNotBlank() } ?: return 0
                    val file = runCatching {
                        val uri = Uri.parse(uriText)
                        if (uri.scheme != "file" || uri.path.isNullOrBlank()) return 0
                        File(uri.path!!).canonicalFile
                    }.getOrNull() ?: return 0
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
        val canonicalDirectory = runCatching { directory.canonicalFile }.getOrNull() ?: return 0
        val cutoff = nowMillis - maxAgeMillis
        return directory.listFiles()
            ?.asSequence()
            ?.filter { file ->
                if (!file.isFile || !ownedFileName.matches(file.name)) return@filter false
                val canonical = runCatching { file.canonicalFile }.getOrNull() ?: return@filter false
                canonical.parentFile == canonicalDirectory &&
                    canonical.path !in referencedPaths &&
                    file.lastModified() in 1L until cutoff
            }
            ?.count { file -> runCatching { file.delete() }.getOrDefault(false) }
            ?: 0
    }
}

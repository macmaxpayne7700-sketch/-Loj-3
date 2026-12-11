package com.landsofjail.assistant.capture

import java.io.File

/**
 * Removes only stale temporary capture writes. Finalized JPEGs are intentionally
 * excluded because the durable per-profile inbox may still reference them.
 */
internal object CaptureTempFileCleanup {
    private const val DEFAULT_MAX_AGE_MILLIS = 24L * 60L * 60L * 1000L

    fun deleteAbandoned(
        directory: File,
        nowMillis: Long = System.currentTimeMillis(),
        maxAgeMillis: Long = DEFAULT_MAX_AGE_MILLIS
    ): Int {
        require(maxAgeMillis > 0L)
        val canonicalDirectory = runCatching { directory.canonicalFile }.getOrNull() ?: return 0
        val cutoff = nowMillis - maxAgeMillis
        return directory.listFiles()
            ?.asSequence()
            ?.filter { file ->
                file.isFile &&
                    file.name.startsWith("capture_") &&
                    file.extension == "tmp" &&
                    file.lastModified() in 1L until cutoff &&
                    runCatching { file.canonicalFile.parentFile == canonicalDirectory }.getOrDefault(false)
            }
            ?.count { file -> runCatching { file.delete() }.getOrDefault(false) }
            ?: 0
    }
}

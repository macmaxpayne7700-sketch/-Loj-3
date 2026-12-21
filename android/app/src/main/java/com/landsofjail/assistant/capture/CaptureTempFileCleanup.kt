package com.landsofjail.assistant.capture

import java.io.File

/**
 * Removes only stale temporary capture writes. Finalized JPEGs are intentionally
 * excluded because the durable per-profile inbox may still reference them.
 */
internal fun rethrowFatalCaptureTempCleanupFailure(error: Throwable) {
    if (error is VirtualMachineError || error is ThreadDeath || error is LinkageError) throw error
}

internal object CaptureTempFileCleanup {
    private const val DEFAULT_MAX_AGE_MILLIS = 48L * 60L * 60L * 1000L

    fun deleteAbandoned(
        directory: File,
        nowMillis: Long = System.currentTimeMillis(),
        maxAgeMillis: Long = DEFAULT_MAX_AGE_MILLIS
    ): Int {
        require(maxAgeMillis > 0L)
        val canonicalDirectory = runCatching { directory.canonicalFile }.getOrElse { error ->
            rethrowFatalCaptureTempCleanupFailure(error)
            return 0
        }
        // Saturate instead of overflowing when callers provide an extreme clock value.
        val cutoff = if (nowMillis < Long.MIN_VALUE + maxAgeMillis) {
            Long.MIN_VALUE
        } else {
            nowMillis - maxAgeMillis
        }
        return directory.listFiles()
            ?.asSequence()
            ?.filter { file ->
                file.isFile &&
                    file.name.startsWith("capture_") &&
                    file.extension == "tmp" &&
                    file.lastModified().let { modifiedAt -> modifiedAt > 0L && modifiedAt < cutoff } &&
                    runCatching { file.canonicalFile.parentFile == canonicalDirectory }.getOrElse { error ->
                        rethrowFatalCaptureTempCleanupFailure(error)
                        false
                    }
            }
            ?.count { file -> runCatching { file.delete() }.getOrElse { error ->
                rethrowFatalCaptureTempCleanupFailure(error)
                false
            } }
            ?: 0
    }
}

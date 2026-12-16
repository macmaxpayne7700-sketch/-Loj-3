package com.landsofjail.assistant.capture

import java.net.URI
import org.json.JSONArray

internal data class CaptureInboxParseResult(
    val uris: List<String>,
    val isCorrupt: Boolean
)

/** Strictly parses the persisted MediaProjection inbox without discarding valid rows. */
internal object CaptureInboxValueParser {
    private const val MAX_INBOX_BYTES = 1024 * 1024

    fun isValidFileUri(candidate: String): Boolean =
        candidate.isNotBlank() && runCatching {
            val uri = URI(candidate)
            uri.isAbsolute && !uri.isOpaque && uri.scheme.equals("file", ignoreCase = true) &&
                uri.rawAuthority == null && uri.rawQuery == null && uri.rawFragment == null &&
                !uri.path.isNullOrBlank() && uri.path.startsWith("/") &&
                uri.path.none { it.code < 0x20 || it.code == 0x7f }
        }.getOrElse { error ->
            rethrowFatalCaptureTempCleanupFailure(error)
            false
        }

    fun parse(value: Any?): CaptureInboxParseResult {
        if (value == null) return CaptureInboxParseResult(emptyList(), false)
        if (value !is String) return CaptureInboxParseResult(emptyList(), true)
        if (value.isBlank()) return CaptureInboxParseResult(emptyList(), false)
        // The persisted limit is in UTF-8 bytes, not UTF-16 String characters.
        // Count without allocating a second encoded copy or parsing oversized JSON.
        if (exceedsUtf8ByteLimit(value, MAX_INBOX_BYTES)) {
            return CaptureInboxParseResult(emptyList(), true)
        }

        if (!value.trimStart().startsWith("[")) {
            return if (isValidFileUri(value)) CaptureInboxParseResult(listOf(value), false)
            else CaptureInboxParseResult(emptyList(), true)
        }

        return try {
            val json = JSONArray(value)
            val valid = mutableListOf<String>()
            var corrupt = false
            for (index in 0 until json.length()) {
                val item = json.get(index)
                if (item is String && isValidFileUri(item)) valid += item
                else corrupt = true
            }
            CaptureInboxParseResult(valid.distinct(), corrupt)
        } catch (_: Exception) {
            CaptureInboxParseResult(emptyList(), true)
        }
    }

    private fun exceedsUtf8ByteLimit(value: String, limit: Int): Boolean {
        var bytes = 0
        var index = 0
        while (index < value.length) {
            val current = value[index]
            val increment = when {
                current.code <= 0x7f -> 1
                current.code <= 0x7ff -> 2
                current.code in 0xD800..0xDBFF && index + 1 < value.length &&
                    value[index + 1].code in 0xDC00..0xDFFF -> {
                    index++
                    4
                }
                current.code in 0xD800..0xDFFF -> 1 // UTF-8 encoder replacement for an unpaired surrogate.
                else -> 3
            }
            if (bytes > limit - increment) return true
            bytes += increment
            index++
        }
        return false
    }
}

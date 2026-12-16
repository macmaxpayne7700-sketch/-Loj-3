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

    fun parse(value: Any?): CaptureInboxParseResult {
        if (value == null) return CaptureInboxParseResult(emptyList(), false)
        if (value !is String) return CaptureInboxParseResult(emptyList(), true)
        if (value.isBlank()) return CaptureInboxParseResult(emptyList(), false)
        // Bound persisted input before JSON/URI parsing to avoid unbounded allocations.
        if (value.toByteArray(Charsets.UTF_8).size > MAX_INBOX_BYTES) {
            return CaptureInboxParseResult(emptyList(), true)
        }

        fun validFileUri(candidate: String): Boolean =
            candidate.isNotBlank() && runCatching {
                val uri = URI(candidate)
                uri.isAbsolute && !uri.isOpaque && uri.scheme == "file" &&
                    uri.rawAuthority == null && uri.rawQuery == null && uri.rawFragment == null &&
                    !uri.path.isNullOrBlank() && uri.path.startsWith("/") &&
                    uri.path.none { it.code < 0x20 || it.code == 0x7f }
            }.getOrElse { error ->
                rethrowFatalCaptureTempCleanupFailure(error)
                false
            }

        if (!value.trimStart().startsWith("[")) {
            return if (validFileUri(value)) CaptureInboxParseResult(listOf(value), false)
            else CaptureInboxParseResult(emptyList(), true)
        }

        return try {
            val json = JSONArray(value)
            val valid = mutableListOf<String>()
            var corrupt = false
            for (index in 0 until json.length()) {
                val item = json.get(index)
                if (item is String && validFileUri(item)) valid += item
                else corrupt = true
            }
            CaptureInboxParseResult(valid.distinct(), corrupt)
        } catch (_: Exception) {
            CaptureInboxParseResult(emptyList(), true)
        }
    }
}

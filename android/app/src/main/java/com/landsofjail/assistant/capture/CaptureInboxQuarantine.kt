package com.landsofjail.assistant.capture

import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

/**
 * Appends a corrupt inbox value to a versioned, bounded quarantine journal and
 * removes the source key in the same SharedPreferences commit. If the journal
 * cannot be extended safely, the source value is left untouched.
 */
internal object CaptureInboxQuarantine {
    private const val VERSION = 1
    private const val MAX_QUARANTINE_BYTES = 256 * 1024
    private const val MAX_QUARANTINE_ENTRIES = 512

    @Synchronized
    fun preserveAndRemove(
        preferences: SharedPreferences,
        sourceKey: String,
        quarantineKey: String,
        originalValue: Any,
        replacementValue: String? = null
    ): Boolean {
        // The journal and source must be distinct, non-empty keys. Otherwise the
        // same editor transaction could overwrite or remove the recovery journal.
        if (sourceKey.isBlank() || quarantineKey.isBlank() || sourceKey == quarantineKey) return false
        val existing = preferences.all[quarantineKey]
        val entries = decodeExisting(existing) ?: return false
        // SharedPreferences can also contain Set<String>. Its toString() may
        // traverse and allocate an unbounded representation before our journal
        // size check. Refuse unsupported types and leave the source untouched.
        val originalText = when (originalValue) {
            is String -> originalValue
            is Int, is Long, is Float, is Boolean -> originalValue.toString()
            else -> return false
        }
        // JSON escaping can expand control characters up to sixfold. Reject
        // oversized inputs before building another in-memory JSON representation.
        if (wouldExceedJsonLimit(sourceKey) ||
            wouldExceedJsonLimit(originalText) ||
            replacementValue?.let(::wouldExceedJsonLimit) == true
        ) return false
        entries.put(
            JSONObject()
                .put("key", sourceKey)
                .put("original_type", originalValue.javaClass.name)
                .put("original_value", originalText)
        )
        // Bound both storage and parsing work; on exhaustion the source inbox
        // remains untouched so that recovery data is never silently discarded.
        if (entries.length() > MAX_QUARANTINE_ENTRIES) return false

        val journal = JSONObject()
            .put("version", VERSION)
            .put("entries", entries)
            .toString()
        if (journal.toByteArray(Charsets.UTF_8).size > MAX_QUARANTINE_BYTES) return false

        val editor = preferences.edit().putString(quarantineKey, journal)
        if (replacementValue == null) editor.remove(sourceKey)
        else editor.putString(sourceKey, replacementValue)
        return editor.commit()
    }

    private fun wouldExceedJsonLimit(value: String): Boolean =
        value.length.toLong() * 6L + 1024L > MAX_QUARANTINE_BYTES.toLong()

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
                current.code in 0xD800..0xDFFF -> 1
                else -> 3
            }
            if (bytes > limit - increment) return true
            bytes += increment
            index++
        }
        return false
    }

    private fun decodeExisting(existing: Any?): JSONArray? {
        if (existing == null) return JSONArray()
        if (existing !is String) return null
        // Count encoded bytes without allocating a second copy of an attacker-sized
        // SharedPreferences value before the journal bound has been established.
        if (exceedsUtf8ByteLimit(existing, MAX_QUARANTINE_BYTES)) return null

        return try {
            val parsed = JSONObject(existing)
            if (parsed.optInt("version", -1) == VERSION && parsed.opt("entries") is JSONArray) {
                JSONArray(parsed.getJSONArray("entries").toString())
            } else if (parsed.has("original_type") && parsed.has("original_value")) {
                JSONArray().put(parsed)
            } else {
                // Older versions stored the raw corrupt string directly.
                JSONArray().put(
                    JSONObject()
                        .put("key", "legacy_quarantine")
                        .put("original_type", "java.lang.String")
                        .put("original_value", existing)
                )
            }
        } catch (_: Exception) {
            // A malformed previous journal is itself retained as an opaque legacy entry.
            JSONArray().put(
                JSONObject()
                    .put("key", "legacy_quarantine")
                    .put("original_type", "java.lang.String")
                    .put("original_value", existing)
            )
        }
    }
}

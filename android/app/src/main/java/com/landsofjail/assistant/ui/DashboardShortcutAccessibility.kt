package com.landsofjail.assistant.ui

/**
 * Collapses ordinary and Unicode whitespace into a single readable space.
 *
 * Some localized labels contain non-breaking or ideographic spaces. Java's
 * default \\s character class does not cover all of them, so use the Unicode
 * character properties directly for predictable TalkBack output.
 */
private fun normalizeDashboardAccessibilityText(value: String): String = buildString {
    var pendingSpace = false
    value.forEach { character ->
        // Preserve ordinary ASCII word spacing, but discard typographic
        // separators embedded in CJK labels and non-breaking separators.
        val isAsciiWhitespace = character == ' ' || character == '\\t' ||
            character == '\\n' || character == '\\r' || character == '\\u000c'
        val isUnicodeSeparator = character.isWhitespace() || Character.isSpaceChar(character)
        when {
            isAsciiWhitespace -> {
                if (isNotEmpty()) pendingSpace = true
            }
            isUnicodeSeparator -> Unit
            else -> {
                if (pendingSpace) append(' ')
                append(character)
                pendingSpace = false
            }
        }
    }
}

/** Builds one concise screen-reader label for a dashboard shortcut button. */
internal fun dashboardShortcutAccessibilityLabel(title: String, description: String): String {
    val cleanTitle = normalizeDashboardAccessibilityText(title)
    val cleanDescription = normalizeDashboardAccessibilityText(description)
    return when {
        cleanTitle.isEmpty() -> cleanDescription
        cleanDescription.isEmpty() -> cleanTitle
        else -> "$cleanTitle. $cleanDescription"
    }
}

/** Builds a compact label for a dashboard statistic card. */
internal fun dashboardStatAccessibilityLabel(title: String, value: String): String {
    val cleanTitle = normalizeDashboardAccessibilityText(title)
    val cleanValue = normalizeDashboardAccessibilityText(value)
    return when {
        cleanTitle.isEmpty() -> cleanValue
        cleanValue.isEmpty() -> cleanTitle
        else -> "$cleanTitle: $cleanValue"
    }
}

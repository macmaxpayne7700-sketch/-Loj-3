package com.landsofjail.assistant.ui

/** Builds one concise screen-reader label for a dashboard shortcut button. */
internal fun dashboardShortcutAccessibilityLabel(title: String, description: String): String {
    // User-facing labels may contain line breaks or repeated whitespace after localization.
    // Normalize both parts so TalkBack reads a compact, predictable sentence.
    fun normalize(value: String): String =
        value.trim().split(Regex("\\s+")).filter(String::isNotEmpty).joinToString(" ")

    val cleanTitle = normalize(title)
    val cleanDescription = normalize(description)
    return when {
        cleanTitle.isEmpty() -> cleanDescription
        cleanDescription.isEmpty() -> cleanTitle
        else -> "$cleanTitle. $cleanDescription"
    }
}

/** Builds a compact label for a dashboard statistic card. */
internal fun dashboardStatAccessibilityLabel(title: String, value: String): String {
    fun normalize(part: String): String =
        part.trim().split(Regex("\\s+")).filter(String::isNotEmpty).joinToString(" ")

    val cleanTitle = normalize(title)
    val cleanValue = normalize(value)
    return when {
        cleanTitle.isEmpty() -> cleanValue
        cleanValue.isEmpty() -> cleanTitle
        else -> "$cleanTitle: $cleanValue"
    }
}

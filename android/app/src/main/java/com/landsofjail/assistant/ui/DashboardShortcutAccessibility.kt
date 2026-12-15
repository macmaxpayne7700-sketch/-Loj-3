package com.landsofjail.assistant.ui

/** Builds one concise screen-reader label for a dashboard shortcut button. */
internal fun dashboardShortcutAccessibilityLabel(title: String, description: String): String {
    val cleanTitle = title.trim()
    val cleanDescription = description.trim()
    return when {
        cleanTitle.isEmpty() -> cleanDescription
        cleanDescription.isEmpty() -> cleanTitle
        else -> "$cleanTitle. $cleanDescription"
    }
}

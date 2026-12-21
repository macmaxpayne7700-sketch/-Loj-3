package com.landsofjail.assistant.ui

/** Normalize user-provided dashboard names across ASCII and Unicode spacing characters. */
internal fun normalizeDashboardSingleLineText(value: String): String = buildString {
    var pendingSpace = false
    value.forEach { character ->
        if (character.isWhitespace() || Character.isSpaceChar(character)) {
            if (isNotEmpty()) pendingSpace = true
        } else {
            if (pendingSpace) append(' ')
            append(character)
            pendingSpace = false
        }
    }
}

/** Uses the active profile's alliance and the current UI language; never hard-codes an alliance tag. */
internal fun dashboardCoachTitle(allianceName: String, coachLabel: String = "Coach"): String {
    val normalized = normalizeDashboardSingleLineText(allianceName)
    val localizedCoachLabel = normalizeDashboardSingleLineText(coachLabel).ifEmpty { "Coach" }
    return if (normalized.isEmpty()) localizedCoachLabel else "$normalized $localizedCoachLabel"
}

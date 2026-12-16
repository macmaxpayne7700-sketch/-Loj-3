package com.landsofjail.assistant.ui

/** Uses the alliance selected for the active profile; never hard-codes an alliance tag. */
internal fun dashboardCoachTitle(allianceName: String, coachLabel: String = "Coach"): String {
    // Alliance names are user-entered; collapse line breaks and repeated whitespace
    // so the Coach heading always remains a single, predictable label.
    val normalized = allianceName.trim().split(Regex("\\s+")).filter(String::isNotEmpty).joinToString(" ")
    return if (normalized.isEmpty()) coachLabel.trim().ifEmpty { "Coach" } else "$normalized Coach"
}

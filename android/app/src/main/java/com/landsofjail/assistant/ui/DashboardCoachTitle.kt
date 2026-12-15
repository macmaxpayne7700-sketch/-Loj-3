package com.landsofjail.assistant.ui

/** Uses the alliance selected for the active profile; never hard-codes an alliance tag. */
internal fun dashboardCoachTitle(allianceName: String): String {
    val normalized = allianceName.trim()
    return if (normalized.isEmpty()) "Coach" else "$normalized Coach"
}

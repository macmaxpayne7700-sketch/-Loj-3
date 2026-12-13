package com.landsofjail.assistant.model

import java.text.Normalizer

/**
 * Returns the profile snapshot that results from confirming one screenshot analysis.
 * Keeping this transformation pure lets the caller commit the complete snapshot
 * before it acknowledges the review to the durable analysis queue.
 */
internal fun findConfirmedScreenshotAnalysis(
    profile: SavedPlayerProfile,
    analysisId: String,
    imageUriString: String
): ScreenshotAnalysis? {
    if (analysisId.isBlank() && imageUriString.isBlank()) return null
    return profile.analyses.firstOrNull { analysis ->
        (analysis.reviewConfirmed && analysis.id == analysisId) ||
            // Older app versions stored a profile analysis only after the user confirmed it,
            // but did not yet persist the explicit reviewConfirmed field.
            (imageUriString.isNotBlank() && analysis.imageUriString == imageUriString)
    }
}

internal fun mergeScreenshotAnalysisIntoProfile(
    profile: SavedPlayerProfile,
    result: ScreenshotAnalysis
): SavedPlayerProfile {
    // A replay of a queue item already confirmed and committed must never overwrite
    // the user's reviewed values with a fresh, unreviewed OCR result.
    if (findConfirmedScreenshotAnalysis(profile, result.id, result.imageUriString) != null &&
        !result.reviewConfirmed
    ) {
        return profile
    }

    val mergedHeroes = if (result.heros.isEmpty()) {
        profile.heroes
    } else {
        (profile.heroes + result.heros)
            .associateBy { it.nom.lowercase() }
            .values
            .toList()
    }

    val mergedRobots = if (result.robots.isEmpty()) {
        profile.robots
    } else {
        mergeRobotRecords(profile.robots, result.robots)
    }

    val mergedResources = if (result.ressources.isEmpty()) {
        profile.resources
    } else {
        val byKey = linkedMapOf<String, ResourceRecord>()
        (profile.resources + result.ressources).forEach { candidate ->
            val key = canonicalResourceKey(candidate.nom)
            val previous = byKey[key]
            byKey[key] = when {
                previous == null -> candidate
                previous.incertain && !candidate.incertain -> candidate
                !previous.incertain && candidate.incertain -> previous
                else -> candidate
            }
        }
        byKey.values.toList()
    }

    return profile.copy(
        analyses = prependOrReplaceById(profile.analyses, result, ScreenshotAnalysis::id),
        heroes = mergedHeroes,
        robots = mergedRobots,
        resources = mergedResources,
        currentPower = result.puissance ?: profile.currentPower
    )
}

private fun canonicalResourceKey(rawName: String): String {
    val normalized = Normalizer.normalize(rawName.lowercase(), Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "")
        .replace(Regex("\\([^)]*\\)"), "")
        .replace(Regex("[^\\p{L}\\p{N}]+"), "")
    return when {
        "nourriture" in normalized || "food" in normalized -> "food"
        "bois" in normalized || "wood" in normalized -> "wood"
        "acier" in normalized || "steel" in normalized -> "steel"
        "essence" in normalized || "gasoline" in normalized || "fuel" in normalized -> "fuel"
        "diamant" in normalized || "diamond" in normalized || "gem" in normalized -> "gems"
        else -> normalized.ifBlank { rawName.trim().lowercase() }
    }
}

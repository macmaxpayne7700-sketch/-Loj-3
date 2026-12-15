package com.landsofjail.assistant.data

import com.landsofjail.assistant.model.ScreenshotAnalysis
import com.landsofjail.assistant.model.canonicalRobotIdentity
import java.text.Normalizer

/**
 * Fills gaps in a backend screenshot analysis with local OCR observations.
 * Existing backend values always win; locally observed records remain marked
 * uncertain and are only added when their identity is not already present.
 */
internal fun supplementScreenshotAnalysis(
    remote: ScreenshotAnalysis,
    local: ScreenshotAnalysis
): ScreenshotAnalysis {
    fun resourceKey(raw: String): String {
        val normalized = Normalizer.normalize(raw.lowercase(), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .replace(Regex("\\([^)]*\\)"), "")
            .replace(Regex("[^a-z0-9]+"), "")
        return when {
            "nourriture" in normalized || "food" in normalized || "vivres" in normalized -> "food"
            "bois" in normalized || "wood" in normalized -> "wood"
            "acier" in normalized || "steel" in normalized -> "steel"
            "essence" in normalized || "gasoline" in normalized || "fuel" in normalized -> "fuel"
            "diamant" in normalized || "diamond" in normalized || "gem" in normalized -> "gems"
            else -> normalized
        }
    }

    val resourcesByKey = linkedMapOf<String, com.landsofjail.assistant.model.ResourceRecord>()
    (remote.ressources + local.ressources).forEach { candidate ->
        val key = resourceKey(candidate.nom)
        if (key.isNotBlank() && key !in resourcesByKey) resourcesByKey[key] = candidate
    }

    val heroesByKey = linkedMapOf<String, com.landsofjail.assistant.model.HeroRecord>()
    (remote.heros + local.heros).forEach { candidate ->
        val key = Normalizer.normalize(candidate.nom.trim(), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "").lowercase()
        if (key.isNotBlank() && key !in heroesByKey) heroesByKey[key] = candidate
    }

    val robotsByKey = linkedMapOf<String, com.landsofjail.assistant.model.RobotRecord>()
    (remote.robots + local.robots).forEach { candidate ->
        val key = canonicalRobotIdentity(candidate.nom)
        if (key.isNotBlank() && key !in robotsByKey) robotsByKey[key] = candidate
    }

    val uncertainty = (remote.champsIncertains + local.champsIncertains)
        .distinctBy { "${it.champ.trim().lowercase()}|${it.valeurObservee.trim().lowercase()}" }

    val localHasUsefulData = local.puissance != null || local.ressources.isNotEmpty() ||
        local.heros.isNotEmpty() || local.robots.isNotEmpty()
    val summary = when {
        !localHasUsefulData -> remote.resumeCapture
        remote.resumeCapture.isBlank() -> local.resumeCapture
        local.resumeCapture.isBlank() || local.resumeCapture in remote.resumeCapture -> remote.resumeCapture
        else -> "${remote.resumeCapture} · Complément OCR local : ${local.resumeCapture}".take(1200)
    }

    return remote.copy(
        typeCapture = remote.typeCapture.takeIf { it.isNotBlank() && it != "autre" }
            ?: local.typeCapture,
        resumeCapture = summary,
        puissance = remote.puissance ?: local.puissance,
        ressources = resourcesByKey.values.toList(),
        heros = heroesByKey.values.toList(),
        robots = robotsByKey.values.toList(),
        champsIncertains = uncertainty
    )
}

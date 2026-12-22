package com.landsofjail.assistant.data

import com.landsofjail.assistant.model.ScreenshotAnalysis
import com.landsofjail.assistant.model.canonicalRobotIdentity
import java.text.Normalizer

/**
 * Stable resource identity shared by screenshot review and active-profile merging.
 * Keep Unicode letters so Russian, Chinese and Turkish labels never collapse to
 * an empty key. Unknown labels remain distinct instead of being discarded.
 */
internal fun canonicalScreenshotResourceIdentity(raw: String): String {
    val normalized = Normalizer.normalize(raw.lowercase(), Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "")
        .replace(Regex("\\([^)]*\\)"), "")
        .replace(Regex("[^\\p{L}\\p{N}]+"), "")
    return when {
        listOf("nourriture", "food", "vivres", "comida", "cibo", "nahrung", "еда", "yiyecek", "粮食", "食物")
            .any { it in normalized } -> "food"
        listOf("bois", "wood", "lumber", "madera", "legno", "holz", "дерево", "odun", "木材")
            .any { it in normalized } -> "wood"
        listOf("acier", "steel", "fer", "iron", "acero", "acciaio", "stahl", "сталь", "çelik", "钢材", "鋼材")
            .any { it in normalized } -> "steel"
        listOf("essence", "gasoline", "fuel", "petrole", "petrol", "gasolina", "benzina", "benzin", "бензин", "汽油")
            .any { it in normalized } -> "fuel"
        listOf("diamant", "diamond", "gem", "diamante", "diamanti", "diamanten", "алмазы", "elmas", "钻石", "鑽石", "宝石", "寶石")
            .any { it in normalized } -> "gems"
        listOf("cash", "gold", "oro", "золото", "altin", "黄金", "黃金").any { it in normalized } ||
            normalized == "or" || normalized.endsWith("or") -> "gold"
        else -> normalized
    }
}

/**
 * Merge screenshot resource rows by canonical identity.
 * Confirmed readings outrank uncertain ones. Contradictory confirmed readings
 * remain a single row but are downgraded for manual review rather than guessed.
 */
internal fun mergeScreenshotResourceRecords(
    existing: List<com.landsofjail.assistant.model.ResourceRecord>,
    incoming: List<com.landsofjail.assistant.model.ResourceRecord>
): List<com.landsofjail.assistant.model.ResourceRecord> {
        val resourcesByKey = linkedMapOf<String, com.landsofjail.assistant.model.ResourceRecord>()
        (existing + incoming).forEach { candidate ->
            val key = canonicalScreenshotResourceIdentity(candidate.nom)
            if (key.isBlank()) return@forEach
            val previous = resourcesByKey[key]
            if (previous == null) {
                resourcesByKey[key] = candidate
            } else {
                // A confirmed reading outranks an uncertain one, regardless of list order.
                // Two conflicting confirmed readings are not safe to resolve by order:
                // keep one display row, but explicitly downgrade it to "needs review".
                val chosen = when {
                    previous.incertain && !candidate.incertain -> candidate
                    else -> previous
                }
                val quantitiesConflict = when {
                    previous.quantiteNumerique != null && candidate.quantiteNumerique != null ->
                        previous.quantiteNumerique != candidate.quantiteNumerique
                    previous.quantiteTexte.isNotBlank() && candidate.quantiteTexte.isNotBlank() ->
                        previous.quantiteTexte.trim() != candidate.quantiteTexte.trim()
                    else -> false
                }
                val conflictingConfirmed = !previous.incertain && !candidate.incertain && quantitiesConflict
                // Prefer the explicit bilingual fuel label when duplicate backend rows
                // include both a short translation and its canonical English alias.
                // This keeps the resource card stable without changing the quantity chosen.
                val preferredName = listOf(previous.nom, candidate.nom)
                    .firstOrNull { it.equals("Essence (Gasoline)", ignoreCase = true) }
                    ?: chosen.nom
                resourcesByKey[key] = if (conflictingConfirmed) {
                    chosen.copy(
                        nom = preferredName,
                        incertain = true,
                        raisonIncertitude = chosen.raisonIncertitude
                            ?: "Conflicting confirmed readings for the same resource; review required."
                    )
                } else {
                    chosen.copy(nom = preferredName)
                }
            }
        }
    return resourcesByKey.values.toList()
}

/**
 * Fills gaps in a backend screenshot analysis with local OCR observations.
 * Existing backend values always win; locally observed records remain marked
 * uncertain and are only added when their identity is not already present.
 */
internal fun supplementScreenshotAnalysis(
    remote: ScreenshotAnalysis,
    local: ScreenshotAnalysis
): ScreenshotAnalysis {
    val resources = mergeScreenshotResourceRecords(remote.ressources, local.ressources)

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
        local.heros.isNotEmpty() || local.robots.isNotEmpty() || local.niveauxBatiments.isNotEmpty()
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
        ressources = resources,
        heros = heroesByKey.values.toList(),
        robots = robotsByKey.values.toList(),
        champsIncertains = uncertainty,
        niveauxBatiments = (remote.niveauxBatiments + local.niveauxBatiments)
            .distinctBy { "${it.buildingId.lowercase()}|${it.level}|${it.confirmed}" }
    )
}

package com.landsofjail.assistant.data

import com.landsofjail.assistant.model.ScreenshotAnalysis
import com.landsofjail.assistant.model.canonicalRobotIdentity
import com.landsofjail.assistant.model.canonicalHeroIdentity
import com.landsofjail.assistant.model.HeroRecord
import com.landsofjail.assistant.model.HeroSkill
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
    fun sameQuantity(
        first: com.landsofjail.assistant.model.ResourceRecord,
        second: com.landsofjail.assistant.model.ResourceRecord
    ): Boolean = when {
        first.quantiteNumerique != null && second.quantiteNumerique != null ->
            first.quantiteNumerique == second.quantiteNumerique
        else -> first.quantiteTexte.trim() == second.quantiteTexte.trim()
    }

    return (existing + incoming)
        .groupBy { canonicalScreenshotResourceIdentity(it.nom) }
        .mapNotNull { (key, candidates) ->
            if (key.isBlank() || candidates.isEmpty()) return@mapNotNull null

            // Keep the first confirmed reading as the stable reference. Once two
            // confirmed values conflict, later rows must not replace that reference
            // merely because the retained row was downgraded for manual review.
            val confirmed = candidates.filterNot { it.incertain }
            val chosen = confirmed.firstOrNull() ?: candidates.first()
            val conflictingConfirmed = confirmed.size > 1 &&
                confirmed.drop(1).any { !sameQuantity(chosen, it) }
            val preferredName = candidates.firstOrNull {
                it.nom.equals("Essence (Gasoline)", ignoreCase = true)
            }?.nom ?: chosen.nom

            if (conflictingConfirmed) {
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

/**
 * Merge building observations by identity without allowing unverified OCR to
 * override a confirmed level. Conflicting confirmed levels are retained as a
 * single review-required observation rather than silently choosing one.
 */
internal fun mergeBuildingLevelObservations(
    existing: List<com.landsofjail.assistant.model.BuildingLevelObservation>,
    incoming: List<com.landsofjail.assistant.model.BuildingLevelObservation>
): List<com.landsofjail.assistant.model.BuildingLevelObservation> =
    (existing + incoming)
        .filter { it.buildingId.isNotBlank() }
        .groupBy { it.buildingId.trim().lowercase() }
        .map { (_, candidates) ->
            val confirmed = candidates.filter { it.confirmed }
            val chosen = confirmed.firstOrNull() ?: candidates.first()
            val conflict = confirmed.size > 1 && confirmed.any { it.level != chosen.level }
            if (conflict) {
                chosen.copy(
                    confirmed = false,
                    reason = chosen.reason
                        ?: "Conflicting confirmed building levels; review required."
                )
            } else {
                chosen
            }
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

    // Share the profile merge rules: field values and their provenance must
    // travel together. Local OCR may fill a missing server field, but neither
    // unverified source may replace an older confirmed value.
    val heroes = com.landsofjail.assistant.model.mergeHeroRecords(remote.heros, local.heros)

    val robots = com.landsofjail.assistant.model.mergeRobotRecords(remote.robots, local.robots)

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
        puissance = remote.puissance?.let { existing ->
            local.puissance?.let { incoming ->
                com.landsofjail.assistant.model.mergePowerMetric(existing, incoming)
            } ?: existing
        } ?: local.puissance,
        ressources = resources,
        heros = heroes,
        robots = robots,
        champsIncertains = uncertainty,
        niveauxBatiments = mergeBuildingLevelObservations(
            remote.niveauxBatiments,
            local.niveauxBatiments
        )
    )
}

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
 * Fills gaps in a backend screenshot analysis with local OCR observations.
 * Existing backend values always win; locally observed records remain marked
 * uncertain and are only added when their identity is not already present.
 */
internal fun supplementScreenshotAnalysis(
    remote: ScreenshotAnalysis,
    local: ScreenshotAnalysis
): ScreenshotAnalysis {
    val resources = mergeScreenshotResourceRecords(remote.ressources, local.ressources)

    // Merge the two sources instead of keeping the first row for a hero.
    // The server can return an identity-only/partial row; the local OCR may
    // still contribute fields that are absent remotely. Existing non-blank
    // server values remain authoritative, while new OCR values stay uncertain.
    val heroesByKey = linkedMapOf<String, HeroRecord>()
    (remote.heros + local.heros).forEach { candidate ->
        val key = canonicalHeroIdentity(candidate.nom)
        if (key.isBlank()) return@forEach
        val previous = heroesByKey[key]
        if (previous == null) {
            heroesByKey[key] = candidate
        } else {
            val skills = linkedMapOf<String, HeroSkill>()
            (previous.competences + candidate.competences).forEach skillLoop@{ skill ->
                val skillKey = canonicalHeroIdentity(skill.nom)
                if (skillKey.isBlank()) return@skillLoop
                val old = skills[skillKey]
                if (old == null) {
                    skills[skillKey] = skill
                } else {
                    val oldTrusted = !old.incertain && old.niveau.isNotBlank() &&
                        !old.niveau.equals("inconnu", true) && !old.niveau.equals("unknown", true)
                    val newTrusted = !skill.incertain && skill.niveau.isNotBlank() &&
                        !skill.niveau.equals("inconnu", true) && !skill.niveau.equals("unknown", true)
                    val chosen = when {
                        oldTrusted -> old
                        newTrusted -> skill
                        old.niveau.isNotBlank() && !old.niveau.equals("inconnu", true) -> old
                        else -> skill
                    }
                    skills[skillKey] = chosen.copy(
                        description = chosen.description ?: old.description ?: skill.description,
                        iconUrl = chosen.iconUrl ?: old.iconUrl ?: skill.iconUrl
                    )
                }
            }
            fun isPlaceholder(value: String?): Boolean {
                val normalized = value?.trim()?.lowercase()
                    ?.let { java.text.Normalizer.normalize(it, java.text.Normalizer.Form.NFD) }
                    ?.replace(Regex("\\p{Mn}+"), "")
                    ?.replace(Regex("[^\\p{L}\\p{N}]+"), " ")
                    ?.trim()
                    .orEmpty()
                return normalized.isBlank() || normalized in setOf(
                    "unknown", "inconnu", "n a", "na", "not read", "niveau non lu",
                    "non lu", "non renseigne", "non renseignee", "unbekannt",
                    "desconocido", "sconosciuto", "bilinmiyor", "неизвестно"
                )
            }
            fun text(old: String?, fresh: String?): String? =
                old?.trim()?.takeUnless(::isPlaceholder)
                    ?: fresh?.trim()?.takeUnless(::isPlaceholder)
            val mergedSkills = skills.values.toList()
            // A partial/uncertain OCR row must not downgrade an already trusted
            // server hero when it contributed no new uncertain skill. New skills
            // remain reviewable and therefore keep the merged hero out of trusted advice.
            fun addsText(old: String?, fresh: String?): Boolean =
                isPlaceholder(old) && !isPlaceholder(fresh)
            val candidateAddsUncertainData = candidate.incertain && (
                (previous.niveau == null && candidate.niveau != null) ||
                    addsText(previous.niveauTexte, candidate.niveauTexte) ||
                    addsText(previous.rarete, candidate.rarete) ||
                    addsText(previous.etoiles, candidate.etoiles) ||
                    addsText(previous.roleHero, candidate.roleHero) ||
                    addsText(previous.puissanceHero, candidate.puissanceHero) ||
                    addsText(previous.imageUrl, candidate.imageUrl) ||
                    addsText(previous.avatarUrl, candidate.avatarUrl) ||
                    addsText(previous.titre, candidate.titre) ||
                    addsText(previous.typeTroupe, candidate.typeTroupe) ||
                    addsText(previous.categorie, candidate.categorie) ||
                    addsText(previous.saison, candidate.saison) ||
                    addsText(previous.puissanceMax5Etoiles, candidate.puissanceMax5Etoiles) ||
                    addsText(previous.resumeBio, candidate.resumeBio) ||
                    addsText(previous.idealPour, candidate.idealPour) ||
                    addsText(previous.wikiUrl, candidate.wikiUrl)
                )
            val mergedUncertain = previous.incertain || candidateAddsUncertainData ||
                mergedSkills.any { it.incertain }
            heroesByKey[key] = previous.copy(
                niveau = previous.niveau ?: candidate.niveau,
                niveauTexte = if (
                    previous.niveau == null && candidate.niveau != null
                ) candidate.niveauTexte else text(previous.niveauTexte, candidate.niveauTexte)
                    ?: previous.niveauTexte,
                rarete = text(previous.rarete, candidate.rarete),
                etoiles = text(previous.etoiles, candidate.etoiles),
                roleHero = text(previous.roleHero, candidate.roleHero),
                puissanceHero = text(previous.puissanceHero, candidate.puissanceHero),
                imageUrl = text(previous.imageUrl, candidate.imageUrl),
                avatarUrl = text(previous.avatarUrl, candidate.avatarUrl),
                titre = text(previous.titre, candidate.titre),
                typeTroupe = text(previous.typeTroupe, candidate.typeTroupe),
                categorie = text(previous.categorie, candidate.categorie),
                saison = text(previous.saison, candidate.saison),
                puissanceMax5Etoiles = text(previous.puissanceMax5Etoiles, candidate.puissanceMax5Etoiles),
                resumeBio = text(previous.resumeBio, candidate.resumeBio),
                idealPour = text(previous.idealPour, candidate.idealPour),
                wikiUrl = text(previous.wikiUrl, candidate.wikiUrl),
                competences = mergedSkills,
                incertain = mergedUncertain,
                raisonIncertitude = if (mergedUncertain)
                    previous.raisonIncertitude ?: candidate.raisonIncertitude
                        ?: mergedSkills.firstOrNull { it.incertain }?.raisonIncertitude
                    else null
            )
        }
    }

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
        puissance = remote.puissance ?: local.puissance,
        ressources = resources,
        heros = heroesByKey.values.toList(),
        robots = robots,
        champsIncertains = uncertainty,
        niveauxBatiments = (remote.niveauxBatiments + local.niveauxBatiments)
            .distinctBy { "${it.buildingId.lowercase()}|${it.level}|${it.confirmed}" }
    )
}

package com.landsofjail.assistant.model

import kotlinx.serialization.Serializable

@Serializable
enum class AllianceRank(val labelFr: String) {
    R5("R5 · Chef"),
    R4("R4 · Officier"),
    R3("R3"),
    R2("R2"),
    R1("R1");

    fun labelFor(language: AppLanguage): String = when (this) {
        R5 -> when (language) {
            AppLanguage.FR -> labelFr
            AppLanguage.EN -> "R5 · Leader"
            AppLanguage.DE -> "R5 · Anführer"
            AppLanguage.TR -> "R5 · Lider"
            AppLanguage.RU -> "R5 · Лидер"
            AppLanguage.ZH -> "R5 · 领袖"
        }
        R4 -> when (language) {
            AppLanguage.FR -> labelFr
            AppLanguage.EN -> "R4 · Officer"
            AppLanguage.DE -> "R4 · Offizier"
            AppLanguage.TR -> "R4 · Subay"
            AppLanguage.RU -> "R4 · Офицер"
            AppLanguage.ZH -> "R4 · 官员"
        }
        R3 -> "R3"
        R2 -> "R2"
        R1 -> "R1"
    }
}

@Serializable
data class AlliancePlayerProfile(
    val id: String = "",
    val playerName: String = "",
    val server: String = "",
    val allianceName: String = "",
    val rank: AllianceRank = AllianceRank.R1,
    val powerText: String = "",
    val heroSkillSummary: String = "",
    val robotSummary: String = "",
    val updatedAtIso: String = ""
)

@Serializable
data class AllianceWorkspace(
    val server: String = "",
    val allianceName: String = "",
    val ownProfile: AlliancePlayerProfile = AlliancePlayerProfile(),
    val members: List<AlliancePlayerProfile> = emptyList()
)


/**
 * Returns the level of the first hero's first explicitly confirmed Cage W1 skill.
 * Generic War skills, equipment notes and robot summaries are deliberately ignored.
 */
fun trialCageFirstWarSkillLevel(profile: AlliancePlayerProfile): Int {
    val match = Regex(
        """(?im)^\s*(?:1er|premier|1st|first)\s+h[ée]ros\s*[:：—-]\s*[^\n]*?cage\s*w1\s*(?:\(?\s*(?:niv(?:eau)?\.?|level)\s*(\d{1,2})\s*\)?)?\s*:\s*[^\n]+"""
    ).find(profile.heroSkillSummary) ?: return 0
    return match.groupValues.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 99) ?: 0
}

/** Rally leader: score all explicitly confirmed W1–W3 skills from the three heroes. */
fun trialCageLeaderOffensiveScore(profile: AlliancePlayerProfile): Int {
    val pattern = Regex(
        """(?im)^\s*(?:1er|premier|1st|first|2e|2ème|deuxième|2nd|second|3e|3ème|troisième|3rd|third)\s+h[ée]ros\s*[:：—-]\s*[^\n]*?cage\s*w[1-3]\s*(?:\(?\s*(?:niv(?:eau)?\.?|level)\s*\d{1,2}\s*\)?)?\s*:\s*([^\n]+)"""
    )
    return pattern.findAll(profile.heroSkillSummary)
        .mapNotNull { it.groupValues.getOrNull(1) }
        .sumOf(::trialCageSkillOffensiveScore)
}

/** Select up to four eligible joiners, strongest first; roster order breaks ties. */
fun trialCageParticipantCandidates(
    roster: List<AlliancePlayerProfile>,
    leaderId: String?,
    maxParticipants: Int = 4
): List<AlliancePlayerProfile> {
    if (maxParticipants <= 0) return emptyList()
    return roster.mapIndexedNotNull { index, profile ->
        if (profile.id == leaderId || trialCageOffensiveScore(profile) <= 0) null
        else Triple(index, trialCageFirstWarSkillLevel(profile), profile)
    }.sortedWith(
        compareByDescending<Triple<Int, Int, AlliancePlayerProfile>> { it.second }
            .thenBy { it.first }
    ).take(maxParticipants).map { it.third }
}

/** Joiner score: only the first hero's explicitly confirmed Cage W1 skill counts. */
fun trialCageOffensiveScore(profile: AlliancePlayerProfile): Int {
    val skill = Regex(
        """(?im)^\s*(?:1er|premier|1st|first)\s+h[ée]ros\s*[:：—-]\s*[^\n]*?cage\s*w1\s*(?:\(?\s*(?:niv(?:eau)?\.?|level)\s*\d{1,2}\s*\)?)?\s*:\s*([^\n]+)"""
    ).find(profile.heroSkillSummary)?.groupValues?.getOrNull(1).orEmpty()
    return trialCageSkillOffensiveScore(skill)
}

/** Conservative, explainable weights: direct damage 4, attack 3, enemy DEF reduction 2. */
private fun trialCageSkillOffensiveScore(description: String): Int {
    val skill = description.lowercase()
    if (skill.isBlank()) return 0

    val defensiveOrNegativeEffects = listOf(
        "dégâts ennemis reçus", "degats ennemis recus",
        "dégâts alliés reçus", "degats allies recus",
        "dégâts subis par les troupes alliées", "degats subis par les troupes alliees",
        "allied troops take damage", "damage received by allied troops",
        "damage received by our troops", "damage taken by allied troops",
        "dégâts reçus par nos troupes", "degats recus par nos troupes",
        "dégâts subis par nos troupes", "degats subis par nos troupes",
        "dégâts subis par les alliés", "degats subis par les allies",
        "enemy damage received", "damage received from enemies",
        "damage taken from enemy troops", "allied troops receive damage",
        "damage our troops receive",
        "réduit les dégâts infligés par les troupes alliées",
        "reduit les degats infliges par les troupes alliees",
        "réduit les dégâts des troupes alliées", "reduit les degats des troupes alliees",
        "reduces damage dealt by allied troops", "reduces allied troops' damage",
        "allied damage dealt reduced", "attaque ennemie réduite", "attaque ennemie reduite",
        "réduit l'attaque des troupes ennemies", "réduit l'atk des troupes ennemies",
        "reduces enemy troops' atk", "reduces enemy troops' attack",
        "réduit les pv des troupes ennemies", "reduces enemy troops' hp",
        "réduit la létalité des troupes ennemies", "reduces enemy troops' lethality",
        "decreases enemy attack", "reduces enemy attack", "enemy attack reduced",
        "decreases enemy troops' attack", "reduces enemy troops' attack",
        "decreases enemy hp", "reduces enemy hp", "enemy hp reduced",
        "decreases enemy lethality", "reduces enemy lethality", "enemy lethality reduced",
        "augmente la def des troupes ennemies", "augmente la défense des troupes ennemies",
        "increases enemy troops' defense", "increases enemy defense",
        "enemy defense increased", "enemy troops gain defense",
        "augmente la défense ennemie", "défense ennemie augmentée", "def ennemie augmentée",
        "augmente l'atk des troupes ennemies", "augmente l'attaque des troupes ennemies",
        "increases enemy troops' atk", "increases enemy troops' attack",
        "increases enemy attack", "enemy attack increased", "enemy troops gain attack",
        "def ennemie +", "déf ennemie +", "defense ennemie +", "enemy def +",
        "enemy defense +", "atk ennemie +", "attaque ennemie +", "enemy atk +",
        "enemy attack +",
        "réduit l'atk des troupes alliées", "réduit l'attaque des troupes alliées",
        "réduit la létalité des troupes alliées", "reduces allied troops' atk",
        "reduces allied troops' attack", "reduces allied troops' lethality",
        "reduces allied attack", "reduces allied lethality", "allied attack reduced",
        "allied lethality reduced", "allied troops' attack reduced",
        "allied troops' lethality reduced", "atk alliée -", "attaque alliée -",
        "allied atk -", "allied attack -", "létalité alliée -", "letalite alliee -",
        "allied lethality -"
    )
    if (defensiveOrNegativeEffects.any(skill::contains)) return 0

    // Mutually exclusive Lanchester branches cannot be resolved without enemy starting power.
    if ((skill.contains("initial") && skill.contains("power")) ||
        (skill.contains("initial") && skill.contains("puissance"))) return 0

    val indicators = listOf(
        4 to listOf("dégât", "damage", "dmg"),
        3 to listOf("attaque", "attack", "atk"),
        2 to listOf(
            "baisse de def", "réduction de def", "reduction de def", "réduit la def",
            "reduit la def", "def ennemie réduite", "def ennemie reduite",
            "défense ennemie réduite", "defense ennemie reduite", "def ennemie -",
            "déf ennemie -", "defense ennemie -", "enemy def -", "defense reduction",
            "def reduction", "enemy defense reduced", "enemy def reduced",
            "réduit la défense ennemie", "reduces enemy troops' def"
        )
    )
    return indicators.sumOf { (weight, terms) -> if (terms.any(skill::contains)) weight else 0 }
}

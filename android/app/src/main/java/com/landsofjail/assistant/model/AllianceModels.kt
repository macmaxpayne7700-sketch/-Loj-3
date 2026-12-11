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

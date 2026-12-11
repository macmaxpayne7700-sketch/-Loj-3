package com.landsofjail.assistant.model

import kotlinx.serialization.Serializable

@Serializable
enum class AllianceRank {
    R5, R4, R3, R2, R1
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

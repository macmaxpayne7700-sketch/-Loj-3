package com.landsofjail.assistant.ui

import android.content.Context
import java.text.NumberFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.landsofjail.assistant.data.BackupStorageCoordinator
import com.landsofjail.assistant.data.ProgressionProfileMigration
import com.landsofjail.assistant.model.AppLanguage
import com.landsofjail.assistant.model.PlayerResourceStock
import com.landsofjail.assistant.model.ProgressionCatalog
import com.landsofjail.assistant.model.ProgressionCoach
import com.landsofjail.assistant.model.canonicalProgressionResourceId
import com.landsofjail.assistant.model.ProgressionDomain
import com.landsofjail.assistant.model.ProgressionLevelRecord
import com.landsofjail.assistant.model.ProgressionObjective
import com.landsofjail.assistant.model.ProgressionPlayerProfile
import com.landsofjail.assistant.model.ProgressionProfileCodec
import com.landsofjail.assistant.model.ResourceRecord
import com.landsofjail.assistant.model.mergeProgressionStocks
import com.landsofjail.assistant.model.toNonNegativeWholeLongOrNull
import com.landsofjail.assistant.model.upsertProgressionObjective
import com.landsofjail.assistant.model.removeProgressionObjective
import com.landsofjail.assistant.model.selectUnambiguousPrimaryOrSingleObjective

private const val PROGRESSION_PREFS = "loj_assistant"

private fun saveProgressionProfile(context: Context, profile: ProgressionPlayerProfile) {
    require(profile.profileId.matches(Regex("[A-Za-z0-9_-]{8,80}"))) { "Identifiant de profil invalide." }
    require(profile.updatedAtEpochMillis >= 0L) { "Date de profil invalide." }
    require(profile.objectives.all { it.createdAtEpochMillis >= 0L }) { "Date d'objectif invalide." }
    require(profile.levels.all { it.updatedAtEpochMillis >= 0L }) { "Date de niveau invalide." }
    require(profile.resourceStocks.all { it.updatedAtEpochMillis >= 0L }) { "Date de ressource invalide." }
    val prefs = context.getSharedPreferences(PROGRESSION_PREFS, Context.MODE_PRIVATE)
    BackupStorageCoordinator.withExclusive {
        check(prefs.edit()
            .putString("progression_profile_${profile.profileId}", ProgressionProfileCodec.encode(profile))
            .putBoolean("progression_profile_migrated_${profile.profileId}", true)
            .commit()) {
            "Impossible d'enregistrer le Coach."
        }
    }
}

private val progressionDomains = listOf(
    ProgressionDomain.BUILDING,
    ProgressionDomain.HERO,
    ProgressionDomain.RESEARCH,
    ProgressionDomain.ROBOT,
    ProgressionDomain.EQUIPMENT,
    ProgressionDomain.TROOPS
)

private fun progressionLabel(domain: ProgressionDomain, lang: AppLanguage): String = when (domain) {
    ProgressionDomain.BUILDING -> when (lang) {
        AppLanguage.FR -> "Bâtiment"; AppLanguage.EN -> "Building"; AppLanguage.DE -> "Gebäude"
        AppLanguage.TR -> "Bina"; AppLanguage.RU -> "Здание"; AppLanguage.ZH -> "建筑"
    }
    ProgressionDomain.HERO -> when (lang) {
        AppLanguage.FR -> "Héros"; AppLanguage.EN -> "Hero"; AppLanguage.DE -> "Held"
        AppLanguage.TR -> "Kahraman"; AppLanguage.RU -> "Герой"; AppLanguage.ZH -> "英雄"
    }
    ProgressionDomain.RESEARCH -> when (lang) {
        AppLanguage.FR -> "Recherche"; AppLanguage.EN -> "Research"; AppLanguage.DE -> "Forschung"
        AppLanguage.TR -> "Araştırma"; AppLanguage.RU -> "Исследование"; AppLanguage.ZH -> "研究"
    }
    ProgressionDomain.ROBOT -> when (lang) {
        AppLanguage.FR -> "Robot"; AppLanguage.EN -> "Robot"; AppLanguage.DE -> "Roboter"
        AppLanguage.TR -> "Robot"; AppLanguage.RU -> "Робот"; AppLanguage.ZH -> "机器人"
    }
    ProgressionDomain.EQUIPMENT -> when (lang) {
        AppLanguage.FR -> "Équipement"; AppLanguage.EN -> "Equipment"; AppLanguage.DE -> "Ausrüstung"
        AppLanguage.TR -> "Ekipman"; AppLanguage.RU -> "Снаряжение"; AppLanguage.ZH -> "装备"
    }
    ProgressionDomain.TROOPS -> when (lang) {
        AppLanguage.FR -> "Troupes"; AppLanguage.EN -> "Troops"; AppLanguage.DE -> "Truppen"
        AppLanguage.TR -> "Birlikler"; AppLanguage.RU -> "Войска"; AppLanguage.ZH -> "部队"
    }
    ProgressionDomain.ROBOT_CORE -> when (lang) {
        AppLanguage.FR -> "Noyaux robots"; AppLanguage.EN -> "Robot cores"; AppLanguage.DE -> "Roboterkerne"
        AppLanguage.TR -> "Robot çekirdekleri"; AppLanguage.RU -> "Ядра роботов"; AppLanguage.ZH -> "机器人核心"
    }
}

@Composable
fun ProgressionCoachScreen(
    profileId: String,
    language: AppLanguage,
    resources: List<ResourceRecord>
) {
    val context = LocalContext.current
    var profile by remember(context, profileId) {
        mutableStateOf(ProgressionPlayerProfile(profileId = profileId))
    }
    var profileLoaded by remember(context, profileId) { mutableStateOf(false) }
    var selectedDomain by remember(profileId) { mutableStateOf(ProgressionDomain.BUILDING) }
    var targetId by remember(profileId) { mutableStateOf("warden_office") }
    var currentLevel by remember(profileId) { mutableStateOf("") }
    var targetLevel by remember(profileId) { mutableStateOf("") }
    var statusMessage by remember(context, profileId) { mutableStateOf("") }

    fun persistProfileChange(updatedProfile: ProgressionPlayerProfile, successMessage: String) {
        try {
            saveProgressionProfile(context, updatedProfile)
            profile = updatedProfile
            statusMessage = successMessage
        } catch (error: Exception) {
            statusMessage = when (language) {
                AppLanguage.FR -> "Échec de l'enregistrement. Les données précédentes restent conservées."
                AppLanguage.EN -> "Save failed. Previous data remains intact."
                AppLanguage.DE -> "Speichern fehlgeschlagen. Die bisherigen Daten bleiben erhalten."
                AppLanguage.TR -> "Kaydetme başarısız. Önceki veriler korunuyor."
                AppLanguage.RU -> "Не удалось сохранить. Прежние данные сохранены."
                AppLanguage.ZH -> "保存失败，原有数据保持不变。"
            }
        }
    }

    LaunchedEffect(context, profileId) {
        profileLoaded = false
        statusMessage = ""
        try {
            profile = ProgressionProfileMigration.load(context, profileId)
            profileLoaded = true
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
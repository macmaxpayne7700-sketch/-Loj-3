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
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.landsofjail.assistant.data.BackupStorageCoordinator
import com.landsofjail.assistant.data.ProgressionProfileMigration
import com.landsofjail.assistant.data.ProgressionProfileStore
import com.landsofjail.assistant.model.AppLanguage
import com.landsofjail.assistant.model.PlayerResourceStock
import com.landsofjail.assistant.model.ProgressionCatalog
import com.landsofjail.assistant.model.ProgressionCoach
import com.landsofjail.assistant.model.ProgressionPrerequisiteState
import com.landsofjail.assistant.model.evaluateProgressionPrerequisites
import com.landsofjail.assistant.model.gateCatalogStepsByProfile
import com.landsofjail.assistant.model.canonicalProgressionResourceId
import com.landsofjail.assistant.model.canonicalProgressionBuildingId
import com.landsofjail.assistant.model.suggestNextBuildingObjectives
import com.landsofjail.assistant.model.addConfirmedBuildingObjectivesAutomatically
import com.landsofjail.assistant.model.ProgressionDomain
import com.landsofjail.assistant.model.ProgressionLevelRecord
import com.landsofjail.assistant.model.ProgressionObjective
import com.landsofjail.assistant.model.ProgressionPlayerProfile
import com.landsofjail.assistant.model.ProgressionProfileCodec
import com.landsofjail.assistant.model.ResourceRecord
import com.landsofjail.assistant.model.mergeProgressionStocks
import com.landsofjail.assistant.model.toNonNegativeWholeLongOrNull
import com.landsofjail.assistant.model.upsertProgressionObjective
import com.landsofjail.assistant.model.dismissProgressionObjective
import com.landsofjail.assistant.model.selectUnambiguousPrimaryOrSingleObjective
import com.landsofjail.assistant.model.selectPrimaryProgressionObjective
import kotlinx.coroutines.launch

private const val PROGRESSION_PREFS = "loj_assistant"

internal fun progressionGoalProgress(currentLevel: Int?, targetLevel: Int): Float? {
    if (currentLevel == null || targetLevel <= 0) return null
    return (currentLevel.toFloat() / targetLevel.toFloat()).coerceIn(0f, 1f)
}
internal fun shouldResetProgressionTargetInputs(
    currentDomain: ProgressionDomain,
    nextDomain: ProgressionDomain
): Boolean = currentDomain != nextDomain

internal fun progressionLocale(language: AppLanguage): java.util.Locale = when (language) {
    AppLanguage.FR -> java.util.Locale.FRANCE
    AppLanguage.EN -> java.util.Locale.US
    AppLanguage.DE -> java.util.Locale.GERMANY
    AppLanguage.TR -> java.util.Locale.forLanguageTag("tr-TR")
    AppLanguage.RU -> java.util.Locale.forLanguageTag("ru-RU")
    AppLanguage.ZH -> java.util.Locale.SIMPLIFIED_CHINESE
    AppLanguage.IT -> java.util.Locale.ITALY
}

internal fun progressionNumberFormat(language: AppLanguage): NumberFormat =
    NumberFormat.getIntegerInstance(progressionLocale(language))

internal fun progressionPrerequisiteDisclaimer(language: AppLanguage): String = when (language) {
    AppLanguage.FR -> "Les niveaux reconnus sont comparés aux niveaux confirmés du profil. Les notes non reconnues restent à vérifier."
    AppLanguage.EN -> "Recognized requirements are compared with confirmed profile levels. Unrecognized notes still need review."
    AppLanguage.DE -> "Erkannte Anforderungen werden mit bestätigten Profilstufen verglichen. Nicht erkannte Hinweise müssen geprüft werden."
    AppLanguage.TR -> "Tanınan gereksinimler profilin doğrulanmış seviyeleriyle karşılaştırılır. Tanınmayan notlar incelenmelidir."
    AppLanguage.RU -> "Распознанные требования сверяются с подтверждёнными уровнями профиля. Нераспознанные заметки требуют проверки."
    AppLanguage.ZH -> "可识别的要求会与档案中的已确认等级比较；无法识别的备注仍需检查。"
    AppLanguage.IT -> "I requisiti riconosciuti vengono confrontati con i livelli confermati del profilo. Le note non riconosciute richiedono una verifica."
}

internal fun progressionLoadFailureMessage(language: AppLanguage): String = when (language) {
    AppLanguage.FR -> "Impossible de charger les données du Coach. Les anciennes données sont conservées."
    AppLanguage.EN -> "Unable to load Coach data. Previous data has been preserved."
    AppLanguage.DE -> "Coach-Daten konnten nicht geladen werden. Die bisherigen Daten bleiben erhalten."
    AppLanguage.TR -> "Koç verileri yüklenemedi. Önceki veriler korundu."
    AppLanguage.RU -> "Не удалось загрузить данные тренера. Прежние данные сохранены."
    AppLanguage.ZH -> "无法加载教练数据。原有数据已保留。"
    AppLanguage.IT -> "Impossibile caricare i dati del Coach. I dati precedenti sono stati conservati."
}

private fun saveProgressionProfile(context: Context, profile: ProgressionPlayerProfile) {
    ProgressionProfileStore.save(context, profile)
}

private val progressionDomains = listOf(
    ProgressionDomain.BUILDING,
    ProgressionDomain.HERO,
    ProgressionDomain.RESEARCH,
    ProgressionDomain.ROBOT,
    ProgressionDomain.ROBOT_CORE,
    ProgressionDomain.EQUIPMENT,
    ProgressionDomain.TROOPS
)

private fun progressionLabel(domain: ProgressionDomain, lang: AppLanguage): String = when (domain) {
    ProgressionDomain.BUILDING -> when (lang) {
        AppLanguage.FR -> "Bâtiment"; AppLanguage.EN -> "Building"; AppLanguage.DE -> "Gebäude"
        AppLanguage.TR -> "Bina"; AppLanguage.RU -> "Здание"; AppLanguage.ZH -> "建筑"; AppLanguage.IT -> "Edificio"
    }
    ProgressionDomain.HERO -> when (lang) {
        AppLanguage.FR -> "Héros"; AppLanguage.EN -> "Hero"; AppLanguage.DE -> "Held"
        AppLanguage.TR -> "Kahraman"; AppLanguage.RU -> "Герой"; AppLanguage.ZH -> "英雄"; AppLanguage.IT -> "Eroe"
    }
    ProgressionDomain.RESEARCH -> when (lang) {
        AppLanguage.FR -> "Recherche"; AppLanguage.EN -> "Research"; AppLanguage.DE -> "Forschung"
        AppLanguage.TR -> "Araştırma"; AppLanguage.RU -> "Исследование"; AppLanguage.ZH -> "研究"; AppLanguage.IT -> "Ricerca"
    }
    ProgressionDomain.ROBOT -> when (lang) {
        AppLanguage.FR -> "Robot"; AppLanguage.EN -> "Robot"; AppLanguage.DE -> "Roboter"
        AppLanguage.TR -> "Robot"; AppLanguage.RU -> "Робот"; AppLanguage.ZH -> "机器人"; AppLanguage.IT -> "Robot"
    }
    ProgressionDomain.EQUIPMENT -> when (lang) {
        AppLanguage.FR -> "Équipement"; AppLanguage.EN -> "Equipment"; AppLanguage.DE -> "Ausrüstung"
        AppLanguage.TR -> "Ekipman"; AppLanguage.RU -> "Снаряжение"; AppLanguage.ZH -> "装备"; AppLanguage.IT -> "Equipaggiamento"
    }
    ProgressionDomain.TROOPS -> when (lang) {
        AppLanguage.FR -> "Troupes"; AppLanguage.EN -> "Troops"; AppLanguage.DE -> "Truppen"
        AppLanguage.TR -> "Birlikler"; AppLanguage.RU -> "Войска"; AppLanguage.ZH -> "部队"; AppLanguage.IT -> "Truppe"
    }
    ProgressionDomain.ROBOT_CORE -> when (lang) {
        AppLanguage.FR -> "Noyaux robots"; AppLanguage.EN -> "Robot cores"; AppLanguage.DE -> "Roboterkerne"
        AppLanguage.TR -> "Robot çekirdekleri"; AppLanguage.RU -> "Ядра роботов"; AppLanguage.ZH -> "机器人核心"; AppLanguage.IT -> "Nuclei robot"
    }
}

internal fun progressionCoachPriorityMessage(language: AppLanguage, pendingReviews: Int, objectiveCount: Int): String = when {
    pendingReviews > 0 -> when (language) {
        AppLanguage.FR -> "Confirmer les niveaux détectés avant de les utiliser dans les calculs."
        AppLanguage.EN -> "Confirm detected levels before using them in calculations."
        AppLanguage.DE -> "Erkannte Level bestätigen, bevor sie in Berechnungen verwendet werden."
        AppLanguage.TR -> "Algılanan seviyeleri hesaplamalarda kullanmadan önce doğrula."
        AppLanguage.RU -> "Подтвердите распознанные уровни перед использованием в расчётах."
        AppLanguage.ZH -> "在用于计算前，请先确认识别到的等级。"
        AppLanguage.IT -> "Conferma i livelli rilevati prima di usarli nei calcoli."
    }
    objectiveCount > 0 -> when (language) {
        AppLanguage.FR -> "Mettre à jour le prochain niveau confirmé de tes objectifs."
        AppLanguage.EN -> "Update the next confirmed level for your goals."
        AppLanguage.DE -> "Den nächsten bestätigten Levelstand deiner Ziele aktualisieren."
        AppLanguage.TR -> "Hedeflerin için sonraki doğrulanmış seviyeyi güncelle."
        AppLanguage.RU -> "Обновите следующий подтверждённый уровень целей."
        AppLanguage.ZH -> "更新目标的下一个已确认等级。"
        AppLanguage.IT -> "Aggiorna il prossimo livello confermato dei tuoi obiettivi."
    }
    else -> when (language) {
        AppLanguage.FR -> "Créer ton premier objectif pour lancer le suivi."
        AppLanguage.EN -> "Create your first goal to start tracking."
        AppLanguage.DE -> "Erstelle dein erstes Ziel, um die Verfolgung zu starten."
        AppLanguage.TR -> "Takibi başlatmak için ilk hedefini oluştur."
        AppLanguage.RU -> "Создайте первую цель, чтобы начать отслеживание."
        AppLanguage.ZH -> "创建第一个目标以开始跟踪。"
        AppLanguage.IT -> "Crea il tuo primo obiettivo per iniziare il monitoraggio."
    }
}
@Composable
fun ProgressionCoachScreen(
    profileId: String,
    language: AppLanguage,
    resources: List<ResourceRecord>,
    onRefreshCompleted: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val screenScope = rememberCoroutineScope()
    var profile by remember(context, profileId) {
        mutableStateOf(ProgressionPlayerProfile(profileId = profileId))
    }
    var profileLoaded by remember(context, profileId) { mutableStateOf(false) }
    var selectedDomain by remember(profileId) { mutableStateOf(ProgressionDomain.BUILDING) }
    var targetId by remember(profileId) { mutableStateOf("warden_office") }
    var currentLevel by remember(profileId) { mutableStateOf("") }
    var targetLevel by remember(profileId) { mutableStateOf("") }
    var statusMessage by remember(context, profileId) { mutableStateOf("") }

    suspend fun persistLatestProfileChange(
        transform: (ProgressionPlayerProfile) -> ProgressionPlayerProfile,
        successMessage: String
    ): Boolean {
        return try {
            val now = System.currentTimeMillis()
            val saved = ProgressionProfileStore.update(context, profileId) { latest ->
                transform(latest).copy(
                    updatedAtEpochMillis = maxOf(now, latest.updatedAtEpochMillis)
                )
            }
            profile = saved
            statusMessage = successMessage
            true
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            statusMessage = when (language) {
                AppLanguage.FR -> "Échec de l'enregistrement. Les données précédentes restent conservées."
                AppLanguage.EN -> "Save failed. Previous data remains intact."
                AppLanguage.DE -> "Speichern fehlgeschlagen. Die bisherigen Daten bleiben erhalten."
                AppLanguage.TR -> "Kaydetme başarısız. Önceki veriler korunuyor."
                AppLanguage.RU -> "Не удалось сохранить. Прежние данные сохранены."
                AppLanguage.ZH -> "保存失败，原有数据保持不变。"
                AppLanguage.IT -> "Salvataggio non riuscito. I dati precedenti sono stati mantenuti."
            }
            false
        }
    }

    fun persistProfileChange(updatedProfile: ProgressionPlayerProfile, successMessage: String): Boolean {
        return try {
            // Manual edits (including choosing the primary goal) must advance the
            // profile revision; otherwise the store correctly rejects a changed
            // snapshot whose timestamp is identical to the currently persisted one.
            val persistedProfile = updatedProfile.copy(
                updatedAtEpochMillis = maxOf(
                    updatedProfile.updatedAtEpochMillis,
                    System.currentTimeMillis()
                )
            )
            saveProgressionProfile(context, persistedProfile)
            profile = persistedProfile
            statusMessage = successMessage
            true
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            statusMessage = when (language) {
                AppLanguage.FR -> "Échec de l'enregistrement. Les données précédentes restent conservées."
                AppLanguage.EN -> "Save failed. Previous data remains intact."
                AppLanguage.DE -> "Speichern fehlgeschlagen. Die bisherigen Daten bleiben erhalten."
                AppLanguage.TR -> "Kaydetme başarısız. Önceki veriler korunuyor."
                AppLanguage.RU -> "Не удалось сохранить. Прежние данные сохранены."
                AppLanguage.ZH -> "保存失败，原有数据保持不变。"
                AppLanguage.IT -> "Salvataggio non riuscito. I dati precedenti sono stati mantenuti."
            }
            false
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
        } catch (error: Exception) {
            statusMessage = progressionLoadFailureMessage(language)
        }
    }

    // ZIP restore replaces the Coach preference snapshot atomically. Observe that
    // exact per-profile key so an already-mounted screen cannot keep displaying
    // (or later autosaving) the pre-restore in-memory copy.
    DisposableEffect(context, profileId) {
        val preferences = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val restoredProfileKey = "progression_profile_$profileId"
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == restoredProfileKey) {
                screenScope.launch {
                    try {
                        profile = ProgressionProfileMigration.load(context, profileId)
                        profileLoaded = true
                        statusMessage = ""
                    } catch (cancelled: kotlinx.coroutines.CancellationException) {
                        throw cancelled
                    } catch (error: Exception) {
                        profileLoaded = false
                        statusMessage = progressionLoadFailureMessage(language)
                    }
                }
            }
        }
        preferences.registerOnSharedPreferenceChangeListener(listener)
        onDispose {
            preferences.unregisterOnSharedPreferenceChangeListener(listener)
        }
    }
    val supportedBuildingGoals = profile.objectives.filter {
        it.domain == ProgressionDomain.BUILDING &&
            it.targetId.trim().lowercase() in setOf(
                "lab", "laboratory", "labo", "laboratoire",
                "warden_office", "warden's office", "bureau_du_directeur", "bureau du directeur", "hq",
                "gate", "porte", "kitchen", "cuisine", "cell", "cellule",
                "factory", "usine", "utility_room", "utility room", "salle utilitaire",
                "guard_room", "guard room", "salle de garde",
                "inventory", "warehouse", "entrepot", "entrepôt", "lager",
                "laundry", "buanderie", "wäsche", "playground", "terrain de jeu", "spielplatz", "shower_room", "shower room", "douche", "shower"
            )
    }
    val supportedBuildingGoal = selectUnambiguousPrimaryOrSingleObjective(supportedBuildingGoals)
    val isLabGoal = supportedBuildingGoal?.targetId?.trim()?.lowercase()?.let {
        it in setOf("lab", "laboratory", "labo", "laboratoire")
    } == true
    val buildingTargetKey = supportedBuildingGoal?.targetId?.trim()?.lowercase().orEmpty()
    val isGateGoal = buildingTargetKey in setOf("gate", "porte")
    val buildingCatalog = when (buildingTargetKey) {
        "lab", "laboratory", "labo", "laboratoire" -> ProgressionCatalog.labBuilding
        "gate", "porte" -> ProgressionCatalog.gateBuilding
        "kitchen", "cuisine" -> ProgressionCatalog.kitchenBuilding
        "cell", "cellule" -> ProgressionCatalog.cellBuilding
        "factory", "usine" -> ProgressionCatalog.factoryBuilding
        "utility_room", "utility room", "salle utilitaire" -> ProgressionCatalog.utilityRoomBuilding
        "guard_room", "guard room", "salle de garde" -> ProgressionCatalog.guardRoomBuilding
        "inventory", "warehouse", "entrepot", "entrepôt", "lager" -> ProgressionCatalog.inventoryBuilding
        "laundry", "buanderie", "wäsche" -> ProgressionCatalog.laundryBuilding
        "playground", "terrain de jeu", "spielplatz" -> ProgressionCatalog.playgroundBuilding
        "shower_room", "shower room", "douche", "shower" -> ProgressionCatalog.showerRoomBuilding
        "warden_office", "warden's office", "bureau_du_directeur", "bureau du directeur", "hq" -> ProgressionCatalog.wardensOffice
        else -> emptyList()
    }
    val buildingMaxLevel = buildingCatalog.maxOfOrNull { it.step.toLevel } ?: 0
    val buildingCurrentLevel = supportedBuildingGoal?.let { profile.confirmedLevel(it.targetId) }
    fun text(fr: String, en: String, de: String, tr: String, ru: String, zh: String, it: String) =
        when (language) {
            AppLanguage.FR -> fr; AppLanguage.EN -> en; AppLanguage.DE -> de
            AppLanguage.TR -> tr; AppLanguage.RU -> ru; AppLanguage.ZH -> zh; AppLanguage.IT -> it
        }

    val buildingDisplayName = when (buildingTargetKey) {
        "lab", "laboratory", "labo", "laboratoire" -> text("Laboratoire", "Laboratory", "Labor", "Laboratuvar", "Лаборатория", "实验室", "Laboratorio")
        "gate", "porte" -> text("Porte", "Gate", "Tor", "Kapı", "Ворота", "大门", "Cancello")
        "kitchen", "cuisine" -> text("Cuisine", "Kitchen", "Küche", "Mutfak", "Кухня", "厨房", "Cucina")
        "cell", "cellule" -> text("Cellule", "Cell", "Zelle", "Hücre", "Камера", "牢房", "Cella")
        "factory", "usine" -> text("Usine", "Factory", "Fabrik", "Fabrika", "Фабрика", "工厂", "Fabbrica")
        "utility_room", "utility room", "salle utilitaire" -> text("Salle utilitaire", "Utility Room", "Geräteraum", "Malzeme Odası", "Подсобное помещение", "杂物间", "Locale attrezzi")
        "guard_room", "guard room", "salle de garde" -> text("Salle de garde", "Guard Room", "Wachraum", "Nöbetçi Odası", "Караульная", "警卫室", "Sala di guardia")
        "inventory", "warehouse", "entrepot", "entrepôt", "lager" -> text("Entrepôt", "Inventory", "Lager", "Depo", "Склад", "仓库", "Magazzino")
        "laundry", "buanderie", "wäsche" -> text("Buanderie", "Laundry", "Wäscherei", "Çamaşırhane", "Прачечная", "洗衣房", "Lavanderia")
        "playground", "terrain de jeu", "spielplatz" -> text("Terrain de jeu", "Playground", "Spielplatz", "Oyun alanı", "Игровая площадка", "游乐场", "Parco giochi")
        "shower_room", "shower room", "douche", "shower" -> text("Salle de douche", "Shower Room", "Duschraum", "Duş Odası", "Душевая", "淋浴间", "Sala docce")
        else -> text("Bureau du directeur", "Warden's Office", "Büro des Direktors", "Müdür Ofisi", "Офис директора", "典狱长办公室", "Ufficio del Direttore")
    }

    val automaticSuggestions = suggestNextBuildingObjectives(profile)

    fun suggestedBuildingName(id: String): String = when (id) {
        "warden_office" -> text("Bureau du directeur", "Warden's Office", "Büro des Direktors", "Müdür Ofisi", "Офис директора", "典狱长办公室", "Ufficio del Direttore")
        "lab", "laboratory" -> text("Laboratoire", "Laboratory", "Labor", "Laboratuvar", "Лаборатория", "实验室", "Laboratorio")
        "gate" -> text("Porte", "Gate", "Tor", "Kapı", "Ворота", "大门", "Cancello")
        "kitchen" -> text("Cuisine", "Kitchen", "Küche", "Mutfak", "Кухня", "厨房", "Cucina")
        "cell" -> text("Cellule", "Cell", "Zelle", "Hücre", "Камера", "牢房", "Cella")
        "factory" -> text("Usine", "Factory", "Fabrik", "Fabrika", "Завод", "工厂", "Fabbrica")
        "utility_room" -> text("Salle utilitaire", "Utility Room", "Geräteraum", "Malzeme Odası", "Подсобное помещение", "杂物间", "Locale attrezzi")
        "guard_room" -> text("Salle de garde", "Guard Room", "Wachraum", "Nöbetçi Odası", "Караульная", "警卫室", "Sala di guardia")
        "warehouse" -> text("Entrepôt", "Inventory", "Lager", "Depo", "Склад", "仓库", "Magazzino")
        "supply_center" -> text("Centre de ravitaillement", "Supply Center", "Versorgungszentrum", "İkmal Merkezi", "Центр снабжения", "补给中心", "Centro rifornimenti")
        "shower_room_1" -> text("Salle de douche 1", "Shower Room 1", "Duschraum 1", "Duş Odası 1", "Душевая 1", "淋浴间 1", "Sala docce 1")
        "laundry" -> text("Buanderie", "Laundry", "Wäscherei", "Çamaşırhane", "Прачечная", "洗衣房", "Lavanderia")
        "playground" -> text("Terrain de jeu", "Playground", "Spielplatz", "Oyun alanı", "Игровая площадка", "游乐场", "Parco giochi")
        "shower_room" -> text("Salle de douche", "Shower Room", "Duschraum", "Duş Odası", "Душевая", "淋浴间", "Sala docce")
        else -> id
    }

    // Refresh only automatically generated objectives. OCR resource observations are
    // persisted by the approved-capture pipeline, never by opening or editing the Coach.
    val loadedForRefresh = profileLoaded
    LaunchedEffect(profileId, loadedForRefresh) {
        if (!loadedForRefresh) return@LaunchedEffect
        try {
            val now = System.currentTimeMillis()
            var objectivesChanged = false
            val persistedProfile = ProgressionProfileStore.update(context, profileId) { latest ->
                val withAutomaticObjectives = addConfirmedBuildingObjectivesAutomatically(latest, now)
                objectivesChanged = withAutomaticObjectives.objectives != latest.objectives
                if (!objectivesChanged) {
                    latest
                } else {
                    withAutomaticObjectives.copy(
                        updatedAtEpochMillis = maxOf(now, latest.updatedAtEpochMillis)
                    )
                }
            }
            profile = persistedProfile
            if (objectivesChanged) {
                statusMessage = text(
                    fr = "Objectifs confirmés ajoutés automatiquement.",
                    en = "Confirmed objectives added automatically.",
                    de = "Bestätigte Ziele automatisch hinzugefügt.",
                    tr = "Onaylanan hedefler otomatik eklendi.",
                    ru = "Подтверждённые цели добавлены автоматически.",
                    zh = "已自动添加已确认的目标。",
                    it = "Obiettivi confermati aggiunti automaticamente."
                )
            }
            // Notify observers only after the refresh transaction and UI state update succeed.
            onRefreshCompleted?.invoke()
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            statusMessage = when (language) {
                AppLanguage.FR -> "Actualisation du Coach impossible. Les données précédentes sont conservées."
                AppLanguage.EN -> "Coach refresh failed. Previous data remains intact."
                AppLanguage.DE -> "Coach-Aktualisierung fehlgeschlagen. Vorherige Daten bleiben erhalten."
                AppLanguage.TR -> "Koç güncellenemedi. Önceki veriler korundu."
                AppLanguage.RU -> "Не удалось обновить помощника. Прежние данные сохранены."
                AppLanguage.ZH -> "助手更新失败，原有数据已保留。"
                AppLanguage.IT -> "Aggiornamento del Coach non riuscito. I dati precedenti sono stati conservati."
            }
        }
    }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        item {
            Text(
                text(fr = "Coach de progression", en = "Progression coach", de = "Fortschrittscoach",
                    tr = "İlerleme koçu", ru = "Помощник прогресса", zh = "成长助手", it = "Coach di progressione"),
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                text(fr = "Profil local : les objectifs et valeurs confirmées restent sur cet appareil.",
                    en = "Local profile: goals and confirmed values stay on this device.",
                    de = "Lokales Profil: Ziele und bestätigte Werte bleiben auf diesem Gerät.",
                    tr = "Yerel profil: hedefler ve onaylanan değerler bu cihazda kalır.",
                    ru = "Локальный профиль: цели и подтверждённые значения хранятся на устройстве.",
                    zh = "本地档案：目标和已确认的数据保存在此设备上。",
                    it = "Profilo locale: obiettivi e valori confermati restano su questo dispositivo."),
                style = MaterialTheme.typography.bodySmall
            )
        }
        if (profileLoaded) {
            item {
                val pendingCoachReviews = automaticSuggestions.count { !it.levelConfirmed }
                NordicPanelCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        Text(
                            text(fr = "Pilotage du Coach", en = "Coach overview", de = "Coach-Übersicht",
                                tr = "Koç özeti", ru = "Обзор помощника", zh = "助手概览", it = "Panoramica Coach"),
                            style = MaterialTheme.typography.titleMedium
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(profile.objectives.size.toString(), style = MaterialTheme.typography.titleLarge)
                                Text(text(fr = "Objectifs", en = "Goals", de = "Ziele", tr = "Hedefler",
                                    ru = "Цели", zh = "目标", it = "Obiettivi"), style = MaterialTheme.typography.labelSmall)
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(automaticSuggestions.size.toString(), style = MaterialTheme.typography.titleLarge)
                                Text(text(fr = "Suggestions", en = "Suggestions", de = "Vorschläge", tr = "Öneriler",
                                    ru = "Предложения", zh = "建议", it = "Suggerimenti"), style = MaterialTheme.typography.labelSmall)
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(pendingCoachReviews.toString(), style = MaterialTheme.typography.titleLarge)
                                Text(text(fr = "À confirmer", en = "To confirm", de = "Zu bestätigen", tr = "Onaylanacak",
                                    ru = "На проверку", zh = "待确认", it = "Da confermare"), style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        Text(
                            text(fr = "Priorité maintenant : ", en = "Current priority: ", de = "Aktuelle Priorität: ",
                                tr = "Şu anki öncelik: ", ru = "Текущий приоритет: ", zh = "当前优先事项：", it = "Priorità attuale: ") +
                                progressionCoachPriorityMessage(language, pendingCoachReviews, profile.objectives.size),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        }
        if (automaticSuggestions.isNotEmpty()) {
            item {
                NordicPanelCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text(fr = "Objectifs proposés automatiquement",
                                en = "Automatic Coach suggestions", de = "Automatische Coach-Vorschläge",
                                tr = "Otomatik Koç önerileri", ru = "Автоматические предложения помощника",
                                zh = "成长助手自动建议", it = "Suggerimenti automatici del Coach"),
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text(fr = "Le Coach utilise les niveaux reconnus et les coûts documentés. Vérifie chaque niveau détecté avant de l'enregistrer.",
                                en = "The Coach uses recognized levels and documented costs. Check each detected level before saving it.",
                                de = "Der Coach nutzt erkannte Level und dokumentierte Kosten. Prüfe jedes erkannte Level vor dem Speichern.",
                                tr = "Koç, tanınan seviyeleri ve belgelenmiş maliyetleri kullanır. Kaydetmeden önce algılanan seviyeyi kontrol et.",
                                ru = "Помощник использует распознанные уровни и документированные затраты. Проверьте каждый уровень перед сохранением.",
                                zh = "助手根据识别等级和已记录费用提出建议。保存前请核对识别到的等级。",
                                it = "Il Coach usa i livelli riconosciuti e i costi documentati. Verifica ogni livello rilevato prima di salvarlo."),
                            style = MaterialTheme.typography.bodySmall
                        )
                        automaticSuggestions.forEach { suggestion ->
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                val name = suggestedBuildingName(suggestion.buildingId)
                                Text("$name · ${suggestion.currentLevel} → ${suggestion.targetLevel}",
                                    style = MaterialTheme.typography.titleSmall)
                                Text(
                                    if (suggestion.levelConfirmed)
                                        text(fr = "Niveau actuel confirmé.", en = "Current level confirmed.",
                                            de = "Aktuelles Level bestätigt.", tr = "Mevcut seviye doğrulandı.",
                                            ru = "Текущий уровень подтверждён.", zh = "当前等级已确认。",
                                            it = "Livello attuale confermato.")
                                    else
                                        text(fr = "Niveau détecté par capture : vérification nécessaire.",
                                            en = "Level detected from capture: verification required.",
                                            de = "Level aus Aufnahme erkannt: Überprüfung erforderlich.",
                                            tr = "Ekran görüntüsünden algılanan seviye: doğrulama gerekli.",
                                            ru = "Уровень распознан по снимку: требуется проверка.",
                                            zh = "截图识别到的等级：需要核对。",
                                            it = "Livello rilevato dalla schermata: verifica necessaria."),
                                    style = MaterialTheme.typography.bodySmall
                                )
                                if (suggestion.levelConfirmed) {
                                    Text(
                                        text(fr = "Objectif ajouté automatiquement.",
                                            en = "Objective added automatically.",
                                            de = "Ziel automatisch hinzugefügt.",
                                            tr = "Hedef otomatik eklendi.",
                                            ru = "Цель добавлена автоматически.",
                                            zh = "目标已自动添加。",
                                            it = "Obiettivo aggiunto automaticamente."),
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                } else {
                                    Button(enabled = profileLoaded, onClick = {
                                        screenScope.launch {
                                            val now = System.currentTimeMillis()
                                            val objective = ProgressionObjective(
                                                id = "building-${canonicalProgressionBuildingId(suggestion.buildingId)}-${suggestion.targetLevel}",
                                                domain = ProgressionDomain.BUILDING,
                                                targetId = suggestion.buildingId,
                                                targetLevel = suggestion.targetLevel,
                                                createdAtEpochMillis = now
                                            )
                                            try {
                                                // Confirm against the latest durable profile, not the
                                                // possibly stale Compose snapshot. This preserves OCR
                                                // history and any concurrent resource/objective refresh.
                                                val saved = ProgressionProfileStore.update(context, profileId) { latest ->
                                                    val confirmed = latest.recordManualLevelValue(
                                                        suggestion.buildingId, suggestion.currentLevel, now
                                                    )
                                                    confirmed.copy(
                                                        objectives = upsertProgressionObjective(confirmed.objectives, objective),
                                                        updatedAtEpochMillis = maxOf(now, latest.updatedAtEpochMillis)
                                                    )
                                                }
                                                profile = saved
                                                statusMessage = text(fr = "Niveau vérifié et objectif enregistré.",
                                                    en = "Level verified and goal saved.", de = "Level bestätigt und Ziel gespeichert.",
                                                    tr = "Seviye doğrulandı ve hedef kaydedildi.",
                                                    ru = "Уровень подтверждён, цель сохранена.",
                                                    zh = "等级已确认，目标已保存。", it = "Livello verificato e obiettivo salvato.")
                                            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                                                throw cancelled
                                            } catch (error: Exception) {
                                                statusMessage = when (language) {
                                                    AppLanguage.FR -> "Échec de l'enregistrement. Les données précédentes restent conservées."
                                                    AppLanguage.EN -> "Save failed. Previous data remains intact."
                                                    AppLanguage.DE -> "Speichern fehlgeschlagen. Die bisherigen Daten bleiben erhalten."
                                                    AppLanguage.TR -> "Kaydetme başarısız. Önceki veriler korunuyor."
                                                    AppLanguage.RU -> "Не удалось сохранить. Прежние данные сохранены."
                                                    AppLanguage.ZH -> "保存失败，原有数据保持不变。"
                                                    AppLanguage.IT -> "Salvataggio non riuscito. I dati precedenti sono stati mantenuti."
                                                }
                                            }
                                        }
                                    }) {
                                        Text(text(fr = "Confirmer le niveau et créer l'objectif",
                                            en = "Confirm level and create goal", de = "Level bestätigen und Ziel erstellen",
                                            tr = "Seviyeyi doğrula ve hedef oluştur", ru = "Подтвердить уровень и создать цель",
                                            zh = "确认等级并创建目标", it = "Conferma il livello e crea l'obiettivo"))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        item {
            NordicPanelCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(text(fr = "Nouvel objectif", en = "New goal", de = "Neues Ziel", tr = "Yeni hedef", ru = "Новая цель", zh = "新目标", it = "Nuovo obiettivo"),
                        style = MaterialTheme.typography.titleMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(progressionDomains) { domain ->
                            FilterChip(
                                selected = selectedDomain == domain,
                                onClick = {
                                    if (shouldResetProgressionTargetInputs(selectedDomain, domain)) {
                                        // A level entered for one game system must never be reused
                                        // accidentally after switching to another Coach domain.
                                        targetId = ""
                                        currentLevel = ""
                                        targetLevel = ""
                                    }
                                    selectedDomain = domain
                                },
                                label = { Text(progressionLabel(domain, language)) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = targetId,
                        onValueChange = { targetId = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(text(fr = "Identifiant / nom", en = "ID / name", de = "ID / Name", tr = "Kimlik / ad", ru = "ID / название", zh = "标识 / 名称", it = "ID / nome")) },
                        singleLine = true
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = currentLevel, onValueChange = { currentLevel = it.filter(Char::isDigit) },
                            modifier = Modifier.weight(1f), singleLine = true,
                            label = { Text(text(fr = "Niveau actuel", en = "Current level", de = "Aktuelles Level", tr = "Mevcut seviye", ru = "Текущий уровень", zh = "当前等级", it = "Livello attuale")) }
                        )
                        OutlinedTextField(
                            value = targetLevel, onValueChange = { targetLevel = it.filter(Char::isDigit) },
                            modifier = Modifier.weight(1f), singleLine = true,
                            label = { Text(text(fr = "Niveau cible", en = "Target level", de = "Ziel-Level", tr = "Hedef seviye", ru = "Целевой уровень", zh = "目标等级", it = "Livello obiettivo")) }
                        )
                    }
                    Button(
                        enabled = profileLoaded,
                        onClick = {
                            val target = targetLevel.toIntOrNull()
                            val current = currentLevel.toIntOrNull()
                            if (targetId.isNotBlank() && target != null && current != null && target > current) {
                                val selectedDomainAtSubmit = selectedDomain
                                val targetIdAtSubmit = targetId.trim()
                                val id = "${selectedDomainAtSubmit.name.lowercase()}-${targetIdAtSubmit.lowercase()}-$target"
                                val now = System.currentTimeMillis()
                                screenScope.launch {
                                    val saved = persistLatestProfileChange(
                                        transform = { latest ->
                                            val withLevel = latest.recordManualLevelValue(
                                                targetIdAtSubmit, current, now
                                            )
                                            withLevel.copy(
                                                objectives = upsertProgressionObjective(
                                                    withLevel.objectives,
                                                    ProgressionObjective(
                                                        id, selectedDomainAtSubmit, targetIdAtSubmit, target,
                                                        createdAtEpochMillis = now
                                                    )
                                                ),
                                            )
                                        },
                                        successMessage = text(fr = "Objectif enregistré.", en = "Goal saved.", de = "Ziel gespeichert.",
                                            tr = "Hedef kaydedildi.", ru = "Цель сохранена.", zh = "目标已保存。", it = "Obiettivo salvato.")
                                    )
                                    if (saved) {
                                        currentLevel = ""
                                        targetLevel = ""
                                    }
                                }
                            } else {
                                statusMessage = text(fr = "Indique un niveau cible supérieur au niveau actuel.",
                                    en = "Enter a target level higher than the current level.",
                                    de = "Das Ziel-Level muss höher als das aktuelle Level sein.",
                                    tr = "Hedef seviye mevcut seviyeden yüksek olmalı.",
                                    ru = "Целевой уровень должен быть выше текущего.",
                                    zh = "目标等级必须高于当前等级。",
                                    it = "Il livello obiettivo deve essere superiore a quello attuale.")
                            }
                        }
                    ) {
                        Text(text(fr = "Enregistrer l’objectif", en = "Save goal", de = "Ziel speichern",
                            tr = "Hedefi kaydet", ru = "Сохранить цель", zh = "保存目标", it = "Salva obiettivo"))
                    }
                    if (statusMessage.isNotBlank()) Text(statusMessage, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        item {
            Text(text(fr = "Objectifs enregistrés", en = "Saved goals", de = "Gespeicherte Ziele",
                tr = "Kaydedilen hedefler", ru = "Сохранённые цели", zh = "已保存目标", it = "Obiettivi salvati"),
                style = MaterialTheme.typography.titleMedium)
        }
        if (profile.objectives.isEmpty()) {
            item {
                Text(text(fr = "Aucun objectif pour le moment.", en = "No goals yet.", de = "Noch keine Ziele.",
                    tr = "Henüz hedef yok.", ru = "Пока нет целей.", zh = "暂无目标。", it = "Nessun obiettivo."),
                    style = MaterialTheme.typography.bodySmall)
            }
        } else {
            items(profile.objectives.size) { index ->
                val goal = profile.objectives[index]
                NordicPanelCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Text("${progressionLabel(goal.domain, language)} · ${goal.targetId}",
                            style = MaterialTheme.typography.titleSmall)
                        val savedCurrentLevel = profile.confirmedLevel(goal.targetId)
                        val goalProgress = progressionGoalProgress(savedCurrentLevel, goal.targetLevel)
                        Text(text(
                            fr = "Niveau actuel : ${savedCurrentLevel?.toString() ?: "inconnu"} · Cible : ${goal.targetLevel}",
                            en = "Current level: ${savedCurrentLevel?.toString() ?: "unknown"} · Target: ${goal.targetLevel}",
                            de = "Aktuelles Level: ${savedCurrentLevel?.toString() ?: "unbekannt"} · Ziel: ${goal.targetLevel}",
                            tr = "Mevcut seviye: ${savedCurrentLevel?.toString() ?: "bilinmiyor"} · Hedef: ${goal.targetLevel}",
                            ru = "Текущий уровень: ${savedCurrentLevel?.toString() ?: "неизвестно"} · Цель: ${goal.targetLevel}",
                            zh = "当前等级：${savedCurrentLevel?.toString() ?: "未知"} · 目标：${goal.targetLevel}",
                            it = "Livello attuale: ${savedCurrentLevel?.toString() ?: "sconosciuto"} · Obiettivo: ${goal.targetLevel}"
                        ))
                        if (goalProgress != null) {
                            LinearProgressIndicator(progress = goalProgress, modifier = Modifier.fillMaxWidth())
                            val progressPercent = (goalProgress * 100).toInt()
                            Text(text(fr = if (savedCurrentLevel!! >= goal.targetLevel) "Objectif atteint · $progressPercent %" else "Progression · $progressPercent %",
                                en = if (savedCurrentLevel!! >= goal.targetLevel) "Goal reached · $progressPercent%" else "Progress · $progressPercent%",
                                de = if (savedCurrentLevel!! >= goal.targetLevel) "Ziel erreicht · $progressPercent %" else "Fortschritt · $progressPercent %",
                                tr = if (savedCurrentLevel!! >= goal.targetLevel) "Hedef tamamlandı · $progressPercent%" else "İlerleme · $progressPercent%",
                                ru = if (savedCurrentLevel!! >= goal.targetLevel) "Цель достигнута · $progressPercent%" else "Прогресс · $progressPercent%",
                                zh = if (savedCurrentLevel!! >= goal.targetLevel) "目标已达成 · $progressPercent%" else "进度 · $progressPercent%",
                                it = if (savedCurrentLevel!! >= goal.targetLevel) "Obiettivo raggiunto · $progressPercent%" else "Avanzamento · $progressPercent%"),
                                style = MaterialTheme.typography.labelMedium)
                        } else {
                            Text(text(fr = "Progression indisponible : confirme le niveau actuel.",
                                en = "Progress unavailable: confirm the current level.",
                                de = "Fortschritt nicht verfügbar: Bestätige das aktuelle Level.",
                                tr = "İlerleme kullanılamıyor: mevcut seviyeyi doğrula.",
                                ru = "Прогресс недоступен: подтвердите текущий уровень.",
                                zh = "进度暂不可用：请确认当前等级。",
                                it = "Avanzamento non disponibile: conferma il livello attuale."),
                                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (goal.isPrimary) Text(text(fr = "Objectif principal", en = "Primary goal", de = "Hauptziel",
                            tr = "Ana hedef", ru = "Основная цель", zh = "主要目标", it = "Obiettivo principale"),
                            color = MaterialTheme.colorScheme.primary)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(enabled = profileLoaded, onClick = {
                                screenScope.launch {
                                    persistLatestProfileChange(
                                        transform = { latest ->
                                            latest.copy(
                                                objectives = selectPrimaryProgressionObjective(latest.objectives, goal.id)
                                            )
                                        },
                                        successMessage = text(fr = "Objectif principal mis à jour.", en = "Primary goal updated.",
                                            de = "Hauptziel aktualisiert.", tr = "Ana hedef güncellendi.",
                                            ru = "Основная цель обновлена.", zh = "主要目标已更新。",
                                            it = "Obiettivo principale aggiornato.")
                                    )
                                }
                            }) {
                                Text(text(fr = "Principal", en = "Make primary", de = "Als Hauptziel", tr = "Ana yap",
                                    ru = "Сделать главной", zh = "设为主要目标", it = "Imposta principale"))
                            }
                            Button(enabled = profileLoaded, onClick = {
                                screenScope.launch {
                                    persistLatestProfileChange(
                                        transform = { latest ->
                                            dismissProgressionObjective(latest, goal.id)
                                        },
                                        successMessage = text(fr = "Objectif supprimé.", en = "Goal deleted.",
                                            de = "Ziel gelöscht.", tr = "Hedef silindi.",
                                            ru = "Цель удалена.", zh = "目标已删除。",
                                            it = "Obiettivo eliminato.")
                                    )
                                }
                            }) {
                                Text(text(fr = "Supprimer", en = "Delete", de = "Löschen", tr = "Sil", ru = "Удалить", zh = "删除", it = "Elimina"))
                            }
                        }
                    }
                }
            }
        }

        if (supportedBuildingGoals.size > 1 && supportedBuildingGoal == null) {
            item {
                Text(
                    text(fr = "Plusieurs objectifs de bâtiments sont définis. Marque celui à calculer comme objectif principal pour éviter un choix automatique.",
                        en = "Several building objectives are set. Mark the one to calculate as the primary objective to avoid an automatic choice.",
                        de = "Mehrere Gebäudeziele sind festgelegt. Markiere das zu berechnende Ziel als Hauptziel, damit keines automatisch ausgewählt wird.",
                        tr = "Birden fazla bina hedefi var. Otomatik seçim yapılmaması için hesaplanacak hedefi birincil olarak işaretle.",
                        ru = "Задано несколько целей по зданиям. Отметьте нужную цель основной, чтобы не выбирать её автоматически.",
                        zh = "已设置多个建筑目标。请将要计算的目标设为主要目标，避免自动选择。",
                        it = "Sono presenti più obiettivi edificio. Contrassegna come principale quello da calcolare per evitare una scelta automatica."),
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        if (supportedBuildingGoal != null) {
            item {
                NordicPanelCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(text(fr = "Calculateur : $buildingDisplayName", en = "$buildingDisplayName calculator",
                            de = "$buildingDisplayName-Rechner", tr = "$buildingDisplayName hesaplayıcısı",
                            ru = "Калькулятор: $buildingDisplayName", zh = "$buildingDisplayName 计算器",
                            it = "Calcolatore: $buildingDisplayName"), style = MaterialTheme.typography.titleMedium)
                        Text(text(fr = "Référence communautaire LOJ Wiki · consultée le 25/11/2026 · temps de base sans bonus.",
                            en = "LOJ Wiki community reference · checked 25/11/2026 · base time before bonuses.",
                            de = "Community-Referenz LOJ Wiki · geprüft am 25.11.2026 · Grundzeit ohne Boni.",
                            tr = "LOJ Wiki topluluk kaynağı · 25.11.2026 tarihinde kontrol edildi · bonuslar hariç temel süre.",
                            ru = "Сообщество LOJ Wiki · проверено 25.11.2026 · базовое время без бонусов.",
                            zh = "LOJ Wiki 社区参考数据 · 2026/11/25 核对 · 不含加成的基础时间。",
                            it = "Riferimento community LOJ Wiki · verificato il 25/11/2026 · tempo base senza bonus."),
                            style = MaterialTheme.typography.bodySmall)
                        if (buildingCurrentLevel == null) {
                            Text(text(fr = "Niveau actuel non confirmé : renseigne-le dans l’objectif.",
                                en = "Current level is not confirmed: enter it in the goal.",
                                de = "Das aktuelle Level ist nicht bestätigt: Gib es im Ziel ein.",
                                tr = "Mevcut seviye doğrulanmadı: hedefe gir.",
                                ru = "Текущий уровень не подтверждён: укажи его в цели.",
                                zh = "当前等级尚未确认，请在目标中填写。",
                                it = "Il livello attuale non è confermato: inseriscilo nell'obiettivo."),
                                style = MaterialTheme.typography.bodySmall)
                        } else if (supportedBuildingGoal.targetLevel <= buildingCurrentLevel) {
                            Text(text(fr = "Objectif déjà atteint.", en = "Target already reached.", de = "Ziel bereits erreicht.",
                                tr = "Hedefe ulaşıldı.", ru = "Цель уже достигнута.", zh = "目标已达成。",
                                it = "Obiettivo già raggiunto."), style = MaterialTheme.typography.bodySmall)
                        } else if (supportedBuildingGoal.targetLevel > buildingMaxLevel) {
                            Text(text(fr = "Les données sourcées disponibles couvrent ce bâtiment jusqu’au niveau $buildingMaxLevel seulement. Les coûts suivants restent inconnus et ne sont pas estimés.",
                                en = "Sourced data currently covers this building only through level $buildingMaxLevel. Later costs remain unknown and are not estimated.",
                                de = "Belegte Daten decken dieses Gebäude nur bis Level $buildingMaxLevel ab. Weitere Kosten sind unbekannt.",
                                tr = "Kaynaklı veriler bu binayı yalnızca $buildingMaxLevel. seviyeye kadar kapsar. Sonraki maliyetler bilinmiyor.",
                                ru = "Источники содержат данные по этому зданию только до уровня $buildingMaxLevel. Дальнейшие затраты неизвестны.",
                                zh = "有来源的数据仅覆盖此建筑至 $buildingMaxLevel 级，之后费用未知，不作估算。",
                                it = "I dati documentati coprono questo edificio solo fino al livello $buildingMaxLevel. I costi successivi restano sconosciuti."),
                                style = MaterialTheme.typography.bodySmall)
                        } else {
                            val catalogRows = buildingCatalog
                                .filter { it.step.toLevel > buildingCurrentLevel && it.step.toLevel <= supportedBuildingGoal.targetLevel }
                            // Unconfirmed, insufficient, or unparsed catalogue prerequisites
                            // are passed into the calculator as unresolved dependencies.
                            val steps = gateCatalogStepsByProfile(catalogRows, profile)
                            // Feed the calculator only values selected by the profile's
                            // provenance policy: manual overrides and validated captures.
                            // Raw OCR rows may contain uncertain or conflicting values.
                            val normalizedStocks = profile.calculatorResourceStocks()
                            val plan = ProgressionCoach.calculate(steps, normalizedStocks)
                            val prerequisiteSummary = catalogRows.flatMap { it.prerequisiteNotes }.distinct()
                            if (prerequisiteSummary.isNotEmpty()) {
                                Text(text(fr = "Prérequis : ${prerequisiteSummary.joinToString()}",
                                    en = "Prerequisites: ${prerequisiteSummary.joinToString()}",
                                    de = "Voraussetzungen: ${prerequisiteSummary.joinToString()}",
                                    tr = "Ön koşullar: ${prerequisiteSummary.joinToString()}",
                                    ru = "Требования: ${prerequisiteSummary.joinToString()}",
                                    zh = "前置条件：${prerequisiteSummary.joinToString()}",
                                    it = "Prerequisiti: ${prerequisiteSummary.joinToString()}"),
                                    style = MaterialTheme.typography.bodySmall)
                            }
                            if (catalogRows.any { it.structuredPrerequisites.size < it.prerequisiteNotes.size }) {
                                Text(
                                    text = progressionPrerequisiteDisclaimer(language),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(text(fr = "$buildingDisplayName : $buildingCurrentLevel → ${supportedBuildingGoal.targetLevel}",
                                en = "$buildingDisplayName: $buildingCurrentLevel → ${supportedBuildingGoal.targetLevel}",
                                de = "$buildingDisplayName: $buildingCurrentLevel → ${supportedBuildingGoal.targetLevel}",
                                tr = "$buildingDisplayName: $buildingCurrentLevel → ${supportedBuildingGoal.targetLevel}",
                                ru = "$buildingDisplayName: $buildingCurrentLevel → ${supportedBuildingGoal.targetLevel}",
                                zh = "$buildingDisplayName：$buildingCurrentLevel → ${supportedBuildingGoal.targetLevel}",
                                it = "$buildingDisplayName: $buildingCurrentLevel → ${supportedBuildingGoal.targetLevel}"))
                            Text(text(fr = "Détail des étapes", en = "Step-by-step costs", de = "Kosten je Stufe",
                                tr = "Aşama maliyetleri", ru = "Стоимость каждого этапа", zh = "逐级费用", it = "Costi per livello"),
                                style = MaterialTheme.typography.titleSmall)
                            plan.steps.forEach { step ->
                                val stepCosts = step.costs.joinToString(" · ") { cost ->
                                    val resourceLabel = when (canonicalProgressionResourceId(cost.resourceId)) {
                                        "food" -> text("Nourriture", "Food", "Nahrung", "Yiyecek", "Еда", "食物", "Cibo")
                                        "wood" -> text("Bois", "Wood", "Holz", "Odun", "Дерево", "木材", "Legno")
                                        "steel" -> text("Acier", "Steel", "Stahl", "Çelik", "Сталь", "钢材", "Acciaio")
                                        "gasoline" -> text("Essence", "Gasoline", "Benzin", "Benzin", "Бензин", "汽油", "Benzina")
                                        "gold" -> text("Argent", "Cash", "Bargeld", "Nakit", "Наличные", "现金", "Contanti")
                                        "diamonds" -> text("Diamants", "Diamonds", "Diamanten", "Elmas", "Алмазы", "钻石", "Diamanti")
                                        else -> cost.resourceId
                                    }
                                    "$resourceLabel ${progressionNumberFormat(language).format(cost.quantity)}"
                                }
                                val stepIsBlocked = step.id in plan.blockedStepIds || step.id in plan.cyclicStepIds
                                if (stepIsBlocked) {
                                    Text(text(fr = "Niv. ${step.fromLevel} → ${step.toLevel} : coûts masqués tant que le prérequis n’est pas confirmé.",
                                        en = "Lv. ${step.fromLevel} → ${step.toLevel}: costs hidden until prerequisites are confirmed.",
                                        de = "Lvl. ${step.fromLevel} → ${step.toLevel}: Kosten verborgen, bis Voraussetzungen bestätigt sind.",
                                        tr = "Sv. ${step.fromLevel} → ${step.toLevel}: ön koşullar doğrulanana kadar maliyetler gizli.",
                                        ru = "Ур. ${step.fromLevel} → ${step.toLevel}: стоимость скрыта до подтверждения требований.",
                                        zh = "等级 ${step.fromLevel} → ${step.toLevel}：确认前置条件前隐藏费用。",
                                        it = "Liv. ${step.fromLevel} → ${step.toLevel}: costi nascosti finché i prerequisiti non sono confermati."),
                                        style = MaterialTheme.typography.bodySmall)
                                    Text(
                                        text(fr = "BLOQUÉ — prérequis absent, insuffisant ou non confirmé.",
                                            en = "BLOCKED — prerequisite missing, insufficient or unconfirmed.",
                                            de = "GESPERRT — Voraussetzung fehlt, ist unzureichend oder unbestätigt.",
                                            tr = "ENGELLENDİ — ön koşul eksik, yetersiz veya doğrulanmamış.",
                                            ru = "ЗАБЛОКИРОВАНО — требование отсутствует, недостаточно или не подтверждено.",
                                            zh = "已阻止 — 前置条件缺失、不足或未确认。",
                                            it = "BLOCCATO — prerequisito mancante, insufficiente o non confermato."),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                } else {
                                    Text(text(fr = "Niv. ${step.fromLevel} → ${step.toLevel} : $stepCosts",
                                        en = "Lv. ${step.fromLevel} → ${step.toLevel}: $stepCosts",
                                        de = "Lvl. ${step.fromLevel} → ${step.toLevel}: $stepCosts",
                                        tr = "Sv. ${step.fromLevel} → ${step.toLevel}: $stepCosts",
                                        ru = "Ур. ${step.fromLevel} → ${step.toLevel}: $stepCosts",
                                        zh = "等级 ${step.fromLevel} → ${step.toLevel}：$stepCosts",
                                        it = "Liv. ${step.fromLevel} → ${step.toLevel}: $stepCosts"),
                                        style = MaterialTheme.typography.bodySmall)
                                }
                                val catalogRow = catalogRows.firstOrNull { it.step.id == step.id }
                                catalogRow?.prerequisiteNotes?.takeIf { it.isNotEmpty() }?.let { prerequisites ->
                                    Text(text(fr = "Prérequis : ${prerequisites.joinToString()}",
                                        en = "Prerequisites: ${prerequisites.joinToString()}",
                                        de = "Voraussetzungen: ${prerequisites.joinToString()}",
                                        tr = "Ön koşullar: ${prerequisites.joinToString()}",
                                        ru = "Требования: ${prerequisites.joinToString()}",
                                        zh = "前置条件：${prerequisites.joinToString()}",
                                        it = "Prerequisiti: ${prerequisites.joinToString()}"),
                                        style = MaterialTheme.typography.labelSmall)
                                }
                                catalogRow?.let { row ->
                                    evaluateProgressionPrerequisites(row.structuredPrerequisites, profile).forEach { check ->
                                        val requirement = "${suggestedBuildingName(check.prerequisite.buildingId)} Lv.${check.prerequisite.minimumLevel}"
                                        val statusText = when (check.state) {
                                            ProgressionPrerequisiteState.SATISFIED -> text(
                                                "Confirmé : ${check.confirmedLevel}",
                                                "Confirmed: ${check.confirmedLevel}",
                                                "Bestätigt: ${check.confirmedLevel}",
                                                "Doğrulandı: ${check.confirmedLevel}",
                                                "Подтверждено: ${check.confirmedLevel}",
                                                "已确认：${check.confirmedLevel}",
                                                "Confermato: ${check.confirmedLevel}")
                                            ProgressionPrerequisiteState.BELOW_REQUIRED -> text(
                                                "Insuffisant : niveau ${check.confirmedLevel} / ${check.prerequisite.minimumLevel}",
                                                "Below requirement: level ${check.confirmedLevel} / ${check.prerequisite.minimumLevel}",
                                                "Nicht ausreichend: Level ${check.confirmedLevel} / ${check.prerequisite.minimumLevel}",
                                                "Yetersiz: seviye ${check.confirmedLevel} / ${check.prerequisite.minimumLevel}",
                                                "Недостаточно: уровень ${check.confirmedLevel} / ${check.prerequisite.minimumLevel}",
                                                "未达标：等级 ${check.confirmedLevel} / ${check.prerequisite.minimumLevel}",
                                                "Insufficiente: livello ${check.confirmedLevel} / ${check.prerequisite.minimumLevel}")
                                            ProgressionPrerequisiteState.UNKNOWN -> text(
                                                "À vérifier : niveau non confirmé",
                                                "Needs review: level not confirmed",
                                                "Zu prüfen: Level nicht bestätigt",
                                                "Kontrol edilmeli: seviye doğrulanmadı",
                                                "Требуется проверка: уровень не подтверждён",
                                                "待核实：等级尚未确认",
                                                "Da verificare: livello non confermato")
                                        }
                                        Text(
                                            text = "${requirement} — ${statusText}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (check.state != ProgressionPrerequisiteState.SATISFIED)
                                                MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                            plan.requirements.forEach { requirement ->
                                val label = when (requirement.resourceId) {
                                    "food" -> text("Nourriture", "Food", "Nahrung", "Yiyecek", "Еда", "食物", "Cibo")
                                    "wood" -> text("Bois", "Wood", "Holz", "Odun", "Дерево", "木材", "Legno")
                                    "steel" -> text("Acier", "Steel", "Stahl", "Çelik", "Сталь", "钢材", "Acciaio")
                                    "gasoline" -> text("Essence", "Gasoline", "Benzin", "Benzin", "Бензин", "汽油", "Benzina")
                                    else -> requirement.resourceId
                                }
                                val required = progressionNumberFormat(language).format(requirement.required)
                                val owned = requirement.ownedConfirmed?.let { progressionNumberFormat(language).format(it) }
                                val missing = requirement.missing?.let { progressionNumberFormat(language).format(it) }
                                Text(if (owned == null) "$label : $required · " +
                                    text("stock inconnu", "stock unknown", "Bestand unbekannt", "stok bilinmiyor", "запас неизвестен", "库存未知", "scorta sconosciuta")
                                    else "$label : $required · " +
                                    text("possédé", "owned", "vorhanden", "mevcut", "есть", "拥有", "disponibile") + " $owned · " +
                                    text("manque", "missing", "fehlen", "eksik", "не хватает", "缺少", "mancano") + " $missing")
                            }
                            plan.totalKnownDurationSeconds?.let { duration ->
                                Text(text(fr = "Temps de base : ${duration / 86400} j ${(duration % 86400) / 3600} h ${(duration % 3600) / 60} min",
                                    en = "Base time: ${duration / 86400} d ${(duration % 86400) / 3600} h ${(duration % 3600) / 60} min",
                                    de = "Grundzeit: ${duration / 86400} T ${(duration % 86400) / 3600} Std. ${(duration % 3600) / 60} Min.",
                                    tr = "Temel süre: ${duration / 86400} g ${(duration % 86400) / 3600} sa ${(duration % 3600) / 60} dk",
                                    ru = "Базовое время: ${duration / 86400} д ${(duration % 86400) / 3600} ч ${(duration % 3600) / 60} мин",
                                    zh = "基础时间：${duration / 86400} 天 ${(duration % 86400) / 3600} 小时 ${(duration % 3600) / 60} 分",
                                    it = "Tempo base: ${duration / 86400} g ${(duration % 86400) / 3600} h ${(duration % 3600) / 60} min"))
                            }
                            Text(text(fr = "Coûts issus d’une référence communautaire, non testés en direct dans le jeu. Vérifie les prérequis du Bureau du directeur avant l’amélioration.",
                                en = "Costs come from a community reference, not live in-game testing. Check Warden's Office prerequisites before upgrading.",
                                de = "Kosten aus Community-Referenz, nicht live im Spiel getestet. Voraussetzungen des Büros vor dem Upgrade prüfen.",
                                tr = "Maliyetler topluluk kaynağından alınmıştır, oyunda canlı test edilmemiştir. Yükseltmeden önce gereksinimleri kontrol et.",
                                ru = "Стоимость взята из сообщества, не проверена в игре. Перед улучшением проверь требования.",
                                zh = "费用来自社区参考，未经游戏内实时测试。升级前请确认典狱长办公室前置条件。",
                                it = "Costi da una fonte community, non testati in gioco. Verifica i prerequisiti prima di migliorare."),
                                style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
        item {
            Spacer(Modifier.height(4.dp))
            Text(text(fr = "Ressources connues", en = "Known resources", de = "Bekannte Ressourcen",
                tr = "Bilinen kaynaklar", ru = "Известные ресурсы", zh = "已知资源", it = "Risorse note"),
                style = MaterialTheme.typography.titleMedium)
            val rows = progressionResourceDisplayRows(profile)
            if (rows.isEmpty()) {
                Text(text(fr = "Aucune quantité disponible. Les valeurs à vérifier restent séparées des données utilisées.",
                    en = "No quantity available. Values needing review remain separate from active data.",
                    de = "Keine Menge verfügbar. Zu prüfende Werte bleiben von aktiven Daten getrennt.",
                    tr = "Kullanılabilir miktar yok. İncelenecek değerler etkin verilerden ayrı tutulur.",
                    ru = "Нет доступных количеств. Требующие проверки значения отделены от активных данных.",
                    zh = "暂无可用数量。待核实数值与有效数据分开保存。",
                    it = "Nessuna quantità disponibile. I valori da verificare restano separati dai dati attivi."),
                    style = MaterialTheme.typography.bodySmall)
            } else {
                rows.forEach { row ->
                    val sourceLabel = when (row.source) {
                        ProgressionResourceDisplaySource.MANUAL -> text(
                            "Manuelle", "Manual", "Manuell", "Manuel", "Вручную", "手动", "Manuale"
                        )
                        ProgressionResourceDisplaySource.OCR -> text(
                            "OCR validée", "Validated OCR", "Bestätigte OCR", "Doğrulanmış OCR",
                            "Проверенное OCR", "已验证 OCR", "OCR convalidato"
                        )
                        ProgressionResourceDisplaySource.REVIEW -> text(
                            "À vérifier", "Needs review", "Zu prüfen", "Kontrol edilmeli",
                            "Требует проверки", "待核实", "Da verificare"
                        )
                    }
                    Text("${row.resourceId}: ${row.quantity} · $sourceLabel")
                }
            }
        }
        item {
            Text(text(fr = "Les coûts et prérequis détaillés seront affichés quand les données du jeu seront sourcées et vérifiées. Aucun coût inconnu n’est estimé.",
                en = "Detailed costs and prerequisites will appear when game data is sourced and verified. Unknown costs are never estimated.",
                de = "Detaillierte Kosten und Voraussetzungen erscheinen nach Quellenprüfung. Unbekannte Kosten werden nicht geschätzt.",
                tr = "Ayrıntılı maliyetler ve ön koşullar, oyun verileri doğrulandığında gösterilir. Bilinmeyen maliyetler tahmin edilmez.",
                ru = "Подробные затраты и требования появятся после проверки данных. Неизвестные затраты не оцениваются.",
                zh = "游戏数据经来源核实后才显示详细成本和前置条件；不会估算未知成本。",
                it = "Costi e prerequisiti dettagliati appariranno quando i dati saranno verificati. I costi sconosciuti non vengono stimati."),
                style = MaterialTheme.typography.bodySmall)
        }
    }
}

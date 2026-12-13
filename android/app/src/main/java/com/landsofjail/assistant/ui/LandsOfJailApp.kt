package com.landsofjail.assistant.ui

/**
 * Startup storage recovery may handle corrupt local data, but must never turn
 * VM/runtime/linkage failures into an apparently empty profile set.
 */
/**
 * Coroutine storage operations must preserve cancellation as well as fatal
 * runtime/linkage failures; only ordinary data/storage errors are recoverable.
 */
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.landsofjail.assistant.capture.CapturedScreenPayload
import com.landsofjail.assistant.capture.CaptureInboxQuarantine
import com.landsofjail.assistant.capture.CaptureInboxValueParser
import com.landsofjail.assistant.capture.ScreenCaptureConsentActivity
import com.landsofjail.assistant.data.GeminiAssistantRepository
import com.landsofjail.assistant.data.GiftCodeRepository
import com.landsofjail.assistant.data.GiftCodeSnapshot
import com.landsofjail.assistant.data.SupabaseAuthRepository
import com.landsofjail.assistant.data.LegacyProfileMigration
import com.landsofjail.assistant.data.PlayerProfileBackupArchive
import com.landsofjail.assistant.data.BackupStorageCoordinator
import com.landsofjail.assistant.data.ProfileOwnershipStore
import com.landsofjail.assistant.data.ProfileOwnershipAdoption
import com.landsofjail.assistant.data.AdoptionResult
import com.landsofjail.assistant.data.AdoptionBlock
import com.landsofjail.assistant.model.*
import com.landsofjail.assistant.ocr.LandsOfJailOcrParser
import com.landsofjail.assistant.service.GameForegroundMonitorService
import com.landsofjail.assistant.service.UsageStatsDetector
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.io.FileOutputStream
import java.time.Instant
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

internal fun rethrowCancellationOrFatalAppStorageFailure(error: Throwable) {
    if (error is CancellationException ||
        error is VirtualMachineError ||
        error is ThreadDeath ||
        error is LinkageError
    ) {
        throw error
    }
}

internal fun rethrowFatalAppStorageFailure(error: Throwable) {
    if (error is VirtualMachineError || error is ThreadDeath || error is LinkageError) {
        throw error
    }
}

private enum class AssistantTab {
    TABLEAU, HEROS, ROBOTS, RESSOURCES, CONSEILS, CODES, IDEES, HISTORIQUE, PARAMETRES, ALLIANCE;

    fun titleFor(lang: AppLanguage): String = when (this) {
        TABLEAU -> when (lang) {
            AppLanguage.FR -> "Tableau"
            AppLanguage.TR -> "Ana Sayfa"
            AppLanguage.RU -> "Главная"
            AppLanguage.ZH -> "主页"
            AppLanguage.DE -> "Start"
            AppLanguage.EN -> "Home"
        }
        HEROS -> when (lang) {
            AppLanguage.FR -> "Héros"
            AppLanguage.TR -> "Kahraman"
            AppLanguage.RU -> "Герои"
            AppLanguage.ZH -> "英雄"
            AppLanguage.DE -> "Helden"
            AppLanguage.EN -> "Heroes"
        }
        ROBOTS -> when (lang) {
            AppLanguage.FR -> "Robots"
            AppLanguage.TR -> "Robotlar"
            AppLanguage.RU -> "Роботы"
            AppLanguage.ZH -> "机器人"
            AppLanguage.DE -> "Roboter"
            AppLanguage.EN -> "Robots"
        }
        RESSOURCES -> when (lang) {
            AppLanguage.FR -> "Ressources"
            AppLanguage.TR -> "Kaynaklar"
            AppLanguage.RU -> "Ресурсы"
            AppLanguage.ZH -> "资源"
            AppLanguage.DE -> "Ressourc."
            AppLanguage.EN -> "Resources"
        }
        CONSEILS -> when (lang) {
            AppLanguage.FR -> "Événements"
            AppLanguage.TR -> "Etkinlik"
            AppLanguage.RU -> "События"
            AppLanguage.ZH -> "活动"
            AppLanguage.DE -> "Events"
            AppLanguage.EN -> "Events"
        }
        CODES -> when (lang) {
            AppLanguage.FR -> "Codes"
            AppLanguage.TR -> "Kodlar"
            AppLanguage.RU -> "Коды"
            AppLanguage.ZH -> "兑换码"
            AppLanguage.DE -> "Codes"
            AppLanguage.EN -> "Codes"
        }
        IDEES -> when (lang) {
            AppLanguage.FR -> "Idées"
            AppLanguage.TR -> "Fikirler"
            AppLanguage.RU -> "Идеи"
            AppLanguage.ZH -> "建议"
            AppLanguage.DE -> "Ideen"
            AppLanguage.EN -> "Ideas"
        }
        HISTORIQUE -> when (lang) {
            AppLanguage.FR -> "Historique"
            AppLanguage.TR -> "Geçmiş"
            AppLanguage.RU -> "История"
            AppLanguage.ZH -> "记录"
            AppLanguage.DE -> "Verlauf"
            AppLanguage.EN -> "History"
        }
        PARAMETRES -> when (lang) {
            AppLanguage.FR -> "Paramètres"
            AppLanguage.TR -> "Ayarlar"
            AppLanguage.RU -> "Настройки"
            AppLanguage.ZH -> "设置"
            AppLanguage.DE -> "Einstellungen"
            AppLanguage.EN -> "Settings"
        }
        ALLIANCE -> when (lang) {
            AppLanguage.FR -> "Alliance"
            AppLanguage.TR -> "İttifak"
            AppLanguage.RU -> "Альянс"
            AppLanguage.ZH -> "联盟"
            AppLanguage.DE -> "Allianz"
            AppLanguage.EN -> "Alliance"
        }
    }
}

internal enum class ResourceSubTab {
    INVENTAIRE, BATIMENTS, FORTICLAD, FORTICLAD_LAB, HEROS_OBJETS, ROUTINE, PREPA_SVS, OBJECTIFS, EVENEMENTS;

    fun labelFor(lang: AppLanguage): String = when (this) {
        INVENTAIRE -> when (lang) {
            AppLanguage.FR -> "Inventaire"
            AppLanguage.TR -> "Envanter"
            AppLanguage.RU -> "Инвентарь"
            AppLanguage.ZH -> "库存"
            AppLanguage.DE -> "Inventar"
            AppLanguage.EN -> "Inventory"
        }
        BATIMENTS -> when (lang) {
            AppLanguage.FR -> "Calcul Bâtiments"
            AppLanguage.TR -> "Bina Hesabı"
            AppLanguage.RU -> "Кальк. зданий"
            AppLanguage.ZH -> "建筑计算"
            AppLanguage.DE -> "Gebäude"
            AppLanguage.EN -> "Buildings Calc"
        }
        FORTICLAD -> when (lang) {
            AppLanguage.FR -> "Forticlad FC1–10"
            AppLanguage.TR -> "Forticlad FC1–10"
            AppLanguage.RU -> "Forticlad FC1–10"
            AppLanguage.ZH -> "Forticlad FC1–10"
            AppLanguage.DE -> "Forticlad FC1–10"
            AppLanguage.EN -> "Forticlad FC1–10"
        }
        FORTICLAD_LAB -> when (lang) {
            AppLanguage.FR -> "Laboratoire"
            AppLanguage.TR -> "Laboratuvar"
            AppLanguage.RU -> "Лаборатория"
            AppLanguage.ZH -> "实验室"
            AppLanguage.DE -> "Labor"
            AppLanguage.EN -> "Lab"
        }
        HEROS_OBJETS -> when (lang) {
            AppLanguage.FR -> "Calcul Héros"
            AppLanguage.TR -> "Kahraman Hesabı"
            AppLanguage.RU -> "Кальк. героев"
            AppLanguage.ZH -> "英雄计算"
            AppLanguage.DE -> "Helden-Rechner"
            AppLanguage.EN -> "Hero Calc"
        }
        ROUTINE -> when (lang) {
            AppLanguage.FR -> "Routine Hors-Jeu"
            AppLanguage.TR -> "Çevrimdışı Rutin"
            AppLanguage.RU -> "Авто-таймеры"
            AppLanguage.ZH -> "离线循环"
            AppLanguage.DE -> "Offline-Routine"
            AppLanguage.EN -> "Offline Routine"
        }
        PREPA_SVS -> when (lang) {
            AppLanguage.FR -> "Prépa SvS"
            AppLanguage.TR -> "SvS Hazırlık"
            AppLanguage.RU -> "Подготовка SvS"
            AppLanguage.ZH -> "SvS 准备"
            AppLanguage.DE -> "SvS-Vorbereitung"
            AppLanguage.EN -> "SvS Prep"
        }
        OBJECTIFS -> when (lang) {
            AppLanguage.FR -> "Objectifs"
            AppLanguage.TR -> "Hedefler"
            AppLanguage.RU -> "Цели"
            AppLanguage.ZH -> "目标"
            AppLanguage.DE -> "Ziele"
            AppLanguage.EN -> "Objectives"
        }
        EVENEMENTS -> when (lang) {
            AppLanguage.FR -> "Journal événements"
            AppLanguage.TR -> "Etkinlik günlüğü"
            AppLanguage.RU -> "Журнал событий"
            AppLanguage.ZH -> "活动记录"
            AppLanguage.DE -> "Ereignisprotokoll"
            AppLanguage.EN -> "Event journal"
        }
    }
}

internal val LAB_TIER1_COSTS = listOf(30, 50, 80, 130, 220)
internal val LAB_TIER2_COSTS = listOf(80, 100, 140, 180, 240, 300, 380, 480, 600, 800)
internal val LAB_TIER3_COSTS = listOf(160, 200, 240, 290, 360, 430, 530, 650, 810, 1010, 1260, 1580)
internal val LAB_TIER5_COSTS = listOf(200, 260, 340, 440, 590, 800, 1120, 1570, 2360, 3530)
internal const val LAB_TIER4_COST = 4500

internal fun remainingLabCost(costs: List<Int>, completed: Int): Int =
    costs.drop(completed.coerceIn(0, costs.size)).sum()

internal fun remainingLabCost(progress: ForticladLabProgress): Int =
    remainingLabCost(LAB_TIER1_COSTS, progress.tier1) +
        progress.tier2.sumOf { remainingLabCost(LAB_TIER2_COSTS, it) } +
        remainingLabCost(LAB_TIER3_COSTS, progress.tier3) +
        (if (progress.tier4) 0 else LAB_TIER4_COST) +
        progress.tier5.sumOf { remainingLabCost(LAB_TIER5_COSTS, it) }

internal data class AndroidRoutineItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val minutes: Int,
    val enabled: Boolean,
    val endsAtMs: Long?,
    val pausedRemainingMs: Long? = null,
    val durationInput: String = minutes.toString()
)


/** Exact conversion for persisted JSON numbers; never accept Long saturation or fractions. */
internal fun parseRoutineExactLong(value: Any?): Long? {
    if (value !is Number) return null
    return runCatching {
        java.math.BigDecimal(value.toString()).longValueExact()
    }.getOrNull()
}

internal const val ROUTINE_STATE_KEY = "routine_items_v1"

internal fun defaultAndroidRoutineItems() = listOf(
    AndroidRoutineItem("g1", "Marche Récolte #1 (Vivres/Bois/Acier/Essence)", "Lancer avant de quitter le jeu", 120, true, null),
    AndroidRoutineItem("g2", "Marche Récolte #2 / Mine d'Alliance", "Garder les 2 slots occupés", 240, true, null),
    AndroidRoutineItem("tr", "Entraînement Casernes", "Collecter et relancer selon le stock", 180, true, null),
    AndroidRoutineItem("aj", "Aide Alliance, Dons & Auto-Join Ralliement", "Renouveler avant expiration", 480, true, null),
    AndroidRoutineItem("vip", "VIP, Courrier, Arrestation & Distributrice", "Collecte quotidienne", 1440, true, null),
    AndroidRoutineItem("sh", "Alerte Bouclier (8h)", "Rappel avant fin de protection", 480, true, null)
)

/**
 * Starts only enabled routines that do not already have a running or due timer.
 * Repeated use of the global action must never reset an active countdown.
 */
internal fun startEnabledRoutinesWithoutActiveTimers(
    items: List<AndroidRoutineItem>,
    nowMs: Long
): List<AndroidRoutineItem> = items.map { item ->
    if (item.enabled && item.endsAtMs == null && item.pausedRemainingMs == null) {
        item.copy(endsAtMs = nowMs + item.minutes * 60_000L)
    } else {
        item
    }
}

internal fun encodeRoutineItems(items: List<AndroidRoutineItem>): String =
    JSONArray().apply {
        items.forEach { item ->
            put(JSONObject()
                .put("id", item.id)
                .put("minutes", item.minutes)
                .put("enabled", item.enabled)
                .put("endsAtMs", item.endsAtMs ?: JSONObject.NULL)
                .put("pausedRemainingMs", item.pausedRemainingMs ?: JSONObject.NULL)
                .put("durationInput", item.durationInput))
        }
    }.toString()

internal fun decodeRoutineItems(raw: String, defaults: List<AndroidRoutineItem>): List<AndroidRoutineItem> {
    val saved = JSONArray(raw)
    val byId = linkedMapOf<String, JSONObject>()
    val supportedIds = defaults.map { it.id }.toSet()
    for (index in 0 until saved.length()) {
        val item = saved.optJSONObject(index)
            ?: throw IllegalArgumentException("Entrée de routine invalide à l'index $index.")
        val id = item.optString("id")
        if (id !in supportedIds) continue
        require(!byId.containsKey(id)) { "Identifiant de routine dupliqué : $id." }
        byId[id] = item
    }
    return defaults.map { base ->
        val item = byId[base.id] ?: return@map base
        val rawMinutes = parseRoutineExactLong(item.opt("minutes"))
        require(rawMinutes != null && rawMinutes in 1L..10080L) {
            "Durée de routine invalide pour ${base.id}."
        }
        val rawEnabled = item.opt("enabled")
        require(rawEnabled is Boolean) { "État d'activation invalide pour ${base.id}." }
        fun optionalLong(key: String): Long? {
            if (!item.has(key) || item.isNull(key)) return null
            val value = parseRoutineExactLong(item.opt(key))
            require(value != null && value >= 0L) {
                "Valeur temporelle invalide pour ${base.id}."
            }
            return value
        }
        val endsAtMs = optionalLong("endsAtMs")
        val pausedRemainingMs = optionalLong("pausedRemainingMs")
        require(endsAtMs == null || pausedRemainingMs == null) {
            "État de pause et échéance incompatibles pour ${base.id}."
        }
        val durationInput = if (item.has("durationInput")) {
            item.opt("durationInput") as? String
                ?: throw IllegalArgumentException("Durée affichée invalide pour ${base.id}.")
        } else rawMinutes.toLong().toString()
        require(durationInput.length <= 5 && durationInput.all(Char::isDigit)) {
            "Saisie de durée invalide pour ${base.id}."
        }
        base.copy(
            minutes = rawMinutes.toInt(),
            enabled = rawEnabled,
            endsAtMs = endsAtMs,
            pausedRemainingMs = pausedRemainingMs,
            durationInput = durationInput
        )
    }
}

internal fun loadAndroidRoutineItems(context: android.content.Context): List<AndroidRoutineItem> =
    BackupStorageCoordinator.withExclusive {
        val appPrefs = context.getSharedPreferences("loj_assistant", android.content.Context.MODE_PRIVATE)
        val defaults = defaultAndroidRoutineItems()
        when (val storedRoutine = appPrefs.all[ROUTINE_STATE_KEY]) {
            is String -> {
                return@withExclusive try {
                    decodeRoutineItems(storedRoutine, defaults)
                } catch (_: Exception) {
                    // Preserve corrupt state before falling back to defaults; never crash
                    // the screen or overwrite the only copy during recovery.
                    val backupKey = "routine_items_corrupt_backup_v1"
                    if (!appPrefs.contains(backupKey)) {
                        check(appPrefs.edit().putString(backupKey, storedRoutine).commit()) {
                            "Impossible de préserver la sauvegarde corrompue des routines."
                        }
                    }
                    defaults
                }
            }
            null -> Unit
            else -> {
                val backupKey = "routine_items_corrupt_backup_v1"
                if (!appPrefs.contains(backupKey)) {
                    val rawType = JSONObject()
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
import android.provider.MediaStore
import androidx.exifinterface.media.ExifInterface
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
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
import com.landsofjail.assistant.data.CloudProfileAutoSyncWorker
import com.landsofjail.assistant.data.ProfileOwnershipRegistry
import com.landsofjail.assistant.data.PlayerProfileOwnership
import com.landsofjail.assistant.data.GiftCodeRepository
import com.landsofjail.assistant.data.GiftCodeSnapshot
import com.landsofjail.assistant.data.SupabaseAuthRepository
import com.landsofjail.assistant.data.CloudGameAccountProfilePayload
import com.landsofjail.assistant.data.CloudProfilePayloadValidator
import com.landsofjail.assistant.data.ProgressionProfileMigration
import com.landsofjail.assistant.data.ProgressionProfileStore
import com.landsofjail.assistant.data.LegacyProfileMigration
import com.landsofjail.assistant.data.mergeLegacyProfileProgress
import com.landsofjail.assistant.data.PlayerProfileBackupArchive
import com.landsofjail.assistant.data.BackupStorageCoordinator
import com.landsofjail.assistant.data.LocalProfileRestoreRecoveryStore
import com.landsofjail.assistant.data.LocalProfileRestoreImageInspector
import com.landsofjail.assistant.data.LocalProfileRestoreImageStore
import com.landsofjail.assistant.data.ProfileOwnershipStore
import com.landsofjail.assistant.data.CloudProfileSyncStatusStore
import com.landsofjail.assistant.data.CloudProfileBatchRestoreRecoveryStore
import com.landsofjail.assistant.data.CloudProfileBatchRestoreRecoveryCoordinator
import com.landsofjail.assistant.data.ProfileOwnershipAdoption
import com.landsofjail.assistant.data.AdoptionResult
import com.landsofjail.assistant.data.AdoptionBlock
import com.landsofjail.assistant.data.planCloudProfileRestore
import com.landsofjail.assistant.model.*
import com.landsofjail.assistant.ocr.LandsOfJailOcrParser
import com.landsofjail.assistant.data.mergeScreenshotResourceRecords
import com.landsofjail.assistant.data.supplementScreenshotAnalysis
import com.landsofjail.assistant.service.GameForegroundMonitorService
import com.landsofjail.assistant.service.UsageStatsDetector
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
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
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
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

/**
 * Removes only files created by an uncommitted share-staging attempt.
 * The caller must invoke this from a NonCancellable IO context.
 */
internal fun rollbackUncommittedScreenshotFiles(
    files: Collection<File>,
    deleteFile: (File) -> Boolean = File::delete
): List<File> {
    val failedDeletes = mutableListOf<File>()
    files.forEach { file ->
        val deleted = try {
            deleteFile(file)
        } catch (error: Throwable) {
            rethrowFatalAppStorageFailure(error)
            false
        }
        if (!deleted && file.exists()) failedDeletes += file
    }
    return failedDeletes
}

internal enum class AssistantTab {
    TABLEAU, HEROS, ROBOTS, RESSOURCES, CONSEILS, CODES, IDEES, PARAMETRES, ALLIANCE;

    fun titleFor(lang: AppLanguage): String = when (this) {
        TABLEAU -> when (lang) {
            AppLanguage.FR -> "Tableau"
            AppLanguage.TR -> "Ana Sayfa"
            AppLanguage.RU -> "Главная"
            AppLanguage.ZH -> "主页"
            AppLanguage.DE -> "Start"
            AppLanguage.IT -> "Inizio"
            AppLanguage.EN -> "Home"
        }
        HEROS -> when (lang) {
            AppLanguage.FR -> "Héros"
            AppLanguage.TR -> "Kahraman"
            AppLanguage.RU -> "Герои"
            AppLanguage.ZH -> "英雄"
            AppLanguage.DE -> "Helden"
            AppLanguage.IT -> "Eroi"
            AppLanguage.EN -> "Heroes"
        }
        ROBOTS -> when (lang) {
            AppLanguage.FR -> "Robots"
            AppLanguage.TR -> "Robotlar"
            AppLanguage.RU -> "Роботы"
            AppLanguage.ZH -> "机器人"
            AppLanguage.DE -> "Roboter"
            AppLanguage.IT -> "Robot"
            AppLanguage.EN -> "Robots"
        }
        RESSOURCES -> when (lang) {
            AppLanguage.FR -> "Ressources"
            AppLanguage.TR -> "Kaynaklar"
            AppLanguage.RU -> "Ресурсы"
            AppLanguage.ZH -> "资源"
            AppLanguage.DE -> "Ressourc."
            AppLanguage.IT -> "Risorse"
            AppLanguage.EN -> "Resources"
        }
        CONSEILS -> when (lang) {
            AppLanguage.FR -> "Événements"
            AppLanguage.TR -> "Etkinlik"
            AppLanguage.RU -> "События"
            AppLanguage.ZH -> "活动"
            AppLanguage.DE -> "Events"
            AppLanguage.IT -> "Eventi"
            AppLanguage.EN -> "Events"
        }
        CODES -> when (lang) {
            AppLanguage.FR -> "Codes"
            AppLanguage.TR -> "Kodlar"
            AppLanguage.RU -> "Коды"
            AppLanguage.ZH -> "兑换码"
            AppLanguage.DE -> "Codes"
            AppLanguage.IT -> "Codici"
            AppLanguage.EN -> "Codes"
        }
        IDEES -> when (lang) {
            AppLanguage.FR -> "Idées"
            AppLanguage.TR -> "Fikirler"
            AppLanguage.RU -> "Идеи"
            AppLanguage.ZH -> "建议"
            AppLanguage.DE -> "Ideen"
            AppLanguage.IT -> "Idee"
            AppLanguage.EN -> "Ideas"
        }
        PARAMETRES -> when (lang) {
            AppLanguage.FR -> "Paramètres"
            AppLanguage.TR -> "Ayarlar"
            AppLanguage.RU -> "Настройки"
            AppLanguage.ZH -> "设置"
            AppLanguage.DE -> "Einstellungen"
            AppLanguage.IT -> "Impostazioni"
            AppLanguage.EN -> "Settings"
        }
        ALLIANCE -> when (lang) {
            AppLanguage.FR -> "Alliance"
            AppLanguage.TR -> "İttifak"
            AppLanguage.RU -> "Альянс"
            AppLanguage.ZH -> "联盟"
            AppLanguage.DE -> "Allianz"
            AppLanguage.IT -> "Alleanza"
            AppLanguage.EN -> "Alliance"
        }
    }
}

internal enum class ResourceSubTab {
    INVENTAIRE, BATIMENTS, FORTICLAD, FORTICLAD_LAB, HEROS_OBJETS, ROUTINE, PREPA_SVS, OBJECTIFS, EVENEMENTS, COACH;

    fun labelFor(lang: AppLanguage): String = when (this) {
        INVENTAIRE -> when (lang) {
            AppLanguage.FR -> "Inventaire"
            AppLanguage.TR -> "Envanter"
            AppLanguage.RU -> "Инвентарь"
            AppLanguage.ZH -> "库存"
            AppLanguage.DE -> "Inventar"
            AppLanguage.IT -> "Inventario"
            AppLanguage.EN -> "Inventory"
        }
        BATIMENTS -> when (lang) {
            AppLanguage.FR -> "Calcul Bâtiments"
            AppLanguage.TR -> "Bina Hesabı"
            AppLanguage.RU -> "Кальк. зданий"
            AppLanguage.ZH -> "建筑计算"
            AppLanguage.DE -> "Gebäude"
            AppLanguage.IT -> "Calcolo edifici"
            AppLanguage.EN -> "Buildings Calc"
        }
        FORTICLAD -> when (lang) {
            AppLanguage.FR -> "Forticlad FC1–10"
            AppLanguage.TR -> "Forticlad FC1–10"
            AppLanguage.RU -> "Forticlad FC1–10"
            AppLanguage.ZH -> "Forticlad FC1–10"
            AppLanguage.DE -> "Forticlad FC1–10"
            AppLanguage.IT -> "Forticlad FC1–10"
            AppLanguage.EN -> "Forticlad FC1–10"
        }
        FORTICLAD_LAB -> when (lang) {
            AppLanguage.FR -> "Laboratoire"
            AppLanguage.TR -> "Laboratuvar"
            AppLanguage.RU -> "Лаборатория"
            AppLanguage.ZH -> "实验室"
            AppLanguage.DE -> "Labor"
            AppLanguage.IT -> "Laboratorio"
            AppLanguage.EN -> "Lab"
        }
        HEROS_OBJETS -> when (lang) {
            AppLanguage.FR -> "Calcul Héros"
            AppLanguage.TR -> "Kahraman Hesabı"
            AppLanguage.RU -> "Кальк. героев"
            AppLanguage.ZH -> "英雄计算"
            AppLanguage.DE -> "Helden-Rechner"
            AppLanguage.IT -> "Calcolo eroi"
            AppLanguage.EN -> "Hero Calc"
        }
        ROUTINE -> when (lang) {
            AppLanguage.FR -> "Routine Hors-Jeu"
            AppLanguage.TR -> "Çevrimdışı Rutin"
            AppLanguage.RU -> "Авто-таймеры"
            AppLanguage.ZH -> "离线循环"
            AppLanguage.DE -> "Offline-Routine"
            AppLanguage.IT -> "Routine offline"
            AppLanguage.EN -> "Offline Routine"
        }
        PREPA_SVS -> when (lang) {
            AppLanguage.FR -> "Prépa SvS"
            AppLanguage.TR -> "SvS Hazırlık"
            AppLanguage.RU -> "Подготовка SvS"
            AppLanguage.ZH -> "SvS 准备"
            AppLanguage.DE -> "SvS-Vorbereitung"
            AppLanguage.IT -> "Preparazione SvS"
            AppLanguage.EN -> "SvS Prep"
        }
        OBJECTIFS -> when (lang) {
            AppLanguage.FR -> "Objectifs"
            AppLanguage.TR -> "Hedefler"
            AppLanguage.RU -> "Цели"
            AppLanguage.ZH -> "目标"
            AppLanguage.DE -> "Ziele"
            AppLanguage.IT -> "Obiettivi"
            AppLanguage.EN -> "Objectives"
        }
        EVENEMENTS -> when (lang) {
            AppLanguage.FR -> "Journal événements"
            AppLanguage.TR -> "Etkinlik günlüğü"
            AppLanguage.RU -> "Журнал событий"
            AppLanguage.ZH -> "活动记录"
            AppLanguage.DE -> "Ereignisprotokoll"
            AppLanguage.IT -> "Registro eventi"
            AppLanguage.EN -> "Event journal"
        }
        COACH -> when (lang) {
            AppLanguage.FR -> "Coach progression"
            AppLanguage.TR -> "Gelişim Koçu"
            AppLanguage.RU -> "Советник развития"
            AppLanguage.ZH -> "成长教练"
            AppLanguage.DE -> "Fortschritts-Coach"
            AppLanguage.IT -> "Coach progressi"
            AppLanguage.EN -> "Progression Coach"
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
internal const val MAX_ROUTINE_DURATION_MILLIS = 10080L * 60_000L

internal fun defaultAndroidRoutineItems() = listOf(
    AndroidRoutineItem("g1", "Marche Récolte #1 (Vivres/Bois/Acier/Essence)", "Lancer avant de quitter le jeu", 120, true, null),
    AndroidRoutineItem("g2", "Marche Récolte #2 / Mine d'Alliance", "Garder les 2 slots occupés", 240, true, null),
    AndroidRoutineItem("tr", "Entraînement Casernes", "Collecter et relancer selon le stock", 180, true, null),
    AndroidRoutineItem("aj", "Aide Alliance, Dons & Auto-Join Ralliement", "Renouveler avant expiration", 480, true, null),
    AndroidRoutineItem("vip", "VIP, Courrier, Arrestation & Distributrice", "Collecte quotidienne", 1440, true, null),
    AndroidRoutineItem("radar", "Missions Radar", "Vider les tâches avant la limite de stockage", 360, false, null),
    AndroidRoutineItem("sh", "Alerte Bouclier (8h)", "Rappel avant fin de protection", 480, true, null)
)

/**
 * Starts only enabled routines that do not already have a running or due timer.
 * Repeated use of the global action must never reset an active countdown.
 */
internal fun startEnabledRoutinesWithoutActiveTimers(
    items: List<AndroidRoutineItem>,
    nowMs: Long
): List<AndroidRoutineItem> {
    if (nowMs < 0L) return items
    return items.map { item ->
        if (item.enabled && item.endsAtMs == null && item.pausedRemainingMs == null &&
            item.minutes in 1..10080) {
            val deadline = try {
                Math.addExact(nowMs, Math.multiplyExact(item.minutes.toLong(), 60_000L))
            } catch (_: ArithmeticException) {
                null
            }
            if (deadline != null && deadline >= 0L) item.copy(endsAtMs = deadline) else item
        } else {
            item
        }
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
        require(id in supportedIds) { "Identifiant de routine non pris en charge : $id." }
        require(!byId.containsKey(id)) { "Identifiant de routine dupliqué : $id." }
        byId[id] = item
    }
    return defaults.map { base ->
        val item = byId[base.id] ?: return@map base
        val minutes = parseRoutineExactLong(item.opt("minutes"))
        require(minutes != null && minutes in 1L..10080L) {
            "Durée de routine invalide pour ${base.id}."
        }
        val rawEnabled = item.opt("enabled")
        require(rawEnabled is Boolean) { "État d'activation invalide pour ${base.id}." }
        fun optionalLong(key: String): Long? {
            if (!item.has(key) || item.isNull(key)) return null
            val timestamp = parseRoutineExactLong(item.opt(key))
            require(timestamp != null && timestamp >= 0L) {
                "Valeur temporelle invalide pour ${base.id}."
            }
            return timestamp
        }
        val endsAtMs = optionalLong("endsAtMs")
        val pausedRemainingMs = optionalLong("pausedRemainingMs")
        require(pausedRemainingMs == null || pausedRemainingMs <= MAX_ROUTINE_DURATION_MILLIS) {
            "Durée restante de pause invalide pour ${base.id}."
        }
        require(endsAtMs == null || pausedRemainingMs == null) {
            "État de pause et échéance incompatibles pour ${base.id}."
        }
        val durationInput = if (item.has("durationInput")) {
            item.opt("durationInput") as? String
                ?: throw IllegalArgumentException("Durée affichée invalide pour ${base.id}.")
        } else minutes.toString()
        require(durationInput.length <= 5 && durationInput.all(Char::isDigit)) {
            "Saisie de durée invalide pour ${base.id}."
        }
        base.copy(
            minutes = minutes.toInt(),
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
                        .put("original_type", storedRoutine.javaClass.name)
                        .put("original_value", storedRoutine.toString())
                        .toString()
                    check(appPrefs.edit().putString(backupKey, rawType).commit()) {
                        "Impossible de préserver le type inattendu des routines."
                    }
                }
                return@withExclusive defaults
            }
        }

        // Migration and its durable write share the same lock as backup import/export.
        // If an import is active, this waits; after it completes, the restored routine
        // snapshot is read instead of writing stale legacy values over it.
        val legacyPrefs = context.getSharedPreferences("offline_routine", android.content.Context.MODE_PRIVATE)
        val legacyStored = appPrefs.all["legacy_routine_preferences_v1"]
        val legacySnapshot = legacyStored as? String
        val legacyAll = legacyPrefs.all
        val legacyValues = try {
            when {
                legacyStored == null -> JSONObject()
                legacySnapshot != null -> JSONObject(legacySnapshot)
                else -> throw IllegalArgumentException("Type de sauvegarde historique inattendu.")
            }
        } catch (error: Exception) {
            rethrowFatalAppStorageFailure(error)
            null
        }

        fun quarantineLegacyMigration() {
            val legacyBackupKey = "legacy_routine_preferences_corrupt_backup_v1"
            val backupKey = "legacy_routine_migration_corrupt_backup_v1"
            if (appPrefs.contains(backupKey)) return

            // Quarantine is deliberately compact: never stringify arbitrary SharedPreferences
            // values (notably Set<String>) and never persist an unbounded legacy String.
            val maxEntries = 32
            val maxValueChars = 2_048
            val maxTotalChars = 16 * 1024
            var remainingChars = 8 * 1024
            var omittedValues = 0

            fun boundedValue(value: Any?): JSONObject {
                val type = value?.javaClass?.name ?: "null"
                val result = JSONObject().put("type", type.take(128))
                val raw = when (value) {
                    is String -> value.takeIf { it.length <= maxValueChars }
                    is Int, is Long, is Boolean, is Float, is Double -> value.toString()
                    else -> null
                }
                if (raw == null || raw.length > remainingChars) {
                    result.put("value_omitted", true)
                    result.put("original_length", (value as? String)?.length ?: JSONObject.NULL)
                    omittedValues++
                } else {
                    result.put("value", raw)
                    remainingChars -= raw.length
                }
                return result
            }

            if (legacyStored != null && !appPrefs.contains(legacyBackupKey)) {
                val legacyBackup = boundedValue(legacyStored)
                    .put("format", "legacy-routine-snapshot-v1")
                    .toString()
                check(legacyBackup.length <= maxTotalChars &&
                    appPrefs.edit().putString(legacyBackupKey, legacyBackup).commit()) {
                    "Impossible de préserver les métadonnées de l’ancienne sauvegarde des routines."
                }
            }

            val rawOffline = JSONObject()
            legacyAll.entries.sortedBy { it.key }.take(maxEntries).forEach { (key, value) ->
                rawOffline.put(key.take(64), boundedValue(value))
            }
            val rawSnapshot = boundedValue(legacyStored)
            val backup = JSONObject()
                .put("format", "legacy-routine-migration-quarantine-v2")
                .put("legacy_snapshot", rawSnapshot)
                .put("offline_routine_preferences", rawOffline)
                .put("entry_count", legacyAll.size)
                .put("entries_omitted", (legacyAll.size - maxEntries).coerceAtLeast(0))
                .put("values_omitted", omittedValues)
                .toString()
            check(backup.length <= maxTotalChars &&
                appPrefs.edit().putString(backupKey, backup).commit()) {
                "Impossible de préserver les métadonnées des anciennes données de routines."
            }
        }

        val migrated = try {
            require(legacyValues != null) { "Ancienne sauvegarde JSON invalide." }
            defaults.map { base ->
                fun legacyValue(key: String): Any? {
                    if (legacyAll.containsKey(key)) return legacyAll[key]
                    if (!legacyValues.has(key)) return null
                    val wrapper = legacyValues.optJSONObject(key)
                        ?: throw IllegalArgumentException("Enveloppe historique invalide : $key.")
                    require(wrapper.has("value") && !wrapper.isNull("value")) {
                        "Valeur historique absente : $key."
                    }
                    return wrapper.opt("value")
                }

                fun exactMinutes(key: String): Int {
                    val raw = legacyValue(key) ?: return base.minutes
                    val parsed = parseRoutineExactLong(raw)
                    require(parsed != null && parsed in 1L..10080L) {
                        "Durée historique invalide : $key."
                    }
                    return parsed.toInt()
                }

                fun exactTimestamp(key: String): Long? {
                    val raw = legacyValue(key) ?: return null
                    val parsed = parseRoutineExactLong(raw)
                    require(parsed != null && parsed >= 0L) {
                        "Horodatage historique invalide : $key."
                    }
                    return parsed
                }

                val minutes = exactMinutes("minutes_${base.id}")
                val enabled = legacyValue("enabled_${base.id}")?.let {
                    it as? Boolean ?: throw IllegalArgumentException("Activation historique invalide : ${base.id}.")
                } ?: base.enabled
                val end = exactTimestamp("end_${base.id}")
                val paused = exactTimestamp("paused_${base.id}")
                require(paused == null || paused <= MAX_ROUTINE_DURATION_MILLIS) {
                    "Durée de pause historique invalide : ${base.id}."
                }
                val pausedRemainingMs = paused
                val endsAtMs = if (pausedRemainingMs == null) end else null
                val duration = legacyValue("duration_${base.id}")?.let {
                    it as? String ?: throw IllegalArgumentException("Saisie historique invalide : ${base.id}.")
                } ?: minutes.toString()
                require(duration.length <= 5 && duration.all(Char::isDigit) &&
                    (duration.isBlank() || duration.toIntOrNull()?.let { it in 1..10080 } == true)) {
                    "Saisie de durée historique invalide : ${base.id}."
                }
                base.copy(
                    minutes = minutes,
                    enabled = enabled,
                    endsAtMs = endsAtMs,
                    pausedRemainingMs = pausedRemainingMs,
                    durationInput = duration.ifBlank { minutes.toString() }
                )
            }
        } catch (error: Exception) {
            rethrowFatalAppStorageFailure(error)
            quarantineLegacyMigration()
            defaults
        }
        check(appPrefs.edit().putString(ROUTINE_STATE_KEY, encodeRoutineItems(migrated)).commit()) {
            "Impossible d’enregistrer la migration des routines."
        }
        migrated
    }

internal fun parseExifCaptureTimestamp(
    dateTimeOriginal: String,
    offsetTimeOriginal: String?,
    zoneId: ZoneId = ZoneId.systemDefault()
): Long? = runCatching {
    val local = LocalDateTime.parse(
        dateTimeOriginal,
        DateTimeFormatter.ofPattern("yyyy:MM:dd HH:mm:ss", Locale.ROOT)
    )
    if (!offsetTimeOriginal.isNullOrBlank()) {
        OffsetDateTime.of(local, ZoneOffset.of(offsetTimeOriginal)).toInstant().toEpochMilli()
    } else {
        local.atZone(zoneId).toInstant().toEpochMilli()
    }
}.getOrNull()?.takeIf { it > 0L }

/**
 * Returns the source photo's capture time, never its import or file-system time.
 * EXIF DateTimeOriginal wins; OffsetTimeOriginal is honored when present.
 * If EXIF has no offset, its local wall-clock value is interpreted in the
 * device's current zone. MediaStore DATE_TAKEN is the only provider fallback.
 */
internal fun readSourceCaptureTimestamp(context: android.content.Context, source: Uri): Long? {
    val exifTimestamp = runCatching {
        context.contentResolver.openInputStream(source)?.use { stream ->
            val exif = ExifInterface(stream)
            val date = exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)
            if (date.isNullOrBlank()) return@use null
            val offsetText = exif.getAttribute(ExifInterface.TAG_OFFSET_TIME_ORIGINAL)
                ?: exif.getAttribute(ExifInterface.TAG_OFFSET_TIME)
            parseExifCaptureTimestamp(date, offsetText)
        }
    }.getOrNull()?.takeIf { it > 0L }
    if (exifTimestamp != null) return exifTimestamp

    return runCatching {
        context.contentResolver.query(
            source,
            arrayOf(MediaStore.Images.Media.DATE_TAKEN),
            null,
            null,
            null
        )?.use { cursor ->
            if (!cursor.moveToFirst()) return@use null
            val index = cursor.getColumnIndex(MediaStore.Images.Media.DATE_TAKEN)
            if (index < 0 || cursor.isNull(index)) null else cursor.getLong(index).takeIf { it > 0L }
        }
    }.getOrNull()
}

internal data class AndroidQueuedUri(
    val id: String,
    val uri: Uri,
    val label: String,
    val progress: Int = 0,
    val status: String = "waiting",
    val summary: String? = null,
    val sourceUriString: String? = null,
    val sourceCapturedAtEpochMillis: Long? = null
)

internal fun resetFailedCaptureQueueItems(queue: List<AndroidQueuedUri>): List<AndroidQueuedUri> =
    queue.map { item ->
        if (item.status == "error") item.copy(
            status = "waiting",
            progress = 0,
            summary = null
        ) else item
    }

/**
 * If a terminal queue-state write fails after review, keep the item retryable
 * in memory instead of leaving an invisible "analyzing" row until process death.
 * The durable row remains untouched and startup recovery also maps it to waiting.
 */
internal fun markCaptureQueueItemRetryable(
    queue: List<AndroidQueuedUri>,
    itemId: String,
    reason: String
): List<AndroidQueuedUri> = queue.map { item ->
    if (item.id == itemId) item.copy(
        status = "error",
        progress = 0,
        summary = reason
    ) else item
}

internal fun areSharedScreenshotUrisDurablyQueued(
    sharedUris: List<Uri>,
    queuedItems: List<AndroidQueuedUri>
): Boolean {
    val durableSources = queuedItems.mapNotNull { it.sourceUriString }.toSet()
    return sharedUris.all { it.toString() in durableSources }
}

private const val MAX_QUEUED_CAPTURE_FILE_BYTES = 32L * 1024L * 1024L
private const val MAX_PERSISTED_CAPTURE_QUEUE_CHARS = 1_048_576

/**
 * A persisted queue entry is recoverable only while its staged source is still
 * inside the private capture directory, is a readable regular file, and fits
 * the same 32 MiB bound used when the source was first copied.
 */
internal fun isRestorableQueuedCaptureFile(file: File, captureDirectory: File): Boolean {
    val canonicalDirectory = runCatching { captureDirectory.canonicalFile }
        .onFailure(::rethrowFatalAppStorageFailure).getOrNull() ?: return false
    val canonicalFile = runCatching { file.canonicalFile }
        .onFailure(::rethrowFatalAppStorageFailure).getOrNull() ?: return false
    if (!canonicalFile.path.startsWith(canonicalDirectory.path + File.separator)) return false
    if (!canonicalFile.isFile || !canonicalFile.canRead()) return false
    val length = canonicalFile.length()
    if (length !in 1L..MAX_QUEUED_CAPTURE_FILE_BYTES) return false
    return runCatching {
        canonicalFile.inputStream().use { it.read() >= 0 }
    }.onFailure(::rethrowFatalAppStorageFailure).getOrDefault(false)
}

/** Queue keys share a flat preference namespace with quarantine records. */
internal fun isValidCaptureQueueProfileId(profileId: String): Boolean =
    profileId.matches(Regex("[A-Za-z0-9_-]{8,80}")) &&
        !profileId.startsWith("corrupt_backup_")

internal fun loadPersistedAnalysisQueue(
    context: android.content.Context,
    preferences: android.content.SharedPreferences,
    profileId: String
): List<AndroidQueuedUri> {
    if (!isValidCaptureQueueProfileId(profileId)) return emptyList()
    val queueKey = "queue_$profileId"
    val storedQueue = preferences.all[queueKey]
    val captureDir = File(context.filesDir, "analysis-captures").canonicalFile
    val quarantineKey = "queue_corrupt_backup_$profileId"
    fun quarantine(value: String) {
        // Keep the first recoverable copy; a later startup must not overwrite it.
        if (!preferences.contains(quarantineKey)) {
            check(preferences.edit().putString(quarantineKey, value).commit()) {
                "Impossible de préserver la file de captures endommagée."
            }
        }
    }
    val raw = when (storedQueue) {
        null -> "[]"
        is String -> storedQueue
        else -> {
            // SharedPreferences may return a Set<String> or another unsupported
            // object. Never stringify it: toString() can traverse/allocate an
            // attacker-sized representation before any bound can be applied.
            val metadata = JSONObject()
                .put("original_type", storedQueue.javaClass.name)
            when (storedQueue) {
                is Int, is Long, is Float, is Boolean ->
                    metadata.put("original_value", storedQueue.toString())
                else -> metadata.put("original_value_omitted", true)
            }
            quarantine(metadata.toString())
            return emptyList()
        }
    }
    // SharedPreferences has already materialized the String, but reject oversized
    // snapshots before JSONArray builds a second object graph. Keep the original
    // queue value untouched and store only compact quarantine metadata.
    if (raw.length > MAX_PERSISTED_CAPTURE_QUEUE_CHARS) {
        quarantine(
            JSONObject()
                .put("reason", "oversized_capture_queue")
                .put("original_length_chars", raw.length)
                .toString()
        )
        return emptyList()
    }
    val entries = try {
        JSONArray(raw)
    } catch (failure: org.json.JSONException) {
        // Preserve the original JSON before treating a malformed queue as empty.
        quarantine(raw)
        JSONArray()
    }
    var containsInvalidEntry = false
    val seenIds = mutableSetOf<String>()
    val recovered = buildList {
        for (index in 0 until entries.length()) {
            val item = entries.optJSONObject(index)
            if (item == null) {
                containsInvalidEntry = true
                continue
            }
            val uri = runCatching { Uri.parse(item.optString("uri")) }
                .onFailure(::rethrowFatalAppStorageFailure).getOrNull()
            if (uri == null || uri.scheme != "file" || uri.path.isNullOrBlank()) {
                containsInvalidEntry = true
                continue
            }
            val file = runCatching { File(uri.path!!).canonicalFile }
                .onFailure(::rethrowFatalAppStorageFailure).getOrNull()
            if (file == null || !isRestorableQueuedCaptureFile(file, captureDir)) {
                containsInvalidEntry = true
                continue
            }
            val storedId = item.optString("id").takeIf { it.isNotBlank() }
            val queueId = storedId ?: UUID.randomUUID().toString()
            val storedStatus = item.optString("status", "waiting")
            val status = if (storedStatus == "analyzing") "waiting" else storedStatus
            if (status !in setOf("waiting", "done", "skipped", "error")) {
                containsInvalidEntry = true
                continue
            }
            if (!seenIds.add(queueId)) {
                containsInvalidEntry = true
                continue
            }
            add(
                AndroidQueuedUri(
                    id = queueId,
                    uri = Uri.fromFile(file),
                    label = item.optString("label").ifBlank { file.name },
                    progress = if (status == "done" || status == "skipped") 100 else 0,
                    status = status,
                    summary = item.optString("summary").takeIf { it.isNotBlank() },
                    sourceUriString = item.optString("source_uri").takeIf { it.isNotBlank() },
                    sourceCapturedAtEpochMillis = item.optLong("source_captured_at_epoch_ms").takeIf { item.has("source_captured_at_epoch_ms") && !item.isNull("source_captured_at_epoch_ms") && it >= 0L }
                )
            )
        }
    }
    // A syntactically valid array can still contain broken records. Preserve the
    // complete original before a later queue update serializes only recoverable rows.
    if (containsInvalidEntry) quarantine(raw)
    return recovered
}

internal fun persistAnalysisQueue(
    preferences: android.content.SharedPreferences,
    profileId: String,
    queue: List<AndroidQueuedUri>
): Boolean {
    if (!isValidCaptureQueueProfileId(profileId)) return false
    // A quarantined queue is unresolved recovery state. Do not overwrite its
    // source key with a partial/empty queue; require explicit recovery first.
    if (preferences.contains("queue_corrupt_backup_$profileId")) return false
    // Preflight a conservative JSON-escaping upper bound before constructing
    // JSONArray, so callers cannot persist a queue that startup will reject.
    val estimatedSerializedChars = queue.fold(2L) { total, item ->
        val rawChars = listOf(
            item.id,
            item.uri.toString(),
            item.label,
            item.status,
            item.summary.orEmpty(),
            item.sourceUriString.orEmpty(),
            item.sourceCapturedAtEpochMillis?.toString().orEmpty()
        ).fold(0L) { sum, value -> sum + value.length.toLong() }
        total + rawChars * 6L + 256L
    }
    if (estimatedSerializedChars > MAX_PERSISTED_CAPTURE_QUEUE_CHARS.toLong()) {
        return false
    }
    val json = JSONArray()
    queue.forEach { item ->
        json.put(
            JSONObject()
                .put("id", item.id)
                .put("uri", item.uri.toString())
                .put("label", item.label)
                .put("progress", item.progress)
                .put("status", item.status)
                .put("summary", item.summary ?: "")
                .put("source_uri", item.sourceUriString ?: "")
                .put("source_captured_at_epoch_ms", item.sourceCapturedAtEpochMillis)
        )
    }
    return preferences.edit().putString("queue_$profileId", json.toString()).commit()
}

/**
 * A ZIP contains completed profile analyses, not the durable capture inbox.
 * Refuse transfer while unresolved or quarantined captures exist on any profile.
 */
internal fun hasUnresolvedCaptureBackupState(
    preferences: android.content.SharedPreferences,
    sharedInboxPreferences: android.content.SharedPreferences
): Boolean {
    val sharedInbox = sharedInboxPreferences.all
    if (sharedInbox.containsKey("pending_uris_corrupt_backup_v1")) return true
    if (sharedInbox.containsKey("pending_uris")) {
        val parsed = CaptureInboxValueParser.parse(sharedInbox["pending_uris"])
        if (parsed.isCorrupt || parsed.uris.isNotEmpty()) return true
    }

    val snapshot = preferences.all
    if (snapshot.keys.any {
        it.startsWith("queue_corrupt_backup_") ||
            it.startsWith("pending_screen_captures_corrupt_backup_")
    }) return true

    snapshot.keys.filter {
        it.startsWith("pending_screen_captures_") || it.startsWith("pending_screen_capture_")
    }.forEach { key ->
        val parsed = CaptureInboxValueParser.parse(snapshot[key])
        if (parsed.isCorrupt || parsed.uris.isNotEmpty()) return true
    }

    snapshot.keys.filter {
        it.startsWith("queue_") && !it.startsWith("queue_corrupt_backup_")
    }.forEach { key ->
        val raw = snapshot[key] ?: return@forEach
        if (raw !is String || raw.length > MAX_PERSISTED_CAPTURE_QUEUE_CHARS) return true
        val entries = runCatching { JSONArray(raw) }
            .onFailure(::rethrowFatalAppStorageFailure).getOrNull() ?: return true
        val seenIds = mutableSetOf<String>()
        for (index in 0 until entries.length()) {
            val item = entries.optJSONObject(index) ?: return true
            val id = item.optString("id").takeIf { it.isNotBlank() } ?: return true
            if (!seenIds.add(id)) return true
            val uri = runCatching { Uri.parse(item.optString("uri")) }
                .onFailure(::rethrowFatalAppStorageFailure).getOrNull() ?: return true
            if (uri.scheme != "file" || uri.path.isNullOrBlank()) return true
            val status = item.optString("status", "waiting")
            if (status !in setOf("waiting", "analyzing", "done", "skipped", "error")) return true
            if (status !in setOf("done", "skipped")) return true
        }
    }
    return false
}

internal data class WardenLevelReq(
    val level: Int,
    val prereqs: String,
    val food: Long,
    val wood: Long,
    val steel: Long,
    val gasoline: Long,
    val verified: Boolean
)

internal val WARDEN_LEVELS_TABLE = listOf(
    WardenLevelReq(2, "Cuisine Niv. 1", 0, 350, 0, 0, true),
    WardenLevelReq(3, "Cellule 1 Niv. 2", 0, 1_600, 0, 0, true),
    WardenLevelReq(4, "Usine Niv. 3", 0, 3_600, 700, 0, true),
    WardenLevelReq(5, "Cellule 3 Niv. 3", 0, 15_000, 3_000, 0, true),
    WardenLevelReq(6, "Approvisionnement 1 · Douches 5", 0, 40_000, 8_000, 2_000, true),
    WardenLevelReq(7, "Cour Niv. 5", 0, 140_000, 28_000, 2_000, true),
    WardenLevelReq(8, "Caserne Shieldbearers Niv. 7", 0, 240_000, 48_000, 12_000, true),
    WardenLevelReq(9, "Comms Niv. 8 · Infirmerie 1", 0, 500_000, 100_000, 25_000, true),
    WardenLevelReq(10, "Caserne Shooters 9 · Labo 1", 0, 900_000, 180_000, 45_000, true),
    WardenLevelReq(11, "Comms 10 · Caserne Bombers 10", 2_500_000, 2_500_000, 500_000, 125_000, true),
    WardenLevelReq(12, "Comms 11 · Commandement 1", 3_000_000, 3_000_000, 600_000, 150_000, true),
    WardenLevelReq(13, "Comms 12 · Caserne Shieldbearers 12", 4_500_000, 4_500_000, 900_000, 225_000, true),
    WardenLevelReq(14, "Comms 13 · Caserne Shooters 13", 6_000_000, 6_000_000, 1_200_000, 300_000, true),
    WardenLevelReq(15, "Comms 14 · Caserne Bombers 14", 9_000_000, 9_000_000, 1_800_000, 450_000, true),
    WardenLevelReq(16, "Comms 15 · Shieldbearers 15 (Crystal Clash)", 18_000_000, 18_000_000, 3_600_000, 900_000, true),
    WardenLevelReq(17, "Comms 16 · Shooters 16", 25_000_000, 25_000_000, 5_000_000, 1_200_000, true),
    WardenLevelReq(18, "Comms 17 · Bombers 17", 30_000_000, 30_000_000, 6_000_000, 1_500_000, true),
    WardenLevelReq(19, "Comms 18 · Caserne Niv. 18 (Estimé)", 35_000_000, 35_000_000, 7_000_000, 1_750_000, false),
    WardenLevelReq(20, "Comms 19 · Laboratoire 19", 40_000_000, 40_000_000, 8_000_000, 2_000_000, true),
    WardenLevelReq(21, "Comms 20 · Caserne 20 (Estimé)", 55_000_000, 55_000_000, 11_000_000, 2_750_000, false),
    WardenLevelReq(22, "Comms 21 · Caserne 21 (Estimé)", 75_000_000, 75_000_000, 15_000_000, 3_750_000, false),
    WardenLevelReq(23, "Comms 22 · Caserne 22 (Estimé)", 100_000_000, 100_000_000, 20_000_000, 5_000_000, false),
    WardenLevelReq(24, "Comms 23 · Labo/Caserne 23 (Estimé)", 130_000_000, 130_000_000, 26_000_000, 6_500_000, false),
    WardenLevelReq(25, "Comms 24 · Bâtiment Niv. 24", 160_000_000, 160_000_000, 32_000_000, 8_000_000, true),
    WardenLevelReq(26, "Comms 25 · Caserne 25 (Estimé)", 210_000_000, 210_000_000, 42_000_000, 10_500_000, false),
    WardenLevelReq(27, "Comms 26 · Caserne 26 (Estimé)", 270_000_000, 270_000_000, 54_000_000, 13_500_000, false),
    WardenLevelReq(28, "Comms 27 · Labo 27 (Estimé)", 340_000_000, 340_000_000, 68_000_000, 17_000_000, false),
    WardenLevelReq(29, "Comms 28 · Caserne 28 (Estimé)", 430_000_000, 430_000_000, 86_000_000, 21_500_000, false),
    WardenLevelReq(30, "Comms 29 · Bâtiment 29 → Débloque Forticlad", 550_000_000, 550_000_000, 110_000_000, 27_500_000, false)
)

internal fun copyCaptureStreamBounded(
    source: java.io.InputStream,
    output: java.io.OutputStream,
    maxBytes: Long = 32L * 1024L * 1024L
): Long {
    require(maxBytes > 0L)
    val buffer = ByteArray(8192)
    var total = 0L
    while (true) {
        val count = source.read(buffer)
        if (count < 0) break
        if (count == 0) {
            // Some custom/content-provider streams may return zero for a non-empty
            // buffer. Fall back to a one-byte read instead of spinning forever.
            val single = source.read()
            if (single < 0) break
            total++
            require(total <= maxBytes) { "La capture dépasse la limite de 32 Mio." }
            output.write(single)
        } else {
            total += count
            require(total <= maxBytes) { "La capture dépasse la limite de 32 Mio." }
            output.write(buffer, 0, count)
        }
    }
    require(total > 0L) { "La capture sélectionnée est vide." }
    return total
}

private fun copyScreenshotToPrivateStorage(context: android.content.Context, source: Uri): Uri {
    val directory = File(context.filesDir, "analysis-captures")
    if (!directory.exists() && !directory.mkdirs()) {
        error("Impossible de créer le dossier des captures.")
    }
    val mimeType = runCatching { context.contentResolver.getType(source) }
        .onFailure(::rethrowFatalAppStorageFailure).getOrNull()?.lowercase()
    val sourceExtension = source.lastPathSegment
        ?.substringAfterLast('.', "")
        ?.lowercase()
    val extension = when (mimeType) {
        "image/jpeg", "image/jpg" -> "jpg"
        "image/png" -> "png"
        "image/webp" -> "webp"
        "image/heic" -> "heic"
        "image/heif" -> "heif"
        "image/gif" -> "gif"
        "image/bmp" -> "bmp"
        "image/avif" -> "avif"
        else -> sourceExtension?.takeIf {
            it in setOf("jpg", "jpeg", "png", "webp", "heic", "heif", "gif", "bmp", "avif")
        } ?: "img"
    }
    val destination = File(directory, "${UUID.randomUUID()}.$extension")
    try {
        val input = context.contentResolver.openInputStream(source)
            ?: error("Impossible de lire la capture sélectionnée.")
        input.use { sourceStream ->
            FileOutputStream(destination).use { output ->
                copyCaptureStreamBounded(sourceStream, output)
                output.fd.sync()
            }
        }
        require(destination.isFile && destination.length() > 0L) {
            "La capture n’a pas été enregistrée correctement."
        }
        return Uri.fromFile(destination)
    } catch (failure: Throwable) {
        destination.delete()
        throw failure
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LandsOfJailAssistantApp(
    repository: GeminiAssistantRepository,
    sharedScreenshotUris: List<Uri>,
    onConsumeSharedUris: (List<Uri>) -> Unit,
    capturedScreenPayload: CapturedScreenPayload?,
    onConsumeCapturedScreen: () -> Unit,
    allianceNotificationRequestCount: Int = 0,
    onAuthenticatedAccessGranted: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val authRepository = remember(context) { SupabaseAuthRepository(context) }
    val gateLanguage = remember {
        val deviceLanguage = java.util.Locale.getDefault().language
        AppLanguage.entries.firstOrNull {
            it.code.equals(deviceLanguage, ignoreCase = true) ||
                (it == AppLanguage.ZH && deviceLanguage.equals("zh", ignoreCase = true))
        } ?: AppLanguage.FR
    }
    var authenticatedUserId by remember {
        mutableStateOf(authRepository.currentSession()?.user_id?.takeIf {
            com.landsofjail.assistant.data.isValidSupabaseUserId(it)
        })
    }
    var sessionVerified by remember { mutableStateOf(false) }
    var resumeGeneration by remember { mutableIntStateOf(0) }

    // The foreground capture service must never outlive the authenticated app gate.
    // ACTION_STOP is intentionally permitted without a session and is idempotent.
    LaunchedEffect(authenticatedUserId, sessionVerified) {
        if (authenticatedUserId == null || !sessionVerified) {
            GameForegroundMonitorService.stop(context)
        }
    }

    DisposableEffect(lifecycleOwner, authRepository) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                // Every return to the foreground closes app access until the session
                // has been refreshed or its still-valid JWT has been checked locally.
                sessionVerified = false
                authenticatedUserId = authRepository.currentSession()?.user_id?.takeIf {
                    com.landsofjail.assistant.data.isValidSupabaseUserId(it)
                }
                resumeGeneration += 1
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(authenticatedUserId, resumeGeneration) {
        if (authenticatedUserId != null) {
            sessionVerified = false
            val initialRefresh = authRepository.refreshSession()
            if (initialRefresh.isSuccess &&
                (initialRefresh.getOrNull()?.user_id?.let { userId -> com.landsofjail.assistant.data.isValidSupabaseUserId(userId) } == true)
            ) {
                authenticatedUserId = initialRefresh.getOrNull()?.user_id
                sessionVerified = true
            } else {
                // A network outage must not sign out a still-valid session. The JWT expiry
                // is checked locally; an expired or unreadable token always fails closed.
                val stored = authRepository.currentSession()
                val stillValid = stored?.user_id == authenticatedUserId &&
                    stored?.access_token?.let { token ->
                        com.landsofjail.assistant.data.isSupabaseAccessTokenValid(token, System.currentTimeMillis())
                    } == true
                if (stillValid) {
                    sessionVerified = true
                } else {
                    authenticatedUserId = null
                    sessionVerified = false
                }
            }

            while (authenticatedUserId != null && sessionVerified) {
                val expectedUserId = authenticatedUserId ?: break
                val stored = authRepository.currentSession()
                if (stored?.user_id != expectedUserId) {
                    authenticatedUserId = null
                    sessionVerified = false
                    break
                }
                val remaining = com.landsofjail.assistant.data.supabaseAccessTokenRemainingMillis(
                    stored.access_token,
                    System.currentTimeMillis()
                ) ?: 0L
                val waitMillis = if (remaining > 5L * 60L * 1000L) {
                    remaining - 5L * 60L * 1000L
                } else {
                    30_000L
                }
                kotlinx.coroutines.delay(waitMillis.coerceAtLeast(1_000L))

                val refreshed = authRepository.refreshSession()
                if (refreshed.isSuccess &&
                    (refreshed.getOrNull()?.user_id?.let { userId -> com.landsofjail.assistant.data.isValidSupabaseUserId(userId) } == true)
                ) {
                    authenticatedUserId = refreshed.getOrNull()?.user_id
                    sessionVerified = true
                } else {
                    val latest = authRepository.currentSession()
                    val tokenStillValid = latest?.user_id == expectedUserId &&
                        latest?.access_token?.let { token ->
                            com.landsofjail.assistant.data.isSupabaseAccessTokenValid(token, System.currentTimeMillis())
                        } == true
                    if (!tokenStillValid) {
                        authenticatedUserId = null
                        sessionVerified = false
                    }
                }
            }
        } else {
            // No session means no app surface or app functionality is mounted.
            sessionVerified = false
        }
    }

    LaunchedEffect(authenticatedUserId, sessionVerified) {
        val userId = authenticatedUserId
        if (sessionVerified && userId != null &&
            com.landsofjail.assistant.data.isValidSupabaseUserId(userId)
        ) {
            onAuthenticatedAccessGranted(userId)
        }
    }

    val onAuthenticated = { userId: String ->
        if (com.landsofjail.assistant.data.isValidSupabaseUserId(userId)) {
            authenticatedUserId = userId
            sessionVerified = false
        }
    }
    val onSignedOut = {
        authenticatedUserId = null
        sessionVerified = false
    }

    if (authenticatedUserId != null && sessionVerified) {
        AuthenticatedLandsOfJailAssistantApp(
            repository = repository,
            sharedScreenshotUris = sharedScreenshotUris,
            onConsumeSharedUris = onConsumeSharedUris,
            capturedScreenPayload = capturedScreenPayload,
            onConsumeCapturedScreen = onConsumeCapturedScreen,
            allianceNotificationRequestCount = allianceNotificationRequestCount,
            authenticatedUserId = authenticatedUserId,
            onAuthenticatedSession = onAuthenticated,
            onSessionInvalidated = onSignedOut
        )
    } else {
        MaterialTheme(colorScheme = darkColorScheme()) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = Color(0xFF0B1220)
            ) {
                Column(
                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        authGateTitle(gateLanguage),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        authGateMessage(gateLanguage),
                        color = Color(0xFFB8C3D1),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(Modifier.height(18.dp))
                    SupabaseAccountCard(
                        language = gateLanguage,
                        onAuthenticatedSession = onAuthenticated,
                        onSignedOut = onSignedOut,
                        authGateOnly = true
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthenticatedLandsOfJailAssistantApp(
    repository: GeminiAssistantRepository,
    sharedScreenshotUris: List<Uri>,
    onConsumeSharedUris: (List<Uri>) -> Unit,
    capturedScreenPayload: CapturedScreenPayload?,
    onConsumeCapturedScreen: () -> Unit,
    allianceNotificationRequestCount: Int,
    authenticatedUserId: String?,
    onAuthenticatedSession: (String) -> Unit,
    onSessionInvalidated: () -> Unit
) {
    val accountId = authenticatedUserId
    if (accountId.isNullOrBlank() ||
        !com.landsofjail.assistant.data.isValidSupabaseUserId(accountId)
    ) {
        AuthenticatedLandsOfJailAssistantAppContent(
            repository, sharedScreenshotUris, onConsumeSharedUris,
            capturedScreenPayload, onConsumeCapturedScreen,
            allianceNotificationRequestCount, authenticatedUserId,
            onAuthenticatedSession, onSessionInvalidated
        )
        return
    }
    val authContext = LocalContext.current
    var recoveryRefreshKey by remember(accountId) { mutableIntStateOf(0) }
    IndividualProfileRestoreRecoveryGate(
        accountId = accountId,
        refreshKey = recoveryRefreshKey,
        onSignOut = {
            val result = SupabaseAuthRepository(authContext).signOut()
            if (result.isSuccess) onSessionInvalidated()
            result.isSuccess
        }
    ) {
        AuthenticatedLandsOfJailAssistantAppContent(
            repository, sharedScreenshotUris, onConsumeSharedUris,
            capturedScreenPayload, onConsumeCapturedScreen,
            allianceNotificationRequestCount, authenticatedUserId,
            onAuthenticatedSession, onSessionInvalidated,
            onRecoveryPending = { recoveryRefreshKey += 1 }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedLandsOfJailAssistantAppContent(
    repository: GeminiAssistantRepository,
    sharedScreenshotUris: List<Uri>,
    onConsumeSharedUris: (List<Uri>) -> Unit,
    capturedScreenPayload: CapturedScreenPayload?,
    onConsumeCapturedScreen: () -> Unit,
    allianceNotificationRequestCount: Int,
    authenticatedUserId: String?,
    onAuthenticatedSession: (String) -> Unit,
    onSessionInvalidated: () -> Unit,
    onRecoveryPending: () -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val authRepository = remember(context) { SupabaseAuthRepository(context) }
    val scope = rememberCoroutineScope()
    // Stage new shares independently from the long-running OCR/review worker.
    // Serializes queue admission with ZIP export: new captures wait until the snapshot is complete.
    val backupExportMutex = remember { Mutex() }
    val analysisQueueStagingMutex = remember { Mutex() }
    val analysisQueueProcessingMutex = remember { Mutex() }
    // One in-flight tactical advice request at a time, shared by manual and post-capture triggers.
    val adviceGenerationMutex = remember { Mutex() }
    val snackbarHostState = remember { SnackbarHostState() }

    val profilePreferences = remember {
        context.getSharedPreferences("loj_assistant", android.content.Context.MODE_PRIVATE)
    }
    val gorillaJson = remember { Json { ignoreUnknownKeys = true } }
    val initialProfileLoad = remember {
        runCatching {
            BackupStorageCoordinator.withExclusive {
            // A recovery journal (including a corrupt/unknown entry) blocks startup
            // migrations and all subsequent autosave until an explicit recovery flow
            // exists. Never let startup treat an unresolved restore as an empty profile.
            check(!LocalProfileRestoreRecoveryStore(context).hasAnyUnresolved()) {
                "Une récupération de profil cloud est en attente. Les écritures automatiques sont bloquées pour protéger les données locales."
            }
            // The first read, all legacy migrations, and their durable commits form one
            // serialized snapshot. Otherwise autosave/retention could write between the
            // initial read and a migration commit, allowing a stale profile list to win.
            val raw = profilePreferences.getString("player_profiles_v1", "[]") ?: "[]"
            val current = gorillaJson.decodeFromString<List<SavedPlayerProfile>>(raw)
            LegacyProfileMigration.validateProfileCollection(current)
            val migrated = LegacyProfileMigration.migrateIfNeeded(context, current, gorillaJson)
            LegacyProfileMigration.validateProfileCollection(migrated)
            val activeId = profilePreferences.getString("active_profile_id", "profile-main") ?: "profile-main"
            check(migrated.isEmpty() || migrated.any { it.id == activeId }) {
                "Le profil actif enregistré ne correspond à aucun profil disponible."
            }
            val migrationKey = "profile_progress_migrated_v1"
            val profilesWithProgress = if (
                !profilePreferences.getBoolean(migrationKey, false) && migrated.isNotEmpty()
            ) {
                val legacyChecks = (0..4).map { profilePreferences.getBoolean("svs_prep_check_$it", false) }
                val legacyPower = profilePreferences.getString("goal_power", "") ?: ""
                val legacyTroops = profilePreferences.getString("goal_troops", "") ?: ""
                val legacyResources = profilePreferences.getString("goal_resources", "") ?: ""
                val migratedProfiles = migrated.map { profile ->
                    if (profile.id == activeId) mergeLegacyProfileProgress(
                        profile = profile,
                        legacyChecks = legacyChecks,
                        legacyPower = legacyPower,
                        legacyTroops = legacyTroops,
                        legacyResources = legacyResources
                    ) else profile
                }
                BackupStorageCoordinator.withExclusive {
                    val durable = gorillaJson.decodeFromString<List<SavedPlayerProfile>>(
                        profilePreferences.getString("player_profiles_v1", "[]") ?: "[]"
                    )
                    val safeProfiles = preserveRetainedAnalysisImagePointers(migratedProfiles, durable)
                    check(profilePreferences.edit()
                        .putBoolean(migrationKey, true)
                        .putString("player_profiles_v1", gorillaJson.encodeToString(safeProfiles))
                        .apply {
                            (0..4).forEach { remove("svs_prep_check_$it") }
                            remove("goal_power")
                            remove("goal_troops")
                            remove("goal_resources")
                        }
                        .commit()) { "Impossible de migrer les objectifs et préparatifs SvS." }
                    safeProfiles
                }
            } else migrated
            val cloudMigrationKey = "profile_cloud_alliance_migrated_v1"
            val profilesWithCloudLink = if (
                !profilePreferences.getBoolean(cloudMigrationKey, false) && profilesWithProgress.isNotEmpty()
            ) {
                val accountPrefs = context.getSharedPreferences("lands_of_jail_account_v1", android.content.Context.MODE_PRIVATE)
                val restoredCloudId = profilePreferences.getString("restored_cloud_alliance_id", "").orEmpty().trim()
                val legacyCloudId = accountPrefs.getString("cloud_alliance_id", "").orEmpty().trim()
                val cloudId = restoredCloudId.ifBlank { legacyCloudId }
                    .takeIf { it.matches(Regex("(?i)^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$")) }
                    .orEmpty()
                val withLink = profilesWithProgress.map { profile ->
                    if (profile.id == activeId && profile.cloudAllianceId.isBlank() && cloudId.isNotBlank()) {
                        profile.copy(cloudAllianceId = cloudId)
                    } else profile
                }
                val safeProfiles = BackupStorageCoordinator.withExclusive {
                    val durable = gorillaJson.decodeFromString<List<SavedPlayerProfile>>(
                        profilePreferences.getString("player_profiles_v1", "[]") ?: "[]"
                    )
                    val safe = preserveRetainedAnalysisImagePointers(withLink, durable)
                    check(profilePreferences.edit()
                        .putBoolean(cloudMigrationKey, true)
                        .putString("player_profiles_v1", gorillaJson.encodeToString(safe))
                        .remove("restored_cloud_alliance_id")
                        .commit()) { "Impossible de migrer le lien cloud de l’alliance." }
                    safe
                }
                check(accountPrefs.edit().remove("cloud_alliance_id").commit()) {
                    "Impossible de nettoyer l’ancien identifiant cloud après sa migration."
                }
                safeProfiles
            } else profilesWithProgress
            val gorillaMigrationKey = "gorilla_history_profile_migrated_v1"
            val profilesWithGorillaHistory = if (
                !profilePreferences.getBoolean(gorillaMigrationKey, false) && profilesWithCloudLink.isNotEmpty()
            ) {
                val legacyRaw = profilePreferences.getString("gorilla_damage_log_v1", "[]") ?: "[]"
                val legacyRuns = gorillaJson.decodeFromString<List<GorillaDamageRecord>>(legacyRaw)
                val migratedProfiles = profilesWithCloudLink.map { profile ->
                    if (profile.id == activeId && profile.gorillaRuns.isEmpty() && legacyRuns.isNotEmpty()) {
                        profile.copy(gorillaRuns = legacyRuns)
                    } else profile
                }
                BackupStorageCoordinator.withExclusive {
                    val durable = gorillaJson.decodeFromString<List<SavedPlayerProfile>>(
                        profilePreferences.getString("player_profiles_v1", "[]") ?: "[]"
                    )
                    val safeProfiles = preserveRetainedAnalysisImagePointers(migratedProfiles, durable)
                    check(profilePreferences.edit()
                        .putString("player_profiles_v1", gorillaJson.encodeToString(safeProfiles))
                        .putBoolean(gorillaMigrationKey, true)
                        .remove("gorilla_damage_log_v1")
                        .commit()) { "Impossible de migrer l’ancien historique Gorille vers le profil actif." }
                    safeProfiles
                }
            } else profilesWithCloudLink
            Triple(profilesWithGorillaHistory, activeId, false)
            }
        }.getOrElse { failure ->
            rethrowFatalAppStorageFailure(failure)
            Triple(emptyList<SavedPlayerProfile>(), "profile-main", true)
        }
    }
    var savedProfiles by remember { mutableStateOf(initialProfileLoad.first) }
    var activeProfileId by remember { mutableStateOf(initialProfileLoad.second) }
    var profileStorageLoadFailed by remember { mutableStateOf(initialProfileLoad.third) }
    val initialProfile = savedProfiles.firstOrNull { it.id == activeProfileId }
    var currentLang by remember {
        mutableStateOf(AppLanguage.entries.firstOrNull { it.code == initialProfile?.languageCode } ?: AppLanguage.FR)
    }
    var currentTab by remember { mutableStateOf(AssistantTab.TABLEAU) }
    var resourceInitialSubTab by remember { mutableStateOf(ResourceSubTab.INVENTAIRE) }
    LaunchedEffect(allianceNotificationRequestCount) {
        if (allianceNotificationRequestCount > 0) currentTab = AssistantTab.ALLIANCE
    }
    var playerRole by remember {
        mutableStateOf(PlayerRole.entries.firstOrNull { it.name == initialProfile?.playerRoleName } ?: PlayerRole.POLYVALENT_F2P)
    }
    val packageFilter = UsageStatsDetector.DEFAULT_GAME_PACKAGE_KEYWORD
    var showLanguageMenu by remember { mutableStateOf(false) }
    var showNavigationMenu by remember { mutableStateOf(false) }
    var showImportConfirm by remember { mutableStateOf(false) }
    var adoptionExportProfileId by remember { mutableStateOf<String?>(null) }
    var pendingAdoptionProfileId by remember { mutableStateOf<String?>(null) }
    var pendingGuestClaim by remember { mutableStateOf<Triple<String, String, String>?>(null) }
    var pendingAdoptionUri by remember { mutableStateOf<Uri?>(null) }
    var pendingAdoptionReport by remember { mutableStateOf<PlayerProfileBackupArchive.Report?>(null) }
    var isAdoptingProfile by remember { mutableStateOf(false) }
    // Prevent stale Compose state from overwriting a ZIP restore while the UI reloads.
    var pauseProfileAutosave by remember { mutableStateOf(false) }
    var isBackupExporting by remember { mutableStateOf(false) }
    var isBackupImporting by remember { mutableStateOf(false) }
    // Keep backup actions mutually exclusive while Android's SAF picker is open.
    var isBackupPickerOpen by remember { mutableStateOf(false) }
    var backupRestoreGeneration by remember { mutableIntStateOf(0) }
    var showCreateProfileDialog by remember { mutableStateOf(false) }
    var newProfileName by remember { mutableStateOf("") }

    var hasUsagePermission by remember { mutableStateOf(UsageStatsDetector.hasUsageStatsPermission(context)) }
    val isMonitoringRunning by GameForegroundMonitorService.isRunning.collectAsState()
    val isGameForeground by GameForegroundMonitorService.detectedGameForeground.collectAsState()

    var analyses by remember { mutableStateOf(initialProfile?.analyses ?: emptyList()) }
    var heroes by remember { mutableStateOf(initialProfile?.heroes ?: emptyList()) }
    var robots by remember { mutableStateOf(initialProfile?.robots ?: emptyList()) }
    var reviewRobots by remember { mutableStateOf<List<RobotRecord>>(emptyList()) }
    var pendingReview by remember { mutableStateOf<ScreenshotAnalysis?>(null) }
    var reviewHeroes by remember { mutableStateOf<List<HeroRecord>>(emptyList()) }
    var pendingReviewCompletion by remember { mutableStateOf<CompletableDeferred<Boolean>?>(null) }
    var pendingReviewSourceCapturedAtEpochMillis by remember { mutableStateOf<Long?>(null) }
    var resources by remember { mutableStateOf(initialProfile?.resources ?: emptyList()) }
    var eventRecords by remember { mutableStateOf(initialProfile?.eventRecords ?: emptyList()) }
    var svsPreparationChecks by remember { mutableStateOf(initialProfile?.svsPreparationChecks ?: List(5) { false }) }
    var objectivePower by remember { mutableStateOf(initialProfile?.objectivePower ?: "") }
    var objectiveTroops by remember { mutableStateOf(initialProfile?.objectiveTroops ?: "") }
    var objectiveResources by remember { mutableStateOf(initialProfile?.objectiveResources ?: "") }
    var currentPower by remember { mutableStateOf(initialProfile?.currentPower) }
    var forticladLevel by remember { mutableIntStateOf(initialProfile?.forticladLevel ?: 0) }
    var forticladBuildings by remember { mutableStateOf(initialProfile?.forticladBuildings ?: emptyMap()) }
    var forticladLabProgress by remember { mutableStateOf(initialProfile?.forticladLabProgress ?: emptyMap()) }
    var allianceWorkspace by remember { mutableStateOf(initialProfile?.allianceWorkspace ?: AllianceWorkspace()) }
    var cloudAllianceId by remember { mutableStateOf(initialProfile?.cloudAllianceId.orEmpty()) }

    val analysisQueuePreferences = remember(context) {
        context.getSharedPreferences("capture_analysis_queue_v1", android.content.Context.MODE_PRIVATE)
    }
    val sharedScreenshotInboxPreferences = remember(context) {
        context.getSharedPreferences("pending_shared_screenshot_inbox_v1", android.content.Context.MODE_PRIVATE)
    }
    var isAnalyzing by remember { mutableStateOf(false) }
    var singleAnalysisPercent by remember { mutableIntStateOf(0) }
    var analysisQueue by remember(activeProfileId) {
        mutableStateOf(loadPersistedAnalysisQueue(context, analysisQueuePreferences, activeProfileId))
    }
    var isQueueRunning by remember { mutableStateOf(false) }
    // Count callers waiting for or performing staging, not just the lock owner.
    var pendingQueueStaging by remember { mutableIntStateOf(0) }
    val isQueueStaging = pendingQueueStaging > 0
    var errorMessage by remember { mutableStateOf<String?>(null) }
    fun replaceAnalysisQueue(next: List<AndroidQueuedUri>): Boolean {
        // Queue commits share the storage lock with orphan cleanup and backup I/O,
        // so cleanup cannot delete a file based on a queue snapshot that is changing.
        val persisted = BackupStorageCoordinator.withExclusive {
            persistAnalysisQueue(analysisQueuePreferences, activeProfileId, next)
        }
        if (!persisted) {
            errorMessage = "Impossible d’enregistrer la file de captures. Vérifie l’espace disponible."
            return false
        }
        analysisQueue = next
        return true
    }
    val giftCodePrefs = remember(context) { context.getSharedPreferences("gift_codes_cache_v1", android.content.Context.MODE_PRIVATE) }
    var giftCodeSnapshot by remember { mutableStateOf(
        runCatching { gorillaJson.decodeFromString<GiftCodeSnapshot>(giftCodePrefs.getString("snapshot", "") ?: "") }
            .onFailure(::rethrowFatalAppStorageFailure)
            .getOrElse { GiftCodeRepository.initialSnapshot() }
    ) }
    var giftCodesRefreshing by remember { mutableStateOf(false) }
    val giftCodeRefreshMutex = remember { Mutex() }
    fun refreshGiftCodes() {
        if (giftCodesRefreshing) return
        scope.launch {
            // The state flag updates on the coroutine dispatcher; the mutex also
            // closes the rapid-tap window before that update is observable.
            if (!giftCodeRefreshMutex.tryLock()) return@launch
            giftCodesRefreshing = true
            try {
                val previous = giftCodeSnapshot
                val refreshed = withContext(Dispatchers.IO) { GiftCodeRepository.refresh(previous) }
                giftCodeSnapshot = refreshed
                val preferences = giftCodePrefs.edit()
                    .putString("snapshot", gorillaJson.encodeToString(refreshed))
                // A total outage must not suppress the next automatic retry for six hours.
                if (GiftCodeRepository.hasSuccessfulSourceRefresh(refreshed)) {
                    preferences.putLong("last_check_at", System.currentTimeMillis())
                }
                preferences.apply()
            } catch (error: Exception) {
                rethrowCancellationOrFatalAppStorageFailure(error)
                errorMessage = error.message ?: "Actualisation des codes impossible."
            } finally {
                giftCodesRefreshing = false
                giftCodeRefreshMutex.unlock()
            }
        }
    }
    LaunchedEffect(Unit) {
        try {
            withContext(Dispatchers.IO) {
                PlayerProfileBackupArchive.cleanupOrphanedRestoredImages(context)
            }
            withContext(Dispatchers.IO) {
                // Take the same storage lock as capture publication, inbox draining,
                // profile autosave and ZIP backup before snapshotting references and
                // deleting orphan files. This prevents a stale reference snapshot
                // from racing a durable capture/queue update.
                BackupStorageCoordinator.withExclusive {
                    OrphanedAnalysisCaptureCleanup.deleteAbandoned(
                        context,
                        analysisQueuePreferences,
                        profilePreferences
                    )
                    com.landsofjail.assistant.capture.CaptureTempFileCleanup.deleteAbandoned(
                        File(context.filesDir, "captures")
                    )
                    OrphanedCaptureSourceCleanup.deleteAbandoned(context, analysisQueuePreferences)
                }
            }
        } catch (failure: Exception) {
            rethrowCancellationOrFatalAppStorageFailure(failure)
            errorMessage = failure.message ?: "Nettoyage des sauvegardes temporaires impossible."
        }
        val lastCheck = giftCodePrefs.getLong("last_check_at", 0L)
        if (GiftCodeRepository.shouldAutoRefresh(lastCheck, System.currentTimeMillis())) {
            refreshGiftCodes()
        }
    }
    // Tactical Coach inputs belong to the selected player. Never carry calculator
    // selections or a march-capacity value into another player's advice session.
    var selectedAdviceMode by remember(activeProfileId) { mutableStateOf(AdviceMode.TRIAL_CAGE) }
    var selectedEventPosition by remember(activeProfileId) { mutableStateOf("joiner") }
    var marchCapacityInput by remember(activeProfileId) { mutableStateOf("") }
    var selectedGorilla by remember(activeProfileId) { mutableStateOf("") }
    var adviceResult by remember { mutableStateOf<TacticalAdviceResult?>(null) }
    var isFetchingAdvice by remember { mutableStateOf(false) }
    var gorillaRuns by remember {
        mutableStateOf(
            initialProfile?.gorillaRuns.orEmpty()
        )
    }

    fun snapshotProfile(id: String, name: String) = SavedPlayerProfile(
        id = id,
        name = name,
        languageCode = currentLang.code,
        playerRoleName = playerRole.name,
        analyses = analyses,
        heroes = heroes,
        robots = robots,
        resources = resources,
        currentPower = currentPower,
        forticladLevel = forticladLevel,
        forticladBuildings = forticladBuildings,
        forticladLabProgress = forticladLabProgress,
        gorillaRuns = gorillaRuns,
        eventRecords = eventRecords,
        allianceWorkspace = allianceWorkspace,
        cloudAllianceId = cloudAllianceId,
        svsPreparationChecks = svsPreparationChecks,
        objectivePower = objectivePower,
        objectiveTroops = objectiveTroops,
        objectiveResources = objectiveResources
    )

    // A login performed from the root gate must offer the same verified guest-profile
    // association as a login performed later from Settings.
    LaunchedEffect(authenticatedUserId, activeProfileId) {
        val userId = authenticatedUserId
        if (userId != null &&
            com.landsofjail.assistant.data.isValidSupabaseUserId(userId) &&
            pendingGuestClaim == null
        ) {
            val owner = ProfileOwnershipStore(profilePreferences).read().ownerOf(activeProfileId)
            if (owner == PlayerProfileOwnership.Guest) {
                val currentName = savedProfiles.firstOrNull { it.id == activeProfileId }?.name ?: "Compte principal"
                val fingerprint = ProfileOwnershipRegistry.fingerprint(
                    gorillaJson.encodeToString(snapshotProfile(activeProfileId, currentName))
                )
                pendingGuestClaim = Triple(userId, activeProfileId, fingerprint)
            }
        }
    }

    fun switchGameProfile(target: SavedPlayerProfile) {
        // A profile switch during ZIP export could leave the just-edited profile only
        // in Compose state while the exporter snapshots the previous durable preferences.
        // Keep profile identity stable until export/import/adoption has fully completed.
        if (isBackupExporting || isBackupImporting || pauseProfileAutosave ||
            backupExportMutex.isLocked || isAdoptingProfile ||
            isQueueStaging || isAnalyzing || isQueueRunning ||
            analysisQueue.any { it.status == "waiting" || it.status == "analyzing" } ||
            hasUnresolvedCaptureBackupState(analysisQueuePreferences, sharedScreenshotInboxPreferences) ||
            pendingReview != null || pendingReviewCompletion != null ||
            capturedScreenPayload != null || sharedScreenshotUris.isNotEmpty()
        ) {
            scope.launch {
                snackbarHostState.showSnackbar(
                    "Termine la sauvegarde, la restauration ou les captures en cours avant de changer de profil."
                )
            }
            return
        }
        // Invalidate queued autosaves before switching the active profile.
        BackupStorageCoordinator.invalidatePendingAutosaves()
        val currentName = savedProfiles.firstOrNull { it.id == activeProfileId }?.name ?: "Compte principal"
        val currentSnapshot = snapshotProfile(activeProfileId, currentName)
        savedProfiles = (savedProfiles.filterNot { it.id == activeProfileId } + currentSnapshot)
        activeProfileId = target.id
        currentLang = AppLanguage.entries.firstOrNull { it.code == target.languageCode } ?: AppLanguage.FR
        playerRole = PlayerRole.entries.firstOrNull { it.name == target.playerRoleName } ?: PlayerRole.POLYVALENT_F2P
        analyses = target.analyses
        heroes = target.heroes
        robots = target.robots
        resources = target.resources
        currentPower = target.currentPower
        forticladLevel = target.forticladLevel.coerceIn(0, 10)
        forticladBuildings = target.forticladBuildings
        forticladLabProgress = target.forticladLabProgress
        gorillaRuns = target.gorillaRuns
        eventRecords = target.eventRecords
        svsPreparationChecks = target.svsPreparationChecks
        objectivePower = target.objectivePower
        objectiveTroops = target.objectiveTroops
        objectiveResources = target.objectiveResources
        allianceWorkspace = target.allianceWorkspace
        cloudAllianceId = target.cloudAllianceId
        adviceResult = null
        currentTab = AssistantTab.TABLEAU
    }

    fun reloadProfilesAfterBackupRestore() = BackupStorageCoordinator.withExclusive {
        val restoredFromArchive = runCatching {
            val raw = profilePreferences.getString("player_profiles_v1", "[]") ?: "[]"
            gorillaJson.decodeFromString<List<SavedPlayerProfile>>(raw).also {
                LegacyProfileMigration.validateProfileCollection(it)
            }
        }.getOrElse { failure ->
            rethrowFatalAppStorageFailure(failure)
            throw IllegalStateException("Les profils restaurés ne peuvent pas être relus.", failure)
        }
        val restoredActiveId = profilePreferences.getString("active_profile_id", "profile-main") ?: "profile-main"
        val accountPrefs = context.getSharedPreferences("lands_of_jail_account_v1", android.content.Context.MODE_PRIVATE)
        val restoredCloudId = profilePreferences.getString("restored_cloud_alliance_id", "").orEmpty().trim()
            .takeIf { it.matches(Regex("(?i)^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$")) }
            .orEmpty()
        val legacyProgressKeys = (0..4).map { "svs_prep_check_$it" } +
            listOf("goal_power", "goal_troops", "goal_resources")
        val hasLegacyProgress = legacyProgressKeys.any(profilePreferences::contains)
        val restored = if (hasLegacyProgress) {
            val migrated = restoredFromArchive.map { profile ->
                if (profile.id == restoredActiveId) mergeLegacyProfileProgress(
                    profile = profile,
                    legacyChecks = (0..4).map {
                        profilePreferences.getBoolean("svs_prep_check_$it", false)
                    },
                    legacyPower = profilePreferences.getString("goal_power", "") ?: "",
                    legacyTroops = profilePreferences.getString("goal_troops", "") ?: "",
                    legacyResources = profilePreferences.getString("goal_resources", "") ?: ""
                ) else profile
            }
            BackupStorageCoordinator.withExclusive {
                val durable = gorillaJson.decodeFromString<List<SavedPlayerProfile>>(
                    profilePreferences.getString("player_profiles_v1", "[]") ?: "[]"
                )
                val safeProfiles = preserveRetainedAnalysisImagePointers(migrated, durable)
                check(profilePreferences.edit()
                    .putString("player_profiles_v1", gorillaJson.encodeToString(safeProfiles))
                    .apply { legacyProgressKeys.forEach(::remove) }
                    .commit()) { "Impossible de migrer les objectifs de l’ancienne sauvegarde." }
                safeProfiles
            }
        } else restoredFromArchive
        var restoredWithCloudLink = restored.map { profile ->
            if (profile.id == restoredActiveId && profile.cloudAllianceId.isBlank() && restoredCloudId.isNotBlank()) {
                profile.copy(cloudAllianceId = restoredCloudId)
            } else profile
        }
        if (restoredCloudId.isNotBlank()) {
            val safeProfiles = BackupStorageCoordinator.withExclusive {
                val durable = gorillaJson.decodeFromString<List<SavedPlayerProfile>>(
                    profilePreferences.getString("player_profiles_v1", "[]") ?: "[]"
                )
                val safe = preserveRetainedAnalysisImagePointers(restoredWithCloudLink, durable)
                check(profilePreferences.edit()
                    .putString("player_profiles_v1", gorillaJson.encodeToString(safe))
                    .remove("restored_cloud_alliance_id")
                    .commit()) { "Impossible de rattacher l’alliance cloud au profil restauré." }
                safe
            }
            restoredWithCloudLink = safeProfiles
            check(accountPrefs.edit().remove("cloud_alliance_id").commit()) {
                "Impossible de nettoyer l’ancien lien cloud global."
            }
        }
        val active = restoredWithCloudLink.firstOrNull { it.id == restoredActiveId }
            ?: throw IllegalStateException("Le profil actif restauré est introuvable.")
        // Keep the in-memory profile list aligned with the legacy cloud-link migration above.
        savedProfiles = restoredWithCloudLink
        activeProfileId = restoredActiveId
        currentLang = AppLanguage.entries.firstOrNull { it.code == active.languageCode } ?: AppLanguage.FR
        playerRole = PlayerRole.entries.firstOrNull { it.name == active.playerRoleName } ?: PlayerRole.POLYVALENT_F2P
        analyses = active.analyses
        heroes = active.heroes
        robots = active.robots
        resources = active.resources
        currentPower = active.currentPower
        forticladLevel = active.forticladLevel.coerceIn(0, 10)
        forticladBuildings = active.forticladBuildings
        forticladLabProgress = active.forticladLabProgress
        eventRecords = active.eventRecords
        svsPreparationChecks = active.svsPreparationChecks
        objectivePower = active.objectivePower
        objectiveTroops = active.objectiveTroops
        objectiveResources = active.objectiveResources
        gorillaRuns = active.gorillaRuns
        allianceWorkspace = active.allianceWorkspace
        cloudAllianceId = active.cloudAllianceId
        profileStorageLoadFailed = false
        adviceResult = null
        pendingReview = null
        currentTab = AssistantTab.TABLEAU
    }

    /**
     * Full cloud ZIP restore. The downloaded archive is verified before this callback;
     * import still runs the complete ZIP manifest, checksum, path and rollback validation.
     */
    fun restoreCloudArchive(archiveFile: File): Boolean {
        if (profileStorageLoadFailed) {
            archiveFile.delete()
            errorMessage = "Le stockage local est en erreur. Restauration ZIP bloquée pour protéger les données."
            return false
        }
        if (isBackupExporting || isBackupImporting || pauseProfileAutosave || isAdoptingProfile ||
            backupExportMutex.isLocked || isQueueStaging || isAnalyzing || isQueueRunning ||
            analysisQueue.any { it.status == "waiting" || it.status == "analyzing" } ||
            hasUnresolvedCaptureBackupState(analysisQueuePreferences, sharedScreenshotInboxPreferences) ||
            pendingReview != null || pendingReviewCompletion != null ||
            capturedScreenPayload != null || sharedScreenshotUris.isNotEmpty()
        ) {
            archiveFile.delete()
            scope.launch {
                snackbarHostState.showSnackbar(
                    "Restauration ZIP annulée : termine les captures et sauvegardes en cours avant de remplacer les données de cette tablette."
                )
            }
            return false
        }
        isBackupImporting = true
        pauseProfileAutosave = true
        BackupStorageCoordinator.invalidatePendingAutosaves()
        scope.launch {
            try {
                val result = runCatching {
                    withContext(Dispatchers.IO) {
                        PlayerProfileBackupArchive.importFromFile(context, archiveFile) {
                            check(!hasUnresolvedCaptureBackupState(
                                analysisQueuePreferences,
                                sharedScreenshotInboxPreferences
                            )) {
                                "Restauration ZIP annulée : une capture est arrivée pendant le téléchargement. Termine-la puis réessaie."
                            }
                        }
                    }
                }
                result.onSuccess { report ->
                    runCatching { reloadProfilesAfterBackupRestore() }
                        .onSuccess {
                            backupRestoreGeneration += 1
                            pauseProfileAutosave = false
                            snackbarHostState.showSnackbar(
                                "Restauration cloud terminée : ${report.profiles} profil(s), ${report.images} image(s). Les données du téléphone sont conservées."
                            )
                        }
                        .onFailure { failure ->
                            rethrowCancellationOrFatalAppStorageFailure(failure)
                            snackbarHostState.showSnackbar(
                                failure.message
                                    ?: "Les données sont restaurées, mais l'écran n'a pas pu être actualisé. Ferme et relance l'application avant toute modification."
                            )
                        }
                }.onFailure { failure ->
                    pauseProfileAutosave = false
                    rethrowCancellationOrFatalAppStorageFailure(failure)
                    snackbarHostState.showSnackbar(
                        failure.message ?: "Échec de la restauration ZIP cloud. Les données locales précédentes sont conservées."
                    )
                }
            } finally {
                archiveFile.delete()
                isBackupImporting = false
            }
        }
        return true
    }

    fun restoreCloudPlayerProfile(
        incoming: SavedPlayerProfile,
        cloudOwnerUserId: String,
        progressionProfile: ProgressionPlayerProfile?,
        cloudUpdatedAt: String
    ) {
        if (profileStorageLoadFailed) {
            errorMessage = "Le stockage local est en erreur. Restauration cloud bloquée pour protéger les données."
            return
        }
        if (isBackupExporting || isBackupImporting || pauseProfileAutosave ||
            backupExportMutex.isLocked || isAdoptingProfile ||
            isQueueStaging || isAnalyzing || isQueueRunning ||
            analysisQueue.any { it.status == "waiting" || it.status == "analyzing" } ||
            hasUnresolvedCaptureBackupState(analysisQueuePreferences, sharedScreenshotInboxPreferences) ||
            pendingReview != null || pendingReviewCompletion != null ||
            capturedScreenPayload != null || sharedScreenshotUris.isNotEmpty()
        ) {
            scope.launch {
                snackbarHostState.showSnackbar(
                    "Restauration du profil cloud refusée : termine d'abord la sauvegarde, la restauration ou l'adoption déjà en cours."
                )
            }
            return
        }
        val currentName = savedProfiles.firstOrNull { it.id == activeProfileId }?.name ?: "Compte principal"
        val currentSnapshot = snapshotProfile(activeProfileId, currentName)
        val localProfiles = savedProfiles.filterNot { it.id == activeProfileId } + currentSnapshot
        val existing = localProfiles.firstOrNull { it.id == incoming.id }
        val localImageUris = existing?.analyses.orEmpty()
            .filter { it.id.isNotBlank() && it.imageUriString.isNotBlank() }
            .associate { it.id to it.imageUriString }
        // Never trust a URI received from cloud JSON. Reattach only local images
        // already owned by a matching analysis ID on this device.
        val restored = incoming.copy(
            name = incoming.name.trim(),
            analyses = incoming.analyses.map { analysis ->
                analysis.copy(imageUriString = localImageUris[analysis.id].orEmpty())
            }
        )
        val nextProfiles = (localProfiles.filterNot { it.id == restored.id } + restored)
        if (!incoming.id.matches(Regex("[A-Za-z0-9_-]{8,80}")) ||
            incoming.name.trim().length !in 1..32 || nextProfiles.size > 100
        ) {
            errorMessage = "Le profil cloud contient des données invalides ou dépasse la limite de profils."
            return
        }
        scope.launch {
            pauseProfileAutosave = true
            try {
                val restoredResult = runCatching {
                    require(cloudUpdatedAt.isNotBlank() && cloudUpdatedAt.length <= 80) {
                        "Révision cloud absente ou invalide : restauration refusée."
                    }
                    val ownershipStore = ProfileOwnershipStore(profilePreferences)
                    // Lock order is session -> profile storage, matching explicit adoption.
                    // This prevents sign-out/account switch between owner verification and commit.
                    authRepository.withSessionLock {
                        withContext(Dispatchers.IO) {
                            BackupStorageCoordinator.withExclusive {
                                BackupStorageCoordinator.invalidatePendingAutosaves()
                                check(!hasUnresolvedCaptureBackupState(
                                    analysisQueuePreferences,
                                    sharedScreenshotInboxPreferences
                                )) {
                                    "Restauration cloud refusée : une capture est en attente ou en quarantaine. Termine-la avant de remplacer ce profil."
                                }
                                val authenticatedUserId = authRepository.currentSession()?.user_id.orEmpty()
                                val ownershipResult = ownershipStore.read().assignRestoredCloudProfile(
                                    profileId = restored.id,
                                    cloudOwnerUserId = cloudOwnerUserId,
                                    authenticatedUserId = authenticatedUserId
                                )
                                val acceptedOwnership = ownershipResult as? com.landsofjail.assistant.data.AdoptionResult.Accepted
                                    ?: error("Restauration refusée : le compte connecté ne correspond pas au propriétaire du profil cloud ou le profil appartient à un autre compte.")
                                // Retention may have cleared an image URI after the UI snapshot
                                // was prepared. Preserve that durable tombstone before replacing
                                // the profile so cloud restore cannot resurrect a deleted file.
                                val durableProfileJson = profilePreferences.getString("player_profiles_v1", "[]") ?: "[]"
                                val durableProfiles = gorillaJson.decodeFromString<List<SavedPlayerProfile>>(durableProfileJson)
                                val journalProfiles = if (currentSnapshot.id == restored.id) {
                                    durableProfiles.filterNot { it.id == restored.id } + currentSnapshot
                                } else durableProfiles
                                val safeNextProfiles = preserveRetainedAnalysisImagePointers(nextProfiles, durableProfiles)
                                val recoveryStore = LocalProfileRestoreRecoveryStore(context)
                                val syncPreferences = context.getSharedPreferences(
                                    CloudProfileSyncStatusStore.PREFERENCES_NAME, android.content.Context.MODE_PRIVATE
                                )
                                val previousLocalProfile = if (currentSnapshot.id == restored.id) currentSnapshot
                                    else durableProfiles.firstOrNull { it.id == restored.id }
                                val imageSourceProfile = previousLocalProfile ?: SavedPlayerProfile(
                                    id = restored.id, name = restored.name, analyses = emptyList()
                                )
                                val imageReport = LocalProfileRestoreImageInspector.inspect(context, imageSourceProfile)
                                check(imageReport.canRecoverAllImages) {
                                    "Restauration cloud refusée : certaines images locales du profil cible ne peuvent pas être sauvegardées."
                                }
                                val operationId = "restore_" + UUID.randomUUID().toString().replace("-", "")
                                val imageStore = LocalProfileRestoreImageStore(context)
                                val imageManifest = imageStore.prepare(restored.id, authenticatedUserId, operationId, imageReport)
                                    ?: error("Impossible de préparer une copie vérifiée des images locales.")
                                val incomingCloudSnapshot = incoming.copy(
                                    name = incoming.name.trim(),
                                    analyses = incoming.analyses.map { it.copy(imageUriString = "") }
                                )
                                val cloudProgressionJson = progressionProfile?.let { ProgressionProfileCodec.encode(it) }
                                val preparedJournal = runCatching {
                                    recoveryStore.prepare(
                                        profileId = restored.id,
                                        accountId = authenticatedUserId,
                                        operationId = operationId,
                                        profileJson = gorillaJson.encodeToString(journalProfiles),
                                        progressionJson = profilePreferences.getString("progression_profile_${restored.id}", null),
                                        ownershipRegistryJson = profilePreferences.getString(ProfileOwnershipStore.KEY, null),
                                        additionalPreferences = recoveryStore.captureAdditionalPreferences(profilePreferences, syncPreferences, restored.id, authenticatedUserId),
                                        imageManifest = imageManifest,
                                        cloudProfileJson = gorillaJson.encodeToString(incomingCloudSnapshot),
                                        cloudProgressionJson = cloudProgressionJson,
                                        cloudOwnerUserId = cloudOwnerUserId,
                                        cloudUpdatedAt = cloudUpdatedAt
                                    )
                                }.getOrElse { failure ->
                                    rethrowCancellationOrFatalAppStorageFailure(failure)
                                    imageStore.deleteAfterJournalResolved(restored.id, authenticatedUserId, operationId)
                                    throw failure
                                }
                                check(preparedJournal != null) {
                                    "Journal de récupération déjà présent ou impossible à vérifier. Restauration bloquée."
                                }
                                val editor = profilePreferences.edit()
                                    .putString("player_profiles_v1", gorillaJson.encodeToString(safeNextProfiles))
                                    .putString("active_profile_id", restored.id)
                                    .putBoolean("gorilla_history_profile_migrated_v1", true)
                                    .remove("gorilla_damage_log_v1")
                                val progressionKey = "progression_profile_${restored.id}"
                                val migrationKey = "progression_profile_migrated_${restored.id}"
                                if (progressionProfile != null) {
                                    require(progressionProfile.profileId == restored.id) {
                                        "Les données du Coach ne correspondent pas au profil restauré."
                                    }
                                    editor.putString(
                                        progressionKey,
                                        ProgressionProfileCodec.encode(progressionProfile)
                                    ).putBoolean(migrationKey, true)
                                } else {
                                    // A legacy cloud row without Coach data must not inherit stale
                                    // progression left on this device for the same profile ID.
                                    editor.remove(progressionKey).putBoolean(migrationKey, true)
                                }
                                editor.putString(
                                    "restore_operation_${restored.id}",
                                    recoveryStore.operationMarkerValue(restored.id, authenticatedUserId, operationId)
                                )
                                ownershipStore.writeTo(editor, acceptedOwnership.registry)
                                check(editor.commit()) {
                                    "Impossible d’enregistrer atomiquement le profil cloud et son propriétaire sur cet appareil."
                                }
                                val expectedProfileJson = gorillaJson.encodeToString(safeNextProfiles)
                                check(profilePreferences.getString("player_profiles_v1", null) == expectedProfileJson) {
                                    "Le profil cloud relu après commit ne correspond pas au profil écrit."
                                }
                                val expectedCoachJson = cloudProgressionJson
                                check(profilePreferences.contains("progression_profile_${restored.id}") == (expectedCoachJson != null) &&
                                    (expectedCoachJson == null || profilePreferences.getString("progression_profile_${restored.id}", null) == expectedCoachJson)
                                ) { "Les données du Coach ne correspondent pas après le commit cloud." }
                                check(ProfileOwnershipStore(profilePreferences).read() == acceptedOwnership.registry) {
                                    "Le registre de propriété relu diffère après le commit cloud."
                                }
                                check(recoveryStore.markCommitted(restored.id, authenticatedUserId, operationId) != null) {
                                    "Profil écrit, mais journal de récupération non confirmé. Reprise obligatoire avant utilisation."
                                }
                                safeNextProfiles
                            }
                        }
                    }
                }
                restoredResult.onSuccess { committedProfiles ->
                    val syncStatusStore = CloudProfileSyncStatusStore(
                        context.getSharedPreferences(CloudProfileSyncStatusStore.PREFERENCES_NAME, android.content.Context.MODE_PRIVATE)
                    )
                    val syncStatusSaved = syncStatusStore.writeExact(
                        CloudProfileSyncStatusStore.Status(
                            profileId = restored.id, accountId = cloudOwnerUserId,
                            state = CloudProfileSyncStatusStore.State.SYNCED,
                            updatedAtMs = System.currentTimeMillis().coerceAtLeast(0L),
                            remoteRevision = cloudUpdatedAt
                        )
                    )
                    val recoveryFinalized = if (syncStatusSaved) {
                        val recoveryStore = LocalProfileRestoreRecoveryStore(context)
                        val operationId = recoveryStore.read(restored.id, cloudOwnerUserId)?.operationId
                        val markerCleared = profilePreferences.edit()
                            .remove("restore_operation_${restored.id}")
                            .commit() && !profilePreferences.contains("restore_operation_${restored.id}")
                        markerCleared && operationId != null &&
                            recoveryStore.resolve(restored.id, cloudOwnerUserId, operationId)
                    } else false
                    val syncBaselineSaved = syncStatusSaved && recoveryFinalized
                    val committedActive = committedProfiles.firstOrNull { it.id == restored.id }
                        ?: error("Le profil cloud validé est introuvable après enregistrement.")
                    savedProfiles = committedProfiles
                    activeProfileId = committedActive.id
                    currentLang = AppLanguage.entries.firstOrNull { it.code == committedActive.languageCode } ?: AppLanguage.FR
                    playerRole = PlayerRole.entries.firstOrNull { it.name == committedActive.playerRoleName } ?: PlayerRole.POLYVALENT_F2P
                    analyses = committedActive.analyses
                    heroes = committedActive.heroes
                    robots = committedActive.robots
                    resources = committedActive.resources
                    currentPower = committedActive.currentPower
                    forticladLevel = committedActive.forticladLevel.coerceIn(0, 10)
                    forticladBuildings = committedActive.forticladBuildings
                    forticladLabProgress = committedActive.forticladLabProgress
                    gorillaRuns = committedActive.gorillaRuns
                    eventRecords = committedActive.eventRecords
                    allianceWorkspace = committedActive.allianceWorkspace
                    cloudAllianceId = committedActive.cloudAllianceId
                    svsPreparationChecks = committedActive.svsPreparationChecks
                    objectivePower = committedActive.objectivePower
                    objectiveTroops = committedActive.objectiveTroops
                    objectiveResources = committedActive.objectiveResources
                    adviceResult = null
                    pendingReview = null
                    currentTab = AssistantTab.TABLEAU
                    snackbarHostState.showSnackbar(
                        if (syncBaselineSaved) {
                            "Profil « ${restored.name} » restauré et révision cloud enregistrée. Les autres profils locaux sont conservés."
                        } else {
                            "Profil « ${restored.name} » restauré, mais sa révision cloud n'a pas pu être enregistrée. La prochaine synchronisation sera bloquée par sécurité ; actualise les sauvegardes cloud."
                        }
                    )
                }.onFailure { failure ->
                    rethrowCancellationOrFatalAppStorageFailure(failure)
                    errorMessage = failure.message ?: "Restauration cloud impossible."
                }
            } finally {
                BackupStorageCoordinator.invalidatePendingAutosaves()
                // A failed post-commit verification leaves a durable recovery journal.
                // Immediately remount the recovery gate instead of returning to a screen
                // whose autosave could overwrite the only recoverable cloud/local copy.
                val recoveryPending = withContext(kotlinx.coroutines.NonCancellable + Dispatchers.IO) {
                    BackupStorageCoordinator.withExclusive {
                        LocalProfileRestoreRecoveryStore(context).hasAnyUnresolved()
                    }
                }
                if (recoveryPending) {
                    pauseProfileAutosave = true
                    onRecoveryPending()
                } else {
                    pauseProfileAutosave = false
                }
            }
        }
    }


    fun restoreMissingCloudProfiles(
        cloudRows: List<SupabaseAuthRepository.GameAccountProfileCloud>
    ) {
        if (profileStorageLoadFailed || isBackupPickerOpen || isBackupExporting || isBackupImporting ||
            backupExportMutex.isLocked || pauseProfileAutosave || isAdoptingProfile ||
            isQueueStaging || isAnalyzing || isQueueRunning ||
            pendingReview != null || pendingReviewCompletion != null ||
            capturedScreenPayload != null || sharedScreenshotUris.isNotEmpty()
        ) {
            scope.launch {
                snackbarHostState.showSnackbar(
                    "Récupération groupée refusée : termine d'abord les opérations en cours."
                )
            }
            return
        }
        val expectedUserId = authRepository.currentSession()?.user_id.orEmpty()
        if (expectedUserId.isBlank()) {
            scope.launch { snackbarHostState.showSnackbar("Connecte-toi au compte propriétaire des sauvegardes cloud.") }
            return
        }
        val activeIdAtStart = activeProfileId
        isBackupImporting = true
        pauseProfileAutosave = true
        scope.launch {
            try {
                val result = runCatching {
                    authRepository.withSessionLock {
                        withContext(Dispatchers.IO) {
                            BackupStorageCoordinator.withExclusive {
                                BackupStorageCoordinator.invalidatePendingAutosaves()
                                val currentUserId = authRepository.currentSession()?.user_id.orEmpty()
                                require(currentUserId == expectedUserId) {
                                    "Le compte connecté a changé. Relance la récupération depuis le bon compte."
                                }
                                val storedProfiles = gorillaJson.decodeFromString<List<SavedPlayerProfile>>(
                                    profilePreferences.getString("player_profiles_v1", "[]") ?: "[]"
                                )
                                // Capture the active Compose profile only after acquiring the
                                // exclusive storage lock, so the batch cannot republish a stale
                                // pre-lock snapshot over a newer durable profile state.
                                val activeNameAtLock = storedProfiles.firstOrNull { it.id == activeIdAtStart }?.name
                                    ?: "Compte principal"
                                val activeSnapshotAtLock = snapshotProfile(activeIdAtStart, activeNameAtLock)
                                val baseProfiles = storedProfiles.filterNot { it.id == activeIdAtStart } +
                                    activeSnapshotAtLock
                                val plan = planCloudProfileRestore(
                                    cloudRows = cloudRows,
                                    localProfiles = baseProfiles,
                                    expectedUserId = expectedUserId,
                                    json = gorillaJson
                                )
                                require(plan.profilesToAdd.isNotEmpty()) {
                                    "Aucun profil cloud manquant et valide à ajouter."
                                }
                                require(baseProfiles.size + plan.profilesToAdd.size <= 100) {
                                    "La limite de 100 profils locaux serait dépassée."
                                }
                                var updatedRegistry = ProfileOwnershipStore(profilePreferences).read()
                                // Keep exact pre-import markers so rollback can undo guest/legacy promotion.
                                val previousOwnershipMarkers = updatedRegistry.markers.toMap()
                                plan.profilesToAdd.forEach { payload ->
                                    val profileId = payload.playerProfile.id
                                    val ownership = updatedRegistry.assignRestoredCloudProfile(
                                        profileId = profileId,
                                        cloudOwnerUserId = expectedUserId,
                                        authenticatedUserId = currentUserId
                                    ) as? AdoptionResult.Accepted
                                        ?: error("Propriété du profil cloud refusée : $profileId")
                                    updatedRegistry = ownership.registry
                                }
                                val addedProfiles = plan.profilesToAdd.map { payload ->
                                    payload.playerProfile.copy(
                                        analyses = payload.playerProfile.analyses.map { it.copy(imageUriString = "") }
                                    )
                                }
                                val nextProfiles = baseProfiles + addedProfiles
                                // Merge durable retention tombstones from the locked on-disk snapshot
                                // before publishing the batch restore.
                                val durableProfiles = gorillaJson.decodeFromString<List<SavedPlayerProfile>>(
                                    profilePreferences.getString("player_profiles_v1", "[]") ?: "[]"
                                )
                                val safeNextProfiles = preserveRetainedAnalysisImagePointers(
                                    nextProfiles, durableProfiles
                                )
                                val ownershipStore = ProfileOwnershipStore(profilePreferences)
                                val syncStatusPreferences = context.getSharedPreferences(
                                    CloudProfileSyncStatusStore.PREFERENCES_NAME,
                                    android.content.Context.MODE_PRIVATE
                                )
                                val recoveryStore = CloudProfileBatchRestoreRecoveryStore(context)
                                val operationId = "batch_restore_${java.util.UUID.randomUUID()}"
                                fun captureRawStatus(key: String): String? {
                                    if (!syncStatusPreferences.contains(key)) return null
                                    return syncStatusPreferences.getString(key, null)
                                        ?: error("Un statut cloud existant est invalide ; restauration groupée annulée.")
                                }
                                val recoveryEntries = plan.profilesToAdd.map { payload ->
                                    val profileId = payload.playerProfile.id
                                    val cloudRow = cloudRows.singleOrNull {
                                        it.profileId == profileId && it.ownerUserId == expectedUserId
                                    } ?: error("La sauvegarde cloud du profil $profileId est introuvable.")
                                    require(cloudRow.updatedAt.isNotBlank() && cloudRow.updatedAt.length <= 80) {
                                        "La révision cloud du profil $profileId est invalide."
                                    }
                                    val progressionKey = "progression_profile_$profileId"
                                    val migrationKey = "progression_profile_migrated_$profileId"
                                    val previousMigrationFlag = if (profilePreferences.contains(migrationKey)) {
                                        profilePreferences.getBoolean(migrationKey, false)
                                    } else null
                                    val progression = payload.progressionProfile
                                    if (progression != null) {
                                        require(progression.profileId == profileId) {
                                            "La progression Coach ne correspond pas au profil cloud."
                                        }
                                    }
                                    CloudProfileBatchRestoreRecoveryStore.Entry(
                                        profileId = profileId,
                                        previousProfileJson = null,
                                        previousProgressionJson = profilePreferences.getString(progressionKey, null),
                                        previousOwnershipMarker = previousOwnershipMarkers[profileId],
                                        previousProgressionMigrationFlag = previousMigrationFlag,
                                        previousScopedSyncStatusRaw = captureRawStatus("profile:$profileId:account:$expectedUserId"),
                                        previousLegacySyncStatusRaw = captureRawStatus("profile:$profileId"),
                                        cloudProfileJson = gorillaJson.encodeToString(
                                            addedProfiles.single { it.id == profileId }
                                        ),
                                        cloudProgressionJson = progression?.let(ProgressionProfileCodec::encode),
                                        cloudOwnerUserId = cloudRow.ownerUserId,
                                        cloudRevision = cloudRow.updatedAt
                                    )
                                }
                                val preparedRecovery = recoveryStore.prepare(
                                    operationId, expectedUserId, recoveryEntries
                                ) ?: error("Impossible de préparer le journal durable de restauration cloud groupée.")
                                val editor = profilePreferences.edit()
                                    .putString("player_profiles_v1", gorillaJson.encodeToString(safeNextProfiles))
                                    .putString("active_profile_id", activeIdAtStart)
                                    .putBoolean("gorilla_history_profile_migrated_v1", true)
                                    .remove("gorilla_damage_log_v1")
                                    .putString(
                                        "cloud_profile_batch_restore_operation_$operationId",
                                        recoveryStore.operationMarkerValue(preparedRecovery)
                                    )
                                plan.profilesToAdd.forEach { payload ->
                                    val progressionKey = "progression_profile_${payload.playerProfile.id}"
                                    val migrationKey = "progression_profile_migrated_${payload.playerProfile.id}"
                                    val progression = payload.progressionProfile
                                    if (progression != null) {
                                        require(progression.profileId == payload.playerProfile.id) {
                                            "La progression Coach ne correspond pas au profil cloud."
                                        }
                                        editor.putString(
                                            progressionKey,
                                            ProgressionProfileCodec.encode(progression)
                                        ).putBoolean(migrationKey, true)
                                    } else {
                                        // Legacy cloud rows contain no Coach state. Clear any
                                        // orphaned destination copy and mark migration complete so
                                        // an old per-profile DataStore cannot resurrect stale goals.
                                        editor.remove(progressionKey).putBoolean(migrationKey, true)
                                    }
                                }
                                ownershipStore.writeTo(editor, updatedRegistry)
                                check(editor.commit()) {
                                    "Le commit atomique de restauration cloud groupée a échoué. Le journal de reprise est conservé."
                                }
                                // This coordinator verifies every imported profile and owner,
                                // writes exact account-scoped SYNCED baselines, removes the marker,
                                // and only then finalizes/deletes the durable journal.
                                check(
                                    CloudProfileBatchRestoreRecoveryCoordinator(
                                        context,
                                        profilePreferences,
                                        syncStatusPreferences
                                    ).keepCloudCopy(operationId, expectedUserId)
                                ) {
                                    "Les profils ont été importés, mais la vérification/résolution du journal batch reste en attente. Aucune synchronisation cloud ne sera considérée comme validée."
                                }
                                Triple(plan.profilesToAdd.size, plan.skippedCount, true) to safeNextProfiles
                            }
                        }
                    }
                }
                result.onSuccess { (counts, committedProfiles) ->
                    val (added, skipped, syncBaselinesSaved) = counts
                    savedProfiles = committedProfiles
                    activeProfileId = activeIdAtStart
                    snackbarHostState.showSnackbar(
                        if (syncBaselinesSaved) {
                            "$added profil(s) récupéré(s), progression Coach et révisions cloud enregistrées. $skipped profil(s) ignoré(s). Aucun profil local existant n'a été remplacé."
                        } else {
                            "$added profil(s) récupéré(s), mais une ou plusieurs révisions cloud n'ont pas pu être enregistrées. Les profils concernés seront bloqués en synchronisation par sécurité. $skipped profil(s) ignoré(s)."
                        }
                    )
                }.onFailure { failure ->
                    rethrowCancellationOrFatalAppStorageFailure(failure)
                    snackbarHostState.showSnackbar(
                        failure.message ?: "Récupération groupée des profils cloud impossible."
                    )
                }
            } finally {
                BackupStorageCoordinator.invalidatePendingAutosaves()
                pauseProfileAutosave = false
                isBackupImporting = false
            }
        }
    }

    LaunchedEffect(currentLang, playerRole, analyses, heroes, robots, resources, currentPower, forticladLevel, forticladBuildings, forticladLabProgress, gorillaRuns, eventRecords, allianceWorkspace, cloudAllianceId, svsPreparationChecks, objectivePower, objectiveTroops, objectiveResources, savedProfiles, activeProfileId, pauseProfileAutosave, profileStorageLoadFailed) {
        if (pauseProfileAutosave || profileStorageLoadFailed) return@LaunchedEffect
        // Capture the profile identity before dispatching to IO.
        val profileIdToSave = activeProfileId
        val saveGeneration = BackupStorageCoordinator.nextProfileGeneration()
        runCatching {
            val currentName = savedProfiles.firstOrNull { it.id == profileIdToSave }?.name ?: "Compte principal"
            val snapshot = snapshotProfile(profileIdToSave, currentName)
            val persisted = (savedProfiles.filterNot { it.id == profileIdToSave } + snapshot)
            val committed = withContext(Dispatchers.IO) {
                BackupStorageCoordinator.withExclusive {
                    if (!BackupStorageCoordinator.isLatestProfileGeneration(saveGeneration)) {
                        null
                    } else {
                        // Retention may have cleared an image pointer after this
                        // Compose snapshot was captured. Merge persisted tombstones
                        // under the same lock so an old autosave cannot resurrect it.
                        val durableProfiles = gorillaJson.decodeFromString<List<SavedPlayerProfile>>(
                            profilePreferences.getString("player_profiles_v1", "[]") ?: "[]"
                        )
                        val safeSnapshot = preserveRetainedAnalysisImagePointers(persisted, durableProfiles)
                        profilePreferences.edit()
                            .putString("player_profiles_v1", gorillaJson.encodeToString(safeSnapshot))
                            .putString("active_profile_id", profileIdToSave)
                            .commit()
                    }
                }
            }
            if (committed != null) {
                check(committed) { "Échec de l’enregistrement durable du profil." }
                // Cloud autosync follows the durable local commit. It is deliberately
                // limited to profiles already bound to this authenticated account:
                // a legacy/guest profile must never be silently claimed by a new login.
                val expectedUserId = authRepository.currentSession()?.user_id
                if (!expectedUserId.isNullOrBlank() &&
                    ProfileOwnershipStore(profilePreferences).canSync(profileIdToSave, expectedUserId)
                ) {
                    val cloudStatusStore = CloudProfileSyncStatusStore(
                        context.getSharedPreferences(
                            CloudProfileSyncStatusStore.PREFERENCES_NAME,
                            android.content.Context.MODE_PRIVATE
                        )
                    )
                    // Persist intent before debounce so a process death cannot make a
                    // pending owned-profile sync look like a confirmed server success.
                    check(cloudStatusStore.write(
                        profileIdToSave, expectedUserId, CloudProfileSyncStatusStore.State.QUEUED
                    )) { "Impossible d'enregistrer la mise en attente de la sauvegarde cloud." }
                    kotlinx.coroutines.delay(900)
                    if (authRepository.currentSession()?.user_id == expectedUserId &&
                        !pauseProfileAutosave && !isBackupImporting && !isBackupExporting
                    ) {
                        // WorkManager is the only sender for the active profile too.
                        // The local profile commit and QUEUED marker are already durable;
                        // APPEND_OR_REPLACE preserves a follow-up run for newer edits.
                        val enqueueResult = runCatching {
                            CloudProfileAutoSyncWorker.enqueue(context, expectedUserId)
                        }
                        enqueueResult.onFailure(::rethrowCancellationOrFatalAppStorageFailure)
                        if (enqueueResult.getOrNull() != true) {
                            val message = enqueueResult.exceptionOrNull()?.message
                                ?: "Impossible de planifier la synchronisation Cloud persistante."
                            val statusPersisted = cloudStatusStore.write(
                                profileIdToSave,
                                expectedUserId,
                                CloudProfileSyncStatusStore.State.QUEUED,
                                message.take(240)
                            )
                            errorMessage = if (statusPersisted) {
                                "Profil enregistré localement ; reprise Cloud en attente : $message"
                            } else {
                                "Profil enregistré localement, mais la reprise Cloud et son statut n'ont pas pu être enregistrés."
                            }
                        }
                    }
                }
            }
        }.onFailure { failure ->
            rethrowCancellationOrFatalAppStorageFailure(failure)
            profileStorageLoadFailed = true
            errorMessage = "Sauvegarde locale impossible. Les écritures automatiques sont suspendues pour protéger les données."
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasUsagePermission = UsageStatsDetector.hasUsageStatsPermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun mergeNewAnalysis(result: ScreenshotAnalysis) {
        // Any accepted capture can change the tactical inputs; invalidate displayed advice.
        adviceResult = null
        analyses = prependOrReplaceById(analyses, result, ScreenshotAnalysis::id)
        result.puissance?.let { currentPower = mergePowerMetric(currentPower, it) }
        if (result.heros.isNotEmpty()) {
            heroes = mergeHeroRecords(heroes, result.heros)
        }
        if (result.robots.isNotEmpty()) {
            robots = mergeRobotRecords(robots, result.robots)
        }
        if (result.ressources.isNotEmpty()) {
            resources = mergeScreenshotResourceRecords(resources, result.ressources)
        }
    }

    suspend fun analyzeSingleUriInternal(uri: Uri, onProgress: (Int) -> Unit): ScreenshotAnalysis {
        onProgress(15)
        // Queue entries are copied into app-private storage before they are persisted.
        // Reuse that durable file rather than creating a second copy for every retry.
        val stableImageUri = uri
        val remoteResult = repository.analyzeSharedScreenshot(context, stableImageUri, playerRole, null)
            .map { it.copy(imageUriString = stableImageUri.toString()) }
        onProgress(55)

        // A successful backend response can still be partial. Run offline OCR only
        // when at least one useful category is absent, then supplement (never blindly
        // replace) the server result before presenting the existing manual review.
        val remote = remoteResult.getOrElse { remoteFailure ->
            rethrowCancellationOrFatalAppStorageFailure(remoteFailure)
            null
        }?.let { serverAnalysis ->
            // Normalize backend-only results too: a complete response can still
            // contain duplicate translated resource labels (for example Essence
            // and Gasoline) and must not bypass canonical deduplication.
            supplementScreenshotAnalysis(serverAnalysis, ScreenshotAnalysis())
        }
        val needsLocalSupplement = remote == null ||
            remote.puissance == null || remote.ressources.isEmpty() ||
            remote.heros.isEmpty() || remote.robots.isEmpty() || remote.niveauxBatiments.isEmpty()
        if (!needsLocalSupplement && remote != null) return remote

        val bitmap = runCatching {
            decodeScreenshotBitmap(context, stableImageUri)
        }.onFailure(::rethrowFatalAppStorageFailure).getOrNull()
        onProgress(65)
        val structuredOcr = if (bitmap != null) {
            try {
                LandsOfJailOcrParser.recognizeBitmapStructured(context, bitmap, currentLang.code)
            } finally {
                // This bitmap is local to this analysis; release it after OCR.
                if (!bitmap.isRecycled) bitmap.recycle()
            }
        } else {
            null
        }
        val ocrRaw = structuredOcr?.text.orEmpty()
        onProgress(85)
        // Route each OCR line with its source-image geometry so top-bar resources
        // are kept distinct from Bag/inventory values; unknown zones stay unknown.
        val localExtraction = structuredOcr?.let(LandsOfJailOcrParser::parseStructuredOcrResult)
            ?: LandsOfJailOcrParser.parseLocalOcrText(ocrRaw)
        val foundParts = buildList {
            localExtraction.power?.let { add("Puissance : ${it.puissanceTotaleTexte}") }
            if (localExtraction.heroes.isNotEmpty()) add("${localExtraction.heroes.size} héros")
            if (localExtraction.resources.isNotEmpty()) add("${localExtraction.resources.size} ressource(s)")
            if (localExtraction.robots.isNotEmpty()) add("${localExtraction.robots.size} robot(s)")
        }
        val localSummary = when {
            foundParts.isNotEmpty() -> "${foundParts.joinToString(" · ")} — ${localExtraction.ocrSnippet}"
            ocrRaw.isNotBlank() -> "OCR local : ${localExtraction.ocrSnippet}"
            else -> "Image importée (aucun texte OCR lisible)"
        }
        val localAnalysis = ScreenshotAnalysis(
            id = remote?.id ?: UUID.randomUUID().toString(),
            analyzedAtIso = remote?.analyzedAtIso?.takeIf { it.isNotBlank() } ?: Instant.now().toString(),
            imageUriString = stableImageUri.toString(),
            typeCapture = localExtraction.detectedCategory,
            resumeCapture = localSummary,
            puissance = localExtraction.power,
            ressources = localExtraction.resources,
            heros = localExtraction.heroes,
            robots = localExtraction.robots,
            champsIncertains = localExtraction.uncertainItems,
            niveauxBatiments = localExtraction.buildingLevels
        )
        return remote?.let { supplementScreenshotAnalysis(it, localAnalysis) } ?: localAnalysis
    }

    fun enqueueUrisSequentially(uris: List<Uri>, processImmediately: Boolean = true): kotlinx.coroutines.Job {
        // Reserve staging synchronously so profile/backup actions cannot slip in
        // while this coroutine is waiting for the staging mutex.
        pendingQueueStaging += 1
        return scope.launch {
            try {
            backupExportMutex.withLock {
            analysisQueueStagingMutex.withLock staging@{
            if (uris.isEmpty() && analysisQueue.none { it.status == "waiting" }) return@staging
            if (uris.isNotEmpty()) errorMessage = null
            if (uris.isNotEmpty()) {
                val alreadyStaged = analysisQueue.mapNotNull { it.sourceUriString }.toSet()
                val uniqueSources = uris.distinctBy { it.toString() }.filterNot { it.toString() in alreadyStaged }
                // Track only files created by this attempt. If cancellation happens
                // between copies or before the durable queue commit, rollback these
                // files without touching previously queued captures.
                val newlyCreatedFiles = mutableListOf<File>()
                var stagingCommitted = false
                try {
                    val stagingResult = withContext(Dispatchers.IO) {
                        val failures = mutableListOf<String>()
                        val staged = uniqueSources.mapIndexedNotNull { index, source ->
                            runCatching {
                                val sourceCapturedAt = readSourceCaptureTimestamp(context, source)
                                val privateUri = copyScreenshotToPrivateStorage(context, source)
                                privateUri.path?.let { newlyCreatedFiles += File(it) }
                                AndroidQueuedUri(
                                    id = UUID.randomUUID().toString(),
                                    uri = privateUri,
                                    label = source.lastPathSegment ?: "Capture #${index + 1}",
                                    progress = 0,
                                    status = "waiting",
                                    sourceUriString = source.toString(),
                                    sourceCapturedAtEpochMillis = sourceCapturedAt
                                )
                            }.getOrElse { failure ->
                                rethrowCancellationOrFatalAppStorageFailure(failure)
                                failures += (failure.message ?: "Impossible de conserver une capture.")
                                null
                            }
                        }
                        staged to failures
                    }
                    val staged = stagingResult.first
                    stagingResult.second.firstOrNull()?.let { errorMessage = it }
                    if (staged.isNotEmpty() && !replaceAnalysisQueue(analysisQueue + staged)) {
                        return@staging
                    }
                    // Queue persistence succeeded (or there was nothing to commit).
                    stagingCommitted = true
                } finally {
                    if (!stagingCommitted && newlyCreatedFiles.isNotEmpty()) {
                        val failedRollbackFiles = withContext(NonCancellable + Dispatchers.IO) {
                            rollbackUncommittedScreenshotFiles(newlyCreatedFiles)
                        }
                        if (failedRollbackFiles.isNotEmpty()) {
                            errorMessage = "Nettoyage incomplet de ${failedRollbackFiles.size} capture(s) temporaire(s)."
                        }
                    }
                }
            }
            }
            }
            } finally {
                pendingQueueStaging = (pendingQueueStaging - 1).coerceAtLeast(0)
            }
            if (!processImmediately) return@launch
            analysisQueueProcessingMutex.withLock processing@{
            if (isQueueRunning || analysisQueue.none { it.status == "waiting" }) return@processing

            isQueueRunning = true
            isAnalyzing = true
            try {
                while (true) {
                    val nextItem = analysisQueue.firstOrNull { it.status == "waiting" } ?: break
                    if (!replaceAnalysisQueue(analysisQueue.map {
                        if (it.id == nextItem.id) it.copy(status = "analyzing", progress = 15) else it
                    })) break
                    val result = runCatching {
                        analyzeSingleUriInternal(nextItem.uri) { pct ->
                            replaceAnalysisQueue(analysisQueue.map {
                                if (it.id == nextItem.id) it.copy(progress = pct) else it
                            })
                        }
                    }
                    result.onSuccess { analyzed ->
                        // Reprocessing the same durable queue item after a failed queue-state
                        // commit must replace its prior history entry, not create a duplicate.
                        val analysis = analyzed.copy(id = "capture-${nextItem.id}")
                        // A process death during review resets this item to waiting on next launch.
                        val reviewCompletion = CompletableDeferred<Boolean>()
                        pendingReviewCompletion = reviewCompletion
                        pendingReviewSourceCapturedAtEpochMillis = nextItem.sourceCapturedAtEpochMillis
                        pendingReview = analysis
                        reviewHeroes = analysis.heros
                        reviewRobots = analysis.robots
                        currentTab = AssistantTab.TABLEAU
                        val approved = reviewCompletion.await()
                        pendingReviewCompletion = null
                        pendingReviewSourceCapturedAtEpochMillis = null
                        val terminalQueue = analysisQueue.map {
                            if (it.id == nextItem.id) {
                                it.copy(
                                    status = if (approved) "done" else "skipped",
                                    progress = 100,
                                    summary = if (approved) analysis.resumeCapture else "Capture ignorée par l'utilisateur"
                                )
                            } else it
                        }
                        if (!replaceAnalysisQueue(terminalQueue)) {
                            // Expose the durable-write failure as retryable in the current
                            // session; otherwise the row remains "analyzing" with no retry UI.
                            analysisQueue = markCaptureQueueItemRetryable(
                                analysisQueue, nextItem.id,
                                "État final non enregistré ; réessaie cette capture."
                            )
                        }
                    }.onFailure { err ->
                        // Cancellation means the owning lifecycle/job is stopping, not
                        // that the screenshot analysis failed. Leave the persisted item
                        // as "analyzing": startup recovery will safely return it to waiting.
                        rethrowCancellationOrFatalAppStorageFailure(err)
                        val failedQueue = markCaptureQueueItemRetryable(
                            analysisQueue, nextItem.id, err.message ?: "Erreur"
                        )
                        if (!replaceAnalysisQueue(failedQueue)) {
                            // Keep a retry affordance even when recording the error itself
                            // failed; the original durable item is preserved for startup recovery.
                            analysisQueue = failedQueue
                        }
                    }
                }
                val doneCount = analysisQueue.count { it.status == "done" }
                if (doneCount > 0) {
                    currentTab = AssistantTab.TABLEAU
                    snackbarHostState.showSnackbar("File terminée : $doneCount capture(s) analysée(s)")
                }
            } finally {
                isQueueRunning = false
                isAnalyzing = false
            }
            }
            }
            }
    LaunchedEffect(activeProfileId, capturedScreenPayload) {
        val pendingKey = "pending_screen_captures_$activeProfileId"
        val legacyPendingKey = "pending_screen_capture_$activeProfileId"
        val quarantineKey = "pending_screen_captures_corrupt_backup_$activeProfileId"
        fun quarantinePendingValue(key: String, value: Any, replacementValue: String? = null) {
            check(
                CaptureInboxQuarantine.preserveAndRemove(
                    analysisQueuePreferences, key, quarantineKey, value, replacementValue
                )
            ) { "Impossible d'ajouter la valeur à la quarantaine ; la source est conservée." }
        }
        fun readPendingUris(key: String): List<String> {
            val stored = analysisQueuePreferences.all[key] ?: return emptyList()
            val parsed = CaptureInboxValueParser.parse(stored)
            if (parsed.isCorrupt) {
                quarantinePendingValue(key, stored, org.json.JSONArray(parsed.uris).toString())
                errorMessage = errorMessage ?: "La file des captures contient des données invalides ; la valeur d’origine est préservée."
            }
            return parsed.uris
        }
        fun readLegacyPendingUri(): String? {
            val stored = analysisQueuePreferences.all[legacyPendingKey] ?: return null
            val parsed = CaptureInboxValueParser.parse(stored)
            if (parsed.isCorrupt || parsed.uris.size != 1) {
                quarantinePendingValue(legacyPendingKey, stored)
                errorMessage = errorMessage ?: "L’ancienne capture en attente est invalide ; sa valeur d’origine est préservée."
                return null
            }
            return parsed.uris.singleOrNull()
        }

        // Inbox parsing may quarantine malformed values. Serialize both reads and
        // recovery writes with the capture service and backup archive operations.
        val (persistedUris, legacyUri) = BackupStorageCoordinator.withExclusive {
            readPendingUris(pendingKey) to readLegacyPendingUri()
        }
        // A payload is staged only while its originating profile is active. If the
        // user switched profiles during the system consent flow, leave its durable
        // inbox untouched until that profile is selected again.
        val payloadBelongsToActiveProfile = capturedScreenPayload?.profileId == activeProfileId
        val latestPayloadUri = capturedScreenPayload
            ?.takeIf { payloadBelongsToActiveProfile }
            ?.imageFileUri
            ?.takeIf { it.isNotBlank() }
        val pendingUris = (persistedUris + listOfNotNull(legacyUri, latestPayloadUri)).distinct()

        if (pendingUris.isNotEmpty()) {
            for (capturedUri in pendingUris) {
                // The service appends every capture to a durable per-profile inbox.
                // Drain one at a time; a failed stage leaves its source and marker intact.
                enqueueUrisSequentially(listOf(Uri.parse(capturedUri))).join()
                val staged = loadPersistedAnalysisQueue(
                    context,
                    analysisQueuePreferences,
                    activeProfileId
                ).any { it.sourceUriString == capturedUri }
                if (!staged) {
                    errorMessage = errorMessage ?: "La capture reste en attente : impossible de la placer dans la file durable."
                    break
                }

                // Remove only this URI from the latest inbox value, preserving captures
                // appended by the service while this batch was being staged.
                // Read-modify-write must be atomic with service appends: otherwise a
                // new capture added after latestUris is read could be overwritten here.
                val inboxCleared = BackupStorageCoordinator.withExclusive {
                    val latestUris = readPendingUris(pendingKey)
                    val remainingUris = latestUris.filterNot { it == capturedUri }
                    val editor = analysisQueuePreferences.edit()
                    if (remainingUris.isEmpty()) editor.remove(pendingKey)
                    else editor.putString(pendingKey, org.json.JSONArray(remainingUris).toString())
                    if (analysisQueuePreferences.all[legacyPendingKey] == capturedUri) {
                        editor.remove(legacyPendingKey)
                    }
                    if (editor.commit()) {
                        ScreenCaptureConsentActivity.deleteStagedCaptureSource(context, capturedUri)
                        true
                    } else {
                        false
                    }
                }
                if (!inboxCleared) {
                    errorMessage = errorMessage ?: "La capture est dans la file, mais son marqueur de reprise n’a pas pu être effacé."
                    break
                }
            }
            if (payloadBelongsToActiveProfile && capturedScreenPayload != null) {
                onConsumeCapturedScreen()
            }
        } else {
            // Resume items left in the analysis queue by a previous process.
            enqueueUrisSequentially(emptyList()).join()
        }
    }

    LaunchedEffect(sharedScreenshotUris) {
        if (sharedScreenshotUris.isNotEmpty()) {
            // Stage every incoming URI before releasing the temporary share permission.
            enqueueUrisSequentially(sharedScreenshotUris).join()
            // Verify the persisted queue, not Compose state: staging or commit may fail.
            val persistedQueue = loadPersistedAnalysisQueue(
                context,
                analysisQueuePreferences,
                activeProfileId
            )
            val allSourcesDurable = areSharedScreenshotUrisDurablyQueued(sharedScreenshotUris, persistedQueue)
            if (allSourcesDurable) {
                onConsumeSharedUris(sharedScreenshotUris)
            } else {
                errorMessage = errorMessage
                    ?: "Certaines captures partagées n’ont pas été enregistrées. Elles restent affichées pour réessayer."
            }
        }
    }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        uris.forEach { selectedUri ->
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    selectedUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
        }
        if (uris.isNotEmpty()) {
            val selectedSources = uris.map { it.toString() }.distinct()
            val stagingJob = enqueueUrisSequentially(uris, processImmediately = false)
            scope.launch {
                stagingJob.join()
                val persistedSources = loadPersistedAnalysisQueue(
                    context,
                    analysisQueuePreferences,
                    activeProfileId
                ).mapNotNull { it.sourceUriString }.toSet()
                val allImported = selectedSources.all { it in persistedSources }
                snackbarHostState.showSnackbar(
                    if (allImported) {
                        "${selectedSources.size} image(s) importée(s) et conservée(s). Lance l’analyse quand tu le souhaites."
                    } else {
                        "Import incomplet : certaines images n’ont pas pu être conservées. Réessaie avant de les analyser."
                    }
                )
            }
        }
    }

    val backupExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { destination ->
        isBackupPickerOpen = false
        if (destination == null) adoptionExportProfileId = null
        if (destination != null) {
            // The SAF picker can remain open while a new capture or review starts.
            // Recheck on return so an export cannot silently omit newly pending work,
            // including an unconsumed MediaProjection payload or incoming share batch.
            if (isBackupImporting || pauseProfileAutosave || isAdoptingProfile ||
                isQueueStaging || isAnalyzing || isQueueRunning || pendingReview != null || pendingReviewCompletion != null || capturedScreenPayload != null || sharedScreenshotUris.isNotEmpty() ||
                analysisQueue.any { it.status == "waiting" || it.status == "analyzing" } ||
                hasUnresolvedCaptureBackupState(analysisQueuePreferences, sharedScreenshotInboxPreferences)
            ) {
                adoptionExportProfileId = null
                scope.launch {
                    snackbarHostState.showSnackbar(
                        "Sauvegarde annulée : termine ou réessaie les captures en attente/en erreur avant de relancer l’export."
                    )
                }
                return@rememberLauncherForActivityResult
            }
            // Acquire the mutex synchronously before launching IO. This closes the
            // scheduling gap in which a new capture could otherwise stage first.
            if (!backupExportMutex.tryLock()) {
                adoptionExportProfileId = null
                scope.launch { snackbarHostState.showSnackbar("Une sauvegarde est déjà en cours.") }
                return@rememberLauncherForActivityResult
            }
            isBackupExporting = true
            scope.launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) {
                val result = try {
                    runCatching {
                        withContext(Dispatchers.IO) {
                            BackupStorageCoordinator.withExclusive {
                                check(!hasUnresolvedCaptureBackupState(analysisQueuePreferences, sharedScreenshotInboxPreferences)) {
                                    "Sauvegarde annulée : une capture a été ajoutée pendant l’ouverture du sélecteur. Termine ou réessaie les captures avant de relancer l’export."
                                }
                                PlayerProfileBackupArchive.exportToCreatedDocumentUri(context, destination)
                            }
                        }
                    }
                } finally {
                    isBackupExporting = false
                    backupExportMutex.unlock()
                }
                result.onSuccess { report ->
                    val profileForAdoption = adoptionExportProfileId
                    adoptionExportProfileId = null
                    if (profileForAdoption != null) {
                        val fingerprint = report.profileFingerprints[profileForAdoption]
                        if (fingerprint == null) {
                            snackbarHostState.showSnackbar("Adoption annulée : le profil sélectionné n’est pas présent dans cette sauvegarde.")
                        } else {
                            pendingAdoptionProfileId = profileForAdoption
                            pendingAdoptionUri = destination
                            pendingAdoptionReport = report
                        }
                    } else {
                        snackbarHostState.showSnackbar(
                            "Sauvegarde créée : ${report.profiles} profil(s), ${report.images} image(s)."
                        )
                    }
                }.onFailure { failure ->
                    adoptionExportProfileId = null
                    rethrowCancellationOrFatalAppStorageFailure(failure)
                    snackbarHostState.showSnackbar(
                        failure.message ?: "Échec de la sauvegarde."
                    )
                }
            }
        }
    }

    val backupImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { source ->
        isBackupPickerOpen = false
        if (source != null) {
            // The document picker may stay open while new analysis work arrives.
            // Recheck on return before replacing profiles and their associated images.
            if (isBackupExporting || isBackupImporting || pauseProfileAutosave ||
                isAdoptingProfile || backupExportMutex.isLocked ||
                isQueueStaging || isAnalyzing || isQueueRunning ||
                analysisQueue.any { it.status == "waiting" || it.status == "analyzing" } ||
                hasUnresolvedCaptureBackupState(analysisQueuePreferences, sharedScreenshotInboxPreferences) ||
                pendingReview != null || pendingReviewCompletion != null ||
                capturedScreenPayload != null || sharedScreenshotUris.isNotEmpty()
            ) {
                scope.launch {
                    snackbarHostState.showSnackbar(
                        "Restauration annulée : termine ou réessaie les captures en attente/en erreur avant l’import."
                    )
                }
                return@rememberLauncherForActivityResult
            }
            // Block a second import/export while this restore and its UI reload are in flight.
            isBackupImporting = true
            // Pause both profile and routine autosaves before background import starts.
            pauseProfileAutosave = true
            BackupStorageCoordinator.invalidatePendingAutosaves()
            scope.launch {
                try {
                    val result = runCatching {
                        withContext(Dispatchers.IO) {
                            BackupStorageCoordinator.withExclusive {
                                check(!hasUnresolvedCaptureBackupState(analysisQueuePreferences, sharedScreenshotInboxPreferences)) {
                                    "Restauration annulée : une capture est arrivée pendant l’ouverture du sélecteur. Termine ou réessaie les captures avant l’import."
                                }
                                PlayerProfileBackupArchive.importFromUri(context, source)
                            }
                        }
                    }
                    result.onSuccess { report ->
                        runCatching { reloadProfilesAfterBackupRestore() }
                            .onSuccess {
                                // ResourcesScreen reloads the restored routine snapshot while autosave is paused.
                                backupRestoreGeneration += 1
                                pauseProfileAutosave = false
                                snackbarHostState.showSnackbar(
                                    "Restauration terminée : ${report.profiles} profil(s), ${report.images} image(s)."
                                )
                            }
                            .onFailure { failure ->
                                // Keep autosave paused: stale in-memory state must never overwrite restored data.
                                rethrowCancellationOrFatalAppStorageFailure(failure)
                                snackbarHostState.showSnackbar(
                                    failure.message ?: "Les données sont restaurées, mais l'écran n'a pas pu être actualisé. Ferme et relance l'application avant toute modification."
                                )
                            }
                    }.onFailure { failure ->
                        // A rejected import leaves the existing profile state authoritative.
                        pauseProfileAutosave = false
                        rethrowCancellationOrFatalAppStorageFailure(failure)
                        snackbarHostState.showSnackbar(
                            failure.message ?: "Échec de la restauration."
                        )
                    }
                } finally {
                    isBackupImporting = false
                }
            }
        }
    }

    val currentMonth = java.util.Calendar.getInstance().get(java.util.Calendar.MONTH) + 1
    val seasonalAccent = Color(seasonalAccentArgbForMonth(currentMonth))
    val seasonalSecondary = Color(seasonalSecondaryArgbForMonth(currentMonth))
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = seasonalAccent,
            secondary = seasonalSecondary,
            tertiary = seasonalSecondary,
            background = Color(0xFF0B0F17),
            surface = Color(0xFF121826),
            onBackground = Color(0xFFF1F5F9),
            onSurface = Color(0xFFF1F5F9)
        )
    ) {
        if (pendingAdoptionProfileId != null && pendingAdoptionUri != null && pendingAdoptionReport != null) {
            val profileName = savedProfiles.firstOrNull { it.id == pendingAdoptionProfileId }?.name ?: pendingAdoptionProfileId.orEmpty()
            AlertDialog(
                onDismissRequest = {
                    if (!isAdoptingProfile) {
                        pendingAdoptionProfileId = null
                        pendingAdoptionUri = null
                        pendingAdoptionReport = null
                    }
                },
                title = { Text("Confirmer l’adoption du profil") },
                text = {
                    Text(
                        "Une sauvegarde ZIP vérifiée vient d’être créée. Confirmer l’association du profil « $profileName » à la session actuellement connectée ? Cette action autorisera sa synchronisation avec ce compte. Le fichier ZIP reste nécessaire pour conserver une copie indépendante."
                    )
                },
                confirmButton = {
                    TextButton(
                        enabled = !isAdoptingProfile && !isBackupExporting,
                        onClick = {
                            val profileId = pendingAdoptionProfileId ?: return@TextButton
                            val uri = pendingAdoptionUri ?: return@TextButton
                            val report = pendingAdoptionReport ?: return@TextButton
                            val fingerprint = report.profileFingerprints[profileId] ?: return@TextButton
                            isAdoptingProfile = true
                            val autosaveWasPaused = pauseProfileAutosave
                            pauseProfileAutosave = true
                            BackupStorageCoordinator.invalidatePendingAutosaves()
                            scope.launch {
                                val result = runCatching {
                                    authRepository.withSessionLock {
                                        withContext(Dispatchers.IO) {
                                            ProfileOwnershipAdoption.adoptAfterVerifiedBackup(
                                                context = context,
                                                profileId = profileId,
                                                backupUri = uri,
                                                approvedArchiveSha256 = report.verifiedArchiveSha256,
                                                approvedProfileFingerprint = fingerprint,
                                                explicitlyConfirmed = true,
                                                currentUserId = { authRepository.currentSession()?.user_id }
                                            )
                                        }
                                    }
                                }
                                isAdoptingProfile = false
                                pauseProfileAutosave = autosaveWasPaused
                                result.onSuccess { adoption ->
                                    when (adoption) {
                                        is AdoptionResult.Accepted -> {
                                            snackbarHostState.showSnackbar(
                                                if (adoption.alreadyOwned) "Ce profil appartient déjà à ce compte."
                                                else "Profil adopté. Sa synchronisation cloud est maintenant autorisée."
                                            )
                                            pendingAdoptionProfileId = null
                                            pendingAdoptionUri = null
                                            pendingAdoptionReport = null
                                        }
                                        is AdoptionResult.Blocked -> {
                                            snackbarHostState.showSnackbar(
                                                when (adoption.reason) {
                                                    AdoptionBlock.SESSION_UNAVAILABLE -> "Adoption refusée : connecte-toi au compte à associer."
                                                    AdoptionBlock.BACKUP_NOT_VERIFIED -> "Adoption refusée : la sauvegarde ZIP n’est plus vérifiable."
                                                    AdoptionBlock.SNAPSHOT_CHANGED -> "Adoption refusée : le profil a changé depuis la sauvegarde."
                                                    AdoptionBlock.OWNED_BY_ANOTHER_ACCOUNT -> "Adoption refusée : ce profil appartient à un autre compte."
                                                    AdoptionBlock.INVALID_OWNER -> "Adoption refusée : registre de propriété invalide."
                                                    AdoptionBlock.PROFILE_NOT_FOUND -> "Adoption refusée : profil introuvable."
                                                    else -> "Adoption refusée : vérifications de sécurité non satisfaites."
                                                }
                                            )
                                        }
                                    }
                                }.onFailure { failure ->
                                    rethrowCancellationOrFatalAppStorageFailure(failure)
                                    snackbarHostState.showSnackbar(failure.message ?: "Échec de l’adoption.")
                                }
                            }
                        }
                    ) { if (isAdoptingProfile) CircularProgressIndicator() else Text("Confirmer l’adoption") }
                },
                dismissButton = {
                    TextButton(
                        enabled = !isAdoptingProfile,
                        onClick = {
                            pendingAdoptionProfileId = null
                            pendingAdoptionUri = null
                            pendingAdoptionReport = null
                        }
                    ) { Text("Annuler") }
                }
            )
        }
        pendingGuestClaim?.let { pending ->
            AlertDialog(
                onDismissRequest = { if (!isBackupImporting) pendingGuestClaim = null },
                title = { Text(if (isBackupImporting) "Vérification du compte cloud…" else "Associer le profil invité au nouveau compte ?") },
                text = {
                    Text(
                        "Le profil local actuel sera rattaché au compte ${pending.first.take(8)}… uniquement si le cloud de ce compte est vide. Une vérification sera faite avant l’enregistrement. Les profils historiques nécessitent l’adoption ZIP."
                    )
                },
                confirmButton = {
                    TextButton(enabled = !isBackupImporting, onClick = {
                        val profileIdAtApproval = pending.second
                        val approvedFingerprint = pending.third
                        val profileName = savedProfiles.firstOrNull { it.id == profileIdAtApproval }?.name ?: "Compte principal"
                        val approvedSnapshot = snapshotProfile(profileIdAtApproval, profileName)
                        isBackupImporting = true
                        pauseProfileAutosave = true
                        scope.launch {
                            try {
                                val proof = authRepository.verifyCloudAccountEmpty(pending.first).getOrThrow()
                                authRepository.withSessionLock {
                                    withContext(Dispatchers.IO) {
                                        BackupStorageCoordinator.withExclusive {
                                            BackupStorageCoordinator.invalidatePendingAutosaves()
                                            require(authRepository.currentSession()?.user_id == pending.first) {
                                                "Le compte connecté a changé. Association annulée."
                                            }
                                            require(activeProfileId == profileIdAtApproval) {
                                                "Le profil actif a changé. Association annulée."
                                            }
                                            val latestFingerprint = ProfileOwnershipRegistry.fingerprint(
                                                gorillaJson.encodeToString(approvedSnapshot)
                                            )
                                            require(latestFingerprint == approvedFingerprint) {
                                                "Le profil a changé depuis la confirmation. Recommence l’association."
                                            }
                                            val rawProfiles = gorillaJson.decodeFromString<List<SavedPlayerProfile>>(
                                                profilePreferences.getString("player_profiles_v1", "[]") ?: "[]"
                                            )
                                            val nextProfiles = rawProfiles.filterNot { it.id == profileIdAtApproval } + approvedSnapshot
                                            require(nextProfiles.size <= 100) { "La limite de 100 profils locaux est atteinte." }
                                            // Adoption uses a snapshot captured before the storage lock.
                                            // Keep any retention tombstone committed in the meantime.
                                            val safeNextProfiles = preserveRetainedAnalysisImagePointers(
                                                nextProfiles, rawProfiles
                                            )
                                            val ownershipStore = ProfileOwnershipStore(profilePreferences)
                                            val result = ownershipStore.read().claimGuestForNewAccount(
                                                profileId = profileIdAtApproval,
                                                targetUserId = pending.first,
                                                authenticatedUserId = authRepository.currentSession()?.user_id.orEmpty(),
                                                cloudAccountProof = proof,
                                                explicitlyConfirmed = true,
                                                currentSnapshotFingerprint = latestFingerprint,
                                                approvedSnapshotFingerprint = approvedFingerprint
                                            )
                                            val accepted = result as? AdoptionResult.Accepted
                                                ?: error("Association refusée : ${(result as? AdoptionResult.Blocked)?.reason}.")
                                            val editor = profilePreferences.edit()
                                                .putString("player_profiles_v1", gorillaJson.encodeToString(safeNextProfiles))
                                                .putString("active_profile_id", profileIdAtApproval)
                                            ownershipStore.writeTo(editor, accepted.registry)
                                            check(editor.commit()) { "Impossible d’enregistrer l’association du profil." }
                                        }
                                    }
                                }
                                snackbarHostState.showSnackbar(
                                    "Profil invité associé au compte. Tu peux maintenant lancer sa sauvegarde cloud depuis Paramètres."
                                )
                            } catch (failure: Throwable) {
                                rethrowCancellationOrFatalAppStorageFailure(failure)
                                snackbarHostState.showSnackbar(
                                    failure.message ?: "Association du profil au compte impossible."
                                )
                            } finally {
                                pauseProfileAutosave = false
                                isBackupImporting = false
                                pendingGuestClaim = null
                            }
                        }
                    }) {
                        if (isBackupImporting) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                        else Text("Vérifier et associer")
                    }
                },
                dismissButton = {
                    TextButton(enabled = !isBackupImporting, onClick = { pendingGuestClaim = null }) { Text("Annuler") }
                }
            )
        }

        if (showImportConfirm) {
            AlertDialog(
                onDismissRequest = { showImportConfirm = false },
                title = { Text("Remplacer les profils de cet appareil ?") },
                text = {
                    Text(
                        "L’import remplace les profils joueurs, leurs historiques et les images des analyses déjà enregistrées, les données du Coach, les routines, la préparation SvS et les données d’alliance prises en charge par la sauvegarde. " +
                            "Les données d’authentification et les autres préférences locales de cet appareil sont conservées."
                    )
                },
                confirmButton = {
                    TextButton(
                        enabled = !isBackupPickerOpen && !isBackupExporting && !isBackupImporting && !isQueueStaging && !isAnalyzing && !isQueueRunning && pendingReview == null && pendingReviewCompletion == null,
                        onClick = {
                            if (isBackupExporting || isBackupImporting || isQueueStaging || isAnalyzing || isQueueRunning || pendingReview != null || pendingReviewCompletion != null || capturedScreenPayload != null || sharedScreenshotUris.isNotEmpty() || hasUnresolvedCaptureBackupState(analysisQueuePreferences, sharedScreenshotInboxPreferences)) {
                                scope.launch { snackbarHostState.showSnackbar("Termine ou ignore l’analyse en cours avant de restaurer une sauvegarde.") }
                                return@TextButton
                            }
                            showImportConfirm = false
                            isBackupPickerOpen = true
                            runCatching {
                                backupImportLauncher.launch(arrayOf("application/zip", "application/octet-stream"))
                            }.onFailure { failure ->
                                isBackupPickerOpen = false
                                errorMessage = failure.message ?: "Impossible d’ouvrir le sélecteur de sauvegarde."
                            }
                        }
                    ) { Text("Continuer") }
                },
                dismissButton = {
                    TextButton(onClick = { showImportConfirm = false }) { Text("Annuler") }
                }
            )
        }
        Scaffold(
            containerColor = Color(0xFF071B30),
            contentColor = Color(0xFFEAF5FF),
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                AssistantTopBar(
                    currentLang = currentLang,
                    onLanguageChange = { currentLang = it },
                    onAnalyzeScreen = {
                        context.startActivity(
                            Intent(context, ScreenCaptureConsentActivity::class.java).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                        )
                    },
                    onHome = { currentTab = AssistantTab.TABLEAU }
                )
            },
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .padding(innerPadding)
                    .fillMaxSize()
                    .background(Color(0xFF071B30))
                    .padding(horizontal = 16.dp)
            ) {
                AssistantProfileSelectorRow(
                    activeProfileName = savedProfiles.firstOrNull { it.id == activeProfileId }?.name ?: when (currentLang) {
                        AppLanguage.FR -> "Compte principal"
                        AppLanguage.EN -> "Main account"
                        AppLanguage.DE -> "Hauptkonto"
                        AppLanguage.TR -> "Ana hesap"
                        AppLanguage.RU -> "Основной аккаунт"
                        AppLanguage.ZH -> "主账号"
                        AppLanguage.IT -> "Account principale"
                    },
                    currentLang = currentLang,
                    profiles = savedProfiles.map { it.id to it.name },
                    onSelectProfile = { selectedProfileId ->
                        savedProfiles.firstOrNull { it.id == selectedProfileId }?.let { profile ->
                            if (profile.id != activeProfileId) switchGameProfile(profile)
                        }
                    },
                    onAddProfile = {
                        newProfileName = ""
                        showCreateProfileDialog = true
                    }
                )
                // Keep all main destinations immediately visible below the profile selector.
                // A top-of-content placement avoids the device taskbar/navigation area
                // obscuring the only route to Resources, Alliance and the other screens.
                AssistantDestinationBar(
                    currentTab = currentTab,
                    currentLang = currentLang,
                    onSelectDestination = { currentTab = it }
                )
                if (showCreateProfileDialog) {
                    AlertDialog(
                        onDismissRequest = { showCreateProfileDialog = false },
                        title = { Text("Ajouter un compte de jeu") },
                        text = {
                            OutlinedTextField(
                                value = newProfileName,
                                onValueChange = { newProfileName = it.take(32) },
                                label = { Text("Nom du profil (ex. Compte secondaire)") },
                                singleLine = true
                            )
                        },
                        confirmButton = {
                            TextButton(
                                enabled = newProfileName.isNotBlank() && !isQueueStaging && !isAnalyzing && !isQueueRunning && pendingReview == null && pendingReviewCompletion == null,
                                onClick = {
                                    if (isBackupExporting || isBackupImporting || pauseProfileAutosave ||
                                        backupExportMutex.isLocked || isAdoptingProfile ||
                                        isQueueStaging || isAnalyzing || isQueueRunning ||
                                        analysisQueue.any { it.status == "waiting" || it.status == "analyzing" } ||
                                        pendingReview != null || pendingReviewCompletion != null ||
                                        capturedScreenPayload != null || sharedScreenshotUris.isNotEmpty()
                                    ) {
                                        scope.launch {
                                            snackbarHostState.showSnackbar(
                                                "Termine la sauvegarde, la restauration ou les captures en cours avant de créer un profil."
                                            )
                                        }
                                        return@TextButton
                                    }
                                    val currentName = savedProfiles.firstOrNull { it.id == activeProfileId }?.name ?: "Compte principal"
                                    val currentSnapshot = snapshotProfile(activeProfileId, currentName)
                                    val fresh = SavedPlayerProfile(
                                        id = "profile-${UUID.randomUUID()}",
                                        name = newProfileName.trim()
                                    )
                                    if (!ProfileOwnershipStore(profilePreferences).registerNewGuest(fresh.id)) {
                                        scope.launch {
                                            snackbarHostState.showSnackbar(
                                                "Impossible d'enregistrer la propriété locale du nouveau profil. Aucun profil n'a été créé."
                                            )
                                        }
                                        return@TextButton
                                    }
                                    // Invalidate queued writes from the profile being left.
                                    BackupStorageCoordinator.invalidatePendingAutosaves()
                                    savedProfiles = savedProfiles.filterNot { it.id == activeProfileId } + currentSnapshot + fresh
                                    activeProfileId = fresh.id
                                    analyses = emptyList()
                                    heroes = emptyList()
                                    robots = emptyList()
                                    resources = emptyList()
                                    currentPower = null
                                    forticladLevel = 0
                                    forticladBuildings = emptyMap()
                                    forticladLabProgress = emptyMap()
                                    gorillaRuns = emptyList()
                                    eventRecords = emptyList()
                                    allianceWorkspace = AllianceWorkspace()
                                    cloudAllianceId = ""
                                    svsPreparationChecks = List(5) { false }
                                    objectivePower = ""
                                    objectiveTroops = ""
                                    objectiveResources = ""
                                    currentLang = AppLanguage.FR
                                    playerRole = PlayerRole.POLYVALENT_F2P
                                    adviceResult = null
                                    currentTab = AssistantTab.TABLEAU
                                    showCreateProfileDialog = false
                                }
                            ) { Text("Créer") }
                        },
                        dismissButton = {
                            TextButton(onClick = { showCreateProfileDialog = false }) { Text("Annuler") }
                        }
                    )
                }
                if (analysisQueue.isNotEmpty()) {
                    val total = analysisQueue.size
                    val done = analysisQueue.count { it.status == "done" }
                    val waiting = analysisQueue.count { it.status == "waiting" }
                    val failed = analysisQueue.count { it.status == "error" }
                    val pct = (analysisQueue.sumOf { if (it.status == "done" || it.status == "skipped") 100 else it.progress } / total).coerceIn(0, 100)
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF161E2E)),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)
                    ) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    if (isQueueRunning) "File : $done/$total ($waiting en attente · $failed en erreur)"
                                    else "File terminée : $done/$total · $failed en erreur",
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (pct == 100) Color(0xFF34D399) else Color(0xFFF59E0B)
                                )
                                Text(
                                    "$pct %",
                                    fontWeight = FontWeight.Bold,
                                    color = if (pct == 100) Color(0xFF34D399) else Color(0xFFF59E0B)
                                )
                            }
                            LinearProgressIndicator(
                                progress = { pct / 100f },
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (!isQueueStaging && !isQueueRunning && failed > 0) {
                                TextButton(onClick = {
                                    val retry = resetFailedCaptureQueueItems(analysisQueue)
                                    if (replaceAnalysisQueue(retry)) enqueueUrisSequentially(emptyList())
                                }) {
                                    Text(
                                        when (currentLang) {
                                            AppLanguage.FR -> "Réessayer les échecs ($failed)"
                                            AppLanguage.IT -> "Riprova gli errori ($failed)"
            AppLanguage.EN -> "Retry failed ($failed)"
                                            AppLanguage.DE -> "Fehler erneut versuchen ($failed)"
                                            AppLanguage.RU -> "Повторить ошибки ($failed)"
                                            AppLanguage.TR -> "Hatalıları yeniden dene ($failed)"
                                            AppLanguage.ZH -> "重试失败项（$failed）"
                                        }
                                    )
                                }
                            }
                            if (!isQueueStaging && !isQueueRunning && waiting == 0 && failed == 0) {
                                TextButton(onClick = { replaceAnalysisQueue(emptyList()) }) {
                                    Text(
                                        when (currentLang) {
                                            AppLanguage.FR -> "Fermer la file"
                                            AppLanguage.IT -> "Svuota la coda"
            AppLanguage.EN -> "Clear queue"
                                            AppLanguage.DE -> "Warteschlange schließen"
                                            AppLanguage.RU -> "Закрыть очередь"
                                            AppLanguage.TR -> "Kuyruğu kapat"
                                            AppLanguage.ZH -> "关闭队列"
                                        }
                                    )
                                }
                            }
                        }
                    }
                } else if (isAnalyzing) {
                    val pct = singleAnalysisPercent.coerceIn(0, 100)
                    LinearProgressIndicator(
                        progress = { pct / 100f },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        when (currentLang) {
                            AppLanguage.FR -> "Analyse OCR en cours : $pct %"
                            AppLanguage.TR -> "OCR ekran analizi: %$pct"
                            AppLanguage.RU -> "OCR-анализ: $pct %"
                            AppLanguage.ZH -> "OCR 截图分析进度：$pct%"
                            AppLanguage.DE -> "OCR-Analyse läuft: $pct %"
                            AppLanguage.IT -> "Analisi OCR della schermata: $pct%"
            AppLanguage.EN -> "OCR screen analysis: $pct%"
                        },
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                errorMessage?.let { msg ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF451A1A)),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                    ) {
                        Text(msg, modifier = Modifier.padding(12.dp), color = Color(0xFFFCA5A5))
                    }
                }

                when (currentTab) {
                    AssistantTab.TABLEAU -> DashboardScreenExtracted(
                        profileId = activeProfileId,
                        profileName = savedProfiles.firstOrNull { it.id == activeProfileId }?.name ?: "Compte principal",
                        playerName = allianceWorkspace.ownProfile.playerName,
                        server = allianceWorkspace.ownProfile.server.ifBlank { allianceWorkspace.server },
                        allianceName = allianceWorkspace.allianceName.ifBlank { allianceWorkspace.ownProfile.allianceName },
                        allianceRank = if (
                            allianceWorkspace.ownProfile.playerName.isNotBlank() ||
                            allianceWorkspace.ownProfile.server.isNotBlank() ||
                            allianceWorkspace.server.isNotBlank() ||
                            allianceWorkspace.allianceName.isNotBlank()
                        ) allianceWorkspace.ownProfile.rank?.labelFor(currentLang).orEmpty() else "",
                        currentLang = currentLang,
                        hasUsagePermission = hasUsagePermission,
                        isMonitoringRunning = isMonitoringRunning,
                        isGameForeground = isGameForeground,
                        onOpenUsageSettings = { UsageStatsDetector.openUsageAccessSettings(context) },
                        onStartMonitoring = {
                            GameForegroundMonitorService.start(
                                context = context,
                                packageFilter = packageFilter
                            )
                        },
                        onStopMonitoring = {
                            GameForegroundMonitorService.stop(context)
                        },
                        onAnalyzeScreenNow = {
                            context.startActivity(
                                Intent(context, ScreenCaptureConsentActivity::class.java).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                            )
                        },
                        playerRole = playerRole,
                        onSelectRole = { playerRole = it; adviceResult = null },
                        currentPower = currentPower,
                        heroesCount = heroes.size,
                        robotsCount = robots.size,
                        resourcesCount = resources.size,
                        resourceRecords = resources,
                        pendingImportsCount = analysisQueue.count { it.status == "waiting" },
                        onAnalyzeImportedImages = { enqueueUrisSequentially(emptyList()) },
                        onPickImage = { imagePicker.launch(arrayOf("image/*")) },
                        onOpenHeroes = { currentTab = AssistantTab.HEROS },
                        onOpenRobots = { currentTab = AssistantTab.ROBOTS },
                        onOpenResources = { resourceInitialSubTab = ResourceSubTab.INVENTAIRE; currentTab = AssistantTab.RESSOURCES },
                        onOpenCoachResources = { resourceInitialSubTab = ResourceSubTab.COACH; currentTab = AssistantTab.RESSOURCES },
                        onOpenResourceSubTab = { subTab -> resourceInitialSubTab = subTab; currentTab = AssistantTab.RESSOURCES },
                        onOpenEvents = { currentTab = AssistantTab.CONSEILS },
                        onOpenEventMode = { mode -> selectedAdviceMode = mode; currentTab = AssistantTab.CONSEILS },
                        onOpenCodes = { currentTab = AssistantTab.CODES },
                        onOpenIdeas = { currentTab = AssistantTab.IDEES },
                        onOpenAlliance = { currentTab = AssistantTab.ALLIANCE },
                        onOpenSettings = { currentTab = AssistantTab.PARAMETRES },
                        onOpenRechargeStore = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.gamermall.net/global/loj/recharge")))
                            }.onFailure {
                                scope.launch { snackbarHostState.showSnackbar("Impossible d’ouvrir la boutique GamerMall. Vérifie qu’un navigateur est disponible.") }
                            }
                        }
                    )
                    AssistantTab.HEROS -> HeroesScreenExtracted(heroes, repository, currentLang) { index, original, updated ->
                        updateHeroAtIndex(heroes, index, original, updated)?.let { heroes = it; adviceResult = null }
                    }
                    AssistantTab.ROBOTS -> RobotsScreenExtracted(robots = robots, onRobotsChange = { robots = it; adviceResult = null }, language = currentLang)
                    AssistantTab.RESSOURCES -> ResourcesScreenExtracted(currentLang, activeProfileId, currentPower, resources, forticladLevel, forticladBuildings, forticladLabProgress, eventRecords, { eventRecords = it }, svsPreparationChecks, { svsPreparationChecks = it }, objectivePower, { objectivePower = it }, objectiveTroops, { objectiveTroops = it }, objectiveResources, { objectiveResources = it }, backupRestoreGeneration, pauseProfileAutosave, { forticladLevel = it }, { forticladBuildings = it }, { forticladLabProgress = it }, resourceInitialSubTab)
                    AssistantTab.CONSEILS -> AdviceScreenExtracted(
                        currentLang = currentLang,
                        onChangeLang = { currentLang = it },
                        selectedMode = selectedAdviceMode,
                        onSelectMode = {
                            selectedAdviceMode = it
                            selectedEventPosition = if (it == AdviceMode.TURMOIL_SURGE) "reinforcement" else "joiner"
                            adviceResult = null
                        },
                        playerRole = playerRole,
                        eventPosition = selectedEventPosition,
                        onEventPositionChange = { selectedEventPosition = it; adviceResult = null },
                        marchCapacity = marchCapacityInput,
                        onMarchCapacityChange = { marchCapacityInput = it; adviceResult = null },
                        selectedGorilla = selectedGorilla,
                        onGorillaChange = { selectedGorilla = it; adviceResult = null },
                        gorillaRuns = gorillaRuns,
                        onAddGorillaRun = { run -> gorillaRuns = (listOf(run) + gorillaRuns).take(100) },
                        onClearGorillaRuns = { gorillaRuns = emptyList() },
                        advice = adviceResult,
                        isLoading = isFetchingAdvice,
                        onGenerateAdvice = {
                            val requestContext = TacticalAdviceUiContext(
                                profileId = activeProfileId,
                                mode = selectedAdviceMode,
                                language = currentLang,
                                playerRole = playerRole,
                                eventPosition = selectedEventPosition,
                                marchCapacity = marchCapacityInput.toLongOrNull(),
                                gorillaName = selectedGorilla.takeIf { selectedAdviceMode == AdviceMode.GORILLA_LEGION },
                                heroRosterSnapshot = heroes.toString(),
                                robotRosterSnapshot = robots.toString(),
                                powerSnapshot = trustedPowerText(currentPower).orEmpty().orEmpty()
                            )
                            scope.launch {
                                // The UI disables the button after recomposition; this mutex also
                                // closes the rapid-double-tap window and shares the guard with
                                // the automatic post-capture advice request.
                                if (!adviceGenerationMutex.tryLock()) return@launch
                                isFetchingAdvice = true
                                fun currentAdviceContext() = TacticalAdviceUiContext(
                                    profileId = activeProfileId,
                                    mode = selectedAdviceMode,
                                    language = currentLang,
                                    playerRole = playerRole,
                                    eventPosition = selectedEventPosition,
                                    marchCapacity = marchCapacityInput.toLongOrNull(),
                                    gorillaName = selectedGorilla.takeIf { selectedAdviceMode == AdviceMode.GORILLA_LEGION },
                                    heroRosterSnapshot = heroes.toString(),
                                    robotRosterSnapshot = robots.toString(),
                                    powerSnapshot = trustedPowerText(currentPower).orEmpty()
                                )
                                try {
                                    errorMessage = null
                                    repository.fetchTacticalAdvice(
                                        mode = requestContext.mode,
                                        language = requestContext.language,
                                        playerRole = requestContext.playerRole,
                                        heroes = heroes,
                                        robots = robots,
                                        powerText = trustedPowerText(currentPower),
                                        eventPosition = requestContext.eventPosition,
                                        marchCapacity = requestContext.marchCapacity,
                                        gorillaName = requestContext.gorillaName
                                    ).onSuccess { result ->
                                        // Never display a late result for another profile or changed Coach inputs.
                                        if (isTacticalAdviceUiContextCurrent(requestContext, currentAdviceContext())) adviceResult = result
                                    }.onFailure { failure ->
                                        if (isTacticalAdviceUiContextCurrent(requestContext, currentAdviceContext())) errorMessage = failure.message
                                    }
                                } finally {
                                    isFetchingAdvice = false
                                    adviceGenerationMutex.unlock()
                                }
                            }
                        }
                    )
                    AssistantTab.CODES -> GiftCodesScreenExtracted(currentLang, giftCodeSnapshot, giftCodesRefreshing, ::refreshGiftCodes) { code, used ->
                        giftCodeSnapshot = GiftCodeRepository.markAsUsed(giftCodeSnapshot, code, used)
                        giftCodePrefs.edit().putString("snapshot", gorillaJson.encodeToString(giftCodeSnapshot)).apply()
                    }
                    AssistantTab.IDEES -> ImprovementRequestsScreen(currentLang, authRepository)
                    AssistantTab.ALLIANCE -> AllianceScreenRestored(
                        language = currentLang,
                        workspace = allianceWorkspace,
                        heroes = heroes,
                        robots = robots,
                        currentPowerText = currentPower?.puissanceTotaleTexte.orEmpty(),
                        linkedAllianceId = cloudAllianceId,
                        onLinkedAllianceIdChange = { cloudAllianceId = it },
                        onSaveWorkspace = { allianceWorkspace = it }
                    )
                    AssistantTab.PARAMETRES -> SettingsScreenExtracted(
                        currentLang = currentLang,
                        onChangeLang = { currentLang = it },
                        hasUsagePermission = hasUsagePermission,
                        onOpenUsageSettings = { UsageStatsDetector.openUsageAccessSettings(context) },
                        cloudProfiles = (
                            savedProfiles.filterNot { it.id == activeProfileId } +
                                snapshotProfile(
                                    activeProfileId,
                                    savedProfiles.firstOrNull { it.id == activeProfileId }?.name ?: "Compte principal"
                                )
                        ),
                        onRestoreCloudProfile = { profile, ownerUserId, progression, updatedAt ->
                            restoreCloudPlayerProfile(profile, ownerUserId, progression, updatedAt)
                        },
                        onRestoreMissingCloudProfiles = ::restoreMissingCloudProfiles,
                        onRestoreCloudArchive = ::restoreCloudArchive,
                        onExportLocalZip = {
                            if (isBackupPickerOpen || isBackupExporting || isBackupImporting || isQueueStaging || isAnalyzing || isQueueRunning || pendingReview != null || pendingReviewCompletion != null || capturedScreenPayload != null || sharedScreenshotUris.isNotEmpty() || hasUnresolvedCaptureBackupState(analysisQueuePreferences, sharedScreenshotInboxPreferences)) {
                                scope.launch { snackbarHostState.showSnackbar("Termine les captures en attente ou en erreur avant d’exporter la sauvegarde ZIP.") }
                            } else {
                                isBackupPickerOpen = true
                                runCatching { backupExportLauncher.launch("landsofjail-backup.zip") }
                                    .onFailure { failure -> isBackupPickerOpen = false; errorMessage = failure.message ?: "Impossible d’ouvrir le sélecteur d’export." }
                            }
                        },
                        onImportLocalZip = {
                            if (isBackupPickerOpen || isBackupExporting || isBackupImporting || pauseProfileAutosave || isAdoptingProfile || isQueueStaging || isAnalyzing || isQueueRunning || pendingReview != null || pendingReviewCompletion != null || capturedScreenPayload != null || sharedScreenshotUris.isNotEmpty() || hasUnresolvedCaptureBackupState(analysisQueuePreferences, sharedScreenshotInboxPreferences)) {
                                scope.launch { snackbarHostState.showSnackbar("Termine les captures en attente ou en erreur avant d’importer une sauvegarde ZIP.") }
                            } else {
                                showImportConfirm = true
                            }
                        },
                        onAuthenticatedSession = { userId ->
                            onAuthenticatedSession(userId)
                            val currentProfileId = activeProfileId
                            val owner = ProfileOwnershipStore(profilePreferences).read()
                                .ownerOf(currentProfileId)
                            if (owner == PlayerProfileOwnership.Guest) {
                                val currentName = savedProfiles.firstOrNull { it.id == currentProfileId }?.name ?: "Compte principal"
                                val fingerprint = ProfileOwnershipRegistry.fingerprint(
                                    gorillaJson.encodeToString(snapshotProfile(currentProfileId, currentName))
                                )
                                pendingGuestClaim = Triple(userId, currentProfileId, fingerprint)
                            } else {
                                scope.launch {
                                    snackbarHostState.showSnackbar(
                                        if (owner == PlayerProfileOwnership.UnclaimedLegacy)
                                            "Profil historique détecté : utilise l’adoption ZIP vérifiée avant de le rattacher."
                                        else "Ce profil n’est pas un profil invité disponible pour une première association."
                                    )
                                }
                            }
                        },
                        onSessionInvalidated = onSessionInvalidated,
                        onPrepareProfileAdoption = {
                            if (isBackupPickerOpen || isBackupExporting || isBackupImporting || isAdoptingProfile || isQueueStaging || isAnalyzing || isQueueRunning || pendingReview != null || pendingReviewCompletion != null || capturedScreenPayload != null || sharedScreenshotUris.isNotEmpty() || hasUnresolvedCaptureBackupState(analysisQueuePreferences, sharedScreenshotInboxPreferences)) {
                                scope.launch { snackbarHostState.showSnackbar("Termine les captures en attente ou en erreur avant de préparer l’adoption.") }
                            } else {
                                adoptionExportProfileId = activeProfileId
                                isBackupPickerOpen = true
                                runCatching { backupExportLauncher.launch("landsofjail-adoption.zip") }
                                    .onFailure { failure -> isBackupPickerOpen = false; adoptionExportProfileId = null; errorMessage = failure.message ?: "Impossible d’ouvrir le sélecteur d’adoption." }
                            }
                        }
                    )
                }

                pendingReview?.let { review ->
                    AlertDialog(
                        onDismissRequest = {
                            pendingReview = null
                            reviewHeroes = emptyList()
                            reviewRobots = emptyList()
                            pendingReviewCompletion?.complete(false)
                        },
                        title = { Text("Vérifier les héros détectés") },
                        text = {
                            Column(
                                modifier = Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    "Corrige les informations à partir de la capture originale. Rien ne sera enregistré avant confirmation.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFFBBF24)
                                )
                                if (reviewHeroes.isEmpty()) {
                                    Text("Aucun héros détecté. Tu peux confirmer pour enregistrer les autres données.")
                                }
                                Text("Robots / compagnons", fontWeight = FontWeight.SemiBold)
                                if (reviewRobots.isEmpty()) {
                                    Text("Aucun robot détecté automatiquement. Tu peux l'ajouter et compléter ses informations depuis ta capture.", style = MaterialTheme.typography.bodySmall)
                                }
                                reviewRobots.forEachIndexed { index, robot ->
                                    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF172033)), modifier = Modifier.fillMaxWidth()) {
                                        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                            Text("Robot ${index + 1}", fontWeight = FontWeight.SemiBold)
                                            OutlinedTextField(value = robot.nom, onValueChange = { value -> reviewRobots = reviewRobots.toMutableList().also { it[index] = robot.copy(nom = value) } }, label = { Text("Nom du robot") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                            OutlinedTextField(value = robot.niveau.orEmpty(), onValueChange = { value -> reviewRobots = reviewRobots.toMutableList().also { it[index] = robot.copy(niveau = value) } }, label = { Text("Niveau") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                            OutlinedTextField(value = robot.puissance.orEmpty(), onValueChange = { value -> reviewRobots = reviewRobots.toMutableList().also { it[index] = robot.copy(puissance = value) } }, label = { Text("Puissance") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                            OutlinedTextField(value = robot.rarete.orEmpty(), onValueChange = { value -> reviewRobots = reviewRobots.toMutableList().also { it[index] = robot.copy(rarete = value) } }, label = { Text("Rareté") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                            robot.competences.forEachIndexed { skillIndex, skill ->
                                                OutlinedTextField(
                                                    value = skill.niveau,
                                                    onValueChange = { value ->
                                                        val updatedRobots: MutableList<RobotRecord> = reviewRobots.toMutableList()
                                                        val currentRobot: RobotRecord = updatedRobots[index]
                                                        val updatedSkills: MutableList<RobotSkill> = currentRobot.competences.toMutableList()
                                                        updatedSkills[skillIndex] = skill.copy(niveau = value)
                                                        updatedRobots[index] = currentRobot.copy(competences = updatedSkills)
                                                        reviewRobots = updatedRobots
                                                    },
                                                    label = { Text(skill.nom) },
                                                    singleLine = true,
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                            }
                                            if (robot.incertain) Text(robot.raisonIncertitude ?: "Informations à vérifier", color = Color(0xFFFBBF24), style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                                TextButton(onClick = { reviewRobots = reviewRobots + RobotRecord(nom = "") }) { Text("＋ Ajouter un robot") }
                                reviewHeroes.forEachIndexed { index, hero ->
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = Color(0xFF172033)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                            Text("Héros ${index + 1}", fontWeight = FontWeight.SemiBold)
                                            OutlinedTextField(
                                                value = hero.nom,
                                                onValueChange = { value ->
                                                    reviewHeroes = reviewHeroes.toMutableList().also { it[index] = hero.copy(nom = value) }
                                                },
                                                label = { Text("Nom") },
                                                singleLine = true,
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                            OutlinedTextField(
                                                value = hero.niveau?.toString() ?: "",
                                                onValueChange = { value ->
                                                    val level = value.toIntOrNull()
                                                    reviewHeroes = reviewHeroes.toMutableList().also {
                                                        it[index] = hero.copy(niveau = level, niveauTexte = level?.let { "Niv. $it" } ?: "Inconnu")
                                                    }
                                                },
                                                label = { Text("Niveau") },
                                                singleLine = true,
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                            OutlinedTextField(
                                                value = hero.etoiles.orEmpty(),
                                                onValueChange = { value -> reviewHeroes = reviewHeroes.toMutableList().also { it[index] = hero.copy(etoiles = value) } },
                                                label = { Text("Étoiles") },
                                                singleLine = true,
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                            OutlinedTextField(
                                                value = hero.puissanceHero.orEmpty(),
                                                onValueChange = { value -> reviewHeroes = reviewHeroes.toMutableList().also { it[index] = hero.copy(puissanceHero = value) } },
                                                label = { Text("Puissance") },
                                                singleLine = true,
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                            hero.competences.forEachIndexed { skillIndex, skill ->
                                                OutlinedTextField(
                                                    value = skill.niveau,
                                                    onValueChange = { value ->
                                                        reviewHeroes = reviewHeroes.toMutableList().also { list ->
                                                            val current = list[index]
                                                            list[index] = current.copy(
                                                                competences = current.competences.toMutableList().also { skills ->
                                                                    skills[skillIndex] = skill.copy(niveau = value)
                                                                }
                                                            )
                                                        }
                                                    },
                                                    label = { Text(skill.nom) },
                                                    singleLine = true,
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                            }
                                            if (hero.incertain) {
                                                Text(hero.raisonIncertitude ?: "Lecture incertaine : vérifie ce héros.", color = Color(0xFFFBBF24), style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                    }
                                }
                            }
                        },
                        confirmButton = {
                            TextButton(
                                enabled = !pauseProfileAutosave && reviewHeroes.all { it.nom.isNotBlank() && (it.niveau == null || it.niveau in 1..999) } && reviewRobots.all { it.nom.isNotBlank() },
                                onClick = {
                                    val completion = pendingReviewCompletion ?: return@TextButton
                                    val profileIdToSave = activeProfileId
                                    val profileName = savedProfiles.firstOrNull { it.id == profileIdToSave }?.name
                                        ?: "Compte principal"
                                    val previousProfile = snapshotProfile(profileIdToSave, profileName)
                                    val confirmed = review.copy(
                                        sourceCapturedAtEpochMillis = pendingReviewSourceCapturedAtEpochMillis
                                            ?: review.sourceCapturedAtEpochMillis,
                                        robots = reviewRobots.map(::preserveRobotReviewUncertainty),
                                        heros = reviewHeroes.map(::preserveHeroReviewUncertainty)
                                    )
                                    mergeNewAnalysis(confirmed)
                                    val updatedProfile = snapshotProfile(profileIdToSave, profileName)
                                    val nextProfiles = savedProfiles.filterNot { it.id == profileIdToSave } + updatedProfile

                                    // Do not mark the queue item as done until its analysis and image
                                    // reference are durably committed in the profile snapshot.
                                    pauseProfileAutosave = true
                                    BackupStorageCoordinator.invalidatePendingAutosaves()
                                    val saveGeneration = BackupStorageCoordinator.nextProfileGeneration()
                                    scope.launch {
                                        val committedProfiles = runCatching {
                                            withContext(Dispatchers.IO) {
                                                BackupStorageCoordinator.withExclusive {
                                                    if (!BackupStorageCoordinator.isLatestProfileGeneration(saveGeneration)) {
                                                        null
                                                    } else {
                                                        // Merge any retention tombstone committed while the review was open.
                                                        val durableProfiles = gorillaJson.decodeFromString<List<SavedPlayerProfile>>(
                                                            profilePreferences.getString("player_profiles_v1", "[]") ?: "[]"
                                                        )
                                                        val safeNextProfiles = preserveRetainedAnalysisImagePointers(
                                                            nextProfiles, durableProfiles
                                                        )
                                                        val committed = profilePreferences.edit()
                                                            .putString("player_profiles_v1", gorillaJson.encodeToString(safeNextProfiles))
                                                            .putString("active_profile_id", profileIdToSave)
                                                            .commit()
                                                        safeNextProfiles.takeIf { committed }
                                                    }
                                                }
                                            }
                                        }.onFailure(::rethrowCancellationOrFatalAppStorageFailure)
                                            .getOrNull()

                                        if (committedProfiles == null) {
                                            analyses = previousProfile.analyses
                                            heroes = previousProfile.heroes
                                            robots = previousProfile.robots
                                            resources = previousProfile.resources
                                            currentPower = previousProfile.currentPower
                                            pauseProfileAutosave = false
                                            errorMessage = "Impossible d’enregistrer durablement cette analyse. La capture reste dans la file pour réessayer."
                                            snackbarHostState.showSnackbar(errorMessage!!)
                                            return@launch
                                        }

                                        // Persist structured building observations to the Coach profile
                                        // only after the screenshot review and player-profile commit succeed.
                                        // Profile switching is blocked while this review is active.
                                        val sourceCapturedAt = confirmed.sourceCapturedAtEpochMillis
                                        val coachWrite = sourceCapturedAt?.let { capturedAt ->
                                            runCatching {
                                                withContext(Dispatchers.IO) {
                                                    ProgressionProfileStore.updateAfterApprovedCapture(
                                                        context = context,
                                                        profileId = profileIdToSave,
                                                        buildingObservations = confirmed.niveauxBatiments,
                                                        resources = confirmed.ressources,
                                                        capturedAtEpochMillis = capturedAt
                                                    )
                                                }
                                            }.onFailure(::rethrowCancellationOrFatalAppStorageFailure)
                                        }
                                        if (coachWrite?.isFailure == true) {
                                            errorMessage = "Capture enregistrée, mais la mise à jour du Coach a échoué : " +
                                                (coachWrite.exceptionOrNull()?.message ?: "erreur de stockage")
                                        }

                                        savedProfiles = committedProfiles
                                        pendingReview = null
                                        reviewHeroes = emptyList()
                                        reviewRobots = emptyList()
                                        pauseProfileAutosave = false
                                        completion.complete(true)

                                        // A capture may request a refresh automatically, but it must
                                        // not overlap a manual request (or another capture refresh).
                                        if (adviceGenerationMutex.tryLock()) {
                                            isFetchingAdvice = true
                                            val requestContext = TacticalAdviceUiContext(
                                                profileId = activeProfileId,
                                                mode = selectedAdviceMode,
                                                language = currentLang,
                                                playerRole = playerRole,
                                                eventPosition = selectedEventPosition,
                                                marchCapacity = marchCapacityInput.toLongOrNull(),
                                                gorillaName = selectedGorilla.takeIf { selectedAdviceMode == AdviceMode.GORILLA_LEGION },
                                                heroRosterSnapshot = heroes.toString(),
                                                robotRosterSnapshot = robots.toString(),
                                                powerSnapshot = trustedPowerText(currentPower).orEmpty()
                                            )
                                            fun currentAdviceContext() = TacticalAdviceUiContext(
                                                profileId = activeProfileId,
                                                mode = selectedAdviceMode,
                                                language = currentLang,
                                                playerRole = playerRole,
                                                eventPosition = selectedEventPosition,
                                                marchCapacity = marchCapacityInput.toLongOrNull(),
                                                gorillaName = selectedGorilla.takeIf { selectedAdviceMode == AdviceMode.GORILLA_LEGION },
                                                heroRosterSnapshot = heroes.toString(),
                                                robotRosterSnapshot = robots.toString(),
                                                powerSnapshot = trustedPowerText(currentPower).orEmpty()
                                            )
                                            try {
                                                repository.fetchTacticalAdvice(
                                                    mode = requestContext.mode,
                                                    language = requestContext.language,
                                                    playerRole = requestContext.playerRole,
                                                    heroes = mergeHeroRecords(heroes, confirmed.heros),
                                                    robots = mergeRobotRecords(robots, confirmed.robots),
                                                    powerText = trustedPowerText(confirmed.puissance?.let { mergePowerMetric(currentPower, it) } ?: currentPower),
                                                    eventPosition = requestContext.eventPosition,
                                                    marchCapacity = requestContext.marchCapacity,
                                                    gorillaName = requestContext.gorillaName
                                                ).onSuccess { result ->
                                                    // Ignore late responses if the profile or any selected Coach input changed.
                                                    if (isTacticalAdviceUiContextCurrent(requestContext, currentAdviceContext())) {
                                                        adviceResult = result
                                                    }
                                                }.onFailure { failure ->
                                                    if (isTacticalAdviceUiContextCurrent(requestContext, currentAdviceContext())) errorMessage = failure.message
                                                }
                                            } finally {
                                                isFetchingAdvice = false
                                                adviceGenerationMutex.unlock()
                                            }
                                        }
                                        snackbarHostState.showSnackbar("Capture vérifiée et enregistrée.")
                                    }
                                }
                            ) { Text("Confirmer et enregistrer") }
                        },
                        dismissButton = {
                            TextButton(
                                enabled = !pauseProfileAutosave,
                                onClick = {
                                    pendingReview = null
                                    reviewHeroes = emptyList()
                                    reviewRobots = emptyList()
                                    pendingReviewSourceCapturedAtEpochMillis = null
                                    pendingReviewCompletion?.complete(false)
                                }) {
                                Text("Ignorer")
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
internal fun LanguageSelectorRow(
    currentLang: AppLanguage,
    onChangeLang: (AppLanguage) -> Unit
) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        items(AppLanguage.entries) { lang ->
            FilterChip(
                selected = currentLang == lang,
                onClick = { onChangeLang(lang) },
                label = { Text(lang.label, fontSize = 11.sp, maxLines = 1) }
            )
        }
    }
}

@Composable
private fun GiftCodesScreenExtracted(
    language: AppLanguage,
    snapshot: GiftCodeSnapshot,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    onToggleUsed: (String, Boolean) -> Unit
) {
    val labels = when (language) {
        AppLanguage.FR -> listOf("Codes cadeaux Land of Jail", "Actualiser", "Déjà utilisé", "Marquer comme utilisé", "Aucun code répertorié.")
        AppLanguage.IT -> listOf("Codici regalo di Land of Jail", "Aggiorna", "Già utilizzato", "Segna come utilizzato", "Nessun codice disponibile.")
        AppLanguage.EN -> listOf("Land of Jail gift codes", "Refresh", "Already used", "Mark as used", "No codes listed.")
        AppLanguage.DE -> listOf("Land of Jail Geschenkcodes", "Aktualisieren", "Bereits verwendet", "Als verwendet markieren", "Keine Codes gelistet.")
        AppLanguage.TR -> listOf("Land of Jail hediye kodları", "Yenile", "Kullanıldı", "Kullanıldı olarak işaretle", "Kod bulunamadı.")
        AppLanguage.RU -> listOf("Подарочные коды Land of Jail", "Обновить", "Уже использован", "Отметить использованным", "Коды не найдены.")
        AppLanguage.ZH -> listOf("Land of Jail 礼包码", "刷新", "已使用", "标记为已使用", "暂无代码。")
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(labels[0], style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(when (language) {
                    AppLanguage.FR -> "La validité des codes communautaires doit être vérifiée dans le jeu."
                    AppLanguage.IT -> "I codici della community devono essere verificati nel gioco."
            AppLanguage.EN -> "Community codes must be checked in the game."
                    AppLanguage.DE -> "Community-Codes müssen im Spiel überprüft werden."
                    AppLanguage.TR -> "Topluluk kodları oyun içinde kontrol edilmelidir."
                    AppLanguage.RU -> "Работоспособность кодов сообщества нужно проверить в игре."
                    AppLanguage.ZH -> "社区兑换码需在游戏中验证。"
                }, style = MaterialTheme.typography.bodySmall)
                Text((when (language) {
                    AppLanguage.FR -> "Dernière actualisation : "
                    AppLanguage.IT -> "Ultimo aggiornamento: "
            AppLanguage.EN -> "Last updated: "
                    AppLanguage.DE -> "Zuletzt aktualisiert: "
                    AppLanguage.TR -> "Son güncelleme: "
                    AppLanguage.RU -> "Последнее обновление: "
                    AppLanguage.ZH -> "最后更新："
                }) + snapshot.updatedAt.ifBlank { "—" }, style = MaterialTheme.typography.labelSmall)
                Button(onClick = onRefresh, enabled = !refreshing) {
                    if (refreshing) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp) else Text(labels[1])
                }
                snapshot.sourceErrors.forEach { error ->
                    val displayError = if (
                        error.contains("MrGuider", ignoreCase = true) &&
                        Regex("HTTP\\s*403", RegexOption.IGNORE_CASE).containsMatchIn(error)
                    ) {
                        when (language) {
                            AppLanguage.FR -> "MrGuider est temporairement inaccessible (403). Les autres catalogues restent consultés."
                            AppLanguage.IT -> "MrGuider è temporaneamente inaccessibile (403). Gli altri cataloghi continuano a essere consultati."
                            AppLanguage.EN -> "MrGuider is temporarily inaccessible (403). The other catalogs are still checked."
                            AppLanguage.DE -> "MrGuider ist vorübergehend nicht erreichbar (403). Die anderen Kataloge werden weiterhin geprüft."
                            AppLanguage.TR -> "MrGuider geçici olarak erişilemiyor (403). Diğer kataloglar kontrol edilmeye devam ediyor."
                            AppLanguage.RU -> "MrGuider временно недоступен (403). Остальные каталоги продолжают проверяться."
                            AppLanguage.ZH -> "MrGuider 暂时无法访问（403）。其他代码目录仍会继续检查。"
                        }
                    } else error
                    Text(displayError, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        if (snapshot.entries.isEmpty()) Text(labels[4], Modifier.padding(12.dp))
        else snapshot.entries.forEach { entry ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(entry.code, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (entry.reward.isNotBlank()) Text(entry.reward, style = MaterialTheme.typography.bodySmall)
                    val statusLabel = when (entry.status) {
                        "COMMUNITY_LISTED" -> when (language) { AppLanguage.FR -> "Signalé par la communauté"; AppLanguage.IT -> "Segnalato dalla community"
            AppLanguage.EN -> "Community reported"; AppLanguage.DE -> "Von der Community gemeldet"; AppLanguage.TR -> "Topluluk tarafından bildirildi"; AppLanguage.RU -> "Сообщено сообществом"; AppLanguage.ZH -> "社区报告" }
                        "UNVERIFIED" -> when (language) { AppLanguage.FR -> "Non vérifié"; AppLanguage.IT -> "Non verificato"
            AppLanguage.EN -> "Unverified"; AppLanguage.DE -> "Nicht verifiziert"; AppLanguage.TR -> "Doğrulanmadı"; AppLanguage.RU -> "Не проверен"; AppLanguage.ZH -> "未验证" }
                        "NEEDS_REVIEW" -> when (language) { AppLanguage.FR -> "À vérifier"; AppLanguage.IT -> "Da verificare"
            AppLanguage.EN -> "Needs review"; AppLanguage.DE -> "Zu prüfen"; AppLanguage.TR -> "Kontrol edilmeli"; AppLanguage.RU -> "Требует проверки"; AppLanguage.ZH -> "待核实" }
                        "EXPIRED" -> when (language) { AppLanguage.FR -> "Expiré"; AppLanguage.IT -> "Scaduto"
            AppLanguage.EN -> "Expired"; AppLanguage.DE -> "Abgelaufen"; AppLanguage.TR -> "Süresi doldu"; AppLanguage.RU -> "Истёк"; AppLanguage.ZH -> "已过期" }
                        else -> entry.status
                    }
                    val statusPrefix = when (language) { AppLanguage.FR -> "Statut : "; AppLanguage.IT -> "Stato: "
            AppLanguage.EN -> "Status: "; AppLanguage.DE -> "Status: "; AppLanguage.TR -> "Durum: "; AppLanguage.RU -> "Статус: "; AppLanguage.ZH -> "状态：" }
                    val expiryPrefix = when (language) { AppLanguage.FR -> " · Expire : "; AppLanguage.IT -> " · Scade: "
            AppLanguage.EN -> " · Expires: "; AppLanguage.DE -> " · Läuft ab: "; AppLanguage.TR -> " · Son tarih: "; AppLanguage.RU -> " · Истекает: "; AppLanguage.ZH -> " · 到期：" }
                    Text(statusPrefix + statusLabel + if (entry.expiresAt.isNotBlank()) expiryPrefix + entry.expiresAt else "", style = MaterialTheme.typography.bodySmall)
                    if (entry.source.isNotBlank()) Text((when (language) { AppLanguage.FR -> "Source : "; AppLanguage.IT -> "Fonte: "
            AppLanguage.EN -> "Source: "; AppLanguage.DE -> "Quelle: "; AppLanguage.TR -> "Kaynak: "; AppLanguage.RU -> "Источник: "; AppLanguage.ZH -> "来源：" }) + entry.source, style = MaterialTheme.typography.labelSmall)
                    TextButton(onClick = { onToggleUsed(entry.code, entry.playerStatus != "ALREADY_USED") }) {
                        Text(if (entry.playerStatus == "ALREADY_USED") labels[2] else labels[3])
                    }
                }
            }
        }
    }
}

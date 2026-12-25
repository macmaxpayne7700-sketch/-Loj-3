package com.landsofjail.assistant.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.landsofjail.assistant.data.BackupStorageCoordinator
import com.landsofjail.assistant.data.PlayerProfileBackupArchive
import com.landsofjail.assistant.data.CloudProfileBatchIdentity
import com.landsofjail.assistant.data.CloudProfilePayloadValidator
import com.landsofjail.assistant.data.CloudGameAccountProfilePayload
import com.landsofjail.assistant.data.ProgressionProfileMigration
import com.landsofjail.assistant.data.decodeCloudGameAccountProfilePayload
import com.landsofjail.assistant.data.planCloudProfileRestore
import com.landsofjail.assistant.data.ProfileOwnershipStore
import com.landsofjail.assistant.data.CloudProfileSyncStatusStore
import com.landsofjail.assistant.data.CloudProfileAutoSyncWorker
import com.landsofjail.assistant.data.SupabaseAuthRepository
import com.landsofjail.assistant.data.isCloudArchiveHistoryVerified
import com.landsofjail.assistant.model.AppLanguage
import com.landsofjail.assistant.model.SavedPlayerProfile
import com.landsofjail.assistant.model.ProgressionPlayerProfile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

@Composable
internal fun CloudPlayerProfileBackupCard(
    language: AppLanguage,
    localProfiles: List<SavedPlayerProfile>,
    onRestoreProfile: (SavedPlayerProfile, String, ProgressionPlayerProfile?, String) -> Unit,
    onRestoreMissingProfiles: (List<SupabaseAuthRepository.GameAccountProfileCloud>) -> Unit,
    onRestoreArchive: (File) -> Boolean
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val auth = remember(context) { SupabaseAuthRepository(context) }
    val prefs = remember(context) {
        context.getSharedPreferences("loj_assistant", android.content.Context.MODE_PRIVATE)
    }
    val codec = remember { Json { ignoreUnknownKeys = true; encodeDefaults = true } }
    var cloudProfiles by remember { mutableStateOf<List<SupabaseAuthRepository.GameAccountProfileCloud>>(emptyList()) }
    var cloudArchives by remember { mutableStateOf<List<SupabaseAuthRepository.CloudProfileArchiveInfo>>(emptyList()) }
    var selected by remember { mutableStateOf<SupabaseAuthRepository.GameAccountProfileCloud?>(null) }
    var selectedArchive by remember { mutableStateOf<SupabaseAuthRepository.CloudProfileArchiveInfo?>(null) }
    var confirmMissingProfiles by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }
    var localSyncStatuses by remember { mutableStateOf<Map<String, CloudProfileSyncStatusStore.Status>>(emptyMap()) }
    val signedInUserId = auth.currentSession()?.user_id

    LaunchedEffect(signedInUserId, localProfiles.map { it.id }) {
        val accountId = signedInUserId?.takeIf { com.landsofjail.assistant.data.isValidSupabaseUserId(it) }
        if (accountId == null) {
            localSyncStatuses = emptyMap()
        } else {
            val statusStore = CloudProfileSyncStatusStore(
                context.getSharedPreferences(CloudProfileSyncStatusStore.PREFERENCES_NAME, android.content.Context.MODE_PRIVATE)
            )
            // Poll only while this card is composed; cancellation stops the loop on exit.
            while (kotlin.coroutines.coroutineContext.isActive) {
                if (auth.currentSession()?.user_id != accountId) {
                    localSyncStatuses = emptyMap()
                    break
                }
                val staleBeforeMs = System.currentTimeMillis() - 15L * 60L * 1000L
                var recoveredSync = false
                val statuses = localProfiles.mapNotNull { profile ->
                    // WorkManager owns automatic sync for active and secondary profiles.
                    // Recover any abandoned marker so a stopped worker can be queued again.
                    if (statusStore.requeueStaleSyncing(profile.id, accountId, staleBeforeMs) ||
                        statusStore.requeueStaleQueued(profile.id, accountId, staleBeforeMs)
                    ) {
                        recoveredSync = true
                    }
                    statusStore.read(profile.id, accountId)?.let { profile.id to it }
                }.toMap()
                localSyncStatuses = statuses
                if (recoveredSync && auth.currentSession()?.user_id == accountId) {
                    CloudProfileAutoSyncWorker.enqueue(context, accountId)
                }
                delay(2_000L)
            }
        }
    }

    fun say(fr: String, en: String, de: String, tr: String, ru: String, zh: String, it: String): String =
        when (language) {
            AppLanguage.FR -> fr
            AppLanguage.EN -> en
            AppLanguage.DE -> de
            AppLanguage.TR -> tr
            AppLanguage.RU -> ru
            AppLanguage.ZH -> zh
            AppLanguage.IT -> it
        }

    LaunchedEffect(auth.currentSession()?.user_id) {
        val expectedUserId = auth.currentSession()?.user_id
        // Never keep a previous account's cloud listing visible after sign-out or account switch.
        cloudProfiles = emptyList()
        cloudArchives = emptyList()
        message = null
        isError = false
        if (!expectedUserId.isNullOrBlank()) {
            val profilesResult = auth.fetchGameAccountProfiles(expectedUserId = expectedUserId)
            if (auth.currentSession()?.user_id == expectedUserId) {
                profilesResult.onSuccess { cloudProfiles = it }
                    .onFailure {
                        message = it.message ?: say("Lecture des profils cloud impossible.", "Could not load cloud profiles.", "Cloud-Profile konnten nicht geladen werden.", "Bulut profilleri yüklenemedi.", "Не удалось загрузить облачные профили.", "无法加载云端档案。", "Impossibile caricare i profili cloud.")
                        isError = true
                    }
            }
            val archivesResult = auth.fetchPlayerProfileArchives()
            if (auth.currentSession()?.user_id == expectedUserId) {
                archivesResult.onSuccess { cloudArchives = it }
                    .onFailure {
                        if (message == null) {
                            message = it.message ?: say("Lecture des archives ZIP impossible.", "Could not load ZIP archives.", "ZIP-Archive konnten nicht geladen werden.", "ZIP arşivleri yüklenemedi.", "Не удалось загрузить ZIP-архивы.", "无法加载 ZIP 存档。", "Impossibile caricare gli archivi ZIP.")
                            isError = true
                        }
                    }
            }
        }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFF151C27)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Text(say("Profils joueurs — sauvegarde cloud", "Player profiles — cloud backup", "Spielerprofile — Cloud-Backup", "Oyuncu profilleri — bulut yedeği", "Профили игроков — облачная копия", "玩家档案 — 云备份", "Profili giocatore — backup cloud"), style = MaterialTheme.typography.titleMedium)
            Text(
                say(
                    "Envoie tes profils sur ton compte pour les retrouver sur un autre appareil. Les autres profils locaux ne sont jamais supprimés.",
                    "Upload profiles to your account and restore them on another device. Other local profiles are never deleted.",
                    "Lade Profile in dein Konto hoch. Andere lokale Profile werden nie gelöscht.",
                    "Profillerini hesabına yükle. Diğer yerel profiller silinmez.",
                    "Загрузи профили в аккаунт. Остальные локальные профили не удаляются.",
                    "将档案上传到账户。其他本地档案不会被删除。",
                    "Carica i profili sul tuo account. Gli altri profili locali non vengono eliminati."
                ),
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFFB8C3D1)
            )
            Text(
                say(
                    "Important : les images des captures et les routines et minuteries enregistrées sur cet appareil ne sont pas envoyées par cette sauvegarde cloud. Utilise Exporter la sauvegarde ZIP pour transférer aussi ces données.",
                    "Important: screenshot images and routine and timer states saved on this device are not uploaded by this cloud backup. Use ZIP export to transfer those too.",
                    "Wichtig: Screenshot-Bilder und auf diesem Gerät gespeicherte Routinen und Timer werden nicht hochgeladen. Für diese Daten den ZIP-Export verwenden.",
                    "Önemli: ekran görüntüleri ve bu cihazda kayıtlı rutinler ve zamanlayıcılar buluta yüklenmez. Bunlar için ZIP yedeğini kullan.",
                    "Важно: изображения снимков и общие состояния процедур и таймеров, сохранённые на этом устройстве, не загружаются. Для их переноса используй ZIP-экспорт.",
                    "注意：截图图片和此设备保存的例程和计时器状态不会上传。要传输这些数据，请使用 ZIP 备份。",
                    "Importante: le immagini degli screenshot e gli stati delle routine e dei timer salvati su questo dispositivo non vengono caricati. Usa l'esportazione ZIP."
                ),
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFFFBBF24)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    enabled = !busy && localProfiles.isNotEmpty(),
                    modifier = Modifier.weight(1f),
                    onClick = {
                        scope.launch {
                            busy = true
                            message = null
                            var uploadedCount = 0
                            var totalProfileCount = 0
                            var allProfilesUploaded = false
                            val result = runCatching {
                                val batchIdentity = CloudProfileBatchIdentity(
                                    auth.currentSession()?.user_id.orEmpty()
                                )
                                require(batchIdentity.userId.isNotBlank()) {
                                    "Connecte-toi avant de sauvegarder les profils dans le cloud."
                                }
                                // Build one consistent local snapshot (including the separate Coach DataStore)
                                // before the first remote write. The lock prevents autosaves/imports from
                                // splitting the player profile and progression data across revisions.
                                val cloudPayloads = withContext(Dispatchers.IO) {
                                    BackupStorageCoordinator.withExclusive {
                                        // Read the latest durable profile snapshot under the same lock
                                        // used by autosaves and ZIP backup. The Compose parameter can
                                        // lag behind a queued local save and must not be the cloud source.
                                        val sourceProfiles = codec.decodeFromString<List<SavedPlayerProfile>>(
                                            prefs.getString("player_profiles_v1", "[]") ?: "[]"
                                        )
                                        require(sourceProfiles.size in 1..100) {
                                            "La sauvegarde cloud accepte de 1 à 100 profils."
                                        }
                                        require(sourceProfiles.all { it.id.matches(Regex("[A-Za-z0-9_-]{8,80}")) }) {
                                            "Un identifiant de profil est invalide. Aucun envoi cloud n'a été commencé."
                                        }
                                        require(sourceProfiles.map { it.id }.distinct().size == sourceProfiles.size) {
                                            "Des identifiants de profil sont en double. Aucun envoi cloud n'a été commencé."
                                        }
                                        require(sourceProfiles.all { it.name.trim().length in 1..32 }) {
                                            "Chaque nom de profil doit contenir de 1 à 32 caractères. Aucun envoi cloud n'a été commencé."
                                        }
                                        val ownershipStore = ProfileOwnershipStore(prefs)
                                        val profilesWithoutOwnership = sourceProfiles.filterNot {
                                            ownershipStore.canSync(it.id, batchIdentity.userId)
                                        }
                                        require(profilesWithoutOwnership.isEmpty()) {
                                            "Envoi bloqué : ${profilesWithoutOwnership.size} profil(s) local(aux) ne sont pas explicitement rattachés à ce compte. Aucun profil n'a été envoyé."
                                        }
                                        val validatedPayloads = sourceProfiles.map { profile ->
                                            val cloudSafe = profile.copy(
                                                analyses = profile.analyses.map { it.copy(imageUriString = "") }
                                            )
                                            require(CloudProfilePayloadValidator.validate(cloudSafe) == null) {
                                                CloudProfilePayloadValidator.validate(cloudSafe)
                                                    ?: "Le profil « ${profile.name} » contient des données hors limites."
                                            }
                                            val progression = kotlinx.coroutines.runBlocking(Dispatchers.IO) {
                                                ProgressionProfileMigration.loadForBackup(context, profile.id)
                                            }
                                            require(progression.profileId == cloudSafe.id) {
                                                "Les données du Coach ne correspondent pas au profil « ${profile.name} »."
                                            }
                                            require(CloudProfilePayloadValidator.validateProgression(progression) == null) {
                                                CloudProfilePayloadValidator.validateProgression(progression)
                                                    ?: "Les données du Coach du profil « ${profile.name} » dépassent les limites autorisées."
                                            }
                                            val stateJson = codec.encodeToString(
                                                CloudGameAccountProfilePayload(
                                                    playerProfile = cloudSafe,
                                                    progressionProfile = progression
                                                )
                                            )
                                            require(stateJson.toByteArray(Charsets.UTF_8).size <= 750_000) {
                                                "Le profil « ${profile.name} » dépasse la limite cloud de 750 Ko. Aucun envoi cloud n'a été commencé."
                                            }
                                            require(codec.parseToJsonElement(stateJson) is kotlinx.serialization.json.JsonObject) {
                                                "Le profil « ${profile.name} » a un format invalide. Aucun envoi cloud n'a été commencé."
                                            }
                                            Triple(cloudSafe.id, cloudSafe.name.trim(), stateJson)
                                        }
                                        // Cloud backup is read-only for local player data. Do not write the
                                        // Compose snapshot back to SharedPreferences here: it may have been
                                        // captured before a newer autosave/profile update. ZIP restore remains
                                        // the only operation that intentionally replaces the local snapshot.
                                        validatedPayloads
                                    }
                                }
                                totalProfileCount = cloudPayloads.size
                                val statusStore = CloudProfileSyncStatusStore(
                                    context.getSharedPreferences(
                                        CloudProfileSyncStatusStore.PREFERENCES_NAME,
                                        android.content.Context.MODE_PRIVATE
                                    )
                                )
                                cloudPayloads.forEach { (profileId, profileName, stateJson) ->
                                    batchIdentity.requireSameAccount(auth.currentSession()?.user_id.orEmpty())
                                    // Manual backup and WorkManager share the same last-acknowledged
                                    // revision contract. Never adopt a revision merely because it is
                                    // currently present in Supabase.
                                    val expectedRemoteUpdatedAt =
                                        statusStore.read(profileId, batchIdentity.userId)?.remoteRevision
                                    if (!statusStore.write(
                                        profileId, batchIdentity.userId,
                                        CloudProfileSyncStatusStore.State.SYNCING
                                    )) {
                                        throw java.io.IOException(
                                            "Impossible d'enregistrer le statut local de synchronisation."
                                        )
                                    }
                                    val syncClaimedAt = statusStore.read(
                                        profileId, batchIdentity.userId
                                    )?.updatedAtMs ?: throw java.io.IOException(
                                        "Impossible de confirmer le statut de synchronisation."
                                    )
                                    // Match the worker's final ownership guard. The payload was
                                    // prepared earlier, so a ZIP restore could have detached this
                                    // profile in the meantime. Serialize this check and the remote
                                    // write with the same lock used by archive import.
                                    val sync = withContext(Dispatchers.IO) {
                                        BackupStorageCoordinator.withExclusive {
                                            if (!ProfileOwnershipStore(prefs).canSync(
                                                    profileId, batchIdentity.userId
                                                )
                                            ) {
                                                null
                                            } else {
                                                kotlinx.coroutines.runBlocking {
                                                    auth.syncGameAccountProfile(
                                                        profileId = profileId,
                                                        profileName = profileName,
                                                        stateJson = stateJson,
                                                        expectedUserId = batchIdentity.userId,
                                                        expectedRemoteUpdatedAt = expectedRemoteUpdatedAt
                                                    )
                                                }
                                            }
                                        }
                                    } ?: throw java.io.IOException(
                                        "Envoi annulé : le profil n'est plus rattaché à ce compte. Relance une sauvegarde après vérification."
                                    )
                                    val syncError = sync.exceptionOrNull()
                                    if (syncError != null) {
                                        val nextState = if (com.landsofjail.assistant.data.isCloudSyncConflict(syncError)) {
                                            CloudProfileSyncStatusStore.State.CONFLICT
                                        } else if (com.landsofjail.assistant.data.isRetryableCloudSyncFailure(syncError)) {
                                            CloudProfileSyncStatusStore.State.QUEUED
                                        } else {
                                            CloudProfileSyncStatusStore.State.ERROR
                                        }
                                        statusStore.writeIfClaimUnchanged(
                                            profileId, batchIdentity.userId, syncClaimedAt, nextState,
                                            syncError.message.orEmpty().take(240)
                                        )
                                        throw syncError
                                    }
                                    val committedRevision = sync.getOrThrow()
                                    if (!statusStore.writeSyncedIfClaimUnchanged(
                                        profileId, batchIdentity.userId,
                                        claimedAtMs = syncClaimedAt,
                                        remoteRevision = committedRevision
                                    )) {
                                        throw java.io.IOException(
                                            "Profil envoyé, mais impossible d'enregistrer sa révision cloud locale. Ne relance pas aveuglément l'envoi."
                                        )
                                    }
                                    uploadedCount += 1
                                }
                                allProfilesUploaded = true
                                auth.fetchGameAccountProfiles(expectedUserId = batchIdentity.userId).getOrThrow()
                            }.onFailure { failure ->
                                // runCatching also captures coroutine cancellation; never turn a
                                // cancelled upload into an ordinary recoverable UI error.
                                if (failure is CancellationException) throw failure
                            }
                            result.onSuccess {
                                cloudProfiles = it
                                message = say("Sauvegarde cloud terminée : $uploadedCount profil(s).", "Cloud backup complete: $uploadedCount profile(s).", "Cloud-Backup abgeschlossen: $uploadedCount Profil(e).", "Bulut yedeği tamamlandı: $uploadedCount profil.", "Облачная копия готова: профилей — $uploadedCount.", "云备份完成：$uploadedCount 个档案。", "Backup cloud completato: $uploadedCount profili.")
                                isError = false
                            }.onFailure {
                                message = if (allProfilesUploaded) {
                                    say(
                                        "Tous les profils ont été envoyés ($uploadedCount). La liste cloud n’a pas pu être actualisée ; actualise-la pour vérifier les sauvegardes.",
                                        "All profiles were uploaded ($uploadedCount), but the cloud list could not be refreshed. Refresh it to verify the backups.",
                                        "Alle Profile wurden hochgeladen ($uploadedCount), aber die Cloud-Liste konnte nicht aktualisiert werden. Aktualisiere sie, um die Sicherungen zu prüfen.",
                                        "Tüm profiller yüklendi ($uploadedCount), ancak bulut listesi yenilenemedi. Yedekleri doğrulamak için listeyi yenile.",
                                        "Все профили загружены ($uploadedCount), но облачный список не удалось обновить. Обнови его, чтобы проверить копии.",
                                        "所有档案均已上传（$uploadedCount），但无法刷新云端列表。请刷新列表以确认备份。",
                                        "Tutti i profili sono stati caricati ($uploadedCount), ma non è stato possibile aggiornare l’elenco cloud. Aggiornalo per verificare i backup."
                                    )
                                } else if (uploadedCount > 0) {
                                    say(
                                        "Envoi interrompu : $uploadedCount profil(s) sur $totalProfileCount déjà synchronisé(s). Actualise la liste cloud puis relance l’envoi ; les mêmes identifiants seront mis à jour sans créer de doublons.",
                                        "Upload interrupted: $uploadedCount of $totalProfileCount profile(s) already synced. Refresh the cloud list, then retry; the same IDs will be updated without creating duplicates.",
                                        "Upload unterbrochen: $uploadedCount von $totalProfileCount Profilen synchronisiert. Cloud-Liste aktualisieren und erneut senden; dieselben IDs werden aktualisiert, nicht dupliziert.",
                                        "Yükleme kesildi: $totalProfileCount profilden $uploadedCount tanesi eşitlendi. Bulut listesini yenileyip tekrar dene; aynı kimlikler güncellenir, çoğaltılmaz.",
                                        "Отправка прервана: синхронизировано $uploadedCount из $totalProfileCount. Обнови облачный список и повтори отправку: те же идентификаторы будут обновлены без дубликатов.",
                                        "上传中断：$totalProfileCount 个档案中已有 $uploadedCount 个同步。刷新云端列表后重试；相同 ID 会更新，不会重复创建。",
                                        "Invio interrotto: $uploadedCount profili su $totalProfileCount già sincronizzati. Aggiorna l’elenco cloud e riprova; gli stessi ID verranno aggiornati senza duplicati."
                                    )
                                } else {
                                    it.message ?: say("Échec de la sauvegarde cloud.", "Cloud backup failed.", "Cloud-Backup fehlgeschlagen.", "Bulut yedeklemesi başarısız.", "Ошибка облачного копирования.", "云备份失败。", "Backup cloud non riuscito.")
                                }
                                isError = true
                            }
                            busy = false
                        }
                    }
                ) {
                    Text(say("Envoyer les profils", "Upload profiles", "Profile hochladen", "Profilleri yükle", "Загрузить профили", "上传档案", "Carica profili"))
                }
                OutlinedButton(
                    enabled = !busy,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        scope.launch {
                            busy = true
                            message = null
                            val expectedUserId = auth.currentSession()?.user_id.orEmpty()
                            val refreshResult = runCatching {
                                require(expectedUserId.isNotBlank()) {
                                    "Connecte-toi avant de consulter les sauvegardes cloud."
                                }
                                auth.fetchGameAccountProfiles(expectedUserId = expectedUserId).getOrThrow()
                            }.onFailure { failure ->
                                if (failure is CancellationException ||
                                    failure is VirtualMachineError ||
                                    failure is ThreadDeath ||
                                    failure is LinkageError
                                ) throw failure
                            }
                            refreshResult
                                .onSuccess {
                                    cloudProfiles = it
                                    val currentAccount = auth.currentSession()?.user_id
                                        ?.takeIf { id -> com.landsofjail.assistant.data.isValidSupabaseUserId(id) }
                                    localSyncStatuses = if (currentAccount == null) emptyMap() else {
                                        val store = CloudProfileSyncStatusStore(
                                            context.getSharedPreferences(CloudProfileSyncStatusStore.PREFERENCES_NAME, android.content.Context.MODE_PRIVATE)
                                        )
                                        localProfiles.mapNotNull { profile ->
                                            store.read(profile.id, currentAccount)?.let { profile.id to it }
                                        }.toMap()
                                    }
                                    message = say("${it.size} profil(s) trouvé(s) dans le cloud.", "${it.size} cloud profile(s) found.", "${it.size} Cloud-Profile gefunden.", "Bulutta ${it.size} profil bulundu.", "В облаке найдено профилей: ${it.size}.", "云端找到 ${it.size} 个档案。", "Trovati ${it.size} profili cloud.")
                                    isError = false
                                }
                                .onFailure {
                                    message = it.message ?: say("Lecture cloud impossible.", "Could not read cloud profiles.", "Cloud-Profile konnten nicht gelesen werden.", "Bulut profilleri okunamadı.", "Не удалось прочитать облачные профили.", "无法读取云端档案。", "Impossibile leggere i profili cloud.")
                                    isError = true
                                }
                            busy = false
                        }
                    }
                ) {
                    Text(say("Actualiser", "Refresh", "Aktualisieren", "Yenile", "Обновить", "刷新", "Aggiorna"))
                }
            }
            if (signedInUserId != null && localProfiles.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        say("État de synchronisation automatique", "Automatic sync status", "Status der automatischen Synchronisierung", "Otomatik eşitleme durumu", "Состояние автосинхронизации", "自动同步状态", "Stato sincronizzazione automatica"),
                        style = MaterialTheme.typography.labelLarge
                    )
                    localProfiles.forEach { profile ->
                        val status = localSyncStatuses[profile.id]
                        val label = when (status?.state) {
                            CloudProfileSyncStatusStore.State.QUEUED -> say("En attente", "Queued", "Warteschlange", "Sırada", "В очереди", "排队中", "In coda")
                            CloudProfileSyncStatusStore.State.SYNCING -> say("Synchronisation…", "Syncing…", "Synchronisierung…", "Eşitleniyor…", "Синхронизация…", "同步中…", "Sincronizzazione…")
                            CloudProfileSyncStatusStore.State.SYNCED -> say("Synchronisé", "Synced", "Synchronisiert", "Eşitlendi", "Синхронизирован", "已同步", "Sincronizzato")
                            CloudProfileSyncStatusStore.State.CONFLICT -> say("Conflit à résoudre", "Conflict to resolve", "Konflikt zu lösen", "Çözülmesi gereken çakışma", "Требуется решить конфликт", "存在待解决冲突", "Conflitto da risolvere")
                            CloudProfileSyncStatusStore.State.ERROR -> say("Erreur", "Error", "Fehler", "Hata", "Ошибка", "错误", "Errore")
                            null -> say("En attente du premier envoi", "Waiting for first upload", "Wartet auf ersten Upload", "İlk yükleme bekleniyor", "Ожидание первой отправки", "等待首次上传", "In attesa del primo invio")
                        }
                        Text("${profile.name} — $label", style = MaterialTheme.typography.bodySmall, color = Color(0xFFB8C3D1))
                    }
                }
            }
            Text(
                say(
                    "Transfert complet du téléphone vers la tablette : profils, progression, routines et images dans une archive ZIP privée.",
                    "Full phone-to-tablet transfer: profiles, progression, routines and images in a private ZIP archive.",
                    "Vollständiger Transfer: Profile, Fortschritt, Routinen und Bilder in einem privaten ZIP-Archiv.",
                    "Tam aktarım: profiller, ilerleme, rutinler ve görseller özel bir ZIP arşivinde.",
                    "Полный перенос: профили, прогресс, процедуры и изображения в приватном ZIP-архиве.",
                    "完整迁移：档案、进度、例程和图片保存在私有 ZIP 备份中。",
                    "Trasferimento completo: profili, progressi, routine e immagini in un archivio ZIP privato."
                ),
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFFB8C3D1)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    enabled = !busy,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        scope.launch {
                            busy = true
                            message = null
                            var staged: File? = null
                            var archiveHistoryVerified = true
                            val result = runCatching {
                                val uploaded = auth.resumePendingPlayerProfileArchiveUpload().getOrThrow()
                                    ?: run {
                                        val prepared = withContext(Dispatchers.IO) {
                                            // No TUS checkpoint was found above, so any older
                                            // cloud ZIP in noBackupFilesDir is an abandoned
                                            // pre-checkpoint artifact, not a resumable source.
                                            PlayerProfileBackupArchive.cleanupAbandonedCloudBackupArchives(context)
                                            PlayerProfileBackupArchive.exportToCacheFile(context)
                                        }
                                        staged = prepared.first
                                        auth.uploadPlayerProfileArchive(prepared.first).getOrThrow()
                                    }
                                // A completed upload remains a success even if listing the
                                // archive history has a temporary network outage.
                                auth.fetchPlayerProfileArchives()
                                    .onSuccess { archives ->
                                        // A successful list request is not sufficient: confirm
                                        // that this exact immutable object and digest are visible.
                                        archiveHistoryVerified = isCloudArchiveHistoryVerified(uploaded, archives)
                                    }
                                    .getOrElse { failure ->
                                        if (failure is CancellationException) throw failure
                                        archiveHistoryVerified = false
                                        listOf(uploaded)
                                    }
                            }.onFailure { failure ->
                                // Preserve structured cancellation across the outer runCatching.
                                if (failure is CancellationException) throw failure
                            }
                            result.onSuccess { archives ->
                                staged?.delete()
                                cloudArchives = archives
                                message = if (archiveHistoryVerified) {
                                    say(
                                        "Sauvegarde ZIP envoyée et retrouvée dans l'historique cloud. Le téléphone conserve toutes ses données.",
                                        "ZIP backup uploaded and found in cloud history. The phone keeps all its data.",
                                        "ZIP-Backup hochgeladen und im Cloud-Verlauf gefunden. Alle Daten bleiben auf dem Telefon.",
                                        "ZIP yedeği yüklendi ve bulut geçmişinde bulundu. Telefondaki veriler korunur.",
                                        "ZIP-копия загружена и найдена в истории облака. Данные на телефоне сохранены.",
                                        "ZIP 备份已上传并在云端历史记录中找到。手机上的数据保持不变。",
                                        "Backup ZIP caricato e trovato nella cronologia cloud. I dati sul telefono restano intatti."
                                    )
                                } else {
                                    say(
                                        "Envoi ZIP terminé, mais l'historique cloud n'a pas pu être actualisé. La présence de l'archive n'a pas été revérifiée ; réessaie l'actualisation avant le transfert tablette. Le téléphone reste intact.",
                                        "ZIP upload completed, but cloud history could not be refreshed. Archive presence was not rechecked; refresh again before transferring to the tablet. The phone remains intact.",
                                        "ZIP-Upload abgeschlossen, aber der Cloud-Verlauf konnte nicht aktualisiert werden. Das Archiv wurde nicht erneut geprüft; vor dem Tablet-Transfer erneut aktualisieren. Das Telefon bleibt unverändert.",
                                        "ZIP yüklemesi tamamlandı ancak bulut geçmişi yenilenemedi. Arşiv yeniden doğrulanmadı; tablete aktarmadan önce tekrar yenile. Telefon korunur.",
                                        "Загрузка ZIP завершена, но историю облака обновить не удалось. Наличие архива повторно не проверено; перед переносом на планшет обнови список. Телефон не затронут.",
                                        "ZIP 上传已完成，但无法刷新云端历史记录。尚未重新核实存档是否存在；转移到平板前请再次刷新。手机数据保持不变。",
                                        "Caricamento ZIP completato, ma non è stato possibile aggiornare la cronologia cloud. La presenza dell'archivio non è stata ricontrollata; aggiorna prima del trasferimento al tablet. Il telefono resta intatto."
                                    )
                                }
                                isError = false
                            }.onFailure { failure ->
                                // Keep the durable source ZIP when TUS has recorded a pending
                                // upload; the next tap resumes from the server-confirmed offset.
                                message = failure.message ?: say(
                                    "Échec du transfert ZIP. Les données locales n'ont pas été supprimées.",
                                    "ZIP transfer failed. Local data was not deleted.",
                                    "ZIP-Transfer fehlgeschlagen. Lokale Daten wurden nicht gelöscht.",
                                    "ZIP aktarımı başarısız. Yerel veriler silinmedi.",
                                    "Перенос ZIP не удался. Локальные данные не удалены.",
                                    "ZIP 传输失败。本地数据未删除。",
                                    "Trasferimento ZIP non riuscito. I dati locali non sono stati eliminati."
                                )
                                isError = true
                            }
                            busy = false
                        }
                    }
                ) {
                    Text(say("Envoyer ZIP complet", "Upload full ZIP", "Vollständiges ZIP senden", "Tam ZIP yükle", "Загрузить полный ZIP", "上传完整 ZIP", "Carica ZIP completo"))
                }
                OutlinedButton(
                    enabled = !busy,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        scope.launch {
                            busy = true
                            val result = auth.fetchPlayerProfileArchives()
                            result.onSuccess {
                                cloudArchives = it
                                message = say(
                                    "${it.size} sauvegarde(s) ZIP trouvée(s).",
                                    "${it.size} ZIP backup(s) found.",
                                    "${it.size} ZIP-Sicherung(en) gefunden.",
                                    "${it.size} ZIP yedeği bulundu.",
                                    "Найдено ZIP-копий: ${it.size}.",
                                    "找到 ${it.size} 个 ZIP 备份。",
                                    "Trovati ${it.size} backup ZIP."
                                )
                                isError = false
                            }.onFailure {
                                message = it.message ?: say("Lecture des ZIP impossible.", "Could not list ZIP backups.", "ZIP-Backups konnten nicht gelesen werden.", "ZIP yedekleri okunamadı.", "Не удалось получить список ZIP.", "无法读取 ZIP 备份列表。", "Impossibile leggere i backup ZIP.")
                                isError = true
                            }
                            busy = false
                        }
                    }
                ) {
                    Text(say("Lister les ZIP", "List ZIPs", "ZIPs anzeigen", "ZIP'leri listele", "Список ZIP", "列出 ZIP", "Elenca ZIP"))
                }
            }
            cloudArchives.forEach { archive ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF202B3A)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(archive.path.substringAfterLast('/'), style = MaterialTheme.typography.labelMedium)
                            Text(
                                "${archive.createdAt} • ${archive.sizeBytes / (1024L * 1024L)} Mio",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFB8C3D1)
                            )
                        }
                        TextButton(enabled = !busy, onClick = { selectedArchive = archive }) {
                            Text(say("Restaurer ZIP", "Restore ZIP", "ZIP wiederherstellen", "ZIP'yi geri yükle", "Восстановить ZIP", "恢复 ZIP", "Ripristina ZIP"))
                        }
                    }
                }
            }
            if (busy) Text(say("Synchronisation en cours…", "Sync in progress…", "Synchronisierung läuft…", "Senkronizasyon sürüyor…", "Идёт синхронизация…", "正在同步…", "Sincronizzazione in corso…"), color = Color(0xFF93C5FD))
            message?.let { Text(it, color = if (isError) Color(0xFFFCA5A5) else Color(0xFF86EFAC), style = MaterialTheme.typography.bodySmall) }
            if (cloudProfiles.isNotEmpty()) {
                val restorePlan = runCatching {
                    planCloudProfileRestore(
                        cloudRows = cloudProfiles,
                        localProfiles = localProfiles,
                        expectedUserId = auth.currentSession()?.user_id.orEmpty(),
                        json = codec
                    )
                }.getOrNull()
                OutlinedButton(
                    enabled = !busy && (restorePlan?.profilesToAdd?.isNotEmpty() == true),
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { confirmMissingProfiles = true }
                ) {
                    Text(
                        say(
                            "Récupérer les profils manquants (${restorePlan?.profilesToAdd?.size ?: 0})",
                            "Restore missing profiles (${restorePlan?.profilesToAdd?.size ?: 0})",
                            "Fehlende Profile wiederherstellen (${restorePlan?.profilesToAdd?.size ?: 0})",
                            "Eksik profilleri geri yükle (${restorePlan?.profilesToAdd?.size ?: 0})",
                            "Восстановить отсутствующие профили (${restorePlan?.profilesToAdd?.size ?: 0})",
                            "恢复缺失档案（${restorePlan?.profilesToAdd?.size ?: 0}）",
                            "Ripristina profili mancanti (${restorePlan?.profilesToAdd?.size ?: 0})"
                        )
                    )
                }
                if (restorePlan != null && restorePlan.skippedCount > 0) {
                    Text(
                        say(
                            "${restorePlan.skippedCount} profil(s) ignoré(s) : déjà présent(s) ou invalide(s).",
                            "${restorePlan.skippedCount} profile(s) skipped: already present or invalid.",
                            "${restorePlan.skippedCount} Profil(e) übersprungen: bereits vorhanden oder ungültig.",
                            "${restorePlan.skippedCount} profil atlandı: zaten mevcut veya geçersiz.",
                            "Пропущено профилей: ${restorePlan.skippedCount} (уже есть или данные недействительны).",
                            "已跳过 ${restorePlan.skippedCount} 个档案：已存在或无效。",
                            "${restorePlan.skippedCount} profili ignorati: già presenti o non validi."
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFB8C3D1)
                    )
                }
            }
            cloudProfiles.forEach { cloud ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF202B3A)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(cloud.profileName, style = MaterialTheme.typography.titleSmall)
                            Text(cloud.updatedAt, style = MaterialTheme.typography.labelSmall, color = Color(0xFFB8C3D1))
                        }
                        TextButton(enabled = !busy, onClick = { selected = cloud }) {
                            Text(say("Restaurer", "Restore", "Wiederherstellen", "Geri yükle", "Восстановить", "恢复", "Ripristina"))
                        }
                    }
                }
            }
        }
    }

    selectedArchive?.let { archive ->
        AlertDialog(
            onDismissRequest = { if (!busy) selectedArchive = null },
            title = { Text(say("Restaurer cette sauvegarde complète ?", "Restore this full backup?", "Dieses vollständige Backup wiederherstellen?", "Bu tam yedek geri yüklensin mi?", "Восстановить эту полную копию?", "恢复此完整备份？", "Ripristinare questo backup completo?")) },
            text = {
                Text(
                    say(
                        "Cette opération remplacera les profils, routines et données de progression présents sur cette tablette par ceux de l'archive. Les données du téléphone ne seront pas touchées. La restauration ne démarre qu'après confirmation.",
                        "This replaces the profiles, routines and progression data on this tablet with the archive. The phone's data is not touched. Restore starts only after confirmation.",
                        "Dieses Archiv ersetzt Profile, Routinen und Fortschrittsdaten auf diesem Tablet. Die Telefondaten bleiben unberührt. Die Wiederherstellung beginnt erst nach Bestätigung.",
                        "Bu işlem tabletteki profilleri, rutinleri ve ilerleme verilerini arşivdekilerle değiştirir. Telefon verileri etkilenmez. Geri yükleme yalnızca onaydan sonra başlar.",
                        "Архив заменит профили, процедуры и прогресс на планшете. Данные телефона не затрагиваются. Восстановление начнётся только после подтверждения.",
                        "此操作将用备份替换平板上的档案、例程和进度数据。手机数据不会被修改。只有确认后才开始恢复。",
                        "Questa operazione sostituirà profili, routine e progressi sul tablet con quelli dell'archivio. I dati del telefono non verranno toccati. Il ripristino parte solo dopo conferma."
                    )
                )
            },
            confirmButton = {
                Button(
                    enabled = !busy,
                    onClick = {
                        scope.launch {
                            busy = true
                            message = null
                            var destination: File? = null
                            var restoreAccepted = false
                            try {
                                val tempFile = File.createTempFile("loj-cloud-restore-", ".zip", context.cacheDir)
                                destination = tempFile
                                val result = auth.downloadPlayerProfileArchive(archive, tempFile)
                                result.onSuccess { verifiedFile ->
                                    val restoreStarted = onRestoreArchive(verifiedFile)
                                    if (restoreStarted) {
                                        restoreAccepted = true
                                        selectedArchive = null
                                        message = say(
                                            "Archive téléchargée et SHA-256 vérifié. Restauration locale lancée.",
                                            "Archive downloaded and SHA-256 verified. Local restore started.",
                                            "Archiv heruntergeladen und SHA-256 geprüft. Lokale Wiederherstellung gestartet.",
                                            "Arşiv indirildi ve SHA-256 doğrulandı. Yerel geri yükleme başlatıldı.",
                                            "Архив загружен, SHA-256 проверен. Локальное восстановление запущено.",
                                            "备份已下载并通过 SHA-256 验证。已启动本地恢复。",
                                            "Archivio scaricato e SHA-256 verificato. Ripristino locale avviato."
                                        )
                                        isError = false
                                    } else {
                                        message = say(
                                            "Restauration refusée : termine les opérations en cours sur cette tablette puis réessaie.",
                                            "Restore rejected: finish ongoing operations on this tablet and try again.",
                                            "Wiederherstellung abgelehnt: Beende laufende Vorgänge auf diesem Tablet und versuche es erneut.",
                                            "Geri yükleme reddedildi: tabletteki işlemleri bitirip yeniden dene.",
                                            "Восстановление отклонено: заверши текущие операции на планшете и повтори попытку.",
                                            "恢复已拒绝：请先完成平板上的操作，然后重试。",
                                            "Ripristino rifiutato: termina le operazioni in corso sul tablet e riprova."
                                        )
                                        isError = true
                                    }
                                }.onFailure { failure ->
                                    if (failure is CancellationException ||
                                        failure is VirtualMachineError ||
                                        failure is ThreadDeath ||
                                        failure is LinkageError
                                    ) throw failure
                                    message = failure.message ?: say(
                                        "Téléchargement de la sauvegarde impossible.",
                                        "Backup download failed.",
                                        "Backup-Download fehlgeschlagen.",
                                        "Yedek indirilemedi.",
                                        "Не удалось скачать резервную копию.",
                                        "备份下载失败。",
                                        "Download del backup non riuscito."
                                    )
                                    isError = true
                                }
                            } catch (failure: Throwable) {
                                if (failure is CancellationException ||
                                    failure is VirtualMachineError ||
                                    failure is ThreadDeath ||
                                    failure is LinkageError
                                ) throw failure
                                message = failure.message ?: say(
                                    "Restauration ZIP impossible. Le fichier temporaire a été nettoyé.",
                                    "ZIP restore failed. The temporary file was cleaned up.",
                                    "ZIP-Wiederherstellung fehlgeschlagen. Die temporäre Datei wurde bereinigt.",
                                    "ZIP geri yüklemesi başarısız. Geçici dosya temizlendi.",
                                    "Восстановление ZIP не удалось. Временный файл удалён.",
                                    "ZIP 恢复失败。临时文件已清理。",
                                    "Ripristino ZIP non riuscito. Il file temporaneo è stato eliminato."
                                )
                                isError = true
                            } finally {
                                if (!restoreAccepted) destination?.delete()
                                busy = false
                            }
                        }
                    }
                ) { Text(say("Confirmer la restauration", "Confirm restore", "Wiederherstellung bestätigen", "Geri yüklemeyi onayla", "Подтвердить восстановление", "确认恢复", "Conferma ripristino")) }
            },
            dismissButton = {
                TextButton(enabled = !busy, onClick = { selectedArchive = null }) {
                    Text(say("Annuler", "Cancel", "Abbrechen", "İptal", "Отмена", "取消", "Annulla"))
                }
            }
        )
    }

    if (confirmMissingProfiles) {
        val expectedUserId = auth.currentSession()?.user_id.orEmpty()
        val preview = runCatching {
            planCloudProfileRestore(cloudProfiles, localProfiles, expectedUserId, codec)
        }.getOrNull()
        AlertDialog(
            onDismissRequest = { if (!busy) confirmMissingProfiles = false },
            title = { Text(say("Récupérer les profils manquants ?", "Restore missing profiles?", "Fehlende Profile wiederherstellen?", "Eksik profiller geri yüklensin mi?", "Восстановить отсутствующие профили?", "恢复缺失档案？", "Ripristinare i profili mancanti?")) },
            text = {
                Text(
                    say(
                        "Cette opération ajoutera ${preview?.profilesToAdd?.size ?: 0} profil(s) cloud au stockage local, avec leur progression Coach. Les profils déjà présents ne seront ni remplacés ni fusionnés. Les captures cloud ne rétablissent pas les images locales.",
                        "This adds ${preview?.profilesToAdd?.size ?: 0} cloud profile(s) locally, including Coach progression. Existing profiles are not replaced or merged. Cloud restore does not recreate local screenshot images.",
                        "Dies fügt ${preview?.profilesToAdd?.size ?: 0} Cloud-Profil(e) einschließlich Coach-Fortschritt hinzu. Vorhandene Profile werden weder ersetzt noch zusammengeführt. Lokale Screenshot-Bilder werden nicht wiederhergestellt.",
                        "Bu işlem Koç ilerlemesiyle birlikte ${preview?.profilesToAdd?.size ?: 0} bulut profilini yerel depolamaya ekler. Mevcut profiller değiştirilmez veya birleştirilmez. Ekran görüntüsü dosyaları geri gelmez.",
                        "Будет добавлено профилей: ${preview?.profilesToAdd?.size ?: 0}, включая прогресс Coach. Существующие профили не заменяются и не объединяются. Локальные изображения снимков не восстанавливаются.",
                        "此操作将在本地添加 ${preview?.profilesToAdd?.size ?: 0} 个云端档案及 Coach 进度。现有档案不会被替换或合并。截图本地图片不会恢复。",
                        "Questa operazione aggiunge ${preview?.profilesToAdd?.size ?: 0} profili cloud, inclusi i progressi Coach. I profili esistenti non vengono sostituiti né uniti. Le immagini locali degli screenshot non vengono ripristinate."
                    )
                )
            },
            confirmButton = {
                Button(
                    enabled = !busy && preview?.profilesToAdd?.isNotEmpty() == true,
                    onClick = {
                        confirmMissingProfiles = false
                        onRestoreMissingProfiles(cloudProfiles)
                    }
                ) { Text(say("Confirmer l'ajout", "Confirm add", "Hinzufügen bestätigen", "Eklemeyi onayla", "Подтвердить добавление", "确认添加", "Conferma aggiunta")) }
            },
            dismissButton = {
                TextButton(onClick = { confirmMissingProfiles = false }) {
                    Text(say("Annuler", "Cancel", "Abbrechen", "İptal", "Отмена", "取消", "Annulla"))
                }
            }
        )
    }

    selected?.let { cloud ->
        AlertDialog(
            onDismissRequest = { if (!busy) selected = null },
            title = { Text(say("Restaurer ce profil ?", "Restore this profile?", "Dieses Profil wiederherstellen?", "Bu profil geri yüklensin mi?", "Восстановить этот профиль?", "恢复此档案？", "Ripristinare questo profilo?")) },
            text = {
                Text(
                    say(
                        "« ${cloud.profileName} » sera ajouté ou remplacera uniquement le profil local portant le même identifiant. Les autres profils seront conservés. Les images des captures ne sont pas incluses.",
                        "“${cloud.profileName}” will be added or replace only the local profile with the same ID. Other profiles are kept. Screenshot images are not included.",
                        "„${cloud.profileName}“ wird hinzugefügt oder ersetzt nur das lokale Profil mit derselben ID. Andere Profile bleiben erhalten. Screenshot-Bilder fehlen.",
                        "“${cloud.profileName}” eklenir veya yalnızca aynı kimlikli yerel profilin yerini alır. Diğer profiller korunur. Ekran görüntüleri dahil değildir.",
                        "Профиль «${cloud.profileName}» будет добавлен или заменит только локальный профиль с тем же ID. Остальные сохранятся. Изображения не включены.",
                        "“${cloud.profileName}” 将新增，或仅替换相同 ID 的本地档案。其他档案保留。不包含截图图片。",
                        "“${cloud.profileName}” verrà aggiunto o sostituirà solo il profilo locale con lo stesso ID. Gli altri restano. Le immagini non sono incluse."
                    )
                )
            },
            confirmButton = {
                Button(
                    enabled = !busy,
                    onClick = {
                        val raw = cloud.stateJson
                        val decoded = runCatching {
                            require(raw.toByteArray(Charsets.UTF_8).size <= 750_000) {
                                "Le données cloud dépassent la limite autorisée."
                            }
                            require(cloud.profileId.matches(Regex("[A-Za-z0-9_-]{8,80}"))) {
                                "Identifiant cloud invalide."
                            }
                            require(cloud.profileName.trim().length in 1..32) {
                                "Nom de profil cloud invalide."
                            }
                            decodeCloudGameAccountProfilePayload(
                                raw = raw,
                                json = codec,
                                expectedProfileId = cloud.profileId,
                                expectedProfileName = cloud.profileName
                            )
                        }
                        decoded.onSuccess { payload ->
                            val profile = payload.playerProfile
                            val progression = payload.progressionProfile
                            val payloadProblem = CloudProfilePayloadValidator.validate(profile)
                                ?: progression?.let(CloudProfilePayloadValidator::validateProgression)
                            if (cloud.updatedAt.isBlank() || cloud.updatedAt.length > 80 ||
                                profile.id != cloud.profileId ||
                                profile.name.trim() != cloud.profileName.trim() ||
                                profile.id.isBlank() || payloadProblem != null ||
                                (progression != null && progression.profileId != profile.id)
                            ) {
                                message = payloadProblem ?: say("Les identifiants du profil cloud ne correspondent pas. Restauration refusée.", "Cloud profile identity mismatch. Restore rejected.", "Cloud-Profilidentität stimmt nicht überein. Wiederherstellung abgelehnt.", "Bulut profil kimliği eşleşmiyor. Geri yükleme reddedildi.", "Идентификаторы облачного профиля не совпадают. Восстановление отклонено.", "云端档案身份不匹配，已拒绝恢复。", "Identità del profilo cloud non corrispondente. Ripristino rifiutato.")
                                isError = true
                            } else {
                                onRestoreProfile(
                                    profile.copy(analyses = profile.analyses.map { it.copy(imageUriString = "") }),
                                    cloud.ownerUserId,
                                    progression,
                                    cloud.updatedAt
                                )
                                selected = null
                            }
                        }.onFailure {
                            message = it.message ?: say("Données du profil illisibles.", "Profile data is unreadable.", "Profildaten sind nicht lesbar.", "Profil verileri okunamıyor.", "Данные профиля не читаются.", "档案数据无法读取。", "Dati del profilo non leggibili.")
                            isError = true
                        }
                    }
                ) { Text(say("Confirmer", "Confirm", "Bestätigen", "Onayla", "Подтвердить", "确认", "Conferma")) }
            },
            dismissButton = {
                TextButton(onClick = { selected = null }) { Text(say("Annuler", "Cancel", "Abbrechen", "İptal", "Отмена", "取消", "Annulla")) }
            }
        )
    }
}

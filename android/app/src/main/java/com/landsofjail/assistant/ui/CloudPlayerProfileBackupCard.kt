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
import com.landsofjail.assistant.data.CloudProfileBatchIdentity
import com.landsofjail.assistant.data.CloudProfilePayloadValidator
import com.landsofjail.assistant.data.CloudGameAccountProfilePayload
import com.landsofjail.assistant.data.ProgressionProfileMigration
import com.landsofjail.assistant.data.decodeCloudGameAccountProfilePayload
import com.landsofjail.assistant.data.ProfileOwnershipStore
import com.landsofjail.assistant.data.SupabaseAuthRepository
import com.landsofjail.assistant.model.AppLanguage
import com.landsofjail.assistant.model.SavedPlayerProfile
import com.landsofjail.assistant.model.ProgressionPlayerProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Composable
internal fun CloudPlayerProfileBackupCard(
    language: AppLanguage,
    localProfiles: List<SavedPlayerProfile>,
    onRestoreProfile: (SavedPlayerProfile, String, ProgressionPlayerProfile?) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val auth = remember(context) { SupabaseAuthRepository(context) }
    val prefs = remember(context) {
        context.getSharedPreferences("loj_assistant", android.content.Context.MODE_PRIVATE)
    }
    val codec = remember { Json { ignoreUnknownKeys = true; encodeDefaults = true } }
    var cloudProfiles by remember { mutableStateOf<List<SupabaseAuthRepository.GameAccountProfileCloud>>(emptyList()) }
    var selected by remember { mutableStateOf<SupabaseAuthRepository.GameAccountProfileCloud?>(null) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }

    fun say(fr: String, en: String, de: String, tr: String, ru: String, zh: String, it: String): String =
        when (language) {
            AppLanguage.FR -> fr
            AppLanguage.EN -> en
            AppLanguage.DE -> de
            AppLanguage.TR -> tr
            AppLanguage.RU -> ru
            AppLanguage.ZH -> zh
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
                    "Important : les images des captures et les routines partagées ne sont pas envoyées par cette sauvegarde cloud. Utilise Exporter la sauvegarde ZIP pour transférer aussi ces données.",
                    "Important: screenshot images and shared routines are not uploaded by this cloud backup. Use ZIP export to transfer those too.",
                    "Wichtig: Screenshot-Bilder und gemeinsame Routinen werden nicht hochgeladen. Für diese Daten den ZIP-Export verwenden.",
                    "Önemli: ekran görüntüleri ve ortak rutinler buluta yüklenmez. Bunlar için ZIP yedeğini kullan.",
                    "Важно: изображения снимков и общие процедуры не загружаются. Для их переноса используй ZIP-экспорт.",
                    "注意：截图图片和共享例程不会上传。要传输这些数据，请使用 ZIP 备份。",
                    "Importante: le immagini degli screenshot e le routine condivise non vengono caricate. Usa l'esportazione ZIP."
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
                            val result = runCatching {
                                val batchIdentity = CloudProfileBatchIdentity(
                                    auth.currentSession()?.user_id.orEmpty()
                                )
                                require(batchIdentity.userId.isNotBlank()) {
                                    "Connecte-toi avant de sauvegarder les profils dans le cloud."
                                }
                                val ownershipStore = ProfileOwnershipStore(prefs)
                                val profilesWithoutOwnership = localProfiles.filterNot {
                                    ownershipStore.canSync(it.id, batchIdentity.userId)
                                }
                                require(profilesWithoutOwnership.isEmpty()) {
                                    "Envoi bloqué : ${profilesWithoutOwnership.size} profil(s) local(aux) ne sont pas explicitement rattachés à ce compte. Aucun profil n'a été envoyé. L'adoption sécurisée sera ajoutée séparément."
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
                                cloudPayloads.forEach { (profileId, profileName, stateJson) ->
                                    auth.syncGameAccountProfile(
                                        profileId = profileId,
                                        profileName = profileName,
                                        stateJson = stateJson,
                                        expectedUserId = batchIdentity.userId
                                    ).getOrThrow()
                                    uploadedCount += 1
                                }
                                auth.fetchGameAccountProfiles(expectedUserId = batchIdentity.userId).getOrThrow()
                            }
                            result.onSuccess {
                                cloudProfiles = it
                                message = say("Sauvegarde cloud terminée : $uploadedCount profil(s).", "Cloud backup complete: $uploadedCount profile(s).", "Cloud-Backup abgeschlossen: $uploadedCount Profil(e).", "Bulut yedeği tamamlandı: $uploadedCount profil.", "Облачная копия готова: профилей — $uploadedCount.", "云备份完成：$uploadedCount 个档案。", "Backup cloud completato: $uploadedCount profili.")
                                isError = false
                            }.onFailure {
                                message = if (uploadedCount > 0) {
                                    say(
                                        "Envoi interrompu : $uploadedCount profil(s) sur ${localProfiles.size} déjà synchronisé(s). Actualise la liste cloud puis relance l’envoi ; les mêmes identifiants seront mis à jour sans créer de doublons.",
                                        "Upload interrupted: $uploadedCount of ${localProfiles.size} profile(s) already synced. Refresh the cloud list, then retry; the same IDs will be updated without creating duplicates.",
                                        "Upload unterbrochen: $uploadedCount von ${localProfiles.size} Profilen synchronisiert. Cloud-Liste aktualisieren und erneut senden; dieselben IDs werden aktualisiert, nicht dupliziert.",
                                        "Yükleme kesildi: ${localProfiles.size} profilden $uploadedCount tanesi eşitlendi. Bulut listesini yenileyip tekrar dene; aynı kimlikler güncellenir, çoğaltılmaz.",
                                        "Отправка прервана: синхронизировано $uploadedCount из ${localProfiles.size}. Обнови облачный список и повтори отправку: те же идентификаторы будут обновлены без дубликатов.",
                                        "上传中断：${localProfiles.size} 个档案中已有 $uploadedCount 个同步。刷新云端列表后重试；相同 ID 会更新，不会重复创建。",
                                        "Invio interrotto: $uploadedCount profili su ${localProfiles.size} già sincronizzati. Aggiorna l’elenco cloud e riprova; gli stessi ID verranno aggiornati senza duplicati."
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
                            auth.fetchGameAccountProfiles()
                                .onSuccess {
                                    cloudProfiles = it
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
            if (busy) Text(say("Synchronisation en cours…", "Sync in progress…", "Synchronisierung läuft…", "Senkronizasyon sürüyor…", "Идёт синхронизация…", "正在同步…", "Sincronizzazione in corso…"), color = Color(0xFF93C5FD))
            message?.let { Text(it, color = if (isError) Color(0xFFFCA5A5) else Color(0xFF86EFAC), style = MaterialTheme.typography.bodySmall) }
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
                            decodeCloudGameAccountProfilePayload(raw, codec)
                        }
                        decoded.onSuccess { payload ->
                            val profile = payload.playerProfile
                            val progression = payload.progressionProfile
                            val payloadProblem = CloudProfilePayloadValidator.validate(profile)
                            if (profile.id != cloud.profileId ||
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
                                    progression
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

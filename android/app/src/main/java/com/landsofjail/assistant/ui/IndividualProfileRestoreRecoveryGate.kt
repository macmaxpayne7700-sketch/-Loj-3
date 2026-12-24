package com.landsofjail.assistant.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.landsofjail.assistant.data.BackupStorageCoordinator
import com.landsofjail.assistant.data.CloudProfileSyncStatusStore
import com.landsofjail.assistant.data.LocalProfileRestoreRecoveryCoordinator
import com.landsofjail.assistant.data.LocalProfileRestoreRecoveryStore
import com.landsofjail.assistant.data.isValidSupabaseUserId
import com.landsofjail.assistant.model.AppLanguage
import com.landsofjail.assistant.model.SavedPlayerProfile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json

@Composable
internal fun IndividualProfileRestoreRecoveryGate(
    accountId: String,
    refreshKey: Int = 0,
    onSignOut: suspend () -> Boolean = { false },
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val profilePrefs = remember(context) {
        context.getSharedPreferences("loj_assistant", android.content.Context.MODE_PRIVATE)
    }
    val syncPrefs = remember(context) {
        context.getSharedPreferences(CloudProfileSyncStatusStore.PREFERENCES_NAME, android.content.Context.MODE_PRIVATE)
    }
    val codec = remember { Json { ignoreUnknownKeys = true; encodeDefaults = true } }
    var language by remember {
        mutableStateOf(
            AppLanguage.entries.firstOrNull {
                it.code.equals(java.util.Locale.getDefault().language, ignoreCase = true)
            } ?: AppLanguage.FR
        )
    }
    var loading by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var snapshots by remember { mutableStateOf<List<LocalProfileRestoreRecoveryStore.Snapshot>>(emptyList()) }
    var hasForeignJournal by remember { mutableStateOf(false) }
    var failure by remember { mutableStateOf(false) }
    var operationError by remember { mutableStateOf(false) }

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

    suspend fun performBusyOperation(action: suspend () -> Boolean) {
        operationError = false
        try {
            operationError = !action()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            operationError = true
        } finally {
            // Always release the UI guard, including when the child operation is cancelled.
            withContext(kotlinx.coroutines.NonCancellable) { busy = false }
        }
    }

    suspend fun reload() {
        loading = true
        failure = false
        try {
            val result = withContext(Dispatchers.IO) {
                BackupStorageCoordinator.withExclusive {
                    check(isValidSupabaseUserId(accountId))
                    val selectedLanguage = runCatching {
                        val rawProfiles = profilePrefs.getString("player_profiles_v1", "[]") ?: "[]"
                        val profiles = codec.decodeFromString<List<SavedPlayerProfile>>(rawProfiles)
                        val activeId = profilePrefs.getString("active_profile_id", "profile-main") ?: "profile-main"
                        val languageCode = profiles.firstOrNull { it.id == activeId }?.languageCode
                        AppLanguage.entries.firstOrNull { it.code.equals(languageCode, ignoreCase = true) }
                    }.getOrNull() ?: AppLanguage.entries.firstOrNull {
                        it.code.equals(java.util.Locale.getDefault().language, ignoreCase = true)
                    } ?: AppLanguage.FR
                    val all = LocalProfileRestoreRecoveryStore(context).readAll()
                    all to selectedLanguage
                }
            }
            val all = result.first
            language = result.second
            snapshots = all.filter { it.accountId.equals(accountId, ignoreCase = true) }
            hasForeignJournal = all.any { !it.accountId.equals(accountId, ignoreCase = true) }
        } catch (cancelled: CancellationException) {
            // Preserve Compose lifecycle cancellation; do not turn a disposed or
            // superseded recovery read into a visible journal-corruption failure.
            throw cancelled
        } catch (_: Exception) {
            snapshots = emptyList()
            hasForeignJournal = false
            failure = true
        } finally {
            // A superseded or disposed LaunchedEffect must not publish completion
            // into the state owned by a newer reload. In particular, cancellation
            // must leave loading ownership to the replacement effect.
            if (currentCoroutineContext().isActive) loading = false
        }
    }

    suspend fun currentMarkerPresent(profileId: String): Boolean = withContext(Dispatchers.IO) {
        BackupStorageCoordinator.withExclusive {
            try {
                profilePrefs.getString(
                    LocalProfileRestoreRecoveryStore(context).operationMarkerPreferenceKey(profileId), null
                ) != null
            } catch (_: ClassCastException) {
                // A marker with an unexpected type is treated as present so no
                // PREPARED journal can be incorrectly discarded as uncommitted.
                true
            }
        }
    }

    LaunchedEffect(accountId, refreshKey) { reload() }

    if (!loading && !failure && snapshots.isEmpty() && !hasForeignJournal) {
        content()
        return
    }

    MaterialTheme(colorScheme = androidx.compose.material3.darkColorScheme()) {
        Surface(modifier = Modifier.fillMaxSize(), color = Color(0xFF0B1220)) {
            Column(
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    say("Récupération du profil", "Profile recovery", "Profilwiederherstellung", "Profil kurtarma", "Восстановление профиля", "档案恢复", "Ripristino del profilo"),
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.White
                )
                Spacer(Modifier.height(12.dp))
                when {
                    loading -> CircularProgressIndicator()
                    failure -> {
                        Text(
                            say("Le journal de récupération est illisible ou incomplet. Les données restent protégées ; aucune suppression automatique n’a été effectuée.",
                                "The recovery journal is unreadable or incomplete. Data remains protected; nothing was automatically deleted.",
                                "Das Wiederherstellungsprotokoll ist unlesbar oder unvollständig. Daten bleiben geschützt.",
                                "Kurtarma günlüğü okunamıyor veya eksik. Veriler korunuyor.",
                                "Журнал восстановления повреждён или неполон. Данные защищены.",
                                "恢复日志无法读取或不完整。数据仍受到保护。",
                                "Il registro di ripristino è illeggibile o incompleto. I dati restano protetti."),
                            color = Color(0xFFFFC4A8)
                        )
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = { scope.launch { reload() } }, enabled = !busy) {
                            Text(say("Réessayer", "Retry", "Erneut versuchen", "Tekrar dene", "Повторить", "重试", "Riprova"))
                        }
                    }
                    hasForeignJournal && snapshots.isEmpty() -> {
                        Text(
                            say("Une récupération locale liée à un autre compte est en attente. Connecte le compte correspondant sur cet appareil pour la traiter. Aucun détail de cet autre compte n’est affiché.",
                                "A local recovery belonging to another account is pending. Sign in with that account on this device to resolve it. No details are shown.",
                                "Eine Wiederherstellung eines anderen Kontos wartet. Melde dich mit diesem Konto an.",
                                "Başka bir hesaba ait kurtarma bekliyor. İlgili hesapla giriş yap.",
                                "Ожидает восстановление другого аккаунта. Войдите в соответствующий аккаунт.",
                                "有另一个账户的本地恢复待处理。请登录对应账户。",
                                "È in attesa un ripristino locale di un altro account. Accedi con l'account corrispondente."),
                            color = Color(0xFFFFC4A8)
                        )
                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = {
                                busy = true
                                operationError = false
                                scope.launch {
                                    performBusyOperation { onSignOut() }
                                }
                            },
                            enabled = !busy
                        ) {
                            Text(say("Se déconnecter pour changer de compte", "Sign out to switch account", "Abmelden, um das Konto zu wechseln", "Hesap değiştirmek için çıkış yap", "Выйти, чтобы сменить аккаунт", "退出登录以切换账户", "Esci per cambiare account"))
                        }
                        if (operationError) {
                            Text(
                                say("La déconnexion n’a pas abouti. Réessaie ; les données de récupération restent protégées.",
                                    "Sign-out did not complete. Try again; recovery data remains protected.",
                                    "Die Abmeldung ist fehlgeschlagen. Erneut versuchen; Wiederherstellungsdaten bleiben geschützt.",
                                    "Çıkış tamamlanmadı. Yeniden dene; kurtarma verileri korunuyor.",
                                    "Не удалось выйти. Повторите попытку; данные восстановления защищены.",
                                    "退出未完成。请重试；恢复数据仍受到保护。",
                                    "Disconnessione non riuscita. Riprova; i dati di ripristino restano protetti."),
                                color = Color(0xFFFFC4A8)
                            )
                        }
                    }
                    else -> {
                        Text(
                            say("Une restauration cloud a été interrompue. Choisis explicitement quelle copie conserver pour chaque profil.",
                                "A cloud restore was interrupted. Explicitly choose which copy to keep for each profile.",
                                "Eine Cloud-Wiederherstellung wurde unterbrochen. Wähle die zu behaltende Kopie.",
                                "Bulut geri yüklemesi kesildi. Hangi kopyanın korunacağını seç.",
                                "Восстановление из облака прервано. Выберите сохраняемую копию.",
                                "云恢复已中断。请选择要保留的副本。",
                                "Un ripristino cloud è stato interrotto. Scegli quale copia conservare."),
                            color = Color(0xFFB8C3D1)
                        )
                        Spacer(Modifier.height(12.dp))
                        snapshots.forEach { snapshot ->
                            val markerPresent = try {
                                profilePrefs.getString(
                                    LocalProfileRestoreRecoveryStore(context).operationMarkerPreferenceKey(snapshot.profileId), null
                                ) != null
                            } catch (_: ClassCastException) { true }
                            Card(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                                colors = CardDefaults.cardColors(containerColor = Color(0xFF151C27))
                            ) {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(snapshot.profileId, color = Color.White, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        if (snapshot.state == LocalProfileRestoreRecoveryStore.State.PREPARED)
                                            say("Opération préparée, décision cloud à vérifier.", "Prepared operation; cloud decision must be checked.", "Vorbereiteter Vorgang; Cloud-Status prüfen.", "Hazırlanan işlem; bulut durumu denetlenmeli.", "Операция подготовлена; нужно проверить облачное состояние.", "操作已准备；需核对云端状态。", "Operazione preparata; verificare lo stato cloud.")
                                        else say("La copie cloud a été appliquée ; sélectionne la version à conserver.", "The cloud copy was applied; choose which version to keep.", "Cloud-Kopie angewendet; Version auswählen.", "Bulut kopyası uygulandı; sürümü seç.", "Облачная копия применена; выберите версию.", "云端副本已应用；请选择保留版本。", "La copia cloud è stata applicata; scegli la versione."),
                                        color = Color(0xFFB8C3D1)
                                    )
                                    Button(
                                        onClick = {
                                            busy = true
                                            operationError = false
                                            scope.launch {
                                                performBusyOperation {
                                                    // Re-read the durable marker immediately before acting. If the
                                                    // UI's displayed choice is stale, refresh instead of executing it.
                                                    val latestMarkerPresent = currentMarkerPresent(snapshot.profileId)
                                                    if (latestMarkerPresent != markerPresent) {
                                                        reload()
                                                        true
                                                    } else {
                                                        val ok = withContext(Dispatchers.IO) {
                                                            val coordinator = LocalProfileRestoreRecoveryCoordinator(context, profilePrefs, syncPrefs, codec)
                                                            if (snapshot.state == LocalProfileRestoreRecoveryStore.State.PREPARED && !latestMarkerPresent)
                                                                coordinator.keepLocalCopyWhenPrepared(snapshot.profileId, accountId)
                                                            else coordinator.restoreLocalCopy(snapshot.profileId, accountId)
                                                        }
                                                        if (ok) reload()
                                                        ok
                                                    }
                                                }
                                            }
                                        },
                                        enabled = !busy
                                    ) {
                                        Text(if (snapshot.state == LocalProfileRestoreRecoveryStore.State.PREPARED && !markerPresent)
                                            say("Conserver la copie locale", "Keep local copy", "Lokale Kopie behalten", "Yerel kopyayı koru", "Оставить локальную копию", "保留本地副本", "Mantieni copia locale")
                                        else say("Restaurer la copie locale", "Restore local copy", "Lokale Kopie wiederherstellen", "Yerel kopyayı geri yükle", "Восстановить локальную копию", "恢复本地副本", "Ripristina copia locale"))
                                    }
                                    if (snapshot.state == LocalProfileRestoreRecoveryStore.State.COMMITTED ||
                                        (snapshot.state == LocalProfileRestoreRecoveryStore.State.PREPARED && markerPresent)
                                    ) {
                                        OutlinedButton(
                                            onClick = {
                                                busy = true
                                                operationError = false
                                                scope.launch {
                                                    performBusyOperation {
                                                        val latestMarkerPresent = currentMarkerPresent(snapshot.profileId)
                                                        if (latestMarkerPresent != markerPresent) {
                                                            reload()
                                                            true
                                                        } else {
                                                            val ok = withContext(Dispatchers.IO) {
                                                                LocalProfileRestoreRecoveryCoordinator(context, profilePrefs, syncPrefs, codec)
                                                                    .keepCloudCopy(snapshot.profileId, accountId)
                                                            }
                                                            if (ok) reload()
                                                            ok
                                                        }
                                                    }
                                                }
                                            },
                                            enabled = !busy
                                        ) {
                                            Text(say("Conserver la copie cloud", "Keep cloud copy", "Cloud-Kopie behalten", "Bulut kopyasını koru", "Оставить облачную копию", "保留云端副本", "Mantieni copia cloud"))
                                        }
                                    }
                                }
                            }
                        }
                        if (operationError) Text(
                            say("La vérification n’a pas permis de terminer cette décision. Le journal est conservé et les sauvegardes restent bloquées.",
                                "The decision could not be verified. The journal is retained and autosaves remain blocked.",
                                "Die Entscheidung konnte nicht verifiziert werden. Das Protokoll bleibt erhalten.",
                                "Karar doğrulanamadı. Günlük korunuyor.",
                                "Не удалось проверить решение. Журнал сохранён.",
                                "无法验证此决定。日志已保留。",
                                "Impossibile verificare la scelta. Il registro è conservato."),
                            color = Color(0xFFFFC4A8)
                        )
                    }
                }
            }
        }
    }
}

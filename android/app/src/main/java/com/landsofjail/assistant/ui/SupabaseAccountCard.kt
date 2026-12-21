package com.landsofjail.assistant.ui

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.landsofjail.assistant.data.SupabaseAuthRepository
import com.landsofjail.assistant.service.FcmPushManager
import com.landsofjail.assistant.model.AppLanguage
import com.landsofjail.assistant.model.AllianceRank
import com.landsofjail.assistant.model.AllianceWorkspace
import kotlinx.coroutines.launch
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID
import java.time.Instant

private fun localizedAppText(source: String): String = source
private fun localizedFailureMessage(language: AppLanguage, failure: Throwable?, frenchFallback: String): String =
    if (language == AppLanguage.FR) frenchFallback else failure?.message ?: frenchFallback
private fun localizedUiText(
    language: AppLanguage, fr: String, en: String, de: String, tr: String, ru: String, zh: String, it: String
): String = when (language) {
    AppLanguage.FR -> fr
    AppLanguage.EN -> en
    AppLanguage.DE -> de
    AppLanguage.TR -> tr
    AppLanguage.RU -> ru
    AppLanguage.ZH -> zh
    AppLanguage.IT -> it
}

@Composable
internal fun SupabaseAccountCard(
    language: AppLanguage,
    onAuthenticatedSession: (String) -> Unit = {},
    onSignedOut: () -> Unit = {},
    authGateOnly: Boolean = false
) {
    val currentLang = language
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val auth = remember(context) { SupabaseAuthRepository(context) }
    val profilePrefs = remember(context) { context.getSharedPreferences("lands_of_jail_account_v1", Context.MODE_PRIVATE) }
    val profileJson = remember { Json { ignoreUnknownKeys = true } }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var session by remember { mutableStateOf(auth.currentSession()) }
    var developerAccess by remember { mutableStateOf<String?>(null) }
    var createAccount by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }
    var confirmSignOut by remember { mutableStateOf(false) }
    LaunchedEffect(session?.user_id, authGateOnly) {
        val expectedUserId = session?.user_id
        if (authGateOnly || expectedUserId.isNullOrBlank()) {
            developerAccess = null
        } else {
            developerAccess = localizedUiText(
                currentLang,
                "Vérification des droits développeur…",
                "Checking developer access…",
                "Entwicklerzugriff wird geprüft…",
                "Geliştirici erişimi denetleniyor…",
                "Проверка прав разработчика…",
                "正在检查开发者权限…",
                "Verifica accesso sviluppatore…"
            )
            val result = auth.isAppDeveloper()
            if (auth.currentSession()?.user_id == expectedUserId) {
                developerAccess = result.fold(
                    onSuccess = { allowed ->
                        if (allowed) localizedUiText(currentLang, "Accès développeur confirmé", "Developer access confirmed", "Entwicklerzugriff bestätigt", "Geliştirici erişimi doğrulandı", "Доступ разработчика подтверждён", "开发者权限已确认", "Accesso sviluppatore confermato")
                        else localizedUiText(currentLang, "Compte standard", "Standard account", "Standardkonto", "Standart hesap", "Обычная учётная запись", "普通账户", "Account standard")
                    },
                    onFailure = {
                        localizedUiText(currentLang, "Droits développeur non vérifiés", "Developer access not verified", "Entwicklerzugriff nicht überprüft", "Geliştirici erişimi doğrulanamadı", "Права разработчика не проверены", "开发者权限尚未验证", "Accesso sviluppatore non verificato")
                    }
                )
            }
        }
    }

    val savedAllianceAtStart = remember(authGateOnly) {
        if (authGateOnly) AllianceWorkspace() else runCatching {
            profileJson.decodeFromString<AllianceWorkspace>(
                profilePrefs.getString("alliance_workspace", "{}") ?: "{}"
            )
        }.getOrDefault(AllianceWorkspace())
    }
    var signupPlayerName by remember { mutableStateOf(savedAllianceAtStart.ownProfile.playerName) }
    var signupServer by remember { mutableStateOf(savedAllianceAtStart.server) }
    var signupAllianceTag by remember { mutableStateOf(savedAllianceAtStart.allianceName) }
    var signupRank by remember { mutableStateOf(savedAllianceAtStart.ownProfile.rank) }

    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFF151C27)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Text(localizedAppText(localizedAppText("Compte & sauvegarde cloud")), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                localizedAppText("Connecte ton compte pour synchroniser ton profil de joueur et tes héros dans l'espace cloud sécurisé."),
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFFB8C3D1)
            )
            if (session != null) {
                Text(localizedAppText(localizedAppText("Session enregistrée : ${session?.email.orEmpty()}")), color = Color(0xFF86EFAC), style = MaterialTheme.typography.bodyMedium)
                if (!authGateOnly) developerAccess?.let { accessLabel ->
                    Text(accessLabel, style = MaterialTheme.typography.labelMedium, color = Color(0xFFB8C3D1))
                }
                if (!authGateOnly) Text(
                    localizedUiText(currentLang, "Les droits développeur sont vérifiés sur le compte connecté ; le rang R1 à R5 de l'alliance ne les accorde pas.", "Developer access is checked on the signed-in account; alliance ranks R1–R5 do not grant it.", "Entwicklerrechte werden für das angemeldete Konto geprüft; Allianzränge R1–R5 gewähren sie nicht.", "Geliştirici erişimi bağlı hesapta doğrulanır; R1–R5 ittifak rütbeleri bu erişimi vermez.", "Права разработчика проверяются для аккаунта; ранг альянса R1–R5 их не предоставляет.", "开发者权限按登录账户验证；联盟 R1–R5 职级不会授予该权限。", "I diritti sviluppatore sono verificati sull'account connesso; i ranghi alleanza R1–R5 non li concedono."),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF94A3B8)
                )
                Text(
                    localizedUiText(currentLang, "Les jetons sont chiffrés avec Android Keystore. Pour le roster, synchronise ton profil depuis Espace Alliance ; pour les sauvegardes complètes, utilise Profils joueurs — sauvegarde cloud.", "Tokens are encrypted with Android Keystore. Sync your roster profile from Alliance; use Player profiles — cloud backup for full profile backups.", "Tokens werden mit Android Keystore verschlüsselt. Synchronisiere dein Roster-Profil im Allianzbereich; für vollständige Backups nutze Spielerprofile — Cloud-Backup.", "Jetonlar Android Keystore ile şifrelenir. Kadro profilini İttifak alanından eşitle; tam yedekler için Oyuncu profilleri — bulut yedeğini kullan.", "Токены зашифрованы Android Keystore. Синхронизируй профиль состава в разделе Альянс; для полных копий используй Облачную копию профилей игроков.", "令牌由 Android Keystore 加密。请在联盟空间同步成员资料；完整备份请使用玩家档案云备份。", "I token sono cifrati con Android Keystore. Sincronizza il profilo roster da Alleanza; per i backup completi usa Profili giocatore — backup cloud."),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFFBBF24)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                busy = true
                                auth.refreshSession()
                                    .onSuccess { refreshed ->
                                        session = refreshed
                                        onAuthenticatedSession(refreshed.user_id)
                                        val expectedUserId = refreshed.user_id
                                        val developerResult = if (authGateOnly) null else auth.isAppDeveloper().getOrNull()
                                        if (!authGateOnly && auth.currentSession()?.user_id == expectedUserId && developerResult != null) {
                                            developerAccess = developerResult.fold(
                                                onSuccess = { allowed ->
                                                    if (allowed) localizedUiText(currentLang, "Accès développeur confirmé", "Developer access confirmed", "Entwicklerzugriff bestätigt", "Geliştirici erişimi doğrulandı", "Доступ разработчика подтверждён", "开发者权限已确认", "Accesso sviluppatore confermato")
                                                    else localizedUiText(currentLang, "Compte standard", "Standard account", "Standardkonto", "Standart hesap", "Обычная учётная запись", "普通账户", "Account standard")
                                                },
                                                onFailure = {
                                                    localizedUiText(currentLang, "Droits développeur non vérifiés", "Developer access not verified", "Entwicklerzugriff nicht überprüft", "Geliştirici erişimi doğrulanamadı", "Права разработчика не проверены", "开发者权限尚未验证", "Accesso sviluppatore non verificato")
                                                }
                                            )
                                        }
                                        message = localizedUiText(currentLang, "Session et droits actualisés.", "Session and access refreshed.", "Sitzung und Zugriff aktualisiert.", "Oturum ve erişim yenilendi.", "Сеанс и права обновлены.", "会话和权限已刷新。", "Sessione e accessi aggiornati.")
                                        isError = false
                                    }
                                    .onFailure {
                                        if (auth.currentSession() == null) session = null
                                        message = localizedFailureMessage(currentLang, it, "Actualisation impossible.")
                                        isError = true
                                    }
                                busy = false
                            }
                        },
                        enabled = !busy,
                        modifier = Modifier.weight(1f)
                    ) { Text(localizedAppText(localizedAppText("Actualiser"))) }
                    OutlinedButton(
                        onClick = { confirmSignOut = true },
                        enabled = !busy,
                        modifier = Modifier.weight(1f)
                    ) { Text(localizedAppText(localizedAppText("Déconnexion"))) }
                }
            } else {
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it.trim() },
                    label = { Text(localizedAppText(localizedAppText("Adresse e-mail"))) },
                    singleLine = true,
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text(localizedAppText(localizedAppText("Mot de passe (8 caractères minimum)"))) },
                    singleLine = true,
                    enabled = !busy,
                    visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
                if (createAccount && !authGateOnly) {
                    HorizontalDivider(color = Color(0xFF334155))
                    Text(localizedAppText(localizedAppText("Profil joueur et alliance")), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(localizedAppText(localizedAppText("Ces informations sont enregistrées pendant la création du compte. Tu n'auras pas à refaire une inscription dans l'espace Alliance.")), style = MaterialTheme.typography.bodySmall, color = Color(0xFFB8C3D1))
                    OutlinedTextField(
                        value = signupPlayerName,
                        onValueChange = { signupPlayerName = it.take(40) },
                        label = { Text(localizedAppText(localizedAppText("Pseudo dans Land of Jail"))) },
                        singleLine = true,
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = signupServer,
                        onValueChange = { signupServer = it.filter(Char::isDigit).take(6) },
                        label = { Text(localizedAppText(localizedAppText("Serveur (ex. 311)"))) },
                        singleLine = true,
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = signupAllianceTag,
                        onValueChange = { signupAllianceTag = it.take(12) },
                        label = { Text(localizedAppText(localizedAppText("Tag de l'alliance"))) },
                        singleLine = true,
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(localizedAppText(localizedAppText("Ton rang actuel")), style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        items(AllianceRank.entries) { rank ->
                            FilterChip(
                                selected = signupRank == rank,
                                onClick = { signupRank = rank },
                                enabled = !busy,
                                label = { Text(rank.name) }
                            )
                        }
                    }
                    Text(localizedAppText(localizedAppText("Choisis R5 uniquement si tu crées un nouvel espace d'alliance. Pour rejoindre une alliance existante, indique ton rang actuel : ta demande sera transmise aux responsables.")), style = MaterialTheme.typography.bodySmall, color = Color(0xFFFBBF24))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { createAccount = !createAccount; message = null }, enabled = !busy) {
                        Text(if (createAccount) localizedAppText(localizedAppText("J'ai déjà un compte")) else localizedAppText(localizedAppText("Créer un compte")))
                    }
                    Spacer(Modifier.weight(1f))
                    Button(
                        onClick = {
                            scope.launch {
                                busy = true
                                message = null
                                if (createAccount && !authGateOnly) {
                                    val player = savedAllianceAtStart.ownProfile.copy(
                                        id = savedAllianceAtStart.ownProfile.id.ifBlank { UUID.randomUUID().toString() },
                                        playerName = signupPlayerName.trim(),
                                        server = signupServer.trim(),
                                        allianceName = signupAllianceTag.trim(),
                                        rank = signupRank,
                                        updatedAtIso = Instant.now().toString()
                                    )
                                    val signupWorkspace = savedAllianceAtStart.copy(
                                        server = signupServer.trim(),
                                        allianceName = signupAllianceTag.trim(),
                                        ownProfile = player
                                    )
                                    profilePrefs.edit()
                                        .putString("alliance_workspace", profileJson.encodeToString(signupWorkspace))
                                        .apply()
                                }
                                val result = if (createAccount) auth.signUp(email, password) else auth.signIn(email, password)
                                result.onSuccess { outcome ->
                                    val activeSession = outcome.session ?: if (createAccount) null else auth.currentSession()
                                    session = activeSession
                                    message = outcome.message
                                    isError = false
                                    if (activeSession != null) FcmPushManager.syncToken(context)
                                    // Only an immediate, authenticated signup can offer guest-profile linking.
                                    // Email-confirmation-pending signups have no session and are deliberately deferred.
                                    if (activeSession != null) {
                                        onAuthenticatedSession(activeSession.user_id)
                                    }
                                    val savedAlliance = if (authGateOnly) AllianceWorkspace() else runCatching {
                                        profileJson.decodeFromString<AllianceWorkspace>(
                                            profilePrefs.getString("alliance_workspace", "{}") ?: "{}"
                                        )
                                    }.getOrDefault(AllianceWorkspace())
                                    if (!authGateOnly && activeSession != null &&
                                        profilePrefs.getString("cloud_alliance_id", "").isNullOrBlank() &&
                                        savedAlliance.ownProfile.playerName.isNotBlank() &&
                                        savedAlliance.server.isNotBlank() &&
                                        savedAlliance.allianceName.isNotBlank()
                                    ) {
                                        val isInitialR5 = savedAlliance.ownProfile.rank == AllianceRank.R5
                                        val registration = if (isInitialR5) {
                                            auth.createAlliance(savedAlliance.server, savedAlliance.allianceName)
                                        } else {
                                            auth.submitAllianceJoinRequest(
                                                savedAlliance.server,
                                                savedAlliance.allianceName,
                                                savedAlliance.ownProfile.playerName,
                                                savedAlliance.ownProfile.rank.name
                                            )
                                        }
                                        registration.onSuccess { id ->
                                            if (isInitialR5) {
                                                profilePrefs.edit().putString("cloud_alliance_id", id).apply()
                                                message = localizedUiText(currentLang, "Compte connecté. Espace créé : tu es directement R5.", "Account connected. Workspace created: you are now R5.", "Konto verbunden. Bereich erstellt: Du bist jetzt R5.", "Hesap bağlandı. Alan oluşturuldu: artık R5'sin.", "Аккаунт подключён. Пространство создано: теперь вы R5.", "账户已连接。空间已创建：你现在是 R5。", "Account collegato. Spazio creato: ora sei R5.")
                                            } else {
                                                message = localizedUiText(currentLang, "Compte connecté. Demande envoyée aux R4/R5 de ${savedAlliance.allianceName}.", "Account connected. Request sent to the R4/R5 officers of ${savedAlliance.allianceName}.", "Konto verbunden. Anfrage an die R4/R5-Offiziere von ${savedAlliance.allianceName} gesendet.", "Hesap bağlandı. ${savedAlliance.allianceName} ittifakının R4/R5 yetkililerine istek gönderildi.", "Аккаунт подключён. Запрос отправлен офицерам R4/R5 альянса ${savedAlliance.allianceName}.", "账户已连接。申请已发送给 ${savedAlliance.allianceName} 联盟的 R4/R5 管理员。", "Account collegato. Richiesta inviata agli ufficiali R4/R5 di ${savedAlliance.allianceName}.")
                                            }
                                        }.onFailure {
                                            message = localizedUiText(currentLang, "Compte connecté. Profil conservé ; inscription d'alliance impossible. Vérifie le serveur et le tag.", "Account connected. Profile saved; alliance registration failed. Check the server and alliance tag.", "Konto verbunden. Profil gespeichert; die Allianzregistrierung ist fehlgeschlagen. Prüfe Server und Tag.", "Hesap bağlandı. Profil kaydedildi; ittifak kaydı başarısız. Sunucuyu ve etiketi kontrol et.", "Аккаунт подключён. Профиль сохранён; не удалось зарегистрировать альянс. Проверьте сервер и тег.", "账户已连接。档案已保存；联盟注册失败。请检查服务器和标签。", "Account collegato. Profilo salvato; registrazione dell'alleanza non riuscita. Controlla server e tag.")
                                            isError = true
                                        }
                                    }
                                }.onFailure {
                                    message = localizedFailureMessage(currentLang, it, "Une erreur est survenue.")
                                    isError = true
                                }
                                busy = false
                            }
                        },
                        enabled = !busy && email.isNotBlank() && password.length >= 8 &&
                            (!createAccount || authGateOnly || (signupPlayerName.isNotBlank() && signupServer.isNotBlank() && signupAllianceTag.isNotBlank()))
                    ) {
                        if (busy) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Text(if (createAccount) localizedAppText(localizedAppText("S'inscrire")) else localizedAppText(localizedAppText("Se connecter")))
                        }
                    }
                }
                if (email.contains("@")) {
                    TextButton(
                        onClick = {
                            scope.launch {
                                busy = true
                                message = null
                                auth.resendSignupConfirmation(email)
                                    .onSuccess { message = it; isError = false }
                                    .onFailure { message = localizedFailureMessage(currentLang, it, "Renvoi impossible."); isError = true }
                                busy = false
                            }
                        },
                        enabled = !busy
                    ) {
                        Text(localizedAppText(localizedAppText("Renvoyer l'e-mail de confirmation")))
                    }
                }
            }
            message?.let {
                Text(
                    it,
                    color = if (isError) Color(0xFFFCA5A5) else Color(0xFF86EFAC),
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
    if (confirmSignOut) {
        AlertDialog(
            onDismissRequest = { if (!busy) confirmSignOut = false },
            title = { Text(localizedUiText(currentLang, "Confirmer la déconnexion", "Confirm sign out", "Abmeldung bestätigen", "Çıkışı onayla", "Подтвердите выход", "确认退出登录", "Conferma disconnessione")) },
            text = { Text(localizedUiText(currentLang, "La déconnexion ne supprime pas tes données de jeu enregistrées sur cet appareil. Veux-tu continuer ?", "Signing out does not delete game data saved on this device. Continue?", "Beim Abmelden werden lokal gespeicherte Spieldaten nicht gelöscht. Fortfahren?", "Çıkış yapmak bu cihazdaki oyun verilerini silmez. Devam edilsin mi?", "Выход не удаляет игровые данные на устройстве. Продолжить?", "退出登录不会删除设备上的游戏数据。继续吗？", "La disconnessione non elimina i dati di gioco sul dispositivo. Continuare?")) },
            confirmButton = {
                Button(
                    enabled = !busy,
                    onClick = {
                        scope.launch {
                            busy = true
                            auth.signOut()
                                .onSuccess {
                                    session = null
                                    onSignedOut()
                                    message = localizedUiText(currentLang, "Déconnexion effectuée.", "Signed out.", "Abgemeldet.", "Oturum kapatıldı.", "Вы вышли из аккаунта.", "已退出登录。", "Disconnessione effettuata.")
                                    isError = false
                                }
                                .onFailure {
                                    message = localizedFailureMessage(currentLang, it, "Déconnexion impossible.")
                                    isError = true
                                }
                            busy = false
                            confirmSignOut = false
                        }
                    }
                ) { Text(localizedUiText(currentLang, "Confirmer", "Confirm", "Bestätigen", "Onayla", "Подтвердить", "确认", "Conferma")) }
            },
            dismissButton = {
                TextButton(enabled = !busy, onClick = { confirmSignOut = false }) {
                    Text(localizedUiText(currentLang, "Annuler", "Cancel", "Abbrechen", "İptal", "Отмена", "取消", "Annulla"))
                }
            }
        )
    }
}

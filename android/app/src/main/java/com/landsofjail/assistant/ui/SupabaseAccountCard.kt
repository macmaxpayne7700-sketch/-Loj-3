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
private fun localizedFailureMessage(language: AppLanguage, failure: Throwable?, frenchFallback: String): String = when (language) {
    AppLanguage.FR -> frenchFallback
    AppLanguage.EN -> failure?.message?.takeIf { it.isNotBlank() } ?: "Something went wrong. Please try again."
    AppLanguage.DE -> "Ein Fehler ist aufgetreten. Bitte versuche es erneut."
    AppLanguage.TR -> "Bir hata oluştu. Lütfen tekrar dene."
    AppLanguage.RU -> "Произошла ошибка. Попробуйте ещё раз."
    AppLanguage.ZH -> "发生错误，请重试。"
    AppLanguage.IT -> "Si è verificato un errore. Riprova."
    AppLanguage.JA -> "エラーが発生しました。もう一度お試しください。"
    AppLanguage.KO -> "오류가 발생했습니다. 다시 시도해 주세요."
}
private fun localizedUiText(
    language: AppLanguage, fr: String, en: String, de: String, tr: String, ru: String, zh: String, it: String,
    ja: String = en, ko: String = en
): String = when (language) {
    AppLanguage.FR -> fr
    AppLanguage.EN -> en
    AppLanguage.DE -> de
    AppLanguage.TR -> tr
    AppLanguage.RU -> ru
    AppLanguage.ZH -> zh
    AppLanguage.IT -> it
    AppLanguage.JA -> ja
    AppLanguage.KO -> ko
}

@Composable
internal fun SupabaseAccountCard(language: AppLanguage) {
    val currentLang = language
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val auth = remember(context) { SupabaseAuthRepository(context) }
    val profilePrefs = remember(context) { context.getSharedPreferences("lands_of_jail_account_v1", Context.MODE_PRIVATE) }
    val profileJson = remember { Json { ignoreUnknownKeys = true } }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var session by remember { mutableStateOf(auth.currentSession()) }
    var createAccount by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }
    var confirmSignOut by remember { mutableStateOf(false) }
    val savedAllianceAtStart = remember {
        runCatching {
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
            Text(localizedUiText(currentLang, "Compte & sauvegarde cloud", "Account & cloud backup", "Konto & Cloud-Backup", "Hesap ve bulut yedekleme", "Аккаунт и облачное резервное копирование", "账户与云备份", "Account e backup cloud", "アカウントとクラウドバックアップ", "계정 및 클라우드 백업"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                localizedUiText(currentLang, "Connecte ton compte pour synchroniser ton profil de joueur et tes héros dans l'espace cloud sécurisé.", "Connect your account to sync your player profile and heroes to secure cloud storage.", "Verbinde dein Konto, um dein Spielerprofil und deine Helden mit dem sicheren Cloud-Speicher zu synchronisieren.", "Oyuncu profilini ve kahramanlarını güvenli bulut alanıyla eşitlemek için hesabını bağla.", "Подключи аккаунт, чтобы синхронизировать профиль игрока и героев с защищённым облаком.", "连接账户，将玩家档案和英雄同步到安全的云空间。", "Collega il tuo account per sincronizzare il profilo giocatore e gli eroi con il cloud sicuro.", "アカウントを接続して、プレイヤープロフィールとヒーローを安全なクラウドに同期します。", "계정을 연결해 플레이어 프로필과 영웅을 안전한 클라우드에 동기화하세요."),
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFFB8C3D1)
            )
            if (session != null) {
                Text(localizedAppText(localizedAppText("Session enregistrée : ${session?.email.orEmpty()}")), color = Color(0xFF86EFAC), style = MaterialTheme.typography.bodyMedium)
                Text(
                    localizedUiText(currentLang, "Les jetons sont chiffrés avec Android Keystore. Pour le roster, synchronise ton profil depuis Espace Alliance ; pour les sauvegardes complètes, utilise Profils joueurs — sauvegarde cloud.", "Tokens are encrypted with Android Keystore. Sync your roster profile from Alliance; use Player profiles — cloud backup for full profile backups.", "Tokens werden mit Android Keystore verschlüsselt. Synchronisiere dein Roster-Profil im Allianzbereich; für vollständige Backups nutze Spielerprofile — Cloud-Backup.", "Jetonlar Android Keystore ile şifrelenir. Kadro profilini İttifak alanından eşitle; tam yedekler için Oyuncu profilleri — bulut yedeğini kullan.", "Токены зашифрованы Android Keystore. Синхронизируй профиль состава в разделе Альянс; для полных копий используй Облачную копию профилей игроков.", "令牌由 Android Keystore 加密。请在联盟空间同步成员资料；完整备份请使用玩家档案云备份。", "I token sono cifrati con Android Keystore. Sincronizza il profilo roster da Alleanza; per i backup completi usa Profili giocatore — backup cloud.", "トークンは Android Keystore で暗号化されます。ロスターのプロフィールは同盟エリアから同期し、完全なバックアップにはプレイヤープロフィールのクラウドバックアップを使用してください。", "토큰은 Android Keystore로 암호화됩니다. 연맹 영역에서 로스터 프로필을 동기화하고 전체 백업에는 플레이어 프로필 클라우드 백업을 사용하세요."),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFFBBF24)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                busy = true
                                auth.refreshSession()
                                    .onSuccess { session = it; message = localizedUiText(currentLang, "Session actualisée.", "Session refreshed.", "Sitzung aktualisiert.", "Oturum yenilendi.", "Сеанс обновлён.", "会话已刷新。", "Sessione aggiornata.", "セッションを更新しました。", "세션이 새로고침되었습니다."); isError = false }
                                    .onFailure { message = localizedFailureMessage(currentLang, it, "Actualisation impossible."); isError = true }
                                busy = false
                            }
                        },
                        enabled = !busy,
                        modifier = Modifier.weight(1f)
                    ) { Text(localizedUiText(currentLang, "Actualiser", "Refresh", "Aktualisieren", "Yenile", "Обновить", "刷新", "Aggiorna", "更新", "새로고침")) }
                    OutlinedButton(
                        onClick = { confirmSignOut = true },
                        enabled = !busy,
                        modifier = Modifier.weight(1f)
                    ) { Text(localizedUiText(currentLang, "Déconnexion", "Sign out", "Abmelden", "Çıkış yap", "Выйти", "退出登录", "Disconnetti", "ログアウト", "로그아웃")) }
                }
            } else {
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it.trim() },
                    label = { Text(localizedUiText(currentLang, "Adresse e-mail", "Email address", "E-Mail-Adresse", "E-posta adresi", "Адрес электронной почты", "电子邮箱", "Indirizzo e-mail", "メールアドレス", "이메일 주소")) },
                    singleLine = true,
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text(localizedUiText(currentLang, "Mot de passe (8 caractères minimum)", "Password (at least 8 characters)", "Passwort (mindestens 8 Zeichen)", "Şifre (en az 8 karakter)", "Пароль (не менее 8 символов)", "密码（至少 8 个字符）", "Password (almeno 8 caratteri)", "パスワード（8文字以上）", "비밀번호(8자 이상)")) },
                    singleLine = true,
                    enabled = !busy,
                    visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
                if (createAccount) {
                    HorizontalDivider(color = Color(0xFF334155))
                    Text(localizedUiText(currentLang, "Profil joueur et alliance", "Player and alliance profile", "Spieler- und Allianzprofil", "Oyuncu ve ittifak profili", "Профиль игрока и альянса", "玩家与联盟档案", "Profilo giocatore e alleanza", "プレイヤーと同盟プロフィール", "플레이어 및 연맹 프로필"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(localizedUiText(currentLang, "Ces informations sont enregistrées pendant la création du compte. Tu n'auras pas à refaire une inscription dans l'espace Alliance.", "This information is saved when you create your account. You won't need to register again in the Alliance area.", "Diese Angaben werden bei der Kontoerstellung gespeichert. Du musst dich im Allianzbereich nicht erneut registrieren.", "Bu bilgiler hesap oluşturulurken kaydedilir. İttifak alanında yeniden kayıt olman gerekmez.", "Эти данные сохраняются при создании аккаунта. Повторная регистрация в разделе альянса не потребуется.", "这些信息会在创建账户时保存，无需在联盟空间再次登记。", "Queste informazioni vengono salvate quando crei l'account. Non dovrai registrarti di nuovo nell'area Alleanza.", "これらの情報はアカウント作成時に保存されます。同盟エリアで再登録する必要はありません。", "이 정보는 계정을 만들 때 저장됩니다. 연맹 공간에서 다시 등록할 필요가 없습니다."), style = MaterialTheme.typography.bodySmall, color = Color(0xFFB8C3D1))
                    OutlinedTextField(
                        value = signupPlayerName,
                        onValueChange = { signupPlayerName = it.take(40) },
                        label = { Text(localizedUiText(currentLang, "Pseudo dans Land of Jail", "Land of Jail player name", "Spielername in Land of Jail", "Land of Jail oyuncu adı", "Имя игрока в Land of Jail", "Land of Jail 游戏昵称", "Nome giocatore in Land of Jail", "Land of Jail のプレイヤー名", "Land of Jail 플레이어 이름")) },
                        singleLine = true,
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = signupServer,
                        onValueChange = { signupServer = it.filter(Char::isDigit).take(6) },
                        label = { Text(localizedUiText(currentLang, "Serveur (ex. 311)", "Server (e.g. 311)", "Server (z. B. 311)", "Sunucu (örn. 311)", "Сервер (например, 311)", "服务器（例如 311）", "Server (es. 311)", "サーバー（例：311）", "서버(예: 311)")) },
                        singleLine = true,
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = signupAllianceTag,
                        onValueChange = { signupAllianceTag = it.take(12) },
                        label = { Text(localizedUiText(currentLang, "Tag de l'alliance", "Alliance tag", "Allianz-Tag", "İttifak etiketi", "Тег альянса", "联盟标签", "Tag dell'alleanza", "同盟タグ", "연맹 태그")) },
                        singleLine = true,
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(localizedUiText(currentLang, "Ton rang actuel", "Your current rank", "Dein aktueller Rang", "Mevcut rütben", "Твоё текущее звание", "你当前的职位", "Il tuo grado attuale", "現在のランク", "현재 직급"), style = MaterialTheme.typography.labelLarge)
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
                    Text(localizedUiText(currentLang, "Choisis R5 uniquement si tu crées un nouvel espace d'alliance. Pour rejoindre une alliance existante, indique ton rang actuel : ta demande sera transmise aux responsables.", "Choose R5 only if you are creating a new alliance space. To join an existing alliance, enter your current rank: your request will be sent to the officers.", "Wähle R5 nur, wenn du einen neuen Allianzbereich erstellst. Gib zum Beitritt deinen aktuellen Rang an: Deine Anfrage wird an die Verantwortlichen gesendet.", "R5'i yalnızca yeni bir ittifak alanı oluşturuyorsan seç. Mevcut bir ittifaka katılmak için rütbeni gir; isteğin yetkililere gönderilir.", "Выбирай R5, только если создаёшь новое пространство альянса. Для вступления укажи свой ранг: запрос будет отправлен руководству.", "仅在创建新的联盟空间时选择 R5。加入现有联盟时，请填写当前职位，申请将发送给管理人员。", "Scegli R5 solo se stai creando un nuovo spazio alleanza. Per unirti a un'alleanza esistente, indica il tuo grado: la richiesta sarà inviata ai responsabili.", "新しい同盟スペースを作成する場合のみ R5 を選択してください。既存の同盟に参加する場合は現在のランクを入力してください。申請は幹部に送信されます。", "새 연맹 공간을 만들 때만 R5를 선택하세요. 기존 연맹에 가입하려면 현재 직급을 입력하세요. 요청이 운영진에게 전송됩니다."), style = MaterialTheme.typography.bodySmall, color = Color(0xFFFBBF24))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { createAccount = !createAccount; message = null }, enabled = !busy) {
                        Text(if (createAccount) localizedUiText(currentLang, "J'ai déjà un compte", "I already have an account", "Ich habe bereits ein Konto", "Zaten hesabım var", "У меня уже есть аккаунт", "我已有账户", "Ho già un account", "すでにアカウントを持っています", "이미 계정이 있습니다") else localizedUiText(currentLang, "Créer un compte", "Create an account", "Konto erstellen", "Hesap oluştur", "Создать аккаунт", "创建账户", "Crea un account", "アカウントを作成", "계정 만들기"))
                    }
                    Spacer(Modifier.weight(1f))
                    Button(
                        onClick = {
                            scope.launch {
                                busy = true
                                message = null
                                if (createAccount) {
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
                                    session = outcome.session ?: auth.currentSession()
                                    message = outcome.message
                                    isError = false
                                    val activeSession = session
                                    if (activeSession != null) FcmPushManager.syncToken(context)
                                    val savedAlliance = runCatching {
                                        profileJson.decodeFromString<AllianceWorkspace>(
                                            profilePrefs.getString("alliance_workspace", "{}") ?: "{}"
                                        )
                                    }.getOrDefault(AllianceWorkspace())
                                    if (activeSession != null &&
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
                                                message = localizedUiText(currentLang, "Compte connecté. Espace créé : tu es directement R5.", "Account connected. Workspace created: you are now R5.", "Konto verbunden. Bereich erstellt: Du bist jetzt R5.", "Hesap bağlandı. Alan oluşturuldu: artık R5'sin.", "Аккаунт подключён. Пространство создано: теперь вы R5.", "账户已连接。空间已创建：你现在是 R5。", "Account collegato. Spazio creato: ora sei R5.", "アカウントに接続しました。スペースを作成しました。あなたは R5 です。", "계정이 연결되었습니다. 공간이 생성되었으며 이제 R5입니다.")
                                            } else {
                                                message = localizedUiText(currentLang, "Compte connecté. Demande envoyée aux R4/R5 de ${savedAlliance.allianceName}.", "Account connected. Request sent to the R4/R5 officers of ${savedAlliance.allianceName}.", "Konto verbunden. Anfrage an die R4/R5-Offiziere von ${savedAlliance.allianceName} gesendet.", "Hesap bağlandı. ${savedAlliance.allianceName} ittifakının R4/R5 yetkililerine istek gönderildi.", "Аккаунт подключён. Запрос отправлен офицерам R4/R5 альянса ${savedAlliance.allianceName}.", "账户已连接。申请已发送给 ${savedAlliance.allianceName} 联盟的 R4/R5 管理员。", "Account collegato. Richiesta inviata agli ufficiali R4/R5 di ${savedAlliance.allianceName}.", "アカウントに接続しました。${savedAlliance.allianceName} の R4/R5 幹部に申請を送信しました。", "계정이 연결되었습니다. ${savedAlliance.allianceName} 연맹의 R4/R5 운영진에게 가입 요청을 보냈습니다.")
                                            }
                                        }.onFailure {
                                            message = localizedUiText(currentLang, "Compte connecté. Profil conservé ; inscription d'alliance impossible. Vérifie le serveur et le tag.", "Account connected. Profile saved; alliance registration failed. Check the server and alliance tag.", "Konto verbunden. Profil gespeichert; die Allianzregistrierung ist fehlgeschlagen. Prüfe Server und Tag.", "Hesap bağlandı. Profil kaydedildi; ittifak kaydı başarısız. Sunucuyu ve etiketi kontrol et.", "Аккаунт подключён. Профиль сохранён; не удалось зарегистрировать альянс. Проверьте сервер и тег.", "账户已连接。档案已保存；联盟注册失败。请检查服务器和标签。", "Account collegato. Profilo salvato; registrazione dell'alleanza non riuscita. Controlla server e tag.", "アカウントに接続しました。プロフィールは保存されましたが、同盟への登録に失敗しました。サーバーとタグを確認してください。", "계정이 연결되었습니다. 프로필은 저장되었지만 연맹 등록에 실패했습니다. 서버와 태그를 확인하세요.")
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
                            (!createAccount || (signupPlayerName.isNotBlank() && signupServer.isNotBlank() && signupAllianceTag.isNotBlank()))
                    ) {
                        if (busy) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Text(if (createAccount) localizedUiText(currentLang, "S'inscrire", "Sign up", "Registrieren", "Kaydol", "Зарегистрироваться", "注册", "Registrati", "登録", "가입") else localizedUiText(currentLang, "Se connecter", "Sign in", "Anmelden", "Giriş yap", "Войти", "登录", "Accedi", "ログイン", "로그인"))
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
                        Text(localizedUiText(currentLang, "Renvoyer l'e-mail de confirmation", "Resend confirmation email", "Bestätigungs-E-Mail erneut senden", "Onay e-postasını yeniden gönder", "Повторно отправить письмо подтверждения", "重新发送确认邮件", "Invia di nuovo l'e-mail di conferma", "確認メールを再送信", "확인 이메일 다시 보내기"))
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
            title = { Text(localizedUiText(currentLang, "Confirmer la déconnexion", "Confirm sign out", "Abmeldung bestätigen", "Çıkışı onayla", "Подтвердите выход", "确认退出登录", "Conferma disconnessione", "ログアウトを確認", "로그아웃 확인")) },
            text = { Text(localizedUiText(currentLang, "La déconnexion ne supprime pas tes données de jeu enregistrées sur cet appareil. Veux-tu continuer ?", "Signing out does not delete game data saved on this device. Continue?", "Beim Abmelden werden lokal gespeicherte Spieldaten nicht gelöscht. Fortfahren?", "Çıkış yapmak bu cihazdaki oyun verilerini silmez. Devam edilsin mi?", "Выход не удаляет игровые данные на устройстве. Продолжить?", "退出登录不会删除设备上的游戏数据。继续吗？", "La disconnessione non elimina i dati di gioco sul dispositivo. Continuare?", "ログアウトしても、この端末に保存されたゲームデータは削除されません。続行しますか？", "로그아웃해도 이 기기에 저장된 게임 데이터는 삭제되지 않습니다. 계속할까요?")) },
            confirmButton = {
                Button(
                    enabled = !busy,
                    onClick = {
                        scope.launch {
                            busy = true
                            auth.signOut()
                                .onSuccess {
                                    session = null
                                    message = localizedUiText(currentLang, "Déconnexion effectuée.", "Signed out.", "Abgemeldet.", "Oturum kapatıldı.", "Вы вышли из аккаунта.", "已退出登录。", "Disconnessione effettuata.", "ログアウトしました。", "로그아웃했습니다.")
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
                ) { Text(localizedUiText(currentLang, "Confirmer", "Confirm", "Bestätigen", "Onayla", "Подтвердить", "确认", "Conferma", "確認", "확인")) }
            },
            dismissButton = {
                TextButton(enabled = !busy, onClick = { confirmSignOut = false }) {
                    Text(localizedUiText(currentLang, "Annuler", "Cancel", "Abbrechen", "İptal", "Отмена", "取消", "Annulla", "キャンセル", "취소"))
                }
            }
        )
    }
}

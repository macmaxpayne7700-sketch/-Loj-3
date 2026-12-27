package com.landsofjail.assistant.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import com.landsofjail.assistant.data.SupabaseAuthRepository
import com.landsofjail.assistant.data.AllianceAnnouncementTranslation
import com.landsofjail.assistant.data.AllianceAnnouncementTranslationService
import com.landsofjail.assistant.model.AlliancePlayerProfile
import com.landsofjail.assistant.data.SupabaseAuthRepository.AllianceMessage
import com.landsofjail.assistant.data.SupabaseAuthRepository.AllianceJoinRequest
import com.landsofjail.assistant.model.AllianceRank
import com.landsofjail.assistant.model.AllianceWorkspace
import com.landsofjail.assistant.model.AllianceUiPermissions
import com.landsofjail.assistant.model.allianceUiPermissions
import com.landsofjail.assistant.model.AppLanguage
import kotlinx.coroutines.launch
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AllianceScreenRestored(
    language: AppLanguage,
    workspace: AllianceWorkspace,
    heroes: List<com.landsofjail.assistant.model.HeroRecord>,
    robots: List<com.landsofjail.assistant.model.RobotRecord>,
    currentPowerText: String,
    linkedAllianceId: String,
    onLinkedAllianceIdChange: (String) -> Unit,
    onSaveWorkspace: (AllianceWorkspace) -> Unit
) {
    val context = LocalContext.current
    fun tr(fr: String, en: String, de: String, tr: String, ru: String, zh: String, it: String, ja: String, ko: String): String =
        when (language) {
            AppLanguage.FR -> fr
            AppLanguage.EN -> en
            AppLanguage.DE -> de
            AppLanguage.TR -> tr
            AppLanguage.RU -> ru
            AppLanguage.ZH -> zh
            AppLanguage.IT -> it
        }

    val unknownRankLabel = tr("Non renseigné", "Not provided", "Nicht angegeben", "Belirtilmedi", "Не указан", "未填写", "Non indicato", "未設定", "정보 없음")

    val scope = rememberCoroutineScope()
    val cloud = remember(context) { SupabaseAuthRepository(context) }
    val cloudUserId = cloud.currentSession()?.user_id.orEmpty()
    // Manual cloud actions can outlive the composition that launched them.
    // Read the latest identity after each suspension before publishing a result.
    val latestLinkedAllianceId by rememberUpdatedState(linkedAllianceId)
    val latestCloudUserId by rememberUpdatedState(cloudUserId)
    fun isCurrentAllianceRequest(allianceId: String, userId: String): Boolean =
        isAllianceRequestIdentityCurrent(
            expectedAllianceId = allianceId,
            expectedUserId = userId,
            currentAllianceId = latestLinkedAllianceId,
            currentUserId = cloud.currentSession()?.user_id.orEmpty()
        ) && latestCloudUserId == userId
    var server by remember(workspace.server) { mutableStateOf(workspace.server) }
    var alliance by remember(workspace.allianceName) { mutableStateOf(workspace.allianceName) }
    var player by remember(workspace.ownProfile.playerName) { mutableStateOf(workspace.ownProfile.playerName) }
    var rank by remember(workspace.ownProfile.rank) { mutableStateOf(workspace.ownProfile.rank) }
    var memberName by remember { mutableStateOf("") }
    var memberPower by remember { mutableStateOf("") }
    var memberRank by remember { mutableStateOf<AllianceRank?>(null) }
    var expanded by remember { mutableStateOf(false) }

    var inviteInput by remember { mutableStateOf("") }
    var inviteCode by remember { mutableStateOf("") }
    var cloudStatus by remember { mutableStateOf(tr("Espace local prêt. Connecte ton compte et lie l’alliance pour synchroniser le roster.", "Local space ready. Connect your account and link the alliance to sync the roster.", "Lokaler Bereich bereit. Verbinde dein Konto und verknüpfe die Allianz, um den Kader zu synchronisieren.", "Yerel alan hazır. Kadroyu eşitlemek için hesabını bağla ve ittifakı ilişkilendir.", "Локальное пространство готово. Подключи аккаунт и привяжи альянс для синхронизации состава.", "本地空间已就绪。连接账号并关联联盟以同步名单。", "Spazio locale pronto. Collega il tuo account e l’alleanza per sincronizzare il roster.", "ローカルスペースの準備完了。アカウントを接続し、同盟をリンクして名簿を同期してください。", "로컬 공간이 준비되었습니다. 계정을 연결하고 연맹을 연결해 명단을 동기화하세요。")) }
    var cloudBusy by remember { mutableStateOf(false) }
    var cloudInitialLoading by remember { mutableStateOf(false) }
    var cloudRank by remember { mutableStateOf<String?>(null) }
    var cloudMembers by remember { mutableStateOf<List<AlliancePlayerProfile>>(emptyList()) }
    var profileVerifications by remember { mutableStateOf<List<SupabaseAuthRepository.AllianceProfileVerification>>(emptyList()) }
    var memberNotifications by remember { mutableStateOf<List<SupabaseAuthRepository.AllianceMemberNotification>>(emptyList()) }
    var messages by remember { mutableStateOf<List<AllianceMessage>>(emptyList()) }
    var announcementTranslations by remember { mutableStateOf<Map<String, AllianceAnnouncementTranslation>>(emptyMap()) }
    var pendingRequests by remember { mutableStateOf<List<AllianceJoinRequest>>(emptyList()) }
    var announcementTitle by remember { mutableStateOf("") }
    var announcementBody by remember { mutableStateOf("") }
    var announcementCategory by remember { mutableStateOf("general") }
    var announcementPinned by remember { mutableStateOf(false) }
    var announcementSendToAll by remember { mutableStateOf(false) }
    var permissions by remember { mutableStateOf(AllianceUiPermissions()) }
    var messageToDelete by remember { mutableStateOf<AllianceMessage?>(null) }
    var myMemberships by remember { mutableStateOf<List<SupabaseAuthRepository.AllianceMembership>>(emptyList()) }
    var myMembershipsLoaded by remember { mutableStateOf(false) }
    var myJoinRequests by remember { mutableStateOf<List<SupabaseAuthRepository.MyAllianceJoinRequest>>(emptyList()) }
    var requestedRank by remember { mutableStateOf<AllianceRank?>(null) }
    var requestedRankExpanded by remember { mutableStateOf(false) }
    var actionStatus by remember { mutableStateOf("") }

    fun buildOwnProfile(): AlliancePlayerProfile = AlliancePlayerProfile(
        id = workspace.ownProfile.id,
        playerName = player.trim(),
        server = server.trim(),
        allianceName = alliance.trim(),
        rank = rank,
        powerText = currentPowerText,
        heroSkillSummary = heroes.joinToString("\n") { it.nom },
        robotSummary = robots.joinToString(", ") { it.nom }
    )

    fun persist(members: List<AlliancePlayerProfile> = workspace.members) {
        val own = buildOwnProfile()
        onSaveWorkspace(workspace.copy(server = server.trim(), allianceName = alliance.trim(), ownProfile = own, members = members))
    }

    suspend fun refreshMyAllianceData() {
        val requestAllianceId = latestLinkedAllianceId
        val requestUserId = latestCloudUserId
        val membershipsResult = cloud.fetchMyAllianceMemberships()
        if (!isCurrentAllianceRequest(requestAllianceId, requestUserId)) return
        membershipsResult.onSuccess {
            myMemberships = it
            myMembershipsLoaded = true
            cloudStatus = if (it.isEmpty()) tr("Aucune adhésion cloud existante trouvée.", "No existing cloud memberships found.", "Keine bestehenden Cloud-Mitgliedschaften gefunden.", "Mevcut bulut ittifak üyeliği bulunamadı.", "Существующие облачные членства не найдены.", "未找到现有云端联盟成员关系。", "Nessuna appartenenza cloud esistente trovata.", "既存のクラウド同盟メンバーシップはありません。", "기존 클라우드 연맹 가입 정보를 찾을 수 없습니다.") else tr("${it.size} adhésion(s) cloud récupérée(s).", "${it.size} cloud membership(s) retrieved.", "${it.size} Cloud-Mitgliedschaft(en) abgerufen.", "${it.size} bulut ittifak üyeliği alındı.", "Получено облачных членств: ${it.size}.", "已获取 ${it.size} 个云端联盟成员关系。", "Recuperate ${it.size} appartenenze cloud.", "クラウドの所属情報を${it.size}件取得しました。", "클라우드 연맹 가입 정보 ${it.size}개를 가져왔습니다.")
        }.onFailure {
            myMembershipsLoaded = false
            cloudStatus = it.message ?: tr("Impossible de récupérer les adhésions du compte.", "Unable to retrieve account memberships.", "Kontomitgliedschaften konnten nicht abgerufen werden.", "Hesap üyelikleri alınamadı.", "Не удалось получить членство аккаунта.", "无法获取账号联盟成员关系。", "Impossibile recuperare le appartenenze dell’account.", "アカウントの所属情報を取得できません。", "계정 가입 정보를 가져오지 못했습니다.")
        }
        val requestsResult = cloud.fetchMyAllianceJoinRequests()
        if (!isCurrentAllianceRequest(requestAllianceId, requestUserId)) return
        requestsResult.onSuccess { myJoinRequests = it }
    }

    LaunchedEffect(language, messages, memberNotifications) {
        announcementTranslations = emptyMap()
        messages.forEach { message ->
            currentCoroutineContext().ensureActive()
            val translated = AllianceAnnouncementTranslationService.translate(
                message.title, message.body, language
            )
            announcementTranslations = announcementTranslations + ("message:${message.id}" to translated)
        }
        memberNotifications.forEach { notification ->
            currentCoroutineContext().ensureActive()
            val translated = AllianceAnnouncementTranslationService.translate(
                notification.title, notification.body, language
            )
            announcementTranslations = announcementTranslations + ("notification:${notification.id}" to translated)
        }
    }

    LaunchedEffect(linkedAllianceId, cloudUserId) {
        cloudInitialLoading = true
        try {
        // Compose cancels this effect when the linked alliance/account changes.
        // Re-check cancellation immediately after each repository call before applying its result.
        suspend fun <T> guardedFetch(block: suspend () -> T): T {
            val result = block()
            currentCoroutineContext().ensureActive()
            return result
        }
        val allianceId = linkedAllianceId
        // Never keep management privileges or another alliance's data while changing links.
        cloudRank = null
        permissions = AllianceUiPermissions()
        messageToDelete = null
        announcementPinned = false
        inviteCode = ""
        myMemberships = emptyList()
        myMembershipsLoaded = false
        myJoinRequests = emptyList()
        cloudMembers = emptyList()
        messages = emptyList()
        pendingRequests = emptyList()
        profileVerifications = emptyList()
        memberNotifications = emptyList()
        if (allianceId.isBlank()) {
            guardedFetch { cloud.fetchMyAllianceMemberships() }
                .onSuccess {
                    myMemberships = it
                    myMembershipsLoaded = true
                    cloudStatus = if (it.isEmpty()) {
                        tr("Aucune adhésion cloud existante trouvée.", "No existing cloud memberships found.", "Keine bestehenden Cloud-Mitgliedschaften gefunden.", "Mevcut bulut ittifak üyeliği bulunamadı.", "Существующие облачные членства не найдены.", "未找到现有云端联盟成员关系。", "Nessuna appartenenza cloud esistente trovata.", "既存のクラウド同盟メンバーシップはありません。", "기존 클라우드 연맹 가입 정보를 찾을 수 없습니다.")
                    } else {
                        tr("${it.size} adhésion(s) cloud récupérée(s).", "${it.size} cloud membership(s) retrieved.", "${it.size} Cloud-Mitgliedschaft(en) abgerufen.", "${it.size} bulut ittifak üyeliği alındı.", "Получено облачных членств: ${it.size}.", "已获取 ${it.size} 个云端联盟成员关系。", "Recuperate ${it.size} appartenenze cloud.", "クラウドの所属情報を${it.size}件取得しました。", "클라우드 연맹 가입 정보 ${it.size}개를 가져왔습니다.")
                    }
                }
                .onFailure {
                    myMembershipsLoaded = false
                    cloudStatus = it.message ?: tr("Impossible de récupérer les adhésions du compte.", "Unable to retrieve account memberships.", "Kontomitgliedschaften konnten nicht abgerufen werden.", "Hesap üyelikleri alınamadı.", "Не удалось получить членство аккаунта.", "无法获取账号联盟成员关系。", "Impossibile recuperare le appartenenze dell’account.", "アカウントの所属情報を取得できません。", "계정 가입 정보를 가져오지 못했습니다.")
                }
            guardedFetch { cloud.fetchMyAllianceJoinRequests() }.onSuccess { myJoinRequests = it }
        } else {
            // A ZIP restore carries only this non-secret alliance identifier, never auth tokens.
            guardedFetch { cloud.fetchMyAllianceRank(allianceId) }
                .onSuccess { rank ->
                    cloudRank = rank
                    permissions = allianceUiPermissions(rank, cloud.isAppDeveloper().getOrDefault(false))
                    if (!permissions.canManageMessages) announcementPinned = false
                    if (permissions.canManageAlliance) {
                        guardedFetch { cloud.fetchAllianceMessages(allianceId) }.onSuccess { messages = it }
                        guardedFetch { cloud.fetchPendingAllianceJoinRequests(allianceId) }.onSuccess { pendingRequests = it }
                        guardedFetch { cloud.fetchAllianceProfileVerifications(allianceId) }.onSuccess { profileVerifications = it }
                    }
                }
                .onFailure {
                    cloudRank = null
                    permissions = AllianceUiPermissions()
                    cloudStatus = it.message ?: tr("Impossible de vérifier le rang de cette alliance.", "Unable to verify this alliance rank.", "Der Rang dieser Allianz kann nicht überprüft werden.", "Bu ittifakın rütbesi doğrulanamadı.", "Не удалось проверить ранг этого альянса.", "无法验证该联盟的职位。", "Impossibile verificare il grado di questa alleanza.", "この同盟のランクを確認できません。", "이 연맹의 직급을 확인할 수 없습니다.")
                }
            guardedFetch { cloud.fetchAllianceRoster(allianceId) }.onSuccess { cloudMembers = it }
            guardedFetch { cloud.fetchAllianceMemberNotifications(allianceId) }.onSuccess { memberNotifications = it }
        }
        } finally {
            cloudInitialLoading = false
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            NordicPanelCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(tr("ESPACE ALLIANCE", "ALLIANCE SPACE", "ALLIANZBEREICH", "İTTİFAK ALANI", "ПРОСТРАНСТВО АЛЬЯНСА", "联盟空间", "SPAZIO ALLEANZA", "同盟スペース", "연맹 공간"), style = MaterialTheme.typography.titleLarge)
                    OutlinedTextField(server, { server = it.filter(Char::isDigit).take(6) }, label = { Text(tr("Serveur", "Server", "Server", "Sunucu", "Сервер", "服务器", "Server", "サーバー", "서버")) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(alliance, { alliance = it.take(12) }, label = { Text(tr("Nom de l’alliance", "Alliance name", "Allianzname", "İttifak adı", "Название альянса", "联盟名称", "Nome dell’alleanza", "同盟名", "연맹 이름")) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(player, { player = it.take(40) }, label = { Text(tr("Ton pseudo", "Your player name", "Dein Spielername", "Oyuncu adın", "Твоё имя игрока", "你的玩家昵称", "Il tuo nome giocatore", "プレイヤー名", "플레이어 이름")) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { expanded = true }) { Text(tr("Rang du profil local : ${rank?.name ?: unknownRankLabel} ▾", "Local profile rank: ${rank?.name ?: unknownRankLabel} ▾", "Lokaler Profilrang: ${rank?.name ?: unknownRankLabel} ▾", "Yerel profil rütbesi: ${rank?.name ?: unknownRankLabel} ▾", "Локальный ранг профиля: ${rank?.name ?: unknownRankLabel} ▾", "本地档案职位：${rank?.name ?: unknownRankLabel} ▾", "Grado del profilo locale: ${rank?.name ?: unknownRankLabel} ▾", "ローカルプロフィールのランク：${rank?.name ?: unknownRankLabel} ▾", "로컬 프로필 직급: ${rank?.name ?: unknownRankLabel} ▾")) }
                        DropdownMenu(expanded, { expanded = false }) {
                            AllianceRank.entries.forEach { value ->
                                DropdownMenuItem(text = { Text(value.labelFor(language)) }, onClick = { rank = value; expanded = false })
                            }
                        }
                    }
                    Button(onClick = { persist() }, modifier = Modifier.fillMaxWidth()) { Text(tr("Enregistrer mon profil Alliance (local)", "Save my alliance profile (local)", "Mein Allianzprofil speichern (lokal)", "İttifak profilimi kaydet (yerel)", "Сохранить профиль альянса (локально)", "保存我的联盟档案（本地）", "Salva il mio profilo alleanza (locale)", "同盟プロフィールを保存（端末内）", "연맹 프로필 저장(로컬)")) }
                    OutlinedButton(
                        enabled = !cloudBusy && player.isNotBlank(),
                        onClick = {
                            val own = buildOwnProfile()
                            onSaveWorkspace(workspace.copy(
                                server = server.trim(),
                                allianceName = alliance.trim(),
                                ownProfile = own
                            ))
                            scope.launch {
                                cloudBusy = true
                                val requestAllianceId = linkedAllianceId
                                val requestUserId = cloudUserId
                                val syncResult = cloud.syncPlayerProfile(own, heroes)
                                if (!isCurrentAllianceRequest(requestAllianceId, requestUserId)) {
                                    cloudBusy = false
                                    return@launch
                                }
                                syncResult.onSuccess {
                                    cloudStatus = tr("Profil joueur synchronisé dans le compte cloud. Les responsables autorisés pourront le voir dans le roster.", "Player profile synced to the cloud account. Authorized leaders can see it in the roster.", "Spielerprofil mit dem Cloud-Konto synchronisiert. Berechtigte Leiter können es im Kader sehen.", "Oyuncu profili bulut hesabıyla eşitlendi. Yetkili liderler profili kadroda görebilir.", "Профиль игрока синхронизирован с облачным аккаунтом. Уполномоченные руководители увидят его в составе.", "玩家档案已同步到云端账号。获授权的管理者可在名单中查看。", "Profilo giocatore sincronizzato con l’account cloud. I responsabili autorizzati potranno vederlo nel roster.", "プレイヤープロフィールをクラウドアカウントと同期しました。権限のあるリーダーは名簿で確認できます。", "플레이어 프로필이 클라우드 계정과 동기화되었습니다. 권한이 있는 운영진이 명단에서 볼 수 있습니다.")
                                    if (linkedAllianceId.isNotBlank()) {
                                        val rosterResult = cloud.fetchAllianceRoster(requestAllianceId)
                                        if (isCurrentAllianceRequest(requestAllianceId, requestUserId)) {
                                            rosterResult.onSuccess { cloudMembers = it }
                                        }
                                    }
                                }.onFailure {
                                    cloudStatus = it.message ?: tr("Synchronisation du profil joueur impossible.", "Unable to sync player profile.", "Spielerprofil konnte nicht synchronisiert werden.", "Oyuncu profili eşitlenemedi.", "Не удалось синхронизировать профиль игрока.", "无法同步玩家档案。", "Impossibile sincronizzare il profilo giocatore.", "プレイヤープロフィールを同期できません。", "플레이어 프로필을 동기화할 수 없습니다.")
                                }
                                cloudBusy = false
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(tr("Synchroniser mon profil avec le roster cloud", "Sync my profile with the cloud roster", "Mein Profil mit dem Cloud-Kader synchronisieren", "Profilimi bulut kadrosuyla eşitle", "Синхронизировать профиль с облачным составом", "将我的档案同步到云端名单", "Sincronizza il profilo con il roster cloud", "プロフィールをクラウド名簿と同期", "프로필을 클라우드 명단과 동기화")) }
                }
            }
        }
        item {
            NordicPanelCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(tr("Roster local · ${workspace.members.size} membre(s)", "Local roster · ${workspace.members.size} member(s)", "Lokaler Kader · ${workspace.members.size} Mitglied(er)", "Yerel kadro · ${workspace.members.size} üye", "Локальный состав · ${workspace.members.size} участн.", "本地名单 · ${workspace.members.size} 名成员", "Roster locale · ${workspace.members.size} membri", "ローカル名簿 · ${workspace.members.size} 人", "로컬 명단 · ${workspace.members.size}명"), style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(memberName, { memberName = it.take(40) }, label = { Text(tr("Pseudo du membre", "Member nickname", "Mitgliedsname", "Üye takma adı", "Ник участника", "成员昵称", "Nickname del membro", "メンバー名", "회원 닉네임")) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(memberPower, { memberPower = it.take(32) }, label = { Text(tr("Puissance", "Power", "Stärke", "Güç", "Мощь", "战力", "Potenza", "戦力", "전투력")) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    var memberMenu by remember { mutableStateOf(false) }
                    TextButton(onClick = { memberMenu = true }) { Text(tr("Rang à attribuer : ${memberRank?.name ?: unknownRankLabel} ▾", "Rank to assign: ${memberRank?.name ?: unknownRankLabel} ▾", "Zu vergebender Rang: ${memberRank?.name ?: unknownRankLabel} ▾", "Verilecek rütbe: ${memberRank?.name ?: unknownRankLabel} ▾", "Назначаемый ранг: ${memberRank?.name ?: unknownRankLabel} ▾", "要分配的职位：${memberRank?.name ?: unknownRankLabel} ▾", "Grado da assegnare: ${memberRank?.name ?: unknownRankLabel} ▾", "割り当てるランク：${memberRank?.name ?: unknownRankLabel} ▾", "지정할 직급: ${memberRank?.name ?: unknownRankLabel} ▾")) }
                    DropdownMenu(memberMenu, { memberMenu = false }) {
                        AllianceRank.entries.forEach { value -> DropdownMenuItem(text = { Text(value.labelFor(language)) }, onClick = { memberRank = value; memberMenu = false }) }
                    }
                    Button(enabled = memberName.isNotBlank() && memberRank != null, onClick = {
                        if (memberName.isNotBlank() && memberRank != null) {
                            val updated = workspace.members + AlliancePlayerProfile(
                                id = UUID.randomUUID().toString(),
                                playerName = memberName.trim(), server = server.trim(),
                                allianceName = alliance.trim(), rank = memberRank, powerText = memberPower.trim()
                            )
                            persist(updated)
                            memberName = ""; memberPower = ""; memberRank = null
                        }
                    }, modifier = Modifier.fillMaxWidth()) { Text(tr("Ajouter au roster", "Add to roster", "Zum Kader hinzufügen", "Kadroya ekle", "Добавить в состав", "添加到名单", "Aggiungi al roster", "名簿に追加", "명단에 추가")) }
                }
            }
        }
        items(workspace.members, key = { it.id }) { member ->
            NordicPanelCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(member.playerName, style = MaterialTheme.typography.titleMedium)
                    Text("${member.rank?.name ?: unknownRankLabel} · ${member.powerText.ifBlank { tr("Puissance non renseignée", "Power not provided", "Stärke nicht angegeben", "Güç belirtilmedi", "Мощь не указана", "未填写战力", "Potenza non indicata", "戦力未入力", "전투력 정보 없음") }}")
                    Text("${member.server} · ${member.allianceName}", style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = { persist(workspace.members.filterNot { it.id == member.id }) }) { Text(tr("Retirer du roster local", "Remove from local roster", "Aus lokaler Mitgliederliste entfernen", "Yerel listeden kaldır", "Удалить из локального списка", "从本地成员列表移除", "Rimuovi dall’elenco locale", "ローカル名簿から削除", "로컬 명단에서 제거")) }
                }
            }
        }
        item {
            NordicPanelCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(tr("Lier l’alliance au cloud", "Link alliance to cloud", "Allianz mit der Cloud verknüpfen", "İttifakı buluta bağla", "Связать альянс с облаком", "将联盟关联到云端", "Collega l’alleanza al cloud", "同盟をクラウドにリンク", "연맹을 클라우드에 연결"), style = MaterialTheme.typography.titleMedium)
                    if (linkedAllianceId.isBlank()) {
                        OutlinedButton(enabled = !cloudBusy && !cloudInitialLoading, onClick = {
                            scope.launch {
                                cloudBusy = true
                                refreshMyAllianceData()
                                cloudBusy = false
                            }
                        }, modifier = Modifier.fillMaxWidth()) { Text(tr("Récupérer mes adhésions et demandes cloud", "Retrieve my cloud memberships and requests", "Meine Cloud-Mitgliedschaften und Anfragen abrufen", "Bulut üyeliklerimi ve isteklerimi al", "Получить мои облачные членства и заявки", "获取我的云端联盟成员关系和申请", "Recupera le mie appartenenze e richieste cloud", "クラウドの所属情報と申請を取得", "내 클라우드 가입 및 요청 가져오기")) }

                        if (!myMembershipsLoaded) {
                            Text(tr("Connecte ton compte dans Paramètres, puis récupère les adhésions cloud.", "Connect your account in Settings, then retrieve your cloud memberships.", "Verbinde dein Konto in den Einstellungen und rufe anschließend deine Cloud-Mitgliedschaften ab.", "Ayarlar bölümünden hesabını bağla, ardından bulut üyeliklerini al.", "Подключите аккаунт в настройках, затем загрузите облачные членства.", "先在设置中连接账号，再获取云端联盟成员关系。", "Collega il tuo account nelle Impostazioni, poi recupera le appartenenze cloud.", "設定でアカウントを接続してから、クラウドの所属情報を取得してください。", "설정에서 계정을 연결한 다음 클라우드 가입 정보를 가져오세요."), style = MaterialTheme.typography.bodySmall)
                        } else if (myMemberships.isNotEmpty()) {
                            Text(tr("Adhésions déjà enregistrées pour ce compte :", "Memberships already saved for this account:", "Für dieses Konto bereits gespeicherte Mitgliedschaften:", "Bu hesap için zaten kaydedilmiş üyelikler:", "Членства, уже сохранённые для этого аккаунта:", "此账号已保存的联盟成员关系：", "Appartenenze già salvate per questo account:", "このアカウントに保存済みの所属情報：", "이 계정에 이미 저장된 가입 정보:"), style = MaterialTheme.typography.titleSmall)
                            if (myMemberships.size > 1) {
                                Text(tr("Plusieurs adhésions sont présentes. Le compte peut en lier une à la fois ; vérifie laquelle est active en jeu.", "Multiple memberships exist. The account can link one at a time; check which one is active in the game.", "Es bestehen mehrere Mitgliedschaften. Das Konto kann jeweils nur eine verknüpfen; prüfe, welche im Spiel aktiv ist.", "Birden fazla üyelik var. Hesap aynı anda yalnızca birini bağlayabilir; oyunda hangisinin etkin olduğunu kontrol et.", "Обнаружено несколько членств. Аккаунт может привязать только одно; проверь, какое активно в игре.", "存在多个联盟成员关系。账号一次只能关联一个；请确认游戏中哪个处于启用状态。", "Sono presenti più appartenenze. L’account può collegarne una alla volta; verifica quale è attiva nel gioco.", "複数の所属情報があります。アカウントがリンクできるのは一度に1つです。ゲーム内で有効なものを確認してください。", "여러 가입 정보가 있습니다. 계정은 한 번에 하나만 연결할 수 있으니 게임에서 활성화된 항목을 확인하세요。"), style = MaterialTheme.typography.bodySmall)
                            }
                            myMemberships.forEach { membership ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(tr("Alliance ${membership.allianceId.take(8)}… · ${membership.rank ?: unknownRankLabel}", "Alliance ${membership.allianceId.take(8)}… · ${membership.rank ?: unknownRankLabel}", "Allianz ${membership.allianceId.take(8)}… · ${membership.rank ?: unknownRankLabel}", "İttifak ${membership.allianceId.take(8)}… · ${membership.rank ?: unknownRankLabel}", "Альянс ${membership.allianceId.take(8)}… · ${membership.rank ?: unknownRankLabel}", "联盟 ${membership.allianceId.take(8)}… · ${membership.rank ?: unknownRankLabel}", "Alleanza ${membership.allianceId.take(8)}… · ${membership.rank ?: unknownRankLabel}", "同盟 ${membership.allianceId.take(8)}… · ${membership.rank ?: unknownRankLabel}", "연맹 ${membership.allianceId.take(8)}… · ${membership.rank ?: unknownRankLabel}"))
                                        Text(tr("Adhésion cloud confirmée", "Cloud membership confirmed", "Cloud-Mitgliedschaft bestätigt", "Bulut üyeliği doğrulandı", "Облачное членство подтверждено", "云端联盟成员关系已确认", "Appartenenza cloud confermata", "クラウドの所属を確認しました", "클라우드 가입 확인됨"), style = MaterialTheme.typography.bodySmall)
                                    }
                                    Button(enabled = !cloudBusy, onClick = {
                                        onLinkedAllianceIdChange(membership.allianceId)
                                        cloudStatus = tr("Alliance existante reliée.", "Existing alliance linked.", "Bestehende Allianz verknüpft.", "Mevcut ittifak bağlandı.", "Существующий альянс привязан.", "已关联现有联盟。", "Alleanza esistente collegata.", "既存の同盟をリンクしました。", "기존 연맹이 연결되었습니다.")
                                    }) { Text(tr("Lier", "Link", "Verknüpfen", "Bağla", "Привязать", "关联", "Collega", "リンク", "연결")) }
                                }
                            }
                            Text(tr("Pour éviter une double adhésion, la création ou la demande d’une autre alliance est masquée tant qu’une adhésion existe.", "To prevent duplicate membership, creating or requesting another alliance is hidden while a membership exists.", "Um doppelte Mitgliedschaften zu vermeiden, ist das Erstellen oder Beantragen einer weiteren Allianz ausgeblendet, solange eine Mitgliedschaft besteht.", "Çift üyeliği önlemek için mevcut bir üyelik varken başka bir ittifak oluşturma veya katılma isteği seçeneği gizlenir.", "Чтобы избежать двойного членства, создание или запрос вступления в другой альянс скрыты, пока существует действующее членство.", "为避免重复加入，只要已有联盟成员关系，就会隐藏创建或申请加入其他联盟的选项。", "Per evitare doppie appartenenze, la creazione o la richiesta di un’altra alleanza è nascosta finché esiste un’appartenenza.", "二重所属を防ぐため、所属情報がある間は別の同盟の作成・参加申請を非表示にします。", "중복 가입을 방지하기 위해 가입 정보가 있으면 다른 연맹 생성 또는 가입 요청이 숨겨집니다."), style = MaterialTheme.typography.bodySmall)
                        } else {
                            Button(enabled = !cloudBusy && requestedRank != null && server.matches(Regex("\\d{1,6}")) && alliance.trim().isNotEmpty(), onClick = {
                                scope.launch {
                                    cloudBusy = true
                                    val requestAllianceId = linkedAllianceId
                                    val requestUserId = cloudUserId
                                    val createResult = cloud.createAlliance(server, alliance)
                                    if (!isCurrentAllianceRequest(requestAllianceId, requestUserId)) { cloudBusy = false; return@launch }
                                    createResult.onSuccess { newId ->
                                        onLinkedAllianceIdChange(newId)
                                        cloudStatus = tr("Alliance créée. Ton compte est R5.", "Alliance created. Your account is R5.", "Allianz erstellt. Dein Konto ist R5.", "İttifak oluşturuldu. Hesabın R5.", "Альянс создан. Твой аккаунт имеет ранг R5.", "联盟已创建。你的账号职位为 R5。", "Alleanza creata. Il tuo account è R5.", "同盟を作成しました。あなたのアカウントはR5です。", "연맹이 생성되었습니다. 계정 직급은 R5입니다.")
                                    }.onFailure { cloudStatus = it.message ?: tr("Création impossible.", "Creation failed.", "Erstellung fehlgeschlagen.", "Oluşturulamadı.", "Не удалось создать.", "创建失败。", "Creazione non riuscita.", "作成できませんでした。", "생성하지 못했습니다.") }
                                    cloudBusy = false
                                }
                            }, modifier = Modifier.fillMaxWidth()) { Text(tr("Créer cette alliance dans le cloud", "Create this alliance in the cloud", "Diese Allianz in der Cloud erstellen", "Bu ittifakı bulutta oluştur", "Создать этот альянс в облаке", "在云端创建此联盟", "Crea questa alleanza nel cloud", "この同盟をクラウドに作成", "이 연맹을 클라우드에 만들기")) }

                            OutlinedTextField(inviteInput, { inviteInput = it.take(256) }, label = { Text(tr("Code d’invitation reçu", "Received invitation code", "Erhaltener Einladungscode", "Alınan davet kodu", "Полученный код приглашения", "收到的邀请码", "Codice invito ricevuto", "受け取った招待コード", "받은 초대 코드")) }, modifier = Modifier.fillMaxWidth())
                            OutlinedButton(enabled = !cloudBusy && inviteInput.isNotBlank(), onClick = {
                                scope.launch {
                                    cloudBusy = true
                                    val requestAllianceId = linkedAllianceId
                                    val requestUserId = cloudUserId
                                    val acceptResult = cloud.acceptAllianceInvite(inviteInput)
                                    if (!isCurrentAllianceRequest(requestAllianceId, requestUserId)) { cloudBusy = false; return@launch }
                                    acceptResult.onSuccess { newId ->
                                        onLinkedAllianceIdChange(newId)
                                        inviteInput = ""
                                        cloudStatus = tr("Invitation acceptée. Alliance liée.", "Invitation accepted. Alliance linked.", "Einladung angenommen. Allianz verknüpft.", "Davet kabul edildi. İttifak bağlandı.", "Приглашение принято. Альянс привязан.", "邀请已接受。联盟已关联。", "Invito accettato. Alleanza collegata.", "招待を承認し、同盟をリンクしました。", "초대를 수락하고 연맹을 연결했습니다.")
                                    }.onFailure { cloudStatus = it.message ?: tr("Invitation refusée.", "Invitation declined.", "Einladung abgelehnt.", "Davet reddedildi.", "Приглашение отклонено.", "邀请已拒绝。", "Invito rifiutato.", "招待を拒否しました。", "초대를 거절했습니다.") }
                                    cloudBusy = false
                                }
                            }, modifier = Modifier.fillMaxWidth()) { Text(tr("Rejoindre avec ce code", "Join with this code", "Mit diesem Code beitreten", "Bu kodla katıl", "Вступить по этому коду", "使用此代码加入", "Unisciti con questo codice", "このコードで参加", "이 코드로 가입")) }

                            Text(tr("Demander à rejoindre une alliance existante", "Request to join an existing alliance", "Beitritt zu einer bestehenden Allianz beantragen", "Mevcut bir ittifaka katılma isteği gönder", "Запросить вступление в существующий альянс", "申请加入现有联盟", "Richiedi di entrare in un’alleanza esistente", "既存の同盟への参加を申請", "기존 연맹 가입 요청"), style = MaterialTheme.typography.titleSmall)
                            ExposedDropdownMenuBox(
                                expanded = requestedRankExpanded,
                                onExpandedChange = { requestedRankExpanded = it }
                            ) {
                                OutlinedTextField(
                                    value = requestedRank?.labelFor(language) ?: unknownRankLabel,
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text(tr("Rang souhaité", "Desired rank", "Gewünschter Rang", "İstenen rütbe", "Желаемый ранг", "期望职位", "Grado desiderato", "希望するランク", "희망 직급")) },
                                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = requestedRankExpanded) },
                                    modifier = Modifier.menuAnchor().fillMaxWidth()
                                )
                                ExposedDropdownMenu(expanded = requestedRankExpanded, onDismissRequest = { requestedRankExpanded = false }) {
                                    AllianceRank.entries.forEach { value ->
                                        DropdownMenuItem(
                                            text = { Text(value.labelFor(language)) },
                                            onClick = { requestedRank = value; requestedRankExpanded = false }
                                        )
                                    }
                                }
                            }
                            Text(tr("Le rang demandé reste soumis à validation. Une demande R5 peut être approuvée comme R4 ; seul le R5 actuel peut transférer le rôle.", "The requested rank is subject to approval. An R5 request may be approved as R4; only the current R5 can transfer the role.", "Der gewünschte Rang muss genehmigt werden. Ein R5-Antrag kann als R4 genehmigt werden; nur der aktuelle R5 kann die Rolle übertragen.", "İstenen rütbe onaya tabidir. R5 isteği R4 olarak onaylanabilir; rolü yalnızca mevcut R5 devredebilir.", "Запрошенный ранг требует одобрения. Заявка на R5 может быть одобрена как R4; передать роль может только текущий R5.", "申请的职位须经批准。R5 申请可能按 R4 批准；只有当前 R5 可以转让该职位。", "Il grado richiesto è soggetto ad approvazione. Una richiesta R5 può essere approvata come R4; solo l’attuale R5 può trasferire il ruolo.", "希望ランクは承認が必要です。R5申請がR4として承認される場合があります。役職を移譲できるのは現在のR5のみです。", "요청한 직급은 승인 대상입니다. R5 요청이 R4로 승인될 수 있으며, 역할 이전은 현재 R5만 할 수 있습니다."), style = MaterialTheme.typography.bodySmall)
                            Button(
                                enabled = !cloudBusy && server.matches(Regex("\\d{1,6}")) &&
                                    alliance.trim().isNotEmpty() && player.trim().isNotEmpty() &&
                                    myJoinRequests.none { request ->
                                        request.status == "pending" ||
                                            (request.status == "approved" && myMemberships.none { it.allianceId == request.allianceId })
                                    },
                                onClick = {
                                    scope.launch {
                                        cloudBusy = true
                                        val requestAllianceId = linkedAllianceId
                                        val requestUserId = cloudUserId
                                        val submitResult = cloud.submitAllianceJoinRequest(server, alliance, player, requestedRank?.name ?: "")
                                        if (!isCurrentAllianceRequest(requestAllianceId, requestUserId)) { cloudBusy = false; return@launch }
                                        submitResult.onSuccess {
                                            cloudStatus = tr("Demande envoyée. Elle attend la validation d’un R4/R5.", "Request sent. It is awaiting approval from an R4/R5.", "Anfrage gesendet. Sie wartet auf die Genehmigung durch R4/R5.", "İstek gönderildi. R4/R5 onayı bekleniyor.", "Заявка отправлена. Ожидается одобрение R4/R5.", "申请已发送，等待 R4/R5 审批。", "Richiesta inviata. In attesa dell’approvazione di un R4/R5.", "申請を送信しました。R4/R5の承認待ちです。", "요청을 보냈습니다. R4/R5의 승인을 기다리는 중입니다.")
                                            val requestsResult = cloud.fetchMyAllianceJoinRequests()
                                            if (isCurrentAllianceRequest(requestAllianceId, requestUserId)) {
                                                requestsResult.onSuccess { myJoinRequests = it }
                                            }
                                        }.onFailure { cloudStatus = it.message ?: tr("Demande impossible.", "Request failed.", "Anfrage fehlgeschlagen.", "İstek başarısız.", "Не удалось отправить заявку.", "申请失败。", "Richiesta non riuscita.", "申請できませんでした。", "요청에 실패했습니다.") }
                                        cloudBusy = false
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text(tr("Demander à rejoindre", "Request to join", "Beitritt beantragen", "Katılma isteği gönder", "Запросить вступление", "申请加入", "Richiedi di entrare", "参加を申請", "가입 요청")) }
                        }

                        if (myJoinRequests.isNotEmpty()) {
                            Text(tr("Mes demandes d’adhésion", "My membership requests", "Meine Beitrittsanfragen", "Katılma isteklerim", "Мои заявки на вступление", "我的加入申请", "Le mie richieste di adesione", "参加申請", "가입 신청"))
                            myJoinRequests.forEach { request ->
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    "${request.playerName} · ${request.requestedRank ?: unknownRankLabel} · " +
                                        when (request.status) {
                                            "approved" -> tr("Approuvée — actualise tes adhésions pour la lier.", "Approved — refresh your memberships to link it.", "Genehmigt — aktualisiere deine Mitgliedschaften, um sie zu verknüpfen.", "Onaylandı — bağlamak için üyeliklerini yenile.", "Одобрено — обновите список членств, чтобы привязать альянс.", "已批准——刷新成员关系列表以关联该联盟。", "Approvata — aggiorna le appartenenze per collegarla.", "承認済み — 所属情報を更新してリンクしてください。", "승인됨 — 연결하려면 가입 정보를 새로고침하세요.")
                                            "rejected" -> tr("Refusée", "Rejected", "Abgelehnt", "Reddedildi", "Отклонено", "已拒绝", "Rifiutata", "却下", "거부됨")
                                            else -> tr("En attente de validation", "Awaiting approval", "Wartet auf Genehmigung", "Onay bekleniyor", "Ожидает одобрения", "等待批准", "In attesa di approvazione", "承認待ち", "승인 대기 중")
                                        },
                                    style = MaterialTheme.typography.bodySmall
                                )
                                if (request.status == "pending") {
                                    OutlinedButton(
                                        enabled = !cloudBusy,
                                        onClick = {
                                            scope.launch {
                                                cloudBusy = true
                                                val requestAllianceId = linkedAllianceId
                                                val requestUserId = cloudUserId
                                                val cancelResult = cloud.cancelMyAllianceJoinRequest(request.id)
                                                if (!isCurrentAllianceRequest(requestAllianceId, requestUserId)) { cloudBusy = false; return@launch }
                                                cancelResult.onSuccess { cancelled ->
                                                    cloudStatus = if (cancelled) {
                                                        tr("Demande annulée.", "Request cancelled.", "Anfrage storniert.", "İstek iptal edildi.", "Заявка отменена.", "申请已取消。", "Richiesta annullata.", "申請を取り消しました。", "요청이 취소되었습니다.")
                                                    } else {
                                                        tr("Cette demande n'est plus en attente.", "This request is no longer pending.", "Diese Anfrage ist nicht mehr offen.", "Bu istek artık beklemede değil.", "Эта заявка больше не ожидает рассмотрения.", "此申请已不再处于待处理状态。", "Questa richiesta non è più in attesa.", "この申請は保留中ではありません。", "이 요청은 더 이상 대기 중이 아닙니다.")
                                                    }
                                                    val requestsResult = cloud.fetchMyAllianceJoinRequests()
                                                    if (isCurrentAllianceRequest(requestAllianceId, requestUserId)) {
                                                        requestsResult.onSuccess { myJoinRequests = it }
                                                    }
                                                }.onFailure {
                                                    cloudStatus = it.message ?: tr("Annulation impossible.", "Unable to cancel request.", "Anfrage kann nicht storniert werden.", "İstek iptal edilemedi.", "Не удалось отменить заявку.", "无法取消申请。", "Impossibile annullare la richiesta.", "申請を取り消せません。", "요청을 취소할 수 없습니다.")
                                                }
                                                cloudBusy = false
                                            }
                                        }
                                    ) { Text(tr("Annuler ma demande", "Cancel my request", "Meine Anfrage stornieren", "İsteğimi iptal et", "Отменить заявку", "取消我的申请", "Annulla la mia richiesta", "申請を取り消す", "내 요청 취소")) }
                                }
                                }
                            }
                        }
                    } else {
                        Text(tr("Identifiant cloud lié : $linkedAllianceId", "Linked cloud ID: $linkedAllianceId", "Verknüpfte Cloud-ID: $linkedAllianceId", "Bağlı bulut kimliği: $linkedAllianceId", "Привязанный облачный ID: $linkedAllianceId", "已关联的云端 ID：$linkedAllianceId", "ID cloud collegato: $linkedAllianceId", "リンク済みクラウドID：$linkedAllianceId", "연결된 클라우드 ID: $linkedAllianceId"), style = MaterialTheme.typography.bodySmall)
                        if (permissions.canManageAlliance) {
                            Button(enabled = !cloudBusy, onClick = {
                                scope.launch {
                                    cloudBusy = true
                                    val requestAllianceId = linkedAllianceId
                                    val requestUserId = cloudUserId
                                    val inviteResult = cloud.createAllianceInvite(requestAllianceId, 105)
                                    if (!isCurrentAllianceRequest(requestAllianceId, requestUserId)) { cloudBusy = false; return@launch }
                                    inviteResult.onSuccess {
                                        inviteCode = it
                                        cloudStatus = tr("Code d’invitation créé.", "Invitation code created.", "Einladungscode erstellt.", "Davet kodu oluşturuldu.", "Код приглашения создан.", "邀请代码已创建。", "Codice invito creato.", "招待コードを作成しました。", "초대 코드가 생성되었습니다.")
                                    }.onFailure { cloudStatus = it.message ?: tr("Création du code impossible.", "Unable to create the code.", "Code konnte nicht erstellt werden.", "Kod oluşturulamadı.", "Не удалось создать код.", "无法创建代码。", "Impossibile creare il codice.", "コードを作成できません。", "코드를 생성할 수 없습니다.") }
                                    cloudBusy = false
                                }
                            }, modifier = Modifier.fillMaxWidth()) { Text(tr("Générer un code d’invitation (105 membres max.)", "Generate invitation code (max. 105 members)", "Einladungscode erstellen (max. 105 Mitglieder)", "Davet kodu oluştur (en fazla 105 üye)", "Создать код приглашения (макс. 105 участников)", "生成邀请码（最多 105 名成员）", "Genera codice invito (massimo 105 membri)", "招待コードを生成（最大105人）", "초대 코드 생성(최대 105명)")) }
                        } else {
                            Text(tr("La création d’invitations est réservée aux rangs R4/R5 confirmés par le serveur.", "Creating invitations is restricted to server-confirmed R4/R5 ranks.", "Einladungen können nur von serverseitig bestätigten R4/R5-Rängen erstellt werden.", "Davet oluşturma, sunucu tarafından doğrulanmış R4/R5 rütbeleriyle sınırlıdır.", "Создавать приглашения могут только подтверждённые сервером ранги R4/R5.", "只有经服务器确认的 R4/R5 职位才能创建邀请。", "La creazione di inviti è riservata ai gradi R4/R5 confermati dal server.", "招待を作成できるのはサーバーで確認されたR4/R5のみです。", "초대 생성은 서버에서 확인된 R4/R5 직급만 가능합니다."), style = MaterialTheme.typography.bodySmall)
                        }
                        if (inviteCode.isNotBlank()) {
                            OutlinedTextField(inviteCode, {}, readOnly = true, label = { Text(tr("Code à partager", "Code to share", "Zu teilender Code", "Paylaşılacak kod", "Код для отправки", "要分享的代码", "Codice da condividere", "共有するコード", "공유할 코드")) }, modifier = Modifier.fillMaxWidth())
                        }
                    }
                    Text(cloudStatus, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        item {
            NordicPanelCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(tr("Annonces de l’alliance", "Alliance announcements", "Allianzankündigungen", "İttifak duyuruları", "Объявления альянса", "联盟公告", "Annunci dell’alleanza", "同盟のお知らせ", "연맹 공지"), style = MaterialTheme.typography.titleMedium)
                    Text(actionStatus, style = MaterialTheme.typography.bodySmall)
                    if (permissions.canManageAlliance) {
                        OutlinedTextField(announcementTitle, { announcementTitle = it }, label = { Text(tr("Titre", "Title", "Titel", "Başlık", "Заголовок", "标题", "Titolo", "タイトル", "제목")) }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(announcementBody, { announcementBody = it }, label = { Text(tr("Message", "Message", "Nachricht", "Mesaj", "Сообщение", "消息", "Messaggio", "メッセージ", "메시지")) }, modifier = Modifier.fillMaxWidth(), minLines = 3)
                        OutlinedButton(onClick = { announcementCategory = if (announcementCategory == "general") "event" else "general" }) {
                            Text(tr("Catégorie : $announcementCategory", "Category: $announcementCategory", "Kategorie: $announcementCategory", "Kategori: $announcementCategory", "Категория: $announcementCategory", "类别：$announcementCategory", "Categoria: $announcementCategory", "カテゴリ：$announcementCategory", "카테고리: $announcementCategory"))
                        }
                        if (permissions.canManageMessages) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Checkbox(announcementPinned, { announcementPinned = it })
                                Text(tr("Épingler l’annonce", "Pin announcement", "Ankündigung anheften", "Duyuruyu sabitle", "Закрепить объявление", "置顶公告", "Fissa annuncio", "お知らせを固定", "공지 고정"))
                            }
                        } else {
                            Text(tr("L’épinglage est réservé au R5 (ou au développeur autorisé).", "Pinning is reserved for R5 (or an authorized developer).", "Anheften ist R5 (oder einem autorisierten Entwickler) vorbehalten.", "Sabitleme yalnızca R5 (veya yetkili geliştirici) içindir.", "Закрепление доступно только R5 (или уполномоченному разработчику).", "仅 R5（或获授权的开发者）可以置顶。", "Il fissaggio è riservato a R5 (o a uno sviluppatore autorizzato).", "固定できるのはR5（または許可された開発者）のみです。", "고정은 R5(또는 승인된 개발자)만 할 수 있습니다。"), style = MaterialTheme.typography.bodySmall)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Checkbox(announcementSendToAll, { announcementSendToAll = it })
                            Text(tr("Créer une notification pour toute l’alliance", "Create a notification for the entire alliance", "Eine Benachrichtigung für die gesamte Allianz erstellen", "Tüm ittifak için bildirim oluştur", "Создать уведомление для всего альянса", "为整个联盟创建通知", "Crea una notifica per tutta l’alleanza", "同盟全体への通知を作成", "연맹 전체에 알림 만들기"))
                        }
                        Button(enabled = !cloudBusy && announcementTitle.isNotBlank() && announcementBody.isNotBlank(),
                            onClick = {
                                scope.launch {
                                    cloudBusy = true
                                    val allianceId = linkedAllianceId
                                val requestUserId = cloudUserId
                                    val sendPush = announcementSendToAll
                                    val postResult = cloud.postAllianceAnnouncement(
                                        allianceId, announcementTitle, announcementBody,
                                        announcementCategory, announcementPinned && permissions.canManageMessages, sendPush
                                    )
                                    if (!isCurrentAllianceRequest(allianceId, requestUserId)) { cloudBusy = false; return@launch }
                                    postResult.onSuccess { messageId ->
                                        announcementTitle = ""; announcementBody = ""; announcementPinned = false; announcementSendToAll = false; announcementCategory = "general"
                                        actionStatus = if (sendPush) tr("Annonce publiée. Envoi des notifications push…", "Announcement published. Sending push notifications…", "Ankündigung veröffentlicht. Push-Benachrichtigungen werden gesendet…", "Duyuru yayımlandı. Anlık bildirimler gönderiliyor…", "Объявление опубликовано. Отправка push-уведомлений…", "公告已发布。正在发送推送通知…", "Annuncio pubblicato. Invio delle notifiche push…", "お知らせを公開しました。プッシュ通知を送信中…", "공지사항이 게시되었습니다. 푸시 알림을 보내는 중…") else tr("Annonce publiée.", "Announcement published.", "Ankündigung veröffentlicht.", "Duyuru yayımlandı.", "Объявление опубликовано.", "公告已发布。", "Annuncio pubblicato.", "お知らせを公開しました。", "공지사항이 게시되었습니다.")
                                        if (sendPush && isCurrentAllianceRequest(allianceId, requestUserId)) {
                                             val pushResult = cloud.sendAlliancePush(messageId)
                                             if (!isCurrentAllianceRequest(allianceId, requestUserId)) { cloudBusy = false; return@launch }
                                             pushResult
                                                .onSuccess { actionStatus = tr("Annonce publiée et notifications push envoyées.", "Announcement published and push notifications sent.", "Ankündigung veröffentlicht und Push-Benachrichtigungen gesendet.", "Duyuru yayımlandı ve anlık bildirimler gönderildi.", "Объявление опубликовано, push-уведомления отправлены.", "公告已发布，推送通知已发送。", "Annuncio pubblicato e notifiche push inviate.", "お知らせを公開し、プッシュ通知を送信しました。", "공지사항이 게시되었고 푸시 알림이 전송되었습니다.") }
                                                .onFailure { actionStatus = "Annonce publiée, mais notifications push non envoyées : ${it.message ?: tr("service non configuré", "service not configured", "Dienst nicht konfiguriert", "hizmet yapılandırılmadı", "сервис не настроен", "服务未配置", "servizio non configurato", "サービスが設定されていません", "서비스가 설정되지 않았습니다")}" }
                                        }
                                        val messagesResult = cloud.fetchAllianceMessages(allianceId)
                                        if (!isCurrentAllianceRequest(allianceId, requestUserId)) { cloudBusy = false; return@launch }
                                        messagesResult.onSuccess { messages = it }
                                    }.onFailure { actionStatus = it.message ?: tr("Publication impossible.", "Unable to publish.", "Veröffentlichung fehlgeschlagen.", "Yayımlanamadı.", "Не удалось опубликовать.", "无法发布。", "Impossibile pubblicare.", "公開できませんでした。", "게시하지 못했습니다.") }
                                    cloudBusy = false
                                }
                            }, modifier = Modifier.fillMaxWidth()) { Text(tr("Publier l’annonce", "Publish announcement", "Ankündigung veröffentlichen", "Duyuruyu yayınla", "Опубликовать объявление", "发布公告", "Pubblica annuncio", "お知らせを公開", "공지 게시")) }
                    } else {
                        Text(tr("Publication réservée aux rangs R4/R5 confirmés par le serveur.", "Posting is restricted to server-confirmed R4/R5 ranks.", "Veröffentlichen ist serverseitig bestätigten Rängen R4/R5 vorbehalten.", "Paylaşım yalnızca sunucu tarafından doğrulanmış R4/R5 rütbelerine açıktır.", "Публикация доступна только подтверждённым сервером рангам R4/R5.", "仅服务器确认的 R4/R5 职位可以发布。", "La pubblicazione è riservata ai gradi R4/R5 confermati dal server.", "投稿できるのはサーバーで確認されたR4/R5ランクのみです。", "게시 권한은 서버에서 확인된 R4/R5 직급에만 있습니다。"))
                    }
                    if (!permissions.canManageAlliance) {
                        Text(tr("Les annonces réservées aux officiers ne sont pas visibles ici. Les messages diffusés à toute l’alliance apparaissent dans les notifications ci-dessous.", "Officer-only announcements are not visible here. Messages sent to the whole alliance appear in the notifications below.", "Nur für Offiziere bestimmte Ankündigungen sind hier nicht sichtbar. Nachrichten an die gesamte Allianz erscheinen in den Benachrichtigungen unten.", "Yalnızca subaylara yönelik duyurular burada görünmez. Tüm ittifaka gönderilen mesajlar aşağıdaki bildirimlerde görünür.", "Объявления только для офицеров здесь не отображаются. Сообщения для всего альянса появятся в уведомлениях ниже.", "此处不会显示仅限官员的公告。发送给整个联盟的消息会显示在下方通知中。", "Gli annunci riservati agli ufficiali non sono visibili qui. I messaggi inviati a tutta l’alleanza appaiono nelle notifiche qui sotto.", "将校限定のお知らせはここには表示されません。同盟全体へのメッセージは下の通知に表示されます。", "장교 전용 공지는 여기에 표시되지 않습니다. 연맹 전체에 보낸 메시지는 아래 알림에 표시됩니다。"), style = MaterialTheme.typography.bodySmall)
                    }
                    messages.forEach { message ->
                        NordicPanelCard(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                val translated = announcementTranslations["message:${message.id}"]
                                Text(translated?.displayTitle ?: message.title, style = MaterialTheme.typography.titleSmall)
                                Text(translated?.displayBody ?: message.body)
                                Text(tr("${message.authorName} · ${message.createdAt.take(10)} · ${message.category}", "${message.authorName} · ${message.createdAt.take(10)} · ${message.category}", "${message.authorName} · ${message.createdAt.take(10)} · ${message.category}", "${message.authorName} · ${message.createdAt.take(10)} · ${message.category}", "${message.authorName} · ${message.createdAt.take(10)} · ${message.category}", "${message.authorName} · ${message.createdAt.take(10)} · ${message.category}", "${message.authorName} · ${message.createdAt.take(10)} · ${message.category}", "${message.authorName} · ${message.createdAt.take(10)} · ${message.category}", "${message.authorName} · ${message.createdAt.take(10)} · ${message.category}"), style = MaterialTheme.typography.bodySmall)
                                if (message.isPinned) Text(tr("Annonce épinglée", "Pinned announcement", "Angeheftete Ankündigung", "Sabitlenmiş duyuru", "Закреплённое объявление", "已置顶公告", "Annuncio fissato", "固定されたお知らせ", "고정된 공지"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                if (permissions.canManageMessages) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        TextButton(enabled = !cloudBusy, onClick = {
                                            scope.launch {
                                                cloudBusy = true
                                                val requestAllianceId = linkedAllianceId
                                                 val requestUserId = cloudUserId
                                                 val pinResult = cloud.setAllianceMessagePinned(message.id, !message.isPinned)
                                                 if (!isCurrentAllianceRequest(requestAllianceId, requestUserId)) { cloudBusy = false; return@launch }
                                                 pinResult.onSuccess {
                                                    actionStatus = if (message.isPinned) tr("Annonce désépinglée.", "Announcement unpinned.", "Ankündigung nicht mehr angeheftet.", "Duyurunun sabitlemesi kaldırıldı.", "Закрепление объявления снято.", "公告已取消置顶。", "Annuncio rimosso dai fissati.", "お知らせの固定を解除しました。", "공지사항 고정이 해제되었습니다.") else tr("Annonce épinglée.", "Announcement pinned.", "Ankündigung angeheftet.", "Duyuru sabitlendi.", "Объявление закреплено.", "公告已置顶。", "Annuncio fissato.", "お知らせを固定しました。", "공지사항이 고정되었습니다.")
                                                    val messagesResult = cloud.fetchAllianceMessages(requestAllianceId)
                                                     if (isCurrentAllianceRequest(requestAllianceId, requestUserId)) {
                                                         messagesResult.onSuccess { messages = it }
                                                     }
                                                }.onFailure { actionStatus = it.message ?: tr("Modification de l’épinglage impossible.", "Unable to change pin status.", "Anheftstatus konnte nicht geändert werden.", "Sabitleme durumu değiştirilemedi.", "Не удалось изменить закрепление.", "无法更改置顶状态。", "Impossibile modificare il fissaggio.", "固定状態を変更できません。", "고정 상태를 변경할 수 없습니다.") }
                                                cloudBusy = false
                                            }
                                        }) { Text(if (message.isPinned) tr("Désépingler", "Unpin", "Anheftung lösen", "Sabitlemeyi kaldır", "Открепить", "取消置顶", "Rimuovi fissaggio", "固定を解除", "고정 해제") else tr("Épingler", "Pin", "Anheften", "Sabitle", "Закрепить", "置顶", "Fissa", "固定", "고정")) }
                                        TextButton(enabled = !cloudBusy, onClick = { messageToDelete = message }) { Text(tr("Supprimer", "Delete", "Löschen", "Sil", "Удалить", "删除", "Elimina", "削除", "삭제")) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        item {
            if (permissions.canManageAlliance) {
                NordicPanelCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(tr("Demandes d’adhésion · R4/R5", "Membership requests · R4/R5", "Beitrittsanfragen · R4/R5", "Katılma istekleri · R4/R5", "Заявки на вступление · R4/R5", "加入申请 · R4/R5", "Richieste di adesione · R4/R5", "参加申請 · R4/R5", "가입 신청 · R4/R5"), style = MaterialTheme.typography.titleMedium)
                    Text(tr("${pendingRequests.size} demande(s) en attente", "${pendingRequests.size} pending request(s)", "${pendingRequests.size} ausstehende Anfrage(n)", "Bekleyen istek sayısı: ${pendingRequests.size}", "Заявок ожидает: ${pendingRequests.size}", "待处理申请：${pendingRequests.size}", "${pendingRequests.size} richiesta/e in attesa", "保留中の申請：${pendingRequests.size}件", "대기 중인 요청 ${pendingRequests.size}건"))
                    if (!permissions.canManageAlliance) Text(tr("Validation réservée aux rangs R4/R5 confirmés par le serveur.", "Approval is restricted to server-confirmed R4/R5 ranks.", "Die Genehmigung ist serverseitig bestätigten Rängen R4/R5 vorbehalten.", "Onay yalnızca sunucu tarafından doğrulanmış R4/R5 rütbelerine açıktır.", "Одобрение доступно только подтверждённым сервером рангам R4/R5.", "仅服务器确认的 R4/R5 职位可以审批。", "L’approvazione è riservata ai gradi R4/R5 confermati dal server.", "承認できるのはサーバーで確認されたR4/R5ランクのみです。", "승인은 서버에서 확인된 R4/R5 직급만 할 수 있습니다。"), style = MaterialTheme.typography.bodySmall)
                    pendingRequests.forEach { request ->
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Column(Modifier.weight(1f)) {
                                Text(request.playerName)
                                Text(tr("Rang demandé : ${request.requestedRank ?: unknownRankLabel}", "Requested rank: ${request.requestedRank ?: unknownRankLabel}", "Gewünschter Rang: ${request.requestedRank ?: unknownRankLabel}", "İstenen rütbe: ${request.requestedRank ?: unknownRankLabel}", "Запрошенный ранг: ${request.requestedRank ?: unknownRankLabel}", "申请职位：${request.requestedRank ?: unknownRankLabel}", "Grado richiesto: ${request.requestedRank ?: unknownRankLabel}", "希望ランク：${request.requestedRank ?: unknownRankLabel}", "요청 직급: ${request.requestedRank ?: unknownRankLabel}"), style = MaterialTheme.typography.bodySmall)
                            }
                            if (permissions.canManageAlliance) {
                                TextButton(enabled = !cloudBusy && request.requestedRank != null, onClick = {
                                    scope.launch {
                                        val requestedRank = request.requestedRank ?: return@launch
                                        cloudBusy = true
                                        val approvedRank = if (requestedRank == "R5") "R4" else requestedRank
                                        val requestAllianceId = linkedAllianceId
                                         val requestUserId = cloudUserId
                                         val approveResult = cloud.reviewAllianceJoinRequest(request.id, true, approvedRank)
                                         if (!isCurrentAllianceRequest(requestAllianceId, requestUserId)) { cloudBusy = false; return@launch }
                                         approveResult.onSuccess {
                                            pendingRequests = pendingRequests.filterNot { it.id == request.id }
                                            actionStatus = tr("Demande acceptée avec le rang $approvedRank.", "Request approved with the rank $approvedRank.", "Anfrage mit dem Rang $approvedRank angenommen.", "$approvedRank rütbesiyle istek kabul edildi.", "Заявка одобрена с рангом $approvedRank.", "已批准申请，职位为 $approvedRank。", "Richiesta approvata con il grado $approvedRank.", "ランク${approvedRank}で申請を承認しました。", "$approvedRank 직급으로 요청을 승인했습니다.")
                                            val rosterResult = cloud.fetchAllianceRoster(requestAllianceId)
                                             if (isCurrentAllianceRequest(requestAllianceId, requestUserId)) rosterResult.onSuccess { cloudMembers = it }
                                            val verificationsResult = cloud.fetchAllianceProfileVerifications(requestAllianceId)
                                             if (isCurrentAllianceRequest(requestAllianceId, requestUserId)) verificationsResult.onSuccess { profileVerifications = it }
                                        }.onFailure { actionStatus = it.message ?: tr("Validation impossible.", "Approval failed.", "Genehmigung fehlgeschlagen.", "Onaylanamadı.", "Не удалось подтвердить.", "审批失败。", "Approvazione non riuscita.", "承認できませんでした。", "승인하지 못했습니다.") }
                                        cloudBusy = false
                                    }
                                }) { Text(tr("Accepter", "Accept", "Annehmen", "Kabul et", "Принять", "接受", "Accetta", "承認", "수락")) }
                                TextButton(enabled = !cloudBusy, onClick = {
                                    scope.launch {
                                        cloudBusy = true
                                        val requestAllianceId = linkedAllianceId
                                         val requestUserId = cloudUserId
                                         val rejectResult = cloud.reviewAllianceJoinRequest(request.id, false, "")
                                         if (!isCurrentAllianceRequest(requestAllianceId, requestUserId)) { cloudBusy = false; return@launch }
                                         rejectResult.onSuccess {
                                            pendingRequests = pendingRequests.filterNot { it.id == request.id }
                                            actionStatus = tr("Demande refusée.", "Request declined.", "Anfrage abgelehnt.", "İstek reddedildi.", "Заявка отклонена.", "申请已拒绝。", "Richiesta rifiutata.", "申請を拒否しました。", "요청이 거부되었습니다.")
                                        }.onFailure { actionStatus = it.message ?: tr("Refus impossible.", "Unable to decline request.", "Anfrage konnte nicht abgelehnt werden.", "İstek reddedilemedi.", "Не удалось отклонить заявку.", "无法拒绝申请。", "Impossibile rifiutare la richiesta.", "申請を拒否できません。", "요청을 거부할 수 없습니다.") }
                                        cloudBusy = false
                                    }
                                }) { Text(tr("Refuser", "Decline", "Ablehnen", "Reddet", "Отклонить", "拒绝", "Rifiuta", "拒否", "거절")) }
                            }
                        }
                    }
                    OutlinedButton(enabled = !cloudBusy && !cloudInitialLoading, onClick = {
                        scope.launch {
                            cloudBusy = true
                            val allianceId = linkedAllianceId
                            val requestUserId = cloudUserId
                            val requestsResult = cloud.fetchPendingAllianceJoinRequests(allianceId)
                            if (isCurrentAllianceRequest(allianceId, requestUserId)) {
                                requestsResult.onSuccess { pendingRequests = it }
                                    .onFailure { actionStatus = it.message ?: tr("Chargement impossible.", "Unable to load.", "Laden fehlgeschlagen.", "Yüklenemedi.", "Не удалось загрузить.", "无法加载。", "Impossibile caricare.", "読み込めませんでした。", "불러오지 못했습니다.") }
                            }
                            cloudBusy = false
                        }
                    }) { Text(tr("Actualiser les demandes", "Refresh requests", "Anfragen aktualisieren", "İstekleri yenile", "Обновить заявки", "刷新申请", "Aggiorna richieste", "申請を更新", "신청 새로고침")) }
                    }
                }
            }
        }
        item {
            NordicPanelCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(tr("Synchronisation cloud", "Cloud sync", "Cloud-Synchronisierung", "Bulut eşitleme", "Облачная синхронизация", "云同步", "Sincronizzazione cloud", "クラウド同期", "클라우드 동기화"), style = MaterialTheme.typography.titleMedium)
                    Text(cloudStatus, style = MaterialTheme.typography.bodySmall)
                    OutlinedButton(
                        enabled = !cloudBusy && !cloudInitialLoading,
                        onClick = {
                            scope.launch {
                                cloudBusy = true
                                val allianceId = linkedAllianceId
                                val requestUserId = cloudUserId
                                if (allianceId.isBlank()) {
                                    cloudStatus = tr("Aucune alliance cloud liée. Le roster local reste disponible.", "No cloud alliance is linked. The local roster remains available.", "Keine Cloud-Allianz verknüpft. Die lokale Mitgliederliste bleibt verfügbar.", "Bağlı bir bulut ittifakı yok. Yerel üye listesi kullanılabilir durumda.", "Облачный альянс не привязан. Локальный список участников доступен.", "未关联云端联盟。本地成员列表仍可使用。", "Nessuna alleanza cloud collegata. L’elenco locale dei membri resta disponibile.", "クラウド同盟がリンクされていません。ローカルメンバー一覧は引き続き利用できます。", "연결된 클라우드 연맹이 없습니다. 로컬 명단은 계속 사용할 수 있습니다.")
                                } else {
                                    val rankResult = cloud.fetchMyAllianceRank(allianceId)
                                    if (!isCurrentAllianceRequest(allianceId, requestUserId)) {
                                        cloudBusy = false
                                        return@launch
                                    }
                                    rankResult.onSuccess {
                                        cloudRank = it
                                        permissions = allianceUiPermissions(it, cloud.isAppDeveloper().getOrDefault(false))
                                        if (!permissions.canManageMessages) announcementPinned = false
                                        messageToDelete = null
                                    }.onFailure {
                                        cloudRank = null
                                        permissions = AllianceUiPermissions()
                                        cloudStatus = it.message ?: tr("Lecture du rang cloud impossible.", "Unable to load the cloud rank.", "Cloud-Rang konnte nicht geladen werden.", "Bulut rütbesi yüklenemedi.", "Не удалось загрузить облачный ранг.", "无法读取云端职位。", "Impossibile leggere il grado cloud.", "クラウドの役職を読み込めませんでした。", "클라우드 직급을 불러오지 못했습니다.")
                                    }
                                    val rosterResult = cloud.fetchAllianceRoster(allianceId)
                                    if (!isCurrentAllianceRequest(allianceId, requestUserId)) {
                                        cloudBusy = false
                                        return@launch
                                    }
                                    rosterResult.onSuccess { fetched ->
                                        cloudMembers = fetched
                                        cloudStatus = tr("${fetched.size} membre(s) récupéré(s) depuis le cloud. Les données locales ne sont pas écrasées.", "${fetched.size} member(s) retrieved from the cloud. Local data was not overwritten.", "${fetched.size} Mitglied(er) aus der Cloud abgerufen. Lokale Daten wurden nicht überschrieben.", "Buluttan ${fetched.size} üye alındı. Yerel verilerin üzerine yazılmadı.", "Из облака получено участников: ${fetched.size}. Локальные данные не перезаписаны.", "已从云端获取 ${fetched.size} 名成员。本地数据未被覆盖。", "Recuperati ${fetched.size} membri dal cloud. I dati locali non sono stati sovrascritti.", "クラウドからメンバーを${fetched.size}人取得しました。ローカルデータは上書きされていません。", "클라우드에서 회원 ${fetched.size}명을 가져왔습니다. 로컬 데이터는 덮어쓰지 않았습니다.")
                                    }.onFailure { cloudStatus = it.message ?: tr("Lecture du roster cloud impossible.", "Unable to load the cloud roster.", "Cloud-Mitgliederliste konnte nicht geladen werden.", "Bulut üye listesi yüklenemedi.", "Не удалось загрузить облачный список участников.", "无法读取云端成员列表。", "Impossibile leggere l’elenco membri cloud.", "クラウドのメンバー一覧を読み込めませんでした。", "클라우드 회원 명단을 불러오지 못했습니다.") }
                                    if (permissions.canManageAlliance) {
                                        val messagesResult = cloud.fetchAllianceMessages(allianceId)
                                        if (!isCurrentAllianceRequest(allianceId, requestUserId)) { cloudBusy = false; return@launch }
                                        messagesResult.onSuccess { messages = it }
                                            .onFailure { cloudStatus = it.message ?: tr("Lecture des annonces impossible.", "Unable to load announcements.", "Ankündigungen konnten nicht geladen werden.", "Duyurular yüklenemedi.", "Не удалось загрузить объявления.", "无法读取公告。", "Impossibile leggere gli annunci.", "お知らせを読み込めませんでした。", "공지사항을 불러오지 못했습니다.") }
                                        val requestsResult = cloud.fetchPendingAllianceJoinRequests(allianceId)
                                        if (!isCurrentAllianceRequest(allianceId, requestUserId)) { cloudBusy = false; return@launch }
                                        requestsResult.onSuccess { pendingRequests = it }
                                            .onFailure { cloudStatus = it.message ?: tr("Lecture des demandes impossible.", "Unable to load requests.", "Anfragen konnten nicht geladen werden.", "İstekler yüklenemedi.", "Не удалось загрузить заявки.", "无法读取申请。", "Impossibile leggere le richieste.", "申請を読み込めませんでした。", "요청을 불러오지 못했습니다.") }
                                        val verificationsResult = cloud.fetchAllianceProfileVerifications(allianceId)
                                        if (!isCurrentAllianceRequest(allianceId, requestUserId)) { cloudBusy = false; return@launch }
                                        verificationsResult.onSuccess { profileVerifications = it }
                                            .onFailure { cloudStatus = it.message ?: tr("Lecture des vérifications impossible.", "Unable to load verifications.", "Überprüfungen konnten nicht geladen werden.", "Doğrulamalar yüklenemedi.", "Не удалось загрузить проверки.", "无法读取验证信息。", "Impossibile leggere le verifiche.", "確認情報を読み込めませんでした。", "확인 정보를 불러오지 못했습니다.") }
                                    } else {
                                        messages = emptyList()
                                        pendingRequests = emptyList()
                                        profileVerifications = emptyList()
                                    }
                                    val notificationsResult = cloud.fetchAllianceMemberNotifications(allianceId)
                                    if (!isCurrentAllianceRequest(allianceId, requestUserId)) { cloudBusy = false; return@launch }
                                    notificationsResult.onSuccess { memberNotifications = it }
                                        .onFailure { cloudStatus = it.message ?: tr("Lecture des notifications impossible.", "Unable to load notifications.", "Benachrichtigungen konnten nicht geladen werden.", "Bildirimler yüklenemedi.", "Не удалось загрузить уведомления.", "无法读取通知。", "Impossibile leggere le notifiche.", "通知を読み込めませんでした。", "알림을 불러오지 못했습니다.") }
                                }
                                cloudBusy = false
                            }
                        }
                    ) { Text(if (cloudBusy) tr("Synchronisation…", "Syncing…", "Synchronisierung…", "Eşitleniyor…", "Синхронизация…", "正在同步…", "Sincronizzazione…", "同期中…", "동기화 중…") else tr("Actualiser depuis le cloud", "Refresh from cloud", "Aus der Cloud aktualisieren", "Buluttan yenile", "Обновить из облака", "从云端刷新", "Aggiorna dal cloud", "クラウドから更新", "클라우드에서 새로고침")) }
                    cloudRank?.let { Text(tr("Rang cloud confirmé : $it", "Confirmed cloud rank: $it", "Bestätigter Cloud-Rang: $it", "Onaylanan bulut rütbesi: $it", "Подтверждённый облачный ранг: $it", "已确认的云端职位：$it", "Grado cloud confermato: $it", "確認済みクラウド役職：$it", "확인된 클라우드 직급: $it")) }
                    cloudMembers.forEach { member ->
                        var rankMenuOpen by remember(member.id) { mutableStateOf(false) }
                        var selectedRank by remember(member.id, member.rank) { mutableStateOf(member.rank) }
                        NordicPanelCard(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text(member.playerName, style = MaterialTheme.typography.titleSmall)
                                Text("${member.rank?.name ?: unknownRankLabel} · ${member.powerText}")
                                if (permissions.canManageRanks && member.rank == null) {
                                    Text(unknownRankLabel + " — " + tr("gestion désactivée", "management disabled", "Verwaltung deaktiviert", "yönetim devre dışı", "управление отключено", "管理已停用", "gestione disattivata", "管理は無効", "관리가 비활성화됨"), style = MaterialTheme.typography.bodySmall)
                                }
                                if (permissions.canManageRanks && member.rank != null) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        TextButton(onClick = { rankMenuOpen = true }) { Text(tr("Rang : ${selectedRank?.name ?: unknownRankLabel} ▾", "Rank: ${selectedRank?.name ?: unknownRankLabel} ▾", "Rang: ${selectedRank?.name ?: unknownRankLabel} ▾", "Rütbe: ${selectedRank?.name ?: unknownRankLabel} ▾", "Ранг: ${selectedRank?.name ?: unknownRankLabel} ▾", "职位：${selectedRank?.name ?: unknownRankLabel} ▾", "Grado: ${selectedRank?.name ?: unknownRankLabel} ▾", "ランク：${selectedRank?.name ?: unknownRankLabel} ▾", "직급: ${selectedRank?.name ?: unknownRankLabel} ▾")) }
                                        DropdownMenu(rankMenuOpen, { rankMenuOpen = false }) {
                                            AllianceRank.entries.filter { it != AllianceRank.R5 }.forEach { value ->
                                                DropdownMenuItem(text = { Text(value.labelFor(language)) }, onClick = { selectedRank = value; rankMenuOpen = false })
                                            }
                                        }
                                        OutlinedButton(enabled = !cloudBusy && selectedRank != null && selectedRank != AllianceRank.R5 && selectedRank != member.rank,
                                            onClick = {
                                                scope.launch {
                                                    cloudBusy = true
                                                    val requestAllianceId = linkedAllianceId
                                                    val requestUserId = cloudUserId
                                                    val rankChangeResult = cloud.setAllianceMemberRank(requestAllianceId, member.id, selectedRank?.name ?: "")
                                                    if (!isCurrentAllianceRequest(requestAllianceId, requestUserId)) { cloudBusy = false; return@launch }
                                                    rankChangeResult.onSuccess {
                                                        actionStatus = tr("Rang de ${member.playerName} modifié.", "Rank changed for ${member.playerName}.", "Rang von ${member.playerName} geändert.", "${member.playerName} oyuncusunun rütbesi değiştirildi.", "Ранг игрока ${member.playerName} изменён.", "已更改 ${member.playerName} 的职位。", "Grado di ${member.playerName} modificato.", "${member.playerName}のランクを変更しました。", "${member.playerName} 플레이어의 직급을 변경했습니다.")
                                                        val rosterResult = cloud.fetchAllianceRoster(requestAllianceId)
                                                        if (isCurrentAllianceRequest(requestAllianceId, requestUserId)) {
                                                            rosterResult.onSuccess { cloudMembers = it }
                                                        }
                                                    }.onFailure { actionStatus = it.message ?: tr("Modification du rang impossible.", "Unable to change the rank.", "Rang konnte nicht geändert werden.", "Rütbe değiştirilemedi.", "Не удалось изменить ранг.", "无法更改职位。", "Impossibile modificare il grado.", "ランクを変更できませんでした。", "직급을 변경하지 못했습니다.") }
                                                    cloudBusy = false
                                                }
                                            }) { Text(tr("Appliquer", "Apply", "Anwenden", "Uygula", "Применить", "应用", "Applica", "適用", "적용")) }
                                        if (cloudRank == "R5" && permissions.canManageRanks && member.rank == AllianceRank.R4) {
                                            TextButton(enabled = !cloudBusy && member.rank != AllianceRank.R5, onClick = {
                                                scope.launch {
                                                    cloudBusy = true
                                                    val requestAllianceId = linkedAllianceId
                                                    val requestUserId = cloudUserId
                                                    val transferResult = cloud.transferAllianceR5(requestAllianceId, member.id)
                                                    if (!isCurrentAllianceRequest(requestAllianceId, requestUserId)) { cloudBusy = false; return@launch }
                                                    transferResult.onSuccess {
                                                        actionStatus = tr("Transfert R5 effectué vers ${member.playerName}.", "R5 transferred to ${member.playerName}.", "R5 wurde an ${member.playerName} übertragen.", "R5 yetkisi ${member.playerName} oyuncusuna devredildi.", "Полномочия R5 переданы игроку ${member.playerName}.", "R5 已转交给 ${member.playerName}。", "Ruolo R5 trasferito a ${member.playerName}.", "R5を${member.playerName}に移管しました。", "R5 권한을 ${member.playerName} 플레이어에게 이전했습니다.")
                                                        val newRankResult = cloud.fetchMyAllianceRank(requestAllianceId)
                                                        if (isCurrentAllianceRequest(requestAllianceId, requestUserId)) {
                                                            newRankResult.onSuccess { newRank ->
                                                                cloudRank = newRank
                                                                permissions = allianceUiPermissions(newRank, cloud.isAppDeveloper().getOrDefault(false))
                                                                if (!permissions.canManageMessages) announcementPinned = false
                                                                messageToDelete = null
                                                            }
                                                        }
                                                        val rosterResult = cloud.fetchAllianceRoster(requestAllianceId)
                                                        if (isCurrentAllianceRequest(requestAllianceId, requestUserId)) {
                                                            rosterResult.onSuccess { cloudMembers = it }
                                                        }
                                                    }.onFailure { actionStatus = it.message ?: tr("Transfert R5 impossible.", "Unable to transfer R5.", "R5 konnte nicht übertragen werden.", "R5 devredilemedi.", "Не удалось передать полномочия R5.", "无法转交 R5。", "Impossibile trasferire il ruolo R5.", "R5を移管できませんでした。", "R5 권한을 이전하지 못했습니다.") }
                                                    cloudBusy = false
                                                }
                                            }) { Text(tr("Transférer R5", "Transfer R5", "R5 übertragen", "R5 yetkisini devret", "Передать R5", "转交 R5", "Trasferisci R5", "R5を移管", "R5 이전")) }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (permissions.canManageAlliance) {
                        Text(tr("Vérification des profils", "Profile verification", "Profilüberprüfung", "Profil doğrulama", "Проверка профилей", "档案验证", "Verifica dei profili", "プロフィール確認", "프로필 확인"), style = MaterialTheme.typography.titleMedium)
                        profileVerifications.forEach { verification ->
                            val verifiedMember = cloudMembers.firstOrNull { it.id == verification.memberUserId }
                            if (verifiedMember != null) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Column(Modifier.weight(1f)) {
                                        Text(verifiedMember.playerName)
                                        Text("${verification.confirmationCount}/2 confirmations · ${if (verification.verified) tr("Vérifié", "Verified", "Verifiziert", "Doğrulandı", "Проверено", "已验证", "Verificato", "確認済み", "확인됨") else tr("En attente", "Pending", "Ausstehend", "Beklemede", "Ожидание", "待处理", "In attesa", "保留中", "대기 중")}", style = MaterialTheme.typography.bodySmall)
                                        verification.profileUpdatedAt?.takeIf { it.isNotBlank() }?.let { updatedAt ->
                                            Text(
                                                tr("Profil mis à jour : ", "Profile updated: ", "Profil aktualisiert: ", "Profil güncellendi: ", "Профиль обновлён: ", "档案更新时间：", "Profilo aggiornato: ", "プロフィール更新：", "프로필 업데이트: ") + formatAllianceVerificationTimestamp(
                                                    updatedAt,
                                                    locale = java.util.Locale.forLanguageTag(language.code)
                                                ),
                                                style = MaterialTheme.typography.bodySmall
                                            )
                                        }
                                    }
                                    TextButton(enabled = !cloudBusy && !verification.verified, onClick = {
                                        scope.launch {
                                            cloudBusy = true
                                            val requestAllianceId = linkedAllianceId
                                            val requestUserId = cloudUserId
                                            val verificationResult = cloud.verifyAllianceMemberProfile(requestAllianceId, verification.memberUserId)
                                            if (!isCurrentAllianceRequest(requestAllianceId, requestUserId)) { cloudBusy = false; return@launch }
                                            verificationResult.onSuccess { result ->
                                                actionStatus = if (result.verified) tr("Profil confirmé.", "Profile confirmed.", "Profil bestätigt.", "Profil doğrulandı.", "Профиль подтверждён.", "个人资料已确认。", "Profilo confermato.", "プロフィールを確認しました。", "프로필이 확인되었습니다.") else tr("Confirmation enregistrée (${result.confirmationCount}/2).", "Confirmation recorded (${result.confirmationCount}/2).", "Bestätigung gespeichert (${result.confirmationCount}/2).", "Onay kaydedildi (${result.confirmationCount}/2).", "Подтверждение сохранено (${result.confirmationCount}/2).", "已记录确认（${result.confirmationCount}/2）。", "Conferma registrata (${result.confirmationCount}/2).", "確認を記録しました（${result.confirmationCount}/2）。", "확인이 기록되었습니다(${result.confirmationCount}/2).")
                                                val verificationsResult = cloud.fetchAllianceProfileVerifications(requestAllianceId)
                                                if (isCurrentAllianceRequest(requestAllianceId, requestUserId)) {
                                                    verificationsResult.onSuccess { profileVerifications = it }
                                                }
                                            }.onFailure { actionStatus = it.message ?: tr("Vérification impossible.", "Unable to verify.", "Überprüfung nicht möglich.", "Doğrulama yapılamadı.", "Не удалось выполнить проверку.", "无法完成验证。", "Impossibile verificare.", "確認できませんでした。", "확인할 수 없습니다.") }
                                            cloudBusy = false
                                        }
                                    }) { Text(tr("Confirmer", "Confirm", "Bestätigen", "Onayla", "Подтвердить", "确认", "Conferma", "確認", "확인")) }
                                }
                            }
                        }
                    }
                    Text(tr("Notifications de l’alliance", "Alliance notifications", "Allianzbenachrichtigungen", "İttifak bildirimleri", "Уведомления альянса", "联盟通知", "Notifiche dell’alleanza", "同盟通知", "연맹 알림"), style = MaterialTheme.typography.titleMedium)
                    memberNotifications.forEach { notification ->
                        NordicPanelCard(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                val translated = announcementTranslations["notification:${notification.id}"]
                                Text(translated?.displayTitle ?: notification.title, style = MaterialTheme.typography.titleSmall)
                                Text(translated?.displayBody ?: notification.body)
                                Text("${notification.authorName} · ${notification.createdAt.take(16)}", style = MaterialTheme.typography.bodySmall)
                                if (notification.readAt == null) {
                                    TextButton(enabled = !cloudBusy, onClick = {
                                        scope.launch {
                                            cloudBusy = true
                                            val requestAllianceId = linkedAllianceId
                                            val requestUserId = cloudUserId
                                            val readResult = cloud.markAllianceNotificationRead(notification.id)
                                            if (!isCurrentAllianceRequest(requestAllianceId, requestUserId)) { cloudBusy = false; return@launch }
                                            readResult.onSuccess {
                                                memberNotifications = memberNotifications.map {
                                                    if (it.id == notification.id) it.copy(readAt = java.time.Instant.now().toString()) else it
                                                }
                                            }.onFailure { actionStatus = it.message ?: tr("Lecture impossible.", "Unable to load.", "Laden nicht möglich.", "Yüklenemedi.", "Не удалось загрузить данные.", "无法读取。", "Impossibile caricare.", "読み込めませんでした。", "불러오지 못했습니다.") }
                                            cloudBusy = false
                                        }
                                    }) { Text(tr("Marquer comme lu", "Mark as read", "Als gelesen markieren", "Okundu olarak işaretle", "Отметить как прочитанное", "标记为已读", "Segna come letto", "既読にする", "읽음으로 표시")) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    if (messageToDelete != null) {
        val target = messageToDelete!!
        AlertDialog(
            onDismissRequest = { if (!cloudBusy) messageToDelete = null },
            title = { Text(tr("Supprimer l’annonce ?", "Delete announcement?", "Ankündigung löschen?", "Duyuru silinsin mi?", "Удалить объявление?", "删除公告？", "Eliminare l’annuncio?", "お知らせを削除しますか？", "공지를 삭제할까요?")) },
            text = { Text(tr("Cette annonce sera supprimée de l’espace Alliance. Les notifications déjà reçues par les membres ne seront pas effacées.", "This announcement will be deleted from the Alliance space. Notifications already received by members will not be removed.", "Diese Ankündigung wird aus dem Allianzbereich gelöscht. Bereits empfangene Benachrichtigungen der Mitglieder bleiben erhalten.", "Bu duyuru İttifak alanından silinecek. Üyelerin aldığı bildirimler silinmeyecek.", "Это объявление будет удалено из пространства альянса. Уже полученные участниками уведомления не будут удалены.", "此公告将从联盟空间中删除。成员已收到的通知不会被清除。", "Questo annuncio sarà eliminato dallo spazio Alleanza. Le notifiche già ricevute dai membri non verranno cancellate.", "このお知らせは同盟スペースから削除されます。メンバーがすでに受信した通知は削除されません。", "이 공지는 연맹 공간에서 삭제됩니다. 회원이 이미 받은 알림은 삭제되지 않습니다。")) },
            confirmButton = {
                Button(enabled = !cloudBusy, onClick = {
                    scope.launch {
                        cloudBusy = true
                        val requestAllianceId = linkedAllianceId
                        val requestUserId = cloudUserId
                        val deleteResult = cloud.deleteAllianceMessage(target.id)
                        if (!isCurrentAllianceRequest(requestAllianceId, requestUserId)) { cloudBusy = false; return@launch }
                        deleteResult.onSuccess {
                            messages = messages.filterNot { it.id == target.id }
                            actionStatus = tr("Annonce supprimée.", "Announcement deleted.", "Ankündigung gelöscht.", "Duyuru silindi.", "Объявление удалено.", "公告已删除。", "Annuncio eliminato.", "お知らせを削除しました。", "공지사항이 삭제되었습니다.")
                        }.onFailure { actionStatus = it.message ?: tr("Suppression impossible.", "Unable to delete.", "Löschen nicht möglich.", "Silinemedi.", "Не удалось удалить.", "无法删除。", "Impossibile eliminare.", "削除できませんでした。", "삭제할 수 없습니다.") }
                        cloudBusy = false
                        messageToDelete = null
                    }
                }) { Text(tr("Supprimer", "Delete", "Löschen", "Sil", "Удалить", "删除", "Elimina", "削除", "삭제")) }
            },
            dismissButton = {
                TextButton(enabled = !cloudBusy, onClick = { messageToDelete = null }) { Text(tr("Annuler", "Cancel", "Abbrechen", "İptal", "Отмена", "取消", "Annulla", "キャンセル", "취소")) }
            }
        )
    }
}

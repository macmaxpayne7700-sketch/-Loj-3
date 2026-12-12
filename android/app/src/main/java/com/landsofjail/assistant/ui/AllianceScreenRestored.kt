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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import com.landsofjail.assistant.data.SupabaseAuthRepository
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
            AppLanguage.JA -> ja
            AppLanguage.KO -> ko
        }

    val scope = rememberCoroutineScope()
    val cloud = remember(context) { SupabaseAuthRepository(context) }
    val cloudUserId = cloud.currentSession()?.user_id.orEmpty()
    var server by remember(workspace.server) { mutableStateOf(workspace.server) }
    var alliance by remember(workspace.allianceName) { mutableStateOf(workspace.allianceName) }
    var player by remember(workspace.ownProfile.playerName) { mutableStateOf(workspace.ownProfile.playerName) }
    var rank by remember(workspace.ownProfile.rank) { mutableStateOf(workspace.ownProfile.rank) }
    var memberName by remember { mutableStateOf("") }
    var memberPower by remember { mutableStateOf("") }
    var memberRank by remember { mutableStateOf(AllianceRank.R1) }
    var expanded by remember { mutableStateOf(false) }

    var inviteInput by remember { mutableStateOf("") }
    var inviteCode by remember { mutableStateOf("") }
    var cloudStatus by remember { mutableStateOf("Espace local prêt. Connecte ton compte et lie l’alliance pour synchroniser le roster.") }
    var cloudBusy by remember { mutableStateOf(false) }
    var cloudRank by remember { mutableStateOf<String?>(null) }
    var cloudMembers by remember { mutableStateOf<List<AlliancePlayerProfile>>(emptyList()) }
    var profileVerifications by remember { mutableStateOf<List<SupabaseAuthRepository.AllianceProfileVerification>>(emptyList()) }
    var memberNotifications by remember { mutableStateOf<List<SupabaseAuthRepository.AllianceMemberNotification>>(emptyList()) }
    var messages by remember { mutableStateOf<List<AllianceMessage>>(emptyList()) }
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
    var requestedRank by remember { mutableStateOf(AllianceRank.R1) }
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
        cloud.fetchMyAllianceMemberships().onSuccess {
            myMemberships = it
            myMembershipsLoaded = true
            cloudStatus = if (it.isEmpty()) "Aucune adhésion cloud existante trouvée." else "${it.size} adhésion(s) cloud récupérée(s)."
        }.onFailure {
            myMembershipsLoaded = false
            cloudStatus = it.message ?: "Impossible de récupérer les adhésions du compte."
        }
        cloud.fetchMyAllianceJoinRequests().onSuccess { myJoinRequests = it }
    }

    LaunchedEffect(linkedAllianceId, cloudUserId) {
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
            refreshMyAllianceData()
        } else {
            // A ZIP restore carries only this non-secret alliance identifier, never auth tokens.
            cloud.fetchMyAllianceRank(allianceId)
                .onSuccess { rank ->
                    cloudRank = rank
                    permissions = allianceUiPermissions(rank, cloud.isAppDeveloper().getOrDefault(false))
                    if (!permissions.canManageMessages) announcementPinned = false
                    if (permissions.canManageAlliance) {
                        cloud.fetchAllianceMessages(allianceId).onSuccess { messages = it }
                        cloud.fetchPendingAllianceJoinRequests(allianceId).onSuccess { pendingRequests = it }
                        cloud.fetchAllianceProfileVerifications(allianceId).onSuccess { profileVerifications = it }
                    }
                }
                .onFailure {
                    cloudRank = null
                    permissions = AllianceUiPermissions()
                    cloudStatus = it.message ?: "Impossible de vérifier le rang de cette alliance."
                }
            cloud.fetchAllianceRoster(allianceId).onSuccess { cloudMembers = it }
            cloud.fetchAllianceMemberNotifications(allianceId).onSuccess { memberNotifications = it }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(tr("ESPACE ALLIANCE", "ALLIANCE SPACE", "ALLIANZBEREICH", "İTTİFAK ALANI", "ПРОСТРАНСТВО АЛЬЯНСА", "联盟空间", "SPAZIO ALLEANZA", "同盟スペース", "연맹 공간"), style = MaterialTheme.typography.titleLarge)
                    OutlinedTextField(server, { server = it.filter(Char::isDigit).take(6) }, label = { Text(tr("Serveur", "Server", "Server", "Sunucu", "Сервер", "服务器", "Server", "サーバー", "서버")) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(alliance, { alliance = it.take(12) }, label = { Text(tr("Nom de l’alliance", "Alliance name", "Allianzname", "İttifak adı", "Название альянса", "联盟名称", "Nome dell’alleanza", "同盟名", "연맹 이름")) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(player, { player = it.take(40) }, label = { Text(tr("Ton pseudo", "Your player name", "Dein Spielername", "Oyuncu adın", "Твоё имя игрока", "你的玩家昵称", "Il tuo nome giocatore", "プレイヤー名", "플레이어 이름")) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { expanded = true }) { Text("Rang : ${rank.name} ▾") }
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
                                cloud.syncPlayerProfile(own, heroes).onSuccess {
                                    cloudStatus = "Profil joueur synchronisé dans le compte cloud. Les responsables autorisés pourront le voir dans le roster."
                                    if (linkedAllianceId.isNotBlank()) {
                                        cloud.fetchAllianceRoster(linkedAllianceId).onSuccess { cloudMembers = it }
                                    }
                                }.onFailure {
                                    cloudStatus = it.message ?: "Synchronisation du profil joueur impossible."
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
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(tr("Roster local · ${workspace.members.size} membre(s)", "Local roster · ${workspace.members.size} member(s)", "Lokaler Kader · ${workspace.members.size} Mitglied(er)", "Yerel kadro · ${workspace.members.size} üye", "Локальный состав · ${workspace.members.size} участн.", "本地名单 · ${workspace.members.size} 名成员", "Roster locale · ${workspace.members.size} membri", "ローカル名簿 · ${workspace.members.size} 人", "로컬 명단 · ${workspace.members.size}명"), style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(memberName, { memberName = it.take(40) }, label = { Text("Pseudo du membre") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(memberPower, { memberPower = it.take(32) }, label = { Text("Puissance") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    var memberMenu by remember { mutableStateOf(false) }
                    TextButton(onClick = { memberMenu = true }) { Text("Rang à attribuer : ${memberRank.name} ▾") }
                    DropdownMenu(memberMenu, { memberMenu = false }) {
                        AllianceRank.entries.forEach { value -> DropdownMenuItem(text = { Text(value.labelFor(language)) }, onClick = { memberRank = value; memberMenu = false }) }
                    }
                    Button(onClick = {
                        if (memberName.isNotBlank()) {
                            val updated = workspace.members + AlliancePlayerProfile(
                                id = UUID.randomUUID().toString(),
                                playerName = memberName.trim(), server = server.trim(),
                                allianceName = alliance.trim(), rank = memberRank, powerText = memberPower.trim()
                            )
                            persist(updated)
                            memberName = ""; memberPower = ""
                        }
                    }, modifier = Modifier.fillMaxWidth()) { Text(tr("Ajouter au roster", "Add to roster", "Zum Kader hinzufügen", "Kadroya ekle", "Добавить в состав", "添加到名单", "Aggiungi al roster", "名簿に追加", "명단에 추가")) }
                }
            }
        }
        items(workspace.members, key = { it.id }) { member ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(member.playerName, style = MaterialTheme.typography.titleMedium)
                    Text("${member.rank.name} · ${member.powerText.ifBlank { "Puissance non renseignée" }}")
                    Text("${member.server} · ${member.allianceName}", style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = { persist(workspace.members.filterNot { it.id == member.id }) }) { Text("Retirer du roster local") }
                }
            }
        }
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(tr("Lier l’alliance au cloud", "Link alliance to cloud", "Allianz mit der Cloud verknüpfen", "İttifakı buluta bağla", "Связать альянс с облаком", "将联盟关联到云端", "Collega l’alleanza al cloud", "同盟をクラウドにリンク", "연맹을 클라우드에 연결"), style = MaterialTheme.typography.titleMedium)
                    if (linkedAllianceId.isBlank()) {
                        OutlinedButton(enabled = !cloudBusy, onClick = {
                            scope.launch {
                                cloudBusy = true
                                refreshMyAllianceData()
                                cloudBusy = false
                            }
                        }, modifier = Modifier.fillMaxWidth()) { Text("Récupérer mes adhésions et demandes cloud") }

                        if (!myMembershipsLoaded) {
                            Text("Connecte ton compte dans Paramètres, puis récupère les adhésions cloud.", style = MaterialTheme.typography.bodySmall)
                        } else if (myMemberships.isNotEmpty()) {
                            Text("Adhésions déjà enregistrées pour ce compte :", style = MaterialTheme.typography.titleSmall)
                            if (myMemberships.size > 1) {
                                Text("Plusieurs adhésions sont présentes. Le compte peut en lier une à la fois ; vérifie laquelle est active en jeu.", style = MaterialTheme.typography.bodySmall)
                            }
                            myMemberships.forEach { membership ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text("Alliance ${membership.allianceId.take(8)}… · ${membership.rank}")
                                        Text("Adhésion cloud confirmée", style = MaterialTheme.typography.bodySmall)
                                    }
                                    Button(enabled = !cloudBusy, onClick = {
                                        onLinkedAllianceIdChange(membership.allianceId)
                                        cloudStatus = "Alliance existante reliée."
                                    }) { Text("Lier") }
                                }
                            }
                            Text("Pour éviter une double adhésion, la création ou la demande d’une autre alliance est masquée tant qu’une adhésion existe.", style = MaterialTheme.typography.bodySmall)
                        } else {
                            Button(enabled = !cloudBusy && server.matches(Regex("\\d{1,6}")) && alliance.trim().isNotEmpty(), onClick = {
                                scope.launch {
                                    cloudBusy = true
                                    cloud.createAlliance(server, alliance).onSuccess { newId ->
                                        onLinkedAllianceIdChange(newId)
                                        cloudStatus = "Alliance créée. Ton compte est R5."
                                    }.onFailure { cloudStatus = it.message ?: "Création impossible." }
                                    cloudBusy = false
                                }
                            }, modifier = Modifier.fillMaxWidth()) { Text(tr("Créer cette alliance dans le cloud", "Create this alliance in the cloud", "Diese Allianz in der Cloud erstellen", "Bu ittifakı bulutta oluştur", "Создать этот альянс в облаке", "在云端创建此联盟", "Crea questa alleanza nel cloud", "この同盟をクラウドに作成", "이 연맹을 클라우드에 만들기")) }

                            OutlinedTextField(inviteInput, { inviteInput = it.take(256) }, label = { Text("Code d’invitation reçu") }, modifier = Modifier.fillMaxWidth())
                            OutlinedButton(enabled = !cloudBusy && inviteInput.isNotBlank(), onClick = {
                                scope.launch {
                                    cloudBusy = true
                                    cloud.acceptAllianceInvite(inviteInput).onSuccess { newId ->
                                        onLinkedAllianceIdChange(newId)
                                        inviteInput = ""
                                        cloudStatus = "Invitation acceptée. Alliance liée."
                                    }.onFailure { cloudStatus = it.message ?: "Invitation refusée." }
                                    cloudBusy = false
                                }
                            }, modifier = Modifier.fillMaxWidth()) { Text("Rejoindre avec ce code") }

                            Text(tr("Demander à rejoindre une alliance existante", "Request to join an existing alliance", "Beitritt zu einer bestehenden Allianz beantragen", "Mevcut bir ittifaka katılma isteği gönder", "Запросить вступление в существующий альянс", "申请加入现有联盟", "Richiedi di entrare in un’alleanza esistente", "既存の同盟への参加を申請", "기존 연맹 가입 요청"), style = MaterialTheme.typography.titleSmall)
                            ExposedDropdownMenuBox(
                                expanded = requestedRankExpanded,
                                onExpandedChange = { requestedRankExpanded = it }
                            ) {
                                OutlinedTextField(
                                    value = requestedRank.labelFor(language),
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text("Rang souhaité") },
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
                            Text("Le rang demandé reste soumis à validation. Une demande R5 peut être approuvée comme R4 ; seul le R5 actuel peut transférer le rôle.", style = MaterialTheme.typography.bodySmall)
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
                                        cloud.submitAllianceJoinRequest(server, alliance, player, requestedRank.name).onSuccess {
                                            cloudStatus = "Demande envoyée. Elle attend la validation d’un R4/R5."
                                            cloud.fetchMyAllianceJoinRequests().onSuccess { myJoinRequests = it }
                                        }.onFailure { cloudStatus = it.message ?: "Demande impossible." }
                                        cloudBusy = false
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text(tr("Demander à rejoindre", "Request to join", "Beitritt beantragen", "Katılma isteği gönder", "Запросить вступление", "申请加入", "Richiedi di entrare", "参加を申請", "가입 요청")) }
                        }

                        if (myJoinRequests.isNotEmpty()) {
                            Text(tr("Mes demandes d’adhésion", "My membership requests", "Meine Beitrittsanfragen", "Katılma isteklerim", "Мои заявки на вступление", "我的加入申请", "Le mie richieste di adesione", "参加申請", "가입 신청"))
                            myJoinRequests.forEach { request ->
                                Text(
                                    "${request.playerName} · ${request.requestedRank} · " +
                                        when (request.status) {
                                            "approved" -> "Approuvée — actualise tes adhésions pour la lier."
                                            "rejected" -> "Refusée"
                                            else -> "En attente de validation"
                                        },
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    } else {
                        Text("Identifiant cloud lié : $linkedAllianceId", style = MaterialTheme.typography.bodySmall)
                        if (permissions.canManageAlliance) {
                            Button(enabled = !cloudBusy, onClick = {
                                scope.launch {
                                    cloudBusy = true
                                    cloud.createAllianceInvite(linkedAllianceId, 105).onSuccess {
                                        inviteCode = it
                                        cloudStatus = "Code d’invitation créé."
                                    }.onFailure { cloudStatus = it.message ?: "Création du code impossible." }
                                    cloudBusy = false
                                }
                            }, modifier = Modifier.fillMaxWidth()) { Text("Générer un code d’invitation (105 membres max.)") }
                        } else {
                            Text("La création d’invitations est réservée aux rangs R4/R5 confirmés par le serveur.", style = MaterialTheme.typography.bodySmall)
                        }
                        if (inviteCode.isNotBlank()) {
                            OutlinedTextField(inviteCode, {}, readOnly = true, label = { Text("Code à partager") }, modifier = Modifier.fillMaxWidth())
                        }
                    }
                    Text(cloudStatus, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(tr("Annonces de l’alliance", "Alliance announcements", "Allianzankündigungen", "İttifak duyuruları", "Объявления альянса", "联盟公告", "Annunci dell’alleanza", "同盟のお知らせ", "연맹 공지"), style = MaterialTheme.typography.titleMedium)
                    Text(actionStatus, style = MaterialTheme.typography.bodySmall)
                    if (permissions.canManageAlliance) {
                        OutlinedTextField(announcementTitle, { announcementTitle = it }, label = { Text("Titre") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(announcementBody, { announcementBody = it }, label = { Text("Message") }, modifier = Modifier.fillMaxWidth(), minLines = 3)
                        OutlinedButton(onClick = { announcementCategory = if (announcementCategory == "general") "event" else "general" }) {
                            Text("Catégorie : $announcementCategory")
                        }
                        if (permissions.canManageMessages) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Checkbox(announcementPinned, { announcementPinned = it })
                                Text("Épingler l’annonce")
                            }
                        } else {
                            Text("L’épinglage est réservé au R5 (ou au développeur autorisé).", style = MaterialTheme.typography.bodySmall)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Checkbox(announcementSendToAll, { announcementSendToAll = it })
                            Text("Créer une notification pour toute l’alliance")
                        }
                        Button(enabled = !cloudBusy && announcementTitle.isNotBlank() && announcementBody.isNotBlank(),
                            onClick = {
                                scope.launch {
                                    cloudBusy = true
                                    val allianceId = linkedAllianceId
                                    val sendPush = announcementSendToAll
                                    cloud.postAllianceAnnouncement(
                                        allianceId, announcementTitle, announcementBody,
                                        announcementCategory, announcementPinned && permissions.canManageMessages, sendPush
                                    ).onSuccess { messageId ->
                                        announcementTitle = ""; announcementBody = ""; announcementPinned = false; announcementSendToAll = false; announcementCategory = "general"
                                        actionStatus = if (sendPush) "Annonce publiée. Envoi des notifications push…" else "Annonce publiée."
                                        if (sendPush) {
                                            cloud.sendAlliancePush(messageId)
                                                .onSuccess { actionStatus = "Annonce publiée et notifications push envoyées." }
                                                .onFailure { actionStatus = "Annonce publiée, mais notifications push non envoyées : ${it.message ?: "service non configuré"}" }
                                        }
                                        cloud.fetchAllianceMessages(allianceId).onSuccess { messages = it }
                                    }.onFailure { actionStatus = it.message ?: "Publication impossible." }
                                    cloudBusy = false
                                }
                            }, modifier = Modifier.fillMaxWidth()) { Text(tr("Publier l’annonce", "Publish announcement", "Ankündigung veröffentlichen", "Duyuruyu yayınla", "Опубликовать объявление", "发布公告", "Pubblica annuncio", "お知らせを公開", "공지 게시")) }
                    } else {
                        Text("Publication réservée aux rangs R4/R5 confirmés par le serveur.")
                    }
                    if (!permissions.canManageAlliance) {
                        Text("Les annonces réservées aux officiers ne sont pas visibles ici. Les messages diffusés à toute l’alliance apparaissent dans les notifications ci-dessous.", style = MaterialTheme.typography.bodySmall)
                    }
                    messages.forEach { message ->
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(message.title, style = MaterialTheme.typography.titleSmall)
                                Text(message.body)
                                Text("${message.authorName} · ${message.createdAt.take(10)} · ${message.category}", style = MaterialTheme.typography.bodySmall)
                                if (message.isPinned) Text("Annonce épinglée", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                if (permissions.canManageMessages) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        TextButton(enabled = !cloudBusy, onClick = {
                                            scope.launch {
                                                cloudBusy = true
                                                cloud.setAllianceMessagePinned(message.id, !message.isPinned).onSuccess {
                                                    actionStatus = if (message.isPinned) "Annonce désépinglée." else "Annonce épinglée."
                                                    cloud.fetchAllianceMessages(linkedAllianceId).onSuccess { messages = it }
                                                }.onFailure { actionStatus = it.message ?: "Modification de l’épinglage impossible." }
                                                cloudBusy = false
                                            }
                                        }) { Text(if (message.isPinned) "Désépingler" else "Épingler") }
                                        TextButton(enabled = !cloudBusy, onClick = { messageToDelete = message }) { Text("Supprimer") }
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
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(tr("Demandes d’adhésion · R4/R5", "Membership requests · R4/R5", "Beitrittsanfragen · R4/R5", "Katılma istekleri · R4/R5", "Заявки на вступление · R4/R5", "加入申请 · R4/R5", "Richieste di adesione · R4/R5", "参加申請 · R4/R5", "가입 신청 · R4/R5"), style = MaterialTheme.typography.titleMedium)
                    Text("${pendingRequests.size} demande(s) en attente")
                    if (!permissions.canManageAlliance) Text("Validation réservée aux rangs R4/R5 confirmés par le serveur.", style = MaterialTheme.typography.bodySmall)
                    pendingRequests.forEach { request ->
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Column(Modifier.weight(1f)) {
                                Text(request.playerName)
                                Text("Rang demandé : ${request.requestedRank}", style = MaterialTheme.typography.bodySmall)
                            }
                            if (permissions.canManageAlliance) {
                                TextButton(enabled = !cloudBusy, onClick = {
                                    scope.launch {
                                        cloudBusy = true
                                        val approvedRank = if (request.requestedRank == "R5") "R4" else request.requestedRank
                                        cloud.reviewAllianceJoinRequest(request.id, true, approvedRank).onSuccess {
                                            pendingRequests = pendingRequests.filterNot { it.id == request.id }
                                            actionStatus = "Demande acceptée avec le rang $approvedRank."
                                            cloud.fetchAllianceRoster(linkedAllianceId).onSuccess { cloudMembers = it }
                                            cloud.fetchAllianceProfileVerifications(linkedAllianceId).onSuccess { profileVerifications = it }
                                        }.onFailure { actionStatus = it.message ?: "Validation impossible." }
                                        cloudBusy = false
                                    }
                                }) { Text(tr("Accepter", "Accept", "Annehmen", "Kabul et", "Принять", "接受", "Accetta", "承認", "수락")) }
                                TextButton(enabled = !cloudBusy, onClick = {
                                    scope.launch {
                                        cloudBusy = true
                                        cloud.reviewAllianceJoinRequest(request.id, false).onSuccess {
                                            pendingRequests = pendingRequests.filterNot { it.id == request.id }
                                            actionStatus = "Demande refusée."
                                        }.onFailure { actionStatus = it.message ?: "Refus impossible." }
                                        cloudBusy = false
                                    }
                                }) { Text(tr("Refuser", "Decline", "Ablehnen", "Reddet", "Отклонить", "拒绝", "Rifiuta", "拒否", "거절")) }
                            }
                        }
                    }
                    OutlinedButton(enabled = !cloudBusy, onClick = {
                        scope.launch {
                            cloudBusy = true
                            val allianceId = linkedAllianceId
                            cloud.fetchPendingAllianceJoinRequests(allianceId).onSuccess { pendingRequests = it }
                                .onFailure { actionStatus = it.message ?: "Chargement impossible." }
                            cloudBusy = false
                        }
                    }) { Text(tr("Actualiser les demandes", "Refresh requests", "Anfragen aktualisieren", "İstekleri yenile", "Обновить заявки", "刷新申请", "Aggiorna richieste", "申請を更新", "신청 새로고침")) }
                    }
                }
            }
        }
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(tr("Synchronisation cloud", "Cloud sync", "Cloud-Synchronisierung", "Bulut eşitleme", "Облачная синхронизация", "云同步", "Sincronizzazione cloud", "クラウド同期", "클라우드 동기화"), style = MaterialTheme.typography.titleMedium)
                    Text(cloudStatus, style = MaterialTheme.typography.bodySmall)
                    OutlinedButton(
                        enabled = !cloudBusy,
                        onClick = {
                            scope.launch {
                                cloudBusy = true
                                val allianceId = linkedAllianceId
                                if (allianceId.isBlank()) {
                                    cloudStatus = "Aucune alliance cloud liée. Le roster local reste disponible."
                                } else {
                                    cloud.fetchMyAllianceRank(allianceId).onSuccess {
                                        cloudRank = it
                                        permissions = allianceUiPermissions(it, cloud.isAppDeveloper().getOrDefault(false))
                                        if (!permissions.canManageMessages) announcementPinned = false
                                        messageToDelete = null
                                    }.onFailure {
                                        cloudRank = null
                                        permissions = AllianceUiPermissions()
                                        cloudStatus = it.message ?: "Lecture du rang cloud impossible."
                                    }
                                    cloud.fetchAllianceRoster(allianceId).onSuccess { fetched ->
                                        cloudMembers = fetched
                                        cloudStatus = "${fetched.size} membre(s) récupéré(s) depuis le cloud. Les données locales ne sont pas écrasées."
                                    }.onFailure { cloudStatus = it.message ?: "Lecture du roster cloud impossible." }
                                    if (permissions.canManageAlliance) {
                                        cloud.fetchAllianceMessages(allianceId).onSuccess { messages = it }
                                            .onFailure { cloudStatus = it.message ?: "Lecture des annonces impossible." }
                                        cloud.fetchPendingAllianceJoinRequests(allianceId).onSuccess { pendingRequests = it }
                                            .onFailure { cloudStatus = it.message ?: "Lecture des demandes impossible." }
                                        cloud.fetchAllianceProfileVerifications(allianceId).onSuccess { profileVerifications = it }
                                            .onFailure { cloudStatus = it.message ?: "Lecture des vérifications impossible." }
                                    } else {
                                        messages = emptyList()
                                        pendingRequests = emptyList()
                                        profileVerifications = emptyList()
                                    }
                                    cloud.fetchAllianceMemberNotifications(allianceId).onSuccess { memberNotifications = it }
                                        .onFailure { cloudStatus = it.message ?: "Lecture des notifications impossible." }
                                }
                                cloudBusy = false
                            }
                        }
                    ) { Text(if (cloudBusy) "Synchronisation…" else "Actualiser depuis le cloud") }
                    cloudRank?.let { Text("Rang cloud confirmé : $it") }
                    cloudMembers.forEach { member ->
                        var rankMenuOpen by remember(member.id) { mutableStateOf(false) }
                        var selectedRank by remember(member.id, member.rank) { mutableStateOf(member.rank) }
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text(member.playerName, style = MaterialTheme.typography.titleSmall)
                                Text("${member.rank.name} · ${member.powerText}")
                                if (permissions.canManageRanks) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        TextButton(onClick = { rankMenuOpen = true }) { Text("Rang : ${selectedRank.name} ▾") }
                                        DropdownMenu(rankMenuOpen, { rankMenuOpen = false }) {
                                            AllianceRank.entries.filter { it != AllianceRank.R5 }.forEach { value ->
                                                DropdownMenuItem(text = { Text(value.labelFor(language)) }, onClick = { selectedRank = value; rankMenuOpen = false })
                                            }
                                        }
                                        OutlinedButton(enabled = !cloudBusy && selectedRank != AllianceRank.R5 && selectedRank != member.rank,
                                            onClick = {
                                                scope.launch {
                                                    cloudBusy = true
                                                    cloud.setAllianceMemberRank(linkedAllianceId, member.id, selectedRank.name).onSuccess {
                                                        actionStatus = "Rang de ${member.playerName} modifié."
                                                        cloud.fetchAllianceRoster(linkedAllianceId).onSuccess { cloudMembers = it }
                                                    }.onFailure { actionStatus = it.message ?: "Modification du rang impossible." }
                                                    cloudBusy = false
                                                }
                                            }) { Text("Appliquer") }
                                        if (permissions.canManageRanks && member.rank == AllianceRank.R4) {
                                            TextButton(enabled = !cloudBusy && member.rank != AllianceRank.R5, onClick = {
                                                scope.launch {
                                                    cloudBusy = true
                                                    cloud.transferAllianceR5(linkedAllianceId, member.id).onSuccess {
                                                        actionStatus = "Transfert R5 effectué vers ${member.playerName}."
                                                        cloud.fetchMyAllianceRank(linkedAllianceId).onSuccess { newRank ->
                                                            cloudRank = newRank
                                                            permissions = allianceUiPermissions(newRank, cloud.isAppDeveloper().getOrDefault(false))
                                                            if (!permissions.canManageMessages) announcementPinned = false
                                                            messageToDelete = null
                                                        }
                                                        cloud.fetchAllianceRoster(linkedAllianceId).onSuccess { cloudMembers = it }
                                                    }.onFailure { actionStatus = it.message ?: "Transfert R5 impossible." }
                                                    cloudBusy = false
                                                }
                                            }) { Text("Transférer R5") }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (permissions.canManageAlliance) {
                        Text("Vérification des profils", style = MaterialTheme.typography.titleMedium)
                        profileVerifications.forEach { verification ->
                            val verifiedMember = cloudMembers.firstOrNull { it.id == verification.memberUserId }
                            if (verifiedMember != null) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Column(Modifier.weight(1f)) {
                                        Text(verifiedMember.playerName)
                                        Text("${verification.confirmationCount}/2 confirmations · ${if (verification.verified) "Vérifié" else "En attente"}", style = MaterialTheme.typography.bodySmall)
                                        verification.profileUpdatedAt?.takeIf { it.isNotBlank() }?.let { updatedAt ->
                                            Text(
                                                "Profil mis à jour : " + formatAllianceVerificationTimestamp(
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
                                            cloud.verifyAllianceMemberProfile(linkedAllianceId, verification.memberUserId).onSuccess { result ->
                                                actionStatus = if (result.verified) "Profil confirmé." else "Confirmation enregistrée (${result.confirmationCount}/2)."
                                                cloud.fetchAllianceProfileVerifications(linkedAllianceId).onSuccess { profileVerifications = it }
                                            }.onFailure { actionStatus = it.message ?: "Vérification impossible." }
                                            cloudBusy = false
                                        }
                                    }) { Text("Confirmer") }
                                }
                            }
                        }
                    }
                    Text(tr("Notifications de l’alliance", "Alliance notifications", "Allianzbenachrichtigungen", "İttifak bildirimleri", "Уведомления альянса", "联盟通知", "Notifiche dell’alleanza", "同盟通知", "연맹 알림"), style = MaterialTheme.typography.titleMedium)
                    memberNotifications.forEach { notification ->
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(notification.title, style = MaterialTheme.typography.titleSmall)
                                Text(notification.body)
                                Text("${notification.authorName} · ${notification.createdAt.take(16)}", style = MaterialTheme.typography.bodySmall)
                                if (notification.readAt == null) {
                                    TextButton(enabled = !cloudBusy, onClick = {
                                        scope.launch {
                                            cloudBusy = true
                                            cloud.markAllianceNotificationRead(notification.id).onSuccess {
                                                memberNotifications = memberNotifications.map {
                                                    if (it.id == notification.id) it.copy(readAt = java.time.Instant.now().toString()) else it
                                                }
                                            }.onFailure { actionStatus = it.message ?: "Lecture impossible." }
                                            cloudBusy = false
                                        }
                                    }) { Text("Marquer comme lu") }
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
            title = { Text("Supprimer l’annonce ?") },
            text = { Text("Cette annonce sera supprimée de l’espace Alliance. Les notifications déjà reçues par les membres ne seront pas effacées.") },
            confirmButton = {
                Button(enabled = !cloudBusy, onClick = {
                    scope.launch {
                        cloudBusy = true
                        cloud.deleteAllianceMessage(target.id).onSuccess {
                            messages = messages.filterNot { it.id == target.id }
                            actionStatus = "Annonce supprimée."
                        }.onFailure { actionStatus = it.message ?: "Suppression impossible." }
                        cloudBusy = false
                        messageToDelete = null
                    }
                }) { Text("Supprimer") }
            },
            dismissButton = {
                TextButton(enabled = !cloudBusy, onClick = { messageToDelete = null }) { Text("Annuler") }
            }
        )
    }
}

package com.landsofjail.assistant.ui

import android.content.Context
import android.content.pm.PackageManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import android.net.Uri
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import com.landsofjail.assistant.data.OnDeviceIdeaTranslator
import com.landsofjail.assistant.data.SupabaseAuthRepository
import com.landsofjail.assistant.model.AppLanguage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.ByteArrayOutputStream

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

private fun notifyImprovementUpdate(context: Context, title: String, status: String, language: AppLanguage) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
    ) return
    val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    val channelId = "app_improvement_updates"
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        manager.createNotificationChannel(
            NotificationChannel(channelId, localizedUiText(language, "Réponses aux propositions", "Suggestion updates", "Vorschlagsantworten", "Öneri yanıtları", "Ответы на предложения", "建议回复", "Risposte ai suggerimenti"), NotificationManager.IMPORTANCE_DEFAULT)
        )
    }
    val statusText = when (status) {
        "accepted" -> localizedUiText(language, "Ta proposition a été acceptée.", "Your suggestion was accepted.", "Dein Vorschlag wurde angenommen.", "Önerin kabul edildi.", "Ваше предложение принято.", "你的建议已被接受。", "Il tuo suggerimento è stato accettato.")
        "rejected" -> localizedUiText(language, "Ta proposition a été refusée.", "Your suggestion was declined.", "Dein Vorschlag wurde abgelehnt.", "Önerin reddedildi.", "Ваше предложение отклонено.", "你的建议已被拒绝。", "Il tuo suggerimento è stato rifiutato.")
        "needs_info" -> localizedUiText(language, "Le développeur demande des précisions.", "The developer needs more information.", "Der Entwickler benötigt weitere Informationen.", "Geliştirici daha fazla bilgi istiyor.", "Разработчику нужны уточнения.", "开发者需要更多信息。", "Lo sviluppatore richiede maggiori dettagli.")
        "in_progress" -> localizedUiText(language, "Ta proposition est en cours de développement.", "Your suggestion is in progress.", "Dein Vorschlag wird bearbeitet.", "Önerin geliştirme aşamasında.", "Ваше предложение в разработке.", "你的建议正在处理中。", "Il tuo suggerimento è in lavorazione.")
        "implemented" -> localizedUiText(language, "L'amélioration est maintenant intégrée.", "The improvement is now implemented.", "Die Verbesserung wurde umgesetzt.", "İyileştirme uygulamaya eklendi.", "Улучшение уже добавлено.", "该改进现已实现。", "Il miglioramento è stato implementato.")
        else -> localizedUiText(language, "Le statut de ta proposition a changé.", "Your suggestion status changed.", "Der Status deines Vorschlags hat sich geändert.", "Önerinin durumu değişti.", "Статус вашего предложения изменился.", "你的建议状态已更改。", "Lo stato del tuo suggerimento è cambiato.")
    }
    val notification = NotificationCompat.Builder(context, channelId)
        .setSmallIcon(android.R.drawable.ic_dialog_info)
        .setContentTitle(localizedUiText(language, "Réponse à : $title", "Reply to: $title", "Antwort auf: $title", "Yanıt: $title", "Ответ на: $title", "回复：$title", "Risposta a: $title"))
        .setContentText(statusText)
        .setAutoCancel(true)
        .setPriority(NotificationCompat.PRIORITY_DEFAULT)
        .build()
    manager.notify((title + status).hashCode(), notification)
}

@Composable
internal fun ImprovementRequestsScreen(language: AppLanguage, auth: SupabaseAuthRepository) {
    val currentLang = language
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val prefs = remember(context) { context.getSharedPreferences("lands_of_jail_account_v1", Context.MODE_PRIVATE) }
    val scope = rememberCoroutineScope()
    val session = auth.currentSession()
    var isDeveloper by remember { mutableStateOf(false) }
    var requests by remember { mutableStateOf<List<SupabaseAuthRepository.ImprovementRequest>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var sending by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var selectedPhoto by remember { mutableStateOf<Uri?>(null) }
    var pendingPhotoRequestId by remember { mutableStateOf(prefs.getString("pending_idea_photo_request_id", null)) }
    var pendingPhotoMime by remember { mutableStateOf(prefs.getString("pending_idea_photo_mime", null)) }
    var pendingPhotoOwnerId by remember { mutableStateOf(prefs.getString("pending_idea_photo_owner_id", null)) }
    var pendingPhotoBytes by remember { mutableStateOf<ByteArray?>(null) }
    var pendingPhotoLoading by remember { mutableStateOf(pendingPhotoRequestId != null) }
    var openingPhoto by remember { mutableStateOf(false) }
    var category by remember { mutableStateOf("idea") }
    var message by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<SupabaseAuthRepository.ImprovementRequest?>(null) }
    var reply by remember { mutableStateOf("") }
    var reviewBusy by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<SupabaseAuthRepository.ImprovementRequest?>(null) }
    var deleteBusy by remember { mutableStateOf(false) }
    var refreshGeneration by remember { mutableLongStateOf(0L) }
    var refreshAccountId by remember { mutableStateOf<String?>(null) }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        selectedPhoto = uri
    }

    LaunchedEffect(session?.user_id, pendingPhotoRequestId, pendingPhotoOwnerId) {
        val requestId = pendingPhotoRequestId
        if (requestId == null) {
            pendingPhotoBytes = null
            pendingPhotoLoading = false
        } else if (session?.user_id == null || pendingPhotoOwnerId == null ||
            pendingPhotoOwnerId != session.user_id
        ) {
            // A retry photo belongs to the account that created the request. Never expose
            // or replay its bytes after sign-out or an account switch.
            withContext(Dispatchers.IO) {
                File(context.filesDir, "pending_idea_photo_$requestId.bin").delete()
            }
            prefs.edit()
                .remove("pending_idea_photo_request_id")
                .remove("pending_idea_photo_mime")
                .remove("pending_idea_photo_owner_id")
                .commit()
            pendingPhotoRequestId = null
            pendingPhotoMime = null
            pendingPhotoOwnerId = null
            pendingPhotoBytes = null
            pendingPhotoLoading = false
        } else {
            pendingPhotoLoading = true
            val restoredBytes = withContext(Dispatchers.IO) {
                runCatching {
                    File(context.filesDir, "pending_idea_photo_$requestId.bin")
                        .takeIf { it.isFile }
                        ?.readBytes()
                }.getOrNull()
            }
            pendingPhotoBytes = restoredBytes
            pendingPhotoLoading = false
        }
    }

    LaunchedEffect(pendingPhotoRequestId, pendingPhotoBytes, pendingPhotoLoading) {
        if (!pendingPhotoLoading && pendingPhotoRequestId != null && pendingPhotoBytes == null) {
            prefs.edit()
                .remove("pending_idea_photo_request_id")
                .remove("pending_idea_photo_mime")
                .remove("pending_idea_photo_owner_id")
                .apply()
            pendingPhotoRequestId = null
            pendingPhotoMime = null
            pendingPhotoOwnerId = null
            message = localizedUiText(
                currentLang,
                "La photo à joindre n'est plus disponible sur cet appareil. Sélectionne-la à nouveau pour l'envoyer.",
                "The pending photo is no longer available on this device. Select it again to upload it.",
                "Das ausstehende Foto ist auf diesem Gerät nicht mehr verfügbar. Wähle es erneut aus.",
                "Bekleyen fotoğraf artık bu cihazda bulunmuyor. Yüklemek için yeniden seç.",
                "Фото для прикрепления больше недоступно на устройстве. Выберите его заново.",
                "待附加的照片已不在此设备上，请重新选择并上传。",
                "La foto in sospeso non è più disponibile sul dispositivo. Selezionala di nuovo."
            )
            isError = true
        }
    }

    fun refresh(force: Boolean = false) {
        val expectedUserId = session?.user_id ?: return
        if (!shouldStartImprovementRequestRefresh(isLoading = loading, sameAccount = refreshAccountId == expectedUserId, force = force)) return
        val generation = ++refreshGeneration
        loading = true
        refreshAccountId = expectedUserId
        scope.launch {
            try {
                val developerAccess = auth.isAppDeveloper().getOrDefault(false)
                val fetched = auth.fetchAppImprovementRequests(includeAuthorNames = developerAccess)
                // Only the newest request for the still-active account may publish data
                // or emit status notifications.
                if (generation != refreshGeneration) return@launch
                if (auth.currentSession()?.user_id != expectedUserId) {
                    requests = emptyList()
                    isDeveloper = false
                    return@launch
                }
                isDeveloper = developerAccess
                fetched.onSuccess { updated ->
                    if (!developerAccess) {
                        updated.forEach { request ->
                            val key = "improvement_status_${request.id}"
                            val previous = prefs.getString(key, null)
                            if (previous != null && previous != request.status) {
                                notifyImprovementUpdate(context, request.title, request.status, currentLang)
                            }
                            prefs.edit().putString(key, request.status).apply()
                        }
                    }
                    requests = updated
                }.onFailure {
                    message = localizedFailureMessage(currentLang, it, "Chargement des propositions impossible.")
                    isError = true
                }
            } finally {
                if (generation == refreshGeneration) {
                    loading = false
                    refreshAccountId = null
                }
            }
        }
    }

    DisposableEffect(session?.user_id, lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && session != null) refresh()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(session?.user_id) {
        if (session != null) refresh()
    }

    val categoryLabels = mapOf(
        "bug" to localizedUiText(currentLang, "Bug / problème", "Bug / issue", "Fehler / Problem", "Hata / sorun", "Ошибка / проблема", "错误 / 问题", "Bug / problema"),
        "idea" to localizedUiText(currentLang, "Nouvelle idée", "New idea", "Neue Idee", "Yeni fikir", "Новая идея", "新想法", "Nuova idea"),
        "game_data" to localizedUiText(currentLang, "Données du jeu", "Game data", "Spieldaten", "Oyun verileri", "Данные игры", "游戏数据", "Dati di gioco"),
        "interface" to localizedUiText(currentLang, "Interface", "Interface", "Oberfläche", "Arayüz", "Интерфейс", "界面", "Interfaccia"),
        "performance" to localizedUiText(currentLang, "Performance", "Performance", "Leistung", "Performans", "Производительность", "性能", "Prestazioni"),
        "other" to localizedUiText(currentLang, "Autre", "Other", "Sonstiges", "Diğer", "Другое", "其他", "Altro")
    )
    val statusLabels = mapOf(
        "pending" to localizedUiText(currentLang, "En attente", "Pending", "Ausstehend", "Beklemede", "Ожидает", "待处理", "In attesa"),
        "accepted" to localizedUiText(currentLang, "Acceptée", "Accepted", "Angenommen", "Kabul edildi", "Принято", "已接受", "Accettato"),
        "rejected" to localizedUiText(currentLang, "Refusée", "Rejected", "Abgelehnt", "Reddedildi", "Отклонено", "已拒绝", "Rifiutato"),
        "needs_info" to localizedUiText(currentLang, "Précisions demandées", "More information needed", "Weitere Informationen erforderlich", "Ek bilgi gerekli", "Требуется уточнение", "需要补充信息", "Servono altre informazioni"),
        "in_progress" to localizedUiText(currentLang, "En développement", "In progress", "In Entwicklung", "Geliştiriliyor", "В разработке", "开发中", "In corso"),
        "implemented" to localizedUiText(currentLang, "Installée dans l'application", "Implemented in the app", "In der App umgesetzt", "Uygulamaya eklendi", "Добавлено в приложение", "已在应用中实现", "Implementato nell'app")
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(localizedUiText(currentLang, "Proposer une amélioration", "Suggest an improvement", "Verbesserung vorschlagen", "İyileştirme öner", "Предложить улучшение", "提出改进建议", "Proponi un miglioramento"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(
                        localizedUiText(currentLang, "Partage une idée, signale un bug ou propose une amélioration. Tu pourras suivre la réponse du développeur ici.", "Share an idea, report a bug, or suggest an improvement. You can track the developer’s reply here.", "Teile eine Idee, melde einen Fehler oder schlage eine Verbesserung vor. Hier kannst du die Antwort des Entwicklers verfolgen.", "Fikrini paylaş, hata bildir veya iyileştirme öner. Geliştiricinin yanıtını buradan takip edebilirsin.", "Поделитесь идеей, сообщите об ошибке или предложите улучшение. Здесь можно следить за ответом разработчика.", "分享想法、报告错误或提出改进建议。你可以在这里查看开发者的回复。", "Condividi un’idea, segnala un bug o proponi un miglioramento. Qui potrai seguire la risposta dello sviluppatore."),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (session == null) {
                        Text(localizedUiText(currentLang, "Connecte-toi à ton compte pour envoyer une proposition.", "Sign in to submit a suggestion.", "Melde dich an, um einen Vorschlag einzureichen.", "Öneri göndermek için hesabına giriş yap.", "Войдите в аккаунт, чтобы отправить предложение.", "登录账号后即可提交建议。", "Accedi al tuo account per inviare un suggerimento."), color = MaterialTheme.colorScheme.primary)
                    } else {
                        OutlinedTextField(
                            value = title, onValueChange = { title = it.take(120) },
                            label = { Text(localizedUiText(currentLang, "Titre de la proposition", "Suggestion title", "Vorschlagstitel", "Öneri başlığı", "Заголовок предложения", "建议标题", "Titolo del suggerimento")) },
                            supportingText = { Text(localizedAppText(localizedAppText("${title.length}/120"))) },
                            singleLine = true, modifier = Modifier.fillMaxWidth()
                        )
                        var expanded by remember { mutableStateOf(false) }
                        Box {
                            OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
                                Text(categoryLabels[category] ?: localizedAppText(localizedAppText("Catégorie")))
                            }
                            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                                categoryLabels.forEach { (key, label) ->
                                    DropdownMenuItem(text = { Text(label) }, onClick = { category = key; expanded = false })
                                }
                            }
                        }
                        OutlinedTextField(
                            value = description, onValueChange = { description = it.take(4000) },
                            label = { Text(localizedUiText(currentLang, "Décris ton idée ou le problème", "Describe your idea or the issue", "Beschreibe deine Idee oder das Problem", "Fikrini veya sorunu açıkla", "Опишите идею или проблему", "描述你的想法或遇到的问题", "Descrivi la tua idea o il problema")) },
                            supportingText = { Text(localizedAppText(localizedAppText("${description.length}/4000 — ajoute des exemples si possible."))) },
                            minLines = 4, modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedButton(
                            onClick = { photoPicker.launch("image/*") },
                            enabled = !sending,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (selectedPhoto == null) localizedUiText(currentLang, "Joindre une photo (JPEG, PNG, WebP · 5 Mo max.)", "Attach a photo (JPEG, PNG, WebP · 5 MB max.)", "Foto anhängen (JPEG, PNG, WebP · max. 5 MB)", "Fotoğraf ekle (JPEG, PNG, WebP · en fazla 5 MB)", "Прикрепить фото (JPEG, PNG, WebP · до 5 МБ)", "附加照片（JPEG、PNG、WebP，最大 5 MB）", "Allega una foto (JPEG, PNG, WebP · max 5 MB)") else localizedUiText(currentLang, "Modifier la photo jointe", "Change attached photo", "Angehängtes Foto ändern", "Ekli fotoğrafı değiştir", "Изменить прикреплённое фото", "更换附加照片", "Modifica la foto allegata"))
                        }
                        selectedPhoto?.let { uri ->
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                AsyncImage(
                                    model = uri,
                                    contentDescription = "Aperçu de la photo jointe",
                                    modifier = Modifier.size(64.dp).clip(RoundedCornerShape(8.dp)),
                                    contentScale = ContentScale.Crop
                                )
                                Text(localizedUiText(currentLang, "Photo sélectionnée", "Photo selected", "Foto ausgewählt", "Fotoğraf seçildi", "Фото выбрано", "已选择照片", "Foto selezionata"), style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                TextButton(onClick = { selectedPhoto = null }, enabled = !sending) { Text(localizedUiText(currentLang, "Retirer", "Remove", "Entfernen", "Kaldır", "Удалить", "移除", "Rimuovi")) }
                            }
                        }
                        Button(
                            onClick = {
                                scope.launch {
                                    sending = true
                                    message = null
                                    val photoUri = selectedPhoto
                                    val photoData = runCatching {
                                        photoUri?.let { uri ->
                                            val mime = context.contentResolver.getType(uri)?.lowercase()
                                                ?: error("Format de photo inconnu.")
                                            require(mime in setOf("image/jpeg", "image/png", "image/webp")) {
                                                "Choisis une image JPEG, PNG ou WebP."
                                            }
                                            val bytes = withContext(Dispatchers.IO) {
                                                context.contentResolver.openInputStream(uri)?.use { input ->
                                                    val output = ByteArrayOutputStream()
                                                    val buffer = ByteArray(8192)
                                                    var total = 0
                                                    while (true) {
                                                        val count = input.read(buffer)
                                                        if (count < 0) break
                                                        total += count
                                                        require(total <= 5 * 1024 * 1024) { "La photo dépasse la limite de 5 Mo." }
                                                        output.write(buffer, 0, count)
                                                    }
                                                    output.toByteArray()
                                                } ?: error("Impossible de lire la photo sélectionnée.")
                                            }
                                            Triple(mime, bytes, uri)
                                        }
                                    }
                                    if (photoData.isFailure) {
                                        message = localizedFailureMessage(currentLang, photoData.exceptionOrNull(), "Photo invalide.")
                                        isError = true
                                        sending = false
                                        return@launch
                                    }
                                    auth.submitAppImprovement(
                                        title, description, category,
                                        aiSummary = "",
                                        aiCategory = category,
                                        aiQuestions = emptyList(),
                                        sourceLanguage = currentLang.code
                                    ).onSuccess { requestId ->
                                        var attachmentFailed = false
                                        photoData.getOrNull()?.let { (mime, bytes) ->
                                            val savedForRetry = runCatching {
                                                val submittingUserId = auth.currentSession()?.user_id
                                                    ?: error("Reconnecte-toi au compte qui a envoyé la proposition.")
                                                check(submittingUserId == session?.user_id) {
                                                    "Le compte a changé pendant l'envoi de la proposition."
                                                }
                                                withContext(Dispatchers.IO) {
                                                    File(context.filesDir, "pending_idea_photo_$requestId.bin").writeBytes(bytes)
                                                }
                                                check(prefs.edit()
                                                    .putString("pending_idea_photo_request_id", requestId)
                                                    .putString("pending_idea_photo_mime", mime)
                                                    .putString("pending_idea_photo_owner_id", submittingUserId)
                                                    .commit()) { "Impossible de conserver la photo pour une nouvelle tentative." }
                                                pendingPhotoRequestId = requestId
                                                pendingPhotoMime = mime
                                                pendingPhotoOwnerId = submittingUserId
                                                pendingPhotoBytes = bytes
                                                true
                                            }.getOrDefault(false)
                                            val uploadResult = if (
                                                savedForRetry && pendingPhotoOwnerId == auth.currentSession()?.user_id
                                            ) {
                                                auth.uploadAppImprovementAttachment(requestId, mime, bytes)
                                            } else {
                                                withContext(Dispatchers.IO) {
                                                    File(context.filesDir, "pending_idea_photo_$requestId.bin").delete()
                                                }
                                                prefs.edit()
                                                    .remove("pending_idea_photo_request_id")
                                                    .remove("pending_idea_photo_mime")
                                                    .remove("pending_idea_photo_owner_id")
                                                    .commit()
                                                pendingPhotoRequestId = null
                                                pendingPhotoMime = null
                                                pendingPhotoOwnerId = null
                                                pendingPhotoBytes = null
                                                Result.failure<Unit>(
                                                    IllegalStateException("Le compte a changé ou la sauvegarde locale de la photo a échoué.")
                                                )
                                            }
                                            uploadResult.onSuccess {
                                                    File(context.filesDir, "pending_idea_photo_$requestId.bin").delete()
                                                    prefs.edit()
                                                        .remove("pending_idea_photo_request_id")
                                                        .remove("pending_idea_photo_mime")
                                                        .remove("pending_idea_photo_owner_id")
                                                        .apply()
                                                    pendingPhotoRequestId = null
                                                    pendingPhotoMime = null
                                                    pendingPhotoOwnerId = null
                                                    pendingPhotoBytes = null
                                                }
                                                .onFailure { failure ->
                                                    attachmentFailed = true
                                                    message = if (savedForRetry) {
                                                        if (currentLang == AppLanguage.FR) {
                                                            "Proposition envoyée, mais la photo n'a pas pu être jointe. Tu pourras réessayer même après avoir fermé l'application."
                                                        } else {
                                                            "Proposition envoyée, mais la photo n'a pas pu être jointe : ${failure.message ?: "erreur inconnue"}. Tu pourras réessayer même après avoir fermé l'application."
                                                        }
                                                    } else {
                                                        "Proposition envoyée, mais la photo n'a pas pu être jointe et sa sauvegarde locale a échoué. Sélectionne à nouveau la photo pour réessayer."
                                                    }
                                                    if (!savedForRetry) {
                                                        pendingPhotoRequestId = null
                                                        pendingPhotoMime = null
                                                        pendingPhotoOwnerId = null
                                                        pendingPhotoBytes = null
                                                    }
                                                    isError = true
                                                }
                                        }
                                        title = ""
                                        description = ""
                                        selectedPhoto = null
                                        if (!attachmentFailed) {
                                            message = localizedUiText(currentLang, "Proposition envoyée. Tu recevras la réponse dans cette rubrique.", "Suggestion sent. You will receive the response in this section.", "Vorschlag gesendet. Du erhältst die Antwort in diesem Bereich.", "Öneri gönderildi. Yanıtı bu bölümde alacaksın.", "Предложение отправлено. Ответ появится в этом разделе.", "建议已发送。你将在此栏目收到回复。", "Suggerimento inviato. Riceverai la risposta in questa sezione.")
                                            isError = false
                                        }
                                        refresh(force = true)
                                    }.onFailure {
message = localizedFailureMessage(currentLang, it, "Envoi impossible.")
                                        isError = true
                                    }
                                    sending = false
                                }
                            },
                            enabled = !sending && pendingPhotoRequestId == null && title.trim().length >= 5 && description.trim().length >= 15,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (sending) CircularProgressIndicator(modifier = Modifier.size(17.dp), strokeWidth = 2.dp)
                            else Text(localizedUiText(currentLang, "Envoyer ma proposition", "Submit suggestion", "Vorschlag senden", "Öneriyi gönder", "Отправить предложение", "提交建议", "Invia suggerimento"))
                        }
                    }
                    if (pendingPhotoRequestId != null && pendingPhotoMime != null && pendingPhotoBytes != null) {
                        OutlinedButton(
                            onClick = {
                                val requestId = pendingPhotoRequestId
                                val mime = pendingPhotoMime
                                val bytes = pendingPhotoBytes
                                if (requestId != null && mime != null && bytes != null &&
                                    pendingPhotoOwnerId != null &&
                                    auth.currentSession()?.user_id == pendingPhotoOwnerId
                                ) {
                                    scope.launch {
                                        sending = true
                                        auth.uploadAppImprovementAttachment(requestId, mime, bytes)
                                            .onSuccess {
                                                File(context.filesDir, "pending_idea_photo_$requestId.bin").delete()
                                                prefs.edit()
                                                    .remove("pending_idea_photo_request_id")
                                                    .remove("pending_idea_photo_mime")
                                                    .remove("pending_idea_photo_owner_id")
                                                    .apply()
                                                pendingPhotoRequestId = null
                                                pendingPhotoMime = null
                                                pendingPhotoOwnerId = null
                                                pendingPhotoBytes = null
                                                message = localizedUiText(currentLang, "Photo jointe avec succès à ta proposition.", "Photo successfully attached to your suggestion.", "Foto erfolgreich an deinen Vorschlag angehängt.", "Fotoğraf önerine başarıyla eklendi.", "Фотография успешно прикреплена к предложению.", "照片已成功附加到建议。", "Foto allegata correttamente al suggerimento.")
                                                isError = false
                                                refresh(force = true)
                                            }
                                            .onFailure {
                                                message = localizedFailureMessage(currentLang, it, "Nouvel essai impossible. Réessaie plus tard.")
                                                isError = true
                                            }
                                        sending = false
                                    }
                                }
                            },
                            enabled = !sending,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (sending) "Nouvel essai…" else localizedUiText(currentLang, "Réessayer de joindre la photo", "Retry attaching photo", "Foto erneut anhängen", "Fotoğrafı yeniden ekle", "Повторить прикрепление фото", "重试附加照片", "Riprova ad allegare la foto"))
                        }
                    }
                    message?.let { Text(it, color = if (isError) Color(0xFFFCA5A5) else Color(0xFF86EFAC), style = MaterialTheme.typography.bodySmall) }
                }
            }
        }

        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (isDeveloper) localizedAppText(localizedAppText("Toutes les propositions · Développeur")) else localizedAppText(localizedAppText("Mes propositions")), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                TextButton(onClick = { refresh(force = true) }, enabled = !loading) {
                    if (loading) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp) else Text(localizedAppText(localizedAppText("Actualiser")))
                }
            }
        }

        if (session != null && requests.isEmpty() && !loading) {
            item { Text(localizedAppText(localizedAppText("Aucune proposition pour le moment.")), color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }

        items(requests, key = { it.id }) { item ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TranslatedIdeaText(
                            originalText = item.title,
                            sourceLanguage = item.sourceLanguage,
                            targetLanguage = currentLang,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            modifier = Modifier.weight(1f)
                        )
                        Text(statusLabels[item.status] ?: item.status, color = when (item.status) {
                            "accepted", "implemented" -> Color(0xFF86EFAC)
                            "rejected" -> Color(0xFFFCA5A5)
                            "needs_info" -> Color(0xFFFBBF24)
                            else -> Color(0xFFB8C3D1)
                        }, style = MaterialTheme.typography.labelSmall)
                    }
                    Text(categoryLabels[item.category] ?: item.category, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    TranslatedIdeaText(
                        originalText = item.description,
                        sourceLanguage = item.sourceLanguage,
                        targetLanguage = currentLang,
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (item.attachmentPath.isNotBlank()) {
                        TextButton(
                            onClick = {
                                scope.launch {
                                    openingPhoto = true
                                    auth.createAppImprovementAttachmentUrl(item.attachmentPath).onSuccess { url ->
                                        runCatching { uriHandler.openUri(url) }
                                            .onFailure { message = "Impossible d'ouvrir la photo."; isError = true }
                                    }.onFailure {
                                        message = localizedFailureMessage(currentLang, it, "Photo indisponible.")
                                        isError = true
                                    }
                                    openingPhoto = false
                                }
                            },
                            enabled = !openingPhoto
                        ) {
                            Text(if (openingPhoto) "Ouverture…" else "Voir la photo jointe")
                        }
                    }
                    if (isDeveloper) {
                        Text(localizedAppText(localizedAppText("Joueur : ${item.authorName}")), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (item.aiSummary.isNotBlank()) {
                            Text(localizedAppText(localizedAppText("Pré-analyse IA : ${item.aiSummary}")), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    if (item.replyHistory.isNotEmpty()) {
                        Text(localizedAppText(localizedAppText("Historique des réponses")), fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                        item.replyHistory.forEachIndexed { replyIndex, historicalReply ->
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    localizedAppText(localizedAppText("Réponse du développeur #${replyIndex + 1}")),
                                    fontWeight = FontWeight.SemiBold,
                                    style = MaterialTheme.typography.labelMedium
                                )
                                TranslatedIdeaText(
                                    originalText = historicalReply.text,
                                    sourceLanguage = historicalReply.language,
                                    targetLanguage = currentLang,
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text(
                                    historicalReply.createdAt,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else if (item.developerReply.isNotBlank()) {
                        Text(localizedAppText(localizedAppText("Réponse du développeur")), fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                        TranslatedIdeaText(
                            originalText = item.developerReply,
                            sourceLanguage = item.developerReplyLanguage,
                            targetLanguage = currentLang,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    if (isDeveloper) {
                        OutlinedButton(
                            onClick = { selected = item; reply = item.developerReply },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(localizedAppText(localizedAppText("Traiter cette proposition"))) }
                        OutlinedButton(
                            onClick = { deleteTarget = item },
                            enabled = !deleteBusy,
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(localizedAppText(localizedAppText("Supprimer cette proposition"))) }
                    }
                }
            }
        }
    }


    deleteTarget?.let { item ->
        AlertDialog(
            onDismissRequest = { if (!deleteBusy) deleteTarget = null },
            title = { Text(localizedAppText(localizedAppText("Supprimer définitivement ?"))) },
            text = {
                Text(localizedUiText(
                    currentLang,
                    "Cette action supprimera la proposition de tous les utilisateurs. Seul le développeur peut confirmer cette suppression.",
                    "This will permanently remove the suggestion for all users. Only the developer can confirm this deletion.",
                    "Dieser Vorschlag wird für alle Nutzer endgültig gelöscht. Nur der Entwickler kann dies bestätigen.",
                    "Bu öneri tüm kullanıcılardan kalıcı olarak silinir. Bu silme işlemini yalnızca geliştirici onaylayabilir.",
                    "Предложение будет окончательно удалено для всех пользователей. Подтвердить удаление может только разработчик.",
                    "此建议将从所有用户处永久删除。只有开发者可以确认删除。",
                    "La proposta verrà eliminata definitivamente per tutti gli utenti. Solo lo sviluppatore può confermare l'eliminazione."
                ))
            },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            deleteBusy = true
                            auth.deleteAppImprovement(item.id)
                                .onSuccess {
                                    requests = requests.filterNot { it.id == item.id }
                                    deleteTarget = null
                                    message = localizedUiText(currentLang, "Proposition supprimée.", "Suggestion deleted.", "Vorschlag gelöscht.", "Öneri silindi.", "Предложение удалено.", "建议已删除。", "Proposta eliminata.")
                                    isError = false
                                }
                                .onFailure {
message = localizedFailureMessage(currentLang, it, "Suppression impossible.")
                                    isError = true
                                }
                            deleteBusy = false
                        }
                    },
                    enabled = !deleteBusy
                ) { Text(if (deleteBusy) localizedAppText(localizedAppText("Suppression…")) else localizedAppText(localizedAppText("Supprimer"))) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }, enabled = !deleteBusy) {
                    Text(localizedAppText(localizedAppText("Annuler")))
                }
            }
        )
    }

    selected?.let { item ->
        var status by remember(item.id) { mutableStateOf(item.status.takeIf { it != "pending" } ?: "accepted") }
        AlertDialog(
            onDismissRequest = { if (!reviewBusy) selected = null },
            title = { Text(localizedAppText(localizedAppText("Répondre à la proposition"))) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TranslatedIdeaText(
                        originalText = item.title,
                        sourceLanguage = item.sourceLanguage,
                        targetLanguage = currentLang,
                        style = MaterialTheme.typography.titleSmall
                    )
                    TranslatedIdeaText(
                        originalText = item.description,
                        sourceLanguage = item.sourceLanguage,
                        targetLanguage = currentLang,
                        style = MaterialTheme.typography.bodySmall
                    )
                    var expanded by remember { mutableStateOf(false) }
                    Box {
                        OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
                            Text(statusLabels[status] ?: status)
                        }
                        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                            listOf("accepted", "rejected", "needs_info", "in_progress", "implemented").forEach { key ->
                                DropdownMenuItem(text = { Text(statusLabels[key] ?: key) }, onClick = { status = key; expanded = false })
                            }
                        }
                    }
                    OutlinedTextField(
                        value = reply, onValueChange = { reply = it.take(3000) },
                        label = { Text(localizedAppText(localizedAppText("Ta réponse au joueur"))) },
                        minLines = 3, modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            reviewBusy = true
                            auth.reviewAppImprovement(
                                item.id,
                                status,
                                reply,
                                replyLanguage = OnDeviceIdeaTranslator.resolveReplyLanguage(
                                    item.developerReply, item.developerReplyLanguage, reply, currentLang.code
                                )
                            )
                                .onSuccess {
                                    message = localizedUiText(currentLang, "Réponse enregistrée et visible par le joueur.", "Reply saved and visible to the player.", "Antwort gespeichert und für den Spieler sichtbar.", "Yanıt kaydedildi ve oyuncu tarafından görülebilir.", "Ответ сохранён и виден игроку.", "回复已保存，玩家可以查看。", "Risposta salvata e visibile al giocatore.")
                                    isError = false
                                    selected = null
                                    refresh(force = true)
                                }
                                .onFailure {
message = localizedFailureMessage(currentLang, it, "Enregistrement impossible.")
                                    isError = true
                                }
                            reviewBusy = false
                        }
                    },
                    enabled = !reviewBusy
                ) { Text(if (reviewBusy) localizedAppText(localizedAppText("Enregistrement…")) else localizedAppText(localizedAppText("Envoyer la réponse"))) }
            },
            dismissButton = {
                TextButton(onClick = { selected = null }, enabled = !reviewBusy) { Text(localizedAppText(localizedAppText("Annuler"))) }
            }
        )
    }
}
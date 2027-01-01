package com.landsofjail.assistant.update

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import com.landsofjail.assistant.BuildConfig
import com.landsofjail.assistant.model.AppLanguage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

private const val LATEST_RELEASE_API = "https://api.github.com/repos/macmaxpayne7700-sketch/-Loj-3/releases/latest"
private const val APK_MIME_TYPE = "application/vnd.android.package-archive"

@Composable
internal fun OptionalAppUpdateCard(language: AppLanguage) {
    fun t(fr: String, en: String, de: String, tr: String, ru: String, zh: String, it: String) =
        when (language) {
            AppLanguage.FR -> fr
            AppLanguage.EN -> en
            AppLanguage.DE -> de
            AppLanguage.TR -> tr
            AppLanguage.RU -> ru
            AppLanguage.ZH -> zh
            AppLanguage.IT -> it
        }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    var checking by remember { mutableStateOf(false) }
    var checked by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf(false) }
    var release by remember { mutableStateOf<AvailableAppRelease?>(null) }
    var downloadId by rememberSaveable { mutableStateOf<Long?>(null) }
    var downloadProgress by rememberSaveable { mutableStateOf(0) }
    var downloadedUri by rememberSaveable { mutableStateOf<String?>(null) }
    var downloadError by rememberSaveable { mutableStateOf(false) }
    var installPermissionRequired by rememberSaveable { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner, downloadedUri) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && downloadedUri != null) {
                installPermissionRequired = !context.packageManager.canRequestPackageInstalls()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(downloadId, downloadedUri) {
        val id = downloadId ?: return@LaunchedEffect
        if (downloadedUri != null) return@LaunchedEffect
        val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
            ?: run {
                downloadError = true
                return@LaunchedEffect
            }
        while (true) {
            val snapshot = withContext(Dispatchers.IO) {
                val query = DownloadManager.Query().setFilterById(id)
                manager.query(query)?.use { cursor ->
                    if (!cursor.moveToFirst()) null else {
                        val status = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                        val total = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
                        val soFar = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
                        Triple(status, total, soFar)
                    }
                }
            }
            if (snapshot == null) {
                downloadError = true
                break
            }
            val (status, total, soFar) = snapshot
            if (total > 0L) downloadProgress = ((soFar * 100L) / total).toInt().coerceIn(0, 100)
            when (status) {
                DownloadManager.STATUS_SUCCESSFUL -> {
                    downloadedUri = manager.getUriForDownloadedFile(id)?.toString()
                    if (downloadedUri == null) downloadError = true
                    break
                }
                DownloadManager.STATUS_FAILED -> {
                    downloadError = true
                    break
                }
                else -> delay(500)
            }
        }
    }

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                androidx.compose.material3.Icon(Icons.Outlined.SystemUpdate, contentDescription = null)
                Text(t("Mise à jour de l’application", "App update", "App-Update", "Uygulama güncellemesi", "Обновление приложения", "应用更新", "Aggiornamento app"), style = MaterialTheme.typography.titleMedium)
            }
            Text(
                t(
                    "Version installée : " + BuildConfig.VERSION_NAME + ". Les mises à jour sont facultatives. Tu peux continuer à utiliser l’application et vérifier les nouveautés ici quand tu le souhaites.",
                    "Installed version: " + BuildConfig.VERSION_NAME + ". Updates are optional. You can keep using the app and check for new versions here whenever you like.",
                    "Installierte Version: " + BuildConfig.VERSION_NAME + ". Updates sind freiwillig. Du kannst die App weiter nutzen und hier jederzeit nach neuen Versionen suchen.",
                    "Yüklü sürüm: " + BuildConfig.VERSION_NAME + ". Güncellemeler isteğe bağlıdır. Uygulamayı kullanmaya devam edebilir ve istediğin zaman buradan kontrol edebilirsin.",
                    "Установленная версия: " + BuildConfig.VERSION_NAME + ". Обновления необязательны. Можно продолжать пользоваться приложением и проверять новые версии здесь в любое время.",
                    "已安装版本：" + BuildConfig.VERSION_NAME + "。更新为可选项。你可以继续使用应用，并随时在此检查新版本。",
                    "Versione installata: " + BuildConfig.VERSION_NAME + ". Gli aggiornamenti sono facoltativi. Puoi continuare a usare l’app e controllare qui quando vuoi."
                ),
                style = MaterialTheme.typography.bodySmall
            )

            if (checking) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CircularProgressIndicator()
                    Text(t("Vérification des versions…", "Checking versions…", "Versionen werden geprüft…", "Sürümler kontrol ediliyor…", "Проверка версий…", "正在检查版本…", "Controllo versioni…"))
                }
            }
            if (checked && !checking) {
                when {
                    error -> Text(t("Vérification impossible pour le moment. Réessaie plus tard.", "Unable to check right now. Try again later.", "Prüfung derzeit nicht möglich. Bitte später erneut versuchen.", "Şu anda kontrol edilemiyor. Daha sonra tekrar dene.", "Сейчас не удалось проверить. Попробуйте позже.", "暂时无法检查，请稍后重试。", "Impossibile controllare ora. Riprova più tardi."))
                    release == null -> Text(t("Aucune version plus récente avec APK publiée. Tu peux continuer à utiliser cette version.", "No newer release with an APK is available. You can keep using this version.", "Keine neuere Version mit APK verfügbar. Du kannst diese Version weiterverwenden.", "APK içeren daha yeni bir sürüm yok. Bu sürümü kullanmaya devam edebilirsin.", "Новой версии с APK пока нет. Можно продолжать пользоваться этой версией.", "暂无包含 APK 的更新版本。你可以继续使用当前版本。", "Non è disponibile una versione più recente con APK. Puoi continuare a usare questa versione."))
                    else -> {
                        val available = release!!
                        Text(t("Nouvelle version disponible : " + available.version, "New version available: " + available.version, "Neue Version verfügbar: " + available.version, "Yeni sürüm mevcut: " + available.version, "Доступна новая версия: " + available.version, "发现新版本：" + available.version, "Nuova versione disponibile: " + available.version), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleSmall)
                        Text(t("Taille de l’APK : " + formatApkSize(available.apkSizeBytes), "APK size: " + formatApkSize(available.apkSizeBytes), "APK-Größe: " + formatApkSize(available.apkSizeBytes), "APK boyutu: " + formatApkSize(available.apkSizeBytes), "Размер APK: " + formatApkSize(available.apkSizeBytes), "APK 大小：" + formatApkSize(available.apkSizeBytes), "Dimensione APK: " + formatApkSize(available.apkSizeBytes)))
                        available.publishedAt?.let { date ->
                            Text(t("Publication : " + date, "Published: " + date, "Veröffentlicht: " + date, "Yayın tarihi: " + date, "Опубликовано: " + date, "发布日期：" + date, "Pubblicata: " + date), style = MaterialTheme.typography.bodySmall)
                        }
                        if (available.releaseNotes.isNotBlank()) Text(available.releaseNotes, style = MaterialTheme.typography.bodySmall, maxLines = 8)

                        when {
                            downloadId != null && downloadedUri == null && !downloadError -> {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    CircularProgressIndicator()
                                    Text(t("Téléchargement de l’APK : $downloadProgress %", "Downloading APK: $downloadProgress%", "APK-Download: $downloadProgress %", "APK indiriliyor: %$downloadProgress", "Загрузка APK: $downloadProgress %", "正在下载 APK：$downloadProgress%", "Download APK: $downloadProgress%"))
                                }
                            }
                            downloadError -> {
                                Text(t("Le téléchargement a échoué. Vérifie ta connexion puis réessaie.", "Download failed. Check your connection and try again.", "Download fehlgeschlagen. Prüfe deine Verbindung und versuche es erneut.", "İndirme başarısız. Bağlantını kontrol edip tekrar dene.", "Не удалось загрузить файл. Проверьте подключение и повторите попытку.", "下载失败。请检查网络后重试。", "Download non riuscito. Controlla la connessione e riprova."))
                                Button(onClick = {
                                    downloadId = null
                                    downloadedUri = null
                                    downloadProgress = 0
                                    downloadError = false
                                    enqueueApkDownload(context, available)?.let { downloadId = it } ?: run { downloadError = true }
                                }, modifier = Modifier.fillMaxWidth()) {
                                    Text(t("Réessayer le téléchargement", "Retry download", "Download wiederholen", "İndirmeyi yeniden dene", "Повторить загрузку", "重新下载", "Riprova il download"))
                                }
                            }
                            downloadedUri != null -> {
                                Text(t("APK téléchargé et prêt à installer.", "APK downloaded and ready to install.", "APK heruntergeladen und bereit zur Installation.", "APK indirildi ve kuruluma hazır.", "APK загружен и готов к установке.", "APK 已下载，可以安装。", "APK scaricato e pronto per l’installazione."))
                                if (installPermissionRequired) {
                                    Text(t("Autorise d’abord l’installation de cette application dans les paramètres Android, puis reviens ici.", "First allow this app to install unknown apps in Android settings, then return here.", "Erlaube zuerst in den Android-Einstellungen die Installation unbekannter Apps und kehre dann hierher zurück.", "Önce Android ayarlarında bu uygulamanın bilinmeyen uygulamaları yüklemesine izin ver, sonra buraya dön.", "Сначала разрешите этому приложению устанавливать неизвестные приложения в настройках Android, затем вернитесь сюда.", "请先在 Android 设置中允许此应用安装未知应用，然后返回此处。", "Consenti prima a questa app di installare app sconosciute nelle impostazioni Android, poi torna qui."))
                                }
                                Button(onClick = {
                                    installPermissionRequired = !context.packageManager.canRequestPackageInstalls()
                                    installDownloadedApk(context, downloadedUri!!)
                                }, modifier = Modifier.fillMaxWidth()) {
                                    Text(if (installPermissionRequired) t("Ouvrir l’autorisation Android", "Open Android permission", "Android-Berechtigung öffnen", "Android iznini aç", "Открыть разрешение Android", "打开 Android 权限", "Apri autorizzazione Android") else t("Installer la mise à jour", "Install update", "Update installieren", "Güncellemeyi yükle", "Установить обновление", "安装更新", "Installa aggiornamento"))
                                }
                            }
                            else -> {
                                Text(t("Le téléchargement se fera dans l’application. Android demandera ensuite de confirmer l’installation.", "The download will run in the app. Android will then ask you to confirm installation.", "Der Download erfolgt in der App. Android bittet anschließend um die Installationsbestätigung.", "İndirme uygulama içinde yapılır. Ardından Android kurulumu onaylamanı ister.", "Загрузка выполняется в приложении. Затем Android попросит подтвердить установку.", "下载将在应用内进行，随后 Android 会要求确认安装。", "Il download avverrà nell’app. Android chiederà poi di confermare l’installazione."), style = MaterialTheme.typography.bodySmall)
                                Button(onClick = {
                                    downloadError = false
                                    downloadProgress = 0
                                    downloadedUri = null
                                    downloadId = enqueueApkDownload(context, available)
                                    if (downloadId == null) downloadError = true
                                }, modifier = Modifier.fillMaxWidth()) {
                                    Text(t("Télécharger la mise à jour", "Download update", "Update herunterladen", "Güncellemeyi indir", "Скачать обновление", "下载更新", "Scarica aggiornamento"))
                                }
                            }
                        }
                    }
                }
            }
            OutlinedButton(
                onClick = {
                    checking = true
                    checked = false
                    error = false
                    release = null
                    scope.launch {
                        val result = withContext(Dispatchers.IO) {
                            runCatching {
                                val client = OkHttpClient.Builder()
                                    .connectTimeout(10, TimeUnit.SECONDS)
                                    .readTimeout(15, TimeUnit.SECONDS)
                                    .callTimeout(20, TimeUnit.SECONDS)
                                    .build()
                                val request = Request.Builder().url(LATEST_RELEASE_API)
                                    .header("Accept", "application/vnd.github+json")
                                    .header("X-GitHub-Api-Version", "2022-11-28").build()
                                client.newCall(request).execute().use { response ->
                                    check(response.isSuccessful) { "GitHub release request failed" }
                                    parseLatestAppRelease(response.body?.string().orEmpty())
                                }
                            }
                        }
                        result.onSuccess { candidate ->
                            release = candidate?.takeIf { isNewerAppVersion(it.version, BuildConfig.VERSION_NAME) }
                            error = false
                        }.onFailure { error = true }
                        checked = true
                        checking = false
                    }
                },
                enabled = !checking,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(t("Vérifier les mises à jour", "Check for updates", "Nach Updates suchen", "Güncellemeleri kontrol et", "Проверить обновления", "检查更新", "Controlla aggiornamenti"))
            }
        }
    }
}

private fun enqueueApkDownload(context: Context, release: AvailableAppRelease): Long? =
    runCatching {
        val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val request = DownloadManager.Request(Uri.parse(release.apkDownloadUrl))
            .setTitle("Lands of Jail Assistant ${release.version}")
            .setDescription("Téléchargement de la mise à jour")
            .setMimeType(APK_MIME_TYPE)
            .setAllowedOverMetered(true)
            .setAllowedOverRoaming(false)
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalFilesDir(
                context,
                Environment.DIRECTORY_DOWNLOADS,
                "LandsOfJailAssistant-${release.version}-${System.currentTimeMillis()}.apk"
            )
        manager.enqueue(request)
    }.getOrNull()

private fun installDownloadedApk(context: Context, uriString: String) {
    if (!context.packageManager.canRequestPackageInstalls()) {
        val settingsIntent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(settingsIntent)
        return
    }
    val installerIntent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(Uri.parse(uriString), APK_MIME_TYPE)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(installerIntent)
}

private fun formatApkSize(bytes: Long): String =
    if (bytes >= 1024L * 1024L) String.format(java.util.Locale.ROOT, "%.1f MB", bytes / (1024.0 * 1024.0))
    else String.format(java.util.Locale.ROOT, "%.0f KB", bytes / 1024.0)

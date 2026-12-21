package com.landsofjail.assistant.update

import android.content.Intent
import android.net.Uri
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.landsofjail.assistant.BuildConfig
import com.landsofjail.assistant.model.AppLanguage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

private const val LATEST_RELEASE_API = "https://api.github.com/repos/macmaxpayne7700-sketch/-Loj-3/releases/latest"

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
    val scope = rememberCoroutineScope()
    var checking by remember { mutableStateOf(false) }
    var checked by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf(false) }
    var release by remember { mutableStateOf<AvailableAppRelease?>(null) }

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
                    Text(t("Vérification de GitHub Releases…", "Checking GitHub Releases…", "GitHub Releases werden geprüft…", "GitHub Releases kontrol ediliyor…", "Проверка GitHub Releases…", "正在检查 GitHub Releases…", "Controllo GitHub Releases…"))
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
                        Text(t("Le téléchargement n’est pas automatique. La page officielle GitHub s’ouvrira ; Android demandera confirmation avant l’installation.", "Nothing downloads automatically. The official GitHub page will open; Android will ask before installation.", "Es wird nichts automatisch heruntergeladen. Die offizielle GitHub-Seite wird geöffnet; Android fragt vor der Installation nach.", "Otomatik indirme yapılmaz. Resmî GitHub sayfası açılır; Android kurulumdan önce onay ister.", "Автоматическая загрузка не выполняется. Откроется официальная страница GitHub; Android запросит подтверждение установки.", "不会自动下载。将打开 GitHub 官方页面；安装前 Android 会请求确认。", "Il download non è automatico. Si aprirà la pagina ufficiale GitHub; Android chiederà conferma prima dell’installazione."), style = MaterialTheme.typography.bodySmall)
                        Button(onClick = {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(available.releasePageUrl)))
                        }, modifier = Modifier.fillMaxWidth()) {
                            Text(t("Voir la mise à jour", "View update", "Update ansehen", "Güncellemeyi görüntüle", "Посмотреть обновление", "查看更新", "Visualizza aggiornamento"))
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

private fun formatApkSize(bytes: Long): String =
    if (bytes >= 1024L * 1024L) String.format(java.util.Locale.ROOT, "%.1f MB", bytes / (1024.0 * 1024.0))
    else String.format(java.util.Locale.ROOT, "%.0f KB", bytes / 1024.0)

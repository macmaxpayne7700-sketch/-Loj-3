package com.landsofjail.assistant.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Logout
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import com.landsofjail.assistant.model.AppLanguage
import com.landsofjail.assistant.model.SavedPlayerProfile

@Composable
internal fun SettingsScreenExtracted(
    currentLang: AppLanguage,
    onChangeLang: (AppLanguage) -> Unit,
    hasUsagePermission: Boolean,
    hasOverlayPermission: Boolean,
    alwaysKeepOverlay: Boolean,
    onToggleAlwaysKeepOverlay: (Boolean) -> Unit,
    packageFilter: String,
    onPackageFilterChange: (String) -> Unit,
    onOpenUsageSettings: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
    cloudProfiles: List<SavedPlayerProfile>,
    onRestoreCloudProfile: (SavedPlayerProfile, String) -> Unit
) {
    fun t(
        fr: String, en: String, de: String, tr: String, ru: String, zh: String,
        it: String = en, ja: String = en, ko: String = en
    ): String = when (currentLang) {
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

    var languageMenuExpanded by remember { mutableStateOf(false) }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        androidx.compose.material3.Icon(Icons.Outlined.Language, contentDescription = null)
                        Text(t("Langue", "Language", "Sprache", "Dil", "Язык", "语言", "Lingua", "言語", "언어"), style = MaterialTheme.typography.titleMedium)
                    }
                    androidx.compose.foundation.layout.Box {
                        androidx.compose.material3.OutlinedButton(
                            onClick = { languageMenuExpanded = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("${currentLang.label}  ▾")
                        }
                        androidx.compose.material3.DropdownMenu(
                            expanded = languageMenuExpanded,
                            onDismissRequest = { languageMenuExpanded = false }
                        ) {
                            AppLanguage.entries.forEach { lang ->
                                androidx.compose.material3.DropdownMenuItem(
                                    text = { Text(lang.label) },
                                    onClick = {
                                        languageMenuExpanded = false
                                        if (lang != currentLang) onChangeLang(lang)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
        item { SupabaseAccountCard(language = currentLang) }
        item { CloudPlayerProfileBackupCard(language = currentLang, localProfiles = cloudProfiles, onRestoreProfile = onRestoreCloudProfile) }
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        androidx.compose.material3.Icon(Icons.Outlined.Security, contentDescription = null)
                        Text(t("Autorisations Android", "Android permissions", "Android-Berechtigungen", "Android izinleri", "Разрешения Android", "Android 权限", "Autorizzazioni Android", "Android の権限", "Android 권한"), style = MaterialTheme.typography.titleMedium)
                    }
                    Text(t("Accès aux données d’utilisation", "Usage access", "Nutzungszugriff", "Kullanım erişimi", "Доступ к статистике использования", "使用情况访问", "Accesso ai dati di utilizzo", "使用状況へのアクセス", "사용 정보 접근") + " : " + if (hasUsagePermission) t("Activé", "Enabled", "Aktiviert", "Etkin", "Включено", "已启用", "Attivato", "有効", "사용") else t("À autoriser", "Needs permission", "Berechtigung erforderlich", "İzin gerekli", "Требуется разрешение", "需要授权", "Autorizzazione richiesta", "許可が必要", "권한 필요"))
                    Button(onClick = onOpenUsageSettings, modifier = Modifier.fillMaxWidth()) { Text(t("Ouvrir les paramètres d’utilisation", "Open usage settings", "Nutzungseinstellungen öffnen", "Kullanım ayarlarını aç", "Открыть настройки доступа", "打开使用情况设置", "Apri impostazioni di utilizzo", "使用状況の設定を開く", "사용 정보 설정 열기")) }
                    Text(t("Affichage par-dessus les autres applications", "Display over other apps", "Über anderen Apps anzeigen", "Diğer uygulamaların üzerinde göster", "Поверх других приложений", "显示在其他应用上层", "Visualizzazione sopra le altre app", "他のアプリの上に表示", "다른 앱 위에 표시") + " : " + if (hasOverlayPermission) t("Activé", "Enabled", "Aktiviert", "Etkin", "Включено", "已启用", "Attivato", "有効", "사용") else t("À autoriser", "Needs permission", "Berechtigung erforderlich", "İzin gerekli", "Требуется разрешение", "需要授权", "Autorizzazione richiesta", "許可が必要", "권한 필요"))
                    Button(onClick = onOpenOverlaySettings, modifier = Modifier.fillMaxWidth()) { Text(t("Autoriser l’affichage superposé", "Allow overlay display", "Overlay-Anzeige erlauben", "Üstte gösterime izin ver", "Разрешить отображение поверх окон", "允许悬浮显示", "Consenti visualizzazione in sovrimpressione", "オーバーレイ表示を許可", "오버레이 표시 허용")) }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(t("Garder la fenêtre flottante active", "Keep floating window active", "Schwebendes Fenster aktiv halten", "Yüzen pencereyi etkin tut", "Оставлять плавающее окно активным", "保持悬浮窗口启用", "Mantieni attiva la finestra mobile", "フローティングウィンドウを有効に保つ", "플로팅 창 활성 상태 유지"), modifier = Modifier.weight(1f))
                        Switch(checked = alwaysKeepOverlay, onCheckedChange = onToggleAlwaysKeepOverlay)
                    }
                }
            }
        }
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        androidx.compose.material3.Icon(Icons.Outlined.Tune, contentDescription = null)
                        Text(t("Détection du jeu", "Game detection", "Spielerkennung", "Oyun algılama", "Обнаружение игры", "游戏检测", "Rilevamento del gioco", "ゲーム検出", "게임 감지"), style = MaterialTheme.typography.titleMedium)
                    }
                    OutlinedTextField(
                        value = packageFilter,
                        onValueChange = onPackageFilterChange,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(t("Nom du paquet Android du jeu", "Game Android package name", "Android-Paketname des Spiels", "Oyunun Android paket adı", "Имя пакета Android игры", "游戏 Android 包名", "Nome pacchetto Android del gioco", "ゲームの Android パッケージ名", "게임 Android 패키지 이름")) },
                        singleLine = true
                    )
                }
            }
        }
    }
}

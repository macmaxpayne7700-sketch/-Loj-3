package com.landsofjail.assistant.ui

import android.content.Intent
import android.net.Uri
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
import androidx.compose.material.icons.outlined.ShoppingCart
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import com.landsofjail.assistant.model.AppLanguage
import com.landsofjail.assistant.model.SavedPlayerProfile
import com.landsofjail.assistant.model.ProgressionPlayerProfile
import java.io.File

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
    onRestoreCloudProfile: (SavedPlayerProfile, String, ProgressionPlayerProfile?) -> Unit,
    onRestoreCloudArchive: (File) -> Boolean
) {
    fun t(fr: String, en: String, de: String, tr: String, ru: String, zh: String): String =
        when (currentLang) {
            AppLanguage.FR -> fr
            AppLanguage.EN -> en
            AppLanguage.DE -> de
            AppLanguage.TR -> tr
            AppLanguage.RU -> ru
            AppLanguage.ZH -> zh
        }

    var languageMenuExpanded by remember { mutableStateOf(false) }
    val context = LocalContext.current
    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        androidx.compose.material3.Icon(Icons.Outlined.Language, contentDescription = null)
                        Text(t("Langue", "Language", "Sprache", "Dil", "Язык", "语言"), style = MaterialTheme.typography.titleMedium)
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
        item {
            CloudPlayerProfileBackupCard(
                language = currentLang,
                localProfiles = cloudProfiles,
                onRestoreProfile = onRestoreCloudProfile,
                onRestoreArchive = onRestoreCloudArchive
            )
        }
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        androidx.compose.material3.Icon(Icons.Outlined.ShoppingCart, contentDescription = null)
                        Text(t("Boutique de recharge", "Recharge store", "Auflade-Shop", "Yükleme mağazası", "Магазин пополнения", "充值商店"), style = MaterialTheme.typography.titleMedium)
                    }
                    Text(t("Acheter des Gold Cuffs sur le site GamerMall. Le paiement et la livraison sont gérés par le site externe.", "Buy Gold Cuffs on the GamerMall website. Payment and delivery are handled by the external site.", "Gold Cuffs auf der GamerMall-Website kaufen. Zahlung und Lieferung erfolgen über die externe Website.", "GamerMall web sitesinden Gold Cuffs satın alın. Ödeme ve teslimat harici site tarafından yönetilir.", "Покупайте Gold Cuffs на сайте GamerMall. Оплата и доставка выполняются на внешнем сайте.", "在 GamerMall 网站购买 Gold Cuffs。付款和发货由外部网站处理。"))
                    Button(onClick = {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.gamermall.net/global/loj/recharge")))
                    }, modifier = Modifier.fillMaxWidth()) {
                        Text(t("Ouvrir la boutique de recharge", "Open recharge store", "Auflade-Shop öffnen", "Yükleme mağazasını aç", "Открыть магазин пополнения", "打开充值商店"))
                    }
                }
            }
        }
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        androidx.compose.material3.Icon(Icons.Outlined.Security, contentDescription = null)
                        Text(t("Autorisations Android", "Android permissions", "Android-Berechtigungen", "Android izinleri", "Разрешения Android", "Android 权限"), style = MaterialTheme.typography.titleMedium)
                    }
                    Text(t("Accès aux données d’utilisation", "Usage access", "Nutzungszugriff", "Kullanım erişimi", "Доступ к статистике использования", "使用情况访问") + " : " + if (hasUsagePermission) t("Activé", "Enabled", "Aktiviert", "Etkin", "Включено", "已启用") else t("À autoriser", "Needs permission", "Berechtigung erforderlich", "İzin gerekli", "Требуется разрешение", "需要授权"))
                    Button(onClick = onOpenUsageSettings, modifier = Modifier.fillMaxWidth()) { Text(t("Ouvrir les paramètres d’utilisation", "Open usage settings", "Nutzungseinstellungen öffnen", "Kullanım ayarlarını aç", "Открыть настройки доступа", "打开使用情况设置")) }
                    Text(t("Affichage par-dessus les autres applications", "Display over other apps", "Über anderen Apps anzeigen", "Diğer uygulamaların üzerinde göster", "Поверх других приложений", "显示在其他应用上层") + " : " + if (hasOverlayPermission) t("Activé", "Enabled", "Aktiviert", "Etkin", "Включено", "已启用") else t("À autoriser", "Needs permission", "Berechtigung erforderlich", "İzin gerekli", "Требуется разрешение", "需要授权"))
                    Button(onClick = onOpenOverlaySettings, modifier = Modifier.fillMaxWidth()) { Text(t("Autoriser l’affichage superposé", "Allow overlay display", "Overlay-Anzeige erlauben", "Üstte gösterime izin ver", "Разрешить отображение поверх окон", "允许悬浮显示")) }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(t("Garder la fenêtre flottante active", "Keep floating window active", "Schwebendes Fenster aktiv halten", "Yüzen pencereyi etkin tut", "Оставлять плавающее окно активным", "保持悬浮窗口启用"), modifier = Modifier.weight(1f))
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
                        Text(t("Détection du jeu", "Game detection", "Spielerkennung", "Oyun algılama", "Обнаружение игры", "游戏检测"), style = MaterialTheme.typography.titleMedium)
                    }
                    OutlinedTextField(
                        value = packageFilter,
                        onValueChange = onPackageFilterChange,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(t("Nom du paquet Android du jeu", "Game Android package name", "Android-Paketname des Spiels", "Oyunun Android paket adı", "Имя пакета Android игры", "游戏 Android 包名")) },
                        singleLine = true
                    )
                }
            }
        }
    }
}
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
import androidx.compose.material.icons.outlined.Info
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
import com.landsofjail.assistant.data.SupabaseAuthRepository
import com.landsofjail.assistant.update.OptionalAppUpdateCard
import com.landsofjail.assistant.model.AppLanguage
import com.landsofjail.assistant.model.SavedPlayerProfile
import com.landsofjail.assistant.model.ProgressionPlayerProfile
import java.io.File

@Composable
internal fun SettingsScreenExtracted(
    currentLang: AppLanguage,
    onChangeLang: (AppLanguage) -> Unit,
    hasUsagePermission: Boolean,
    onOpenUsageSettings: () -> Unit,
    cloudProfiles: List<SavedPlayerProfile>,
    onRestoreCloudProfile: (SavedPlayerProfile, String, ProgressionPlayerProfile?, String) -> Unit,
    onRestoreMissingCloudProfiles: (List<SupabaseAuthRepository.GameAccountProfileCloud>) -> Unit,
    onRestoreCloudArchive: (File) -> Boolean,
    onExportLocalZip: () -> Unit,
    onImportLocalZip: () -> Unit,
    onPrepareProfileAdoption: () -> Unit,
    onAuthenticatedSession: (String) -> Unit,
    onSessionInvalidated: () -> Unit
) {
    fun t(fr: String, en: String, de: String, tr: String, ru: String, zh: String, it: String): String =
        when (currentLang) {
            AppLanguage.FR -> fr
            AppLanguage.EN -> en
            AppLanguage.DE -> de
            AppLanguage.TR -> tr
            AppLanguage.RU -> ru
            AppLanguage.ZH -> zh
            AppLanguage.IT -> it
        }

    var languageMenuExpanded by remember { mutableStateOf(false) }
    val context = LocalContext.current
    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            NordicPanelCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        androidx.compose.material3.Icon(Icons.Outlined.Language, contentDescription = null)
                        Text(t("Langue", "Language", "Sprache", "Dil", "Язык", "语言", "Lingua"), style = MaterialTheme.typography.titleMedium)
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
        item { OptionalAppUpdateCard(language = currentLang) }
        item { SupabaseAccountCard(language = currentLang, onAuthenticatedSession = onAuthenticatedSession, onSignedOut = onSessionInvalidated) }
        item {
            NordicPanelCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(t("Sauvegarde et restauration", "Backup and restore", "Sicherung und Wiederherstellung", "Yedekleme ve geri yükleme", "Резервное копирование и восстановление", "备份与恢复", "Backup e ripristino"), style = MaterialTheme.typography.titleLarge)
                    Text(t("Toutes les opérations sont regroupées ici : Cloud Supabase et archives ZIP locales.", "All backup operations are grouped here: Supabase cloud and local ZIP archives.", "Alle Sicherungsaktionen an einem Ort: Supabase-Cloud und lokale ZIP-Archive.", "Tüm yedekleme işlemleri burada: Supabase bulutu ve yerel ZIP arşivleri.", "Все операции резервного копирования здесь: облако Supabase и локальные ZIP-архивы.", "所有备份操作集中在这里：Supabase 云端和本地 ZIP 存档。", "Tutte le operazioni di backup sono qui: cloud Supabase e archivi ZIP locali."), style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(onClick = onExportLocalZip, modifier = Modifier.weight(1f)) {
                            Text(t("Exporter ZIP", "Export ZIP", "ZIP exportieren", "ZIP dışa aktar", "Экспорт ZIP", "导出 ZIP", "Esporta ZIP"))
                        }
                        Button(onClick = onImportLocalZip, modifier = Modifier.weight(1f)) {
                            Text(t("Importer ZIP", "Import ZIP", "ZIP importieren", "ZIP içe aktar", "Импорт ZIP", "导入 ZIP", "Importa ZIP"))
                        }
                    }
                    TextButton(onClick = onPrepareProfileAdoption, modifier = Modifier.fillMaxWidth()) {
                        Text(t("Préparer l’adoption du profil actif", "Prepare active profile adoption", "Übernahme des aktiven Profils vorbereiten", "Etkin profilin aktarımını hazırla", "Подготовить привязку активного профиля", "准备关联当前档案", "Prepara l’adozione del profilo attivo"))
                    }
                }
            }
        }
        item {
            CloudPlayerProfileBackupCard(
                language = currentLang,
                localProfiles = cloudProfiles,
                onRestoreProfile = onRestoreCloudProfile,
                onRestoreMissingProfiles = onRestoreMissingCloudProfiles,
                onRestoreArchive = onRestoreCloudArchive
            )
        }
        item {
            NordicPanelCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        androidx.compose.material3.Icon(Icons.Outlined.ShoppingCart, contentDescription = null)
                        Text(t("Boutique de recharge", "Recharge store", "Auflade-Shop", "Yükleme mağazası", "Магазин пополнения", "充值商店", "Negozio di ricarica"), style = MaterialTheme.typography.titleMedium)
                    }
                    Text(t("Acheter des Gold Cuffs sur le site GamerMall. Le paiement et la livraison sont gérés par le site externe.", "Buy Gold Cuffs on the GamerMall website. Payment and delivery are handled by the external site.", "Gold Cuffs auf der GamerMall-Website kaufen. Zahlung und Lieferung erfolgen über die externe Website.", "GamerMall web sitesinden Gold Cuffs satın alın. Ödeme ve teslimat harici site tarafından yönetilir.", "Покупайте Gold Cuffs на сайте GamerMall. Оплата и доставка выполняются на внешнем сайте.", "在 GamerMall 网站购买 Gold Cuffs。付款和发货由外部网站处理。", "Acquista Gold Cuffs sul sito GamerMall. Pagamento e consegna sono gestiti dal sito esterno."))
                    Button(onClick = {
                        val rechargeUri = Uri.parse("https://www.gamermall.net/global/loj/recharge")
                        try {
                            context.startActivity(Intent(Intent.ACTION_VIEW, rechargeUri))
                        } catch (_: android.content.ActivityNotFoundException) {
                            android.widget.Toast.makeText(
                                context,
                                t("Aucun navigateur disponible pour ouvrir la boutique.", "No browser is available to open the store.", "Kein Browser zum Öffnen des Shops verfügbar.", "Mağazayı açabilecek tarayıcı bulunamadı.", "Нет браузера для открытия магазина.", "没有可用于打开商店的浏览器。", "Nessun browser disponibile per aprire il negozio."),
                                android.widget.Toast.LENGTH_LONG
                            ).show()
                        }
                    }, modifier = Modifier.fillMaxWidth()) {
                        Text(t("Ouvrir la boutique de recharge", "Open recharge store", "Auflade-Shop öffnen", "Yükleme mağazasını aç", "Открыть магазин пополнения", "打开充值商店", "Apri il negozio di ricarica"))
                    }
                }
            }
        }
        item {
            NordicPanelCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        androidx.compose.material3.Icon(Icons.Outlined.Security, contentDescription = null)
                        Text(t("Autorisations Android", "Android permissions", "Android-Berechtigungen", "Android izinleri", "Разрешения Android", "Android 权限", "Autorizzazioni Android"), style = MaterialTheme.typography.titleMedium)
                    }
                    Text(t("Accès aux données d’utilisation", "Usage access", "Nutzungszugriff", "Kullanım erişimi", "Доступ к статистике использования", "使用情况访问", "Accesso ai dati di utilizzo") + " : " + if (hasUsagePermission) t("Activé", "Enabled", "Aktiviert", "Etkin", "Включено", "已启用", "Attivato") else t("À autoriser", "Needs permission", "Berechtigung erforderlich", "İzin gerekli", "Требуется разрешение", "需要授权", "Autorizzazione necessaria"))
                    Button(onClick = onOpenUsageSettings, modifier = Modifier.fillMaxWidth()) { Text(t("Ouvrir les paramètres d’utilisation", "Open usage settings", "Nutzungseinstellungen öffnen", "Kullanım ayarlarını aç", "Открыть настройки доступа", "打开使用情况设置", "Apri impostazioni di utilizzo")) }
                    Text(t("La détection fonctionne en arrière-plan avec l’accès aux données d’utilisation. Aucune fenêtre flottante ni autorisation de superposition n’est nécessaire.", "Background detection uses Usage Access. No floating window or overlay permission is required.", "Die Hintergrund-Erkennung verwendet den Nutzungszugriff. Kein schwebendes Fenster und keine Overlay-Berechtigung erforderlich.", "Arka plan algılama, kullanım erişimini kullanır. Yüzen pencere veya üst katman izni gerekmez.", "Фоновое обнаружение использует доступ к статистике. Плавающее окно и разрешение наложения не нужны.", "后台检测使用使用情况访问权限，不需要悬浮窗口或悬浮层权限。", "Il rilevamento in background usa l’accesso ai dati di utilizzo. Non servono finestre mobili né autorizzazioni overlay."))

                }
            }
        }
        item {
            NordicPanelCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        androidx.compose.material3.Icon(Icons.Outlined.Tune, contentDescription = null)
                        Text(t("Détection du jeu", "Game detection", "Spielerkennung", "Oyun algılama", "Обнаружение игры", "游戏检测", "Rilevamento del gioco"), style = MaterialTheme.typography.titleMedium)
                    }
                    var showDetectionInfo by remember { mutableStateOf(false) }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            t("Identification automatique du jeu", "Automatic game detection", "Automatische Spielerkennung", "Otomatik oyun algılama", "Автоматическое обнаружение игры", "自动识别游戏", "Rilevamento automatico del gioco"),
                            modifier = Modifier.weight(1f)
                        )
                        androidx.compose.material3.IconButton(onClick = { showDetectionInfo = true }) {
                            androidx.compose.material3.Icon(
                                androidx.compose.material.icons.Icons.Outlined.Info,
                                contentDescription = t("Informations sur la détection", "Detection information", "Informationen zur Erkennung", "Algılama bilgisi", "Информация об обнаружении", "检测说明", "Informazioni sul rilevamento")
                            )
                        }
                    }
                    if (showDetectionInfo) {
                        AlertDialog(
                            onDismissRequest = { showDetectionInfo = false },
                            title = { Text(t("Détection en arrière-plan", "Background detection", "Hintergrund-Erkennung", "Arka plan algılama", "Фоновое обнаружение", "后台检测", "Rilevamento in background")) },
                            text = {
                                Text(
                                    t(
                                        "L’application repère Land of Jail grâce à son identifiant Android en arrière-plan. Cet identifiant technique n’est pas affiché ni modifiable ici. Si le jeu change d’identifiant après une mise à jour, vérifie la fiche de l’application dans Paramètres Android > Applications. La détection ne lance aucune capture ni analyse automatiquement.",
                                        "The app identifies Land of Jail by its Android package identifier in the background. This technical value is not displayed or editable here. If the game changes it after an update, check the app details in Android Settings > Apps. Detection never starts a capture or analysis automatically.",
                                        "Die App erkennt Land of Jail anhand seiner Android-Paketkennung im Hintergrund. Dieser technische Wert wird hier weder angezeigt noch bearbeitet. Falls er sich nach einem Update ändert, prüfe die App-Details unter Android-Einstellungen > Apps. Die Erkennung startet niemals automatisch eine Aufnahme oder Analyse.",
                                        "Uygulama, Land of Jail oyununu Android paket kimliğiyle arka planda tanır. Bu teknik değer burada gösterilmez veya düzenlenmez. Oyun güncellemeden sonra kimliği değiştirirse Android Ayarları > Uygulamalar bölümündeki uygulama bilgilerini kontrol et. Algılama otomatik ekran görüntüsü veya analiz başlatmaz.",
                                        "Приложение распознаёт Land of Jail по идентификатору пакета Android в фоновом режиме. Здесь это техническое значение не отображается и не редактируется. Если после обновления игры оно изменится, проверь сведения о приложении в Настройки Android > Приложения. Обнаружение не запускает снимок или анализ автоматически.",
                                        "应用会在后台通过 Android 包标识识别 Land of Jail。此技术标识不会在此显示或编辑。如果游戏更新后标识发生变化，请在 Android 设置 > 应用中查看应用信息。检测不会自动启动截图或分析。",
                                        "L'app riconosce Land of Jail in background tramite il suo identificativo del pacchetto Android. Questo dato tecnico non viene mostrato né può essere modificato qui. Se l'identificativo cambia dopo un aggiornamento del gioco, controlla i dettagli dell'app in Impostazioni Android > App. Il rilevamento non avvia automaticamente screenshot o analisi."
                                    )
                                )
                            },
                            confirmButton = {
                                TextButton(onClick = { showDetectionInfo = false }) {
                                    Text(t("Compris", "Got it", "Verstanden", "Anladım", "Понятно", "知道了", "Ho capito"))
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}
package com.landsofjail.assistant.ui

import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.landsofjail.assistant.data.ProgressionProfileMigration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.landsofjail.assistant.model.*

@Composable
internal fun DashboardScreenExtracted(
    profileId: String,
    profileName: String,
    playerName: String,
    server: String,
    allianceName: String,
    allianceRank: String,
    currentLang: AppLanguage,
    hasUsagePermission: Boolean,
    isMonitoringRunning: Boolean,
    isGameForeground: Boolean,
    onOpenUsageSettings: () -> Unit,
    onStartMonitoring: () -> Unit,
    onStopMonitoring: () -> Unit,
    onAnalyzeScreenNow: () -> Unit,
    playerRole: PlayerRole,
    onSelectRole: (PlayerRole) -> Unit,
    currentPower: PowerMetric?,
    heroesCount: Int,
    robotsCount: Int,
    resourcesCount: Int,
    resourceRecords: List<ResourceRecord>,
    pendingImportsCount: Int,
    onAnalyzeImportedImages: () -> Unit,
    onPickImage: () -> Unit,
    onOpenHeroes: () -> Unit,
    onOpenRobots: () -> Unit,
        onOpenResources: () -> Unit,
    onOpenCoachResources: () -> Unit,
    onOpenResourceSubTab: (ResourceSubTab) -> Unit,
    onOpenEvents: () -> Unit,
    onOpenEventMode: (AdviceMode) -> Unit,
    onOpenCodes: () -> Unit,
    onOpenIdeas: () -> Unit,
    onOpenAlliance: () -> Unit,
    onOpenSettings: () -> Unit,
    // Injectable to let preview/tests render with fixture data without reading a real profile.
    coachObjectivesLoader: suspend (android.content.Context, String) -> List<ProgressionObjectiveSuggestion> = { appContext, activeProfileId ->
        suggestNextBuildingObjectives(ProgressionProfileMigration.load(appContext, activeProfileId))
    },
    onOpenRechargeStore: () -> Unit = {}
) {
    var showCaptureSettings by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var coachSuggestions by remember(profileId) {
        mutableStateOf<List<ProgressionObjectiveSuggestion>>(emptyList())
    }
    var coachProfileLoaded by remember(profileId) { mutableStateOf(false) }
    LaunchedEffect(context, lifecycleOwner, profileId) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            coachProfileLoaded = false
            coachSuggestions = emptyList()
            try {
                coachSuggestions = coachObjectivesLoader(context, profileId)
                coachProfileLoaded = true
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                coachSuggestions = emptyList()
                coachProfileLoaded = true
            }
        }
    }
    val displayedPlayerName = playerName.ifBlank { profileName }
    // Le médaillon du profil se resserre avant que les métadonnées ne soient comprimées sur téléphone.
    val compactIdentity = LocalConfiguration.current.screenWidthDp < 456
    // Les tablettes ont besoin d'une marge de composition plus généreuse que les téléphones.
    val dashboardSectionSpacing = dashboardSectionSpacing(LocalConfiguration.current.screenWidthDp).dp
    val dashboardHorizontalGutter = when (LocalConfiguration.current.screenWidthDp) {
        in 0..389 -> 12.dp
        in 390..719 -> 16.dp
        in 720..1079 -> 24.dp
        else -> 32.dp
    }
    val allPermissionsGranted = hasUsagePermission

    val dashboardShortcuts = listOf(
        DashboardShortcut(
            title = dashboardText(currentLang, "Héros", "Heroes", "Helden", "Kahramanlar", "Герои", "英雄", "Eroi"),
            description = dashboardText(currentLang, "Gérer tes héros et leur progression.", "Manage heroes and their progression.", "Helden und Fortschritt verwalten.", "Kahramanları ve gelişimlerini yönet.", "Управление героями и их развитием.", "管理英雄及其成长。", "Gestisci gli eroi e la loro progressione."),
            icon = Icons.Outlined.Groups,
            onClick = onOpenHeroes,
            accentColor = Color(dashboardShortcutAccentArgb(0))
        ),
        DashboardShortcut(
            title = dashboardText(currentLang, "Robots", "Robots", "Roboter", "Robotlar", "Роботы", "机器人", "Robot"),
            description = dashboardText(currentLang, "Suivre les robots et leurs améliorations.", "Track robots and their upgrades.", "Roboter und Verbesserungen verfolgen.", "Robotları ve geliştirmelerini takip et.", "Отслеживание роботов и улучшений.", "跟踪机器人及其升级。", "Segui i robot e i loro potenziamenti."),
            icon = Icons.Outlined.SmartToy,
            onClick = onOpenRobots,
            accentColor = Color(dashboardShortcutAccentArgb(1))
        ),
        DashboardShortcut(
            title = dashboardText(currentLang, "Ressources", "Resources", "Ressourcen", "Kaynaklar", "Ресурсы", "资源", "Risorse"),
            description = dashboardText(currentLang, "Inventaire et calculateurs de ressources.", "Resource inventory and calculators.", "Ressourceninventar und Rechner.", "Kaynak envanteri ve hesaplayıcılar.", "Инвентарь и калькуляторы ресурсов.", "资源库存与计算器。", "Inventario e calcolatori delle risorse."),
            icon = Icons.Outlined.Inventory2,
            onClick = onOpenResources,
            accentColor = Color(dashboardShortcutAccentArgb(2))
        ),
        DashboardShortcut(
            title = dashboardText(currentLang, "Événements", "Events", "Events", "Etkinlikler", "События", "活动", "Eventi"),
            description = dashboardText(currentLang, "Conseils tactiques et préparation des événements.", "Tactical advice and event preparation.", "Taktische Tipps und Eventvorbereitung.", "Taktik önerileri ve etkinlik hazırlığı.", "Тактические советы и подготовка к событиям.", "活动战术建议与准备。", "Consigli tattici e preparazione agli eventi."),
            icon = Icons.Outlined.Event,
            onClick = onOpenEvents,
            accentColor = Color(dashboardShortcutAccentArgb(3))
        ),
        DashboardShortcut(
            title = dashboardText(currentLang, "Codes", "Codes", "Codes", "Kodlar", "Коды", "兑换码", "Codici"),
            description = dashboardText(currentLang, "Consulter les codes de récompense.", "Browse reward codes.", "Belohnungscodes ansehen.", "Ödül kodlarını görüntüle.", "Просмотр кодов наград.", "查看奖励兑换码。", "Consulta i codici ricompensa."),
            icon = Icons.Outlined.Redeem,
            onClick = onOpenCodes,
            accentColor = Color(dashboardShortcutAccentArgb(4))
        ),
        DashboardShortcut(
            title = dashboardText(currentLang, "Idées", "Ideas", "Ideen", "Fikirler", "Идеи", "想法", "Idee"),
            description = dashboardText(currentLang, "Retrouver les idées et suggestions.", "Browse ideas and suggestions.", "Ideen und Vorschläge ansehen.", "Fikir ve önerileri görüntüle.", "Просмотр идей и предложений.", "查看想法与建议。", "Consulta idee e suggerimenti."),
            icon = Icons.Outlined.Lightbulb,
            onClick = onOpenIdeas,
            accentColor = Color(dashboardShortcutAccentArgb(5))
        ),
        DashboardShortcut(
            title = dashboardText(currentLang, "Alliance", "Alliance", "Allianz", "İttifak", "Альянс", "联盟", "Alleanza"),
            description = dashboardText(currentLang, "Membres, annonces et coordination.", "Members, announcements and coordination.", "Mitglieder, Ankündigungen und Koordination.", "Üyeler, duyurular ve koordinasyon.", "Участники, объявления и координация.", "成员、公告与协作。", "Membri, annunci e coordinamento."),
            icon = Icons.Outlined.Shield,
            onClick = onOpenAlliance,
            accentColor = Color(dashboardShortcutAccentArgb(6))
        ),
        DashboardShortcut(
            title = dashboardText(currentLang, "Paramètres", "Settings", "Einstellungen", "Ayarlar", "Настройки", "设置", "Impostazioni"),
            description = dashboardText(currentLang, "Compte, langue et options de l’application.", "Account, language and app options.", "Konto, Sprache und App-Optionen.", "Hesap, dil ve uygulama seçenekleri.", "Аккаунт, язык и настройки приложения.", "账号、语言与应用选项。", "Account, lingua e opzioni dell'app."),
            icon = Icons.Outlined.Settings,
            onClick = onOpenSettings,
            accentColor = Color(dashboardShortcutAccentArgb(7))
        )
    )


    // Les outils déjà présents dans l'écran Ressources restent intacts ; cette
    // seconde entrée les rend directement accessibles depuis l'accueil.
    val calculatorShortcuts = ResourceSubTab.entries
        .filter { it != ResourceSubTab.INVENTAIRE }
        .mapIndexed { index, tab ->
            DashboardShortcut(
                title = tab.labelFor(currentLang),
                description = when (tab) {
                    ResourceSubTab.BATIMENTS -> dashboardText(currentLang, "Bureau du directeur et 10 autres bâtiments : coûts, durées et prérequis.", "Warden Office and 10 other buildings: costs, times and prerequisites.", "Wachbüro und 10 weitere Gebäude: Kosten, Zeiten und Voraussetzungen.", "Müdür Ofisi ve 10 bina daha: maliyet, süre ve ön koşullar.", "Офис надзирателя и ещё 10 зданий: стоимость, время и требования.", "典狱长办公室及另外10座建筑：成本、时间和前置条件。", "Ufficio del direttore e altri 10 edifici: costi, tempi e prerequisiti.")
                    ResourceSubTab.FORTICLAD -> dashboardText(currentLang, "Coûts des paliers FC1 à FC10 pour chacun des bâtiments Forticlad.", "FC1–FC10 stage costs for each Forticlad building.", "Kosten der FC1–FC10-Stufen für jedes Forticlad-Gebäude.", "Her Forticlad binası için FC1–FC10 kademe maliyetleri.", "Стоимость этапов FC1–FC10 для каждого здания Forticlad.", "各座Forticlad建筑FC1至FC10阶段成本。", "Costi delle fasi FC1–FC10 per ogni edificio Forticlad.")
                    ResourceSubTab.FORTICLAD_LAB -> dashboardText(currentLang, "Calculer l’Hyperalliage restant pour les recherches Forticlad et suivre les paliers.", "Calculate remaining Hyperalloy for Forticlad research and track tiers.", "Verbleibendes Hyperlegierung für Forticlad-Forschung berechnen und Stufen verfolgen.", "Forticlad araştırmaları için kalan Hiperalaşımı hesapla ve kademeleri takip et.", "Расчёт оставшегося гиперсплава для исследований Forticlad и отслеживание этапов.", "计算Forticlad研究剩余超合金并跟踪阶段。", "Calcola l’Iperlega rimanente per la ricerca Forticlad e segui le fasi.")
                    ResourceSubTab.HEROS_OBJETS -> dashboardText(currentLang, "Éclats héros : stock, besoin et manque de 1★ à 5★ ; tomes de troupes : Sceau de sagesse et Sceau de connaissance par palier.", "Hero shards: owned, required and missing from 1★ to 5★; troop tomes: Seal of Wisdom and Seal of Knowledge by tier.", "Heldenfragmente: Bestand, Bedarf und Fehlmenge von 1★ bis 5★; Truppenbücher: Siegel der Weisheit und Erkenntnis je Stufe.", "Kahraman parçaları: 1★–5★ sahip olunan, gereken ve eksik; birlik tomarları: kademeye göre Bilgelik ve Bilgi Mührü.", "Осколки героев: есть, требуется и не хватает от 1★ до 5★; фолианты войск: печати мудрости и знаний по уровням.", "英雄碎片：1★至5★库存、需求和缺口；部队典籍：按阶段计算智慧印记与知识印记。", "Frammenti eroe: disponibili, necessari e mancanti da 1★ a 5★; tomi truppe: Sigillo della saggezza e della conoscenza per livello.")
                    ResourceSubTab.ROUTINE -> dashboardText(currentLang, "Retrouver les routines et minuteurs hors-jeu.", "Open offline routines and timers.", "Offline-Routinen und Timer öffnen.", "Oyun dışı rutinleri ve zamanlayıcıları aç.", "Открыть таймеры и распорядок вне игры.", "打开离线日常与计时器。", "Apri routine e timer fuori dal gioco.")
                    ResourceSubTab.PREPA_SVS -> dashboardText(currentLang, "Checklist SvS, points, entraînement T1–T11, ratio de ralliement et totaux globaux des 4 arbres de recherche (pas de coût par niveau).", "SvS checklist, points, T1–T11 troop training, rally ratios and whole-tree totals for 4 research trees (no per-level costs).", "SvS-Checkliste, Punkte, Truppenausbildung T1–T11, Rallye-Verhältnis und Gesamtwerte der 4 Forschungsbäume (keine Levelkosten).", "SvS kontrol listesi, puanlar, T1–T11 birlik eğitimi, rally oranı ve 4 araştırma ağacının genel toplamları (seviye başına maliyet yok).", "Чек-лист SvS, очки, обучение T1–T11, соотношение ралли и общие итоги 4 веток исследований (без стоимости по уровням).", "SvS清单、积分、T1–T11部队训练、集结比例及4条研究树总览（无逐级成本）。", "Checklist SvS, punti, addestramento T1–T11, rapporto rally e totali dei 4 alberi di ricerca (senza costi per livello).")
                    ResourceSubTab.OBJECTIFS -> dashboardText(currentLang, "Consulter et suivre les objectifs du profil.", "Review and track profile objectives.", "Profilziele ansehen und verfolgen.", "Profil hedeflerini görüntüle ve takip et.", "Просмотр и отслеживание целей профиля.", "查看并跟踪档案目标。", "Consulta e monitora gli obiettivi del profilo.")
                    ResourceSubTab.EVENEMENTS -> dashboardText(currentLang, "Retrouver le journal et le suivi des événements.", "Open the event journal and tracking.", "Ereignisprotokoll und Verlauf öffnen.", "Etkinlik günlüğünü ve takibini aç.", "Открыть журнал и отслеживание событий.", "打开活动日志与跟踪。", "Apri il registro e il monitoraggio degli eventi.")
                    ResourceSubTab.COACH -> dashboardText(currentLang, "Suivre bâtiments, héros, recherches, robots, noyaux, équipement et troupes ; vérifier les niveaux avant calcul et enregistrer les objectifs du profil.", "Track buildings, heroes, research, robots, cores, equipment and troops; verify levels before calculations and save profile goals.", "Gebäude, Helden, Forschung, Roboter, Kerne, Ausrüstung und Truppen verfolgen; Level vor Berechnungen prüfen und Profilziele speichern.", "Binaları, kahramanları, araştırmaları, robotları, çekirdekleri, ekipmanı ve birlikleri takip et; hesaplamadan önce seviyeleri doğrula ve profil hedeflerini kaydet.", "Отслеживание зданий, героев, исследований, роботов, ядер, снаряжения и войск; проверка уровней перед расчётами и сохранение целей профиля.", "跟踪建筑、英雄、研究、机器人、核心、装备和部队；计算前确认等级并保存档案目标。", "Monitora edifici, eroi, ricerche, robot, nuclei, equipaggiamento e truppe; verifica i livelli prima dei calcoli e salva gli obiettivi del profilo.")
                    ResourceSubTab.INVENTAIRE -> dashboardText(currentLang, "Consulter l’inventaire.", "View inventory.", "Inventar ansehen.", "Envanteri görüntüle.", "Просмотр инвентаря.", "查看库存。", "Consulta l'inventario.")
                },
                icon = when (tab) {
                    ResourceSubTab.BATIMENTS -> Icons.Outlined.Apartment
                    ResourceSubTab.FORTICLAD -> Icons.Outlined.Domain
                    ResourceSubTab.FORTICLAD_LAB -> Icons.Outlined.Science
                    ResourceSubTab.HEROS_OBJETS -> Icons.Outlined.AutoAwesome
                    ResourceSubTab.ROUTINE -> Icons.Outlined.Timer
                    ResourceSubTab.PREPA_SVS -> Icons.Outlined.Flag
                    ResourceSubTab.OBJECTIFS -> Icons.Outlined.TrackChanges
                    ResourceSubTab.EVENEMENTS -> Icons.Outlined.EventNote
                    ResourceSubTab.COACH -> Icons.Outlined.Psychology
                    ResourceSubTab.INVENTAIRE -> Icons.Outlined.Inventory2
                },
                onClick = { onOpenResourceSubTab(tab) },
                accentColor = Color(dashboardShortcutAccentArgb(index + 8))
            )
        }


    // Palette bleu nuit plus lumineuse : conserve le contraste tout en donnant
    // davantage de profondeur au tableau de bord moderne.
    val dashboardNavy = Color(0xFF06172B)
    val dashboardPanel = Color(0xFF0D2B49)
    val dashboardPanelRaised = Color(0xFF17466F)
    val currentMonth = java.util.Calendar.getInstance().get(java.util.Calendar.MONTH) + 1
    // Palette nordique stable : l'or doit rester visible toute l'année,
    // sans basculer vers un accent saisonnier bleu qui efface les cadres dorés.
    val dashboardGold = Color(0xFFFFC857)
    val dashboardIce = Color(0xFF67D8FF)
    val dashboardWhite = Color(0xFFF4F7FC)
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = dashboardGold, onPrimary = dashboardNavy,
            secondary = dashboardIce, onSecondary = dashboardNavy,
            tertiary = dashboardGold,
            background = dashboardNavy, onBackground = dashboardWhite,
            surface = dashboardPanel, onSurface = dashboardWhite,
            surfaceVariant = dashboardPanel, onSurfaceVariant = Color(0xFFBED0E3),
            primaryContainer = dashboardPanelRaised, onPrimaryContainer = dashboardWhite,
            secondaryContainer = dashboardPanelRaised, onSecondaryContainer = dashboardWhite
        )
    ) {
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF0A3156), dashboardNavy, Color(0xFF123F66)))), contentAlignment = Alignment.TopCenter) {
        // Lumières d'ambiance glacées derrière les panneaux : elles renforcent le relief
        // sans gêner les contrôles ni les zones tactiles.
        Box(
            Modifier.align(Alignment.TopStart).offset(x = (-150).dp, y = 170.dp).size(420.dp)
                .background(
                    Brush.radialGradient(listOf(Color(0x553DAEFF), Color(0x163DAEFF), Color.Transparent)),
                    RoundedCornerShape(210.dp)
                )
        )
        Box(
            Modifier.align(Alignment.CenterEnd).offset(x = 190.dp, y = 80.dp).size(390.dp)
                .background(
                    Brush.radialGradient(listOf(Color(0x443B9EFF), Color(0x123B9EFF), Color.Transparent)),
                    RoundedCornerShape(195.dp)
                )
        )
        // Contre-lumière basse bleu glacier : équilibre les halos latéraux
        // et évite que le bas du tableau ne retombe visuellement dans le noir.
        Box(
            Modifier.align(Alignment.BottomStart).offset(x = 95.dp, y = 125.dp).size(480.dp)
                .background(
                    Brush.radialGradient(
                        listOf(Color(0x333CBAFF), Color(0x163CBAFF), Color.Transparent)
                    ),
                    RoundedCornerShape(240.dp)
                )
        )
        LazyColumn(
            modifier = Modifier.fillMaxWidth().widthIn(max = dashboardContentMaxWidth(LocalConfiguration.current.screenWidthDp).dp).padding(horizontal = dashboardHorizontalGutter, vertical = 16.dp).testTag("dashboard-content"),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(dashboardSectionSpacing)
        ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                elevation = CardDefaults.cardElevation(defaultElevation = 9.dp),
                border = androidx.compose.foundation.BorderStroke(2.dp, Brush.horizontalGradient(listOf(Color(0xFFFFE6A3), dashboardGold, dashboardIce, dashboardGold)))
            ) {
                Row(
                    Modifier.fillMaxWidth()
                        .background(Brush.linearGradient(listOf(Color(0xFF245F8B), Color(0xFF10395F), Color(0xFF071B30))))
                        .border(1.dp, Brush.verticalGradient(listOf(Color(0x88FFFFFF), dashboardIce.copy(alpha = 0.32f), dashboardGold.copy(alpha = 0.38f))), RoundedCornerShape(16.dp))
                        .padding(start = 14.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .shadow(9.dp, CircleShape)
                            .clip(CircleShape)
                            .background(Brush.radialGradient(listOf(Color(0xFF47799D), Color(0xFF173F63), Color(0xFF09233D))))
                            .border(
                                1.5.dp,
                                Brush.sweepGradient(listOf(Color(0xFFFFE6A3), dashboardGold, dashboardIce, dashboardGold)),
                                CircleShape
                            )
                            .padding(5.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(id = com.landsofjail.assistant.SeasonalLauncherIcon.drawableForMonth(java.util.Calendar.getInstance().get(java.util.Calendar.MONTH) + 1)),
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("LAND OF JAIL", color = Color(0xFFFFD978), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("ASSISTANT", color = Color(0xFFE7F2FF), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        Text(dashboardBannerTitle(currentLang), color = Color(0xFFFFE6A3), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Outlined.Settings, contentDescription = dashboardText(currentLang, "Paramètres", "Settings", "Einstellungen", "Ayarlar", "Настройки", "设置", "Impostazioni"), tint = dashboardGold)
                    }
                }
            }
        }

        item {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val availableWidth = maxWidth.value.toInt()
                val bannerHeight = dashboardHeroBannerHeightDp(availableWidth).dp
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(bannerHeight.coerceIn(148.dp, 270.dp))
                        .shadow(22.dp, RoundedCornerShape(24.dp))
                        .clip(RoundedCornerShape(24.dp))
                        .border(3.dp, Brush.horizontalGradient(listOf(Color(0xFFFFF0C2), dashboardGold, dashboardIce, dashboardGold, Color(0xFFFFE6A3))), RoundedCornerShape(24.dp))
                ) {
                    Image(
                        painter = painterResource(id = com.landsofjail.assistant.R.drawable.wolf_dashboard_1200),
                        // The banner title already identifies this decorative prison artwork.
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Black.copy(alpha = 0.06f),
                                        Color.Black.copy(alpha = 0.18f)
                                    )
                                )
                            )
                    )
                    // Liseré saisonnier discret : reprend l'accent du thème
                    // sans masquer l'illustration de la prison ni réduire le contraste du titre.
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .height(3.dp)
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        dashboardGold.copy(alpha = 0.72f),
                                        dashboardIce,
                                        dashboardGold.copy(alpha = 0.72f)
                                    )
                                )
                            )
                    )
                    // Un second chanfrein intérieur donne de l'épaisseur au cadre sans recouvrir l'illustration.
                    Box(
                        Modifier.align(Alignment.Center).fillMaxSize().padding(5.dp)
                            .border(
                                1.5.dp,
                                Brush.linearGradient(listOf(Color(0xFFFFF0C2), dashboardIce.copy(alpha = 0.88f), dashboardGold.copy(alpha = 0.82f), Color(0xFF5C91B5))),
                                RoundedCornerShape(19.dp)
                            )
                    )
                    // Quatre agrafes métalliques encadrent l'illustration sans masquer le loup.
                    listOf(
                        Alignment.TopStart to true,
                        Alignment.TopEnd to true,
                        Alignment.BottomStart to false,
                        Alignment.BottomEnd to false
                    ).forEach { (corner, topEdge) ->
                        Box(
                            Modifier.align(corner).padding(7.dp).width(34.dp).height(3.dp)
                                .background(Brush.horizontalGradient(listOf(Color(0xFFFFF0C2), dashboardGold, dashboardIce)))
                        )
                        Box(
                            Modifier.align(corner).padding(7.dp).width(3.dp).height(24.dp)
                                .background(Brush.verticalGradient(listOf(Color(0xFFFFF0C2), dashboardGold, dashboardIce)))
                        )
                    }
                    Box(
                        Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(22.dp)
                            .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0x66051A2D))))
                    )
                }
            }
        }

        // Game identity is sourced from the active profile's alliance workspace,
        // never from a hard-coded alliance or the local profile nickname.
        // Hero joueur : panneau d'identité plus illustré, sans inventer de portrait.
        // Le loup est la mascotte de l'application ; les données affichées viennent du profil actif.
        if (displayedPlayerName.isNotBlank() || server.isNotBlank() || allianceName.isNotBlank() || allianceRank.isNotBlank() || currentPower != null) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth().shadow(5.dp, RoundedCornerShape(22.dp)),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                    elevation = CardDefaults.cardElevation(defaultElevation = 14.dp),
                    border = androidx.compose.foundation.BorderStroke(
                        2.dp,
                        Brush.sweepGradient(listOf(Color(0xFFFFF0C4), dashboardGold, dashboardIce, Color(0xFF8C672C), dashboardGold))
                    )
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                1.dp,
                                Brush.verticalGradient(listOf(Color(0x66FFFFFF), Color(0x223DAEFF), Color(0x665B9CC6))),
                                RoundedCornerShape(20.dp)
                            )
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        Color(0xFF225D88),
                                        Color(0xFF10395F),
                                        Color(0xFF071B30)
                                    )
                                )
                            )
                    ) {
                        // Chanfrein intérieur : donne de la profondeur au panneau profil sans couvrir ses données.
                        Box(
                            Modifier.align(Alignment.Center).fillMaxSize().padding(5.dp)
                                .border(
                                    1.5.dp,
                                    Brush.linearGradient(listOf(Color(0xFFFFF0C2), dashboardIce.copy(alpha = 0.78f), dashboardGold.copy(alpha = 0.76f), Color(0xFF5C91B5))),
                                    RoundedCornerShape(17.dp)
                                )
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .size(148.dp)
                                .offset(x = 42.dp, y = (-58).dp)
                                .clip(RoundedCornerShape(90.dp))
                                .background(dashboardIce.copy(alpha = 0.07f))
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .offset(x = (-42).dp)
                                .size(168.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.radialGradient(
                                        listOf(Color(0x443DAEFF), Color(0x1B3DAEFF), Color.Transparent)
                                    )
                                )
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = if (compactIdentity) 10.dp else 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(if (compactIdentity) 8.dp else 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(if (compactIdentity) 66.dp else 86.dp)
                                    .shadow(12.dp, CircleShape)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.radialGradient(
                                            listOf(
                                                Color(0xFF3B6383),
                                                Color(0xFF153D61),
                                                Color(0xFF09233D)
                                            )
                                        )
                                    )
                                    .border(
                                        2.5.dp,
                                        Brush.sweepGradient(listOf(Color(0xFFFFF0C2), dashboardGold, dashboardIce, dashboardGold, Color(0xFFFFE6A3))),
                                        CircleShape
                                    )
                                    .padding(7.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    painter = painterResource(
                                        id = com.landsofjail.assistant.SeasonalLauncherIcon.drawableForMonth(currentMonth)
                                    ),
                                    contentDescription = dashboardText(
                                        currentLang,
                                        "Mascotte loup de l’application",
                                        "App wolf mascot",
                                        "Wolf-Maskottchen der App",
                                        "Uygulama kurt maskotu",
                                        "Талисман-волк приложения",
                                        "应用狼吉祥物",
                                        "Mascotte lupo dell’app"
                                    ),
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text(
                                    dashboardText(
                                        currentLang,
                                        "PROFIL JOUEUR",
                                        "PLAYER PROFILE",
                                        "SPIELERPROFIL",
                                        "OYUNCU PROFİLİ",
                                        "ПРОФИЛЬ ИГРОКА",
                                        "玩家资料",
                                        "PROFILO GIOCATORE"
                                    ),
                                    color = dashboardGold,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Black,
                                    letterSpacing = androidx.compose.ui.unit.TextUnit.Unspecified
                                )
                                if (displayedPlayerName.isNotBlank()) {
                                    Text(
                                        displayedPlayerName,
                                        modifier = Modifier.semantics { heading() },
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.Black,
                                        color = Color.White,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color(0xFF0A2946),
                                    tonalElevation = 3.dp,
                                    border = androidx.compose.foundation.BorderStroke(
                                        1.dp,
                                        Brush.horizontalGradient(listOf(dashboardGold, dashboardIce))
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            Icons.Outlined.MilitaryTech,
                                            contentDescription = null,
                                            tint = dashboardGold,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            dashboardRoleLabel(playerRole, currentLang),
                                            color = Color(0xFFFFE6A3),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                // Server and alliance form one shared identity group; the values stay distinct.
                                if (server.isNotBlank() || allianceName.isNotBlank() || allianceRank.isNotBlank()) {
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        color = Color(0xFF0A2946),
                                        shape = RoundedCornerShape(11.dp),
                                        tonalElevation = 3.dp,
                                        border = androidx.compose.foundation.BorderStroke(
                                            1.dp,
                                            Brush.horizontalGradient(listOf(dashboardIce.copy(alpha = 0.62f), dashboardGold.copy(alpha = 0.58f), dashboardIce.copy(alpha = 0.34f)))
                                        )
                                    ) {
                                        Column(
                                            Modifier.fillMaxWidth().padding(horizontal = 9.dp, vertical = 8.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            if (server.isNotBlank()) {
                                                Row(
                                                    Modifier.fillMaxWidth(),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                                                ) {
                                                    Icon(Icons.Outlined.Dns, contentDescription = null, tint = dashboardIce, modifier = Modifier.size(16.dp))
                                                    Text(
                                                        dashboardText(
                                                            currentLang,
                                                            "SERVEUR $server",
                                                            "SERVER $server",
                                                            "SERVER $server",
                                                            "SUNUCU $server",
                                                            "СЕРВЕР $server",
                                                            "服务器 $server",
                                                            "SERVER $server"
                                                        ),
                                                        color = Color(0xFFE5F2FF),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                            if (allianceName.isNotBlank() || allianceRank.isNotBlank()) {
                                                Row(
                                                    Modifier.fillMaxWidth(),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                                                ) {
                                                    Icon(Icons.Outlined.Shield, contentDescription = null, tint = dashboardIce, modifier = Modifier.size(17.dp))
                                                    if (allianceName.isNotBlank()) {
                                                        Text(
                                                            allianceName,
                                                            modifier = Modifier.weight(1f),
                                                            color = Color.White,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            fontWeight = FontWeight.SemiBold,
                                                            maxLines = 2,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    } else {
                                                        Spacer(Modifier.weight(1f))
                                                    }
                                                    if (allianceRank.isNotBlank()) {
                                                        Surface(
                                                            color = Color(0xFF493B22),
                                                            shape = RoundedCornerShape(8.dp),
                                                            border = androidx.compose.foundation.BorderStroke(1.dp, dashboardGold.copy(alpha = 0.72f))
                                                        ) {
                                                            Text(
                                                                allianceRank,
                                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                                                color = dashboardGold,
                                                                style = MaterialTheme.typography.labelSmall,
                                                                fontWeight = FontWeight.Bold,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                // La puissance appartient à l'identité du joueur : elle reste
                                // liée au profil actif et ne se perd pas dans les sections suivantes.
                                currentPower?.let { power ->
                                    Surface(
                                        modifier = Modifier.fillMaxWidth().shadow(8.dp, RoundedCornerShape(14.dp)),
                                        shape = RoundedCornerShape(14.dp),
                                        color = Color.Transparent,
                                        tonalElevation = 6.dp,
                                        border = androidx.compose.foundation.BorderStroke(
                                            2.dp,
                                            Brush.horizontalGradient(listOf(Color(0xFFFFF0C2), dashboardGold, dashboardIce, dashboardGold, Color(0xFFFFE6A3)))
                                        )
                                    ) {
                                        Box(
                                            Modifier.fillMaxWidth()
                                                .background(
                                                    Brush.linearGradient(listOf(Color(0xFF705022), Color(0xFF254D68), Color(0xFF0B2A46))),
                                                    RoundedCornerShape(12.dp)
                                                )
                                                .border(
                                                    1.dp,
                                                    Brush.verticalGradient(listOf(Color(0x99FFFFFF), Color(0x22FFFFFF), dashboardGold.copy(alpha = 0.42f))),
                                                    RoundedCornerShape(12.dp)
                                                )
                                        ) {
                                        Row(
                                            Modifier.fillMaxWidth().padding(
                                                horizontal = if (compactIdentity) 9.dp else 12.dp,
                                                vertical = if (compactIdentity) 8.dp else 10.dp
                                            ),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(if (compactIdentity) 7.dp else 9.dp)
                                        ) {
                                            Box(
                                                Modifier.size(if (compactIdentity) 36.dp else 42.dp)
                                                    .shadow(5.dp, CircleShape)
                                                    .clip(CircleShape)
                                                    .background(Brush.radialGradient(listOf(Color(0xFF8A6B32), Color(0xFF493B22), Color(0xFF172F45))))
                                                    .border(1.5.dp, Brush.sweepGradient(listOf(Color(0xFFFFF0C2), dashboardGold, dashboardIce, dashboardGold)), CircleShape),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    Icons.Outlined.MilitaryTech,
                                                    contentDescription = null,
                                                    tint = Color(0xFFFFE6A3),
                                                    modifier = Modifier.size(25.dp)
                                                )
                                            }
                                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                                Text(
                                                    dashboardText(currentLang, "PUISSANCE", "POWER", "KAMPFKRAFT", "GÜÇ", "МОЩЬ", "战力", "POTENZA"),
                                                    color = dashboardGold,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Black
                                                )
                                                Text(
                                                    power.puissanceTotaleTexte,
                                                    color = Color.White,
                                                    style = MaterialTheme.typography.headlineMedium,
                                                    fontSize = if (compactIdentity) 23.sp else 28.sp,
                                                    fontWeight = FontWeight.Black,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                power.niveauPrisonOuQG?.takeIf { it.isNotBlank() }?.let { level ->
                                                    Text(
                                                        dashboardText(currentLang, "Prison / QG : $level", "Prison / HQ: $level", "Gefängnis / HQ: $level", "Hapishane / Karargâh: $level", "Тюрьма / Штаб: $level", "监狱 / 总部：$level", "Prigione / QG: $level"),
                                                        color = dashboardIce,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                            if (power.incertain) {
                                                Text(
                                                    dashboardText(currentLang, "À vérifier", "Review", "Prüfen", "Kontrol", "Проверить", "待核实", "Verificare"),
                                                    color = dashboardGold,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1
                                                )
                                            } else {
                                                Icon(Icons.Outlined.MilitaryTech, contentDescription = null, tint = dashboardIce, modifier = Modifier.size(20.dp))
                                            }
                                        }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Le rôle et les priorités appartiennent au même suivi Coach.
        // Le rôle reste dans le profil joueur existant et alimente déjà le Coach tactique.
        if (coachProfileLoaded) {
            item {
                Card(
                    Modifier.fillMaxWidth().shadow(11.dp, RoundedCornerShape(24.dp)),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                    elevation = CardDefaults.cardElevation(defaultElevation = 18.dp),
                    border = androidx.compose.foundation.BorderStroke(2.5.dp, Brush.sweepGradient(listOf(Color(0xFFFFF0C4), dashboardGold, dashboardIce, Color(0xFF8C672C), dashboardGold)))
                ) {
                    Column(
                        Modifier.fillMaxWidth()
                            .background(
                                Brush.linearGradient(listOf(Color(0xFF225D88), Color(0xFF10395F), Color(0xFF071B30))),
                                RoundedCornerShape(22.dp)
                            )
                            .border(1.dp, Brush.verticalGradient(listOf(Color(0x66FFFFFF), Color(0x223DAEFF), Color(0x665B9CC6))), RoundedCornerShape(22.dp))
                            // Chanfrein intérieur or/glace : la carte Coach gagne une seconde arête en relief.
                            .border(
                                1.5.dp,
                                Brush.linearGradient(listOf(Color(0xFFFFF0C2), dashboardIce.copy(alpha = 0.72f), dashboardGold.copy(alpha = 0.78f), Color(0xFF315C7C))),
                                RoundedCornerShape(20.dp)
                            )
                            .padding(2.dp)
                            .padding(13.dp),
                        verticalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        Box(
                            Modifier.fillMaxWidth().height(3.dp)
                                .shadow(3.dp, RoundedCornerShape(2.dp))
                                .background(Brush.horizontalGradient(listOf(Color.Transparent, Color(0xFFFFF0C4), dashboardGold, dashboardIce, dashboardGold, Color.Transparent)))
                        )
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable(onClick = onOpenCoachResources, role = Role.Button),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(9.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(52.dp)
                                    .shadow(10.dp, CircleShape)
                                    .clip(CircleShape)
                                    .background(Brush.radialGradient(listOf(Color(0xFF47799D), Color(0xFF173F63), Color(0xFF09233D))))
                                    .border(
                                        2.dp,
                                        Brush.sweepGradient(listOf(Color(0xFFFFF0C2), dashboardGold, dashboardIce, dashboardGold, Color(0xFFFFE6A3))),
                                        CircleShape
                                    )
                                    .padding(6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    painter = painterResource(id = com.landsofjail.assistant.SeasonalLauncherIcon.drawableForMonth(currentMonth)),
                                    contentDescription = null,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            Text(
                                dashboardText(currentLang, "Suivi du Coach", "Coach tracking", "Coach-Fortschritt", "Koç takibi", "Отслеживание помощника", "教练跟踪", "Monitoraggio Coach"),
                                modifier = Modifier.weight(1f).semantics { heading() },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = dashboardGold
                            )
                            Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = dashboardIce)
                        }
                        if (coachSuggestions.isNotEmpty()) {
                            val confirmedObjectives = coachSuggestions.count { it.levelConfirmed }
                            val reviewObjectives = coachSuggestions.size - confirmedObjectives
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(11.dp),
                                    color = Color(0xFF123F48),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, dashboardIce.copy(alpha = 0.62f))
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth()
                                            .clip(RoundedCornerShape(11.dp))
                                            .background(Brush.linearGradient(listOf(Color(0xFF246B79), Color(0xFF123F52), Color(0xFF0A2B40))))
                                            .border(1.dp, Brush.verticalGradient(listOf(Color(0x99FFFFFF), dashboardIce.copy(alpha = 0.46f), Color(0xFF174B5C))), RoundedCornerShape(11.dp))
                                            .padding(horizontal = 9.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                                    ) {
                                        Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = dashboardIce, modifier = Modifier.size(18.dp))
                                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                            Text(
                                                dashboardText(currentLang, "CONFIRMÉS", "CONFIRMED", "BESTÄTIGT", "ONAYLI", "ПОДТВЕРЖДЕНО", "已确认", "CONFERMATI"),
                                                color = dashboardIce,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                confirmedObjectives.toString(),
                                                color = Color.White,
                                                style = MaterialTheme.typography.titleLarge,
                                                fontWeight = FontWeight.Black
                                            )
                                        }
                                    }
                                }
                                Surface(
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(11.dp),
                                    color = Color(0xFF493B22),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, dashboardGold.copy(alpha = 0.68f))
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth()
                                            .clip(RoundedCornerShape(11.dp))
                                            .background(Brush.linearGradient(listOf(Color(0xFF705022), Color(0xFF493B22), Color(0xFF2C2B2A))))
                                            .border(1.dp, Brush.verticalGradient(listOf(Color(0x99FFFFFF), dashboardGold.copy(alpha = 0.52f), Color(0xFF5A4526))), RoundedCornerShape(11.dp))
                                            .padding(horizontal = 9.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                                    ) {
                                        Icon(Icons.Outlined.Info, contentDescription = null, tint = dashboardGold, modifier = Modifier.size(18.dp))
                                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                            Text(
                                                dashboardText(currentLang, "À VÉRIFIER", "TO REVIEW", "ZU PRÜFEN", "KONTROL", "ПРОВЕРИТЬ", "待核实", "DA VERIFICARE"),
                                                color = dashboardGold,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                reviewObjectives.toString(),
                                                color = Color.White,
                                                style = MaterialTheme.typography.titleLarge,
                                                fontWeight = FontWeight.Black
                                            )
                                        }
                                    }
                                }
                            }
                            val confirmationProgress = confirmedObjectives.toFloat() / coachSuggestions.size.toFloat()
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        dashboardText(currentLang, "Progression confirmée", "Confirmed progress", "Bestätigter Fortschritt", "Onaylanan ilerleme", "Подтверждённый прогресс", "已确认进度", "Progressi confermati"),
                                        color = Color(0xFFD8E9F8),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        "$confirmedObjectives / ${coachSuggestions.size}",
                                        color = dashboardGold,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { confirmationProgress },
                                    modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(8.dp)),
                                    color = dashboardIce,
                                    trackColor = Color(0xFF071A2E)
                                )
                            }
                        }
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFF12395C),
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                Brush.horizontalGradient(listOf(dashboardIce.copy(alpha = 0.72f), dashboardGold, dashboardIce.copy(alpha = 0.72f)))
                            )
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 11.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(9.dp)
                            ) {
                                Icon(Icons.Outlined.MilitaryTech, contentDescription = null, tint = dashboardGold, modifier = Modifier.size(21.dp))
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        dashboardText(currentLang, "RÔLE ACTIF", "ACTIVE ROLE", "AKTIVE ROLLE", "ETKİN ROL", "ТЕКУЩАЯ РОЛЬ", "当前定位", "RUOLO ATTIVO"),
                                        color = dashboardIce,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        dashboardRoleLabel(playerRole, currentLang),
                                        color = dashboardGold,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        dashboardRoleDescription(playerRole, currentLang),
                                        color = Color(0xFFD8E9F8),
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = dashboardIce, modifier = Modifier.size(19.dp))
                            }
                        }
                        Text(
                            dashboardText(currentLang, "CHOISIR UN RÔLE", "CHOOSE A ROLE", "ROLLE WÄHLEN", "ROL SEÇ", "ВЫБРАТЬ РОЛЬ", "选择定位", "SCEGLI UN RUOLO"),
                            modifier = Modifier.padding(top = 2.dp),
                            color = dashboardIce,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        )
                        PlayerRole.entries.chunked(2).forEach { roleRow ->
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                roleRow.forEach { role ->
                                    FilterChip(
                                        selected = playerRole == role,
                                        onClick = { onSelectRole(role) },
                                        modifier = Modifier.weight(1f),
                                        label = {
                                            Text(
                                                dashboardRoleLabel(role, currentLang),
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    )
                                }
                                if (roleRow.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                        HorizontalDivider(color = dashboardGold.copy(alpha = 0.28f))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(Modifier.width(3.dp).height(17.dp).clip(RoundedCornerShape(2.dp)).background(dashboardIce))
                            Text(
                                dashboardText(currentLang, "Objectifs et priorités", "Goals and priorities", "Ziele und Prioritäten", "Hedefler ve öncelikler", "Цели и приоритеты", "目标与优先事项", "Obiettivi e priorità"),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = dashboardIce
                            )
                        }
                        if (!coachProfileLoaded) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = dashboardIce
                                )
                                Text(
                                    dashboardText(
                                        currentLang,
                                        "Analyse des objectifs en cours…",
                                        "Checking objectives…",
                                        "Ziele werden geprüft…",
                                        "Hedefler kontrol ediliyor…",
                                        "Проверка целей…",
                                        "正在检查目标…",
                                        "Verifica degli obiettivi…"
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFD8E9F8)
                                )
                            }
                        } else if (coachSuggestions.isEmpty()) {
                            Text(
                                dashboardText(
                                    currentLang,
                                    "Aucun objectif automatique fiable à afficher pour le moment. Les nouvelles données confirmées permettront au Coach de proposer des priorités.",
                                    "No reliable automatic goal to show yet. New confirmed data will let Coach suggest priorities.",
                                    "Derzeit kein verlässliches automatisches Ziel. Neue bestätigte Daten ermöglichen dem Coach Prioritäten vorzuschlagen.",
                                    "Şimdilik güvenilir otomatik hedef yok. Yeni doğrulanmış veriler Koçun öncelik önermesini sağlayacak.",
                                    "Пока нет надёжной автоматической цели. Новые подтверждённые данные позволят помощнику предложить приоритеты.",
                                    "目前没有可靠的自动目标。新增已确认的数据后，教练才能提出优先事项。",
                                    "Nessun obiettivo automatico affidabile al momento. Nuovi dati confermati permetteranno al Coach di proporre priorità."
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            coachSuggestions.take(3).forEachIndexed { priorityIndex, suggestion ->
                                val building = when (suggestion.buildingId) {
                                    "warden_office" -> dashboardText(currentLang, "Bureau du directeur", "Warden's Office", "Direktorenbüro", "Müdür Ofisi", "Офис директора", "典狱长办公室", "Ufficio del Direttore")
                                    "lab" -> dashboardText(currentLang, "Laboratoire", "Laboratory", "Labor", "Laboratuvar", "Лаборатория", "实验室", "Laboratorio")
                                    "gate" -> dashboardText(currentLang, "Porte", "Gate", "Tor", "Kapı", "Ворота", "大门", "Cancello")
                                    "kitchen" -> dashboardText(currentLang, "Cuisine", "Kitchen", "Küche", "Mutfak", "Кухня", "厨房", "Cucina")
                                    "cell" -> dashboardText(currentLang, "Cellule", "Cell", "Zelle", "Hücre", "Камера", "牢房", "Cella")
                                    "factory" -> dashboardText(currentLang, "Usine", "Factory", "Fabrik", "Fabrika", "Завод", "工厂", "Fabbrica")
                                    "utility_room" -> dashboardText(currentLang, "Salle utilitaire", "Utility Room", "Geräteraum", "Malzeme Odası", "Подсобное помещение", "杂物间", "Locale attrezzi")
                                    "guard_room" -> dashboardText(currentLang, "Salle de garde", "Guard Room", "Wachraum", "Nöbetçi Odası", "Караульная", "警卫室", "Sala di guardia")
                                    "warehouse" -> dashboardText(currentLang, "Entrepôt", "Warehouse", "Lager", "Depo", "Склад", "仓库", "Magazzino")
                                    "laundry" -> dashboardText(currentLang, "Buanderie", "Laundry", "Wäscherei", "Çamaşırhane", "Прачечная", "洗衣房", "Lavanderia")
                                    "playground" -> dashboardText(currentLang, "Terrain de jeu", "Playground", "Spielplatz", "Oyun alanı", "Игровая площадка", "游乐场", "Parco giochi")
                                    "shower_room" -> dashboardText(currentLang, "Salle de douche", "Shower Room", "Duschraum", "Duş Odası", "Душевая", "淋浴间", "Sala docce")
                                    else -> dashboardText(currentLang, "Bâtiment", "Building", "Gebäude", "Bina", "Здание", "建筑", "Edificio")
                                }
                                Row(
                                    Modifier.fillMaxWidth()
                                        .shadow(3.dp, RoundedCornerShape(12.dp))
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Brush.linearGradient(listOf(Color(0xFF17466F), Color(0xFF0A2947), Color(0xFF12385C))))
                                        .border(
                                            1.dp,
                                            Brush.horizontalGradient(listOf(dashboardIce.copy(alpha = 0.72f), dashboardGold.copy(alpha = 0.46f), dashboardIce.copy(alpha = 0.30f))),
                                            RoundedCornerShape(12.dp)
                                        )
                                        .padding(horizontal = 10.dp, vertical = 10.dp)
                                        .semantics(mergeDescendants = true) {},
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = if (priorityIndex == 0) Color(0xFF76531F) else dashboardIce.copy(alpha = 0.13f),
                                        border = androidx.compose.foundation.BorderStroke(
                                            1.5.dp,
                                            if (priorityIndex == 0) dashboardGold else dashboardIce.copy(alpha = 0.55f)
                                        )
                                    ) {
                                        Box(
                                            modifier = Modifier.size(28.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                (priorityIndex + 1).toString(),
                                                color = if (priorityIndex == 0) Color(0xFFFFE6A3) else dashboardIce,
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Black
                                            )
                                        }
                                    }
                                    Spacer(Modifier.width(9.dp))
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Text(
                                            building + " · " + suggestion.currentLevel + " → " + suggestion.targetLevel,
                                            modifier = Modifier.fillMaxWidth(),
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFFF4F8FF),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.End
                                        ) {
                                            if (!suggestion.levelConfirmed) {
                                                Surface(
                                                    shape = RoundedCornerShape(8.dp),
                                                    color = Color(0xFF493B22),
                                                    border = androidx.compose.foundation.BorderStroke(1.dp, dashboardGold.copy(alpha = 0.72f))
                                                ) {
                                                    Text(
                                                        dashboardText(currentLang, "À vérifier", "Review", "Prüfen", "Kontrol", "Проверить", "待核实", "Da verificare"),
                                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp).widthIn(max = 90.dp),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = dashboardGold,
                                                        fontWeight = FontWeight.Bold,
                                                        textAlign = TextAlign.Center,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            } else {
                                                Surface(
                                                    shape = RoundedCornerShape(8.dp),
                                                    color = Color(0xFF123F48),
                                                    border = androidx.compose.foundation.BorderStroke(1.dp, dashboardIce.copy(alpha = 0.58f))
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 5.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                                    ) {
                                                        Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = dashboardIce, modifier = Modifier.size(13.dp))
                                                        Text(
                                                            dashboardText(currentLang, "Confirmé", "Confirmed", "Bestätigt", "Onaylı", "Подтверждено", "已确认", "Confermato"),
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = dashboardIce,
                                                            fontWeight = FontWeight.Bold,
                                                            maxLines = 1
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            Text(
                                dashboardText(currentLang, "Ouvrir le Coach pour les détails et la validation", "Open Coach for details and confirmation", "Coach für Details und Bestätigung öffnen", "Ayrıntı ve onay için Koçu aç", "Откройте помощника для проверки", "打开教练查看详情并确认", "Apri il Coach per dettagli e conferma"),
                                style = MaterialTheme.typography.labelSmall,
                                color = dashboardIce
                            )
                        }
                    }
                }
            }
        }


        item {
            Card(Modifier.fillMaxWidth().shadow(4.dp, RoundedCornerShape(22.dp)), shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFF10395F)), elevation = CardDefaults.cardElevation(defaultElevation = 10.dp), border = androidx.compose.foundation.BorderStroke(2.dp, Brush.horizontalGradient(listOf(Color(0xFFFFE6A3), dashboardGold, dashboardIce, dashboardGold)))) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        Box(
                            modifier = Modifier
                                .size(58.dp)
                                .shadow(8.dp, CircleShape)
                                .clip(CircleShape)
                                .background(Brush.radialGradient(listOf(Color(0xFF568DB4), Color(0xFF17466F), Color(0xFF071B30))))
                                .border(
                                    2.dp,
                                    Brush.sweepGradient(listOf(Color(0xFFFFE6A3), dashboardGold, dashboardIce, dashboardGold)),
                                    CircleShape
                                )
                                .padding(6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                painter = painterResource(id = com.landsofjail.assistant.SeasonalLauncherIcon.drawableForMonth(java.util.Calendar.getInstance().get(java.util.Calendar.MONTH) + 1)),
                                contentDescription = dashboardText(currentLang, "Mascotte loup du Coach", "Coach wolf mascot", "Wolf-Maskottchen des Coaches", "Koç kurt maskotu", "Талисман-волк помощника", "教练狼吉祥物", "Mascotte del Coach"),
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text(dashboardCoachTitle(allianceName, dashboardText(currentLang, "Coach", "Coach", "Coach", "Koç", "Помощник", "教练", "Coach")), modifier = Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium, color = dashboardGold, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(dashboardWelcomeLabel(currentLang, profileName), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(dashboardText(currentLang, "Ensemble, plus forts !", "Stronger together!", "Gemeinsam stärker!", "Birlikte daha güçlüyüz!", "Вместе сильнее!", "并肩更强！", "Insieme siamo più forti!"), style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }


        // Resource origins stay distinct; event preparation shares the same
        // responsive dashboard row when the available width permits it.
        item {
            val bagResources = resourceRecords.filter { it.origin == ResourceOrigin.BAG }
            val mainDisplayResources = resourceRecords.filter { it.origin == ResourceOrigin.MAIN_DISPLAY }
            val unknownResources = resourceRecords.filter { it.origin == ResourceOrigin.UNKNOWN }

            @Composable
            fun ResourcePanel(modifier: Modifier) {
                Card(
                    modifier,
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF0D3154)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 14.dp),
                    border = androidx.compose.foundation.BorderStroke(2.dp, Brush.horizontalGradient(listOf(Color(0xFFB8F0FF), dashboardIce, dashboardGold, dashboardIce)))
                ) {
                    Column(
                        Modifier.fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(Brush.linearGradient(listOf(Color(0xFF17466F), Color(0xFF0B2B49), Color(0xFF071B30))))
                            .border(1.dp, Brush.verticalGradient(listOf(Color(0x88FFFFFF), dashboardIce.copy(alpha = 0.30f), dashboardGold.copy(alpha = 0.32f))), RoundedCornerShape(18.dp))
                            .padding(13.dp),
                        verticalArrangement = Arrangement.spacedBy(11.dp)
                    ) {
                        // L'arête supérieure capte la lumière comme une plaque métallique sculptée.
                        Box(
                            Modifier.fillMaxWidth().padding(horizontal = 8.dp).height(3.dp)
                                .shadow(4.dp, RoundedCornerShape(2.dp))
                                .clip(RoundedCornerShape(2.dp))
                                .background(Brush.horizontalGradient(listOf(Color.Transparent, Color(0xFFFFE6A3), dashboardGold, dashboardIce, dashboardGold, Color.Transparent)))
                        )
                        Surface(
                            modifier = Modifier.fillMaxWidth().shadow(4.dp, RoundedCornerShape(13.dp)),
                            color = Color(0xFF092541),
                            shape = RoundedCornerShape(13.dp),
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                Brush.horizontalGradient(listOf(dashboardIce.copy(alpha = 0.62f), dashboardGold.copy(alpha = 0.78f), dashboardIce.copy(alpha = 0.42f)))
                            )
                        ) {
                            Row(
                                Modifier.fillMaxWidth()
                                    .background(Brush.horizontalGradient(listOf(Color(0xFF1A527B), Color(0xFF0A2947), Color(0xFF12385C))))
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(9.dp)
                            ) {
                            Box(
                                Modifier.size(38.dp).shadow(5.dp, CircleShape).clip(CircleShape)
                                    .background(Brush.radialGradient(listOf(Color(0xFF568DB4), Color(0xFF17466F), Color(0xFF071B30))))
                                    .border(1.5.dp, Brush.sweepGradient(listOf(Color(0xFFFFE6A3), dashboardGold, dashboardIce, dashboardGold)), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Outlined.Inventory2, contentDescription = null, tint = dashboardIce, modifier = Modifier.size(19.dp))
                            }
                            Box(Modifier.width(4.dp).height(22.dp).clip(RoundedCornerShape(3.dp)).background(Brush.verticalGradient(listOf(dashboardIce, dashboardGold))))
                            Text(
                                dashboardText(currentLang, "Ressources", "Resources", "Ressourcen", "Kaynaklar", "Ресурсы", "资源", "Risorse"),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = dashboardGold
                            )
                            }
                        }
                        @Composable
                        fun ResourceGroup(title: String, sourceMark: String, records: List<ResourceRecord>, emptyLabel: String) {
                            // Chaque provenance possède sa propre teinte de métal et son relief :
                            // le Sac, le HUD et les données non classées ne se confondent jamais.
                            val originAccent = when (sourceMark) {
                                "SAC" -> Color(0xFF73DFFF)
                                "HUD" -> Color(0xFFFFC857)
                                else -> Color(0xFFB7A5FF)
                            }
                            Column(
                                Modifier.fillMaxWidth()
                                    .shadow(5.dp, RoundedCornerShape(14.dp))
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        Brush.linearGradient(
                                            listOf(
                                                originAccent.copy(alpha = 0.20f),
                                                Color(0xFF0A2947),
                                                Color(0xFF071B30),
                                                originAccent.copy(alpha = 0.09f)
                                            )
                                        )
                                    )
                                    .border(
                                        1.5.dp,
                                        Brush.horizontalGradient(
                                            listOf(originAccent.copy(alpha = 0.90f), dashboardGold.copy(alpha = 0.58f), originAccent.copy(alpha = 0.42f))
                                        ),
                                        RoundedCornerShape(14.dp)
                                    )
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Box(
                                        Modifier.size(30.dp).shadow(3.dp, CircleShape).clip(CircleShape)
                                            .background(Brush.radialGradient(listOf(Color(0xFF568DB4), Color(0xFF17466F), Color(0xFF071B30))))
                                            .border(1.5.dp, Brush.sweepGradient(listOf(Color(0xFFFFE6A3), originAccent, dashboardGold, originAccent)), CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(sourceMark, color = originAccent, fontWeight = FontWeight.Black, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                                    }
                                    Text(
                                        title,
                                        modifier = Modifier.weight(1f).semantics { heading() },
                                        color = originAccent,
                                        fontWeight = FontWeight.ExtraBold,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Surface(
                                        color = Color(0xFF071B30),
                                        shape = RoundedCornerShape(8.dp),
                                        border = androidx.compose.foundation.BorderStroke(1.dp, dashboardGold.copy(alpha = 0.62f))
                                    ) {
                                        Text(records.size.toString(), modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp), color = Color(0xFFFFE6A3), fontWeight = FontWeight.Black, style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                                if (records.isEmpty()) {
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        color = Color(0xFF071B30).copy(alpha = 0.72f),
                                        shape = RoundedCornerShape(9.dp),
                                        border = androidx.compose.foundation.BorderStroke(1.dp, dashboardIce.copy(alpha = 0.24f))
                                    ) {
                                        Row(
                                            Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(Icons.Outlined.Info, contentDescription = null, tint = dashboardIce.copy(alpha = 0.82f), modifier = Modifier.size(16.dp))
                                            Text(emptyLabel, color = dashboardIce.copy(alpha = 0.88f), style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                } else {
                                    records.forEach { record ->
                                        BoxWithConstraints(Modifier.fillMaxWidth()) {
                                            val stackedResourceRow = maxWidth < 340.dp
                                            val rowModifier = Modifier
                                                .fillMaxWidth()
                                                .shadow(2.dp, RoundedCornerShape(10.dp))
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(
                                                    Brush.linearGradient(
                                                        listOf(Color(0xFF17466F), Color(0xFF0A2947), Color(0xFF12385C))
                                                    )
                                                )
                                                .border(
                                                    1.dp,
                                                    Brush.horizontalGradient(listOf(originAccent.copy(alpha = 0.46f), dashboardGold.copy(alpha = 0.24f), dashboardIce.copy(alpha = 0.18f))),
                                                    RoundedCornerShape(10.dp)
                                                )
                                                .padding(horizontal = 10.dp, vertical = 8.dp)
                                            val resourceName: @Composable (Modifier) -> Unit = { nameModifier ->
                                                Text(
                                                    record.nom,
                                                    modifier = nameModifier,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = Color(0xFFF4F8FF),
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            val resourceQuantity: @Composable () -> Unit = {
                                                Column(
                                                    horizontalAlignment = Alignment.End,
                                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Surface(
                                                        color = Color(0xFF0A2947),
                                                        shape = RoundedCornerShape(8.dp),
                                                        border = androidx.compose.foundation.BorderStroke(1.dp, originAccent.copy(alpha = 0.72f))
                                                    ) {
                                                        Text(
                                                            record.quantiteTexte,
                                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                                            fontWeight = FontWeight.Black,
                                                            color = Color(0xFFFFE6A3),
                                                            style = MaterialTheme.typography.bodyMedium,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                    if (record.incertain) {
                                                        Surface(
                                                            color = Color(0xFF493B22),
                                                            shape = RoundedCornerShape(7.dp),
                                                            border = androidx.compose.foundation.BorderStroke(1.dp, dashboardGold.copy(alpha = 0.58f))
                                                        ) {
                                                            Text(
                                                                dashboardText(currentLang, "À vérifier", "Review", "Prüfen", "Kontrol", "Проверить", "待核实", "Verificare"),
                                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                                                                color = dashboardGold,
                                                                fontWeight = FontWeight.Bold,
                                                                style = MaterialTheme.typography.labelSmall,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                            if (stackedResourceRow) {
                                                Column(
                                                    modifier = rowModifier,
                                                    verticalArrangement = Arrangement.spacedBy(7.dp)
                                                ) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Box(
                                                            Modifier.width(3.dp).height(30.dp).clip(RoundedCornerShape(2.dp))
                                                                .background(Brush.verticalGradient(listOf(originAccent, originAccent.copy(alpha = 0.35f))))
                                                        )
                                                        resourceName(Modifier.weight(1f))
                                                    }
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.End
                                                    ) {
                                                        resourceQuantity()
                                                    }
                                                }
                                            } else {
                                                Row(
                                                    modifier = rowModifier,
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(9.dp)
                                                ) {
                                                    Box(
                                                        Modifier.width(3.dp).height(30.dp).clip(RoundedCornerShape(2.dp))
                                                            .background(Brush.verticalGradient(listOf(originAccent, originAccent.copy(alpha = 0.35f))))
                                                    )
                                                    resourceName(Modifier.weight(1f))
                                                    Box(Modifier.widthIn(min = 72.dp, max = 116.dp)) {
                                                        resourceQuantity()
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        ResourceGroup(
                            dashboardText(currentLang, "Ressource dans le sac", "Resource in bag", "Ressource im Lager", "Çantadaki kaynak", "Ресурс в сумке", "背包内资源", "Risorsa nello zaino"),
                            "SAC",
                            bagResources,
                            dashboardText(currentLang, "Aucune ressource du sac capturée", "No bag resource captured", "Keine Lagerressource erfasst", "Çanta kaynağı alınmadı", "Ресурсы сумки не получены", "尚未读取背包资源", "Nessuna risorsa dello zaino acquisita")
                        )
                        HorizontalDivider(color = dashboardIce.copy(alpha = 0.25f))
                        ResourceGroup(
                            dashboardText(currentLang, "Ressource hors sac", "Resource outside bag", "Ressource außerhalb des Lagers", "Çanta dışındaki kaynak", "Ресурс вне сумки", "背包外资源", "Risorsa fuori dallo zaino"),
                            "HUD",
                            mainDisplayResources,
                            dashboardText(currentLang, "Aucune ressource hors sac capturée", "No outside-bag resource captured", "Keine Ressource außerhalb des Lagers erfasst", "Çanta dışı kaynak alınmadı", "Ресурсы вне сумки не получены", "尚未读取背包外资源", "Nessuna risorsa fuori dallo zaino acquisita")
                        )
                        if (unknownResources.isNotEmpty()) {
                            HorizontalDivider(color = dashboardIce.copy(alpha = 0.25f))
                            ResourceGroup(
                                dashboardText(currentLang, "Origine à confirmer", "Source to confirm", "Quelle prüfen", "Kaynak doğrulanacak", "Источник уточняется", "来源待确认", "Origine da confermare"),
                                "?",
                                unknownResources,
                                ""
                            )
                        }
                        TextButton(onClick = onOpenResources, modifier = Modifier.align(Alignment.End)) {
                            Text(dashboardText(currentLang, "Ouvrir les ressources", "Open resources", "Ressourcen öffnen", "Kaynakları aç", "Открыть ресурсы", "打开资源", "Apri risorse"))
                        }
                    }
                }
            }

            @Composable
            fun EventPanel(modifier: Modifier) {
                Card(
                    modifier,
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF0D3154)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 14.dp),
                    border = androidx.compose.foundation.BorderStroke(2.dp, Brush.horizontalGradient(listOf(Color(0xFFFFE6A3), dashboardGold, dashboardIce, dashboardGold)))
                ) {
                    Column(
                        Modifier.fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(Brush.linearGradient(listOf(Color(0xFF17466F), Color(0xFF0B2B49), Color(0xFF071B30))))
                            .border(1.dp, Brush.verticalGradient(listOf(Color(0x88FFFFFF), dashboardGold.copy(alpha = 0.34f), dashboardIce.copy(alpha = 0.30f))), RoundedCornerShape(18.dp))
                            .padding(13.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                    Box(
                        Modifier.fillMaxWidth().padding(horizontal = 8.dp).height(3.dp)
                            .shadow(4.dp, RoundedCornerShape(2.dp)).clip(RoundedCornerShape(2.dp))
                            .background(Brush.horizontalGradient(listOf(Color.Transparent, Color(0xFFFFE6A3), dashboardGold, dashboardIce, dashboardGold, Color.Transparent)))
                    )
                    Surface(
                        modifier = Modifier.fillMaxWidth().shadow(4.dp, RoundedCornerShape(13.dp)),
                        color = Color(0xFF092541),
                        shape = RoundedCornerShape(13.dp),
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            Brush.horizontalGradient(listOf(dashboardGold.copy(alpha = 0.78f), dashboardIce.copy(alpha = 0.62f), dashboardGold.copy(alpha = 0.42f)))
                        )
                    ) {
                        Row(
                            Modifier.fillMaxWidth()
                                .background(Brush.horizontalGradient(listOf(Color(0xFF1A527B), Color(0xFF0A2947), Color(0xFF12385C))))
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(9.dp)
                        ) {
                            Box(
                                Modifier.size(38.dp).shadow(5.dp, CircleShape).clip(CircleShape)
                                    .background(Brush.radialGradient(listOf(Color(0xFF568DB4), Color(0xFF17466F), Color(0xFF071B30))))
                                    .border(1.5.dp, Brush.sweepGradient(listOf(Color(0xFFFFE6A3), dashboardGold, dashboardIce, dashboardGold)), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Outlined.Event, contentDescription = null, tint = dashboardGold, modifier = Modifier.size(19.dp))
                            }
                            Box(Modifier.width(4.dp).height(22.dp).clip(RoundedCornerShape(3.dp)).background(Brush.verticalGradient(listOf(dashboardGold, dashboardIce))))
                            Text(
                                dashboardText(currentLang, "Événements et préparation Coach", "Events and Coach preparation", "Events und Coach-Vorbereitung", "Etkinlikler ve Koç hazırlığı", "События и подготовка помощника", "活动与教练准备", "Eventi e preparazione Coach"),
                                modifier = Modifier.weight(1f).semantics { heading() }.testTag("dashboard-events-heading"),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = dashboardGold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val compactEventCards = maxWidth < 390.dp
                    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    listOf(
                        Triple(AdviceMode.GORILLA_LEGION, "🦍", dashboardText(currentLang, "Gorille", "Gorilla", "Gorilla", "Goril", "Горилла", "大猩猩", "Gorilla")),
                        Triple(AdviceMode.TRIAL_CAGE, "🏆", dashboardText(currentLang, "Cage", "Cage", "Käfig", "Kafes", "Клетка", "牢笼", "Gabbia")),
                        Triple(AdviceMode.TURMOIL_SURGE, "⚔️", dashboardText(currentLang, "Tumulte", "Turmoil", "Aufruhr", "Kargaşa", "Смятение", "动乱", "Tumulto"))
                    ).forEach { (mode, symbol, label) ->
                        val eventAccent = when (mode) {
                            AdviceMode.GORILLA_LEGION -> Color(0xFF73DFFF)
                            AdviceMode.TRIAL_CAGE -> Color(0xFFFFC857)
                            AdviceMode.TURMOIL_SURGE -> Color(0xFFFF987A)
                            else -> dashboardIce
                        }
                        Card(
                            modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp)
                                .shadow(6.dp, RoundedCornerShape(16.dp))
                                .clickable(onClick = { onOpenEventMode(mode) }, role = Role.Button),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF123D64)),
                            elevation = CardDefaults.cardElevation(defaultElevation = 9.dp),
                            border = androidx.compose.foundation.BorderStroke(2.5.dp, Brush.horizontalGradient(listOf(Color(0xFFFFF0C4), eventAccent, dashboardGold, eventAccent)))
                        ) {
                            // Chanfrein intérieur coloré : chaque événement garde
                            // son accent propre tout en gagnant une vraie épaisseur de plaque.
                            Box(
                                Modifier.fillMaxSize().padding(4.dp)
                                    .border(
                                        1.dp,
                                        Brush.verticalGradient(
                                            listOf(Color(0xAAFFFFFF), eventAccent.copy(alpha = 0.68f), Color(0x664A83AA))
                                        ),
                                        RoundedCornerShape(11.dp)
                                    )
                            )
                            Row(
                                Modifier.fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Brush.linearGradient(listOf(eventAccent.copy(alpha = 0.24f), Color(0xFF123D64), Color(0xFF092541), eventAccent.copy(alpha = 0.10f))))
                                    .border(
                                        1.dp,
                                        Brush.verticalGradient(listOf(Color(0x99FFFFFF), eventAccent.copy(alpha = 0.54f), dashboardGold.copy(alpha = 0.30f))),
                                        RoundedCornerShape(14.dp)
                                    )
                                    .padding(horizontal = if (compactEventCards) 10.dp else 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(if (compactEventCards) 44.dp else 52.dp)
                                        .shadow(7.dp, CircleShape)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.radialGradient(
                                                listOf(Color(0xFF3B6383), Color(0xFF153D61), Color(0xFF09233D))
                                            )
                                        )
                                        .border(
                                            1.5.dp,
                                            Brush.sweepGradient(listOf(Color(0xFFFFE6A3), eventAccent, dashboardGold, eventAccent)),
                                            CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(symbol, style = MaterialTheme.typography.headlineSmall)
                                }
                                Spacer(Modifier.width(if (compactEventCards) 9.dp else 12.dp))
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(
                                        label,
                                        modifier = Modifier.semantics { heading() },
                                        fontWeight = FontWeight.ExtraBold,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = eventAccent,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Box(
                                        Modifier.width(34.dp).height(2.dp)
                                            .shadow(2.dp, RoundedCornerShape(1.dp))
                                            .clip(RoundedCornerShape(1.dp))
                                            .background(Brush.horizontalGradient(listOf(eventAccent, dashboardGold.copy(alpha = 0.72f), Color.Transparent)))
                                    )
                                    Text(
                                        when (mode) {
                                            AdviceMode.GORILLA_LEGION -> dashboardText(currentLang, "Rally héros · robot · ratio de troupes", "Hero rally · robot · troop ratio", "Helden-Rallye · Roboter · Truppenverhältnis", "Kahraman rallisi · robot · birlik oranı", "Сбор героев · робот · состав войск", "英雄集结 · 机器人 · 配兵比例", "Raduno eroi · robot · rapporto truppe")
                                            AdviceMode.TRIAL_CAGE -> dashboardText(currentLang, "Préparer l’équipe et vérifier les consignes", "Prepare the team and review requirements", "Team vorbereiten und Vorgaben prüfen", "Ekibi hazırla ve gereklilikleri kontrol et", "Подготовить команду и проверить условия", "准备队伍并核对要求", "Prepara la squadra e verifica i requisiti")
                                            AdviceMode.TURMOIL_SURGE -> dashboardText(currentLang, "Composition · timing · suivi des résultats", "Composition · timing · result tracking", "Aufstellung · Timing · Ergebnisverfolgung", "Dizilim · zamanlama · sonuç takibi", "Состав · время · отслеживание результата", "阵容 · 时机 · 结果跟踪", "Composizione · tempi · monitoraggio risultati")
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = dashboardIce,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = dashboardIce)
                            }
                        }
                    }
                    }
                    }
                    }
                }
            }

            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val sideBySide = dashboardResourceEventSideBySide(maxWidth.value.toInt())
                val panelGap = dashboardResourceEventGap(maxWidth.value.toInt()).dp
                val panelWeights = dashboardResourceEventWeights(maxWidth.value.toInt())
                if (sideBySide) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(panelGap),
                        verticalAlignment = Alignment.Top
                    ) {
                        ResourcePanel(Modifier.weight(panelWeights.first))
                        EventPanel(Modifier.weight(panelWeights.second))
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(panelGap)) {
                        ResourcePanel(Modifier.fillMaxWidth())
                        EventPanel(Modifier.fillMaxWidth())
                    }
                }
            }
        }

        // Vue d'ensemble : deux colonnes sur téléphone, trois sur tablette.
        item {
            Surface(
                modifier = Modifier.fillMaxWidth().shadow(9.dp, RoundedCornerShape(14.dp)),
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFF0A2946),
                tonalElevation = 6.dp,
                border = androidx.compose.foundation.BorderStroke(
                    1.5.dp,
                    Brush.horizontalGradient(listOf(Color(0xFFFFE6A3), dashboardGold, dashboardIce, dashboardGold))
                )
            ) {
                Row(
                    Modifier.fillMaxWidth()
                        .background(
                            Brush.linearGradient(listOf(Color(0xFF245A82), Color(0xFF123B60), Color(0xFF071A2E))),
                            RoundedCornerShape(13.dp)
                        )
                        .border(
                            1.dp,
                            Brush.verticalGradient(listOf(Color(0x99FFFFFF), dashboardIce.copy(alpha = 0.38f), Color(0x663B6384))),
                            RoundedCornerShape(13.dp)
                        )
                        .padding(horizontal = 13.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier.width(5.dp).height(27.dp).clip(RoundedCornerShape(3.dp))
                            .background(Brush.verticalGradient(listOf(Color(0xFFFFE6A3), dashboardGold, dashboardIce)))
                    )
                    Spacer(Modifier.width(11.dp))
                    Text(
                        dashboardText(currentLang, "Vue d'ensemble", "Overview", "Übersicht", "Genel Bakış", "Обзор", "概览", "Panoramica"),
                        modifier = Modifier.weight(1f).semantics { heading() },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFFFFE6A3)
                    )
                    Box(Modifier.width(46.dp).height(2.dp).background(Brush.horizontalGradient(listOf(dashboardIce, dashboardGold, Color.Transparent))))
                }
            }
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val stats = listOf(
                    DashboardStat(dashboardText(currentLang, "Héros", "Heroes", "Helden", "Kahramanlar", "Герои", "英雄", "Eroi"), heroesCount.toString(), Icons.Outlined.Groups),
                    DashboardStat(dashboardText(currentLang, "Robots", "Robots", "Roboter", "Robotlar", "Роботы", "机器人", "Robot"), robotsCount.toString(), Icons.Outlined.SmartToy),
                    DashboardStat(dashboardText(currentLang, "Ressources", "Resources", "Ressourcen", "Kaynaklar", "Ресурсы", "资源", "Risorse"), resourcesCount.toString(), Icons.Outlined.Inventory2),
                )
                // Trois indicateurs : même sur une tablette très large, ils
                // occupent toute la rangée au lieu de laisser une quatrième case vide.
                val columns = minOf(dashboardStatColumnCount(maxWidth.value.toInt()), stats.size)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    stats.chunked(columns).forEach { line ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            line.forEach { stat ->
                                Card(
                                    modifier = (if (line.size == 1) Modifier.fillMaxWidth() else Modifier.weight(1f))
                                        .semantics(mergeDescendants = true) {
                                            contentDescription = dashboardStatAccessibilityLabel(stat.title, stat.value)
                                        },
                                    shape = RoundedCornerShape(20.dp),
                                    colors = CardDefaults.cardColors(containerColor = Color(0xFF10395F)),
                                    elevation = CardDefaults.cardElevation(defaultElevation = 7.dp),
                                    border = androidx.compose.foundation.BorderStroke(1.5.dp, Brush.horizontalGradient(listOf(dashboardIce, dashboardGold, dashboardIce)))
                                ) {
                                    Box {
                                        // Fine arête intérieure or/glace commune aux trois
                                        // compteurs, sans recouvrir leurs valeurs ni leur sémantique.
                                        Box(
                                            Modifier.matchParentSize().padding(4.dp)
                                                .border(
                                                    1.dp,
                                                    Brush.verticalGradient(listOf(Color(0x99FFFFFF), dashboardIce.copy(alpha = 0.58f), dashboardGold.copy(alpha = 0.34f))),
                                                    RoundedCornerShape(15.dp)
                                                )
                                        )
                                        Row(
                                            Modifier.fillMaxWidth()
                                                .background(
                                                    Brush.linearGradient(listOf(Color(0xFF245F8B), Color(0xFF123D64), Color(0xFF092744))),
                                                    RoundedCornerShape(18.dp)
                                                )
                                                .border(
                                                    1.dp,
                                                    Brush.verticalGradient(listOf(Color(0x77FFFFFF), Color(0x223DAEFF), Color(0x55B8F0FF))),
                                                    RoundedCornerShape(18.dp)
                                                )
                                                .padding(horizontal = 12.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(11.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(42.dp)
                                                    .shadow(5.dp, CircleShape)
                                                    .clip(CircleShape)
                                                    .background(Brush.radialGradient(listOf(Color(0xFF568DB4), Color(0xFF17466F), Color(0xFF071B30))))
                                                    .border(
                                                        1.5.dp,
                                                        Brush.sweepGradient(listOf(Color(0xFFFFE6A3), dashboardGold, dashboardIce, dashboardGold)),
                                                        CircleShape
                                                    ),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(stat.icon, contentDescription = null, tint = dashboardIce, modifier = Modifier.size(21.dp))
                                            }
                                            Column(
                                                Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                Text(
                                                    stat.value,
                                                    style = MaterialTheme.typography.headlineSmall,
                                                    fontWeight = FontWeight.Black,
                                                    color = Color(0xFFFFE6A3),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    stat.title,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = dashboardIce,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            if (line.size > 1) repeat(columns - line.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }

        // Accès direct aux calculateurs et préparations : aucune destination existante
        // n'est déplacée ni supprimée de l'écran Ressources.
        item {
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Surface(
                    modifier = Modifier.fillMaxWidth().shadow(8.dp, RoundedCornerShape(18.dp)),
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0xFF0D3154),
                    border = androidx.compose.foundation.BorderStroke(1.8.dp, Brush.horizontalGradient(listOf(dashboardGold, dashboardIce, dashboardGold))),
                    tonalElevation = 5.dp
                ) {
                    Column(
                        Modifier.fillMaxWidth().padding(13.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                            Icon(Icons.Outlined.Calculate, contentDescription = null, tint = dashboardGold, modifier = Modifier.size(23.dp))
                            Text(
                                dashboardText(currentLang, "Calculateurs & préparation", "Calculators & preparation", "Rechner & Vorbereitung", "Hesaplayıcılar ve hazırlık", "Калькуляторы и подготовка", "计算器与备战", "Calcolatori e preparazione"),
                                modifier = Modifier.weight(1f).semantics { heading() },
                                color = dashboardGold,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                        BoxWithConstraints(Modifier.fillMaxWidth()) {
                            val columns = dashboardShortcutColumnCount(maxWidth.value.toInt())
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                listOf(
                                    dashboardText(currentLang, "BÂTIMENTS & FORTICLAD", "BUILDINGS & FORTICLAD", "GEBÄUDE & FORTICLAD", "BİNALAR & FORTICLAD", "ЗДАНИЯ И FORTICLAD", "建筑与 Forticlad", "EDIFICI E FORTICLAD") to calculatorShortcuts.take(3),
                                    dashboardText(currentLang, "HÉROS & PRÉPARATION", "HEROES & PREPARATION", "HELDEN & VORBEREITUNG", "KAHRAMANLAR & HAZIRLIK", "ГЕРОИ И ПОДГОТОВКА", "英雄与备战", "EROI E PREPARAZIONE") to calculatorShortcuts.drop(3).take(3),
                                    dashboardText(currentLang, "SUIVI & COACH", "TRACKING & COACH", "FORTSCHRITT & COACH", "TAKİP & KOÇ", "ОТСЛЕЖИВАНИЕ И СОВЕТНИК", "跟踪与教练", "MONITORAGGIO E COACH") to calculatorShortcuts.drop(6)
                                ).forEach { (groupTitle, shortcuts) ->
                                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                        Text(
                                            groupTitle,
                                            modifier = Modifier.padding(start = 3.dp).semantics { heading() },
                                            color = dashboardIce,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.ExtraBold,
                                            letterSpacing = 1.05.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            shortcuts.chunked(columns).forEach { line ->
                                                Row(
                                                    modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    line.forEach { shortcut ->
                                                        DashboardShortcutCard(
                                                            title = shortcut.title,
                                                            description = shortcut.description,
                                                            icon = shortcut.icon,
                                                            accentColor = shortcut.accentColor,
                                                            onClick = shortcut.onClick,
                                                            modifier = Modifier.weight(1f).fillMaxHeight()
                                                        )
                                                    }
                                                    repeat(columns - line.size) { Spacer(Modifier.weight(1f)) }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Les raccourcis restent visibles sur l'accueil ; le menu déroulant
        // compact de navigation constitue un second accès aux mêmes destinations.
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    modifier = Modifier.fillMaxWidth().shadow(7.dp, RoundedCornerShape(15.dp)),
                    shape = RoundedCornerShape(15.dp),
                    color = Color.Transparent,
                    border = androidx.compose.foundation.BorderStroke(
                        1.8.dp,
                        Brush.horizontalGradient(listOf(Color(0xFFFFE6A3), dashboardGold, dashboardIce, dashboardGold))
                    ),
                    tonalElevation = 4.dp
                ) {
                    Row(
                        Modifier.fillMaxWidth()
                            .background(
                                Brush.linearGradient(listOf(Color(0xFF245F8B), Color(0xFF123D62), Color(0xFF09233D))),
                                RoundedCornerShape(13.dp)
                            )
                            .border(
                                1.dp,
                                Brush.verticalGradient(listOf(Color(0x99FFFFFF), dashboardIce.copy(alpha = 0.32f), dashboardGold.copy(alpha = 0.42f))),
                                RoundedCornerShape(13.dp)
                            )
                            .padding(horizontal = 13.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            Modifier.width(4.dp).height(27.dp).clip(RoundedCornerShape(3.dp))
                                .background(Brush.verticalGradient(listOf(Color(0xFFFFF0C2), dashboardGold, dashboardIce)))
                        )
                        Text(
                            dashboardText(currentLang, "Accès rapide", "Quick access", "Schnellzugriff", "Hızlı erişim", "Быстрый доступ", "快捷入口", "Accesso rapido"),
                            modifier = Modifier.weight(1f).semantics { heading() },
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = dashboardGold
                        )
                        Icon(Icons.Outlined.Apps, contentDescription = null, tint = dashboardIce, modifier = Modifier.size(22.dp))
                    }
                }
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val columns = dashboardShortcutColumnCount(maxWidth.value.toInt())
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        dashboardShortcuts.chunked(4).forEachIndexed { groupIndex, group ->
                            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                Text(
                                    if (groupIndex == 0) {
                                        dashboardText(currentLang, "ÉQUIPEMENT & JEU", "GAMEPLAY", "SPIEL & TEAM", "OYUN", "ИГРА", "游戏", "GIOCO")
                                    } else {
                                        dashboardText(currentLang, "ALLIANCE & OUTILS", "ALLIANCE & TOOLS", "ALLIANZ & TOOLS", "İTTİFAK & ARAÇLAR", "АЛЬЯНС И ИНСТРУМЕНТЫ", "联盟与工具", "ALLEANZA & STRUMENTI")
                                    },
                                    modifier = Modifier.padding(start = 4.dp).semantics { heading() },
                                    color = dashboardIce.copy(alpha = 0.9f),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 1.15.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    group.chunked(columns).forEach { line ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            line.forEach { shortcut ->
                                                DashboardShortcutCard(
                                                    title = shortcut.title,
                                                    description = shortcut.description,
                                                    icon = shortcut.icon,
                                                    accentColor = shortcut.accentColor,
                                                    onClick = shortcut.onClick,
                                                    modifier = Modifier.weight(1f).fillMaxHeight()
                                                )
                                            }
                                            repeat(columns - line.size) { Spacer(Modifier.weight(1f)) }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }


        // Accès direct à la boutique externe facultative : aucune fonction de base n'est conditionnée à un achat.
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    dashboardText(currentLang, "Packs & recharge facultatifs", "Optional packs & top-up", "Optionale Pakete & Aufladung", "İsteğe bağlı paketler", "Дополнительные наборы", "可选礼包与充值", "Pacchetti e ricariche facoltativi"),
                    modifier = Modifier.semantics { heading() },
                    color = dashboardGold,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold
                )
                DashboardShortcutCard(
                    title = dashboardText(currentLang, "Boutique GamerMall", "GamerMall store", "GamerMall-Shop", "GamerMall mağazası", "Магазин GamerMall", "GamerMall 商店", "Negozio GamerMall"),
                    description = dashboardText(currentLang, "Ouvrir le site externe pour les Gold Cuffs. Paiement et livraison restent gérés par GamerMall.", "Open the external site for Gold Cuffs. Payment and delivery remain managed by GamerMall.", "Externe Website für Gold Cuffs öffnen. Zahlung und Lieferung erfolgen über GamerMall.", "Gold Cuffs için harici siteyi aç. Ödeme ve teslimat GamerMall tarafından yönetilir.", "Открыть внешний сайт Gold Cuffs. Оплата и доставка выполняются GamerMall.", "打开 Gold Cuffs 外部网站。付款和发货由 GamerMall 处理。", "Apri il sito esterno per i Gold Cuffs. Pagamento e consegna restano gestiti da GamerMall."),
                    icon = Icons.Outlined.ShoppingCart,
                    accentColor = dashboardGold,
                    onClick = onOpenRechargeStore,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Carte capture & autorisations (les autorisations disparaissent dès qu'elles sont accordées)
        // Reprendre explicitement le panneau nordique : la Card Material par défaut
        // réintroduisait une surface grisâtre qui cassait le thème bleu du tableau de bord.
        item {
            Card(
                modifier = Modifier.fillMaxWidth().shadow(4.dp, RoundedCornerShape(22.dp)),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF0D3154)),
                elevation = CardDefaults.cardElevation(defaultElevation = 9.dp),
                border = androidx.compose.foundation.BorderStroke(2.dp, Brush.horizontalGradient(listOf(dashboardGold, dashboardIce, dashboardGold)))
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            dashboardCaptureSetupTitle(currentLang, permissionsGranted = allPermissionsGranted),
                            modifier = Modifier.weight(1f).semantics { heading() },
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (allPermissionsGranted) {
                            IconButton(
                                onClick = { showCaptureSettings = !showCaptureSettings },
                                // Keep the settings control comfortably tappable on phones.
                                modifier = Modifier
                                    .size(48.dp)
                                    .semantics {
                                        stateDescription = if (showCaptureSettings) {
                                            dashboardText(currentLang, "Réglages affichés", "Settings expanded", "Einstellungen geöffnet", "Ayarlar açık", "Настройки открыты", "设置已展开", "Impostazioni aperte")
                                        } else {
                                            dashboardText(currentLang, "Réglages masqués", "Settings collapsed", "Einstellungen geschlossen", "Ayarlar kapalı", "Настройки скрыты", "设置已收起", "Impostazioni chiuse")
                                        }
                                    }
                            ) {
                                Icon(
                                    Icons.Outlined.Settings,
                                    contentDescription = dashboardText(currentLang, "Réglages capture", "Capture settings", "Aufnahmeeinstellungen", "Yakalama ayarları", "Настройки захвата", "截图设置", "Impostazioni acquisizione")
                                )
                            }
                        }
                    }

                    // Afficher les boutons d'autorisation UNIQUEMENT s'il manque une permission ou si Settings est ouvert
                    if (!allPermissionsGranted || showCaptureSettings) {
                        if (!hasUsagePermission) {
                            Text(
                                dashboardUsageAccessStatusLabel(currentLang, granted = false),
                                color = dashboardGold,
                                fontWeight = FontWeight.Medium
                            )
                            Button(
                                onClick = onOpenUsageSettings,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    dashboardText(currentLang, "Autoriser les statistiques d’utilisation", "Allow usage access", "Nutzungszugriff erlauben", "Kullanım erişimine izin ver", "Разрешить доступ к статистике", "允许访问使用情况", "Consenti accesso ai dati di utilizzo"),
                                    maxLines = 2,
                                    textAlign = TextAlign.Center,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        } else {
                            Text(
                                dashboardUsageAccessStatusLabel(currentLang, granted = true),
                                color = Color(0xFF34D399),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }

                        // La détection du jeu utilise uniquement Usage Access.
                        // Aucun droit de superposition ni bouton flottant n'est requis.


                    }

                    BoxWithConstraints(Modifier.fillMaxWidth()) {
                        val narrowActions = dashboardCaptureActionsUseStackedLayout(maxWidth.value.toInt())
                        if (narrowActions) {
                            Column(Modifier.fillMaxWidth()) {
                                if (!isMonitoringRunning) {
                                    Button(
                                        onClick = onStartMonitoring,
                                        enabled = hasUsagePermission,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                        dashboardMonitoringActionLabel(currentLang, isRunning = false),
                                        maxLines = 2,
                                        textAlign = TextAlign.Center,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    }
                                } else {
                                    OutlinedButton(
                                        onClick = onStopMonitoring,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                        dashboardMonitoringActionLabel(currentLang, isRunning = true),
                                        maxLines = 2,
                                        textAlign = TextAlign.Center,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    }
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (!isMonitoringRunning) {
                                    Button(
                                        onClick = onStartMonitoring,
                                        enabled = hasUsagePermission,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(
                                            dashboardMonitoringActionLabel(currentLang, isRunning = false),
                                            maxLines = 2,
                                            textAlign = TextAlign.Center,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                } else {
                                    OutlinedButton(
                                        onClick = onStopMonitoring,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(
                                            dashboardMonitoringActionLabel(currentLang, isRunning = true),
                                            maxLines = 2,
                                            textAlign = TextAlign.Center,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (isGameForeground) {
                        Text(
                            dashboardText(currentLang, "Land of Jail détecté au premier plan.", "Land of Jail detected in the foreground.", "Land of Jail läuft im Vordergrund.", "Land of Jail ön planda algılandı.", "Land of Jail обнаружена на переднем плане.", "已检测到 Land of Jail 正在前台运行。", "Land of Jail rilevato in primo piano."),
                            color = Color(0xFF34D399),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    if (pendingImportsCount > 0) {
                        BoxWithConstraints(Modifier.fillMaxWidth()) {
                            val analyzeLabel = dashboardText(currentLang, "Analyser", "Analyze", "Analysieren", "Analiz et", "Анализировать", "分析", "Analizza")
                            if (dashboardPendingImportsUseStackedLayout(maxWidth.value.toInt())) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        dashboardPendingImportsLabel(currentLang, pendingImportsCount),
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Button(
                                        onClick = onAnalyzeImportedImages,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(analyzeLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        dashboardPendingImportsLabel(currentLang, pendingImportsCount),
                                        modifier = Modifier.weight(1f),
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Button(onClick = onAnalyzeImportedImages) {
                                        Text(analyzeLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }

                    BoxWithConstraints(Modifier.fillMaxWidth()) {
                        if (dashboardCaptureActionsUseStackedLayout(maxWidth.value.toInt())) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilledTonalButton(
                                    onClick = onAnalyzeScreenNow,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        dashboardAnalyzeScreenLabel(currentLang),
                                        maxLines = 2,
                                        textAlign = TextAlign.Center,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                OutlinedButton(
                                    onClick = onPickImage,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        dashboardImportImageLabel(currentLang),
                                        maxLines = 2,
                                        textAlign = TextAlign.Center,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilledTonalButton(
                                    onClick = onAnalyzeScreenNow,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        dashboardAnalyzeScreenLabel(currentLang),
                                        maxLines = 2,
                                        textAlign = TextAlign.Center,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                TextButton(
                                    onClick = onPickImage,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        dashboardImportImageLabel(currentLang),
                                        maxLines = 2,
                                        textAlign = TextAlign.Center,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }



    }
    }
    }
}


internal fun dashboardText(
    language: AppLanguage,
    fr: String,
    en: String,
    de: String,
    tr: String,
    ru: String,
    zh: String,
    it: String
): String = when (language) {
    AppLanguage.FR -> fr
    AppLanguage.EN -> en
    AppLanguage.DE -> de
    AppLanguage.TR -> tr
    AppLanguage.RU -> ru
    AppLanguage.ZH -> zh
    AppLanguage.IT -> it
}


private fun dashboardRoleLabel(role: PlayerRole, language: AppLanguage): String = when (role) {
    PlayerRole.LEADER_RALLIEMENT -> dashboardText(language, "Leader de ralliement", "Rally leader", "Sammelführer", "Seferberlik lideri", "Лидер сбора", "集结队长", "Capo del rally")
    PlayerRole.ASSAUT_DPS -> dashboardText(language, "Assaut / DPS", "Assault / DPS", "Angriff / DPS", "Taarruz / DPS", "Штурм / Урон", "突击 / 输出", "Assalto / DPS")
    PlayerRole.DEFENSEUR_GARNISON -> dashboardText(language, "Défenseur / Garnison", "Defender / Garrison", "Verteidiger / Garnison", "Savunma / Garnizon", "Защита / Гарнизон", "防守 / 驻军", "Difensore / Guarnigione")
    PlayerRole.SOUTIEN_CONTROLE -> dashboardText(language, "Soutien / Contrôle", "Support / Control", "Unterstützung / Kontrolle", "Destek / Kontrol", "Поддержка / Контроль", "支援 / 控制", "Supporto / Controllo")
    PlayerRole.POLYVALENT_F2P -> dashboardText(language, "Polyvalent / F2P", "Versatile / F2P", "Vielseitig / F2P", "Çok yönlü / F2P", "Универсал / F2P", "多面手 / F2P", "Versatile / F2P")
}

private fun dashboardRoleDescription(role: PlayerRole, language: AppLanguage): String = when (role) {
    PlayerRole.LEADER_RALLIEMENT -> dashboardText(language, "Optimise la capacité de ralliement et les dégâts de groupe.", "Optimizes rally capacity and group damage.", "Optimiert Rally-Kapazität und Gruppenschaden.", "Seferberlik kapasitesini ve grup hasarını artırır.", "Повышает вместимость сбора и групповой урон.", "提升集结容量与团队伤害。", "Ottimizza la capacità del rally e i danni di squadra.")
    PlayerRole.ASSAUT_DPS -> dashboardText(language, "Maximise les dégâts bruts en escarmouche et duel.", "Maximizes raw damage in skirmishes and duels.", "Maximiert direkten Schaden in Gefechten und Duellen.", "Çatışma ve düellolarda doğrudan hasarı artırır.", "Максимизирует прямой урон в стычках и дуэлях.", "最大化遭遇战与决斗中的直接伤害。", "Massimizza i danni diretti negli scontri e nei duelli.")
    PlayerRole.DEFENSEUR_GARNISON -> dashboardText(language, "Protège la base avec tanks, boucliers et contre-attaques.", "Protects the base with tanks, shields and counterattacks.", "Schützt die Basis mit Tanks, Schilden und Gegenangriffen.", "Tanklar, kalkanlar ve karşı saldırılarla üssü korur.", "Защищает базу танками, щитами и контратаками.", "使用坦克、护盾和反击保护基地。", "Protegge la base con unità resistenti, scudi e contrattacchi.")
    PlayerRole.SOUTIEN_CONTROLE -> dashboardText(language, "Soins, réductions de dégâts et effets de contrôle.", "Healing, damage reduction and control effects.", "Heilung, Schadensreduzierung und Kontrolleffekte.", "İyileştirme, hasar azaltma ve kontrol etkileri.", "Лечение, снижение урона и эффекты контроля.", "治疗、减伤与控制效果。", "Cure, riduzione dei danni ed effetti di controllo.")
    PlayerRole.POLYVALENT_F2P -> dashboardText(language, "Progression équilibrée et gestion stricte des ressources.", "Balanced progression and careful resource management.", "Ausgewogene Entwicklung und sorgfältige Ressourcenverwaltung.", "Dengeli ilerleme ve dikkatli kaynak yönetimi.", "Сбалансированное развитие и бережное управление ресурсами.", "均衡发展并谨慎管理资源。", "Progressione equilibrata e gestione attenta delle risorse.")
}

internal fun dashboardContentMaxWidth(screenWidthDp: Int): Int = if (screenWidthDp >= 1440) 1360 else 1200

internal fun dashboardHeroBannerHeightDp(contentWidthDp: Int): Int = when {
    contentWidthDp < 360 -> 148
    contentWidthDp < 420 -> 156
    contentWidthDp < 600 -> 176
    contentWidthDp < 720 -> 190
    contentWidthDp < 960 -> 210
    contentWidthDp < 1200 -> 230
    else -> 250
}

internal fun dashboardSectionSpacing(screenWidthDp: Int): Int = when {
    screenWidthDp >= 1440 -> 24
    screenWidthDp >= 720 -> 20
    else -> 16
}

internal fun dashboardResourceEventGap(contentWidthDp: Int): Int = when {
    contentWidthDp >= 1440 -> 24
    contentWidthDp >= 1080 -> 18
    else -> 12
}

internal fun dashboardResourceEventWeights(contentWidthDp: Int): Pair<Float, Float> =
    if (contentWidthDp >= 1200) 1.1f to 0.9f else 1.15f to 0.85f

internal fun dashboardShortcutColumnCount(maxWidthDp: Int): Int = when {
    // Quatre plaques restent lisibles dès 960 dp ; cela évite une troisième rangée sur tablette paysage.
    maxWidthDp >= 960 -> 4
    maxWidthDp >= 720 -> 3
    else -> 2
}

internal fun dashboardStatColumnCount(maxWidthDp: Int): Int = when {
    // La Vue d’ensemble contient trois indicateurs : ne jamais réserver une quatrième colonne.
    maxWidthDp >= 720 -> 3
    else -> 2
}

// Keep the three event actions readable beside the longer resource inventory.
internal fun dashboardResourceEventSideBySide(maxWidthDp: Int): Boolean = maxWidthDp >= 960

internal fun dashboardPendingImportsUseStackedLayout(maxWidthDp: Int): Boolean = maxWidthDp < 420

internal fun dashboardCaptureActionsUseStackedLayout(maxWidthDp: Int): Boolean = maxWidthDp < 420

private data class DashboardStat(
    val title: String,
    val value: String,
    val icon: ImageVector
)

internal fun dashboardShortcutAccentArgb(index: Int): Long = when {
    // Une seule famille nordique pour les raccourcis : alternance glace/or,
    // sans arc-en-ciel qui détourne l'identité visuelle bleu nuit du tableau.
    index < 0 -> throw IllegalArgumentException("Unknown dashboard shortcut index")
    index % 2 == 0 -> 0xFF67D8FF // ice
    else -> 0xFFFFC857 // gold
}

private data class DashboardShortcut(
    val title: String,
    val description: String,
    val icon: ImageVector,
    val onClick: () -> Unit,
    val accentColor: Color
)

@Composable
private fun DashboardShortcutCard(
    title: String,
    description: String,
    icon: ImageVector,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .heightIn(min = 112.dp)
            .shadow(8.dp, RoundedCornerShape(20.dp))
            .clickable(onClick = onClick, role = Role.Button)
            .semantics(mergeDescendants = true) {
                contentDescription = dashboardShortcutAccessibilityLabel(title, description)
            },
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF08213A)),
        elevation = CardDefaults.cardElevation(defaultElevation = 12.dp),
        border = androidx.compose.foundation.BorderStroke(
            2.dp,
            Brush.horizontalGradient(
                listOf(Color(0xFFFFE7AA), accentColor, dashboardGold, dashboardIce, Color(0xFFFFD978))
            )
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xFF245B86), Color(0xFF123B60), Color(0xFF071A2E))
                    ),
                    RoundedCornerShape(18.dp)
                )
                .border(
                    1.dp,
                    Brush.verticalGradient(
                        listOf(Color(0x99FFFFFF), accentColor.copy(alpha = 0.42f), Color(0x663B83B0))
                    ),
                    RoundedCornerShape(18.dp)
                )
        ) {
            // Chanfrein intérieur : une seconde arête claire donne à la plaque
            // une épaisseur lisible, sans modifier la zone tactile ni le contenu.
            Box(
                Modifier.fillMaxSize().padding(5.dp)
                    .border(
                        1.dp,
                        Brush.verticalGradient(
                            listOf(Color(0xAAFFFFFF), accentColor.copy(alpha = 0.62f), Color(0x664A83AA))
                        ),
                        RoundedCornerShape(15.dp)
                    )
            )
            BoxWithConstraints(
                modifier = Modifier.fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 12.dp)
            ) {
                val horizontalLayout = maxWidth >= 240.dp
                val medallion: @Composable () -> Unit = {
                    Box(
                        modifier = Modifier
                            .size(if (horizontalLayout) 42.dp else 46.dp)
                            .shadow(7.dp, CircleShape)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    listOf(Color(0xFFFFF0C2), accentColor.copy(alpha = 0.78f), Color(0xFF17466F), Color(0xFF06172B))
                                )
                            )
                            .border(
                                2.dp,
                                Brush.sweepGradient(listOf(Color(0xFFFFF0C2), accentColor, dashboardGold, dashboardIce, accentColor)),
                                CircleShape
                            )
                            .padding(1.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier.fillMaxSize()
                                .background(Color(0xFF0B2B49), CircleShape)
                                .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
                        }
                    }
                }
                if (horizontalLayout) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        medallion()
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                title,
                                color = Color(0xFFFFE2A0),
                                fontWeight = FontWeight.ExtraBold,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                description,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFD8E9F8),
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                } else {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        horizontalAlignment = Alignment.Start
                    ) {
                        medallion()
                        Text(
                            title,
                            color = Color(0xFFFFE2A0),
                            fontWeight = FontWeight.ExtraBold,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            description,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFD8E9F8),
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            // Liseré supérieur et reflet inférieur : la carte paraît sertie,
            // sans ajouter de couche interactive ni modifier la cible tactile.
            Box(
                Modifier.align(Alignment.TopStart).padding(horizontal = 12.dp, vertical = 1.dp)
                    .fillMaxWidth(0.42f).height(2.dp)
                    .background(Brush.horizontalGradient(listOf(Color(0xFFFFF0C2), accentColor, Color.Transparent)), RoundedCornerShape(2.dp))
            )
            Box(
                Modifier.align(Alignment.BottomEnd).padding(horizontal = 12.dp, vertical = 1.dp)
                    .fillMaxWidth(0.28f).height(1.dp)
                    .background(Brush.horizontalGradient(listOf(Color.Transparent, dashboardIce.copy(alpha = 0.7f))), RoundedCornerShape(2.dp))
            )
            // Rivets métalliques aux quatre angles : détail de plaque forgée,
            // purement décoratif et hors de la zone de contenu/interaction.
            listOf(
                Alignment.TopEnd,
                Alignment.BottomStart
            ).forEach { corner ->
                Box(
                    Modifier.align(corner).padding(7.dp).size(5.dp)
                        .shadow(2.dp, CircleShape)
                        .background(
                            Brush.radialGradient(listOf(Color(0xFFFFF0C2), dashboardGold, Color(0xFF8A5B20))),
                            CircleShape
                        )
                        .border(0.5.dp, Color(0xFF071A2E), CircleShape)
                )
            }
        }
    }
}
package com.landsofjail.assistant.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.landsofjail.assistant.data.GeminiAssistantRepository
import com.landsofjail.assistant.model.*
import kotlinx.coroutines.launch

@Composable
internal fun HeroesScreenExtracted(
    heroes: List<HeroRecord>,
    repository: GeminiAssistantRepository,
    language: AppLanguage,
    onHeroUpdate: (Int, HeroRecord, HeroRecord) -> Unit
) {
    val scope = rememberCoroutineScope()
    var catalog by remember { mutableStateOf<List<HeroCatalogEntry>>(emptyList()) }
    var isLoadingCatalog by remember { mutableStateOf(true) }
    var catalogError by remember { mutableStateOf<String?>(null) }
    var selectedHero by remember { mutableStateOf<HeroCatalogEntry?>(null) }
    var selectedDetails by remember { mutableStateOf<HeroWikiDetails?>(null) }
    var isLoadingDetails by remember { mutableStateOf(false) }
    var detailsError by remember { mutableStateOf<String?>(null) }
    var heroDetailsRequestId by remember { mutableIntStateOf(0) }
    var editingHero by remember { mutableStateOf<HeroRecord?>(null) }
    var editingHeroIndex by remember { mutableStateOf<Int?>(null) }
    var editName by remember { mutableStateOf("") }
    var editLevel by remember { mutableStateOf("") }
    var editStars by remember { mutableStateOf("") }
    var editPower by remember { mutableStateOf("") }
    var editRole by remember { mutableStateOf("") }
    var confirmedHeroFields by remember { mutableStateOf(setOf<String>()) }
    var confirmedHeroSkills by remember { mutableStateOf(setOf<String>()) }
    var showHeroHelp by remember { mutableStateOf(false) }

    val confirmWord = when (language) {
        AppLanguage.FR -> "Confirmer"
        AppLanguage.EN -> "Confirm"
        AppLanguage.DE -> "Bestätigen"
        AppLanguage.TR -> "Onayla"
        AppLanguage.RU -> "Подтвердить"
        AppLanguage.ZH -> "确认"
        AppLanguage.IT -> "Conferma"
    }

    val labels = when (language) {
        AppLanguage.FR -> listOf("Catalogue des héros", "Catalogue en ligne indisponible : les héros déjà enregistrés restent accessibles.", "Aucun héros disponible. Analyse une capture de ta fiche héros pour commencer.", "À obtenir", "HÉROS DANS TON PROFIL", "HÉROS NON ENCORE DÉBLOQUÉ", "Niveau", "Non renseigné", "Étoiles", "Puissance", "Non renseignée", "Rôle", "À vérifier", "certaines données sont incertaines", "Compétences de ton héros", "Niveau, étoiles et puissance seront renseignés dès que tu auras analysé sa fiche en jeu.", "Puissance max à 5★", "Idéal pour", "Compétences du héros", "Ouvrir la fiche wiki", "Modifier manuellement", "Fermer", "Nom", "Étoiles", "Puissance", "Rôle", "Enregistrer", "Annuler", "J’ai vérifié toutes les données du héros et de ses compétences")
        AppLanguage.IT -> listOf("Catalogo eroi", "Catalogo online non disponibile: gli eroi già salvati restano accessibili.", "Nessun eroe disponibile. Analizza uno screenshot della pagina degli eroi per iniziare.", "Da ottenere", "EROE NEL TUO PROFILO", "EROE NON ANCORA SBLOCCATO", "Livello", "Non indicato", "Stelle", "Potenza", "Non indicata", "Ruolo", "Da verificare", "alcuni dati sono incerti", "Abilità del tuo eroe", "Livello, stelle e potenza saranno compilati dopo aver analizzato la scheda dell’eroe nel gioco.", "Potenza massima a 5★", "Ideale per", "Abilità dell’eroe", "Apri la pagina wiki", "Modifica manualmente", "Chiudi", "Nome", "Stelle", "Potenza", "Ruolo", "Salva", "Annulla", "Ho verificato tutti i dati dell’eroe e le sue abilità")
        AppLanguage.EN -> listOf("Hero catalog", "Online catalog unavailable: previously saved heroes remain accessible.", "No heroes available. Analyze a screenshot of your hero page to get started.", "To obtain", "HERO IN YOUR PROFILE", "HERO NOT YET UNLOCKED", "Level", "Not reported", "Stars", "Power", "Not reported", "Role", "Check", "some data is uncertain", "Your hero's skills", "Level, stars and power will be filled in after you analyze your in-game hero page.", "Max power at 5★", "Best for", "Hero skills", "Open wiki page", "Edit manually", "Close", "Name", "Stars", "Power", "Role", "Save", "Cancel", "I verified all hero data and skills")
        AppLanguage.DE -> listOf("Heldenkatalog", "Online-Katalog nicht verfügbar: bereits gespeicherte Helden bleiben zugänglich.", "Keine Helden verfügbar. Analysiere einen Screenshot deiner Heldenseite, um zu beginnen.", "Zu erhalten", "HELD IN DEINEM PROFIL", "HELD NOCH NICHT FREIGESCHALTET", "Level", "Nicht angegeben", "Sterne", "Stärke", "Nicht angegeben", "Rolle", "Prüfen", "einige Daten sind unsicher", "Fähigkeiten deines Helden", "Level, Sterne und Stärke werden nach der Analyse deiner Heldenseite im Spiel eingetragen.", "Maximale Stärke bei 5★", "Ideal für", "Heldenfähigkeiten", "Wiki-Seite öffnen", "Manuell bearbeiten", "Schließen", "Name", "Sterne", "Stärke", "Rolle", "Speichern", "Abbrechen", "Ich habe alle Heldendaten und Fähigkeiten geprüft")
        AppLanguage.RU -> listOf("Каталог героев", "Онлайн-каталог недоступен: сохранённые герои остаются доступны.", "Герои не найдены. Для начала проанализируйте снимок страницы героя в игре.", "Получить", "ГЕРОЙ В ВАШЕМ ПРОФИЛЕ", "ГЕРОЙ ЕЩЁ НЕ ОТКРЫТ", "Уровень", "Не указано", "Звёзды", "Мощь", "Не указано", "Роль", "Проверить", "некоторые данные неточны", "Навыки вашего героя", "Уровень, звёзды и мощь появятся после анализа страницы героя в игре.", "Макс. мощь при 5★", "Лучше всего для", "Навыки героя", "Открыть страницу вики", "Изменить вручную", "Закрыть", "Имя", "Звёзды", "Мощь", "Роль", "Сохранить", "Отмена", "Я проверил все данные героя и навыки")
        AppLanguage.TR -> listOf("Kahraman kataloğu", "Çevrimiçi katalog kullanılamıyor: kayıtlı kahramanlara erişilebilir.", "Kullanılabilir kahraman yok. Başlamak için oyun içindeki kahraman sayfanın ekran görüntüsünü analiz et.", "Elde et", "PROFİLİNDEKİ KAHRAMAN", "HENÜZ AÇILMAMIŞ KAHRAMAN", "Seviye", "Belirtilmedi", "Yıldız", "Güç", "Belirtilmedi", "Rol", "Kontrol et", "bazı veriler kesin değil", "Kahramanının yetenekleri", "Seviye, yıldız ve güç oyun içi kahraman sayfanı analiz ettiğinde doldurulacak.", "5★ maksimum güç", "Şunlar için ideal", "Kahraman yetenekleri", "Wiki sayfasını aç", "Elle düzenle", "Kapat", "Ad", "Yıldız", "Güç", "Rol", "Kaydet", "İptal", "Kahramanın tüm verilerini ve yeteneklerini kontrol ettim")
        AppLanguage.ZH -> listOf("英雄目录", "在线目录不可用：已保存的英雄仍可访问。", "没有可用英雄。请先分析游戏内英雄页面截图。", "待获取", "已拥有英雄", "尚未解锁英雄", "等级", "未填写", "星级", "战力", "未填写", "定位", "请核实", "部分数据不确定", "英雄技能", "分析游戏内英雄页面后，将填写等级、星级和战力。", "5★最高战力", "适合用途", "英雄技能", "打开维基页面", "手动编辑", "关闭", "名称", "星级", "战力", "定位", "保存", "取消", "我已核对英雄的全部数据和技能")
    }

    LaunchedEffect(language, repository) {
        isLoadingCatalog = true
        repository.fetchHeroCatalog(language)
            .onSuccess {
                catalog = it
                catalogError = null
            }
            .onFailure {
                catalogError = it.message ?: "Catalogue indisponible."
            }
        isLoadingCatalog = false
    }

    val ownedByName = remember(heroes) {
        heroes.withIndex().associate { indexed ->
            canonicalHeroIdentity(indexed.value.nom) to (indexed.index to indexed.value)
        }
    }
    val visibleEntries = remember(catalog, heroes) {
        val source = if (catalog.isNotEmpty()) catalog else heroes.map { hero ->
            HeroCatalogEntry(
                slug = hero.nom.lowercase().replace(Regex("[^a-z0-9]+"), "-"),
                nom = hero.nom,
                avatarUrl = hero.avatarUrl,
                imageUrl = hero.imageUrl,
                rarete = hero.rarete,
                typeTroupe = hero.typeTroupe,
                wikiUrl = hero.wikiUrl.orEmpty()
            )
        }
        source.distinctBy { canonicalHeroIdentity(it.nom) }.sortedByDescending { entry ->
            ownedByName.containsKey(canonicalHeroIdentity(entry.nom))
        }
    }

    fun openHero(entry: HeroCatalogEntry) {
        val requestId = heroDetailsRequestId + 1
        heroDetailsRequestId = requestId
        selectedHero = entry
        selectedDetails = null
        detailsError = null
        isLoadingDetails = true
        scope.launch {
            val result = repository.fetchHeroDetails(entry.nom, language)
            // A slower response for a previously selected hero must not replace
            // the details (or loading state) of the currently selected hero.
            if (heroDetailsRequestId == requestId && selectedHero?.slug == entry.slug) {
                result
                    .onSuccess { selectedDetails = it }
                    .onFailure { detailsError = it.message ?: "Détails non disponibles." }
                isLoadingDetails = false
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(labels[0], style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(
                    "${heroes.size} héros dans ton profil · ${if (catalog.isNotEmpty()) catalog.size else visibleEntries.size} affichés",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { showHeroHelp = true }) {
                    Icon(
                        Icons.Outlined.Info,
                        contentDescription = when (language) {
                            AppLanguage.FR -> "Aide héros"; AppLanguage.EN -> "Hero help"; AppLanguage.DE -> "Heldenhilfe"
                            AppLanguage.TR -> "Kahraman yardımı"; AppLanguage.RU -> "Справка по героям"; AppLanguage.ZH -> "英雄帮助"; AppLanguage.IT -> "Aiuto eroi"
                        }
                    )
                }
                if (isLoadingCatalog) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                }
            }
        }
        if (showHeroHelp) {
            AlertDialog(
                onDismissRequest = { showHeroHelp = false },
                title = { Text(when (language) {
                    AppLanguage.FR -> "Gérer les héros"; AppLanguage.EN -> "Managing heroes"; AppLanguage.DE -> "Helden verwalten"
                    AppLanguage.TR -> "Kahramanları yönetme"; AppLanguage.RU -> "Управление героями"; AppLanguage.ZH -> "管理英雄"; AppLanguage.IT -> "Gestire gli eroi"
                }) },
                text = { Text(when (language) {
                    AppLanguage.FR -> "Le catalogue présente les héros disponibles ; les fiches de ton profil servent au Coach. Vérifie le nom, le niveau, les étoiles, la puissance et le rôle après une importation ou une modification. Ne confirme les données qu'après contrôle. Les conseils dépendent des informations réellement renseignées."
                    AppLanguage.EN -> "The catalog lists available heroes; your profile records are used by the Coach. Verify name, level, stars, power and role after importing or editing. Confirm data only after checking it. Advice depends on the information actually entered."
                    AppLanguage.DE -> "Der Katalog zeigt verfügbare Helden; die Profileinträge werden vom Coach verwendet. Prüfe nach Import oder Bearbeitung Name, Stufe, Sterne, Stärke und Rolle. Bestätige Daten erst nach der Kontrolle. Empfehlungen hängen von den tatsächlich eingegebenen Angaben ab."
                    AppLanguage.TR -> "Katalog mevcut kahramanları gösterir; Koç profilindeki kayıtları kullanır. İçe aktarma veya düzenlemeden sonra ad, seviye, yıldız, güç ve rolü doğrula. Verileri yalnızca kontrol ettikten sonra onayla. Öneriler girilen gerçek bilgilere bağlıdır."
                    AppLanguage.RU -> "В каталоге показаны доступные герои; советник использует записи профиля. После импорта или редактирования проверьте имя, уровень, звёзды, силу и роль. Подтверждайте данные только после проверки. Советы зависят от фактически введённых сведений."
                    AppLanguage.ZH -> "目录展示可用英雄；成长教练使用个人档案中的记录。导入或编辑后，请核对名称、等级、星级、战力和定位。检查无误后再确认数据。建议取决于实际填写的信息。"
                    AppLanguage.IT -> "Il catalogo mostra gli eroi disponibili; il Coach utilizza le schede del profilo. Dopo un'importazione o una modifica, verifica nome, livello, stelle, potenza e ruolo. Conferma i dati solo dopo il controllo. I consigli dipendono dalle informazioni inserite."
                }) },
                confirmButton = {
                    TextButton(onClick = { showHeroHelp = false }) {
                        Text(when (language) {
                            AppLanguage.FR -> "Compris"; AppLanguage.EN -> "Got it"; AppLanguage.DE -> "Verstanden"
                            AppLanguage.TR -> "Anladım"; AppLanguage.RU -> "Понятно"; AppLanguage.ZH -> "知道了"; AppLanguage.IT -> "Ho capito"
                        })
                    }
                }
            )
        }

        if (catalogError != null && catalog.isEmpty()) {
            Text(
                "Catalogue en ligne indisponible : les héros déjà enregistrés restent accessibles.",
                color = Color(0xFFFBBF24),
                style = MaterialTheme.typography.bodySmall
            )
        }

        if (visibleEntries.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(labels[2])
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 112.dp),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(visibleEntries, key = { it.slug }) { entry ->
                    val ownedEntry = ownedByName[canonicalHeroIdentity(entry.nom)]
        val owned = ownedEntry?.second
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { openHero(entry) },
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        ),
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            if (owned != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        )
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1f)
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                contentAlignment = Alignment.Center
                            ) {
                                val portrait = entry.avatarUrl ?: entry.imageUrl
                                if (!portrait.isNullOrBlank()) {
                                    AsyncImage(
                                        model = portrait,
                                        contentDescription = entry.nom,
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop
                                    )
                                } else {
                                    Text(
                                        entry.nom.take(1).uppercase(),
                                        color = MaterialTheme.colorScheme.primary,
                                        style = MaterialTheme.typography.headlineLarge
                                    )
                                }
                                if (owned == null) {
                                    Box(
                                        Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(5.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(Color(0xAA080D16))
                                            .padding(horizontal = 6.dp, vertical = 3.dp)
                                    ) {
                                        Text(labels[3], color = Color.LightGray, style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                            Column(Modifier.padding(horizontal = 8.dp, vertical = 5.dp)) {
                                Text(
                                    entry.nom,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    fontWeight = FontWeight.SemiBold,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(entry.rarete ?: "—", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelSmall)
                                    if (owned != null) {
                                        Text(owned.niveauTexte, color = Color(0xFF6EE7B7), style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                                if (owned?.etoiles != null) {
                                    Text(owned.etoiles, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    selectedHero?.let { entry ->
        val ownedEntry = ownedByName[entry.nom.lowercase().filter(Char::isLetterOrDigit)]
        val owned = ownedEntry?.second
        AlertDialog(
            onDismissRequest = { selectedHero = null },
            title = {
                Text(selectedDetails?.nom ?: entry.nom, maxLines = 1, overflow = TextOverflow.Ellipsis)
            },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 520.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val portrait = selectedDetails?.imageUrl ?: selectedDetails?.avatarUrl ?: entry.imageUrl ?: entry.avatarUrl
                    if (!portrait.isNullOrBlank()) {
                        AsyncImage(
                            model = portrait,
                            contentDescription = entry.nom,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(190.dp)
                                .clip(RoundedCornerShape(12.dp)),
                            contentScale = ContentScale.Crop
                        )
                    }
                    if (isLoadingDetails) {
                        CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
                    }
                    if (detailsError != null) {
                        Text(detailsError.orEmpty(), color = Color(0xFFFBBF24), style = MaterialTheme.typography.bodySmall)
                    }
                    Text(
                        if (owned != null) labels[4] else labels[5],
                        color = if (owned != null) Color(0xFF6EE7B7) else MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                    val rarity = selectedDetails?.rarete ?: entry.rarete
                    val troop = selectedDetails?.typeTroupe ?: entry.typeTroupe
                    Text(listOfNotNull(rarity, troop, selectedDetails?.saison).joinToString(" · "))
                    if (owned != null) {
                        Text("${labels[6]} : ${owned.niveauTexte}")
                        Text("${labels[8]} : ${owned.etoiles ?: labels[7]}")
                        Text("${labels[9]} : ${owned.puissanceHero ?: labels[10]}")
                        Text("${labels[11]} : ${owned.roleHero ?: troop ?: labels[7]}")
                        if (owned.incertain) {
                            Text(
                                "${labels[12]} : ${owned.raisonIncertitude ?: labels[13]}",
                                color = Color(0xFFFBBF24),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        if (owned.competences.isNotEmpty()) {
                            Text(labels[14], fontWeight = FontWeight.Bold)
                            owned.competences.forEach { skill ->
                                Text("${skill.nom} · ${skill.niveau}", fontWeight = FontWeight.SemiBold)
                                skill.description?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                            }
                        }
                    } else {
                        Text(labels[15])
                    }
                    selectedDetails?.puissanceMax5Etoiles?.let { Text("${labels[16]} : $it") }
                    selectedDetails?.resumeBio?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                    selectedDetails?.idealPour?.let { Text("${labels[17]} : $it", style = MaterialTheme.typography.bodySmall) }
                    val skills = selectedDetails?.competences.orEmpty()
                    if (skills.isNotEmpty()) {
                        Text(labels[18], fontWeight = FontWeight.Bold)
                        skills.forEach { skill ->
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (!skill.iconUrl.isNullOrBlank()) {
                                    AsyncImage(
                                        model = skill.iconUrl,
                                        contentDescription = null,
                                        modifier = Modifier.size(36.dp).clip(RoundedCornerShape(8.dp)),
                                        contentScale = ContentScale.Crop
                                    )
                                }
                                Column(Modifier.weight(1f)) {
                                    Text("${skill.nom} · ${skill.niveau}", fontWeight = FontWeight.SemiBold)
                                    skill.description?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                                }
                            }
                        }
                    }
                    if (!selectedDetails?.wikiUrl.isNullOrBlank()) {
                        val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
                        TextButton(onClick = { uriHandler.openUri(selectedDetails!!.wikiUrl) }) {
                            Text(labels[19])
                        }
                    }
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (owned != null) {
                        TextButton(onClick = {
                            editingHero = owned
                            editingHeroIndex = ownedEntry?.first
                            editName = owned.nom
                            editLevel = owned.niveau?.toString().orEmpty()
                            editStars = owned.etoiles.orEmpty()
                            editPower = owned.puissanceHero.orEmpty()
                            editRole = owned.roleHero.orEmpty()
                            confirmedHeroFields = emptySet()
                            confirmedHeroSkills = emptySet()
                            selectedHero = null
                        }) { Text(labels[20]) }
                    }
                    TextButton(onClick = { selectedHero = null }) { Text(labels[21]) }
                }
            }
        )
    }

    editingHero?.let { original ->
        AlertDialog(
            onDismissRequest = { editingHero = null },
            title = { Text("Modifier ${original.nom}") },
            text = {
                Column(
                    modifier = Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(editName, { editName = it }, label = { Text(labels[22]) }, singleLine = true)
                    OutlinedTextField(editLevel, { editLevel = it }, label = { Text(labels[6]) }, singleLine = true)
                    OutlinedTextField(editStars, { editStars = it }, label = { Text(labels[23]) }, singleLine = true)
                    OutlinedTextField(editPower, { editPower = it }, label = { Text(labels[24]) }, singleLine = true)
                    OutlinedTextField(editRole, { editRole = it }, label = { Text(labels[25]) }, singleLine = true)
                    listOf(
                        Triple("level", "$confirmWord ${labels[6]}", editLevel.toIntOrNull()?.let { it in 1..999 } == true),
                        Triple("stars", "$confirmWord ${labels[23]}", editStars.isNotBlank()),
                        Triple("power", "$confirmWord ${labels[24]}", editPower.isNotBlank()),
                        Triple("role", "$confirmWord ${labels[25]}", editRole.isNotBlank())
                    ).forEach { (key, caption, present) ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = key in confirmedHeroFields,
                                enabled = present,
                                onCheckedChange = { checked ->
                                    confirmedHeroFields = if (checked) confirmedHeroFields + key else confirmedHeroFields - key
                                }
                            )
                            Text(caption, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    if (original.competences.isNotEmpty()) {
                        Text(labels[18], fontWeight = FontWeight.Bold)
                        original.competences.forEach { skill ->
                            val key = canonicalHeroIdentity(skill.nom)
                            val valid = isKnownTacticalLevel(skill.niveau)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(
                                    checked = key in confirmedHeroSkills,
                                    enabled = valid,
                                    onCheckedChange = { checked ->
                                        confirmedHeroSkills = if (checked) confirmedHeroSkills + key else confirmedHeroSkills - key
                                    }
                                )
                                Column(Modifier.weight(1f)) {
                                    Text("$confirmWord: ${skill.nom} · ${skill.niveau}", style = MaterialTheme.typography.bodySmall)
                                    skill.description?.let { Text(it, style = MaterialTheme.typography.labelSmall) }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val parsedLevel = editLevel.trim().takeIf { it.isNotEmpty() }?.toIntOrNull()
                    if (editLevel.isNotBlank() && (parsedLevel == null || parsedLevel !in 1..999)) return@TextButton
                    val edited = original.copy(
                        nom = editName.trim().ifBlank { original.nom },
                        niveau = parsedLevel ?: original.niveau,
                        niveauTexte = parsedLevel?.let { "Niv. $it" } ?: original.niveauTexte,
                        etoiles = editStars.trim().ifBlank { original.etoiles },
                        puissanceHero = editPower.trim().ifBlank { original.puissanceHero },
                        roleHero = editRole.trim().ifBlank { original.roleHero }
                    )
                    val updated = applyManualHeroEdit(
                        previous = original,
                        updated = edited,
                        confirmAllData = false,
                        confirmedFields = confirmedHeroFields,
                        confirmedSkillNames = confirmedHeroSkills
                    )
                    editingHeroIndex?.let { index -> onHeroUpdate(index, original, updated) }
                    editingHero = null
                    editingHeroIndex = null
                }) { Text(labels[26]) }
            },
            dismissButton = { TextButton(onClick = { editingHero = null }) { Text(labels[27]) } }
        )
    }
}

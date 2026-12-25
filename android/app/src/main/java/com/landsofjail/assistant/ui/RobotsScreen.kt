package com.landsofjail.assistant.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.landsofjail.assistant.model.AppLanguage
import com.landsofjail.assistant.model.RobotRecord
import com.landsofjail.assistant.model.applyManualRobotEdit
import com.landsofjail.assistant.model.parseRobotSkillInputLines

@Composable
internal fun RobotsScreenExtracted(
    robots: List<RobotRecord>,
    onRobotsChange: (List<RobotRecord>) -> Unit,
    language: AppLanguage
) {
    var editingIndex by remember { mutableIntStateOf(-1) }
    var showEditor by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var level by remember { mutableStateOf("") }
    var power by remember { mutableStateOf("") }
    var rarity by remember { mutableStateOf("") }
    var skills by remember { mutableStateOf("") }
    var confirmedRobotFields by remember { mutableStateOf(setOf<String>()) }
    var confirmedRobotSkills by remember { mutableStateOf(setOf<String>()) }
    var showRobotHelp by remember { mutableStateOf(false) }
    val labels = when (language) {
        AppLanguage.FR -> listOf("Mes robots", "robot(s) enregistré(s)", "Ajouter", "Aucun robot enregistré. Ajoute-le manuellement ou importe une capture.", "Modifier", "Supprimer", "Données à vérifier", "Ajouter un robot", "Modifier le robot", "Nom", "Niveau", "Puissance", "Rareté", "Compétences (une par ligne : Nom: niveau)", "Enregistrer", "Annuler", "Inconnu", "J’ai vérifié toutes les données (retirer les alertes)")
        AppLanguage.TR -> listOf("Robotlarım", "kayıtlı robot", "Ekle", "Kayıtlı robot yok. Elle ekle veya ekran görüntüsü içe aktar.", "Düzenle", "Sil", "Veriler kontrol edilmeli", "Robot ekle", "Robotu düzenle", "Ad", "Seviye", "Güç", "Nadirlik", "Beceriler (her satıra bir tane: Ad: seviye)", "Kaydet", "İptal", "Bilinmiyor", "Tüm verileri kontrol ettim (uyarıları kaldır)")
        AppLanguage.RU -> listOf("Мои роботы", "робот(ов) сохранено", "Добавить", "Нет сохранённых роботов. Добавьте вручную или импортируйте снимок.", "Изменить", "Удалить", "Проверьте данные", "Добавить робота", "Изменить робота", "Имя", "Уровень", "Сила", "Редкость", "Навыки (по одному в строке: имя: уровень)", "Сохранить", "Отмена", "Неизвестно", "Я проверил все данные (снять предупреждения)")
        AppLanguage.ZH -> listOf("我的机器人", "个已保存机器人", "添加", "尚无已保存的机器人。可手动添加或导入截图。", "编辑", "删除", "请检查数据", "添加机器人", "编辑机器人", "名称", "等级", "战力", "稀有度", "技能（每行一项：名称: 等级）", "保存", "取消", "未知", "我已核对所有数据（清除警告）")
        AppLanguage.DE -> listOf("Meine Roboter", "gespeicherte(r) Roboter", "Hinzufügen", "Keine Roboter gespeichert. Füge einen manuell hinzu oder importiere einen Screenshot.", "Bearbeiten", "Löschen", "Daten prüfen", "Roboter hinzufügen", "Roboter bearbeiten", "Name", "Stufe", "Stärke", "Seltenheit", "Fähigkeiten (eine pro Zeile: Name: Stufe)", "Speichern", "Abbrechen", "Unbekannt", "Ich habe alle Daten geprüft (Warnungen entfernen)")
        AppLanguage.IT -> listOf("I miei robot", "robot salvati", "Aggiungi", "Nessun robot salvato. Aggiungilo manualmente o importa uno screenshot.", "Modifica", "Elimina", "Dati da verificare", "Aggiungi un robot", "Modifica il robot", "Nome", "Livello", "Potenza", "Rarità", "Abilità (una per riga: Nome: livello)", "Salva", "Annulla", "Sconosciuto", "Ho verificato tutti i dati (rimuovi gli avvisi)")
        AppLanguage.EN -> listOf("My robots", "robot(s) saved", "Add", "No robots saved. Add one manually or import a screenshot.", "Edit", "Delete", "Data needs checking", "Add robot", "Edit robot", "Name", "Level", "Power", "Rarity", "Skills (one per line: Name: level)", "Save", "Cancel", "Unknown", "I verified all data (clear warnings)")
    }

    fun openEditor(index: Int) {
        editingIndex = index
        val item = robots.getOrNull(index)
        name = item?.nom.orEmpty()
        level = item?.niveau.orEmpty()
        power = item?.puissance.orEmpty()
        rarity = item?.rarete.orEmpty()
        skills = item?.competences?.joinToString("\n") { "${it.nom}: ${it.niveau}" }.orEmpty()
        // Opening and saving an OCR record is not proof that every field was reviewed.
        confirmedRobotFields = emptySet()
        confirmedRobotSkills = emptySet()
        showEditor = true
    }

    val parsedEditorSkills = remember(skills, language) { parseRobotSkillInputLines(skills, labels[16]) }
    val confirmWord = when (language) {
        AppLanguage.FR -> "Confirmer"
        AppLanguage.EN -> "Confirm"
        AppLanguage.DE -> "Bestätigen"
        AppLanguage.TR -> "Onayla"
        AppLanguage.RU -> "Подтвердить"
        AppLanguage.ZH -> "确认"
        AppLanguage.IT -> "Conferma"
    }


    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(labels[0], style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("${robots.size} ${labels[1]}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = { showRobotHelp = true }) {
                Icon(
                    Icons.Outlined.Info,
                    contentDescription = when (language) {
                        AppLanguage.FR -> "Aide robots"; AppLanguage.EN -> "Robot help"; AppLanguage.DE -> "Roboterhilfe"
                        AppLanguage.TR -> "Robot yardımı"; AppLanguage.RU -> "Справка по роботам"; AppLanguage.ZH -> "机器人帮助"; AppLanguage.IT -> "Aiuto robot"
                    }
                )
            }
            FilledTonalButton(onClick = { openEditor(-1) }) {
                Icon(Icons.Outlined.Add, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text(labels[2])
            }
        }
        if (showRobotHelp) {
            AlertDialog(
                onDismissRequest = { showRobotHelp = false },
                title = { Text(when (language) {
                    AppLanguage.FR -> "Gérer les robots"; AppLanguage.EN -> "Managing robots"; AppLanguage.DE -> "Roboter verwalten"
                    AppLanguage.TR -> "Robotları yönetme"; AppLanguage.RU -> "Управление роботами"; AppLanguage.ZH -> "管理机器人"; AppLanguage.IT -> "Gestire i robot"
                }) },
                text = { Text(when (language) {
                    AppLanguage.FR -> "Ajoute ou importe tes robots, puis vérifie nom, niveau, puissance, rareté et compétences. Une donnée signalée comme incertaine doit être contrôlée avant utilisation par le Coach. Coche la confirmation uniquement après avoir vérifié toutes les informations."
                    AppLanguage.EN -> "Add or import your robots, then verify name, level, power, rarity and skills. Data marked uncertain must be checked before the Coach uses it. Confirm only after reviewing every field."
                    AppLanguage.DE -> "Füge Roboter hinzu oder importiere sie und prüfe Name, Stufe, Stärke, Seltenheit und Fähigkeiten. Als unsicher markierte Daten müssen vor der Nutzung durch den Coach geprüft werden. Bestätige erst nach Kontrolle aller Angaben."
                    AppLanguage.TR -> "Robotlarını ekle veya içe aktar; ardından ad, seviye, güç, nadirlik ve becerileri kontrol et. Belirsiz veriler Koç tarafından kullanılmadan önce doğrulanmalıdır. Onayı yalnızca tüm alanları kontrol ettikten sonra işaretle."
                    AppLanguage.RU -> "Добавьте роботов или импортируйте их, затем проверьте имя, уровень, силу, редкость и навыки. Сомнительные данные нужно проверить до использования советником. Подтверждайте сведения только после проверки всех полей."
                    AppLanguage.ZH -> "添加或导入机器人后，请核对名称、等级、战力、稀有度和技能。标记为不确定的数据在交给成长教练使用前必须检查。只有核对所有字段后才确认。"
                    AppLanguage.IT -> "Aggiungi o importa i robot, poi verifica nome, livello, potenza, rarità e abilità. I dati incerti vanno controllati prima che il Coach li utilizzi. Conferma solo dopo aver verificato tutti i campi."
                }) },
                confirmButton = {
                    TextButton(onClick = { showRobotHelp = false }) {
                        Text(when (language) {
                            AppLanguage.FR -> "Compris"; AppLanguage.EN -> "Got it"; AppLanguage.DE -> "Verstanden"
                            AppLanguage.TR -> "Anladım"; AppLanguage.RU -> "Понятно"; AppLanguage.ZH -> "知道了"; AppLanguage.IT -> "Ho capito"
                        })
                    }
                }
            )
        }
        if (robots.isEmpty()) {
            NordicPanelCard(Modifier.fillMaxWidth()) {
                Text(labels[3], Modifier.padding(18.dp))
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 20.dp)) {
                items(robots.indices.toList(), key = { index -> "${robots[index].nom}-$index" }) { index ->
                    val robot = robots[index]
                    NordicPanelCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(robot.nom, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text(listOfNotNull(robot.rarete, robot.niveau?.takeIf { it.isNotBlank() }?.let { "Niv. $it" }, robot.puissance?.takeIf { it.isNotBlank() }?.let { "Puissance $it" }).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                IconButton(onClick = { openEditor(index) }) { Icon(Icons.Outlined.Edit, contentDescription = labels[4]) }
                                IconButton(onClick = { onRobotsChange(robots.filterIndexed { i, _ -> i != index }) }) { Icon(Icons.Outlined.Delete, contentDescription = labels[5]) }
                            }
                            robot.competences.forEach { skill ->
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text("• ${skill.nom} — ${skill.niveau}", style = MaterialTheme.typography.bodySmall)
                                    if (skill.incertain) {
                                        Text(
                                            skill.raisonIncertitude ?: labels[6],
                                            color = MaterialTheme.colorScheme.error,
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                }
                            }
                            if (robot.incertain) Text(robot.raisonIncertitude ?: labels[6], color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }

    if (showEditor) {
        AlertDialog(
            onDismissRequest = { showEditor = false },
            title = { Text(if (editingIndex < 0) labels[7] else labels[8]) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(name, { name = it }, label = { Text(labels[9]) }, singleLine = true)
                    OutlinedTextField(level, { level = it }, label = { Text(labels[10]) }, singleLine = true)
                    OutlinedTextField(power, { power = it }, label = { Text(labels[11]) }, singleLine = true)
                    OutlinedTextField(rarity, { rarity = it }, label = { Text(labels[12]) }, singleLine = true)
                    OutlinedTextField(skills, { skills = it }, label = { Text(labels[13]) }, minLines = 2)
                    listOf(
                        Triple("level", "$confirmWord ${labels[10]}", level.isNotBlank()),
                        Triple("power", "$confirmWord ${labels[11]}", power.isNotBlank()),
                        Triple("rarity", "$confirmWord ${labels[12]}", rarity.isNotBlank())
                    ).forEach { (key, caption, present) ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = key in confirmedRobotFields,
                                enabled = present,
                                onCheckedChange = { checked ->
                                    confirmedRobotFields = if (checked) confirmedRobotFields + key else confirmedRobotFields - key
                                }
                            )
                            Text(caption, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    if (parsedEditorSkills.isNotEmpty()) {
                        Text(labels[13], fontWeight = FontWeight.Bold)
                        parsedEditorSkills.forEach { skill ->
                            val key = com.landsofjail.assistant.model.canonicalRobotIdentity(skill.nom)
                            val valid = skill.niveau.trim().lowercase() !in setOf("", "inconnu", "unknown", "-", "?")
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(
                                    checked = key in confirmedRobotSkills,
                                    enabled = valid,
                                    onCheckedChange = { checked ->
                                        confirmedRobotSkills = if (checked) confirmedRobotSkills + key else confirmedRobotSkills - key
                                    }
                                )
                                Text("$confirmWord: ${skill.nom} · ${skill.niveau}", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(enabled = name.isNotBlank(), onClick = {
                    val parsedSkills = parseRobotSkillInputLines(skills, labels[16])
                    val item = applyManualRobotEdit(
                        previous = robots.getOrNull(editingIndex),
                        name = name,
                        level = level,
                        power = power,
                        rarity = rarity,
                        skills = parsedSkills,
                        confirmAllData = false,
                        confirmedFields = confirmedRobotFields,
                        confirmedSkillNames = confirmedRobotSkills
                    )
                    onRobotsChange(if (editingIndex < 0) robots + item else robots.mapIndexed { i, old -> if (i == editingIndex) item else old })
                    showEditor = false
                }) { Text(labels[14]) }
            },
            dismissButton = { TextButton(onClick = { showEditor = false }) { Text(labels[15]) } }
        )
    }
}

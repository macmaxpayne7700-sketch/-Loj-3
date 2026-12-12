package com.landsofjail.assistant.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.landsofjail.assistant.model.AppLanguage
import com.landsofjail.assistant.model.RobotRecord
import com.landsofjail.assistant.model.RobotSkill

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
    val labels = when (language) {
        AppLanguage.FR -> listOf("Mes robots", "robot(s) enregistré(s)", "Ajouter", "Aucun robot enregistré. Ajoute-le manuellement ou importe une capture.", "Modifier", "Supprimer", "Données à vérifier", "Ajouter un robot", "Modifier le robot", "Nom", "Niveau", "Puissance", "Rareté", "Compétences (une par ligne : Nom: niveau)", "Enregistrer", "Annuler", "Inconnu")
        AppLanguage.TR -> listOf("Robotlarım", "kayıtlı robot", "Ekle", "Kayıtlı robot yok. Elle ekle veya ekran görüntüsü içe aktar.", "Düzenle", "Sil", "Veriler kontrol edilmeli", "Robot ekle", "Robotu düzenle", "Ad", "Seviye", "Güç", "Nadirlik", "Beceriler (her satıra bir tane: Ad: seviye)", "Kaydet", "İptal", "Bilinmiyor")
        AppLanguage.RU -> listOf("Мои роботы", "робот(ов) сохранено", "Добавить", "Нет сохранённых роботов. Добавьте вручную или импортируйте снимок.", "Изменить", "Удалить", "Проверьте данные", "Добавить робота", "Изменить робота", "Имя", "Уровень", "Сила", "Редкость", "Навыки (по одному в строке: имя: уровень)", "Сохранить", "Отмена", "Неизвестно")
        AppLanguage.ZH -> listOf("我的机器人", "个已保存机器人", "添加", "尚无已保存的机器人。可手动添加或导入截图。", "编辑", "删除", "请检查数据", "添加机器人", "编辑机器人", "名称", "等级", "战力", "稀有度", "技能（每行一项：名称: 等级）", "保存", "取消", "未知")
        AppLanguage.DE -> listOf("Meine Roboter", "gespeicherte(r) Roboter", "Hinzufügen", "Keine Roboter gespeichert. Füge einen manuell hinzu oder importiere einen Screenshot.", "Bearbeiten", "Löschen", "Daten prüfen", "Roboter hinzufügen", "Roboter bearbeiten", "Name", "Stufe", "Stärke", "Seltenheit", "Fähigkeiten (eine pro Zeile: Name: Stufe)", "Speichern", "Abbrechen", "Unbekannt")
        AppLanguage.EN -> listOf("My robots", "robot(s) saved", "Add", "No robots saved. Add one manually or import a screenshot.", "Edit", "Delete", "Data needs checking", "Add robot", "Edit robot", "Name", "Level", "Power", "Rarity", "Skills (one per line: Name: level)", "Save", "Cancel", "Unknown"),
        AppLanguage.IT -> listOf("I miei robot", "robot salvati", "Aggiungi", "Nessun robot salvato. Aggiungine uno manualmente o importa uno screenshot.", "Modifica", "Elimina", "Dati da verificare", "Aggiungi un robot", "Modifica robot", "Nome", "Livello", "Potenza", "Rarità", "Abilità (una per riga: Nome: livello)", "Salva", "Annulla", "Sconosciuto"),
        AppLanguage.JA -> listOf("自分のロボット", "体のロボットを保存済み", "追加", "保存されたロボットはありません。手動で追加するか、スクリーンショットを読み込んでください。", "編集", "削除", "データを確認してください", "ロボットを追加", "ロボットを編集", "名前", "レベル", "戦力", "レア度", "スキル（1行に1つ：名前: レベル）", "保存", "キャンセル", "不明"),
        AppLanguage.KO -> listOf("내 로봇", "개의 로봇 저장됨", "추가", "저장된 로봇이 없습니다. 직접 추가하거나 스크린샷을 가져오세요.", "편집", "삭제", "데이터 확인 필요", "로봇 추가", "로봇 편집", "이름", "레벨", "전투력", "희귀도", "스킬 (한 줄에 하나: 이름: 레벨)", "저장", "취소", "알 수 없음")
    }

    fun openEditor(index: Int) {
        editingIndex = index
        val item = robots.getOrNull(index)
        name = item?.nom.orEmpty()
        level = item?.niveau.orEmpty()
        power = item?.puissance.orEmpty()
        rarity = item?.rarete.orEmpty()
        skills = item?.competences?.joinToString("\n") { "${it.nom}: ${it.niveau}" }.orEmpty()
        showEditor = true
    }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(labels[0], style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("${robots.size} ${labels[1]}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            FilledTonalButton(onClick = { openEditor(-1) }) {
                Icon(Icons.Outlined.Add, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text(labels[2])
            }
        }
        if (robots.isEmpty()) {
            Card(Modifier.fillMaxWidth()) {
                Text(labels[3], Modifier.padding(18.dp))
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 20.dp)) {
                items(robots.indices.toList(), key = { index -> "${robots[index].nom}-$index" }) { index ->
                    val robot = robots[index]
                    Card(Modifier.fillMaxWidth()) {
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
                                Text("• ${skill.nom} — ${skill.niveau}", style = MaterialTheme.typography.bodySmall)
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
                }
            },
            confirmButton = {
                TextButton(enabled = name.isNotBlank(), onClick = {
                    val parsedSkills = skills.lines().mapNotNull { line ->
                        val parts = line.split(":", limit = 2)
                        parts.firstOrNull()?.trim()?.takeIf { it.isNotBlank() }?.let { RobotSkill(nom = it, niveau = parts.getOrNull(1)?.trim().orEmpty().ifBlank { labels[16] }) }
                    }
                    val item = RobotRecord(nom = name.trim(), niveau = level.trim().ifBlank { null }, puissance = power.trim().ifBlank { null }, rarete = rarity.trim().ifBlank { null }, competences = parsedSkills, incertain = false)
                    onRobotsChange(if (editingIndex < 0) robots + item else robots.mapIndexed { i, old -> if (i == editingIndex) item else old })
                    showEditor = false
                }) { Text(labels[14]) }
            },
            dismissButton = { TextButton(onClick = { showEditor = false }) { Text(labels[15]) } }
        )
    }
}

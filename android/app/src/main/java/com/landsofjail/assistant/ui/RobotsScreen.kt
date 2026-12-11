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
                Text("Mes robots", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("${robots.size} robot(s) enregistré(s)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            FilledTonalButton(onClick = { openEditor(-1) }) {
                Icon(Icons.Outlined.Add, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Ajouter")
            }
        }
        if (robots.isEmpty()) {
            Card(Modifier.fillMaxWidth()) {
                Text("Aucun robot enregistré. Ajoute-le manuellement ou importe une capture.", Modifier.padding(18.dp))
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
                                IconButton(onClick = { openEditor(index) }) { Icon(Icons.Outlined.Edit, contentDescription = "Modifier") }
                                IconButton(onClick = { onRobotsChange(robots.filterIndexed { i, _ -> i != index }) }) { Icon(Icons.Outlined.Delete, contentDescription = "Supprimer") }
                            }
                            robot.competences.forEach { skill ->
                                Text("• ${skill.nom} — ${skill.niveau}", style = MaterialTheme.typography.bodySmall)
                            }
                            if (robot.incertain) Text(robot.raisonIncertitude ?: "Données à vérifier", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }

    if (showEditor) {
        AlertDialog(
            onDismissRequest = { showEditor = false },
            title = { Text(if (editingIndex < 0) "Ajouter un robot" else "Modifier le robot") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(name, { name = it }, label = { Text("Nom") }, singleLine = true)
                    OutlinedTextField(level, { level = it }, label = { Text("Niveau") }, singleLine = true)
                    OutlinedTextField(power, { power = it }, label = { Text("Puissance") }, singleLine = true)
                    OutlinedTextField(rarity, { rarity = it }, label = { Text("Rareté") }, singleLine = true)
                    OutlinedTextField(skills, { skills = it }, label = { Text("Compétences (une par ligne : Nom: niveau)") }, minLines = 2)
                }
            },
            confirmButton = {
                TextButton(enabled = name.isNotBlank(), onClick = {
                    val parsedSkills = skills.lines().mapNotNull { line ->
                        val parts = line.split(":", limit = 2)
                        parts.firstOrNull()?.trim()?.takeIf { it.isNotBlank() }?.let { RobotSkill(nom = it, niveau = parts.getOrNull(1)?.trim().orEmpty().ifBlank { "Inconnu" }) }
                    }
                    val item = RobotRecord(nom = name.trim(), niveau = level.trim().ifBlank { null }, puissance = power.trim().ifBlank { null }, rarete = rarity.trim().ifBlank { null }, competences = parsedSkills, incertain = false)
                    onRobotsChange(if (editingIndex < 0) robots + item else robots.mapIndexed { i, old -> if (i == editingIndex) item else old })
                    showEditor = false
                }) { Text("Enregistrer") }
            },
            dismissButton = { TextButton(onClick = { showEditor = false }) { Text("Annuler") } }
        )
    }
}

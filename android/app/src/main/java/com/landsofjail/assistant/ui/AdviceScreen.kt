package com.landsofjail.assistant.ui

import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import com.landsofjail.assistant.capture.CapturedScreenPayload
import com.landsofjail.assistant.capture.ScreenCaptureConsentActivity
import com.landsofjail.assistant.data.GeminiAssistantRepository
import com.landsofjail.assistant.data.LegacyProfileMigration
import com.landsofjail.assistant.data.PlayerProfileBackupArchive
import com.landsofjail.assistant.data.BackupStorageCoordinator
import com.landsofjail.assistant.model.*
import com.landsofjail.assistant.ocr.LandsOfJailOcrParser
import com.landsofjail.assistant.service.GameForegroundMonitorService
import com.landsofjail.assistant.service.UsageStatsDetector
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
import kotlinx.coroutines.CompletableDeferred
import java.io.File
import java.time.Instant
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

internal fun AdviceScreenExtracted(
    currentLang: AppLanguage,
    onChangeLang: (AppLanguage) -> Unit,
    selectedMode: AdviceMode,
    onSelectMode: (AdviceMode) -> Unit,
    playerRole: PlayerRole,
    eventPosition: String,
    onEventPositionChange: (String) -> Unit,
    selectedGorilla: String,
    onGorillaChange: (String) -> Unit,
    gorillaRuns: List<GorillaDamageRecord>,
    onAddGorillaRun: (GorillaDamageRecord) -> Unit,
    onClearGorillaRuns: () -> Unit,
    advice: TacticalAdviceResult?,
    isLoading: Boolean,
    onGenerateAdvice: () -> Unit
) {
    val uriHandler = LocalUriHandler.current
    var gorillaDamageInput by remember { mutableStateOf("") }
    var gorillaShieldInput by remember { mutableStateOf("0") }
    var gorillaBomberInput by remember { mutableStateOf("15") }
    var gorillaShooterInput by remember { mutableStateOf("85") }
    var gorillaHeroesInput by remember { mutableStateOf("") }
    var gorillaRobotInput by remember { mutableStateOf("") }
    var gorillaNotesInput by remember { mutableStateOf("") }
    var gorillaBonusInput by remember { mutableStateOf("") }
    var showClearGorillaConfirm by remember { mutableStateOf(false) }
    val gorillaRatioTotal = (gorillaShieldInput.toIntOrNull() ?: 0) +
        (gorillaBomberInput.toIntOrNull() ?: 0) + (gorillaShooterInput.toIntOrNull() ?: 0)
    val numberFormat = remember { java.text.NumberFormat.getIntegerInstance(java.util.Locale.FRANCE) }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Spacer(Modifier.height(6.dp))
            LanguageSelectorRow(currentLang = currentLang, onChangeLang = onChangeLang)
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(AdviceMode.entries) { mode ->
                    FilterChip(
                        selected = selectedMode == mode,
                        onClick = { onSelectMode(mode) },
                        label = { Text(mode.titleFor(currentLang), maxLines = 1) }
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF161E2E))
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        selectedMode.titleFor(currentLang),
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFFF59E0B)
                    )
                    Text(
                        selectedMode.briefFor(currentLang),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Text("Rôle : ${playerRole.labelFr}", style = MaterialTheme.typography.bodySmall)
            if (selectedMode == AdviceMode.GORILLA_LEGION) {
                Text("Gorille affiché dans le jeu", style = MaterialTheme.typography.labelMedium, color = Color(0xFF94A3B8))
                val gorillaOptions = listOf(
                    "Space Gorilla", "Wise Gorilla", "Cyber Gorilla", "Primal Gorilla",
                    "Armed Gorilla", "Treasure Gorilla", "Gorilla Warlord / High Chieftain"
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = selectedGorilla.isBlank(), onClick = { onGorillaChange("") }, label = { Text("À confirmer") })
                        gorillaOptions.take(3).forEach { gorilla ->
                            FilterChip(selected = selectedGorilla == gorilla, onClick = { onGorillaChange(gorilla) }, label = { Text(gorilla) })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        gorillaOptions.drop(3).forEach { gorilla ->
                            FilterChip(selected = selectedGorilla == gorilla, onClick = { onGorillaChange(gorilla) }, label = { Text(gorilla) })
                        }
                    }
                }
                Text("Choisis le nom exact visible : ne te fie pas uniquement au jour de la semaine.", style = MaterialTheme.typography.bodySmall, color = Color(0xFF94A3B8))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF161E2E))
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Journal des dégâts Gorilla", fontWeight = FontWeight.SemiBold, color = Color(0xFFF59E0B))
                        Text("Enregistre tes essais pour comparer les compositions sur ce même gorille.", style = MaterialTheme.typography.bodySmall)
                        OutlinedTextField(value = gorillaDamageInput, onValueChange = { gorillaDamageInput = it.filter(Char::isDigit) }, label = { Text("Dégâts infligés") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                        Text("Ratio Boucliers / Bombardiers / Tireurs (%)", style = MaterialTheme.typography.labelMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(value = gorillaShieldInput, onValueChange = { gorillaShieldInput = it.filter(Char::isDigit).take(3) }, label = { Text("Boucliers") }, modifier = Modifier.weight(1f), singleLine = true)
                            OutlinedTextField(value = gorillaBomberInput, onValueChange = { gorillaBomberInput = it.filter(Char::isDigit).take(3) }, label = { Text("Bombardiers") }, modifier = Modifier.weight(1f), singleLine = true)
                            OutlinedTextField(value = gorillaShooterInput, onValueChange = { gorillaShooterInput = it.filter(Char::isDigit).take(3) }, label = { Text("Tireurs") }, modifier = Modifier.weight(1f), singleLine = true)
                        }
                        Text("Total : $gorillaRatioTotal %", color = if (gorillaRatioTotal == 100) Color(0xFF34D399) else Color(0xFFFBBF24), style = MaterialTheme.typography.labelSmall)
                        OutlinedTextField(value = gorillaHeroesInput, onValueChange = { gorillaHeroesInput = it }, label = { Text("Héros utilisés") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                        OutlinedTextField(value = gorillaRobotInput, onValueChange = { gorillaRobotInput = it }, label = { Text("Robot utilisé") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                        OutlinedTextField(value = gorillaBonusInput, onValueChange = { gorillaBonusInput = it }, label = { Text("Bonus actif (identique pour comparer)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                        OutlinedTextField(value = gorillaNotesInput, onValueChange = { gorillaNotesInput = it }, label = { Text("Équipement / remarques") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
                        Button(
                            onClick = {
                                val parsedDamage = gorillaDamageInput.toLongOrNull()
                                val shield = gorillaShieldInput.toIntOrNull()
                                val bomber = gorillaBomberInput.toIntOrNull()
                                val shooter = gorillaShooterInput.toIntOrNull()
                                if (selectedGorilla.isNotBlank() && parsedDamage != null && parsedDamage > 0 &&
                                    shield != null && bomber != null && shooter != null &&
                                    listOf(shield, bomber, shooter).all { it in 0..100 } && gorillaRatioTotal == 100
                                ) {
                                    onAddGorillaRun(GorillaDamageRecord(
                                        id = UUID.randomUUID().toString(),
                                        date = java.time.LocalDate.now().toString(),
                                        gorilla = selectedGorilla,
                                        damage = parsedDamage,
                                        shield = shield,
                                        bomber = bomber,
                                        shooter = shooter,
                                        heroes = gorillaHeroesInput.trim(),
                                        robot = gorillaRobotInput.trim(),
                                        notes = gorillaNotesInput.trim(),
                                        bonus = gorillaBonusInput.trim()
                                    ))
                                    gorillaDamageInput = ""
                                    gorillaNotesInput = ""
                                }
                            },
                            enabled = selectedGorilla.isNotBlank() && gorillaDamageInput.toLongOrNull()?.let { it > 0 } == true && gorillaRatioTotal == 100
                        ) { Text("Enregistrer l’essai") }
                        val bestRun = gorillaRuns.filter { it.gorilla == selectedGorilla }.maxByOrNull { it.damage }
                        Text("Meilleur résultat — $selectedGorilla", fontWeight = FontWeight.Medium)
                        if (bestRun == null) {
                            Text("Aucun essai enregistré pour ce gorille.", style = MaterialTheme.typography.bodySmall, color = Color(0xFF94A3B8))
                        } else {
                            Text("${numberFormat.format(bestRun.damage)} dégâts · ${bestRun.shield}/${bestRun.bomber}/${bestRun.shooter} · ${bestRun.date}", color = Color(0xFFFBBF24), style = MaterialTheme.typography.bodySmall)
                        }
                        val comparableRuns = gorillaRuns
                            .filter { it.bonus.isNotBlank() }
                            .groupBy { Triple(it.gorilla, it.bonus.trim().lowercase(), "${it.shield}/${it.bomber}/${it.shooter}") }
                            .filterValues { it.size >= 2 }
                        Text("Comparaison des ratios (même gorille et même bonus)", fontWeight = FontWeight.Medium)
                        Text("Moyenne affichée après au moins deux essais avec le même bonus déclaré et le même ratio.", style = MaterialTheme.typography.bodySmall, color = Color(0xFF94A3B8))
                        if (comparableRuns.isEmpty()) {
                            Text("Ajoute deux essais comparables en renseignant le même bonus pour voir les moyennes.", style = MaterialTheme.typography.bodySmall, color = Color(0xFF94A3B8))
                        } else {
                            comparableRuns.forEach { (key, group) ->
                                val average = group.sumOf { it.damage } / group.size
                                val best = group.maxOf { it.damage }
                                Text("${key.first} · ${group.first().bonus} · Ratio ${key.third}", style = MaterialTheme.typography.bodySmall)
                                Text("Moyenne : ${numberFormat.format(average)} · Meilleur : ${numberFormat.format(best)} · ${group.size} essais", color = Color(0xFFFBBF24), style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        Text("Historique : ${gorillaRuns.size} essai(s)", fontWeight = FontWeight.Medium)
                        gorillaRuns.take(5).forEach { run ->
                            Text("${run.gorilla} · ${numberFormat.format(run.damage)} · ${run.shield}/${run.bomber}/${run.shooter}", style = MaterialTheme.typography.bodySmall)
                        }
                        if (gorillaRuns.isNotEmpty()) {
                            TextButton(onClick = { showClearGorillaConfirm = true }) { Text("Effacer le journal") }
                        }
                        if (showClearGorillaConfirm) {
                            AlertDialog(
                                onDismissRequest = { showClearGorillaConfirm = false },
                                title = { Text("Effacer le journal Gorilla ?") },
                                text = { Text("Tous les essais enregistrés sur cet appareil seront supprimés. Cette action est irréversible.") },
                                confirmButton = {
                                    TextButton(onClick = {
                                        onClearGorillaRuns()
                                        showClearGorillaConfirm = false
                                    }) { Text("Effacer") }
                                },
                                dismissButton = {
                                    TextButton(onClick = { showClearGorillaConfirm = false }) { Text("Annuler") }
                                }
                            )
                        }
                    }
                }
            }
            if (selectedMode != AdviceMode.GORILLA_LEGION) {
                Text("Position dans l'événement", style = MaterialTheme.typography.labelMedium, color = Color(0xFF94A3B8))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = eventPosition == "leader", onClick = { onEventPositionChange("leader") }, label = { Text("Leader") })
                    FilterChip(selected = eventPosition == "joiner", onClick = { onEventPositionChange("joiner") }, label = { Text("Participant") })
                    FilterChip(selected = eventPosition == "solo", onClick = { onEventPositionChange("solo") }, label = { Text("Solo") })
                }
            }
            Spacer(Modifier.height(6.dp))
            Button(onClick = onGenerateAdvice, enabled = !isLoading) {
                Text(
                    if (isLoading) {
                        when (currentLang) {
                            AppLanguage.FR -> "Recherche Internet & photos…"
                            AppLanguage.TR -> "İnternet rehberleri aranıyor…"
                            AppLanguage.RU -> "Поиск гайдов и фото…"
                            AppLanguage.ZH -> "正在搜索攻略与图片…"
                            AppLanguage.DE -> "Suche Guides & Fotos…"
                            AppLanguage.EN -> "Searching Internet & photos…"
                        }
                    } else {
                        when (currentLang) {
                            AppLanguage.FR -> "Obtenir les conseils & photos Internet"
                            AppLanguage.TR -> "İnternet Rehberi ve Fotoğrafları Al"
                            AppLanguage.RU -> "Получить гайды и фото"
                            AppLanguage.ZH -> "获取网络攻略与图片"
                            AppLanguage.DE -> "Internet-Guides & Fotos abrufen"
                            AppLanguage.EN -> "Get Internet Guides & Photos"
                        }
                    }
                )
            }
        }

        advice?.let { res ->
            val adviceDate = res.generatedAt.ifBlank { res.generatedAtIso }
            val photoSources = res.sources.filter { !it.imageUrl.isNullOrBlank() }

            // Galerie horizontale de photos des guides trouvés sur Internet
            if (photoSources.isNotEmpty()) {
                item {
                    Text(
                        when (currentLang) {
                            AppLanguage.FR -> "Photos des guides Internet"
                            AppLanguage.TR -> "İnternet Rehber Fotoğrafları"
                            AppLanguage.RU -> "Фотографии из гайдов"
                            AppLanguage.ZH -> "攻略图片"
                            AppLanguage.DE -> "Fotos aus Guides"
                            AppLanguage.EN -> "Photos from Internet Guides"
                        },
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(photoSources) { src ->
                            Card(
                                modifier = Modifier
                                    .width(230.dp)
                                    .clickable { uriHandler.openUri(src.url) }
                            ) {
                                Column {
                                    AsyncImage(
                                        model = src.imageUrl,
                                        contentDescription = src.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(124.dp)
                                    )
                                    Column(Modifier.padding(10.dp)) {
                                        Text(
                                            src.title,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        src.detectedDate?.let { dt ->
                                            Text(
                                                dt,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color(0xFF94A3B8)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Synthèse (${adviceDate.take(10)})", fontWeight = FontWeight.SemiBold)
                        Text(res.synthese)
                        Text("Composition : ${res.compositionRecommandee}")
                    }
                }
            }

            items(res.recommandations) { rec ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column {
                        if (!rec.imageUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = rec.imageUrl,
                                contentDescription = rec.titre,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(145.dp)
                            )
                        }
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(rec.titre, fontWeight = FontWeight.SemiBold)
                            Text(rec.detail, style = MaterialTheme.typography.bodySmall)
                            if (rec.incertain && !rec.raisonIncertitude.isNullOrBlank()) {
                                Text(
                                    "Incertain : ${rec.raisonIncertitude}",
                                    color = Color(0xFFFBBF24),
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
            }

            if (res.informationsIncertaines.isNotEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF422006)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(14.dp)) {
                            Text("Informations incertaines", fontWeight = FontWeight.SemiBold, color = Color(0xFFFCD34D))
                            res.informationsIncertaines.forEach { info ->
                                Text("• $info", color = Color(0xFFFEF3C7))
                            }
                        }
                    }
                }
            }

            item {
                Text("Sources Internet, Photos & Dates", fontWeight = FontWeight.SemiBold)
            }
            items(res.sources) { src ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { uriHandler.openUri(src.url) }
                ) {
                    Row(
                        Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (!src.imageUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = src.imageUrl,
                                contentDescription = src.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(8.dp))
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                src.title,
                                fontWeight = FontWeight.Medium,
                                color = Color(0xFFFBBF24),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "Date : ${src.detectedDate ?: adviceDate.take(10)}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        }
    }
}

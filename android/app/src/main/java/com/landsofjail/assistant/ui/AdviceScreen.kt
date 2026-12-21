package com.landsofjail.assistant.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.landsofjail.assistant.model.*
import java.util.UUID

internal fun isTrialCagePositionSupported(position: String): Boolean =
    position == "leader" || position == "joiner"

internal fun isAdviceForSelectedMode(adviceMode: String, selectedMode: AdviceMode): Boolean =
    adviceMode == selectedMode.apiId

internal fun showsCagePositionSelector(mode: AdviceMode): Boolean =
    mode == AdviceMode.TRIAL_CAGE

/** Keep the visible event selection aligned with the same fallback sent to the API. */
internal fun displayedTacticalEventPosition(mode: AdviceMode, position: String): String? =
    when (mode) {
        AdviceMode.TRIAL_CAGE ->
            position.takeIf { isTrialCagePositionSupported(it) } ?: "joiner"
        AdviceMode.TURMOIL_SURGE ->
            position.takeIf { it == "garrison" || it == "reinforcement" || it == "turret" }
                ?: "reinforcement"
        else -> null
    }

internal fun parsePositiveMarchCapacity(value: String): Long? =
    value.trim().takeIf { it.isNotEmpty() && it.all { c -> c in '0'..'9' } }
        ?.toLongOrNull()?.takeIf { it > 0L }

internal fun unstructuredTroopRatioWarning(language: AppLanguage): String = when (language) {
    AppLanguage.FR -> "Les pourcentages ou effectifs éventuellement écrits dans le texte ne sont pas validés ; aucun effectif n’est calculé. Vérifie-les en jeu."
    AppLanguage.EN -> "Any percentages or troop counts written in the text are unverified; no counts are calculated. Check them in-game."
    AppLanguage.DE -> "Prozent- oder Truppenangaben im Text sind ungeprüft; es werden keine Truppenzahlen berechnet. Vor der Nutzung im Spiel prüfen."
    AppLanguage.TR -> "Metindeki yüzde veya birlik sayıları doğrulanmamıştır; birlik sayısı hesaplanmaz. Kullanmadan önce oyunda kontrol et."
    AppLanguage.RU -> "Проценты или численность в тексте не проверены; расчет войск не выполняется. Проверьте данные в игре."
    AppLanguage.ZH -> "文本中的百分比或兵力数量未经验证；不会计算部队数量。使用前请在游戏中核实。"
    AppLanguage.IT -> "Percentuali o quantità di truppe nel testo non sono verificate; non viene calcolato alcun numero. Controllale nel gioco."
}

internal fun averageGorillaDamage(damages: Iterable<Long>): java.math.BigInteger? {
    var total = java.math.BigInteger.ZERO
    var count = 0L
    for (damage in damages) {
        require(damage >= 0L) { "Gorilla damage cannot be negative." }
        total = total.add(java.math.BigInteger.valueOf(damage))
        count = Math.addExact(count, 1L)
    }
    return if (count == 0L) null else total.divide(java.math.BigInteger.valueOf(count))
}


internal fun adviceLocalizedText(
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

@Composable
internal fun AdviceScreenExtracted(
    currentLang: AppLanguage,
    onChangeLang: (AppLanguage) -> Unit,
    selectedMode: AdviceMode,
    onSelectMode: (AdviceMode) -> Unit,
    playerRole: PlayerRole,
    eventPosition: String,
    onEventPositionChange: (String) -> Unit,
    marchCapacity: String,
    onMarchCapacityChange: (String) -> Unit,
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
    fun gt(fr: String, en: String, de: String, tr: String, ru: String, zh: String, it: String): String =
        adviceLocalizedText(currentLang, fr, en, de, tr, ru, zh, it)
    fun roleLabel(): String = when (playerRole) {
        PlayerRole.LEADER_RALLIEMENT -> gt("Leader de ralliement", "Rally leader", "Sammelführer", "Seferberlik lideri", "Лидер сбора", "集结队长", "Leader di raduno")
        PlayerRole.ASSAUT_DPS -> gt("Assaut / DPS", "Assault / DPS", "Angriff / DPS", "Taarruz / DPS", "Штурм / урон", "突击 / 输出", "Assalto / DPS")
        PlayerRole.DEFENSEUR_GARNISON -> gt("Défenseur / Garnison", "Defender / Garrison", "Verteidiger / Garnison", "Savunma / Garnizon", "Защита / гарнизон", "防守 / 驻军", "Difensore / Guarnigione")
        PlayerRole.SOUTIEN_CONTROLE -> gt("Soutien / Contrôle", "Support / Control", "Unterstützung / Kontrolle", "Destek / Kontrol", "Поддержка / контроль", "支援 / 控制", "Supporto / Controllo")
        PlayerRole.POLYVALENT_F2P -> gt("Polyvalent / F2P", "Versatile / F2P", "Vielseitig / F2P", "Çok yönlü / F2P", "Универсал / F2P", "多面手 / F2P", "Versatile / F2P")
    }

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
    val numberFormat = remember(currentLang) {
        val locale = when (currentLang) {
            AppLanguage.FR -> java.util.Locale.FRANCE
            AppLanguage.EN -> java.util.Locale.US
            AppLanguage.DE -> java.util.Locale.GERMANY
            AppLanguage.TR -> java.util.Locale.forLanguageTag("tr-TR")
            AppLanguage.RU -> java.util.Locale.forLanguageTag("ru-RU")
            AppLanguage.ZH -> java.util.Locale.SIMPLIFIED_CHINESE
            AppLanguage.IT -> java.util.Locale.ITALY
        }
        java.text.NumberFormat.getIntegerInstance(locale)
    }
    val visibleAdvice = advice?.takeIf { isAdviceForSelectedMode(it.mode, selectedMode) }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Spacer(Modifier.height(6.dp))
            LanguageSelectorRow(currentLang = currentLang, onChangeLang = onChangeLang)
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(AdviceMode.entries) { mode ->
                    val eventIcon = when (mode) {
                        AdviceMode.TRIAL_CAGE -> "🏆"
                        AdviceMode.CRYSTAL_CLASH -> "💎"
                        AdviceMode.SANDSEA_CONQUEST -> "🏜️"
                        AdviceMode.SVS -> "⚔️"
                        AdviceMode.TURMOIL_SURGE -> "🌊"
                        AdviceMode.GORILLA_LEGION -> "🦍"
                        AdviceMode.GOLD_HUNTER -> "🪙"
                    }
                    FilterChip(
                        selected = selectedMode == mode,
                        onClick = { onSelectMode(mode) },
                        label = { Text("${eventIcon} ${mode.titleFor(currentLang)}", maxLines = 1) }
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        selectedMode.titleFor(currentLang),
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        selectedMode.briefFor(currentLang),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(gt("Rôle", "Role", "Rolle", "Rol", "Роль", "定位", "Ruolo") + " : ${roleLabel()}", style = MaterialTheme.typography.bodySmall)
            if (selectedMode == AdviceMode.GORILLA_LEGION) {
                Text(gt("Gorille affiché dans le jeu", "Gorilla shown in the game", "Im Spiel angezeigter Gorilla", "Oyunda görünen goril", "Горилла, показанная в игре", "游戏中显示的大猩猩", "Gorilla mostrato nel gioco"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                val gorillaOptions = listOf(
                    "Space Gorilla", "Wise Gorilla", "Cyber Gorilla", "Primal Gorilla",
                    "Armed Gorilla", "Treasure Gorilla", "Gorilla Warlord / High Chieftain"
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = selectedGorilla.isBlank(), onClick = { onGorillaChange("") }, label = { Text(gt("À confirmer", "To confirm", "Noch zu bestätigen", "Doğrulanacak", "Требуется подтверждение", "待确认", "Da confermare")) })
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
                Text(gt("Choisis le nom exact visible : ne te fie pas uniquement au jour de la semaine.", "Choose the exact name shown; do not rely only on the day of the week.", "Wähle den genau angezeigten Namen; verlasse dich nicht nur auf den Wochentag.", "Görünen tam adı seç; yalnızca haftanın gününe güvenme.", "Выбери точное отображаемое название, а не только день недели.", "请选择游戏中显示的准确名称，不要只根据星期判断。", "Scegli il nome esatto mostrato nel gioco: non basarti solo sul giorno della settimana."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(gt("Journal des dégâts Gorilla", "Gorilla damage log", "Gorilla-Schadensprotokoll", "Goril hasar günlüğü", "Журнал урона горилле", "大猩猩伤害记录", "Registro dei danni al Gorilla"), fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                        Text(gt("Enregistre tes essais pour comparer les compositions sur ce même gorille.", "Record attempts to compare lineups against this same gorilla.", "Speichere Versuche, um Aufstellungen gegen denselben Gorilla zu vergleichen.", "Aynı gorile karşı dizilimleri karşılaştırmak için denemelerini kaydet.", "记录挑战，以比较对同一只大猩猩的阵容效果。", "记录挑战结果，以比较针对同一只大猩猩的阵容。", "Registra i tentativi per confrontare le formazioni contro lo stesso Gorilla."), style = MaterialTheme.typography.bodySmall)
                        OutlinedTextField(value = gorillaDamageInput, onValueChange = { gorillaDamageInput = it.filter(Char::isDigit) }, label = { Text(gt("Dégâts infligés", "Damage dealt", "Verursachter Schaden", "Verilen hasar", "Нанесённый урон", "造成伤害", "Danni inflitti")) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                        Text(gt("Ratio Boucliers / Bombardiers / Tireurs (%)", "Shieldbearers / Bombers / Shooters ratio (%)", "Verhältnis Schildträger / Bomber / Schützen (%)", "Kalkanlı / Bombacı / Nişancı oranı (%)", "Соотношение щитоносцев / бомбардировщиков / стрелков (%)", "盾卫 / 轰炸兵 / 射手比例（%）", "Rapporto Scudieri / Bombardieri / Tiratori (%)"), style = MaterialTheme.typography.labelMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(value = gorillaShieldInput, onValueChange = { gorillaShieldInput = it.filter(Char::isDigit).take(3) }, label = { Text(gt("Boucliers", "Shieldbearers", "Schildträger", "Kalkanlılar", "Щитоносцы", "盾卫", "Scudieri")) }, modifier = Modifier.weight(1f), singleLine = true)
                            OutlinedTextField(value = gorillaBomberInput, onValueChange = { gorillaBomberInput = it.filter(Char::isDigit).take(3) }, label = { Text(gt("Bombardiers", "Bombers", "Bomber", "Bombacılar", "Бомбардировщики", "轰炸兵", "Bombardieri")) }, modifier = Modifier.weight(1f), singleLine = true)
                            OutlinedTextField(value = gorillaShooterInput, onValueChange = { gorillaShooterInput = it.filter(Char::isDigit).take(3) }, label = { Text(gt("Tireurs", "Shooters", "Schützen", "Nişancılar", "Стрелки", "射手", "Tiratori")) }, modifier = Modifier.weight(1f), singleLine = true)
                        }
                        Text(gt("Total", "Total", "Gesamt", "Toplam", "Итого", "合计", "Totale") + " : $gorillaRatioTotal %", color = if (gorillaRatioTotal == 100) Color(0xFF34D399) else Color(0xFFFBBF24), style = MaterialTheme.typography.labelSmall)
                        OutlinedTextField(value = gorillaHeroesInput, onValueChange = { gorillaHeroesInput = it }, label = { Text(gt("Héros utilisés", "Heroes used", "Verwendete Helden", "Kullanılan kahramanlar", "Использованные герои", "使用的英雄", "Eroi utilizzati")) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                        OutlinedTextField(value = gorillaRobotInput, onValueChange = { gorillaRobotInput = it }, label = { Text(gt("Robot utilisé", "Robot used", "Verwendeter Roboter", "Kullanılan robot", "Использованный робот", "使用的机器人", "Robot utilizzato")) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                        OutlinedTextField(value = gorillaBonusInput, onValueChange = { gorillaBonusInput = it }, label = { Text(gt("Bonus actif (identique pour comparer)", "Active bonus (keep identical for comparison)", "Aktiver Bonus (für Vergleiche identisch halten)", "Aktif bonus (karşılaştırma için aynı olmalı)", "Активный бонус (одинаковый для сравнения)", "当前增益（比较时保持一致）", "Bonus attivo (mantienilo uguale per il confronto)")) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                        OutlinedTextField(value = gorillaNotesInput, onValueChange = { gorillaNotesInput = it }, label = { Text(gt("Équipement / remarques", "Equipment / notes", "Ausrüstung / Notizen", "Ekipman / notlar", "Снаряжение / заметки", "装备 / 备注", "Equipaggiamento / note")) }, modifier = Modifier.fillMaxWidth(), minLines = 2)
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
                        ) { Text(gt("Enregistrer l’essai", "Save attempt", "Versuch speichern", "Denemeyi kaydet", "Сохранить попытку", "保存挑战", "Salva tentativo")) }
                        val bestRun = gorillaRuns.filter { it.gorilla == selectedGorilla }.maxByOrNull { it.damage }
                        Text(gt("Meilleur résultat", "Best result", "Bestes Ergebnis", "En iyi sonuç", "Лучший результат", "最佳结果", "Miglior risultato") + " — $selectedGorilla", fontWeight = FontWeight.Medium)
                        if (bestRun == null) {
                            Text(gt("Aucun essai enregistré pour ce gorille.", "No attempts recorded for this gorilla.", "Keine Versuche für diesen Gorilla gespeichert.", "Bu goril için kayıtlı deneme yok.", "Для этой гориллы попыток пока нет.", "尚未记录这只大猩猩的挑战。", "Nessun tentativo registrato per questo Gorilla."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            Text("${numberFormat.format(bestRun.damage)} dégâts · ${bestRun.shield}/${bestRun.bomber}/${bestRun.shooter} · ${bestRun.date}", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall)
                        }
                        val comparableRuns = gorillaRuns
                            .filter { it.bonus.isNotBlank() }
                            .groupBy { Triple(it.gorilla, it.bonus.trim().lowercase(), "${it.shield}/${it.bomber}/${it.shooter}") }
                            .filterValues { it.size >= 2 }
                        Text(gt("Comparaison des ratios (même gorille et même bonus)", "Ratio comparison (same gorilla and bonus)", "Verhältnisvergleich (gleicher Gorilla und Bonus)", "Oran karşılaştırması (aynı goril ve bonus)", "Сравнение соотношений (та же горилла и бонус)", "比例比较（相同大猩猩和增益）", "Confronto dei rapporti (stesso Gorilla e stesso bonus)"), fontWeight = FontWeight.Medium)
                        Text(gt("Moyenne affichée après au moins deux essais avec le même bonus déclaré et le même ratio.", "Average shown after at least two attempts with the same declared bonus and ratio.", "Der Durchschnitt erscheint nach mindestens zwei Versuchen mit demselben angegebenen Bonus und Verhältnis.", "Aynı belirtilen bonus ve oranla en az iki denemeden sonra ortalama gösterilir.", "至少有两次使用相同声明增益和比例的尝试后才显示平均值。", "至少有两次使用相同增益和比例的挑战后才显示平均值。", "La media viene mostrata dopo almeno due tentativi con lo stesso bonus dichiarato e lo stesso rapporto."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (comparableRuns.isEmpty()) {
                            Text(gt("Ajoute deux essais comparables en renseignant le même bonus pour voir les moyennes.", "Add two comparable attempts with the same bonus to see averages.", "Füge zwei vergleichbare Versuche mit demselben Bonus hinzu, um Durchschnitte zu sehen.", "Ortalamaları görmek için aynı bonusla iki karşılaştırılabilir deneme ekle.", "填写相同增益并添加两次可比较的尝试，以查看平均值。", "添加两次使用相同增益的可比较挑战，以查看平均值。", "Aggiungi due tentativi confrontabili indicando lo stesso bonus per visualizzare le medie."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            comparableRuns.forEach { (key, group) ->
                                val average = averageGorillaDamage(group.map { it.damage }) ?: java.math.BigInteger.ZERO
                                val best = group.maxOf { it.damage }
                                Text("${key.first} · ${group.first().bonus} · Ratio ${key.third}", style = MaterialTheme.typography.bodySmall)
                                Text(gt("Moyenne", "Average", "Durchschnitt", "Ortalama", "Среднее", "平均", "Media") + " : ${numberFormat.format(average)} · " + gt("Meilleur", "Best", "Bestes", "En iyi", "Лучший", "最佳", "Migliore") + " : ${numberFormat.format(best)} · ${group.size} " + gt("essais", "attempts", "Versuche", "deneme", "попыток", "次挑战", "tentativi"), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        Text(gt("Historique", "History", "Verlauf", "Geçmiş", "История", "历史", "Cronologia") + " : ${gorillaRuns.size} " + gt("essai(s)", "attempt(s)", "Versuch(e)", "deneme", "попыток", "次挑战", "tentativo/i"), fontWeight = FontWeight.Medium)
                        gorillaRuns.take(5).forEach { run ->
                            Text("${run.gorilla} · ${numberFormat.format(run.damage)} · ${run.shield}/${run.bomber}/${run.shooter}", style = MaterialTheme.typography.bodySmall)
                        }
                        if (gorillaRuns.isNotEmpty()) {
                            TextButton(onClick = { showClearGorillaConfirm = true }) { Text(gt("Effacer le journal", "Clear log", "Protokoll löschen", "Günlüğü temizle", "Очистить журнал", "清空记录", "Cancella registro")) }
                        }
                        if (showClearGorillaConfirm) {
                            AlertDialog(
                                onDismissRequest = { showClearGorillaConfirm = false },
                                title = { Text(gt("Effacer le journal Gorilla ?", "Clear the Gorilla log?", "Gorilla-Protokoll löschen?", "Goril günlüğü temizlensin mi?", "Очистить журнал гориллы?", "清空大猩猩记录？", "Vuoi cancellare il registro del Gorilla?")) },
                                text = { Text(gt("Tous les essais enregistrés sur cet appareil seront supprimés. Cette action est irréversible.", "All attempts saved on this device will be deleted. This cannot be undone.", "Alle auf diesem Gerät gespeicherten Versuche werden gelöscht. Dies kann nicht rückgängig gemacht werden.", "Bu cihazda kayıtlı tüm denemeler silinecek. Bu işlem geri alınamaz.", "Все попытки, сохранённые на устройстве, будут удалены. Это действие необратимо.", "此设备上保存的所有挑战记录都将删除，且无法撤销。", "Tutti i tentativi salvati su questo dispositivo verranno eliminati. Questa azione è irreversibile.")) },
                                confirmButton = {
                                    TextButton(onClick = {
                                        onClearGorillaRuns()
                                        showClearGorillaConfirm = false
                                    }) { Text(gt("Effacer", "Delete", "Löschen", "Sil", "Удалить", "删除", "Cancella")) }
                                },
                                dismissButton = {
                                    TextButton(onClick = { showClearGorillaConfirm = false }) { Text(gt("Annuler", "Cancel", "Abbrechen", "İptal", "Отмена", "取消", "Annulla")) }
                                }
                            )
                        }
                    }
                }
            }
            val displayedEventPosition = displayedTacticalEventPosition(selectedMode, eventPosition)
            if (selectedMode == AdviceMode.TURMOIL_SURGE) {
                Text(gt("Mission dans le Tumulte", "Turmoil assignment", "Aufgabe im Tumult", "Kargaşa görevi", "Задача в Смута", "动乱任务", "Missione nel Tumulto"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        FilterChip(
                            selected = displayedEventPosition == "garrison",
                            onClick = { onEventPositionChange("garrison") },
                            label = { Text(gt("Ma garnison", "My garrison", "Eigene Garnison", "Kendi garnizonum", "Мой гарнизон", "我的驻军", "La mia guarnigione")) }
                        )
                    }
                    item {
                        FilterChip(
                            selected = displayedEventPosition == "reinforcement",
                            onClick = { onEventPositionChange("reinforcement") },
                            label = { Text(gt("Renfort allié", "Ally reinforcement", "Verbündeten verstärken", "Müttefik takviyesi", "Подкрепление союзнику", "支援盟友", "Rinforzo alleato")) }
                        )
                    }
                    item {
                        FilterChip(
                            selected = displayedEventPosition == "turret",
                            onClick = { onEventPositionChange("turret") },
                            label = { Text(gt("Tourelles", "Turrets", "Türme", "Kuleler", "Турели", "炮塔防守", "Torrette")) }
                        )
                    }
                }
                Text(
                    gt(
                        "Le Coach séparera garnison, renfort et défense des tourelles. Il ne forcera pas un ratio non confirmé.",
                        "The Coach separates garrison, reinforcements and turret defense. It will not force an unverified ratio.",
                        "Der Coach trennt Garnison, Verstärkung und Turmverteidigung. Kein unbestätigtes Verhältnis wird erzwungen.",
                        "Koç garnizon, takviye ve kule savunmasını ayırır. Doğrulanmamış bir oranı zorla önermez.",
                        "Тренер разделяет гарнизон, подкрепление и защиту турелей. Неподтверждённое соотношение не будет навязываться.",
                        "教练会分别处理驻军、增援和炮塔防守，不会强行给出未经验证的兵种比例。"
                    , "Il Coach distinguerà guarnigione, rinforzi e difesa delle torrette. Non imporrà rapporti non verificati."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else if (showsCagePositionSelector(selectedMode)) {
                Text(gt("Position dans l’événement", "Event position", "Ereignisposition", "Etkinlik konumu", "Позиция в событии", "活动位置", "Ruolo nell'evento"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = displayedEventPosition == "leader", onClick = { onEventPositionChange("leader") }, label = { Text(gt("Leader", "Leader", "Anführer", "Lider", "Лидер", "队长", "Capo")) })
                    FilterChip(selected = displayedEventPosition == "joiner", onClick = { onEventPositionChange("joiner") }, label = { Text(gt("Participant", "Participant", "Teilnehmer", "Katılımcı", "Участник", "参与者", "Partecipante")) })
                }
            }
            if (selectedMode == AdviceMode.TRIAL_CAGE || selectedMode == AdviceMode.TURMOIL_SURGE) {
                OutlinedTextField(
                    value = marchCapacity,
                    onValueChange = onMarchCapacityChange,
                    label = { Text(gt("Capacité de marche (troupes)", "March capacity (troops)", "Marschkapazität (Truppen)", "Yürüyüş kapasitesi (birlik)", "Вместимость марша (войска)", "行军容量（部队）", "Capacità della marcia (truppe)")) },
                    supportingText = { Text(gt("Indique le nombre maximal de troupes que tu peux envoyer.", "Enter the maximum number of troops you can send.", "Gib die maximale Anzahl sendbarer Truppen ein.", "Gönderebileceğin en yüksek birlik sayısını gir.", "Укажи максимальное число войск для отправки.", "输入可派遣部队的最大数量。", "Indica il numero massimo di truppe che puoi inviare.")) },
                    isError = marchCapacity.isNotBlank() && parsePositiveMarchCapacity(marchCapacity) == null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
            }
            Spacer(Modifier.height(6.dp))
            Button(
                onClick = onGenerateAdvice,
                enabled = !isLoading && (selectedMode != AdviceMode.TRIAL_CAGE ||
                    displayedEventPosition != null)
            ) {
                Text(
                    if (isLoading) {
                        when (currentLang) {
                            AppLanguage.FR -> "Recherche Internet & photos…"
                            AppLanguage.TR -> "İnternet rehberleri aranıyor…"
                            AppLanguage.RU -> "Поиск гайдов и фото…"
                            AppLanguage.ZH -> "正在搜索攻略与图片…"
                            AppLanguage.DE -> "Suche Guides & Fotos…"
                            AppLanguage.IT -> "Ricerca di guide e immagini online…"
                            AppLanguage.EN -> "Searching Internet & photos…"
                        }
                    } else {
                        when (currentLang) {
                            AppLanguage.FR -> "Obtenir les conseils & photos Internet"
                            AppLanguage.TR -> "İnternet Rehberi ve Fotoğrafları Al"
                            AppLanguage.RU -> "Получить гайды и фото"
                            AppLanguage.ZH -> "获取网络攻略与图片"
                            AppLanguage.DE -> "Internet-Guides & Fotos abrufen"
                            AppLanguage.IT -> "Ottieni guide e immagini online"
                            AppLanguage.EN -> "Get Internet Guides & Photos"
                        }
                    }
                )
            }
        }

        if (advice != null && visibleAdvice == null) {
            item {
                Text(
                    gt(
                        "Le mode a changé : ce conseil appartient à un autre événement. Relance le Coach pour obtenir une composition adaptée.",
                        "The mode changed: this advice belongs to another event. Run the Coach again for an event-specific lineup.",
                        "Der Modus wurde geändert: Dieser Rat gehört zu einem anderen Ereignis. Starte den Coach erneut für eine passende Aufstellung.",
                        "Mod değişti: Bu öneri başka bir etkinliğe ait. Etkinliğe uygun dizilim için Koçu yeniden çalıştır.",
                        "Режим изменён: этот совет относится к другому событию. Запусти тренера снова для подходящего состава.",
                        "活动模式已更改：此建议属于其他活动。请重新运行教练以获取适用阵容。",
                        "La modalità è cambiata: questo consiglio riguarda un altro evento. Riavvia il Coach per una formazione adatta."
                    ),
                    color = Color(0xFFFBBF24),
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
        visibleAdvice?.let { res ->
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
                            AppLanguage.IT -> "Immagini dalle guide online"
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
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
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
                        Text(gt("Synthèse", "Summary", "Zusammenfassung", "Özet", "Сводка", "摘要", "Riepilogo") + " (${adviceDate.take(10)})", fontWeight = FontWeight.SemiBold)
                        Text(res.synthese)
                        Text(gt("Composition", "Lineup", "Aufstellung", "Dizilim", "Состав", "阵容", "Composizione") + " : ${res.compositionRecommandee}")
                        if (res.ratioTroupesStructure == null) {
                            res.ratioTroupes?.takeIf { it.isNotBlank() }?.let { ratio ->
                                Text("${gt("Ratio textuel non vérifié", "Unverified text ratio", "Ungeprüftes Textverhältnis", "Doğrulanmamış metin oranı", "Непроверенное текстовое соотношение", "未验证的文本比例", "Rapporto testuale non verificato")} : $ratio")
                            }
                            Text(
                                unstructuredTroopRatioWarning(currentLang),
                                color = Color(0xFFFBBF24),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }

            res.ratioTroupesStructure?.let { candidate ->
                val validatedRatio = runCatching {
                    RallyTroopRatio(candidate.shieldPercent, candidate.bomberPercent, candidate.shooterPercent)
                }.getOrNull()
                val capacity = parsePositiveMarchCapacity(marchCapacity)
                val allocation = if (validatedRatio != null) {
                    capacity?.let { total -> calculateRallyTroopAllocation(total, validatedRatio) }
                } else null
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text(gt("Effectifs calculés", "Calculated troop counts", "Berechnete Truppen", "Hesaplanan birlik sayıları", "Рассчитанное число войск", "计算部队数量", "Quantità di truppe calcolate"), fontWeight = FontWeight.SemiBold)
                            if (validatedRatio == null) {
                                Text(
                                    gt(
                                        "Ratio reçu invalide : les pourcentages et les effectifs sont masqués. Le Coach doit fournir trois valeurs entre 0 et 100 dont le total est exactement 100 %.",
                                        "Invalid ratio received: percentages and troop counts are hidden. The Coach must provide three values from 0 to 100 that total exactly 100%.",
                                        "Ungültiges Verhältnis: Prozentsätze und Truppenzahlen werden ausgeblendet. Der Coach muss drei Werte von 0 bis 100 liefern, deren Summe genau 100 % beträgt.",
                                        "Geçersiz oran: yüzdeler ve birlik sayıları gizlendi. Koç, toplamı tam olarak %100 olan 0–100 aralığında üç değer sağlamalıdır.",
                                        "Получено неверное соотношение: проценты и численность скрыты. Тренер должен предоставить три значения от 0 до 100 с точной суммой 100%.",
                                        "收到的比例无效：已隐藏百分比和兵力数量。教练必须提供三个 0 至 100 的数值，且总和必须恰好为 100%。",
                                        "Rapporto non valido: percentuali e quantità sono nascoste. Il Coach deve fornire tre valori da 0 a 100 per un totale esatto del 100%."
                                    ),
                                    color = Color(0xFFFBBF24),
                                    style = MaterialTheme.typography.bodySmall
                                )
                            } else {
                                Text("${gt("Boucliers", "Shieldbearers", "Schildträger", "Kalkanlılar", "Щитоносцы", "盾卫", "Scudieri")} ${validatedRatio.shieldPercent}% · ${gt("Bombardiers", "Bombers", "Bomber", "Bombacılar", "Бомбардировщики", "轰炸兵", "Bombardieri")} ${validatedRatio.bomberPercent}% · ${gt("Tireurs", "Shooters", "Schützen", "Nişancılar", "Стрелки", "射手", "Tiratori")} ${validatedRatio.shooterPercent}%")
                                if (allocation != null) {
                                    Text("${gt("Boucliers", "Shieldbearers", "Schildträger", "Kalkanlılar", "Щитоносцы", "盾兵", "Scudieri")} : ${allocation.shield}")
                                    Text("${gt("Bombardiers", "Bombers", "Bomber", "Bombardıman", "Бомбардировщики", "轰炸兵", "Bombardieri")} : ${allocation.bomber}")
                                    Text("${gt("Tireurs", "Shooters", "Schützen", "Nişancılar", "Стрелки", "射手", "Tiratori")} : ${allocation.shooter}")
                                    Text("${gt("Total", "Total", "Gesamt", "Toplam", "Всего", "总计", "Totale")} : ${allocation.total()} / $capacity")
                                } else {
                                    Text(gt("Saisis une capacité de marche valide pour calculer les effectifs.", "Enter a valid march capacity to calculate troop counts.", "Gib eine gültige Marschkapazität ein, um die Truppen zu berechnen.", "Birlik sayılarını hesaplamak için geçerli bir yürüyüş kapasitesi gir.", "Укажи допустимую вместимость марша для расчёта войск.", "输入有效行军容量以计算部队数量。", "Inserisci una capacità di marcia valida per calcolare le quantità di truppe."), style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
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
                                    gt("Incertain", "Uncertain", "Unsicher", "Belirsiz", "Не подтверждено", "不确定", "Incerto") + " : ${rec.raisonIncertitude}",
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
                            Text(gt("Informations incertaines", "Uncertain information", "Unsichere Informationen", "Belirsiz bilgiler", "Неподтверждённая информация", "不确定的信息", "Informazioni incerte"), fontWeight = FontWeight.SemiBold, color = Color(0xFFFCD34D))
                            res.informationsIncertaines.forEach { info ->
                                Text("• $info", color = Color(0xFFFEF3C7))
                            }
                        }
                    }
                }
            }

            item {
                Text(gt("Sources Internet, Photos & Dates", "Internet sources, photos & dates", "Internetquellen, Fotos & Daten", "İnternet kaynakları, fotoğraflar ve tarihler", "Интернет-источники, фото и даты", "网络来源、图片和日期", "Fonti Internet, foto e date"), fontWeight = FontWeight.SemiBold)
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
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                gt("Date", "Date", "Datum", "Tarih", "Дата", "日期", "Data") + " : ${src.detectedDate ?: adviceDate.take(10)}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        }
    }
}

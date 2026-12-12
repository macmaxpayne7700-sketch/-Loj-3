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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.landsofjail.assistant.model.*
import java.util.UUID

private fun gorillaUiText(language: AppLanguage, fr: String, en: String, de: String, tr: String, ru: String, zh: String, it: String, ja: String, ko: String): String =
    when (language) {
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

private fun playerRoleLabel(role: PlayerRole, language: AppLanguage): String = when (role) {
    PlayerRole.LEADER_RALLIEMENT -> gorillaUiText(language, "Leader de ralliement", "Rally leader", "Marschführer", "Ralli lideri", "集结队长", "集结队长", "Leader di raduno", "集結リーダー", "집결 리더")
    PlayerRole.ASSAULT_DPS -> gorillaUiText(language, "Assaut / DPS", "Assault / DPS", "Angriff / DPS", "Taarruz / DPS", "突击 / 输出", "突击 / 输出", "Assalto / DPS", "突撃 / DPS", "돌격 / DPS")
    PlayerRole.DEFENSEUR_GARNISON -> gorillaUiText(language, "Défenseur / Garnison", "Defender / Garrison", "Verteidiger / Garnison", "Savunma / Garnizon", "防守 / 驻防", "防守 / 驻防", "Difesa / Guarnigione", "防衛 / 駐屯", "방어 / 주둔")
    PlayerRole.SOUTIEN_CONTROLE -> gorillaUiText(language, "Soutien / Contrôle", "Support / Control", "Unterstützung / Kontrolle", "Destek / Kontrol", "支援 / 控制", "支援 / 控制", "Supporto / Controllo", "支援 / 制御", "지원 / 제어")
    PlayerRole.POLYVALENT_F2P -> gorillaUiText(language, "Polyvalent / F2P", "Versatile / F2P", "Vielseitig / F2P", "Çok yönlü / F2P", "全能 / 免费玩家", "全能 / 免费玩家", "Versatile / F2P", "万能 / 無課金", "다재다능 / 무과금")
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
            Text(gorillaUiText(currentLang, "Rôle : ${playerRoleLabel(playerRole, currentLang)}", "Role: ${playerRoleLabel(playerRole, currentLang)}", "Rolle: ${playerRoleLabel(playerRole, currentLang)}", "Rol: ${playerRoleLabel(playerRole, currentLang)}", "角色：${playerRoleLabel(playerRole, currentLang)}", "角色：${playerRoleLabel(playerRole, currentLang)}", "Ruolo: ${playerRoleLabel(playerRole, currentLang)}", "役割：${playerRoleLabel(playerRole, currentLang)}", "역할: ${playerRoleLabel(playerRole, currentLang)}"), style = MaterialTheme.typography.bodySmall)
            if (selectedMode == AdviceMode.GORILLA_LEGION) {
                Text(gorillaUiText(currentLang, "Gorille affiché dans le jeu", "Gorilla shown in the game", "Im Spiel angezeigter Gorilla", "Oyunda gösterilen goril", "游戏中显示的大猩猩", "游戏中显示的大猩猩", "Gorilla mostrato nel gioco", "ゲーム内に表示されるゴリラ", "게임에 표시된 고릴라"), style = MaterialTheme.typography.labelMedium, color = Color(0xFF94A3B8))
                val gorillaOptions = listOf(
                    "Space Gorilla", "Wise Gorilla", "Cyber Gorilla", "Primal Gorilla",
                    "Armed Gorilla", "Treasure Gorilla", "Gorilla Warlord / High Chieftain"
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = selectedGorilla.isBlank(), onClick = { onGorillaChange("") }, label = { Text(gorillaUiText(currentLang, "À confirmer", "To confirm", "Noch zu bestätigen", "Onaylanacak", "待确认", "待确认", "Da confermare", "要確認", "확인 필요")) })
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
                Text(gorillaUiText(currentLang, "Choisis le nom exact visible : ne te fie pas uniquement au jour de la semaine.", "Choose the exact name shown; do not rely only on the day of the week.", "Wähle den genau angezeigten Namen; verlasse dich nicht nur auf den Wochentag.", "Görünen tam adı seç; yalnızca haftanın gününe güvenme.", "请选择游戏中显示的准确名称，不要只根据星期判断。", "请选择游戏中显示的准确名称，不要只根据星期判断。", "Scegli il nome esatto visualizzato: non basarti solo sul giorno della settimana.", "曜日だけで判断せず、ゲームに表示された正確な名前を選んでください。", "요일만으로 판단하지 말고 게임에 표시된 정확한 이름을 선택하세요."), style = MaterialTheme.typography.bodySmall, color = Color(0xFF94A3B8))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF161E2E))
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(gorillaUiText(currentLang, "Journal des dégâts Gorilla", "Gorilla damage log", "Gorilla-Schadensprotokoll", "Goril hasar günlüğü", "大猩猩伤害记录", "大猩猩伤害记录", "Registro danni Gorilla", "ゴリラダメージ記録", "고릴라 피해 기록"), fontWeight = FontWeight.SemiBold, color = Color(0xFFF59E0B))
                        Text(gorillaUiText(currentLang, "Enregistre tes essais pour comparer les compositions sur ce même gorille.", "Record your attempts to compare setups against the same Gorilla.", "Speichere deine Versuche, um Aufstellungen gegen denselben Gorilla zu vergleichen.", "Aynı gorile karşı dizilimleri karşılaştırmak için denemelerini kaydet.", "记录每次尝试，以比较对战同一只大猩猩时的阵容。", "记录每次尝试，以比较对战同一只大猩猩时的阵容。", "Registra i tentativi per confrontare le formazioni contro lo stesso Gorilla.", "同じゴリラに対する編成を比較できるよう、挑戦結果を記録します。", "같은 고릴라를 상대로 편성을 비교할 수 있도록 도전 기록을 저장하세요."), style = MaterialTheme.typography.bodySmall)
                        OutlinedTextField(value = gorillaDamageInput, onValueChange = { gorillaDamageInput = it.filter(Char::isDigit) }, label = { Text(gorillaUiText(currentLang, "Dégâts infligés", "Damage dealt", "Verursachter Schaden", "Verilen hasar", "造成伤害", "造成伤害", "Danni inflitti", "与えたダメージ", "가한 피해")) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                        Text(gorillaUiText(currentLang, "Ratio Boucliers / Bombardiers / Tireurs (%)", "Shield / Bomber / Shooter ratio (%)", "Verhältnis Schild / Bomber / Schütze (%)", "Kalkan / Bombardıman / Nişancı oranı (%)", "护卫 / 轰炸 / 射手比例（%）", "护卫 / 轰炸 / 射手比例（%）", "Rapporto Scudi / Bombardieri / Tiratori (%)", "シールド / ボマー / シューター比率（%）", "방패 / 폭격 / 사수 비율(%)"), style = MaterialTheme.typography.labelMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(value = gorillaShieldInput, onValueChange = { gorillaShieldInput = it.filter(Char::isDigit).take(3) }, label = { Text(gorillaUiText(currentLang, "Boucliers", "Shields", "Schilde", "Kalkanlar", "护卫", "护卫", "Scudi", "シールド", "방패")) }, modifier = Modifier.weight(1f), singleLine = true)
                            OutlinedTextField(value = gorillaBomberInput, onValueChange = { gorillaBomberInput = it.filter(Char::isDigit).take(3) }, label = { Text(gorillaUiText(currentLang, "Bombardiers", "Bombers", "Bomber", "Bombardıman birlikleri", "轰炸兵", "轰炸兵", "Bombardieri", "ボマー", "폭격병")) }, modifier = Modifier.weight(1f), singleLine = true)
                            OutlinedTextField(value = gorillaShooterInput, onValueChange = { gorillaShooterInput = it.filter(Char::isDigit).take(3) }, label = { Text(gorillaUiText(currentLang, "Tireurs", "Shooters", "Schützen", "Nişancılar", "射手", "射手", "Tiratori", "シューター", "사수")) }, modifier = Modifier.weight(1f), singleLine = true)
                        }
                        Text(gorillaUiText(currentLang, "Total : $gorillaRatioTotal %", "Total: $gorillaRatioTotal %", "Gesamt: $gorillaRatioTotal %", "Toplam: $gorillaRatioTotal %", "总计：$gorillaRatioTotal%", "总计：$gorillaRatioTotal%", "Totale: $gorillaRatioTotal %", "合計：$gorillaRatioTotal％", "합계: $gorillaRatioTotal%"), color = if (gorillaRatioTotal == 100) Color(0xFF34D399) else Color(0xFFFBBF24), style = MaterialTheme.typography.labelSmall)
                        OutlinedTextField(value = gorillaHeroesInput, onValueChange = { gorillaHeroesInput = it }, label = { Text(gorillaUiText(currentLang, "Héros utilisés", "Heroes used", "Verwendete Helden", "Kullanılan kahramanlar", "使用的英雄", "使用的英雄", "Eroi utilizzati", "使用したヒーロー", "사용한 영웅")) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                        OutlinedTextField(value = gorillaRobotInput, onValueChange = { gorillaRobotInput = it }, label = { Text(gorillaUiText(currentLang, "Robot utilisé", "Robot used", "Verwendeter Roboter", "Kullanılan robot", "使用的机器人", "使用的机器人", "Robot utilizzato", "使用したロボット", "사용한 로봇")) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                        OutlinedTextField(value = gorillaBonusInput, onValueChange = { gorillaBonusInput = it }, label = { Text(gorillaUiText(currentLang, "Bonus actif (identique pour comparer)", "Active bonus (keep identical for comparison)", "Aktiver Bonus (für den Vergleich identisch halten)", "Aktif bonus (karşılaştırma için aynı olmalı)", "当前加成（比较时保持一致）", "当前加成（比较时保持一致）", "Bonus attivo (uguale per il confronto)", "有効なボーナス（比較時は同じもの）", "활성 보너스(비교 시 동일하게 유지)")) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                        OutlinedTextField(value = gorillaNotesInput, onValueChange = { gorillaNotesInput = it }, label = { Text(gorillaUiText(currentLang, "Équipement / remarques", "Equipment / notes", "Ausrüstung / Notizen", "Ekipman / notlar", "装备 / 备注", "装备 / 备注", "Equipaggiamento / note", "装備 / メモ", "장비 / 메모")) }, modifier = Modifier.fillMaxWidth(), minLines = 2)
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
                        ) { Text(gorillaUiText(currentLang, "Enregistrer l’essai", "Save attempt", "Versuch speichern", "Denemeyi kaydet", "保存尝试", "保存尝试", "Salva tentativo", "挑戦を保存", "도전 기록 저장")) }
                        val bestRun = gorillaRuns.filter { it.gorilla == selectedGorilla }.maxByOrNull { it.damage }
                        Text(gorillaUiText(currentLang, "Meilleur résultat — $selectedGorilla", "Best result — $selectedGorilla", "Bestes Ergebnis — $selectedGorilla", "En iyi sonuç — $selectedGorilla", "最佳成绩 — $selectedGorilla", "最佳成绩 — $selectedGorilla", "Miglior risultato — $selectedGorilla", "最高記録 — $selectedGorilla", "최고 기록 — $selectedGorilla"), fontWeight = FontWeight.Medium)
                        if (bestRun == null) {
                            Text(gorillaUiText(currentLang, "Aucun essai enregistré pour ce gorille.", "No attempts recorded for this Gorilla.", "Für diesen Gorilla wurden keine Versuche gespeichert.", "Bu goril için kayıtlı deneme yok.", "尚未记录这只大猩猩的挑战。", "尚未记录这只大猩猩的挑战。", "Nessun tentativo registrato per questo Gorilla.", "このゴリラの記録はありません。", "이 고릴라의 기록된 도전이 없습니다."), style = MaterialTheme.typography.bodySmall, color = Color(0xFF94A3B8))
                        } else {
                            Text(gorillaUiText(currentLang, "${numberFormat.format(bestRun.damage)} dégâts · ${bestRun.shield}/${bestRun.bomber}/${bestRun.shooter} · ${bestRun.date}", "${numberFormat.format(bestRun.damage)} damage · ${bestRun.shield}/${bestRun.bomber}/${bestRun.shooter} · ${bestRun.date}", "${numberFormat.format(bestRun.damage)} Schaden · ${bestRun.shield}/${bestRun.bomber}/${bestRun.shooter} · ${bestRun.date}", "${numberFormat.format(bestRun.damage)} hasar · ${bestRun.shield}/${bestRun.bomber}/${bestRun.shooter} · ${bestRun.date}", "${numberFormat.format(bestRun.damage)} 伤害 · ${bestRun.shield}/${bestRun.bomber}/${bestRun.shooter} · ${bestRun.date}", "${numberFormat.format(bestRun.damage)} 伤害 · ${bestRun.shield}/${bestRun.bomber}/${bestRun.shooter} · ${bestRun.date}", "${numberFormat.format(bestRun.damage)} danni · ${bestRun.shield}/${bestRun.bomber}/${bestRun.shooter} · ${bestRun.date}", "${numberFormat.format(bestRun.damage)} ダメージ · ${bestRun.shield}/${bestRun.bomber}/${bestRun.shooter} · ${bestRun.date}", "${numberFormat.format(bestRun.damage)} 피해 · ${bestRun.shield}/${bestRun.bomber}/${bestRun.shooter} · ${bestRun.date}"), color = Color(0xFFFBBF24), style = MaterialTheme.typography.bodySmall)
                        }
                        val comparableRuns = gorillaRuns
                            .filter { it.bonus.isNotBlank() }
                            .groupBy { Triple(it.gorilla, it.bonus.trim().lowercase(), "${it.shield}/${it.bomber}/${it.shooter}") }
                            .filterValues { it.size >= 2 }
                        Text(gorillaUiText(currentLang, "Comparaison des ratios (même gorille et même bonus)", "Ratio comparison (same Gorilla and same bonus)", "Verhältnisvergleich (gleicher Gorilla und gleicher Bonus)", "Oran karşılaştırması (aynı goril ve aynı bonus)", "比例比较（同一只大猩猩、相同加成）", "比例比较（同一只大猩猩、相同加成）", "Confronto dei rapporti (stesso Gorilla e stesso bonus)", "比率比較（同じゴリラ・同じボーナス）", "비율 비교(같은 고릴라 및 같은 보너스)"), fontWeight = FontWeight.Medium)
                        Text(gorillaUiText(currentLang, "Moyenne affichée après au moins deux essais avec le même bonus déclaré et le même ratio.", "Average shown after at least two attempts with the same declared bonus and ratio.", "Der Durchschnitt wird nach mindestens zwei Versuchen mit demselben angegebenen Bonus und Verhältnis angezeigt.", "Aynı belirtilen bonus ve oranla en az iki denemeden sonra ortalama gösterilir.", "至少使用相同加成和比例进行两次尝试后，才会显示平均值。", "至少使用相同加成和比例进行两次尝试后，才会显示平均值。", "La media viene mostrata dopo almeno due tentativi con lo stesso bonus dichiarato e lo stesso rapporto.", "同じボーナスと比率で2回以上挑戦すると平均値が表示されます。", "동일한 보너스와 비율로 최소 두 번 도전한 후 평균이 표시됩니다."), style = MaterialTheme.typography.bodySmall, color = Color(0xFF94A3B8))
                        if (comparableRuns.isEmpty()) {
                            Text(gorillaUiText(currentLang, "Ajoute deux essais comparables en renseignant le même bonus pour voir les moyennes.", "Add two comparable attempts with the same bonus to see averages.", "Füge zwei vergleichbare Versuche mit demselben Bonus hinzu, um Durchschnittswerte zu sehen.", "Ortalamaları görmek için aynı bonusla iki karşılaştırılabilir deneme ekle.", "添加两次使用相同加成的可比较尝试，即可查看平均值。", "添加两次使用相同加成的可比较尝试，即可查看平均值。", "Aggiungi due tentativi confrontabili con lo stesso bonus per visualizzare le medie.", "平均を表示するには、同じボーナスで比較可能な挑戦を2回追加してください。", "평균을 보려면 동일한 보너스로 비교 가능한 도전을 두 번 추가하세요."), style = MaterialTheme.typography.bodySmall, color = Color(0xFF94A3B8))
                        } else {
                            comparableRuns.forEach { (key, group) ->
                                val average = group.sumOf { it.damage } / group.size
                                val best = group.maxOf { it.damage }
                                Text(gorillaUiText(currentLang, "${key.first} · ${group.first().bonus} · Ratio ${key.third}", "${key.first} · ${group.first().bonus} · Ratio ${key.third}", "${key.first} · ${group.first().bonus} · Verhältnis ${key.third}", "${key.first} · ${group.first().bonus} · Oran ${key.third}", "${key.first} · ${group.first().bonus} · 比例 ${key.third}", "${key.first} · ${group.first().bonus} · 比例 ${key.third}", "${key.first} · ${group.first().bonus} · Rapporto ${key.third}", "${key.first} · ${group.first().bonus} · 比率 ${key.third}", "${key.first} · ${group.first().bonus} · 비율 ${key.third}"), style = MaterialTheme.typography.bodySmall)
                                Text(gorillaUiText(currentLang, "Moyenne : ${numberFormat.format(average)} · Meilleur : ${numberFormat.format(best)} · ${group.size} essais", "Average: ${numberFormat.format(average)} · Best: ${numberFormat.format(best)} · ${group.size} attempts", "Durchschnitt: ${numberFormat.format(average)} · Bestwert: ${numberFormat.format(best)} · ${group.size} Versuche", "Ortalama: ${numberFormat.format(average)} · En iyi: ${numberFormat.format(best)} · ${group.size} deneme", "平均：${numberFormat.format(average)} · 最佳：${numberFormat.format(best)} · ${group.size} 次尝试", "平均：${numberFormat.format(average)} · 最佳：${numberFormat.format(best)} · ${group.size} 次尝试", "Media: ${numberFormat.format(average)} · Migliore: ${numberFormat.format(best)} · ${group.size} tentativi", "平均：${numberFormat.format(average)} · 最高：${numberFormat.format(best)} · ${group.size} 回", "평균: ${numberFormat.format(average)} · 최고: ${numberFormat.format(best)} · ${group.size}회"), color = Color(0xFFFBBF24), style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        Text(gorillaUiText(currentLang, "Historique : ${gorillaRuns.size} essai(s)", "History: ${gorillaRuns.size} attempt(s)", "Verlauf: ${gorillaRuns.size} Versuch(e)", "Geçmiş: ${gorillaRuns.size} deneme", "历史记录：${gorillaRuns.size} 次尝试", "历史记录：${gorillaRuns.size} 次尝试", "Cronologia: ${gorillaRuns.size} tentativi", "履歴：${gorillaRuns.size} 回", "기록: ${gorillaRuns.size}회"), fontWeight = FontWeight.Medium)
                        gorillaRuns.take(5).forEach { run ->
                            Text("${run.gorilla} · ${numberFormat.format(run.damage)} · ${run.shield}/${run.bomber}/${run.shooter}", style = MaterialTheme.typography.bodySmall)
                        }
                        if (gorillaRuns.isNotEmpty()) {
                            TextButton(onClick = { showClearGorillaConfirm = true }) { Text(gorillaUiText(currentLang, "Effacer le journal", "Clear log", "Protokoll löschen", "Günlüğü temizle", "清空记录", "清空记录", "Cancella registro", "記録を消去", "기록 삭제")) }
                        }
                        if (showClearGorillaConfirm) {
                            AlertDialog(
                                onDismissRequest = { showClearGorillaConfirm = false },
                                title = { Text(gorillaUiText(currentLang, "Effacer le journal Gorilla ?", "Clear Gorilla log?", "Gorilla-Protokoll löschen?", "Goril günlüğü temizlensin mi?", "清空大猩猩记录？", "清空大猩猩记录？", "Cancellare il registro Gorilla?", "ゴリラの記録を消去しますか？", "고릴라 기록을 삭제할까요?")) },
                                text = { Text(gorillaUiText(currentLang, "Tous les essais enregistrés sur cet appareil seront supprimés. Cette action est irréversible.", "All attempts saved on this device will be deleted. This cannot be undone.", "Alle auf diesem Gerät gespeicherten Versuche werden unwiderruflich gelöscht.", "Bu cihazda kayıtlı tüm denemeler silinecek. Bu işlem geri alınamaz.", "此设备上保存的所有挑战记录都将被删除，且无法撤销。", "此设备上保存的所有挑战记录都将被删除，且无法撤销。", "Tutti i tentativi salvati su questo dispositivo verranno eliminati. Operazione irreversibile.", "この端末に保存されたすべての記録が削除されます。この操作は取り消せません。", "이 기기에 저장된 모든 도전 기록이 삭제됩니다. 되돌릴 수 없습니다.")) },
                                confirmButton = {
                                    TextButton(onClick = {
                                        onClearGorillaRuns()
                                        showClearGorillaConfirm = false
                                    }) { Text(gorillaUiText(currentLang, "Effacer", "Clear", "Löschen", "Temizle", "清空", "清空", "Cancella", "消去", "삭제")) }
                                },
                                dismissButton = {
                                    TextButton(onClick = { showClearGorillaConfirm = false }) { Text(gorillaUiText(currentLang, "Annuler", "Cancel", "Abbrechen", "İptal", "取消", "取消", "Annulla", "キャンセル", "취소")) }
                                }
                            )
                        }
                    }
                }
            }
            if (selectedMode != AdviceMode.GORILLA_LEGION) {
                Text(gorillaUiText(currentLang, "Position dans l'événement", "Event role", "Rolle im Event", "Etkinlikteki rol", "活动中的位置", "活动中的位置", "Ruolo nell'evento", "イベントでの役割", "이벤트 내 역할"), style = MaterialTheme.typography.labelMedium, color = Color(0xFF94A3B8))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = eventPosition == "leader", onClick = { onEventPositionChange("leader") }, label = { Text(gorillaUiText(currentLang, "Leader", "Leader", "Anführer", "Lider", "队长", "队长", "Leader", "リーダー", "리더")) })
                    FilterChip(selected = eventPosition == "joiner", onClick = { onEventPositionChange("joiner") }, label = { Text(gorillaUiText(currentLang, "Participant", "Participant", "Teilnehmer", "Katılımcı", "参与者", "参与者", "Partecipante", "参加者", "참가자")) })
                    FilterChip(selected = eventPosition == "solo", onClick = { onEventPositionChange("solo") }, label = { Text(gorillaUiText(currentLang, "Solo", "Solo", "Solo", "Tek başına", "单人", "单人", "In solitaria", "ソロ", "솔로")) })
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
                        AppLanguage.IT, AppLanguage.JA, AppLanguage.KO -> "Searching Internet & photos…"
                        }
                    } else {
                        when (currentLang) {
                            AppLanguage.FR -> "Obtenir les conseils & photos Internet"
                            AppLanguage.TR -> "İnternet Rehberi ve Fotoğrafları Al"
                            AppLanguage.RU -> "Получить гайды и фото"
                            AppLanguage.ZH -> "获取网络攻略与图片"
                            AppLanguage.DE -> "Internet-Guides & Fotos abrufen"
                            AppLanguage.EN -> "Get Internet Guides & Photos"
                        AppLanguage.IT, AppLanguage.JA, AppLanguage.KO -> "Get Internet Guides & Photos"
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
                        AppLanguage.IT, AppLanguage.JA, AppLanguage.KO -> "Photos from Internet Guides"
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
                        Text(gorillaUiText(currentLang, "Synthèse (${adviceDate.take(10)})", "Summary (${adviceDate.take(10)})", "Zusammenfassung (${adviceDate.take(10)})", "Özet (${adviceDate.take(10)})", "摘要（${adviceDate.take(10)}）", "摘要（${adviceDate.take(10)}）", "Riepilogo (${adviceDate.take(10)})", "概要（${adviceDate.take(10)}）", "요약 (${adviceDate.take(10)})"), fontWeight = FontWeight.SemiBold)
                        Text(res.synthese)
                        Text(gorillaUiText(currentLang, "Composition : ${res.compositionRecommandee}", "Lineup: ${res.compositionRecommandee}", "Aufstellung: ${res.compositionRecommandee}", "Dizilim: ${res.compositionRecommandee}", "阵容：${res.compositionRecommandee}", "阵容：${res.compositionRecommandee}", "Formazione: ${res.compositionRecommandee}", "編成：${res.compositionRecommandee}", "편성: ${res.compositionRecommandee}"))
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
                            Text(gorillaUiText(currentLang, "Informations incertaines", "Uncertain information", "Unsichere Informationen", "Belirsiz bilgiler", "不确定的信息", "不确定的信息", "Informazioni incerte", "不確かな情報", "불확실한 정보"), fontWeight = FontWeight.SemiBold, color = Color(0xFFFCD34D))
                            res.informationsIncertaines.forEach { info ->
                                Text("• $info", color = Color(0xFFFEF3C7))
                            }
                        }
                    }
                }
            }

            item {
                Text(gorillaUiText(currentLang, "Sources Internet, Photos & Dates", "Internet sources, photos & dates", "Internetquellen, Fotos & Daten", "İnternet kaynakları, fotoğraflar ve tarihler", "网络来源、图片和日期", "网络来源、图片和日期", "Fonti Internet, foto e date", "ネット情報源・写真・日付", "인터넷 출처, 사진 및 날짜"), fontWeight = FontWeight.SemiBold)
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
                                "${gorillaUiText(currentLang, "Date : ${src.detectedDate ?: adviceDate.take(10)}", "Date: ${src.detectedDate ?: adviceDate.take(10)}", "Datum: ${src.detectedDate ?: adviceDate.take(10)}", "Tarih: ${src.detectedDate ?: adviceDate.take(10)}", "日期：${src.detectedDate ?: adviceDate.take(10)}", "日期：${src.detectedDate ?: adviceDate.take(10)}", "Data: ${src.detectedDate ?: adviceDate.take(10)}", "日付：${src.detectedDate ?: adviceDate.take(10)}", "날짜: ${src.detectedDate ?: adviceDate.take(10)}")}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        }
    }
}

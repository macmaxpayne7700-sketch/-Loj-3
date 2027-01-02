package com.landsofjail.assistant.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.landsofjail.assistant.data.BackupStorageCoordinator
import com.landsofjail.assistant.data.canonicalScreenshotResourceIdentity
import com.landsofjail.assistant.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.util.UUID

internal fun rethrowFatalRoutineFailure(error: Throwable) {
    if (error is VirtualMachineError || error is ThreadDeath || error is LinkageError) {
        throw error
    }
}

@Composable
internal fun ResourcesScreenExtracted(
    currentLang: AppLanguage,
    profileId: String,
    power: PowerMetric?,
    resources: List<ResourceRecord>,
    forticladLevel: Int,
    forticladBuildings: Map<String, ForticladBuildingProgress>,
    forticladLabProgress: Map<String, ForticladLabProgress>,
    eventRecords: List<EventProgressRecord>,
    onSaveEventRecords: (List<EventProgressRecord>) -> Unit,
    svsPreparationChecks: List<Boolean>,
    onSvsPreparationChecksChange: (List<Boolean>) -> Unit,
    objectivePower: String,
    onObjectivePowerChange: (String) -> Unit,
    objectiveTroops: String,
    onObjectiveTroopsChange: (String) -> Unit,
    objectiveResources: String,
    onObjectiveResourcesChange: (String) -> Unit,
    backupRestoreGeneration: Int,
    pauseRoutineAutosave: Boolean,
    onForticladLevelChange: (Int) -> Unit,
    onForticladBuildingsChange: (Map<String, ForticladBuildingProgress>) -> Unit,
    onForticladLabProgressChange: (Map<String, ForticladLabProgress>) -> Unit,
    initialSubTab: ResourceSubTab = ResourceSubTab.INVENTAIRE
) {
    var subTab by remember(profileId, initialSubTab) { mutableStateOf(initialSubTab) }
    // These are temporary controls for the selected player's calculators and event form.
    // Key them by profile so a profile switch cannot display the previous player's inputs.
    var showProgressionCoachHelp by remember(profileId) { mutableStateOf(false) }
    var selectedLabTroop by remember(profileId) { mutableStateOf("shieldbearer") }
    var targetBuildingLvl by remember(profileId) { mutableIntStateOf(16) }
    var labTargetBuildingLvl by remember(profileId) { mutableIntStateOf(16) }
    var selectedExtraBuilding by remember(profileId) { mutableStateOf("kitchen") }
    var extraBuildingCurrentLevel by remember(profileId) { mutableIntStateOf(1) }
    var extraBuildingTargetLevel by remember(profileId) { mutableIntStateOf(6) }
    var extraBuildingMenuExpanded by remember(profileId) { mutableStateOf(false) }
    var starFrom by remember(profileId) { mutableIntStateOf(0) }
    var starTo by remember(profileId) { mutableIntStateOf(4) }
    var ownedShardsText by remember(profileId) { mutableStateOf("0") }
    var tomeFrom by remember(profileId) { mutableIntStateOf(0) }
    var tomeTo by remember(profileId) { mutableIntStateOf(5) }
    var selectedTrackedEvent by remember(profileId) { mutableStateOf(AdviceMode.TRIAL_CAGE) }
    var eventDateInput by remember(profileId) { mutableStateOf("") }
    var eventScoreInput by remember(profileId) { mutableStateOf("") }
    var eventNotesInput by remember(profileId) { mutableStateOf("") }
    var svsQuantityInput by remember(profileId) { mutableStateOf("") }
    var svsPointsPerUnitInput by remember(profileId) { mutableStateOf("") }
    var svsTargetPointsInput by remember(profileId) { mutableStateOf("") }
    var troopTrainingType by remember(profileId) { mutableStateOf(TroopTrainingType.SHIELDBEARER) }
    var troopTrainingTier by remember(profileId) { mutableIntStateOf(1) }
    var troopTrainingQuantity by remember(profileId) { mutableStateOf("1000") }
    var troopTypeMenuExpanded by remember(profileId) { mutableStateOf(false) }
    var troopTierMenuExpanded by remember(profileId) { mutableStateOf(false) }
    var rallyCapacityInput by remember(profileId) { mutableStateOf("100000") }
    var rallyShieldPercent by remember(profileId) { mutableStateOf("20") }
    var rallyBomberPercent by remember(profileId) { mutableStateOf("30") }
    var rallyShooterPercent by remember(profileId) { mutableStateOf("50") }

    val routineContext = LocalContext.current
    val initialRoutineLoad = remember(routineContext) {
        runCatching { loadAndroidRoutineItems(routineContext) }
            .fold({ it to false }, {
                if (it is kotlinx.coroutines.CancellationException) throw it
                rethrowFatalRoutineFailure(it)
                defaultAndroidRoutineItems() to true
            })
    }
    var routineItems by remember(routineContext) { mutableStateOf(initialRoutineLoad.first) }
    var routineLoadFailed by remember(routineContext) { mutableStateOf(initialRoutineLoad.second) }
    val eventJournalLabels = when (currentLang) {
        AppLanguage.FR -> listOf("Journal personnel des événements", "Conserve tes scores, dégâts, classements et compositions pour comparer tes performances entre les sessions.", "Date (ex. 11/12/2026)", "Score / dégâts / classement", "Composition, ratio, remarques", "Enregistrer le résultat", "Aucun résultat enregistré.", "Supprimer l’entrée")
        AppLanguage.IT -> listOf("Diario personale degli eventi", "Registra punteggi, danni, classifiche e formazioni per confrontare le prestazioni tra le sessioni.", "Data (es. 15/12/2026)", "Punteggio / danni / posizione", "Formazione, rapporto, note", "Salva risultato", "Nessun risultato salvato.", "Elimina voce")
        AppLanguage.EN -> listOf("Personal event log", "Keep your scores, damage, rankings and lineups to compare performance between sessions.", "Date (e.g. 12/11/2026)", "Score / damage / ranking", "Lineup, ratio, notes", "Save result", "No results saved.", "Delete entry")
        AppLanguage.DE -> listOf("Persönliches Ereignisprotokoll", "Speichere Punkte, Schaden, Ranglisten und Aufstellungen, um deine Leistungen zwischen Sitzungen zu vergleichen.", "Datum (z. B. 11.12.2026)", "Punkte / Schaden / Rang", "Aufstellung, Verhältnis, Notizen", "Ergebnis speichern", "Keine Ergebnisse gespeichert.", "Eintrag löschen")
        AppLanguage.RU -> listOf("Личный журнал событий", "Сохраняйте очки, урон, рейтинги и составы, чтобы сравнивать результаты разных сессий.", "Дата (например, 11.12.2026)", "Очки / урон / рейтинг", "Состав, соотношение, заметки", "Сохранить результат", "Результатов пока нет.", "Удалить запись")
        AppLanguage.TR -> listOf("Kişisel etkinlik günlüğü", "Oturumlar arasındaki performansını karşılaştırmak için puanlarını, hasarını, sıralamanı ve dizilimlerini kaydet.", "Tarih (örn. 11.12.2026)", "Puan / hasar / sıralama", "Dizilim, oran, notlar", "Sonucu kaydet", "Henüz kayıtlı sonuç yok.", "Kaydı sil")
        AppLanguage.ZH -> listOf("个人活动记录", "保存分数、伤害、排名和阵容，以便比较不同场次的表现。", "日期（例如 2026/12/11）", "分数 / 伤害 / 排名", "阵容、比例、备注", "保存结果", "暂无已保存结果。", "删除记录")
    }


    val buildingLabels = when (currentLang) {
        AppLanguage.FR -> listOf("Bureau du directeur", "Règle d'or dès Niv. 9 : gardez le Centre de communications à Niv.", "Niveau", "Prérequis", "Nourriture", "Bois", "Acier", "Essence", "Source : Wiki / lojxlab vérifié", "Source : Estimation (à confirmer en jeu)")
        AppLanguage.IT -> listOf("Ufficio del direttore", "Regola d’oro dal livello 9: mantieni il Centro comunicazioni al livello richiesto.", "Livello", "Prerequisiti", "Cibo", "Legno", "Acciaio", "Carburante", "Fonte: Wiki / lojxlab verificati", "Fonte: stima (da confermare nel gioco)")
        AppLanguage.EN -> listOf("Warden Office", "Golden rule from Lv. 9: keep the Communications Center at Lv.", "Level", "Prerequisites", "Food", "Wood", "Steel", "Fuel", "Source: verified Wiki / lojxlab", "Source: Estimate (confirm in game)")
        AppLanguage.DE -> listOf("Wachbüro", "Goldene Regel ab Level 9: Kommunikationszentrum auf Level halten.", "Level", "Voraussetzungen", "Nahrung", "Holz", "Stahl", "Treibstoff", "Quelle: geprüftes Wiki / lojxlab", "Quelle: Schätzung (im Spiel bestätigen)")
        AppLanguage.RU -> listOf("Офис надзирателя", "Главное правило с ур. 9: держите Центр связи на уровне", "Уровень", "Требования", "Еда", "Дерево", "Сталь", "Топливо", "Источник: проверенная Wiki / lojxlab", "Источник: оценка (проверьте в игре)")
        AppLanguage.TR -> listOf("Müdür Ofisi", "9. seviyeden itibaren altın kural: İletişim Merkezi'ni şu seviyede tutun:", "Seviye", "Ön koşullar", "Yiyecek", "Odun", "Çelik", "Yakıt", "Kaynak: doğrulanmış Wiki / lojxlab", "Kaynak: Tahmin (oyunda doğrulayın)")
        AppLanguage.ZH -> listOf("典狱长办公室", "9级起的重要规则：通讯中心保持在此等级：", "等级", "前置条件", "食物", "木材", "钢材", "燃料", "来源：已核实 Wiki / lojxlab", "来源：估算值（请在游戏中确认）")
    }

    val forticladLabLabels = when (currentLang) {
        AppLanguage.FR -> listOf("Laboratoire Forticlad · Hyperalliage", "Calcul séparé des noyaux Forticlad des sept bâtiments. Progression enregistrée dans le profil du compte sélectionné.", "Porte-boucliers", "Bombardiers", "Tireurs", "Reste pour", "Coût complet : 48 150 par type · 144 450 pour les trois types.", "Palier 1 · Capacité d’expédition (5 niveaux)", "Niveaux terminés / 5", "Palier 2 · Quatre recherches indépendantes (10 niveaux chacune)", "Technologie", "Palier 3 · Capacité de ralliement (12 niveaux)", "Niveaux terminés / 12", "Palier 4 · Déblocage Bastion", "4 500 Hyperalliage · déblocage unique", "Palier 5 · Soins et entraînement (2 recherches / 10 niveaux)", "Recherche", "Coût restant pour ce type", "Reste cumulé pour les trois types", "Jusqu’au déblocage Bastion (paliers 1 à 4) : 25 730 Hyperalliage au total.", "Source communautaire : LOJ XLab · barème à confirmer dans le laboratoire en jeu.", "Hyperalliage")
        AppLanguage.IT -> listOf("Laboratorio Forticlad · Iperlega", "Calcolatore separato per i nuclei Forticlad dei sette edifici. I progressi vengono salvati nel profilo dell’account selezionato.", "Portascudi", "Bombardieri", "Tiratori", "Rimanente per", "Costo totale: 48.150 per tipo di truppa · 144.450 per tutti e tre.", "Fase 1 · Capacità di schieramento (5 livelli)", "Livelli completati / 5", "Fase 2 · Quattro ricerche indipendenti (10 livelli ciascuna)", "Tecnologia", "Fase 3 · Capacità di rally (12 livelli)", "Livelli completati / 12", "Fase 4 · Sblocco Bastione", "4.500 Iperlega · sblocco una tantum", "Fase 5 · Cura e addestramento (2 ricerche / 10 livelli)", "Ricerca", "Costo rimanente per questo tipo", "Totale rimanente per tutti e tre i tipi", "Fino allo sblocco del Bastione (fasi 1–4): 25.730 Iperlega in totale.", "Fonte community: LOJ XLab · verifica i valori nel laboratorio di gioco.", "Iperlega")
        AppLanguage.EN -> listOf("Forticlad Laboratory · Hyperalloy", "Separate calculator for the Forticlad cores of the seven buildings. Progress is saved in the selected account profile.", "Shieldbearers", "Bombers", "Shooters", "Remaining for", "Full cost: 48,150 per troop type · 144,450 for all three.", "Tier 1 · Deployment Capacity (5 levels)", "Levels completed / 5", "Tier 2 · Four independent researches (10 levels each)", "Technology", "Tier 3 · Rally Capacity (12 levels)", "Levels completed / 12", "Tier 4 · Bastion unlock", "4,500 Hyperalloy · one-time unlock", "Tier 5 · Healing and Training (2 researches / 10 levels)", "Research", "Remaining cost for this type", "Combined remaining for all three types", "Up to Bastion unlock (tiers 1–4): 25,730 Hyperalloy total.", "Community source: LOJ XLab · confirm values in the in-game laboratory.", "Hyperalloy")
        AppLanguage.DE -> listOf("Forticlad-Labor · Hyperlegierung", "Separater Rechner für die Forticlad-Kerne der sieben Gebäude. Der Fortschritt wird im ausgewählten Kontoprofil gespeichert.", "Schildträger", "Bomber", "Schützen", "Verbleibend für", "Gesamtkosten: 48.150 je Truppentyp · 144.450 für alle drei.", "Stufe 1 · Einsatzkapazität (5 Level)", "Abgeschlossene Level / 5", "Stufe 2 · Vier unabhängige Forschungen (je 10 Level)", "Technologie", "Stufe 3 · Rallye-Kapazität (12 Level)", "Abgeschlossene Level / 12", "Stufe 4 · Bastion freischalten", "4.500 Hyperlegierung · einmalige Freischaltung", "Stufe 5 · Heilung und Ausbildung (2 Forschungen / 10 Level)", "Forschung", "Verbleibende Kosten für diesen Typ", "Verbleibend für alle drei Typen", "Bis zur Bastion-Freischaltung (Stufen 1–4): insgesamt 25.730 Hyperlegierung.", "Community-Quelle: LOJ XLab · Werte im Spiel prüfen.", "Hyperlegierung")
        AppLanguage.RU -> listOf("Лаборатория Forticlad · гиперсплав", "Отдельный калькулятор ядер Forticlad для семи зданий. Прогресс сохраняется в профиле выбранного аккаунта.", "Щитоносцы", "Бомбардировщики", "Стрелки", "Осталось для", "Полная стоимость: 48 150 на тип войск · 144 450 за все три.", "Этап 1 · Вместимость отправки (5 уровней)", "Завершено уровней / 5", "Этап 2 · Четыре независимых исследования (по 10 уровней)", "Технология", "Этап 3 · Вместимость ралли (12 уровней)", "Завершено уровней / 12", "Этап 4 · Открытие Бастиона", "4 500 гиперсплава · однократное открытие", "Этап 5 · Лечение и обучение (2 исследования / 10 уровней)", "Исследование", "Осталось для этого типа", "Осталось для всех трёх типов", "До открытия Бастиона (этапы 1–4): всего 25 730 гиперсплава.", "Источник сообщества: LOJ XLab · проверьте значения в игре.", "Гиперсплав")
        AppLanguage.TR -> listOf("Forticlad Laboratuvarı · Hiperalaşım", "Yedi binanın Forticlad çekirdekleri için ayrı hesaplayıcı. İlerleme seçili hesap profiline kaydedilir.", "Kalkanlılar", "Bombacılar", "Nişancılar", "Kalan", "Tam maliyet: birlik türü başına 48.150 · üçü için 144.450.", "Kademe 1 · Sevk Kapasitesi (5 seviye)", "Tamamlanan seviyeler / 5", "Kademe 2 · Dört bağımsız araştırma (her biri 10 seviye)", "Teknoloji", "Kademe 3 · Ralli Kapasitesi (12 seviye)", "Tamamlanan seviyeler / 12", "Kademe 4 · Bastion kilidini aç", "4.500 Hiperalaşım · tek seferlik açılış", "Kademe 5 · İyileştirme ve Eğitim (2 araştırma / 10 seviye)", "Araştırma", "Bu tür için kalan maliyet", "Üç türün toplam kalan maliyeti", "Bastion açılana kadar (1–4. kademeler): toplam 25.730 Hiperalaşım.", "Topluluk kaynağı: LOJ XLab · değerleri oyundaki laboratuvarda doğrulayın.", "Hiperalaşım")
        AppLanguage.ZH -> listOf("Forticlad实验室 · 超合金", "七座建筑的Forticlad核心独立计算器。进度保存在当前选定的账号档案中。", "盾卫", "轰炸兵", "射手", "剩余需求", "总成本：每种兵种48,150 · 三种共144,450。", "阶段1 · 派遣容量（5级）", "已完成等级 / 5", "阶段2 · 四项独立研究（每项10级）", "科技", "阶段3 · 集结容量（12级）", "已完成等级 / 12", "阶段4 · 解锁堡垒", "4,500超合金 · 一次性解锁", "阶段5 · 治疗与训练（2项研究 / 10级）", "研究", "该兵种剩余成本", "三种兵种合计剩余", "解锁堡垒前（阶段1至4）：共需25,730超合金。", "社区来源：LOJ XLab · 请在游戏实验室中确认数值。", "超合金")
    }
    val forticladBuildingNames = when (currentLang) {
        AppLanguage.FR -> listOf("Bureau du directeur", "Caserne porte-boucliers", "Caserne bombardiers", "Caserne tireurs", "Centre de communication", "Centre de commandement", "Poste médical")
        AppLanguage.IT -> listOf("Ufficio del direttore", "Caserma dei portascudi", "Caserma dei bombardieri", "Caserma dei tiratori", "Centro comunicazioni", "Centro di comando", "Postazione medica")
        AppLanguage.EN -> listOf("Warden Office", "Shieldbearer Barracks", "Bomber Barracks", "Shooter Barracks", "Communications Center", "Command Center", "Medical Station")
        AppLanguage.DE -> listOf("Wachbüro", "Schildträger-Kaserne", "Bomber-Kaserne", "Schützen-Kaserne", "Kommunikationszentrum", "Kommandozentrale", "Medizinische Station")
        AppLanguage.RU -> listOf("Офис надзирателя", "Казармы щитоносцев", "Казармы бомбардировщиков", "Казармы стрелков", "Центр связи", "Командный центр", "Медицинский пункт")
        AppLanguage.TR -> listOf("Müdür Ofisi", "Kalkanlı Kışlası", "Bombacı Kışlası", "Nişancı Kışlası", "İletişim Merkezi", "Komuta Merkezi", "Sağlık İstasyonu")
        AppLanguage.ZH -> listOf("典狱长办公室", "盾卫兵营", "轰炸兵营", "射手兵营", "通讯中心", "指挥中心", "医疗站")
    }
    val forticladCostLabels = when (currentLang) {
        AppLanguage.FR -> listOf("Calculateur Forticlad · FC 1 à FC 10", "Coûts par palier et par bâtiment, selon les tableaux LOJ XLab / GuideLOJ. Chaque niveau comporte 5 paliers.", "Niveau actuel", "Paliers faits", "Cible FC", "Requis", "Stock", "non détecté", "Manquant", "Le Laboratoire Forticlad est séparé : ses recherches utilisent l’Hyperalliage, pas ces noyaux. Il fera l’objet d’un calculateur distinct.", "Sources communautaires : GuideLOJ et LOJ XLab · barèmes non officiels.", "Niv.30", "Total")
        AppLanguage.IT -> listOf("Calcolatore Forticlad · FC da 1 a 10", "Costi per fase ed edificio, basati sulle tabelle LOJ XLab / GuideLOJ. Ogni livello comprende 5 fasi.", "Livello attuale", "Fasi completate", "Obiettivo FC", "Richiesto", "Disponibile", "non rilevato", "Mancante", "Il Laboratorio Forticlad è separato: le sue ricerche usano Iperlega, non questi nuclei. Ha un calcolatore dedicato.", "Fonti community: GuideLOJ e LOJ XLab · valori non ufficiali.", "Liv. 30", "Totale")
        AppLanguage.EN -> listOf("Forticlad calculator · FC 1 to FC 10", "Costs per stage and building, based on LOJ XLab / GuideLOJ tables. Each level has 5 stages.", "Current level", "Stages completed", "FC target", "Required", "Owned", "not detected", "Missing", "The Forticlad Laboratory is separate: its research uses Hyperalloy, not these cores. It has its own calculator.", "Community sources: GuideLOJ and LOJ XLab · unofficial values.", "Lv.30", "Total")
        AppLanguage.DE -> listOf("Forticlad-Rechner · FC 1 bis FC 10", "Kosten je Stufe und Gebäude laut LOJ-XLab-/GuideLOJ-Tabellen. Jedes Level hat 5 Stufen.", "Aktuelles Level", "Abgeschlossene Stufen", "FC-Ziel", "Benötigt", "Bestand", "nicht erkannt", "Fehlend", "Das Forticlad-Labor ist getrennt: Seine Forschung benötigt Hyperlegierung, nicht diese Kerne. Dafür gibt es einen eigenen Rechner.", "Community-Quellen: GuideLOJ und LOJ XLab · inoffizielle Werte.", "Level 30", "Total")
        AppLanguage.RU -> listOf("Калькулятор Forticlad · FC 1–10", "Стоимость этапов и зданий по таблицам LOJ XLab / GuideLOJ. Каждый уровень состоит из 5 этапов.", "Текущий уровень", "Завершённые этапы", "Цель FC", "Требуется", "В наличии", "не обнаружено", "Не хватает", "Лаборатория Forticlad отдельная: для исследований нужен гиперсплав, а не эти ядра. Для неё есть отдельный калькулятор.", "Источники сообщества: GuideLOJ и LOJ XLab · неофициальные значения.", "Ур. 30", "Итого")
        AppLanguage.TR -> listOf("Forticlad hesaplayıcı · FC 1–10", "LOJ XLab / GuideLOJ tablolarına göre kademe ve bina maliyetleri. Her seviyede 5 kademe bulunur.", "Mevcut seviye", "Tamamlanan kademeler", "FC hedefi", "Gerekli", "Stok", "algılanmadı", "Eksik", "Forticlad Laboratuvarı ayrıdır: araştırmaları bu çekirdekleri değil Hiperalaşımı kullanır. Bunun için ayrı hesaplayıcı vardır.", "Topluluk kaynakları: GuideLOJ ve LOJ XLab · resmî olmayan değerler.", "Sv.30", "Toplam")
        AppLanguage.ZH -> listOf("Forticlad计算器 · FC 1至FC 10", "根据LOJ XLab / GuideLOJ数据计算各建筑阶段成本。每级包含5个阶段。", "当前等级", "已完成阶段", "FC目标", "所需", "拥有", "未检测到", "缺少", "Forticlad实验室是独立系统：研究使用超合金，而非这些核心。实验室有单独的计算器。", "社区来源：GuideLOJ和LOJ XLab · 非官方数据。", "等级30", "总计")
    }
    val routineLabels = when (currentLang) {
        AppLanguage.FR -> listOf("Les routines enregistrées n’ont pas pu être lues. Aucune valeur par défaut ne sera sauvegardée pour protéger tes minuteries. Restaure une sauvegarde ZIP valide pour récupérer les routines.", "Durée personnalisée (minutes)", "Lancer", "PRÊT / À COLLECTER", "PAUSE")
        AppLanguage.IT -> listOf("Impossibile leggere le routine salvate. Per proteggere i timer non verranno salvati valori predefiniti. Ripristina un backup ZIP valido per recuperarle.", "Durata personalizzata (minuti)", "Avvia", "PRONTO / DA RISCUOTERE", "IN PAUSA")
        AppLanguage.EN -> listOf("Saved routines could not be read. No defaults will be saved, to protect your timers. Restore a valid ZIP backup to recover routines.", "Custom duration (minutes)", "Start", "READY / COLLECT", "PAUSED")
        AppLanguage.DE -> listOf("Gespeicherte Routinen konnten nicht gelesen werden. Zum Schutz deiner Timer werden keine Standardwerte gespeichert. Stelle Routinen aus einer gültigen ZIP-Sicherung wieder her.", "Benutzerdefinierte Dauer (Minuten)", "Starten", "BEREIT / ABHOLEN", "PAUSIERT")
        AppLanguage.RU -> listOf("Не удалось прочитать сохранённые циклы. Значения по умолчанию не будут сохранены, чтобы защитить таймеры. Восстановите циклы из действительной ZIP-копии.", "Своя длительность (минуты)", "Запустить", "ГОТОВО / ЗАБРАТЬ", "ПАУЗА")
        AppLanguage.TR -> listOf("Kayıtlı rutinler okunamadı. Zamanlayıcılarını korumak için varsayılan değerler kaydedilmeyecek. Rutinleri geçerli bir ZIP yedeğinden geri yükle.", "Özel süre (dakika)", "Başlat", "HAZIR / TOPLA", "DURAKLATILDI")
        AppLanguage.ZH -> listOf("无法读取已保存的计时任务。为保护计时器，不会保存默认值。请从有效的ZIP备份恢复计时任务。", "自定义时长（分钟）", "开始", "已就绪 / 可领取", "已暂停")
    }
    val svsChecklistLabels = when (currentLang) {
        AppLanguage.FR -> listOf(
            "Entraîner et soigner les troupes avant le combat",
            "Garder les accélérations pour les jours de points",
            "Préparer les ressources et les missions quotidiennes",
            "Vérifier les héros et les formations de rallye",
            "Activer les bonus avant les phases de combat"
        )
        AppLanguage.TR -> listOf(
            "Savaştan önce birlikleri eğit ve iyileştir",
            "Hızlandırmaları puan günleri için sakla",
            "Kaynakları ve günlük görevleri hazırla",
            "Kahramanları ve baskın dizilimlerini kontrol et",
            "Savaş aşamalarından önce bonusları etkinleştir"
        )
        AppLanguage.RU -> listOf(
            "Обучить и вылечить войска до боя",
            "Сохранить ускорения для дней начисления очков",
            "Подготовить ресурсы и ежедневные задания",
            "Проверить героев и построения для rally",
            "Активировать бонусы перед боевыми этапами"
        )
        AppLanguage.ZH -> listOf(
            "战斗前训练并治疗部队",
            "将加速道具留到积分日使用",
            "准备资源和每日任务",
            "检查英雄和集结阵容",
            "在战斗阶段前激活增益"
        )
        AppLanguage.DE -> listOf(
            "Truppen vor dem Kampf ausbilden und heilen",
            "Beschleunigungen für Punkttage aufbewahren",
            "Ressourcen und tägliche Aufgaben vorbereiten",
            "Helden und Rallye-Aufstellungen prüfen",
            "Boni vor den Kampfphasen aktivieren"
        )
        AppLanguage.IT -> listOf(
            "Addestra e cura le truppe prima della battaglia",
            "Conserva gli acceleratori per i giorni in cui si ottengono punti",
            "Prepara risorse e missioni giornaliere",
            "Controlla gli eroi e le formazioni di rally",
            "Attiva i bonus prima delle fasi di combattimento"
        )
        AppLanguage.EN -> listOf(
            "Train and heal troops before the battle",
            "Save speedups for point-scoring days",
            "Prepare resources and daily missions",
            "Check heroes and rally formations",
            "Activate bonuses before combat phases"
        )
    }
    var routineLoadedRestoreGeneration by remember { mutableIntStateOf(0) }
    LaunchedEffect(backupRestoreGeneration) {
        if (backupRestoreGeneration > 0) {
            runCatching { loadAndroidRoutineItems(routineContext) }
                .onSuccess {
                    routineItems = it
                    routineLoadFailed = false
                }
                .onFailure {
                    if (it is kotlinx.coroutines.CancellationException) throw it
                    rethrowFatalRoutineFailure(it)
                    routineLoadFailed = true
                }
            routineLoadedRestoreGeneration = backupRestoreGeneration
        }
    }
    LaunchedEffect(routineItems, backupRestoreGeneration, pauseRoutineAutosave, routineLoadedRestoreGeneration, routineLoadFailed) {
        if (!pauseRoutineAutosave && !routineLoadFailed && routineLoadedRestoreGeneration == backupRestoreGeneration) {
            val saveGeneration = BackupStorageCoordinator.nextRoutineGeneration()
            runCatching {
                val committed = withContext(Dispatchers.IO) {
                    BackupStorageCoordinator.withExclusive {
                        if (!BackupStorageCoordinator.isLatestRoutineGeneration(saveGeneration)) {
                            null
                        } else {
                            routineContext.getSharedPreferences("loj_assistant", android.content.Context.MODE_PRIVATE)
                                .edit()
                                .putString(ROUTINE_STATE_KEY, encodeRoutineItems(routineItems))
                                .commit()
                        }
                    }
                }
                if (committed != null) check(committed) { "Échec de l’enregistrement durable des routines." }
            }.onFailure {
                if (it is kotlinx.coroutines.CancellationException) throw it
                rethrowFatalRoutineFailure(it)
                routineLoadFailed = true
            }
        }
    }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(subTab) {
        while (true) {
            nowMs = System.currentTimeMillis()
            kotlinx.coroutines.delay(1000L)
        }
    }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(ResourceSubTab.entries) { t ->
                    FilterChip(
                        selected = subTab == t,
                        onClick = { subTab = t },
                        label = { Text(t.labelFor(currentLang), maxLines = 1) }
                    )
                }
            }
        }

        when (subTab) {
            ResourceSubTab.INVENTAIRE -> {
                val inventoryLabels = when (currentLang) {
                    AppLanguage.FR -> listOf("Puissance actuelle", "Non capturée", "Aucune ressource capturée pour l’instant. Ouvrez les onglets « Bâtiments » ou « Héros & objets » dans les calculateurs pour préparer vos prochains paliers.", "Incertain", "affichage tronqué")
                    AppLanguage.TR -> listOf("Mevcut güç", "Yakalanmadı", "Henüz kaynak yakalanmadı. Sonraki seviyeleri planlamak için hesaplayıcılardaki « Binalar » veya « Kahramanlar ve eşyalar » sekmelerini açın.", "Belirsiz", "görüntü kısaltıldı")
                    AppLanguage.RU -> listOf("Текущая сила", "Не получено", "Ресурсы пока не распознаны. Откройте разделы «Здания» или «Герои и предметы» в калькуляторах, чтобы спланировать следующие уровни.", "Неточно", "отображение обрезано")
                    AppLanguage.ZH -> listOf("当前战力", "未识别", "尚未识别资源。请打开计算器中的“建筑”或“英雄与道具”标签，规划下一阶段。", "不确定", "显示内容已截断")
                    AppLanguage.DE -> listOf("Aktuelle Stärke", "Nicht erfasst", "Noch keine Ressourcen erfasst. Öffne in den Rechnern die Bereiche „Gebäude“ oder „Helden & Gegenstände“, um die nächsten Stufen zu planen.", "Unsicher", "Anzeige gekürzt")
                    AppLanguage.IT -> listOf("Potenza attuale", "Non acquisita", "Nessuna risorsa acquisita. Apri le schede «Edifici» o «Eroi e oggetti» nei calcolatori per pianificare i prossimi potenziamenti.", "Incerto", "testo troncato")
                    AppLanguage.EN -> listOf("Current power", "Not captured", "No resources captured yet. Open the Buildings or Heroes & Items calculator tabs to plan your next upgrades.", "Uncertain", "display truncated")
                }
                item {
                    Text(
                        "${inventoryLabels[0]} : ${power?.puissanceTotaleTexte ?: inventoryLabels[1]}",
                        fontWeight = FontWeight.SemiBold
                    )
                }
                // Legacy profiles may already contain translated duplicates. Collapse
                // them at presentation time without deleting or rewriting saved data.
                val resourceDisplayKey: (String) -> String = { name ->
                    canonicalScreenshotResourceIdentity(name).ifBlank { name.trim().lowercase() }
                }
                val displayedResources = resources.fold(linkedMapOf<String, ResourceRecord>()) { grouped, candidate ->
                    val canonicalId = resourceDisplayKey(candidate.nom)
                    val previous = grouped[canonicalId]
                    grouped[canonicalId] = when {
                        previous == null -> candidate
                        previous.incertain && !candidate.incertain -> candidate
                        !previous.incertain && candidate.incertain -> previous
                        else -> candidate
                    }
                    grouped
                }.values.toList()
                if (displayedResources.isEmpty()) {
                    item {
                        Text(
                            inventoryLabels[2],
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                } else {
                    items(displayedResources, key = { resourceDisplayKey(it.nom) }) { res ->
                        NordicPanelCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                val normalizedName = canonicalScreenshotResourceIdentity(res.nom)
                                val resourceIcon = when (normalizedName) {
                                    "food" -> "🍖"
                                    "wood" -> "🪵"
                                    "steel" -> "⚙️"
                                    "fuel" -> "⛽"
                                    "gems" -> "💎"
                                    "gold" -> "🪙"
                                    else -> "📦"
                                }
                                Text(resourceIcon, style = MaterialTheme.typography.headlineSmall)
                                Column(Modifier.weight(1f)) {
                                    Text("${res.nom} : ${res.quantiteTexte}", fontWeight = FontWeight.Medium)
                                    if (res.incertain) {
                                        Text(
                                            "${inventoryLabels[3]} : ${res.raisonIncertitude ?: inventoryLabels[4]}",
                                            color = Color(0xFFFBBF24),
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            ResourceSubTab.BATIMENTS -> {
                val req = WARDEN_LEVELS_TABLE.firstOrNull { it.level == targetBuildingLvl }
                    ?: WARDEN_LEVELS_TABLE.first()
                item {
                    NordicPanelCard(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                "${buildingLabels[0]} (Warden Office) → ${buildingLabels[2]} $targetBuildingLvl",
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                "${buildingLabels[1]} ${targetBuildingLvl - 1}.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { if (targetBuildingLvl > 2) targetBuildingLvl-- },
                                    enabled = targetBuildingLvl > 2
                                ) { Text("-1 ${buildingLabels[2]}") }
                                Button(
                                    onClick = { if (targetBuildingLvl < 30) targetBuildingLvl++ },
                                    enabled = targetBuildingLvl < 30
                                ) { Text("+1 ${buildingLabels[2]}") }
                            }
                            Text("${buildingLabels[3]} : ${req.prereqs}", fontWeight = FontWeight.Medium)
                            Text("${buildingLabels[4]} : ${formatCompactFr(req.food)}")
                            Text("${buildingLabels[5]} : ${formatCompactFr(req.wood)}")
                            Text("${buildingLabels[6]} : ${formatCompactFr(req.steel)}")
                            Text("${buildingLabels[7]} : ${formatCompactFr(req.gasoline)}")
                            Text(
                                if (req.verified) buildingLabels[8]
                                else buildingLabels[9],
                                color = if (req.verified) Color(0xFF34D399) else Color(0xFFFBBF24),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
                item {
                    val labLabels = when (currentLang) {
                        AppLanguage.FR -> listOf("Laboratoire · bâtiment", "Niveau cible", "Prérequis", "Coûts", "Durée de base", "Source communautaire LOJ Wiki · coûts par niveau relevés le 25/11/2026. Vérifie les valeurs en jeu avant de dépenser.", "Nourriture", "Bois", "Acier", "Essence", "Les bonus de vitesse ne sont pas inclus.")
                        AppLanguage.EN -> listOf("Laboratory building", "Target level", "Prerequisites", "Costs", "Base duration", "Community source: LOJ Wiki · per-level costs checked 2026-11-25. Confirm values in-game before spending.", "Food", "Wood", "Steel", "Gasoline", "Speed bonuses are not included.")
                        AppLanguage.DE -> listOf("Laborgebäude", "Zielstufe", "Voraussetzungen", "Kosten", "Basisdauer", "Community-Quelle: LOJ Wiki · Kosten je Stufe geprüft am 25.11.2026. Vor dem Ausgeben im Spiel prüfen.", "Nahrung", "Holz", "Stahl", "Benzin", "Tempoboni sind nicht enthalten.")
                        AppLanguage.TR -> listOf("Laboratuvar binası", "Hedef seviye", "Ön koşullar", "Maliyetler", "Temel süre", "Topluluk kaynağı: LOJ Wiki · seviye başına maliyetler 25.11.2026 tarihinde kontrol edildi. Harcamadan önce oyunda doğrula.", "Yiyecek", "Odun", "Çelik", "Benzin", "Hız bonusları dahil değildir.")
                        AppLanguage.RU -> listOf("Здание лаборатории", "Целевой уровень", "Требования", "Затраты", "Базовое время", "Источник сообщества: LOJ Wiki · стоимость каждого уровня проверена 25.11.2026. Перед тратой проверьте в игре.", "Еда", "Дерево", "Сталь", "Бензин", "Бонусы скорости не учитываются.")
                        AppLanguage.ZH -> listOf("实验室建筑", "目标等级", "前置条件", "资源消耗", "基础时间", "社区来源：LOJ Wiki · 单级成本核对日期 2026-11-25。消耗资源前请在游戏中确认。", "食物", "木材", "钢材", "汽油", "不包含速度加成。")
                        AppLanguage.IT -> listOf("Edificio laboratorio", "Livello obiettivo", "Prerequisiti", "Costi", "Durata base", "Fonte community: LOJ Wiki · costi per livello verificati il 25/11/2026. Conferma nel gioco prima di spendere.", "Cibo", "Legno", "Acciaio", "Benzina", "I bonus velocità non sono inclusi.")
                    }
                    val labRecord = ProgressionCatalog.labBuilding.firstOrNull { it.step.toLevel == labTargetBuildingLvl }
                    val labStep = labRecord?.step
                    NordicPanelCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                            Text(labLabels[0], style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedButton(
                                    onClick = { labTargetBuildingLvl = (labTargetBuildingLvl - 1).coerceAtLeast(2) },
                                    enabled = labTargetBuildingLvl > 2,
                                    modifier = Modifier.weight(1f)
                                ) { Text("−1") }
                                Text("${labLabels[1]} : $labTargetBuildingLvl", fontWeight = FontWeight.SemiBold)
                                Button(
                                    onClick = { labTargetBuildingLvl = (labTargetBuildingLvl + 1).coerceAtMost(30) },
                                    enabled = labTargetBuildingLvl < 30,
                                    modifier = Modifier.weight(1f)
                                ) { Text("+1") }
                            }
                            if (labStep != null && labRecord != null) {
                                Text("${labLabels[2]} : ${labRecord.prerequisiteNotes.joinToString()}", style = MaterialTheme.typography.bodySmall)
                                Text(labLabels[3], fontWeight = FontWeight.SemiBold)
                                labStep.costs.forEach { cost ->
                                    val resourceLabel = when (cost.resourceId) {
                                        "food" -> labLabels[6]
                                        "wood" -> labLabels[7]
                                        "steel" -> labLabels[8]
                                        "gasoline" -> labLabels[9]
                                        else -> cost.resourceId
                                    }
                                    Text("$resourceLabel : ${formatCompactFr(cost.quantity)}")
                                }
                                val seconds = labStep.durationSeconds ?: 0L
                                val days = seconds / 86400L
                                val hours = (seconds % 86400L) / 3600L
                                val minutes = (seconds % 3600L) / 60L
                                Text("${labLabels[4]} : " + listOfNotNull(
                                    days.takeIf { it > 0L }?.let { "$it j" },
                                    hours.takeIf { it > 0L }?.let { "$it h" },
                                    minutes.takeIf { it > 0L }?.let { "$it min" }
                                ).joinToString(" "))
                            }
                            Text(labLabels[5], style = MaterialTheme.typography.bodySmall, color = Color(0xFFFBBF24))
                            Text(labLabels[10], style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }


                item {
                    val labels = when (currentLang) {
                        AppLanguage.FR -> listOf("Autres bâtiments · calculateur de coûts de construction", "Bâtiment", "Niveau actuel", "Niveau cible", "Coûts de construction", "Durée de base cumulée", "Prérequis", "Données exactes publiées uniquement. Les niveaux absents sont exclus ; vérifie les coûts en jeu.", "Cuisine", "Cellule", "Usine", "Salle utilitaire", "Salle de garde", "Salle de douche", "Terrain de jeu", "Buanderie", "Inventaire", "Porte")
                        AppLanguage.EN -> listOf("Other buildings · construction cost calculator", "Building", "Current level", "Target level", "Construction costs", "Combined base duration", "Prerequisites", "Only published exact data. Missing levels are excluded; confirm costs in-game.", "Kitchen", "Cell", "Factory", "Utility Room", "Guard Room", "Shower Room", "Playground", "Laundry", "Inventory", "Gate")
                        AppLanguage.DE -> listOf("Weitere Gebäude · Baukostenrechner", "Gebäude", "Aktuelles Level", "Ziellevel", "Baukosten", "Kumulierte Basisdauer", "Voraussetzungen", "Nur exakt veröffentlichte Daten. Fehlende Level ausgeschlossen; im Spiel prüfen.", "Küche", "Zelle", "Fabrik", "Versorgungsraum", "Wachraum", "Duschraum", "Spielplatz", "Wäscherei", "Inventar", "Tor")
                        AppLanguage.TR -> listOf("Diğer binalar · inşaat maliyeti hesaplayıcı", "Bina", "Mevcut seviye", "Hedef seviye", "İnşaat maliyetleri", "Toplam temel süre", "Ön koşullar", "Yalnızca kesin yayımlanmış veriler. Eksik seviyeler hariçtir; oyunda doğrula.", "Mutfak", "Hücre", "Fabrika", "Hizmet odası", "Muhafız odası", "Duş odası", "Oyun alanı", "Çamaşırhane", "Envanter", "Kapı")
                        AppLanguage.RU -> listOf("Другие здания · калькулятор стоимости строительства", "Здание", "Текущий уровень", "Целевой уровень", "Стоимость строительства", "Суммарное базовое время", "Требования", "Только точные опубликованные данные. Отсутствующие уровни исключены; проверьте в игре.", "Кухня", "Камера", "Фабрика", "Подсобное помещение", "Караульная", "Душевая", "Игровая площадка", "Прачечная", "Инвентарь", "Ворота")
                        AppLanguage.ZH -> listOf("其他建筑 · 建造成本计算器", "建筑", "当前等级", "目标等级", "建造成本", "基础总时长", "前置条件", "仅使用已发布的精确数据。缺失等级不计入，请在游戏中确认。", "厨房", "牢房", "工厂", "杂物间", "警卫室", "淋浴室", "游乐场", "洗衣房", "仓库", "大门")
                        AppLanguage.IT -> listOf("Altri edifici · calcolatore dei costi di costruzione", "Edificio", "Livello attuale", "Livello obiettivo", "Costi di costruzione", "Durata base cumulativa", "Prerequisiti", "Solo dati esatti pubblicati. Livelli mancanti esclusi; verifica nel gioco.", "Cucina", "Cella", "Fabbrica", "Locale servizi", "Sala guardie", "Doccia", "Parco giochi", "Lavanderia", "Inventario", "Cancello")
                    }
                    val options = listOf(
                        "kitchen" to ProgressionCatalog.kitchenBuilding,
                        "cell" to ProgressionCatalog.cellBuilding,
                        "factory" to ProgressionCatalog.factoryBuilding,
                        "utility" to ProgressionCatalog.utilityRoomBuilding,
                        "guard" to ProgressionCatalog.guardRoomBuilding,
                        "shower" to ProgressionCatalog.showerRoomBuilding,
                        "playground" to ProgressionCatalog.playgroundBuilding,
                        "laundry" to ProgressionCatalog.laundryBuilding,
                        "inventory" to ProgressionCatalog.inventoryBuilding,
                        "gate" to ProgressionCatalog.gateBuilding
                    )
                    val index = options.indexOfFirst { it.first == selectedExtraBuilding }.coerceAtLeast(0)
                    val records = options[index].second
                    val maxLevel = records.maxOfOrNull { it.step.toLevel } ?: 1
                    val current = extraBuildingCurrentLevel.coerceIn(1, maxLevel)
                    val target = extraBuildingTargetLevel.coerceIn(current, maxLevel)
                    val rows = records.filter { it.step.fromLevel >= current && it.step.toLevel <= target }
                    val rowsByTarget = rows.associateBy { it.step.toLevel }
                    val missingLevels = ((current + 1)..target).filter { level ->
                        val row = rowsByTarget[level]
                        row == null || row.step.fromLevel != level - 1 || !row.step.dataComplete
                    }
                    val planComplete = missingLevels.isEmpty()
                    val costsByResource = if (planComplete) rows.flatMap { it.step.costs }.groupBy { it.resourceId }.mapValues { (_, costs) -> costs.sumOf { it.quantity } } else emptyMap()
                    val seconds = if (planComplete) rows.sumOf { it.step.durationSeconds ?: 0L } else 0L
                    val duration = listOfNotNull(
                        (seconds / 86400L).takeIf { it > 0L }?.let { it.toString() + " j" },
                        ((seconds % 86400L) / 3600L).takeIf { it > 0L }?.let { it.toString() + " h" },
                        ((seconds % 3600L) / 60L).takeIf { it > 0L }?.let { it.toString() + " min" }
                    ).joinToString(" ").ifBlank { "0 min" }
                    NordicPanelCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                            Text(labels[0], style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Box {
                                OutlinedButton(onClick = { extraBuildingMenuExpanded = true }, modifier = Modifier.fillMaxWidth()) {
                                    Text(labels[1] + " : " + labels[8 + index])
                                }
                                DropdownMenu(expanded = extraBuildingMenuExpanded, onDismissRequest = { extraBuildingMenuExpanded = false }) {
                                    options.forEachIndexed { optionIndex, option ->
                                        DropdownMenuItem(text = { Text(labels[8 + optionIndex]) }, onClick = {
                                            selectedExtraBuilding = option.first
                                            extraBuildingCurrentLevel = 1
                                            extraBuildingTargetLevel = option.second.maxOfOrNull { it.step.toLevel } ?: 1
                                            extraBuildingMenuExpanded = false
                                        })
                                    }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Column(Modifier.weight(1f)) {
                                    Text(labels[2], style = MaterialTheme.typography.labelSmall)
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        TextButton(onClick = { extraBuildingCurrentLevel = (current - 1).coerceAtLeast(1); extraBuildingTargetLevel = extraBuildingTargetLevel.coerceAtLeast(extraBuildingCurrentLevel) }, enabled = current > 1) { Text("−") }
                                        Text(current.toString(), fontWeight = FontWeight.Bold)
                                        TextButton(onClick = { extraBuildingCurrentLevel = (current + 1).coerceAtMost(maxLevel); extraBuildingTargetLevel = extraBuildingTargetLevel.coerceAtLeast(extraBuildingCurrentLevel) }, enabled = current < maxLevel) { Text("+") }
                                    }
                                }
                                Column(Modifier.weight(1f)) {
                                    Text(labels[3], style = MaterialTheme.typography.labelSmall)
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        TextButton(onClick = { extraBuildingTargetLevel = (target - 1).coerceAtLeast(current) }, enabled = target > current) { Text("−") }
                                        Text(target.toString(), fontWeight = FontWeight.Bold)
                                        TextButton(onClick = { extraBuildingTargetLevel = (target + 1).coerceAtMost(maxLevel) }, enabled = target < maxLevel) { Text("+") }
                                    }
                                }
                            }
                            if (planComplete) {
                                Text(labels[4], fontWeight = FontWeight.Bold)
                            } else {
                                val missingLabel = when (currentLang) {
                                    AppLanguage.FR -> "Calcul bloqué : données manquantes pour les niveaux"
                                    AppLanguage.EN -> "Calculation blocked: missing data for levels"
                                    AppLanguage.DE -> "Berechnung blockiert: fehlende Daten für Level"
                                    AppLanguage.TR -> "Hesaplama durduruldu: eksik seviyeler"
                                    AppLanguage.RU -> "Расчёт остановлен: нет данных для уровней"
                                    AppLanguage.ZH -> "计算已暂停：以下等级缺少数据"
                                    AppLanguage.IT -> "Calcolo bloccato: dati mancanti per i livelli"
                                }
                                Text(missingLabel + " " + missingLevels.joinToString(), color = Color(0xFFFBBF24), fontWeight = FontWeight.SemiBold)
                            }
                            if (planComplete) listOf("food", "wood", "steel", "gasoline", "gold").forEach { resourceId ->
                                costsByResource[resourceId]?.let { amount ->
                                    val resourceName = when (resourceId) {
                                        "food" -> when (currentLang) { AppLanguage.FR -> "Nourriture"; AppLanguage.EN -> "Food"; AppLanguage.DE -> "Nahrung"; AppLanguage.TR -> "Yiyecek"; AppLanguage.RU -> "Еда"; AppLanguage.ZH -> "食物"; AppLanguage.IT -> "Cibo" }
                                        "wood" -> when (currentLang) { AppLanguage.FR -> "Bois"; AppLanguage.EN -> "Wood"; AppLanguage.DE -> "Holz"; AppLanguage.TR -> "Odun"; AppLanguage.RU -> "Дерево"; AppLanguage.ZH -> "木材"; AppLanguage.IT -> "Legno" }
                                        "steel" -> when (currentLang) { AppLanguage.FR -> "Acier"; AppLanguage.EN -> "Steel"; AppLanguage.DE -> "Stahl"; AppLanguage.TR -> "Çelik"; AppLanguage.RU -> "Сталь"; AppLanguage.ZH -> "钢材"; AppLanguage.IT -> "Acciaio" }
                                        "gasoline" -> when (currentLang) { AppLanguage.FR -> "Essence"; AppLanguage.EN -> "Gasoline"; AppLanguage.DE -> "Benzin"; AppLanguage.TR -> "Benzin"; AppLanguage.RU -> "Бензин"; AppLanguage.ZH -> "汽油"; AppLanguage.IT -> "Benzina" }
                                        else -> when (currentLang) { AppLanguage.FR -> "Pièces"; AppLanguage.EN -> "Cash"; AppLanguage.DE -> "Cash"; AppLanguage.TR -> "Nakit"; AppLanguage.RU -> "Наличные"; AppLanguage.ZH -> "现金"; AppLanguage.IT -> "Contanti" }
                                    }
                                    Text(resourceName + " : " + formatCompactFr(amount))
                                }
                            }
                            if (planComplete) Text(labels[5] + " : " + duration)
                            if (planComplete) rows.flatMap { it.prerequisiteNotes }.distinct().takeIf { it.isNotEmpty() }?.let {
                                Text(labels[6] + " : " + it.joinToString(), style = MaterialTheme.typography.bodySmall)
                            }
                            Text(labels[7], style = MaterialTheme.typography.bodySmall, color = Color(0xFFFBBF24))
                        }
                    }
                }

            ResourceSubTab.FORTICLAD -> {
                val buildingCosts = ForticladCostCatalog.buildings.mapIndexed { index, building ->
                    Triple(building.buildingId, forticladBuildingNames[index], building.stages)
                }
                val computed = buildingCosts.map { (id, name, costs) ->
                    val progress = forticladBuildings[id] ?: ForticladBuildingProgress(
                        level = forticladLevel.coerceIn(0, 10),
                        completedStages = 0,
                        targetLevel = (forticladLevel + 1).coerceIn(1, 10)
                    )
                    val normalized = normalizeForticladBuildingProgress(progress)
                    val currentLevel = normalized.level
                    val target = normalized.targetLevel
                    var fc = 0L
                    var afc = 0L
                    for (level in (currentLevel + 1)..target) {
                        val cost = costs[level - 1]
                        val stages = if (level == currentLevel + 1) 5 - normalized.completedStages else 5
                        fc += cost.first.toLong() * stages
                        afc += cost.second.toLong() * stages
                    }
                    Triple(name, normalized, fc to afc)
                }
                val totalFc = computed.sumOf { it.third.first }
                val totalAfc = computed.sumOf { it.third.second }
                val ownedFc = resolveUniqueConfirmedResourceQuantity(resources) {
                    it.nom.contains("forticlad", true) && it.nom.contains("core", true) && !it.nom.contains("advanced", true)
                }
                val ownedAfc = resolveUniqueConfirmedResourceQuantity(resources) {
                    it.nom.contains("forticlad", true) &&
                        (it.nom.contains("advanced", true) || it.nom.contains("avancé", true))
                }
                item {
                    NordicPanelCard(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(forticladCostLabels[0], fontWeight = FontWeight.SemiBold)
                            Text(
                                forticladCostLabels[1],
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text("${forticladCostLabels[12]} : FC ${formatCompactFr(totalFc)} · AFC ${formatCompactFr(totalAfc)}", fontWeight = FontWeight.Bold)
                            computed.forEachIndexed { index, (name, progress, cost) ->
                                val id = buildingCosts[index].first
                                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(name, fontWeight = FontWeight.SemiBold)
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(forticladCostLabels[2], style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
                                            TextButton(onClick = {
                                                val level = (progress.level - 1).coerceAtLeast(0)
                                                onForticladBuildingsChange(forticladBuildings + (id to progress.copy(level = level, completedStages = 0, targetLevel = (level + 1).coerceAtMost(10))))
                                            }, enabled = progress.level > 0) { Text("−") }
                                            Text(if (progress.level == 0) forticladCostLabels[11] else "FC ${progress.level}", fontWeight = FontWeight.Medium)
                                            TextButton(onClick = {
                                                val level = (progress.level + 1).coerceAtMost(10)
                                                onForticladBuildingsChange(forticladBuildings + (id to progress.copy(level = level, completedStages = 0, targetLevel = (level + 1).coerceAtMost(10))))
                                                if (id == "warden_office") onForticladLevelChange(level)
                                            }, enabled = progress.level < 10) { Text("+") }
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(forticladCostLabels[3], style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
                                            TextButton(onClick = {
                                                onForticladBuildingsChange(forticladBuildings + (id to progress.copy(completedStages = (progress.completedStages - 1).coerceAtLeast(0))))
                                            }, enabled = progress.completedStages > 0) { Text("−") }
                                            Text("${progress.completedStages}/5")
                                            TextButton(onClick = {
                                                onForticladBuildingsChange(forticladBuildings + (id to progress.copy(completedStages = (progress.completedStages + 1).coerceAtMost(4))))
                                            }, enabled = progress.completedStages < 4) { Text("+") }
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(forticladCostLabels[4], style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
                                            TextButton(onClick = {
                                                onForticladBuildingsChange(forticladBuildings + (id to progress.copy(targetLevel = (progress.targetLevel - 1).coerceAtLeast(progress.level + 1))))
                                            }, enabled = progress.targetLevel > progress.level + 1) { Text("−") }
                                            Text("FC ${progress.targetLevel}")
                                            TextButton(onClick = {
                                                onForticladBuildingsChange(forticladBuildings + (id to progress.copy(targetLevel = (progress.targetLevel + 1).coerceAtMost(10))))
                                            }, enabled = progress.targetLevel < 10) { Text("+") }
                                        }
                                        Text("${forticladCostLabels[5]} : FC ${formatCompactFr(cost.first)} · AFC ${formatCompactFr(cost.second)}", style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                            Text(
                                "${forticladCostLabels[6]} : FC ${ownedFc?.let(::formatCompactFr) ?: forticladCostLabels[7]} · AFC ${ownedAfc?.let(::formatCompactFr) ?: forticladCostLabels[7]}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                "${forticladCostLabels[8]} : FC ${ownedFc?.let { (totalFc - it).coerceAtLeast(0L) }?.let(::formatCompactFr) ?: "—"} · AFC ${ownedAfc?.let { (totalAfc - it).coerceAtLeast(0L) }?.let(::formatCompactFr) ?: "—"}",
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                forticladCostLabels[9],
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(forticladCostLabels[10], style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            ResourceSubTab.FORTICLAD_LAB -> {
                val troopLabels = listOf("shieldbearer" to forticladLabLabels[2], "bomber" to forticladLabLabels[3], "shooter" to forticladLabLabels[4])
                val labProgress = forticladLabProgress[selectedLabTroop] ?: ForticladLabProgress()
                val remaining = remainingLabCost(labProgress)
                val allRemaining = troopLabels.sumOf { (id, _) ->
                    remainingLabCost(forticladLabProgress[id] ?: ForticladLabProgress())
                }
                fun saveLabProgress(updated: ForticladLabProgress) {
                    onForticladLabProgressChange(forticladLabProgress + (selectedLabTroop to updated))
                }
                item {
                    NordicPanelCard(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(forticladLabLabels[0], fontWeight = FontWeight.Bold)
                            Text(forticladLabLabels[1], style = MaterialTheme.typography.bodySmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                troopLabels.forEach { (id, label) ->
                                    FilterChip(selected = selectedLabTroop == id, onClick = { selectedLabTroop = id }, label = { Text(label, maxLines = 1) })
                                }
                            }
                            Text("${forticladLabLabels[5]} ${troopLabels.first { it.first == selectedLabTroop }.second} : ${"%,d".format(remaining)} ${forticladLabLabels[21]}", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            Text(forticladLabLabels[6], style = MaterialTheme.typography.bodySmall)
                            Text(forticladLabLabels[7], fontWeight = FontWeight.SemiBold)
                            OutlinedTextField(value = labProgress.tier1.toString(), onValueChange = { saveLabProgress(labProgress.copy(tier1 = (it.toIntOrNull() ?: 0).coerceIn(0, 5))) }, label = { Text(forticladLabLabels[8]) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            Text(forticladLabLabels[9], fontWeight = FontWeight.SemiBold)
                            labProgress.tier2.forEachIndexed { index, level ->
                                OutlinedTextField(value = level.toString(), onValueChange = { value -> saveLabProgress(labProgress.copy(tier2 = labProgress.tier2.toMutableList().also { it[index] = (value.toIntOrNull() ?: 0).coerceIn(0, 10) })) }, label = { Text("${forticladLabLabels[10]} ${index + 1} / 10") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            }
                            Text(forticladLabLabels[11], fontWeight = FontWeight.SemiBold)
                            OutlinedTextField(value = labProgress.tier3.toString(), onValueChange = { saveLabProgress(labProgress.copy(tier3 = (it.toIntOrNull() ?: 0).coerceIn(0, 12))) }, label = { Text(forticladLabLabels[12]) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = labProgress.tier4, onCheckedChange = { saveLabProgress(labProgress.copy(tier4 = it)) })
                                Column {
                                    Text(forticladLabLabels[13])
                                    Text(forticladLabLabels[14], style = MaterialTheme.typography.bodySmall)
                                }
                            }
                            Text(forticladLabLabels[15], fontWeight = FontWeight.SemiBold)
                            labProgress.tier5.forEachIndexed { index, level ->
                                OutlinedTextField(value = level.toString(), onValueChange = { value -> saveLabProgress(labProgress.copy(tier5 = labProgress.tier5.toMutableList().also { it[index] = (value.toIntOrNull() ?: 0).coerceIn(0, 10) })) }, label = { Text("${forticladLabLabels[16]} ${index + 1} / 10") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            }
                            Divider()
                            Text("${forticladLabLabels[17]} : ${"%,d".format(remaining)} ${forticladLabLabels[21]}", fontWeight = FontWeight.Bold)
                            Text("${forticladLabLabels[18]} : ${"%,d".format(allRemaining)} ${forticladLabLabels[21]}", style = MaterialTheme.typography.bodySmall)
                            Text(forticladLabLabels[19], style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(forticladLabLabels[20], style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            ResourceSubTab.HEROS_OBJETS -> {
                val shardCosts = mapOf(1 to 20, 2 to 40, 3 to 115, 4 to 300, 5 to 600)
                val unlockCost = if (starFrom == 0) 10 else 0
                val totalShards = unlockCost + ((starFrom + 1)..starTo).sumOf { shardCosts[it] ?: 0 }
                val owned = ownedShardsText.toIntOrNull() ?: 0
                val missing = (totalShards - owned).coerceAtLeast(0)

                val wisdomMap = mapOf(1 to 10, 2 to 50, 3 to 90, 4 to 160, 5 to 270, 6 to 380)
                val knowledgeMap = mapOf(1 to 10, 2 to 60, 3 to 110, 4 to 200, 5 to 330, 6 to 460)
                val totalWisdom = ((tomeFrom + 1)..tomeTo).sumOf { wisdomMap[it] ?: 0 }
                val totalKnowledge = ((tomeFrom + 1)..tomeTo).sumOf { knowledgeMap[it] ?: 0 }

                item {
                    NordicPanelCard(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(when (currentLang) { AppLanguage.FR -> "Éclats de héros ($starFrom★ → $starTo★)"; AppLanguage.EN -> "Hero shards ($starFrom★ → $starTo★)"; AppLanguage.IT -> "Frammenti eroe ($starFrom★ → $starTo★)"; AppLanguage.DE -> "Heldenfragmente ($starFrom★ → $starTo★)"; AppLanguage.RU -> "Осколки героев ($starFrom★ → $starTo★)"; AppLanguage.TR -> "Kahraman parçaları ($starFrom★ → $starTo★)"; AppLanguage.ZH -> "英雄碎片（$starFrom★ → $starTo★）" }, fontWeight = FontWeight.SemiBold)
                            Text(when (currentLang) { AppLanguage.FR -> "Total 1★→5★ : 1 075 éclats (+10 recrutement). Seuil 4★ recommandé : 475 éclats."; AppLanguage.EN -> "Total 1★→5★: 1,075 shards (+10 to recruit). Recommended 4★ threshold: 475 shards."; AppLanguage.IT -> "Totale da 1★ a 5★: 1.075 frammenti (+10 per il reclutamento). Soglia consigliata per 4★: 475 frammenti."; AppLanguage.DE -> "Gesamt 1★→5★: 1.075 Fragmente (+10 zur Rekrutierung). Empfohlener Wert für 4★: 475."; AppLanguage.RU -> "Всего от 1★ до 5★: 1 075 осколков (+10 для найма). Рекомендуемый порог 4★: 475."; AppLanguage.TR -> "1★→5★ toplam: 1.075 parça (+10 işe alım). Önerilen 4★ eşiği: 475 parça."; AppLanguage.ZH -> "1★至5★共需1,075碎片（另加10个招募）。建议达到4★：475碎片。" })
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = {
                                    starFrom = (starFrom + 1) % 5
                                    if (starTo <= starFrom) starTo = starFrom + 1
                                }) { Text(when (currentLang) { AppLanguage.FR -> "Départ : $starFrom★"; AppLanguage.EN -> "From: $starFrom★"; AppLanguage.IT -> "Da: $starFrom★"; AppLanguage.DE -> "Von: $starFrom★"; AppLanguage.RU -> "От: $starFrom★"; AppLanguage.TR -> "Başlangıç: $starFrom★"; AppLanguage.ZH -> "起始：$starFrom★" }) }
                                Button(onClick = {
                                    starTo = if (starTo >= 5) starFrom + 1 else starTo + 1
                                }) { Text(when (currentLang) { AppLanguage.FR -> "Cible : $starTo★"; AppLanguage.EN -> "Target: $starTo★"; AppLanguage.IT -> "Obiettivo: $starTo★"; AppLanguage.DE -> "Ziel: $starTo★"; AppLanguage.RU -> "Цель: $starTo★"; AppLanguage.TR -> "Hedef: $starTo★"; AppLanguage.ZH -> "目标：$starTo★" }) }
                            }
                            OutlinedTextField(
                                value = ownedShardsText,
                                onValueChange = { ownedShardsText = it.filter { ch -> ch.isDigit() } },
                                label = { Text(when (currentLang) { AppLanguage.FR -> "Éclats en stock"; AppLanguage.EN -> "Shards owned"; AppLanguage.IT -> "Frammenti disponibili"; AppLanguage.DE -> "Vorhandene Fragmente"; AppLanguage.RU -> "Осколки в наличии"; AppLanguage.TR -> "Mevcut parçalar"; AppLanguage.ZH -> "已有碎片" }) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text(when (currentLang) { AppLanguage.FR -> "Requis : $totalShards éclats · Manquants : $missing"; AppLanguage.EN -> "Required: $totalShards shards · Missing: $missing"; AppLanguage.IT -> "Richiesti: $totalShards frammenti · Mancanti: $missing"; AppLanguage.DE -> "Benötigt: $totalShards Fragmente · Fehlend: $missing"; AppLanguage.RU -> "Требуется: $totalShards · Не хватает: $missing"; AppLanguage.TR -> "Gerekli: $totalShards parça · Eksik: $missing"; AppLanguage.ZH -> "需要：${totalShards}个碎片 · 缺少：$missing" }, fontWeight = FontWeight.Medium)
                        }
                    }
                }
                item {
                    NordicPanelCard(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(when (currentLang) { AppLanguage.FR -> "Tomes de troupes (Niv. $tomeFrom → $tomeTo)"; AppLanguage.EN -> "Troop tomes (Lv. $tomeFrom → $tomeTo)"; AppLanguage.IT -> "Manuali delle truppe (liv. $tomeFrom → $tomeTo)"; AppLanguage.DE -> "Truppenbücher (Lvl. $tomeFrom → $tomeTo)"; AppLanguage.RU -> "Фолианты войск (ур. $tomeFrom → $tomeTo)"; AppLanguage.TR -> "Birlik tomarları (Sv. $tomeFrom → $tomeTo)"; AppLanguage.ZH -> "部队典籍（等级 $tomeFrom → $tomeTo）" }, fontWeight = FontWeight.SemiBold)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = {
                                    tomeFrom = (tomeFrom + 1) % 6
                                    if (tomeTo <= tomeFrom) tomeTo = tomeFrom + 1
                                }) { Text(when (currentLang) { AppLanguage.FR -> "De : $tomeFrom"; AppLanguage.EN -> "From: $tomeFrom"; AppLanguage.IT -> "Da: $tomeFrom"; AppLanguage.DE -> "Von: $tomeFrom"; AppLanguage.RU -> "От: $tomeFrom"; AppLanguage.TR -> "Başlangıç: $tomeFrom"; AppLanguage.ZH -> "起始：$tomeFrom" }) }
                                Button(onClick = {
                                    tomeTo = if (tomeTo >= 6) tomeFrom + 1 else tomeTo + 1
                                }) { Text(when (currentLang) { AppLanguage.FR -> "À : $tomeTo"; AppLanguage.EN -> "To: $tomeTo"; AppLanguage.IT -> "A: $tomeTo"; AppLanguage.DE -> "Bis: $tomeTo"; AppLanguage.RU -> "До: $tomeTo"; AppLanguage.TR -> "Bitiş: $tomeTo"; AppLanguage.ZH -> "目标：$tomeTo" }) }
                            }
                            Text(when (currentLang) { AppLanguage.FR -> "Seal of Wisdom : $totalWisdom"; AppLanguage.EN -> "Seal of Wisdom: $totalWisdom"; AppLanguage.IT -> "Sigillo della saggezza: $totalWisdom"; AppLanguage.DE -> "Siegel der Weisheit: $totalWisdom"; AppLanguage.RU -> "Печать мудрости: $totalWisdom"; AppLanguage.TR -> "Bilgelik Mührü: $totalWisdom"; AppLanguage.ZH -> "智慧印记：$totalWisdom" })
                            Text(when (currentLang) { AppLanguage.FR -> "Seal of Knowledge : $totalKnowledge"; AppLanguage.EN -> "Seal of Knowledge: $totalKnowledge"; AppLanguage.IT -> "Sigillo della conoscenza: $totalKnowledge"; AppLanguage.DE -> "Siegel des Wissens: $totalKnowledge"; AppLanguage.RU -> "Печать знаний: $totalKnowledge"; AppLanguage.TR -> "Bilgi Mührü: $totalKnowledge"; AppLanguage.ZH -> "知识印记：$totalKnowledge" })
                            Text(
                                when (currentLang) {
                                    AppLanguage.FR -> "À prévoir séparément : Mystery Tomes à partir du palier 12→13. Les livres de compétences héros (Arrest & War Skill Books) dépendent de la rareté et ne sont pas inclus dans ce calcul."
                                    AppLanguage.EN -> "Plan separately: Mystery Tomes are required from tier 12→13. Hero skill books (Arrest & War Skill Books) depend on rarity and are not included in this calculation."
                                    AppLanguage.DE -> "Separat einplanen: Mystery Tomes werden ab Stufe 12→13 benötigt. Helden-Fähigkeitsbücher (Arrest & War Skill Books) hängen von der Seltenheit ab und sind in dieser Berechnung nicht enthalten."
                                    AppLanguage.IT -> "Da pianificare separatamente: i Mystery Tomes servono dal livello 12→13. I libri abilità eroe (Arrest & War Skill Books) dipendono dalla rarità e non sono inclusi in questo calcolo."
                                    AppLanguage.RU -> "Учитывайте отдельно: Mystery Tomes требуются начиная с уровня 12→13. Книги навыков героев (Arrest & War Skill Books) зависят от редкости и не входят в этот расчёт."
                                    AppLanguage.TR -> "Ayrı planlayın: Mystery Tomes, 12→13. seviyeden itibaren gerekir. Kahraman yetenek kitapları (Arrest & War Skill Books) nadirliğe bağlıdır ve bu hesaba dahil değildir."
                                    AppLanguage.ZH -> "需另行准备：从12→13级开始需要 Mystery Tomes。英雄技能书（Arrest & War Skill Books）取决于稀有度，不包含在此计算中。"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            ResourceSubTab.EVENEMENTS -> {
                item {
                    NordicPanelCard(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(eventJournalLabels[0], fontWeight = FontWeight.Bold)
                            Text(eventJournalLabels[1], style = MaterialTheme.typography.bodySmall)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(AdviceMode.entries) { event ->
                                    FilterChip(
                                        selected = selectedTrackedEvent == event,
                                        onClick = { selectedTrackedEvent = event },
                                        label = { Text(event.titleFor(currentLang), maxLines = 1) }
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = eventDateInput,
                                onValueChange = { eventDateInput = it },
                                label = { Text(eventJournalLabels[2]) },
                                supportingText = {
                                    Text(
                                        when (currentLang) {
                                            AppLanguage.FR -> if (isValidEventJournalDate(eventDateInput)) "Date valide" else "Format requis : AAAA-MM-JJ (ex. 2026-12-15)"
                                            AppLanguage.IT -> if (isValidEventJournalDate(eventDateInput)) "Data valida" else "Formato richiesto: AAAA-MM-GG (es. 2026-12-15)"
                                            AppLanguage.EN -> if (isValidEventJournalDate(eventDateInput)) "Valid date" else "Required format: YYYY-MM-DD (e.g. 2026-12-15)"
                                            AppLanguage.DE -> if (isValidEventJournalDate(eventDateInput)) "Gültiges Datum" else "Erforderliches Format: JJJJ-MM-TT (z. B. 2026-12-15)"
                                            AppLanguage.TR -> if (isValidEventJournalDate(eventDateInput)) "Geçerli tarih" else "Gerekli biçim: YYYY-AA-GG (ör. 2026-12-15)"
                                            AppLanguage.RU -> if (isValidEventJournalDate(eventDateInput)) "Дата указана верно" else "Формат: ГГГГ-ММ-ДД (например, 2026-12-15)"
                                            AppLanguage.ZH -> if (isValidEventJournalDate(eventDateInput)) "日期有效" else "格式要求：年-月-日（例如 2026-12-15）"
                                        }
                                    )
                                },
                                isError = eventDateInput.isNotBlank() && !isValidEventJournalDate(eventDateInput),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(value = eventScoreInput, onValueChange = { eventScoreInput = it }, label = { Text(eventJournalLabels[3]) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = eventNotesInput, onValueChange = { eventNotesInput = it }, label = { Text(eventJournalLabels[4]) }, minLines = 3, modifier = Modifier.fillMaxWidth())
                            Button(
                                enabled = isValidEventJournalDate(eventDateInput) &&
                                    (eventScoreInput.isNotBlank() || eventNotesInput.isNotBlank() || eventDateInput.isNotBlank()),
                                onClick = {
                                    if (!isValidEventJournalDate(eventDateInput)) return@Button
                                    val now = Instant.now().toString()
                                    val eventId = selectedTrackedEvent.name
                                    val existing = eventRecords.firstOrNull { it.eventId == eventId && it.date == eventDateInput.trim() }
                                    val record = EventProgressRecord(
                                        id = existing?.id ?: UUID.randomUUID().toString(),
                                        eventId = eventId,
                                        eventName = selectedTrackedEvent.titleFor(currentLang),
                                        date = eventDateInput.trim(),
                                        score = eventScoreInput.trim(),
                                        notes = eventNotesInput.trim(),
                                        updatedAtIso = now
                                    )
                                    onSaveEventRecords((eventRecords.filterNot { it.id == record.id } + record).sortedByDescending { it.updatedAtIso })
                                    eventDateInput = ""
                                    eventScoreInput = ""
                                    eventNotesInput = ""
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text(eventJournalLabels[5]) }
                        }
                    }
                }
                if (eventRecords.isEmpty()) {
                    item { Text(eventJournalLabels[6], style = MaterialTheme.typography.bodySmall) }
                } else {
                    items(eventRecords.sortedByDescending { it.updatedAtIso }, key = { it.id }) { record ->
                        NordicPanelCard(modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(record.eventName, fontWeight = FontWeight.SemiBold)
                                Text(listOf(record.date, record.score).filter { it.isNotBlank() }.joinToString(" · "), style = MaterialTheme.typography.bodySmall)
                                if (record.notes.isNotBlank()) Text(record.notes, style = MaterialTheme.typography.bodySmall)
                                TextButton(onClick = { onSaveEventRecords(eventRecords.filterNot { it.id == record.id }) }) { Text(eventJournalLabels[7]) }
                            }
                        }
                    }
                }
            }
            ResourceSubTab.ROUTINE -> {
                if (routineLoadFailed) {
                    item {
                        Text(
                            routineLabels[0],
                            color = Color(0xFFFBBF24),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
                item {
                    Button(
                        onClick = {
                            routineItems = startEnabledRoutinesWithoutActiveTimers(
                                routineItems,
                                System.currentTimeMillis()
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            when (currentLang) {
                                AppLanguage.FR -> "Démarrer tous les cycles actifs"
                                AppLanguage.TR -> "Aktif Tüm Döngüleri Başlat"
                                AppLanguage.RU -> "Запустить все активные циклы"
                                AppLanguage.ZH -> "启动所有已启用计时器"
                                AppLanguage.DE -> "Alle aktiven Zyklen starten"
                                AppLanguage.IT -> "Avvia tutti i cicli attivi"
                                AppLanguage.EN -> "Start All Active Cycles"
                            }
                        )
                    }
                }
                items(routineItems) { task ->
                    val isPaused = !task.enabled
                    val rem = if (task.enabled) {
                        task.endsAtMs?.minus(nowMs)
                    } else {
                        task.pausedRemainingMs
                    }
                    val isDue = task.enabled && rem != null && rem <= 0L
                    NordicPanelCard(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(task.title, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                Switch(
                                    checked = task.enabled,
                                    onCheckedChange = { checked ->
                                        val now = System.currentTimeMillis()
                                        routineItems = routineItems.map { item ->
                                            if (item.id != task.id) return@map item
                                            if (!checked) {
                                                val frozen = item.endsAtMs?.minus(now)?.coerceAtLeast(0L)
                                                    ?: item.pausedRemainingMs
                                                item.copy(
                                                    enabled = false,
                                                    endsAtMs = null,
                                                    pausedRemainingMs = frozen
                                                )
                                            } else {
                                                val resumedEndsAt = item.pausedRemainingMs?.let { now + it }
                                                item.copy(
                                                    enabled = true,
                                                    endsAtMs = resumedEndsAt,
                                                    pausedRemainingMs = null
                                                )
                                            }
                                        }
                                    }
                                )
                            }
                            Text(task.subtitle, style = MaterialTheme.typography.bodySmall)
                            val customText = task.durationInput
                            val parsedCustomMinutes = customText.toIntOrNull()
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = customText,
                                    onValueChange = { value ->
                                        routineItems = routineItems.map { item ->
                                            if (item.id == task.id) item.copy(durationInput = value.filter { it.isDigit() }.take(5)) else item
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                    label = { Text(routineLabels[1]) },
                                    singleLine = true
                                )
                                Button(
                                    enabled = parsedCustomMinutes != null && parsedCustomMinutes in 1..10080,
                                    onClick = {
                                        val minutes = parsedCustomMinutes ?: return@Button
                                        val base = System.currentTimeMillis()
                                        routineItems = routineItems.map {
                                            if (it.id == task.id) {
                                                it.copy(
                                                    minutes = minutes,
                                                    enabled = true,
                                                    endsAtMs = base + minutes * 60_000L,
                                                    pausedRemainingMs = null
                                                )
                                            } else it
                                        }
                                    }
                                ) {
                                    Text(routineLabels[2])
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val labelTime = when {
                                    isDue -> routineLabels[3]
                                    isPaused && rem != null -> {
                                        val sec = (rem / 1000L).coerceAtLeast(0L)
                                        String.format("%02d:%02d:%02d · ${routineLabels[4]}", sec / 3600, (sec % 3600) / 60, sec % 60)
                                    }
                                    rem != null -> {
                                        val sec = (rem / 1000L).coerceAtLeast(0L)
                                        String.format("%02d:%02d:%02d", sec / 3600, (sec % 3600) / 60, sec % 60)
                                    }
                                    else -> "${task.minutes / 60}h (${task.minutes} min)"
                                }
                                Text(
                                    labelTime,
                                    fontWeight = FontWeight.Bold,
                                    color = when {
                                        isDue -> Color(0xFF34D399)
                                        isPaused -> Color(0xFF94A3B8)
                                        else -> Color(0xFFF59E0B)
                                    }
                                )
                                Button(onClick = {
                                    val base = System.currentTimeMillis()
                                    routineItems = routineItems.map {
                                        if (it.id == task.id) {
                                            it.copy(
                                                enabled = true,
                                                endsAtMs = base + it.minutes * 60_000L,
                                                pausedRemainingMs = null
                                            )
                                        } else {
                                            it
                                        }
                                    }
                                }) {
                                    Text("${routineLabels[2]} ${task.minutes / 60}h")
                                }
                            }
                        }
                    }
                }
            }

            ResourceSubTab.PREPA_SVS -> {
                item {
                    NordicPanelCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(when (currentLang) { AppLanguage.FR -> "Préparation SvS"; AppLanguage.TR -> "SvS Hazırlığı"; AppLanguage.RU -> "Подготовка к SvS"; AppLanguage.ZH -> "SvS 备战"; AppLanguage.DE -> "SvS-Vorbereitung"; AppLanguage.EN -> "SvS Preparation"; AppLanguage.IT -> "Preparazione SvS" }, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text(when (currentLang) { AppLanguage.FR -> "Coche les préparatifs au fur et à mesure. Ton avancement est conservé sur cet appareil."; AppLanguage.TR -> "Hazırlıkları tamamladıkça işaretle. İlerlemen bu cihazda saklanır."; AppLanguage.RU -> "Отмечайте выполненные пункты. Прогресс сохраняется на этом устройстве."; AppLanguage.ZH -> "逐项勾选准备事项。进度保存在此设备上。"; AppLanguage.DE -> "Markiere erledigte Vorbereitungen. Dein Fortschritt wird auf diesem Gerät gespeichert."; AppLanguage.EN -> "Check off preparations as you complete them. Your progress is saved on this device."; AppLanguage.IT -> "Spunta le preparazioni man mano che le completi. I progressi vengono salvati su questo dispositivo." }, style = MaterialTheme.typography.bodySmall)
                            svsChecklistLabels.forEachIndexed { index, label ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(
                                        checked = svsPreparationChecks.getOrElse(index) { false },
                                        onCheckedChange = { checked ->
                                            onSvsPreparationChecksChange(
                                                svsPreparationChecks
                                                    .take(svsChecklistLabels.size)
                                                    .toMutableList()
                                                    .apply {
                                                        while (size < svsChecklistLabels.size) add(false)
                                                        this[index] = checked
                                                    }
                                            )
                                        }
                                    )
                                    Text(label, modifier = Modifier.weight(1f))
                                }
                            }
                            Text(when (currentLang) { AppLanguage.FR -> "${svsPreparationChecks.take(svsChecklistLabels.size).count { it }} / ${svsChecklistLabels.size} préparatifs terminés"; AppLanguage.TR -> "${svsPreparationChecks.take(svsChecklistLabels.size).count { it }} / ${svsChecklistLabels.size} hazırlık tamamlandı"; AppLanguage.RU -> "Выполнено: ${svsPreparationChecks.take(svsChecklistLabels.size).count { it }} из ${svsChecklistLabels.size}"; AppLanguage.ZH -> "已完成 ${svsPreparationChecks.take(svsChecklistLabels.size).count { it }} / ${svsChecklistLabels.size} 项准备"; AppLanguage.DE -> "${svsPreparationChecks.take(svsChecklistLabels.size).count { it }} / ${svsChecklistLabels.size} Vorbereitungen erledigt"; AppLanguage.EN -> "${svsPreparationChecks.take(svsChecklistLabels.size).count { it }} / ${svsChecklistLabels.size} preparations completed"; AppLanguage.IT -> "${svsPreparationChecks.take(svsChecklistLabels.size).count { it }} / ${svsChecklistLabels.size} preparativi completati" }, fontWeight = FontWeight.SemiBold)
                            OutlinedButton(
                                onClick = {
                                    onSvsPreparationChecksChange(List(svsChecklistLabels.size) { false })
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text(when (currentLang) { AppLanguage.FR -> "Réinitialiser la préparation"; AppLanguage.TR -> "Hazırlığı sıfırla"; AppLanguage.RU -> "Сбросить подготовку"; AppLanguage.ZH -> "重置准备进度"; AppLanguage.DE -> "Vorbereitung zurücksetzen"; AppLanguage.EN -> "Reset preparation"; AppLanguage.IT -> "Reimposta preparazione" }) }
                        }
                    }
                }

                item {
                    val svsCalculatorLabels = when (currentLang) {
                        AppLanguage.FR -> listOf("Estimateur de points SvS", "Quantité", "Points par unité", "Objectif de points", "Total estimé", "Unités nécessaires pour l’objectif", "Saisis le barème officiel de l’événement : aucun taux n’est prérempli.", "Renseigne les valeurs pour afficher l’estimation.")
                        AppLanguage.EN -> listOf("SvS points estimator", "Quantity", "Points per unit", "Target points", "Estimated total", "Units needed for target", "Enter the event's official scoring rate; no rate is assumed.", "Enter values to display the estimate.")
                        AppLanguage.DE -> listOf("SvS-Punkteschätzer", "Menge", "Punkte pro Einheit", "Punkte-Ziel", "Geschätzte Gesamtpunktzahl", "Benötigte Einheiten für das Ziel", "Gib die offizielle Ereigniswertung ein; es wird kein Wert vorausgesetzt.", "Werte eingeben, um die Schätzung anzuzeigen.")
                        AppLanguage.TR -> listOf("SvS puan tahmin aracı", "Miktar", "Birim başına puan", "Puan hedefi", "Tahmini toplam", "Hedef için gereken birim", "Etkinliğin resmî puan oranını gir; varsayılan oran kullanılmaz.", "Tahmini görmek için değerleri gir.")
                        AppLanguage.RU -> listOf("Калькулятор очков SvS", "Количество", "Очков за единицу", "Цель по очкам", "Примерная сумма", "Единиц для достижения цели", "Введите официальный коэффициент события; значение не задано заранее.", "Введите значения для расчёта.")
                        AppLanguage.ZH -> listOf("SvS 积分估算器", "数量", "每单位积分", "目标积分", "预计总积分", "达到目标所需单位数", "请输入活动官方积分规则；不会预设积分倍率。", "输入数值以显示估算结果。")
                        AppLanguage.IT -> listOf("Stimatore punti SvS", "Quantità", "Punti per unità", "Obiettivo punti", "Totale stimato", "Unità necessarie per l’obiettivo", "Inserisci il punteggio ufficiale dell’evento; non viene presunto alcun valore.", "Inserisci i valori per visualizzare la stima.")
                    }
                    val quantity = svsQuantityInput.toLongOrNull() ?: 0L
                    val pointsPerUnit = svsPointsPerUnitInput.toLongOrNull() ?: 0L
                    val target = svsTargetPointsInput.toLongOrNull() ?: 0L
                    val validScoreInputs = quantity > 0L && pointsPerUnit > 0L
                    val estimatedPoints = SvSScoreCalculator.totalPoints(quantity, pointsPerUnit)
                    NordicPanelCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                            Text(svsCalculatorLabels[0], style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text(svsCalculatorLabels[6], style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            OutlinedTextField(
                                value = svsQuantityInput,
                                onValueChange = { svsQuantityInput = it.filter(Char::isDigit).take(18) },
                                label = { Text(svsCalculatorLabels[1]) },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true
                            )
                            OutlinedTextField(
                                value = svsPointsPerUnitInput,
                                onValueChange = { svsPointsPerUnitInput = it.filter(Char::isDigit).take(18) },
                                label = { Text(svsCalculatorLabels[2]) },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true
                            )
                            OutlinedTextField(
                                value = svsTargetPointsInput,
                                onValueChange = { svsTargetPointsInput = it.filter(Char::isDigit).take(18) },
                                label = { Text(svsCalculatorLabels[3]) },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true
                            )
                            if (validScoreInputs) {
                                Text("${svsCalculatorLabels[4]} : $estimatedPoints", fontWeight = FontWeight.SemiBold)
                                if (target > 0L) {
                                    Text("${svsCalculatorLabels[5]} : ${SvSScoreCalculator.unitsNeeded(target, pointsPerUnit)}", fontWeight = FontWeight.SemiBold)
                                }
                            } else {
                                Text(svsCalculatorLabels[7], style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }

                item {
                    val researchLabels = when (currentLang) {
                        AppLanguage.FR -> listOf("Synthèse des quatre arbres de recherche", "Logistique", "Économie", "Militaire", "Forticlad", "Puissance totale", "Coûts globaux publiés", "Durée de base", "Les coûts et durées ci-dessous sont des totaux d’arbre, pas des coûts par niveau. Ils ne permettent pas de calculer une progression partielle.", "Données vérifiées le 27/11/2026.")
                        AppLanguage.EN -> listOf("Four research trees overview", "Logistics", "Economy", "Military", "Forticlad", "Total power", "Published aggregate costs", "Base duration", "These are whole-tree totals, not per-level costs. They cannot calculate a partial progression plan.", "Data checked 2026-11-27.")
                        AppLanguage.DE -> listOf("Übersicht der vier Forschungsbäume", "Logistik", "Wirtschaft", "Militär", "Forticlad", "Gesamtmacht", "Veröffentlichte Gesamtkosten", "Basisdauer", "Dies sind Gesamtwerte des Forschungsbaums, keine Kosten pro Stufe. Ein Teilplan kann damit nicht berechnet werden.", "Daten geprüft am 27.11.2026.")
                        AppLanguage.TR -> listOf("Dört araştırma ağacının özeti", "Lojistik", "Ekonomi", "Askerî", "Forticlad", "Toplam güç", "Yayınlanan toplam maliyet", "Temel süre", "Bunlar ağaç toplamlarıdır, seviye başına maliyet değildir. Kısmi ilerleme planı hesaplanamaz.", "Veriler 27.11.2026 tarihinde kontrol edildi.")
                        AppLanguage.RU -> listOf("Обзор четырёх веток исследований", "Логистика", "Экономика", "Военная", "Forticlad", "Общая мощь", "Опубликованные общие затраты", "Базовое время", "Это итоговые значения всей ветки, а не стоимость отдельного уровня. Частичный план рассчитать нельзя.", "Данные проверены 27.11.2026.")
                        AppLanguage.ZH -> listOf("四大研究分支概览", "后勤", "经济", "军事", "Forticlad", "总战力", "已发布的总成本", "基础时间", "以下是整条研究分支的总计，并非单级成本，不能用于计算部分升级计划。", "数据核对日期：2026-11-27。")
                        AppLanguage.IT -> listOf("Panoramica dei quattro alberi di ricerca", "Logistica", "Economia", "Militare", "Forticlad", "Potenza totale", "Costi aggregati pubblicati", "Durata base", "Sono totali dell’intero albero, non costi per livello. Non consentono di calcolare un piano parziale.", "Dati verificati il 27/11/2026.")
                    }
                    val trees = listOf(ResearchTree.LOGISTICS, ResearchTree.ECONOMY, ResearchTree.MILITARY, ResearchTree.FORTICLAD)
                    NordicPanelCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(researchLabels[0], style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            trees.forEachIndexed { index, tree ->
                                val summary = ResearchCatalog.aggregateSummary(tree)
                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(researchLabels[index + 1], fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                                    Text("${researchLabels[5]} : ${summary.totalPower}")
                                    Text("${researchLabels[6]} : ${summary.costSummary}", style = MaterialTheme.typography.bodySmall)
                                    val days = summary.minimumDurationSeconds / 86400L
                                    val maxDays = summary.maximumDurationSeconds / 86400L
                                    Text(
                                        "${researchLabels[7]} : " + if (days == maxDays) "${days} j" else "${days}–${maxDays} j",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                if (index != trees.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            }
                            Text(researchLabels[8], style = MaterialTheme.typography.bodySmall, color = Color(0xFFFBBF24))
                            Text(researchLabels[9], style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            item {
                val troopLabels = when (currentLang) {
                    AppLanguage.FR -> listOf("Calculateur d’entraînement des troupes", "Type de troupe", "Palier", "Quantité à entraîner", "Porte-boucliers", "Bombardiers", "Tireurs", "Nourriture", "Bois", "Essence", "Acier", "Durée de base", "Déblocage requis", "Calcul basé sur les coûts par unité du catalogue. Hors bonus de vitesse et hors soins.", "Source communautaire LOJ Wiki · valeurs relevées le 26/11/2026.")
                    AppLanguage.EN -> listOf("Troop training calculator", "Troop type", "Tier", "Training quantity", "Shieldbearers", "Bombers", "Shooters", "Food", "Wood", "Gasoline", "Steel", "Base duration", "Unlock requirement", "Calculated from catalog unit costs. Excludes speed bonuses and healing.", "Community source: LOJ Wiki · values checked 2026-11-26.")
                    AppLanguage.DE -> listOf("Truppenausbildungsrechner", "Truppentyp", "Stufe", "Ausbildungsmenge", "Schildträger", "Bomber", "Schützen", "Nahrung", "Holz", "Benzin", "Stahl", "Basisdauer", "Freischaltbedingung", "Berechnung mit Stückkosten aus dem Katalog. Ohne Tempoboni und Heilung.", "Community-Quelle: LOJ Wiki · geprüft am 26.11.2026.")
                    AppLanguage.TR -> listOf("Birlik eğitim hesaplayıcısı", "Birlik türü", "Kademe", "Eğitim miktarı", "Kalkanlılar", "Bombacılar", "Nişancılar", "Yiyecek", "Odun", "Benzin", "Çelik", "Temel süre", "Açılma koşulu", "Katalog birim maliyetleri kullanılır. Hız bonusları ve iyileştirme hariçtir.", "Topluluk kaynağı: LOJ Wiki · 26.11.2026 tarihinde kontrol edildi.")
                    AppLanguage.RU -> listOf("Калькулятор обучения войск", "Тип войск", "Уровень", "Количество для обучения", "Щитоносцы", "Бомбардировщики", "Стрелки", "Еда", "Дерево", "Бензин", "Сталь", "Базовое время", "Требование для открытия", "Расчёт по каталогу стоимости одной единицы. Без бонусов скорости и лечения.", "Источник сообщества: LOJ Wiki · проверено 26.11.2026.")
                    AppLanguage.ZH -> listOf("部队训练计算器", "部队类型", "等级", "训练数量", "盾兵", "轰炸兵", "射手", "食物", "木材", "汽油", "钢材", "基础时长", "解锁条件", "按目录中的单兵成本计算，不含速度加成和治疗。", "社区来源：LOJ Wiki · 核对日期 2026-11-26。")
                    AppLanguage.IT -> listOf("Calcolatore addestramento truppe", "Tipo di truppa", "Livello", "Quantità da addestrare", "Portascudi", "Bombardieri", "Tiratori", "Cibo", "Legno", "Benzina", "Acciaio", "Durata base", "Requisito di sblocco", "Calcolo sui costi unitari del catalogo. Esclude bonus velocità e cure.", "Fonte community: LOJ Wiki · verificato il 26/11/2026.")
                }
                val troopPlan = TroopTrainingCatalog.calculate(
                    troopTrainingType,
                    troopTrainingTier,
                    troopTrainingQuantity.toLongOrNull() ?: 0L
                )
                val troopTypeName = when (troopTrainingType) {
                    TroopTrainingType.SHIELDBEARER -> troopLabels[4]
                    TroopTrainingType.BOMBER -> troopLabels[5]
                    TroopTrainingType.SHOOTER -> troopLabels[6]
                }
                val resourceLabels = listOf(troopLabels[7], troopLabels[8], troopLabels[9], troopLabels[10])
                val resourceKeys = listOf("food", "wood", "gasoline", "steel")
                val totalSeconds = troopPlan.totalDurationSeconds
                val durationText = if (totalSeconds == Long.MAX_VALUE) "—" else {
                    val days = totalSeconds / 86400L
                    val hours = (totalSeconds % 86400L) / 3600L
                    val minutes = (totalSeconds % 3600L) / 60L
                    val seconds = totalSeconds % 60L
                    listOfNotNull(
                        if (days > 0) "${days}j" else null,
                        if (hours > 0) "${hours}h" else null,
                        if (minutes > 0) "${minutes}min" else null,
                        if (seconds > 0 || totalSeconds == 0L) "${seconds}s" else null
                    ).joinToString(" ")
                }
                NordicPanelCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(troopLabels[0], style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(troopLabels[13], style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Box {
                            OutlinedButton(onClick = { troopTypeMenuExpanded = true }, modifier = Modifier.fillMaxWidth()) {
                                Text("${troopLabels[1]} : $troopTypeName")
                            }
                            DropdownMenu(expanded = troopTypeMenuExpanded, onDismissRequest = { troopTypeMenuExpanded = false }) {
                                TroopTrainingType.entries.forEach { type ->
                                    val label = when (type) {
                                        TroopTrainingType.SHIELDBEARER -> troopLabels[4]
                                        TroopTrainingType.BOMBER -> troopLabels[5]
                                        TroopTrainingType.SHOOTER -> troopLabels[6]
                                    }
                                    DropdownMenuItem(text = { Text(label) }, onClick = {
                                        troopTrainingType = type
                                        troopTypeMenuExpanded = false
                                    })
                                }
                            }
                        }
                        Box {
                            OutlinedButton(onClick = { troopTierMenuExpanded = true }, modifier = Modifier.fillMaxWidth()) {
                                Text("${troopLabels[2]} : T$troopTrainingTier")
                            }
                            DropdownMenu(expanded = troopTierMenuExpanded, onDismissRequest = { troopTierMenuExpanded = false }) {
                                (1..11).forEach { tier ->
                                    DropdownMenuItem(text = { Text("T$tier") }, onClick = {
                                        troopTrainingTier = tier
                                        troopTierMenuExpanded = false
                                    })
                                }
                            }
                        }
                        OutlinedTextField(
                            value = troopTrainingQuantity,
                            onValueChange = { troopTrainingQuantity = it.filter(Char::isDigit).take(18) },
                            label = { Text(troopLabels[3]) },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        Text(troopPlan.troopName, fontWeight = FontWeight.SemiBold)
                        resourceKeys.forEachIndexed { index, key ->
                            Text("${resourceLabels[index]} : ${troopPlan.requirements[key] ?: 0L}", fontWeight = FontWeight.Medium)
                        }
                        Text("${troopLabels[11]} : $durationText", fontWeight = FontWeight.SemiBold)
                        Text("${troopLabels[12]} : ${troopPlan.unlockRequirement}", style = MaterialTheme.typography.bodySmall)
                        Text(troopLabels[14], style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            item {
                val rallyLabels = when (currentLang) {
                    AppLanguage.FR -> listOf("Calculateur manuel de ratio de ralliement", "Capacité totale", "Boucliers (%)", "Bombardiers (%)", "Tireurs (%)", "Effectifs calculés", "Total des pourcentages", "Le ratio doit totaliser exactement 100 % et la capacité doit être positive.", "Boucliers", "Bombardiers", "Tireurs")
                    AppLanguage.EN -> listOf("Manual rally ratio calculator", "Total capacity", "Shieldbearers (%)", "Bombers (%)", "Shooters (%)", "Calculated troop counts", "Percentage total", "The ratio must total exactly 100% and capacity must be positive.", "Shieldbearers", "Bombers", "Shooters")
                    AppLanguage.DE -> listOf("Manueller Sammelverhältnis-Rechner", "Gesamtkapazität", "Schildträger (%)", "Bomber (%)", "Schützen (%)", "Berechnete Truppenzahlen", "Prozent-Summe", "Das Verhältnis muss genau 100 % ergeben und die Kapazität positiv sein.", "Schildträger", "Bomber", "Schützen")
                    AppLanguage.TR -> listOf("Manuel toplanma oranı hesaplayıcısı", "Toplam kapasite", "Kalkanlılar (%)", "Bombacılar (%)", "Nişancılar (%)", "Hesaplanan birlik sayıları", "Yüzde toplamı", "Oran tam olarak %100 olmalı ve kapasite pozitif olmalıdır.", "Kalkanlılar", "Bombacılar", "Nişancılar")
                    AppLanguage.RU -> listOf("Калькулятор состава сбора", "Общая вместимость", "Щитоносцы (%)", "Бомбардировщики (%)", "Стрелки (%)", "Рассчитанная численность", "Сумма процентов", "Сумма должна быть ровно 100 %, вместимость — положительной.", "Щитоносцы", "Бомбардировщики", "Стрелки")
                    AppLanguage.ZH -> listOf("集结比例计算器", "总容量", "盾兵（%）", "轰炸兵（%）", "射手（%）", "计算后的部队数量", "百分比总和", "比例总和必须正好为 100%，容量必须大于零。", "盾兵", "轰炸兵", "射手")
                    AppLanguage.IT -> listOf("Calcolatore manuale rapporto raduno", "Capacità totale", "Portascudi (%)", "Bombardieri (%)", "Tiratori (%)", "Quantità di truppe calcolate", "Totale percentuali", "Il rapporto deve essere esattamente 100% e la capacità deve essere positiva.", "Portascudi", "Bombardieri", "Tiratori")
                }
                val capacity = rallyCapacityInput.toLongOrNull()?.takeIf { it > 0L }
                val shield = rallyShieldPercent.toIntOrNull()
                val bomber = rallyBomberPercent.toIntOrNull()
                val shooter = rallyShooterPercent.toIntOrNull()
                val ratio = runCatching {
                    RallyTroopRatio(requireNotNull(shield), requireNotNull(bomber), requireNotNull(shooter))
                }.getOrNull()
                val allocation = if (capacity != null && ratio != null) calculateRallyTroopAllocation(capacity, ratio) else null
                val percentTotal = (shield ?: 0) + (bomber ?: 0) + (shooter ?: 0)
                NordicPanelCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        Text(rallyLabels[0], style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        OutlinedTextField(
                            value = rallyCapacityInput,
                            onValueChange = { rallyCapacityInput = it.filter(Char::isDigit).take(18) },
                            label = { Text(rallyLabels[1]) },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        OutlinedTextField(value = rallyShieldPercent, onValueChange = { rallyShieldPercent = it.filter(Char::isDigit).take(3) }, label = { Text(rallyLabels[2]) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                        OutlinedTextField(value = rallyBomberPercent, onValueChange = { rallyBomberPercent = it.filter(Char::isDigit).take(3) }, label = { Text(rallyLabels[3]) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                        OutlinedTextField(value = rallyShooterPercent, onValueChange = { rallyShooterPercent = it.filter(Char::isDigit).take(3) }, label = { Text(rallyLabels[4]) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                        Text("${rallyLabels[6]} : $percentTotal %", fontWeight = FontWeight.SemiBold, color = if (ratio != null && capacity != null) Color(0xFF34D399) else Color(0xFFFBBF24))
                        if (allocation != null) {
                            Text(rallyLabels[5], fontWeight = FontWeight.SemiBold)
                            Text("${rallyLabels[8]} : ${allocation.shield}")
                            Text("${rallyLabels[9]} : ${allocation.bomber}")
                            Text("${rallyLabels[10]} : ${allocation.shooter}")
                            Text("Total : ${allocation.total()}", fontWeight = FontWeight.Bold)
                        } else {
                            Text(rallyLabels[7], style = MaterialTheme.typography.bodySmall, color = Color(0xFFFBBF24))
                        }
                    }
                }
            }

            ResourceSubTab.COACH -> {
                item {
                    val coachHelp = when (currentLang) {
                        AppLanguage.FR -> "Le Coach conserve sa progression pour le profil actif. Les ressources reconnues sont synchronisées automatiquement ; une capture incertaine ne remplace pas une quantité confirmée. Renseigne ou vérifie les niveaux et objectifs proposés. Les coûts et prérequis de référence doivent toujours être confirmés dans le jeu."
                        AppLanguage.EN -> "The Coach keeps progression separately for the active profile. Recognized resources sync automatically; an uncertain capture does not overwrite a confirmed quantity. Enter or verify levels and targets. Reference costs and prerequisites should always be checked in game."
                        AppLanguage.DE -> "Der Coach speichert den Fortschritt getrennt für das aktive Profil. Erkannte Ressourcen werden automatisch synchronisiert; eine unsichere Erfassung überschreibt keine bestätigte Menge. Gib Stufen und Ziele ein oder überprüfe sie. Referenzkosten und Voraussetzungen müssen im Spiel geprüft werden."
                        AppLanguage.TR -> "Koç, ilerlemeyi etkin profil için ayrı saklar. Tanınan kaynaklar otomatik eşitlenir; belirsiz bir tarama onaylanmış miktarı değiştirmez. Seviyeleri ve hedefleri gir veya doğrula. Referans maliyetleri ve ön koşulları oyunda kontrol et."
                        AppLanguage.RU -> "Советник хранит прогресс отдельно для активного профиля. Распознанные ресурсы синхронизируются автоматически; неуверенное распознавание не заменяет подтверждённое количество. Введите или проверьте уровни и цели. Стоимость и требования необходимо проверять в игре."
                        AppLanguage.ZH -> "成长教练会为当前档案单独保存进度。已识别资源会自动同步；不确定的截图不会覆盖已确认数量。请填写或核对等级与目标。参考消耗和前置条件仍需在游戏中确认。"
                        AppLanguage.IT -> "Il Coach salva i progressi separatamente per il profilo attivo. Le risorse riconosciute si sincronizzano automaticamente; una lettura incerta non sovrascrive una quantità confermata. Inserisci o verifica livelli e obiettivi. Costi e prerequisiti di riferimento vanno sempre controllati nel gioco."
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = when (currentLang) {
                                AppLanguage.FR -> "À propos du Coach"
                                AppLanguage.EN -> "About the Coach"
                                AppLanguage.DE -> "Über den Coach"
                                AppLanguage.TR -> "Koç hakkında"
                                AppLanguage.RU -> "О советнике"
                                AppLanguage.ZH -> "关于成长教练"
                                AppLanguage.IT -> "Informazioni sul Coach"
                            },
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        IconButton(onClick = { showProgressionCoachHelp = true }) {
                            Icon(
                                imageVector = Icons.Outlined.Info,
                                contentDescription = when (currentLang) {
                                    AppLanguage.FR -> "Aide du Coach"
                                    AppLanguage.EN -> "Coach help"
                                    AppLanguage.DE -> "Coach-Hilfe"
                                    AppLanguage.TR -> "Koç yardımı"
                                    AppLanguage.RU -> "Справка советника"
                                    AppLanguage.ZH -> "成长教练帮助"
                                    AppLanguage.IT -> "Aiuto del Coach"
                                }
                            )
                        }
                    }
                    if (showProgressionCoachHelp) {
                        AlertDialog(
                            onDismissRequest = { showProgressionCoachHelp = false },
                            title = { Text(when (currentLang) {
                                AppLanguage.FR -> "Comment utiliser le Coach"
                                AppLanguage.EN -> "Using the Coach"
                                AppLanguage.DE -> "Den Coach verwenden"
                                AppLanguage.TR -> "Koç nasıl kullanılır"
                                AppLanguage.RU -> "Как пользоваться советником"
                                AppLanguage.ZH -> "如何使用成长教练"
                                AppLanguage.IT -> "Come usare il Coach"
                            }) },
                            text = { Text(coachHelp) },
                            confirmButton = {
                                TextButton(onClick = { showProgressionCoachHelp = false }) {
                                    Text(when (currentLang) {
                                        AppLanguage.FR -> "Compris"
                                        AppLanguage.EN -> "Got it"
                                        AppLanguage.DE -> "Verstanden"
                                        AppLanguage.TR -> "Anladım"
                                        AppLanguage.RU -> "Понятно"
                                        AppLanguage.ZH -> "知道了"
                                        AppLanguage.IT -> "Ho capito"
                                    })
                                }
                            }
                        )
                    }
                    // Bound the inner Coach list so it can scroll independently
                    // without giving a nested LazyColumn unbounded height.
                    Box(Modifier.fillMaxWidth().height(560.dp)) {
                        ProgressionCoachScreen(
                            profileId = profileId,
                            language = currentLang,
                            resources = resources
                        )
                    }
                }
            }
            ResourceSubTab.OBJECTIFS -> {
                val objectiveLabels = when (currentLang) {
                    AppLanguage.FR -> listOf("Mes objectifs", "Définis tes objectifs personnels. Ils restent enregistrés sur cet appareil.", "Objectif de puissance", "Objectif de troupes", "Objectif de ressources")
                    AppLanguage.TR -> listOf("Hedeflerim", "Kişisel hedeflerini belirle. Bu cihazda kaydedilirler.", "Güç hedefi", "Birlik hedefi", "Kaynak hedefi")
                    AppLanguage.RU -> listOf("Мои цели", "Задайте личные цели. Они сохраняются на этом устройстве.", "Цель по силе", "Цель по войскам", "Цель по ресурсам")
                    AppLanguage.ZH -> listOf("我的目标", "设定个人目标。目标保存在此设备上。", "战力目标", "部队目标", "资源目标")
                    AppLanguage.DE -> listOf("Meine Ziele", "Lege persönliche Ziele fest. Sie werden auf diesem Gerät gespeichert.", "Kraftziel", "Truppenziel", "Ressourcenziel")
                    AppLanguage.IT -> listOf("I miei obiettivi", "Definisci i tuoi obiettivi personali. Vengono salvati su questo dispositivo.", "Obiettivo potenza", "Obiettivo truppe", "Obiettivo risorse")
                    AppLanguage.EN -> listOf("My goals", "Set your personal goals. They are saved on this device.", "Power goal", "Troop goal", "Resource goal")
                }
                item {
                    NordicPanelCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(objectiveLabels[0], style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text(objectiveLabels[1], style = MaterialTheme.typography.bodySmall)
                            OutlinedTextField(
                                value = objectivePower,
                                onValueChange = onObjectivePowerChange,
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text(objectiveLabels[2]) },
                                singleLine = true
                            )
                            OutlinedTextField(
                                value = objectiveTroops,
                                onValueChange = onObjectiveTroopsChange,
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text(objectiveLabels[3]) },
                                singleLine = true
                            )
                            OutlinedTextField(
                                value = objectiveResources,
                                onValueChange = onObjectiveResourcesChange,
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text(objectiveLabels[4]) },
                                singleLine = true
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun formatCompactFr(value: Long): String = when {
    value >= 1_000_000_000L -> String.format("%.2f B", value / 1_000_000_000.0)
    value >= 1_000_000L -> String.format("%.1f M", value / 1_000_000.0)
    value >= 1_000L -> String.format("%.0f K", value / 1_000.0)
    else -> value.toString()
}

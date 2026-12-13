package com.landsofjail.assistant.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.items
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
import com.landsofjail.assistant.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.util.UUID

@Composable
internal fun ResourcesScreenExtracted(
    currentLang: AppLanguage,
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
    onForticladLabProgressChange: (Map<String, ForticladLabProgress>) -> Unit
) {
    var subTab by remember { mutableStateOf(ResourceSubTab.INVENTAIRE) }
    var selectedLabTroop by remember { mutableStateOf("shieldbearer") }
    var targetBuildingLvl by remember { mutableIntStateOf(16) }
    var starFrom by remember { mutableIntStateOf(0) }
    var starTo by remember { mutableIntStateOf(4) }
    var ownedShardsText by remember { mutableStateOf("0") }
    var tomeFrom by remember { mutableIntStateOf(0) }
    var tomeTo by remember { mutableIntStateOf(5) }
    var selectedTrackedEvent by remember { mutableStateOf(AdviceMode.TRIAL_CAGE) }
    var eventDateInput by remember { mutableStateOf("") }
    var eventScoreInput by remember { mutableStateOf("") }
    var eventNotesInput by remember { mutableStateOf("") }

    val routineContext = LocalContext.current
    val initialRoutineLoad = remember(routineContext) {
        runCatching { loadAndroidRoutineItems(routineContext) }
            .fold({ it to false }, { defaultAndroidRoutineItems() to true })
    }
    var routineItems by remember(routineContext) { mutableStateOf(initialRoutineLoad.first) }
    var routineLoadFailed by remember(routineContext) { mutableStateOf(initialRoutineLoad.second) }
    val eventJournalLabels = when (currentLang) {
        AppLanguage.FR -> listOf("Journal personnel des événements", "Conserve tes scores, dégâts, classements et compositions pour comparer tes performances entre les sessions.", "Date (ex. 11/12/2026)", "Score / dégâts / classement", "Composition, ratio, remarques", "Enregistrer le résultat", "Aucun résultat enregistré.", "Supprimer l’entrée")
        AppLanguage.EN -> listOf("Personal event log", "Keep your scores, damage, rankings and lineups to compare performance between sessions.", "Date (e.g. 12/11/2026)", "Score / damage / ranking", "Lineup, ratio, notes", "Save result", "No results saved.", "Delete entry")
        AppLanguage.DE -> listOf("Persönliches Ereignisprotokoll", "Speichere Punkte, Schaden, Ranglisten und Aufstellungen, um deine Leistungen zwischen Sitzungen zu vergleichen.", "Datum (z. B. 11.12.2026)", "Punkte / Schaden / Rang", "Aufstellung, Verhältnis, Notizen", "Ergebnis speichern", "Keine Ergebnisse gespeichert.", "Eintrag löschen")
        AppLanguage.RU -> listOf("Личный журнал событий", "Сохраняйте очки, урон, рейтинги и составы, чтобы сравнивать результаты разных сессий.", "Дата (например, 11.12.2026)", "Очки / урон / рейтинг", "Состав, соотношение, заметки", "Сохранить результат", "Результатов пока нет.", "Удалить запись")
        AppLanguage.TR -> listOf("Kişisel etkinlik günlüğü", "Oturumlar arasındaki performansını karşılaştırmak için puanlarını, hasarını, sıralamanı ve dizilimlerini kaydet.", "Tarih (örn. 11.12.2026)", "Puan / hasar / sıralama", "Dizilim, oran, notlar", "Sonucu kaydet", "Henüz kayıtlı sonuç yok.", "Kaydı sil")
        AppLanguage.ZH -> listOf("个人活动记录", "保存分数、伤害、排名和阵容，以便比较不同场次的表现。", "日期（例如 2026/12/11）", "分数 / 伤害 / 排名", "阵容、比例、备注", "保存结果", "暂无已保存结果。", "删除记录")
    
        AppLanguage.IT -> listOf("Diario personale degli eventi", "Conserva punteggi, danni, classifiche e formazioni per confrontare le prestazioni tra le sessioni.", "Data (es. 11/12/2026)", "Punteggio / danni / posizione", "Formazione, rapporto, note", "Salva risultato", "Nessun risultato salvato.", "Elimina voce")
        AppLanguage.JA -> listOf("イベント個人記録", "スコア、ダメージ、ランキング、編成を保存して、各セッションの成績を比較できます。", "日付（例：2026/12/11）", "スコア / ダメージ / 順位", "編成、比率、メモ", "結果を保存", "保存された結果はありません。", "項目を削除")
        AppLanguage.KO -> listOf("개인 이벤트 기록", "세션별 성과를 비교할 수 있도록 점수, 피해량, 순위 및 편성을 저장합니다.", "날짜(예: 2026/12/11)", "점수 / 피해량 / 순위", "편성, 비율, 메모", "결과 저장", "저장된 결과가 없습니다.", "항목 삭제")
    }


    val buildingLabels = when (currentLang) {
        AppLanguage.FR -> listOf("Bureau du directeur", "Règle d'or dès Niv. 9 : gardez le Centre de communications à Niv.", "Niveau", "Prérequis", "Nourriture", "Bois", "Acier", "Essence", "Source : Wiki / lojxlab vérifié", "Source : Estimation (à confirmer en jeu)")
        AppLanguage.EN -> listOf("Warden Office", "Golden rule from Lv. 9: keep the Communications Center at Lv.", "Level", "Prerequisites", "Food", "Wood", "Steel", "Fuel", "Source: verified Wiki / lojxlab", "Source: Estimate (confirm in game)")
        AppLanguage.DE -> listOf("Wachbüro", "Goldene Regel ab Level 9: Kommunikationszentrum auf Level halten.", "Level", "Voraussetzungen", "Nahrung", "Holz", "Stahl", "Treibstoff", "Quelle: geprüftes Wiki / lojxlab", "Quelle: Schätzung (im Spiel bestätigen)")
        AppLanguage.RU -> listOf("Офис надзирателя", "Главное правило с ур. 9: держите Центр связи на уровне", "Уровень", "Требования", "Еда", "Дерево", "Сталь", "Топливо", "Источник: проверенная Wiki / lojxlab", "Источник: оценка (проверьте в игре)")
        AppLanguage.TR -> listOf("Müdür Ofisi", "9. seviyeden itibaren altın kural: İletişim Merkezi'ni şu seviyede tutun:", "Seviye", "Ön koşullar", "Yiyecek", "Odun", "Çelik", "Yakıt", "Kaynak: doğrulanmış Wiki / lojxlab", "Kaynak: Tahmin (oyunda doğrulayın)")
        AppLanguage.ZH -> listOf("典狱长办公室", "9级起的重要规则：通讯中心保持在此等级：", "等级", "前置条件", "食物", "木材", "钢材", "燃料", "来源：已核实 Wiki / lojxlab", "来源：估算值（请在游戏中确认）")
    
        AppLanguage.IT -> listOf("Ufficio del direttore", "Regola d’oro dal liv. 9: mantieni il Centro comunicazioni al liv.", "Livello", "Prerequisiti", "Cibo", "Legno", "Acciaio", "Carburante", "Fonte: Wiki / lojxlab verificato", "Fonte: stima (da verificare nel gioco)")
        AppLanguage.JA -> listOf("所長オフィス", "レベル9以降の基本ルール：通信センターを同じレベルに維持", "レベル", "前提条件", "食料", "木材", "鋼材", "燃料", "出典：確認済みWiki / lojxlab", "出典：推定値（ゲーム内で要確認）")
        AppLanguage.KO -> listOf("관리자 사무실", "레벨 9부터의 기본 규칙: 통신 센터를 같은 레벨로 유지하세요.", "레벨", "선행 조건", "식량", "목재", "강철", "연료", "출처: 검증된 Wiki / lojxlab", "출처: 추정치(게임 내 확인 필요)")
    }

    val forticladLabLabels = when (currentLang) {
        AppLanguage.FR -> listOf("Laboratoire Forticlad · Hyperalliage", "Calcul séparé des noyaux Forticlad des sept bâtiments. Progression enregistrée dans le profil du compte sélectionné.", "Porte-boucliers", "Bombardiers", "Tireurs", "Reste pour", "Coût complet : 48 150 par type · 144 450 pour les trois types.", "Palier 1 · Capacité d’expédition (5 niveaux)", "Niveaux terminés / 5", "Palier 2 · Quatre recherches indépendantes (10 niveaux chacune)", "Technologie", "Palier 3 · Capacité de ralliement (12 niveaux)", "Niveaux terminés / 12", "Palier 4 · Déblocage Bastion", "4 500 Hyperalliage · déblocage unique", "Palier 5 · Soins et entraînement (2 recherches / 10 niveaux)", "Recherche", "Coût restant pour ce type", "Reste cumulé pour les trois types", "Jusqu’au déblocage Bastion (paliers 1 à 4) : 25 730 Hyperalliage au total.", "Source communautaire : LOJ XLab · barème à confirmer dans le laboratoire en jeu.", "Hyperalliage")
        AppLanguage.EN -> listOf("Forticlad Laboratory · Hyperalloy", "Separate calculator for the Forticlad cores of the seven buildings. Progress is saved in the selected account profile.", "Shieldbearers", "Bombers", "Shooters", "Remaining for", "Full cost: 48,150 per troop type · 144,450 for all three.", "Tier 1 · Deployment Capacity (5 levels)", "Levels completed / 5", "Tier 2 · Four independent researches (10 levels each)", "Technology", "Tier 3 · Rally Capacity (12 levels)", "Levels completed / 12", "Tier 4 · Bastion unlock", "4,500 Hyperalloy · one-time unlock", "Tier 5 · Healing and Training (2 researches / 10 levels)", "Research", "Remaining cost for this type", "Combined remaining for all three types", "Up to Bastion unlock (tiers 1–4): 25,730 Hyperalloy total.", "Community source: LOJ XLab · confirm values in the in-game laboratory.", "Hyperalloy")
        AppLanguage.DE -> listOf("Forticlad-Labor · Hyperlegierung", "Separater Rechner für die Forticlad-Kerne der sieben Gebäude. Der Fortschritt wird im ausgewählten Kontoprofil gespeichert.", "Schildträger", "Bomber", "Schützen", "Verbleibend für", "Gesamtkosten: 48.150 je Truppentyp · 144.450 für alle drei.", "Stufe 1 · Einsatzkapazität (5 Level)", "Abgeschlossene Level / 5", "Stufe 2 · Vier unabhängige Forschungen (je 10 Level)", "Technologie", "Stufe 3 · Rallye-Kapazität (12 Level)", "Abgeschlossene Level / 12", "Stufe 4 · Bastion freischalten", "4.500 Hyperlegierung · einmalige Freischaltung", "Stufe 5 · Heilung und Ausbildung (2 Forschungen / 10 Level)", "Forschung", "Verbleibende Kosten für diesen Typ", "Verbleibend für alle drei Typen", "Bis zur Bastion-Freischaltung (Stufen 1–4): insgesamt 25.730 Hyperlegierung.", "Community-Quelle: LOJ XLab · Werte im Spiel prüfen.", "Hyperlegierung")
        AppLanguage.RU -> listOf("Лаборатория Forticlad · гиперсплав", "Отдельный калькулятор ядер Forticlad для семи зданий. Прогресс сохраняется в профиле выбранного аккаунта.", "Щитоносцы", "Бомбардировщики", "Стрелки", "Осталось для", "Полная стоимость: 48 150 на тип войск · 144 450 за все три.", "Этап 1 · Вместимость отправки (5 уровней)", "Завершено уровней / 5", "Этап 2 · Четыре независимых исследования (по 10 уровней)", "Технология", "Этап 3 · Вместимость ралли (12 уровней)", "Завершено уровней / 12", "Этап 4 · Открытие Бастиона", "4 500 гиперсплава · однократное открытие", "Этап 5 · Лечение и обучение (2 исследования / 10 уровней)", "Исследование", "Осталось для этого типа", "Осталось для всех трёх типов", "До открытия Бастиона (этапы 1–4): всего 25 730 гиперсплава.", "Источник сообщества: LOJ XLab · проверьте значения в игре.", "Гиперсплав")
        AppLanguage.TR -> listOf("Forticlad Laboratuvarı · Hiperalaşım", "Yedi binanın Forticlad çekirdekleri için ayrı hesaplayıcı. İlerleme seçili hesap profiline kaydedilir.", "Kalkanlılar", "Bombacılar", "Nişancılar", "Kalan", "Tam maliyet: birlik türü başına 48.150 · üçü için 144.450.", "Kademe 1 · Sevk Kapasitesi (5 seviye)", "Tamamlanan seviyeler / 5", "Kademe 2 · Dört bağımsız araştırma (her biri 10 seviye)", "Teknoloji", "Kademe 3 · Ralli Kapasitesi (12 seviye)", "Tamamlanan seviyeler / 12", "Kademe 4 · Bastion kilidini aç", "4.500 Hiperalaşım · tek seferlik açılış", "Kademe 5 · İyileştirme ve Eğitim (2 araştırma / 10 seviye)", "Araştırma", "Bu tür için kalan maliyet", "Üç türün toplam kalan maliyeti", "Bastion açılana kadar (1–4. kademeler): toplam 25.730 Hiperalaşım.", "Topluluk kaynağı: LOJ XLab · değerleri oyundaki laboratuvarda doğrulayın.", "Hiperalaşım")
        AppLanguage.ZH -> listOf("Forticlad实验室 · 超合金", "七座建筑的Forticlad核心独立计算器。进度保存在当前选定的账号档案中。", "盾卫", "轰炸兵", "射手", "剩余需求", "总成本：每种兵种48,150 · 三种共144,450。", "阶段1 · 派遣容量（5级）", "已完成等级 / 5", "阶段2 · 四项独立研究（每项10级）", "科技", "阶段3 · 集结容量（12级）", "已完成等级 / 12", "阶段4 · 解锁堡垒", "4,500超合金 · 一次性解锁", "阶段5 · 治疗与训练（2项研究 / 10级）", "研究", "该兵种剩余成本", "三种兵种合计剩余", "解锁堡垒前（阶段1至4）：共需25,730超合金。", "社区来源：LOJ XLab · 请在游戏实验室中确认数值。", "超合金")
    
        AppLanguage.IT -> listOf("Laboratorio Forticlad · Iperlega", "Calcolatore separato per i nuclei Forticlad dei sette edifici. I progressi vengono salvati nel profilo dell’account selezionato.", "Portascudi", "Bombardieri", "Tiratori", "Rimanente per", "Costo totale: 48.150 per tipo di truppa · 144.450 per tutti e tre.", "Fase 1 · Capacità di schieramento (5 livelli)", "Livelli completati / 5", "Fase 2 · Quattro ricerche indipendenti (10 livelli ciascuna)", "Tecnologia", "Fase 3 · Capacità di raduno (12 livelli)", "Livelli completati / 12", "Fase 4 · Sblocco Bastione", "4.500 Iperlega · sblocco singolo", "Fase 5 · Cure e addestramento (2 ricerche / 10 livelli)", "Ricerca", "Costo rimanente per questo tipo", "Rimanente complessivo per i tre tipi", "Fino allo sblocco del Bastione (fasi 1–4): 25.730 Iperlega in totale.", "Fonte della community: LOJ XLab · verificare i valori nel laboratorio di gioco.", "Iperlega")
        AppLanguage.JA -> listOf("Forticlad研究所 · ハイパー合金", "7つの建物のForticladコアを個別に計算します。進行状況は選択中のアカウントプロフィールに保存されます。", "盾兵", "爆撃兵", "射撃兵", "残り", "総コスト：兵種ごとに48,150 · 3兵種合計144,450。", "段階1 · 派遣容量（5レベル）", "完了レベル / 5", "段階2 · 独立した4つの研究（各10レベル）", "テクノロジー", "段階3 · 集結容量（12レベル）", "完了レベル / 12", "段階4 · バスティオン解放", "ハイパー合金4,500 · 1回限りの解放", "段階5 · 治療と訓練（2研究 / 10レベル）", "研究", "この兵種の残りコスト", "3兵種の残り合計", "バスティオン解放まで（段階1～4）：合計25,730ハイパー合金。", "コミュニティ情報：LOJ XLab · ゲーム内研究所で数値を確認してください。", "ハイパー合金")
        AppLanguage.KO -> listOf("Forticlad 연구소 · 하이퍼 합금", "7개 건물의 Forticlad 코어를 별도로 계산합니다. 진행 상황은 선택한 계정 프로필에 저장됩니다.", "방패병", "폭격병", "사수", "남은 수량", "전체 비용: 병종당 48,150 · 세 병종 합계 144,450.", "1단계 · 파견 수용량(5레벨)", "완료 레벨 / 5", "2단계 · 독립 연구 4개(각 10레벨)", "기술", "3단계 · 집결 수용량(12레벨)", "완료 레벨 / 12", "4단계 · 바스티온 해금", "하이퍼 합금 4,500 · 1회 해금", "5단계 · 치료 및 훈련(연구 2개 / 10레벨)", "연구", "이 병종의 남은 비용", "세 병종의 남은 합계", "바스티온 해금까지(1~4단계): 하이퍼 합금 총 25,730개.", "커뮤니티 출처: LOJ XLab · 게임 내 연구소에서 수치를 확인하세요.", "하이퍼 합금")
    }
    val forticladBuildingNames = when (currentLang) {
        AppLanguage.FR -> listOf("Bureau du directeur", "Caserne porte-boucliers", "Caserne bombardiers", "Caserne tireurs", "Centre de communication", "Centre de commandement", "Poste médical")
        AppLanguage.EN -> listOf("Warden Office", "Shieldbearer Barracks", "Bomber Barracks", "Shooter Barracks", "Communications Center", "Command Center", "Medical Station")
        AppLanguage.DE -> listOf("Wachbüro", "Schildträger-Kaserne", "Bomber-Kaserne", "Schützen-Kaserne", "Kommunikationszentrum", "Kommandozentrale", "Medizinische Station")
        AppLanguage.RU -> listOf("Офис надзирателя", "Казармы щитоносцев", "Казармы бомбардировщиков", "Казармы стрелков", "Центр связи", "Командный центр", "Медицинский пункт")
        AppLanguage.TR -> listOf("Müdür Ofisi", "Kalkanlı Kışlası", "Bombacı Kışlası", "Nişancı Kışlası", "İletişim Merkezi", "Komuta Merkezi", "Sağlık İstasyonu")
        AppLanguage.ZH -> listOf("典狱长办公室", "盾卫兵营", "轰炸兵营", "射手兵营", "通讯中心", "指挥中心", "医疗站")
    
        AppLanguage.IT -> listOf("Ufficio del direttore", "Caserma dei portascudi", "Caserma dei bombardieri", "Caserma dei tiratori", "Centro comunicazioni", "Centro di comando", "Postazione medica")
        AppLanguage.JA -> listOf("所長オフィス", "盾兵兵舎", "爆撃兵兵舎", "射撃兵兵舎", "通信センター", "司令センター", "医療所")
        AppLanguage.KO -> listOf("관리자 사무실", "방패병 막사", "폭격병 막사", "사수 막사", "통신 센터", "지휘 센터", "의료소")
    }
    val forticladCostLabels = when (currentLang) {
        AppLanguage.FR -> listOf("Calculateur Forticlad · FC 1 à FC 10", "Coûts par palier et par bâtiment, selon les tableaux LOJ XLab / GuideLOJ. Chaque niveau comporte 5 paliers.", "Niveau actuel", "Paliers faits", "Cible FC", "Requis", "Stock", "non détecté", "Manquant", "Le Laboratoire Forticlad est séparé : ses recherches utilisent l’Hyperalliage, pas ces noyaux. Il fera l’objet d’un calculateur distinct.", "Sources communautaires : GuideLOJ et LOJ XLab · barèmes non officiels.", "Niv.30", "Total")
        AppLanguage.EN -> listOf("Forticlad calculator · FC 1 to FC 10", "Costs per stage and building, based on LOJ XLab / GuideLOJ tables. Each level has 5 stages.", "Current level", "Stages completed", "FC target", "Required", "Owned", "not detected", "Missing", "The Forticlad Laboratory is separate: its research uses Hyperalloy, not these cores. It has its own calculator.", "Community sources: GuideLOJ and LOJ XLab · unofficial values.", "Lv.30", "Total")
        AppLanguage.DE -> listOf("Forticlad-Rechner · FC 1 bis FC 10", "Kosten je Stufe und Gebäude laut LOJ-XLab-/GuideLOJ-Tabellen. Jedes Level hat 5 Stufen.", "Aktuelles Level", "Abgeschlossene Stufen", "FC-Ziel", "Benötigt", "Bestand", "nicht erkannt", "Fehlend", "Das Forticlad-Labor ist getrennt: Seine Forschung benötigt Hyperlegierung, nicht diese Kerne. Dafür gibt es einen eigenen Rechner.", "Community-Quellen: GuideLOJ und LOJ XLab · inoffizielle Werte.", "Level 30", "Total")
        AppLanguage.RU -> listOf("Калькулятор Forticlad · FC 1–10", "Стоимость этапов и зданий по таблицам LOJ XLab / GuideLOJ. Каждый уровень состоит из 5 этапов.", "Текущий уровень", "Завершённые этапы", "Цель FC", "Требуется", "В наличии", "не обнаружено", "Не хватает", "Лаборатория Forticlad отдельная: для исследований нужен гиперсплав, а не эти ядра. Для неё есть отдельный калькулятор.", "Источники сообщества: GuideLOJ и LOJ XLab · неофициальные значения.", "Ур. 30", "Итого")
        AppLanguage.TR -> listOf("Forticlad hesaplayıcı · FC 1–10", "LOJ XLab / GuideLOJ tablolarına göre kademe ve bina maliyetleri. Her seviyede 5 kademe bulunur.", "Mevcut seviye", "Tamamlanan kademeler", "FC hedefi", "Gerekli", "Stok", "algılanmadı", "Eksik", "Forticlad Laboratuvarı ayrıdır: araştırmaları bu çekirdekleri değil Hiperalaşımı kullanır. Bunun için ayrı hesaplayıcı vardır.", "Topluluk kaynakları: GuideLOJ ve LOJ XLab · resmî olmayan değerler.", "Sv.30", "Toplam")
        AppLanguage.ZH -> listOf("Forticlad计算器 · FC 1至FC 10", "根据LOJ XLab / GuideLOJ数据计算各建筑阶段成本。每级包含5个阶段。", "当前等级", "已完成阶段", "FC目标", "所需", "拥有", "未检测到", "缺少", "Forticlad实验室是独立系统：研究使用超合金，而非这些核心。实验室有单独的计算器。", "社区来源：GuideLOJ和LOJ XLab · 非官方数据。", "等级30", "总计")
    
        AppLanguage.IT -> listOf("Calcolatore Forticlad · FC 1–10", "Costi per fase e per edificio, secondo le tabelle LOJ XLab / GuideLOJ. Ogni livello comprende 5 fasi.", "Livello attuale", "Fasi completate", "Obiettivo FC", "Necessario", "Disponibile", "non rilevato", "Mancante", "Il Laboratorio Forticlad è separato: le sue ricerche usano Iperlega, non questi nuclei. Ha un calcolatore distinto.", "Fonti della community: GuideLOJ e LOJ XLab · valori non ufficiali.", "Liv. 30", "Totale")
        AppLanguage.JA -> listOf("Forticlad計算機 · FC 1～10", "LOJ XLab / GuideLOJの表に基づく段階別・建物別コストです。各レベルは5段階です。", "現在のレベル", "完了した段階", "FC目標", "必要数", "所持数", "未検出", "不足", "Forticlad研究所は別システムです。研究にはこれらのコアではなくハイパー合金を使用します。専用の計算機があります。", "コミュニティ情報：GuideLOJとLOJ XLab · 非公式データ。", "レベル30", "合計")
        AppLanguage.KO -> listOf("Forticlad 계산기 · FC 1~10", "LOJ XLab / GuideLOJ 표를 기준으로 단계 및 건물별 비용을 계산합니다. 각 레벨은 5단계입니다.", "현재 레벨", "완료 단계", "FC 목표", "필요량", "보유량", "감지되지 않음", "부족", "Forticlad 연구소는 별도 시스템입니다. 연구에는 이 코어가 아닌 하이퍼 합금을 사용하며 전용 계산기가 있습니다.", "커뮤니티 출처: GuideLOJ 및 LOJ XLab · 비공식 수치.", "레벨 30", "합계")
    }
    val routineLabels = when (currentLang) {
        AppLanguage.FR -> listOf("Les routines enregistrées n’ont pas pu être lues. Aucune valeur par défaut ne sera sauvegardée pour protéger tes minuteries. Restaure une sauvegarde ZIP valide pour récupérer les routines.", "Durée personnalisée (minutes)", "Lancer", "PRÊT / À COLLECTER", "PAUSE")
        AppLanguage.EN -> listOf("Saved routines could not be read. No defaults will be saved, to protect your timers. Restore a valid ZIP backup to recover routines.", "Custom duration (minutes)", "Start", "READY / COLLECT", "PAUSED")
        AppLanguage.DE -> listOf("Gespeicherte Routinen konnten nicht gelesen werden. Zum Schutz deiner Timer werden keine Standardwerte gespeichert. Stelle Routinen aus einer gültigen ZIP-Sicherung wieder her.", "Benutzerdefinierte Dauer (Minuten)", "Starten", "BEREIT / ABHOLEN", "PAUSIERT")
        AppLanguage.RU -> listOf("Не удалось прочитать сохранённые циклы. Значения по умолчанию не будут сохранены, чтобы защитить таймеры. Восстановите циклы из действительной ZIP-копии.", "Своя длительность (минуты)", "Запустить", "ГОТОВО / ЗАБРАТЬ", "ПАУЗА")
        AppLanguage.TR -> listOf("Kayıtlı rutinler okunamadı. Zamanlayıcılarını korumak için varsayılan değerler kaydedilmeyecek. Rutinleri geçerli bir ZIP yedeğinden geri yükle.", "Özel süre (dakika)", "Başlat", "HAZIR / TOPLA", "DURAKLATILDI")
        AppLanguage.ZH -> listOf("无法读取已保存的计时任务。为保护计时器，不会保存默认值。请从有效的ZIP备份恢复计时任务。", "自定义时长（分钟）", "开始", "已就绪 / 可领取", "已暂停")
    
        AppLanguage.IT -> listOf("Impossibile leggere le routine salvate. Per proteggere i timer non verranno salvati valori predefiniti. Ripristina le routine da un backup ZIP valido.", "Durata personalizzata (minuti)", "Avvia", "PRONTO / DA RISCUOTERE", "IN PAUSA")
        AppLanguage.JA -> listOf("保存済みルーティンを読み込めませんでした。タイマーを保護するため、既定値は保存しません。有効なZIPバックアップからルーティンを復元してください。", "カスタム時間（分）", "開始", "準備完了 / 回収可能", "一時停止")
        AppLanguage.KO -> listOf("저장된 루틴을 읽을 수 없습니다. 타이머 보호를 위해 기본값을 저장하지 않습니다. 유효한 ZIP 백업에서 루틴을 복원하세요.", "사용자 지정 시간(분)", "시작", "준비 완료 / 수령 가능", "일시 중지")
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
        AppLanguage.EN -> listOf(
            "Train and heal troops before the battle",
            "Save speedups for point-scoring days",
            "Prepare resources and daily missions",
            "Check heroes and rally formations",
            "Activate bonuses before combat phases"
        )
    
        AppLanguage.IT -> listOf("Addestra e cura le truppe prima della battaglia", "Conserva le accelerazioni per i giorni dei punti", "Prepara risorse e missioni giornaliere", "Controlla eroi e formazioni di raduno", "Attiva i bonus prima delle fasi di combattimento")
        AppLanguage.JA -> listOf("戦闘前に部隊を訓練し、治療する", "加速アイテムはポイント獲得日に備えて温存する", "資源とデイリーミッションを準備する", "ヒーローと集結編成を確認する", "戦闘フェーズ前にボーナスを有効にする")
        AppLanguage.KO -> listOf("전투 전에 병력을 훈련하고 치료하기", "가속 아이템은 점수 획득일을 위해 아껴두기", "자원과 일일 임무 준비하기", "영웅과 집결 편성 확인하기", "전투 단계 전에 보너스 활성화하기")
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
                    AppLanguage.FR -> listOf("Puissance actuelle", "Non capturée", "Aucune ressource capturée pour l’instant. Utilisez « Calcul Bâtiments » ou « Calcul Héros » ci-dessus pour calculer vos prochains paliers.", "Incertain", "affichage tronqué")
                    AppLanguage.TR -> listOf("Mevcut güç", "Yakalanmadı", "Henüz kaynak yakalanmadı. Sonraki seviyeleri hesaplamak için yukarıdaki « Bina Hesabı » veya « Kahraman Hesabı » seçeneklerini kullanın.", "Belirsiz", "görüntü kısaltıldı")
                    AppLanguage.RU -> listOf("Текущая сила", "Не получено", "Ресурсы пока не распознаны. Используйте выше расчёт зданий или героев, чтобы рассчитать следующие уровни.", "Неточно", "отображение обрезано")
                    AppLanguage.ZH -> listOf("当前战力", "未识别", "尚未识别资源。请使用上方的建筑计算或英雄计算来规划下一阶段。", "不确定", "显示内容已截断")
                    AppLanguage.DE -> listOf("Aktuelle Stärke", "Nicht erfasst", "Noch keine Ressourcen erfasst. Nutze oben die Gebäude- oder Heldenberechnung für die nächsten Stufen.", "Unsicher", "Anzeige gekürzt")
                    AppLanguage.EN -> listOf("Current power", "Not captured", "No resources captured yet. Use Building Calculator or Hero Calculator above to plan your next upgrades.", "Uncertain", "display truncated")
                    AppLanguage.IT -> listOf("Potenza attuale", "Non acquisita", "Nessuna risorsa acquisita. Usa il calcolatore edifici o eroi qui sopra per pianificare i prossimi potenziamenti.", "Incerto", "visualizzazione troncata")
                    AppLanguage.JA -> listOf("現在の戦力", "未取得", "資源データはまだ取得されていません。上の建物またはヒーロー計算機で次の強化を計画してください。", "不確実", "表示を省略")
                    AppLanguage.KO -> listOf("현재 전투력", "수집되지 않음", "아직 수집된 자원이 없습니다. 위의 건물 또는 영웅 계산기를 사용해 다음 업그레이드를 계획하세요.", "불확실", "표시가 잘림")
                }
                item {
                    Text(
                        "${inventoryLabels[0]} : ${power?.puissanceTotaleTexte ?: inventoryLabels[1]}",
                        fontWeight = FontWeight.SemiBold
                    )
                }
                if (resources.isEmpty()) {
                    item {
                        Text(
                            inventoryLabels[2],
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                } else {
                    items(resources) { res ->
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                val normalizedName = res.nom.lowercase()
                                val resourceIcon = when {
                                    "food" in normalizedName || "nourriture" in normalizedName -> "🍖"
                                    "wood" in normalizedName || "bois" in normalizedName -> "🪵"
                                    "steel" in normalizedName || "acier" in normalizedName -> "⚙️"
                                    "fuel" in normalizedName || "gasoline" in normalizedName || "essence" in normalizedName -> "⛽"
                                    "diamond" in normalizedName || "gem" in normalizedName || "diamant" in normalizedName -> "💎"
                                    "gold" in normalizedName || "or" == normalizedName -> "🪙"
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
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                "${buildingLabels[0]} (Warden Office) → ${buildingLabels[2]} $targetBuildingLvl",
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                "${buildingLabels[1]} ${targetBuildingLvl - 1}.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFFBBF24)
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
                val ownedFc = resources.firstOrNull { it.nom.contains("forticlad", true) && it.nom.contains("core", true) && !it.nom.contains("advanced", true) }?.quantiteNumerique?.toLong()
                val ownedAfc = resources.firstOrNull { it.nom.contains("forticlad", true) && (it.nom.contains("advanced", true) || it.nom.contains("avancé", true)) }?.quantiteNumerique?.toLong()
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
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
                                color = Color(0xFFFBBF24),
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
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(forticladLabLabels[0], fontWeight = FontWeight.Bold)
                            Text(forticladLabLabels[1], style = MaterialTheme.typography.bodySmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                troopLabels.forEach { (id, label) ->
                                    FilterChip(selected = selectedLabTroop == id, onClick = { selectedLabTroop = id }, label = { Text(label, maxLines = 1) })
                                }
                            }
                            Text("${forticladLabLabels[5]} ${troopLabels.first { it.first == selectedLabTroop }.second} : ${"%,d".format(remaining)} ${forticladLabLabels[21]}", color = Color(0xFFFBBF24), fontWeight = FontWeight.Bold)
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
                            Text(forticladLabLabels[19], style = MaterialTheme.typography.bodySmall, color = Color(0xFFFBBF24))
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
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(when (currentLang) { AppLanguage.FR -> "Éclats de héros ($starFrom★ → $starTo★)"; AppLanguage.EN -> "Hero shards ($starFrom★ → $starTo★)"; AppLanguage.DE -> "Heldenfragmente ($starFrom★ → $starTo★)"; AppLanguage.RU -> "Осколки героев ($starFrom★ → $starTo★)"; AppLanguage.TR -> "Kahraman parçaları ($starFrom★ → $starTo★)"; AppLanguage.ZH -> "英雄碎片（$starFrom★ → $starTo★）"; AppLanguage.IT -> "Frammenti eroe ($starFrom★ → $starTo★)"; AppLanguage.JA -> "ヒーローの欠片（$starFrom★ → $starTo★）"; AppLanguage.KO -> "영웅 조각 ($starFrom★ → $starTo★)" }, fontWeight = FontWeight.SemiBold)
                            Text(when (currentLang) { AppLanguage.FR -> "Total 1★→5★ : 1 075 éclats (+10 recrutement). Seuil 4★ recommandé : 475 éclats."; AppLanguage.EN -> "Total 1★→5★: 1,075 shards (+10 to recruit). Recommended 4★ threshold: 475 shards."; AppLanguage.DE -> "Gesamt 1★→5★: 1.075 Fragmente (+10 zur Rekrutierung). Empfohlener Wert für 4★: 475."; AppLanguage.RU -> "Всего от 1★ до 5★: 1 075 осколков (+10 для найма). Рекомендуемый порог 4★: 475."; AppLanguage.TR -> "1★→5★ toplam: 1.075 parça (+10 işe alım). Önerilen 4★ eşiği: 475 parça."; AppLanguage.ZH -> "1★至5★共需1,075碎片（另加10个招募）。建议达到4★：475碎片。"; AppLanguage.IT -> "Totale da 1★ a 5★: 1.075 frammenti (+10 per il reclutamento). Soglia consigliata per 4★: 475."; AppLanguage.JA -> "1★から5★まで合計1,075個（募集用に+10個）。4★の推奨目安：475個。"; AppLanguage.KO -> "1★~5★ 총 1,075개 조각(+모집용 10개). 권장 4★ 기준: 475개." })
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = {
                                    starFrom = (starFrom + 1) % 5
                                    if (starTo <= starFrom) starTo = starFrom + 1
                                }) { Text(when (currentLang) { AppLanguage.FR -> "Départ : $starFrom★"; AppLanguage.EN -> "From: $starFrom★"; AppLanguage.DE -> "Von: $starFrom★"; AppLanguage.RU -> "От: $starFrom★"; AppLanguage.TR -> "Başlangıç: $starFrom★"; AppLanguage.ZH -> "起始：$starFrom★"; AppLanguage.IT -> "Da: $starFrom★"; AppLanguage.JA -> "開始：$starFrom★"; AppLanguage.KO -> "시작: $starFrom★" }) }
                                Button(onClick = {
                                    starTo = if (starTo >= 5) starFrom + 1 else starTo + 1
                                }) { Text(when (currentLang) { AppLanguage.FR -> "Cible : $starTo★"; AppLanguage.EN -> "Target: $starTo★"; AppLanguage.DE -> "Ziel: $starTo★"; AppLanguage.RU -> "Цель: $starTo★"; AppLanguage.TR -> "Hedef: $starTo★"; AppLanguage.ZH -> "目标：$starTo★"; AppLanguage.IT -> "Obiettivo: $starTo★"; AppLanguage.JA -> "目標：$starTo★"; AppLanguage.KO -> "목표: $starTo★" }) }
                            }
                            OutlinedTextField(
                                value = ownedShardsText,
                                onValueChange = { ownedShardsText = it.filter { ch -> ch.isDigit() } },
                                label = { Text(when (currentLang) { AppLanguage.FR -> "Éclats en stock"; AppLanguage.EN -> "Shards owned"; AppLanguage.DE -> "Vorhandene Fragmente"; AppLanguage.RU -> "Осколки в наличии"; AppLanguage.TR -> "Mevcut parçalar"; AppLanguage.ZH -> "已有碎片"; AppLanguage.IT -> "Frammenti posseduti"; AppLanguage.JA -> "所持している欠片"; AppLanguage.KO -> "보유 조각" }) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text(when (currentLang) { AppLanguage.FR -> "Requis : $totalShards éclats · Manquants : $missing"; AppLanguage.EN -> "Required: $totalShards shards · Missing: $missing"; AppLanguage.DE -> "Benötigt: $totalShards Fragmente · Fehlend: $missing"; AppLanguage.RU -> "Требуется: $totalShards · Не хватает: $missing"; AppLanguage.TR -> "Gerekli: $totalShards parça · Eksik: $missing"; AppLanguage.ZH -> "需要：${totalShards}个碎片 · 缺少：$missing"; AppLanguage.IT -> "Necessari: $totalShards frammenti · Mancanti: $missing"; AppLanguage.JA -> "必要数：$totalShards個 · 不足：$missing"; AppLanguage.KO -> "필요: $totalShards개 · 부족: $missing" }, fontWeight = FontWeight.Medium)
                        }
                    }
                }
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(when (currentLang) { AppLanguage.FR -> "Tomes de troupes (Niv. $tomeFrom → $tomeTo)"; AppLanguage.EN -> "Troop tomes (Lv. $tomeFrom → $tomeTo)"; AppLanguage.DE -> "Truppenbücher (Lvl. $tomeFrom → $tomeTo)"; AppLanguage.RU -> "Фолианты войск (ур. $tomeFrom → $tomeTo)"; AppLanguage.TR -> "Birlik tomarları (Sv. $tomeFrom → $tomeTo)"; AppLanguage.ZH -> "部队典籍（等级 $tomeFrom → $tomeTo）"; AppLanguage.IT -> "Manuali delle truppe (liv. $tomeFrom → $tomeTo)"; AppLanguage.JA -> "部隊の書（レベル $tomeFrom → $tomeTo）"; AppLanguage.KO -> "부대 서적 (레벨 $tomeFrom → $tomeTo)" }, fontWeight = FontWeight.SemiBold)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = {
                                    tomeFrom = (tomeFrom + 1) % 6
                                    if (tomeTo <= tomeFrom) tomeTo = tomeFrom + 1
                                }) { Text(when (currentLang) { AppLanguage.FR -> "De : $tomeFrom"; AppLanguage.EN -> "From: $tomeFrom"; AppLanguage.DE -> "Von: $tomeFrom"; AppLanguage.RU -> "От: $tomeFrom"; AppLanguage.TR -> "Başlangıç: $tomeFrom"; AppLanguage.ZH -> "起始：$tomeFrom"; AppLanguage.IT -> "Da: $tomeFrom"; AppLanguage.JA -> "開始：$tomeFrom"; AppLanguage.KO -> "시작: $tomeFrom" }) }
                                Button(onClick = {
                                    tomeTo = if (tomeTo >= 6) tomeFrom + 1 else tomeTo + 1
                                }) { Text(when (currentLang) { AppLanguage.FR -> "À : $tomeTo"; AppLanguage.EN -> "To: $tomeTo"; AppLanguage.DE -> "Bis: $tomeTo"; AppLanguage.RU -> "До: $tomeTo"; AppLanguage.TR -> "Bitiş: $tomeTo"; AppLanguage.ZH -> "目标：$tomeTo"; AppLanguage.IT -> "A: $tomeTo"; AppLanguage.JA -> "終了：$tomeTo"; AppLanguage.KO -> "목표: $tomeTo" }) }
                            }
                            Text(when (currentLang) { AppLanguage.FR -> "Seal of Wisdom : $totalWisdom"; AppLanguage.EN -> "Seal of Wisdom: $totalWisdom"; AppLanguage.DE -> "Siegel der Weisheit: $totalWisdom"; AppLanguage.RU -> "Печать мудрости: $totalWisdom"; AppLanguage.TR -> "Bilgelik Mührü: $totalWisdom"; AppLanguage.ZH -> "智慧印记：$totalWisdom"; AppLanguage.IT -> "Sigillo della Saggezza: $totalWisdom"; AppLanguage.JA -> "知恵の印：$totalWisdom"; AppLanguage.KO -> "지혜의 인장: $totalWisdom" })
                            Text(when (currentLang) { AppLanguage.FR -> "Seal of Knowledge : $totalKnowledge"; AppLanguage.EN -> "Seal of Knowledge: $totalKnowledge"; AppLanguage.DE -> "Siegel des Wissens: $totalKnowledge"; AppLanguage.RU -> "Печать знаний: $totalKnowledge"; AppLanguage.TR -> "Bilgi Mührü: $totalKnowledge"; AppLanguage.ZH -> "知识印记：$totalKnowledge"; AppLanguage.IT -> "Sigillo della Conoscenza: $totalKnowledge"; AppLanguage.JA -> "知識の印：$totalKnowledge"; AppLanguage.KO -> "지식의 인장: $totalKnowledge" })
                            Text(
                                when (currentLang) {
                                    AppLanguage.FR -> "Note : Mystery Tomes requis à partir du palier 12→13. Pour les compétences des héros : Arrest & War Skill Books selon la rareté."
                                    AppLanguage.EN -> "Note: Mystery Tomes are required from tier 12→13 onward. For hero skills, use Arrest & War Skill Books according to rarity."
                                    AppLanguage.DE -> "Hinweis: Ab Stufe 12→13 werden Mystery Tomes benötigt. Für Heldenfähigkeiten gelten Arrest & War Skill Books je nach Seltenheit."
                                    AppLanguage.TR -> "Not: 12→13. aşamadan itibaren Mystery Tomes gerekir. Kahraman yetenekleri için nadirliğe göre Arrest & War Skill Books kullanılır."
                                    AppLanguage.RU -> "Примечание: начиная с перехода 12→13 нужны Mystery Tomes. Для навыков героев используйте Arrest & War Skill Books в зависимости от редкости."
                                    AppLanguage.ZH -> "注意：从第12→13阶段起需要 Mystery Tomes。英雄技能所需的 Arrest & War Skill Books 取决于稀有度。"
                                    AppLanguage.IT -> "Nota: i Mystery Tomes sono necessari dal livello 12→13. Per le abilità degli eroi, usa Arrest & War Skill Books in base alla rarità."
                                    AppLanguage.JA -> "注：12→13段階から Mystery Tomes が必要です。ヒーロースキルにはレア度に応じた Arrest & War Skill Books を使用します。"
                                    AppLanguage.KO -> "참고: 12→13 단계부터 Mystery Tomes가 필요합니다. 영웅 스킬에는 희귀도에 따라 Arrest & War Skill Books를 사용합니다."
                                },
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }

            ResourceSubTab.EVENEMENTS -> {
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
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
                            OutlinedTextField(value = eventDateInput, onValueChange = { eventDateInput = it }, label = { Text(eventJournalLabels[2]) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = eventScoreInput, onValueChange = { eventScoreInput = it }, label = { Text(eventJournalLabels[3]) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = eventNotesInput, onValueChange = { eventNotesInput = it }, label = { Text(eventJournalLabels[4]) }, minLines = 3, modifier = Modifier.fillMaxWidth())
                            Button(
                                enabled = eventDateInput.isNotBlank() || eventScoreInput.isNotBlank() || eventNotesInput.isNotBlank(),
                                onClick = {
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
                        Card(modifier = Modifier.fillMaxWidth()) {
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
                            "Les routines enregistrées n’ont pas pu être lues. Aucune valeur par défaut ne sera sauvegardée pour protéger tes minuteries. Restaure une sauvegarde ZIP valide pour récupérer les routines.",
                            color = Color(0xFFFBBF24),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
                item {
                    Button(
                        onClick = {
                            val base = System.currentTimeMillis()
                            routineItems = routineItems.map {
                                if (it.enabled) {
                                    it.copy(
                                        endsAtMs = base + it.minutes * 60_000L,
                                        pausedRemainingMs = null
                                    )
                                } else {
                                    it
                                }
                            }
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
                                AppLanguage.EN -> "Start All Active Cycles"
                                AppLanguage.IT -> "Avvia tutti i cicli attivi"
                                AppLanguage.JA -> "有効なサイクルをすべて開始"
                                AppLanguage.KO -> "활성화된 모든 주기 시작"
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
                    Card(modifier = Modifier.fillMaxWidth()) {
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
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(when (currentLang) { AppLanguage.FR -> "Préparation SvS"; AppLanguage.TR -> "SvS Hazırlığı"; AppLanguage.RU -> "Подготовка к SvS"; AppLanguage.ZH -> "SvS 备战"; AppLanguage.DE -> "SvS-Vorbereitung"; AppLanguage.EN -> "SvS Preparation"; AppLanguage.IT -> "Preparazione SvS"; AppLanguage.JA -> "SvS準備"; AppLanguage.KO -> "SvS 준비" }, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text(when (currentLang) { AppLanguage.FR -> "Coche les préparatifs au fur et à mesure. Ton avancement est conservé sur cet appareil."; AppLanguage.TR -> "Hazırlıkları tamamladıkça işaretle. İlerlemen bu cihazda saklanır."; AppLanguage.RU -> "Отмечайте выполненные пункты. Прогресс сохраняется на этом устройстве."; AppLanguage.ZH -> "逐项勾选准备事项。进度保存在此设备上。"; AppLanguage.DE -> "Markiere erledigte Vorbereitungen. Dein Fortschritt wird auf diesem Gerät gespeichert."; AppLanguage.EN -> "Check off preparations as you complete them. Your progress is saved on this device."; AppLanguage.IT -> "Spunta le attività man mano che le completi. I progressi vengono salvati su questo dispositivo."; AppLanguage.JA -> "準備ができた項目にチェックを入れてください。進捗はこの端末に保存されます。"; AppLanguage.KO -> "준비를 마칠 때마다 체크하세요. 진행 상황은 이 기기에 저장됩니다." }, style = MaterialTheme.typography.bodySmall)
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
                            Text(when (currentLang) { AppLanguage.FR -> "${svsPreparationChecks.take(svsChecklistLabels.size).count { it }} / ${svsChecklistLabels.size} préparatifs terminés"; AppLanguage.TR -> "${svsPreparationChecks.take(svsChecklistLabels.size).count { it }} / ${svsChecklistLabels.size} hazırlık tamamlandı"; AppLanguage.RU -> "Выполнено: ${svsPreparationChecks.take(svsChecklistLabels.size).count { it }} из ${svsChecklistLabels.size}"; AppLanguage.ZH -> "已完成 ${svsPreparationChecks.take(svsChecklistLabels.size).count { it }} / ${svsChecklistLabels.size} 项准备"; AppLanguage.DE -> "${svsPreparationChecks.take(svsChecklistLabels.size).count { it }} / ${svsChecklistLabels.size} Vorbereitungen erledigt"; AppLanguage.EN -> "${svsPreparationChecks.take(svsChecklistLabels.size).count { it }} / ${svsChecklistLabels.size} preparations completed"; AppLanguage.IT -> "${svsPreparationChecks.take(svsChecklistLabels.size).count { it }} / ${svsChecklistLabels.size} preparativi completati"; AppLanguage.JA -> "${svsPreparationChecks.take(svsChecklistLabels.size).count { it }} / ${svsChecklistLabels.size} 項目完了"; AppLanguage.KO -> "${svsPreparationChecks.take(svsChecklistLabels.size).count { it }} / ${svsChecklistLabels.size}개 준비 완료" }, fontWeight = FontWeight.SemiBold)
                            OutlinedButton(
                                onClick = {
                                    onSvsPreparationChecksChange(List(svsChecklistLabels.size) { false })
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text(when (currentLang) { AppLanguage.FR -> "Réinitialiser la préparation"; AppLanguage.TR -> "Hazırlığı sıfırla"; AppLanguage.RU -> "Сбросить подготовку"; AppLanguage.ZH -> "重置准备进度"; AppLanguage.DE -> "Vorbereitung zurücksetzen"; AppLanguage.EN -> "Reset preparation"; AppLanguage.IT -> "Azzera preparazione"; AppLanguage.JA -> "準備状況をリセット"; AppLanguage.KO -> "준비 상태 초기화" }) }
                        }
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
                    AppLanguage.EN -> listOf("My goals", "Set your personal goals. They are saved on this device.", "Power goal", "Troop goal", "Resource goal")
                    AppLanguage.IT -> listOf("I miei obiettivi", "Imposta i tuoi obiettivi personali. Sono salvati su questo dispositivo.", "Obiettivo potenza", "Obiettivo truppe", "Obiettivo risorse")
                    AppLanguage.JA -> listOf("自分の目標", "個人目標を設定します。目標はこの端末に保存されます。", "戦力目標", "部隊目標", "資源目標")
                    AppLanguage.KO -> listOf("내 목표", "개인 목표를 설정하세요. 이 기기에 저장됩니다.", "전투력 목표", "병력 목표", "자원 목표")
                }
                item {
                    Card(Modifier.fillMaxWidth()) {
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

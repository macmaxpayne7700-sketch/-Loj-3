package com.landsofjail.assistant.ui

import java.text.NumberFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.landsofjail.assistant.model.AppLanguage
import com.landsofjail.assistant.model.CalculatorDataMode

import com.landsofjail.assistant.model.PlayerResourceStock
import com.landsofjail.assistant.model.ProgressionCatalog
import com.landsofjail.assistant.model.ProgressionCatalogRecord
import com.landsofjail.assistant.model.CostConfidence
import com.landsofjail.assistant.model.ForticladCatalog
import com.landsofjail.assistant.model.ForticladInventory
import com.landsofjail.assistant.data.ProgressionProfileStore
import com.landsofjail.assistant.model.ForticladSelection
import com.landsofjail.assistant.model.ProgressionCoach
import com.landsofjail.assistant.model.canonicalProgressionResourceId
import com.landsofjail.assistant.model.ProgressionDomain
import com.landsofjail.assistant.model.ProgressionStep
import com.landsofjail.assistant.model.ProgressionLevelRecord
import com.landsofjail.assistant.model.mergeProgressionLevelObservations
import com.landsofjail.assistant.model.latestBuildingObservation
import com.landsofjail.assistant.model.confirmedBuildingLevel
import com.landsofjail.assistant.model.canonicalProgressionBuildingId
import com.landsofjail.assistant.model.ProgressionObjective
import com.landsofjail.assistant.model.ProgressionPlayerProfile
import com.landsofjail.assistant.model.ResearchCatalog
import com.landsofjail.assistant.model.ResearchTree
import com.landsofjail.assistant.model.ResourceRecord
import com.landsofjail.assistant.model.mergeProgressionStocks
import com.landsofjail.assistant.model.upsertForticladInventoryStocks
import com.landsofjail.assistant.model.removeProgressionObjective
import com.landsofjail.assistant.model.upsertProgressionObjective
import com.landsofjail.assistant.model.sourcedPrerequisitesForRange

internal fun progressionNativeLabel(language: AppLanguage, english: String): String {
    val japanese = mapOf(
        "Food" to "食料", "Wood" to "木材", "Gasoline" to "ガソリン", "Steel" to "鋼材",
        "Troop quantity" to "兵士数", "unconfirmed" to "未確認", "unknown" to "不明",
        "owned" to "所持", "missing" to "不足", "Source" to "出典",
        "Logistics" to "兵站", "Economy" to "経済", "Military" to "軍事",
        "Forticlad Lab" to "Forticlad研究所", "Prisoner Armor Data" to "囚人アーマーデータ",
        "Power Modules" to "パワーモジュール", "Advanced Power Modules" to "上級パワーモジュール",
        "Core Chips" to "コアチップ", "Equipment EXP" to "装備EXP", "Magnets" to "磁石",
        "Potential Coils" to "潜在力コイル", "Precision Gears" to "精密ギア",
        "Hero Shards" to "英雄の欠片", "Forticlad Cores" to "Forticladコア",
        "Advanced Forticlad Cores" to "上級Forticladコア", " (confirm in-game)" to "（ゲーム内で確認）",
        "stock unknown" to "在庫不明", "Warden's Office" to "管理官事務所",
        "Shieldbearer Barracks" to "盾兵兵舎", "Bomber Barracks" to "爆撃兵兵舎",
        "Shooter Barracks" to "射撃兵兵舎", "Communication Center" to "通信センター",
        "Medical Station" to "医療所", "Command Center" to "司令センター",
        "Forticlad calculator" to "Forticlad計算機", "Choose a building." to "建物を選択してください。",
        "Current Forticlad level" to "現在のForticladレベル",
        "Level 30 is the starting point before Forticlad 1." to "レベル30がForticlad 1への開始地点です。",
        "Target level" to "目標レベル", "Stages already completed toward the next level (0–4)" to "次のレベルまでに完了した段階（0～4）",
        "Available inventory" to "所持在庫", "Advanced Cores" to "上級コア",
        "No published cost for this range; no estimate is invented." to "この範囲の公表コストはありません。推測値は表示しません。",
        "Included stages" to "対象段階", "Still needed" to "残り必要数",
        "Community-reference estimate, not verified in-game." to "コミュニティ資料に基づく推定値です。ゲーム内では未確認です。",
        "Laboratory" to "研究所", "Gate" to "門", "Kitchen" to "厨房", "Cell" to "独房",
        "Factory" to "工場", "Utility Room" to "ユーティリティ室", "Guard Room" to "警備室",
        "Inventory" to "倉庫", "Laundry" to "洗濯室", "Playground" to "遊び場",
        "Shower Room" to "シャワー室", "Cafeteria" to "食堂", "Cash" to "現金", "Diamonds" to "ダイヤモンド"
    )
    val korean = mapOf(
        "Food" to "식량", "Wood" to "목재", "Gasoline" to "휘발유", "Steel" to "강철",
        "Troop quantity" to "병력 수", "unconfirmed" to "미확인", "unknown" to "알 수 없음",
        "owned" to "보유", "missing" to "부족", "Source" to "출처",
        "Logistics" to "군수", "Economy" to "경제", "Military" to "군사",
        "Forticlad Lab" to "Forticlad 연구소", "Prisoner Armor Data" to "죄수 아머 데이터",
        "Power Modules" to "전투력 모듈", "Advanced Power Modules" to "고급 전투력 모듈",
        "Core Chips" to "코어 칩", "Equipment EXP" to "장비 경험치", "Magnets" to "자석",
        "Potential Coils" to "잠재력 코일", "Precision Gears" to "정밀 기어",
        "Hero Shards" to "영웅 조각", "Forticlad Cores" to "Forticlad 코어",
        "Advanced Forticlad Cores" to "고급 Forticlad 코어", " (confirm in-game)" to " (게임 내 확인)",
        "stock unknown" to "보유량 알 수 없음", "Warden's Office" to "관리관 사무실",
        "Shieldbearer Barracks" to "방패병 막사", "Bomber Barracks" to "폭격병 막사",
        "Shooter Barracks" to "사수 막사", "Communication Center" to "통신 센터",
        "Medical Station" to "의무실", "Command Center" to "지휘 센터",
        "Forticlad calculator" to "Forticlad 계산기", "Choose a building." to "건물을 선택하세요.",
        "Current Forticlad level" to "현재 Forticlad 레벨",
        "Level 30 is the starting point before Forticlad 1." to "레벨 30은 Forticlad 1 이전의 시작 단계입니다.",
        "Target level" to "목표 레벨", "Stages already completed toward the next level (0–4)" to "다음 레벨까지 완료한 단계(0~4)",
        "Available inventory" to "보유 재고", "Advanced Cores" to "고급 코어",
        "No published cost for this range; no estimate is invented." to "이 구간의 공식 비용이 공개되지 않아 임의로 추정하지 않습니다.",
        "Included stages" to "포함된 단계", "Still needed" to "추가 필요량",
        "Community-reference estimate, not verified in-game." to "커뮤니티 자료를 바탕으로 한 추정치이며 게임 내에서 확인되지 않았습니다.",
        "Laboratory" to "연구소", "Gate" to "문", "Kitchen" to "주방", "Cell" to "감방",
        "Factory" to "공장", "Utility Room" to "시설실", "Guard Room" to "경비실",
        "Inventory" to "창고", "Laundry" to "세탁실", "Playground" to "놀이터",
        "Shower Room" to "샤워실", "Cafeteria" to "구내식당", "Cash" to "현금", "Diamonds" to "다이아"
    )
    return when (language) {
        AppLanguage.JA -> japanese[english] ?: english
        AppLanguage.KO -> korean[english] ?: english
        else -> english
    }
}


private val progressionDomains = listOf(
    ProgressionDomain.BUILDING,
    ProgressionDomain.HERO,
    ProgressionDomain.RESEARCH,
    ProgressionDomain.ROBOT,
    ProgressionDomain.ROBOT_CORE,
    ProgressionDomain.EQUIPMENT,
    ProgressionDomain.TROOPS
)


private fun troopTrainingType(targetId: String) = when (targetId.trim().lowercase()) {
    "shieldbearer", "shield_bearer", "shield bearer", "bouclier", "boucliers", "infanterie" ->
        com.landsofjail.assistant.model.TroopTrainingType.SHIELDBEARER
    "bomber", "bombers", "bombardier", "bombardiers" ->
        com.landsofjail.assistant.model.TroopTrainingType.BOMBER
    "shooter", "shooters", "tireur", "tireurs", "tireur d'élite" ->
        com.landsofjail.assistant.model.TroopTrainingType.SHOOTER
    else -> null
}

internal fun progressionTierLabel(language: AppLanguage): String =
    if (language == AppLanguage.FR) "Palier" else "Tier"

internal fun troopUnlockRequirementLabel(
    type: com.landsofjail.assistant.model.TroopTrainingType,
    tier: Int,
    language: AppLanguage,
    original: String
): String {
    if (language != AppLanguage.FR) return original
    return when {
        tier == 11 -> when (type) {
            com.landsofjail.assistant.model.TroopTrainingType.SHIELDBEARER ->
                "Rechercher l'amélioration Bouclier dans le laboratoire Forticlad ; saison 4 ou ultérieure (selon la progression du serveur)."
            com.landsofjail.assistant.model.TroopTrainingType.BOMBER ->
                "Rechercher l'amélioration Artillerie dans le laboratoire Forticlad ; saison 4 ou ultérieure (selon la progression du serveur)."
            com.landsofjail.assistant.model.TroopTrainingType.SHOOTER ->
                "Rechercher l'amélioration Munitions dans le laboratoire Forticlad ; saison 4 ou ultérieure (selon la progression du serveur)."
        }
        tier in 1..10 -> {
            val barracks = when (type) {
                com.landsofjail.assistant.model.TroopTrainingType.SHIELDBEARER -> "Caserne des boucliers"
                com.landsofjail.assistant.model.TroopTrainingType.BOMBER -> "Caserne des bombardiers"
                com.landsofjail.assistant.model.TroopTrainingType.SHOOTER -> "Caserne des tireurs"
            }
            val level = when (tier) {
                1 -> 1
                2 -> 4
                3 -> 7
                4 -> 11
                5 -> 13
                6 -> 16
                7 -> 19
                8 -> 22
                9 -> 26
                else -> 30
            }
            "$barracks niveau $level."
        }
        else -> original
    }
}

internal fun troopTrainingUnitName(
    type: com.landsofjail.assistant.model.TroopTrainingType,
    tier: Int,
    language: AppLanguage,
    original: String
): String {
    if (language != AppLanguage.FR) return original
    val names = when (type) {
        com.landsofjail.assistant.model.TroopTrainingType.SHIELDBEARER -> listOf(
            "Bouclier junior", "Bouclier de raid", "Bouclier antiémeute", "Bouclier blindé",
            "Bouclier vétéran", "Bouclier spécial", "Bouclier d'élite", "Bouclier courageux",
            "Bouclier vaillant", "Bouclier as", "Bouclier bastion"
        )
        com.landsofjail.assistant.model.TroopTrainingType.BOMBER -> listOf(
            "Bombardier junior", "Bombardier de raid", "Bombardier antiémeute", "Bombardier blindé",
            "Bombardier vétéran", "Bombardier spécial", "Bombardier d'élite", "Bombardier courageux",
            "Bombardier vaillant", "Bombardier as", "Bombardier bastion"
        )
        com.landsofjail.assistant.model.TroopTrainingType.SHOOTER -> listOf(
            "Tireur junior", "Tireur de raid", "Tireur antiémeute", "Tireur blindé",
            "Tireur vétéran", "Tireur spécial", "Tireur d'élite", "Tireur courageux",
            "Tireur vaillant", "Tireur as", "Tireur bastion"
        )
    }
    return names.getOrNull(tier - 1) ?: original
}

private fun troopTrainingTypeLabel(
    type: com.landsofjail.assistant.model.TroopTrainingType,
    language: AppLanguage
): String = when (type) {
    com.landsofjail.assistant.model.TroopTrainingType.SHIELDBEARER -> when (language) {
        AppLanguage.FR -> "Boucliers"; AppLanguage.EN -> "Shieldbearers"; AppLanguage.DE -> "Schildträger"
        AppLanguage.TR -> "Kalkanlılar"; AppLanguage.RU -> "Щитоносцы"; AppLanguage.ZH -> "盾卫"; AppLanguage.IT -> "Scudieri"
        AppLanguage.JA -> "盾兵"
        AppLanguage.KO -> "방패병"
    }
    com.landsofjail.assistant.model.TroopTrainingType.BOMBER -> when (language) {
        AppLanguage.FR -> "Bombardiers"; AppLanguage.EN -> "Bombers"; AppLanguage.DE -> "Bomber"
        AppLanguage.TR -> "Bombacılar"; AppLanguage.RU -> "Бомбардировщики"; AppLanguage.ZH -> "轰炸兵"; AppLanguage.IT -> "Bombardieri"
        AppLanguage.JA -> "폭격병"
        AppLanguage.KO -> "폭격병"
    }
    com.landsofjail.assistant.model.TroopTrainingType.SHOOTER -> when (language) {
        AppLanguage.FR -> "Tireurs"; AppLanguage.EN -> "Shooters"; AppLanguage.DE -> "Schützen"
        AppLanguage.TR -> "Nişancılar"; AppLanguage.RU -> "Стрелки"; AppLanguage.ZH -> "射手"; AppLanguage.IT -> "Tiratori"
        AppLanguage.JA -> "射撃兵"
        AppLanguage.KO -> "사수"
    }
}

@Composable
private fun TroopTrainingCalculatorCard(
    goal: ProgressionObjective,
    profile: ProgressionPlayerProfile,
    language: AppLanguage,
    type: com.landsofjail.assistant.model.TroopTrainingType
) {
    var quantityText by remember(goal.targetId, goal.targetLevel) { mutableStateOf("100") }
    val quantity = quantityText.toLongOrNull()?.takeIf { it >= 0L }
    val tier = goal.targetLevel
    val plan = if (tier in 1..11 && quantity != null) {
        runCatching { com.landsofjail.assistant.model.TroopTrainingCatalog.calculate(type, tier, quantity) }.getOrNull()
    } else null
    val number = NumberFormat.getIntegerInstance()
    fun label(fr: String, en: String, de: String, tr: String, ru: String, zh: String, it: String) =
        when (language) {
            AppLanguage.FR -> fr; AppLanguage.EN -> en; AppLanguage.DE -> de
            AppLanguage.TR -> tr; AppLanguage.RU -> ru; AppLanguage.ZH -> zh; AppLanguage.IT -> it
            AppLanguage.JA -> progressionNativeLabel(language, en)
            AppLanguage.KO -> progressionNativeLabel(language, en)
        }
    val resourceLabels = mapOf(
        "food" to label("Nourriture", "Food", "Nahrung", "Yiyecek", "Еда", "食物", "Cibo"),
        "wood" to label("Bois", "Wood", "Holz", "Odun", "Дерево", "木材", "Legno"),
        "gasoline" to label("Essence", "Gasoline", "Benzin", "Benzin", "Бензин", "汽油", "Benzina"),
        "steel" to label("Acier", "Steel", "Stahl", "Çelik", "Сталь", "钢材", "Acciaio")
    )
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "${troopTrainingTypeLabel(type, language)} · ${progressionTierLabel(language)} $tier",
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = label(
                    "Coût d'entraînement par soldat, avant bonus de vitesse.",
                    "Training cost per troop, before speed bonuses.",
                    "Ausbildungskosten pro Truppe, vor Geschwindigkeitsboni.",
                    "Hız bonuslarından önce birlik başına eğitim maliyeti.",
                    "Стоимость обучения одного бойца до бонусов скорости.",
                    "每名士兵的训练费用，未计入速度加成。",
                    "Costo di addestramento per truppa, prima dei bonus velocità."
                ),
                style = MaterialTheme.typography.bodySmall
            )
            OutlinedTextField(
                value = quantityText,
                onValueChange = { value -> quantityText = value.filter { it.isDigit() }.take(18) },
                label = { Text(label("Nombre de soldats", "Troop quantity", "Truppenanzahl", "Birlik sayısı", "Количество бойцов", "士兵数量", "Numero truppe")) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            when {
                tier !in 1..11 -> Text(label(
                    "Palier inconnu : les données publiées couvrent I à XI.",
                    "Unknown tier: published data covers I to XI.",
                    "Unbekannter Tier: veröffentlichte Daten decken I bis XI ab.",
                    "Bilinmeyen kademe: yayımlanan veriler I–XI aralığını kapsar.",
                    "Неизвестный уровень: опубликованные данные охватывают I–XI.",
                    "未知等级：已发布数据覆盖 I 至 XI。",
                    "Tier sconosciuto: i dati pubblicati coprono I–XI."
                ))
                quantity == null -> Text(label(
                    "Saisis une quantité valide.",
                    "Enter a valid quantity.",
                    "Gib eine gültige Anzahl ein.",
                    "Geçerli bir miktar gir.",
                    "Укажи допустимое количество.",
                    "请输入有效数量。",
                    "Inserisci una quantità valida."
                ))
                plan != null -> {
                    Text(label(
                        "Déblocage : ${troopUnlockRequirementLabel(type, tier, language, plan.unlockRequirement)}",
                        "Unlock: ${plan.unlockRequirement}",
                        "Freischaltung: ${plan.unlockRequirement}",
                        "Açılma: ${plan.unlockRequirement}",
                        "Открытие: ${plan.unlockRequirement}",
                        "解锁条件：${plan.unlockRequirement}",
                        "Sblocco: ${plan.unlockRequirement}"
                    ))
                    val calculated = ProgressionCoach.calculate(
                        listOf(ProgressionStep(
                            id = "troop-training-${type.name.lowercase()}-$tier",
                            domain = ProgressionDomain.TROOPS,
                            itemName = troopTrainingUnitName(type, tier, language, plan.troopName),
                            fromLevel = tier - 1,
                            toLevel = tier,
                            costs = plan.requirements.map { (resource, amount) ->
                                com.landsofjail.assistant.model.ResourceCost(
                                    resource, amount, CostConfidence.COMMUNITY_REFERENCE, plan.sourceUrl
                                )
                            },
                            durationSeconds = plan.totalDurationSeconds
                        )),
                        profile.calculatorResourceStocks().map {
                            it.copy(resourceId = canonicalProgressionResourceId(it.resourceId))
                        }
                    )
                    calculated.requirements.forEach { requirement ->
                        val resource = resourceLabels[requirement.resourceId] ?: requirement.resourceId
                        val owned = requirement.ownedConfirmed?.let { number.format(it) }
                            ?: label("non confirmé", "unconfirmed", "unbestätigt", "doğrulanmadı", "не подтверждено", "未确认", "non confermato")
                        val missing = requirement.missing?.let { number.format(it) }
                            ?: label("inconnu", "unknown", "unbekannt", "bilinmiyor", "неизвестно", "未知", "sconosciuto")
                        Text("$resource : ${number.format(requirement.required)} · ${label("possédé", "owned", "vorhanden", "mevcut", "есть", "拥有", "disponibile")} $owned · ${label("manquant", "missing", "fehlend", "eksik", "не хватает", "缺少", "mancante")} $missing")
                    }
                    val duration = plan.totalDurationSeconds
                    Text(label(
                        "Temps cumulé de base (une file) : ${duration / 86400} j ${(duration % 86400) / 3600} h ${(duration % 3600) / 60} min ${duration % 60} s",
                        "Cumulative base time (one queue): ${duration / 86400} d ${(duration % 86400) / 3600} h ${(duration % 3600) / 60} min ${duration % 60} s",
                        "Kumulierte Grundzeit (eine Warteschlange): ${duration / 86400} T ${(duration % 86400) / 3600} Std. ${(duration % 3600) / 60} Min. ${duration % 60} Sek.",
                        "Birikimli temel süre (tek kuyruk): ${duration / 86400} g ${(duration % 86400) / 3600} sa ${(duration % 3600) / 60} dk ${duration % 60} sn",
                        "Суммарное базовое время (одна очередь): ${duration / 86400} д ${(duration % 86400) / 3600} ч ${(duration % 3600) / 60} мин ${duration % 60} с",
                        "累计基础训练时间（单个训练队列）：${duration / 86400} 天 ${(duration % 86400) / 3600} 小时 ${(duration % 3600) / 60} 分 ${duration % 60} 秒",
                        "Tempo base cumulativo (una coda): ${duration / 86400} g ${(duration % 86400) / 3600} h ${(duration % 3600) / 60} min ${duration % 60} s"
                    ))
                    Text(
                        text = "${label("Source", "Source", "Quelle", "Kaynak", "Источник", "来源", "Fonte")} : LOJ Wiki · ${plan.checkedOn}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (tier == 11) Text(label(
                        "Le palier XI dépend de la recherche du Laboratoire Forticlad et de la saison du serveur.",
                        "Tier XI depends on Forticlad Lab research and server season.",
                        "Tier XI hängt von Forticlad-Laborforschung und Serversaison ab.",
                        "XI. kademe Forticlad Laboratuvarı araştırmasına ve sunucu sezonuna bağlıdır.",
                        "XI уровень зависит от исследования лаборатории Forticlad и сезона сервера.",
                        "XI 阶取决于 Forticlad 实验室研究和服务器赛季。",
                        "Il tier XI dipende dalla ricerca del Laboratorio Forticlad e dalla stagione del server."
                    ), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

private fun progressionLabel(domain: ProgressionDomain, lang: AppLanguage): String = when (domain) {
    ProgressionDomain.BUILDING -> when (lang) {
        AppLanguage.FR -> "Bâtiment"; AppLanguage.EN -> "Building"; AppLanguage.DE -> "Gebäude"
        AppLanguage.TR -> "Bina"; AppLanguage.RU -> "Здание"; AppLanguage.ZH -> "建筑"; AppLanguage.IT -> "Edificio"
        AppLanguage.JA -> "建物"
        AppLanguage.KO -> "건물"
    }
    ProgressionDomain.HERO -> when (lang) {
        AppLanguage.FR -> "Héros"; AppLanguage.EN -> "Hero"; AppLanguage.DE -> "Held"
        AppLanguage.TR -> "Kahraman"; AppLanguage.RU -> "Герой"; AppLanguage.ZH -> "英雄"; AppLanguage.IT -> "Eroe"
        AppLanguage.JA -> "英雄"
        AppLanguage.KO -> "영웅"
    }
    ProgressionDomain.RESEARCH -> when (lang) {
        AppLanguage.FR -> "Recherche"; AppLanguage.EN -> "Research"; AppLanguage.DE -> "Forschung"
        AppLanguage.TR -> "Araştırma"; AppLanguage.RU -> "Исследование"; AppLanguage.ZH -> "研究"; AppLanguage.IT -> "Ricerca"
        AppLanguage.JA -> "研究"
        AppLanguage.KO -> "연구"
    }
    ProgressionDomain.ROBOT -> when (lang) {
        AppLanguage.FR -> "Robot"; AppLanguage.EN -> "Robot"; AppLanguage.DE -> "Roboter"
        AppLanguage.TR -> "Robot"; AppLanguage.RU -> "Робот"; AppLanguage.ZH -> "机器人"; AppLanguage.IT -> "Robot"
        AppLanguage.JA -> "ロボット"
        AppLanguage.KO -> "로봇"
    }
    ProgressionDomain.EQUIPMENT -> when (lang) {
        AppLanguage.FR -> "Équipement"; AppLanguage.EN -> "Equipment"; AppLanguage.DE -> "Ausrüstung"
        AppLanguage.TR -> "Ekipman"; AppLanguage.RU -> "Снаряжение"; AppLanguage.ZH -> "装备"; AppLanguage.IT -> "Equipaggiamento"
        AppLanguage.JA -> "装備"
        AppLanguage.KO -> "장비"
    }
    ProgressionDomain.TROOPS -> when (lang) {
        AppLanguage.FR -> "Troupes"; AppLanguage.EN -> "Troops"; AppLanguage.DE -> "Truppen"
        AppLanguage.TR -> "Birlikler"; AppLanguage.RU -> "Войска"; AppLanguage.ZH -> "部队"; AppLanguage.IT -> "Truppe"
        AppLanguage.JA -> "部隊"
        AppLanguage.KO -> "병력"
    }
    ProgressionDomain.ROBOT_CORE -> when (lang) {
        AppLanguage.FR -> "Noyaux robots"; AppLanguage.EN -> "Robot cores"; AppLanguage.DE -> "Roboterkerne"
        AppLanguage.TR -> "Robot çekirdekleri"; AppLanguage.RU -> "Ядра роботов"; AppLanguage.ZH -> "机器人核心"; AppLanguage.IT -> "Nuclei robot"
        AppLanguage.JA -> "ロボットコア"
        AppLanguage.KO -> "로봇 코어"
    }
}

internal fun frenchResearchCostSummary(value: String, language: AppLanguage): String {
    if (language != AppLanguage.FR) return value
    return value
        .replace(Regex("(?i)\\bGold Card\\b"), "Carte Or")
        .replace(Regex("(?i)\\bFood\\b"), "Nourriture")
        .replace(Regex("(?i)\\bWood\\b"), "Bois")
        .replace(Regex("(?i)\\bSteel\\b"), "Acier")
        .replace(Regex("(?i)\\bGasoline\\b"), "Essence")
        .replace(Regex("(?i)\\bHyperalloy\\b"), "Hyperalliage")
}

@Composable
private fun ResearchTreeSummaryCard(
    goal: ProgressionObjective,
    language: AppLanguage
) {
    val tree = ResearchCatalog.treeForTarget(goal.targetId) ?: return
    val summary = ResearchCatalog.aggregateSummary(tree)
    fun text(fr: String, en: String, de: String, tr: String, ru: String, zh: String, it: String) =
        when (language) {
            AppLanguage.FR -> fr; AppLanguage.EN -> en; AppLanguage.DE -> de
            AppLanguage.TR -> tr; AppLanguage.RU -> ru; AppLanguage.ZH -> zh; AppLanguage.IT -> it
            AppLanguage.JA -> progressionNativeLabel(language, en)
            AppLanguage.KO -> progressionNativeLabel(language, en)
        }
    val treeName = when (tree) {
        ResearchTree.LOGISTICS -> text("Logistique", "Logistics", "Logistik", "Lojistik", "Логистика", "后勤", "Logistica")
        ResearchTree.ECONOMY -> text("Économie", "Economy", "Wirtschaft", "Ekonomi", "Экономика", "经济", "Economia")
        ResearchTree.MILITARY -> text("Militaire", "Military", "Militär", "Askerî", "Военное дело", "军事", "Militare")
        ResearchTree.FORTICLAD -> text("Laboratoire Forticlad", "Forticlad Lab", "Forticlad-Labor", "Forticlad Laboratuvarı", "Лаборатория Forticlad", "Forticlad 实验室", "Laboratorio Forticlad")
    }
    val minDays = summary.minimumDurationSeconds / 86400L
    val maxDays = summary.maximumDurationSeconds / 86400L
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text(fr = "Aperçu de recherche : $treeName", en = "Research overview: $treeName",
                    de = "Forschungsübersicht: $treeName", tr = "Araştırma özeti: $treeName",
                    ru = "Обзор исследований: $treeName", zh = "研究概览：$treeName", it = "Panoramica ricerca: $treeName"),
                style = MaterialTheme.typography.titleMedium
            )
            Text(text(fr = "${tree.technologyCount} technologies · puissance totale ${NumberFormat.getIntegerInstance().format(summary.totalPower)}",
                en = "${tree.technologyCount} technologies · total power ${NumberFormat.getIntegerInstance().format(summary.totalPower)}",
                de = "${tree.technologyCount} Technologien · Gesamtstärke ${NumberFormat.getIntegerInstance().format(summary.totalPower)}",
                tr = "${tree.technologyCount} teknoloji · toplam güç ${NumberFormat.getIntegerInstance().format(summary.totalPower)}",
                ru = "${tree.technologyCount} технологий · общая мощь ${NumberFormat.getIntegerInstance().format(summary.totalPower)}",
                zh = "${tree.technologyCount} 项科技 · 总战力 ${NumberFormat.getIntegerInstance().format(summary.totalPower)}",
                it = "${tree.technologyCount} tecnologie · potenza totale ${NumberFormat.getIntegerInstance().format(summary.totalPower)}"))
            Text(text(fr = "Coûts agrégés publiés : ${frenchResearchCostSummary(summary.costSummary, language)}",
                en = "Published aggregate costs: ${summary.costSummary}",
                de = "Veröffentlichte Gesamtkosten: ${summary.costSummary}",
                tr = "Yayımlanan toplam maliyetler: ${summary.costSummary}",
                ru = "Опубликованные общие затраты: ${summary.costSummary}",
                zh = "已发布的总费用：${summary.costSummary}",
                it = "Costi aggregati pubblicati: ${summary.costSummary}"))
            Text(text = if (tree == ResearchTree.FORTICLAD) {
                text(fr = "Durée globale publiée : ${minDays} à ${maxDays} jours (dépend de la saison).",
                    en = "Published overall duration: ${minDays}–${maxDays} days (season-dependent).",
                    de = "Veröffentlichte Gesamtdauer: ${minDays}–${maxDays} Tage (saisonabhängig).",
                    tr = "Yayımlanan toplam süre: ${minDays}–${maxDays} gün (sezona bağlı).",
                    ru = "Опубликованная общая длительность: ${minDays}–${maxDays} дней (зависит от сезона).",
                    zh = "已公布总时长：${minDays}–${maxDays} 天（取决于赛季）。",
                    it = "Durata totale pubblicata: ${minDays}–${maxDays} giorni (dipende dalla stagione).")
            } else {
                val duration = tree.aggregateBaseDurationSeconds ?: 0L
                text(fr = "Durée globale publiée : ${duration / 86400L} jours ${(duration % 86400L) / 3600L} h.",
                    en = "Published overall duration: ${duration / 86400L} days ${(duration % 86400L) / 3600L} h.",
                    de = "Veröffentlichte Gesamtdauer: ${duration / 86400L} Tage ${(duration % 86400L) / 3600L} Std.",
                    tr = "Yayımlanan toplam süre: ${duration / 86400L} gün ${(duration % 86400L) / 3600L} sa.",
                    ru = "Опубликованная общая длительность: ${duration / 86400L} дн. ${(duration % 86400L) / 3600L} ч.",
                    zh = "已公布总时长：${duration / 86400L} 天 ${(duration % 86400L) / 3600L} 小时。",
                    it = "Durata totale pubblicata: ${duration / 86400L} giorni ${(duration % 86400L) / 3600L} h.")
            })
            Text(text(fr = "Source : ${tree.sourceUrl} · consultée le ${ResearchCatalog.overview(tree).checkedOn}",
                en = "Source: ${tree.sourceUrl} · checked ${ResearchCatalog.overview(tree).checkedOn}",
                de = "Quelle: ${tree.sourceUrl} · geprüft am ${ResearchCatalog.overview(tree).checkedOn}",
                tr = "Kaynak: ${tree.sourceUrl} · kontrol tarihi ${ResearchCatalog.overview(tree).checkedOn}",
                ru = "Источник: ${tree.sourceUrl} · проверено ${ResearchCatalog.overview(tree).checkedOn}",
                zh = "来源：${tree.sourceUrl} · 核查日期 ${ResearchCatalog.overview(tree).checkedOn}",
                it = "Fonte: ${tree.sourceUrl} · verificato il ${ResearchCatalog.overview(tree).checkedOn}"),
                style = MaterialTheme.typography.bodySmall)
            Text(text(fr = "Ces chiffres couvrent l'arbre entier : ils ne permettent pas de calculer une cible partielle. Les coûts par niveau et prérequis ne sont pas encore importés ; aucun coût individuel n'est estimé.",
                en = "These figures cover the entire tree and cannot calculate a partial target. Per-level costs and prerequisites are not imported; no individual cost is estimated.",
                de = "Diese Werte gelten für den gesamten Baum und berechnen kein Teilziel. Kosten je Stufe und Voraussetzungen sind nicht importiert.",
                tr = "Bu rakamlar tüm ağacı kapsar, kısmi hedef hesaplamaz. Seviye maliyetleri ve ön koşullar aktarılmadı; bireysel maliyet tahmin edilmez.",
                ru = "Эти данные относятся ко всему дереву и не рассчитывают частичную цель. Затраты по уровням и требования не импортированы.",
                zh = "这些数据涵盖整个科技树，不能用于计算部分目标。尚未导入逐级费用和前置条件，不会估算单项费用。",
                it = "Questi dati coprono l'intero albero e non calcolano un obiettivo parziale. Costi per livello e prerequisiti non sono importati."),
                style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun ProgressionCatalogGoalCard(
    goal: ProgressionObjective,
    profile: ProgressionPlayerProfile,
    catalog: List<ProgressionCatalogRecord>,
    language: AppLanguage
) {
    fun text(fr: String, en: String, de: String, tr: String, ru: String, zh: String, it: String) =
        when (language) {
            AppLanguage.FR -> fr; AppLanguage.EN -> en; AppLanguage.DE -> de
            AppLanguage.TR -> tr; AppLanguage.RU -> ru; AppLanguage.ZH -> zh; AppLanguage.IT -> it
            AppLanguage.JA -> progressionNativeLabel(language, en)
            AppLanguage.KO -> progressionNativeLabel(language, en)
        }

    val current = profile.confirmedLevel(goal.targetId)
    val target = goal.targetLevel
    val maxLevel = catalog.maxOfOrNull { it.step.toLevel } ?: 0
    val partialCurrentBand = current != null && catalog.any {
        it.step.fromLevel < current && current < it.step.toLevel
    }
    val partialTargetBand = catalog.any {
        it.step.fromLevel < target && target < it.step.toLevel
    }
    val belowFirstPublishedLevel = current != null && current < (catalog.minOfOrNull { it.step.fromLevel } ?: 0)
    val rows = current?.let { level ->
        catalog.filter { it.step.fromLevel >= level && it.step.toLevel <= target }
    }.orEmpty()
    val stocks = profile.calculatorResourceStocks().map {
        it.copy(resourceId = canonicalProgressionResourceId(it.resourceId))
    }
    val plan = ProgressionCoach.calculate(rows.map { it.step }, stocks)

    fun materialLabel(resourceId: String): String = when (canonicalProgressionResourceId(resourceId)) {
        "prisoner armor data" -> text("Données d'armure prisonnier", "Prisoner Armor Data", "Gefangenen-Rüstungsdaten",
            "Mahkûm Zırh Verisi", "Данные брони заключённых", "囚犯护甲数据", "Dati armatura detenuto")
        "power modules" -> text("Modules de puissance", "Power Modules", "Energiemodule",
            "Güç Modülleri", "Модули энергии", "能量模块", "Moduli di potenza")
        "advanced power modules" -> text("Modules de puissance avancés", "Advanced Power Modules", "Erweiterte Energiemodule",
            "Gelişmiş Güç Modülleri", "Улучшенные модули энергии", "高级能量模块", "Moduli di potenza avanzati")
        "core chips" -> text("Puces de noyau", "Core Chips", "Kernchips",
            "Çekirdek Çipleri", "Чипы ядра", "核心芯片", "Chip nucleo")
        "equipment exp" -> text("EXP d'équipement", "Equipment EXP", "Ausrüstungs-EP",
            "Ekipman TP", "Опыт снаряжения", "装备经验", "EXP equipaggiamento")
        "magnets" -> text("Aimants", "Magnets", "Magnete", "Mıknatıslar", "Магниты", "磁铁", "Magneti")
        "potential coils" -> text("Bobines de potentiel", "Potential Coils", "Potenzialspulen",
            "Potansiyel Bobinleri", "Катушки потенциала", "潜能线圈", "Bobine di potenziale")
        "precision gears" -> text("Engrenages de précision", "Precision Gears", "Präzisionszahnräder",
            "Hassas Dişliler", "Прецизионные шестерни", "精密齿轮", "Ingranaggi di precisione")
        "hero shards" -> text("Fragments de héros", "Hero Shards", "Heldenfragmente",
            "Kahraman Parçaları", "Осколки героев", "英雄碎片", "Frammenti eroe")
        "forticlad cores" -> text("Noyaux Forticlad", "Forticlad Cores", "Forticlad-Kerne", "Forticlad Çekirdekleri", "Ядра Forticlad", "Forticlad 核心", "Nuclei Forticlad")
        "advanced forticlad cores" -> text("Noyaux Forticlad avancés", "Advanced Forticlad Cores", "Erweiterte Forticlad-Kerne", "Gelişmiş Forticlad Çekirdekleri", "Улучшенные ядра Forticlad", "高级 Forticlad 核心", "Nuclei Forticlad avanzati")
        else -> resourceId
    }

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text(fr = "Calculateur : ${progressionLabel(goal.domain, language)} · ${goal.targetId}",
                    en = "Calculator: ${progressionLabel(goal.domain, language)} · ${goal.targetId}",
                    de = "Rechner: ${progressionLabel(goal.domain, language)} · ${goal.targetId}",
                    tr = "Hesaplayıcı: ${progressionLabel(goal.domain, language)} · ${goal.targetId}",
                    ru = "Калькулятор: ${progressionLabel(goal.domain, language)} · ${goal.targetId}",
                    zh = "计算器：${progressionLabel(goal.domain, language)} · ${goal.targetId}",
                    it = "Calcolatore: ${progressionLabel(goal.domain, language)} · ${goal.targetId}"),
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = "${catalog.first().sourceLabel} · ${catalog.first().checkedOn}",
                style = MaterialTheme.typography.bodySmall
            )
            val sourcedPrerequisites = sourcedPrerequisitesForRange(catalog, current, target)
            if (sourcedPrerequisites.isNotEmpty()) {
                Text(
                    text(fr = "Prérequis indiqués par la source", en = "Prerequisites stated by the source",
                        de = "Von der Quelle genannte Voraussetzungen", tr = "Kaynakta belirtilen ön koşullar",
                        ru = "Требования, указанные в источнике", zh = "来源注明的前置条件",
                        it = "Prerequisiti indicati dalla fonte"),
                    style = MaterialTheme.typography.labelLarge
                )
                sourcedPrerequisites.forEach { (level, note) ->
                    Text(
                        text = "Lv.$level · $note",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
            when {
                current == null -> Text(
                    text(fr = "Niveau actuel non confirmé : renseigne-le dans l'objectif.",
                        en = "Current level is not confirmed: enter it in the goal.",
                        de = "Das aktuelle Level ist nicht bestätigt: Gib es im Ziel ein.",
                        tr = "Mevcut seviye doğrulanmadı: hedefe gir.",
                        ru = "Текущий уровень не подтверждён: укажи его в цели.",
                        zh = "当前等级尚未确认，请在目标中填写。",
                        it = "Il livello attuale non è confermato: inseriscilo nell'obiettivo."),
                    style = MaterialTheme.typography.bodySmall
                )
                current != null && target <= current -> Text(
                    text(fr = "Objectif déjà atteint.", en = "Target already reached.", de = "Ziel bereits erreicht.",
                        tr = "Hedefe ulaşıldı.", ru = "Цель уже достигнута.", zh = "目标已达成。",
                        it = "Obiettivo già raggiunto."),
                    style = MaterialTheme.typography.bodySmall
                )
                target > maxLevel -> Text(
                    text(fr = "Les données publiées couvrent cette catégorie jusqu'au niveau $maxLevel. Les coûts suivants restent inconnus.",
                        en = "Published data covers this category only through level $maxLevel. Later costs remain unknown.",
                        de = "Veröffentlichte Daten decken diese Kategorie nur bis Level $maxLevel ab. Weitere Kosten sind unbekannt.",
                        tr = "Yayımlanan veriler bu kategoriyi yalnızca $maxLevel seviyesine kadar kapsar. Sonraki maliyetler bilinmiyor.",
                        ru = "Опубликованные данные охватывают эту категорию только до уровня $maxLevel. Дальнейшие затраты неизвестны.",
                        zh = "已发布数据仅覆盖此类别至 $maxLevel 级，之后费用未知。",
                        it = "I dati pubblicati coprono questa categoria solo fino al livello $maxLevel. I costi successivi sono sconosciuti."),
                    style = MaterialTheme.typography.bodySmall
                )
            }
            if (current != null && target > current) {
                if (partialCurrentBand || partialTargetBand || belowFirstPublishedLevel) {
                    Text(
                        text(fr = "La source publie des tranches complètes, pas un coût par niveau. Les tranches partielles ne sont pas proratisées et restent inconnues.",
                            en = "The source publishes complete bands, not per-level costs. Partial bands are not prorated and remain unknown.",
                            de = "Die Quelle veröffentlicht vollständige Bereiche, keine Kosten je Level. Teilbereiche werden nicht anteilig geschätzt.",
                            tr = "Kaynak seviye başına değil, tam aralıklar için maliyet yayımlar. Kısmi aralıklar oranlanmaz ve bilinmiyor kalır.",
                            ru = "Источник публикует стоимость полных диапазонов, а не отдельных уровней. Частичные диапазоны не пересчитываются.",
                            zh = "来源提供完整等级区间的费用，而非单级费用；部分区间不按比例估算。",
                            it = "La fonte pubblica costi per fasce complete, non per singolo livello. Le fasce parziali non vengono stimate proporzionalmente."),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                if (rows.isEmpty()) {
                    Text(
                        text(fr = "Aucune tranche complète disponible pour cette plage ; aucun coût n'est inventé.",
                            en = "No complete published band is available for this range; no cost is invented.",
                            de = "Für diesen Bereich ist kein vollständiger veröffentlichter Abschnitt verfügbar.",
                            tr = "Bu aralık için yayımlanmış tam bir kademe yok; maliyet uydurulmaz.",
                            ru = "Для этого диапазона нет полной опубликованной ступени; стоимость не выдумывается.",
                            zh = "此范围没有完整的已发布区间；不会虚构费用。",
                            it = "Non è disponibile una fascia pubblicata completa per questo intervallo; non vengono inventati costi."),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                plan.steps.forEach { step ->
                    val costs = step.costs.joinToString(" · ") { cost ->
                        val suffix = if (cost.confidence == CostConfidence.NEEDS_CONFIRMATION)
                            text(" (à confirmer)", " (confirm in-game)", " (im Spiel bestätigen)",
                                " (oyunda doğrula)", " (проверь в игре)", " (请在游戏中确认)", " (da confermare)")
                        else ""
                        "${materialLabel(cost.resourceId)} ${NumberFormat.getIntegerInstance().format(cost.quantity)}$suffix"
                    }
                    Text(
                        text = "${step.itemName} · ${step.fromLevel} → ${step.toLevel} : $costs",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                if (plan.unknownStepIds.isNotEmpty()) {
                    Text(
                        text(fr = "Certaines valeurs sont incertaines ou en conflit et sont exclues des totaux.",
                            en = "Some values are uncertain or conflicting and are excluded from totals.",
                            de = "Einige Werte sind unsicher oder widersprüchlich und werden nicht summiert.",
                            tr = "Bazı değerler belirsiz veya çelişkili; toplamlara dahil edilmez.",
                            ru = "Некоторые значения не подтверждены или противоречат друг другу и не входят в итоги.",
                            zh = "部分数值不确定或存在冲突，不计入总额。",
                            it = "Alcuni valori sono incerti o in conflitto e sono esclusi dai totali."),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                plan.requirements.forEach { requirement ->
                    val label = materialLabel(requirement.resourceId)
                    val required = NumberFormat.getIntegerInstance().format(requirement.required)
                    val stock = requirement.ownedConfirmed?.let { owned ->
                        val missing = NumberFormat.getIntegerInstance().format(requirement.missing ?: 0L)
                        "${text("posseduto", "owned", "vorhanden", "mevcut", "есть", "拥有", "disponibile")} ${NumberFormat.getIntegerInstance().format(owned)} · " +
                            "${text("mancante", "missing", "fehlen", "eksik", "не хватает", "缺少", "mancano")} $missing"
                    } ?: text("stock inconnu", "stock unknown", "Bestand unbekannt", "stok bilinmiyor",
                        "запас неизвестен", "库存未知", "scorta sconosciuta")
                    Text("$label : $required · $stock", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun ForticladPlannerCard(
    language: AppLanguage,
    profileId: String,
    inventory: ForticladInventory,
    savedBuildingId: String,
    savedCurrentLevel: Int,
    savedTargetLevel: Int,
    savedCompletedStages: Int,
    onSelectionChange: (String, Int, Int, Int) -> Unit,
    onInventoryChange: (ForticladInventory) -> Unit
) {
    var forticladStock by remember(profileId) { mutableStateOf(inventory.forticladCores.toString()) }
    var advancedStock by remember(profileId) { mutableStateOf(inventory.advancedCores.toString()) }
    LaunchedEffect(profileId, inventory) {
        val savedForticlad = inventory.forticladCores.toString()
        val savedAdvanced = inventory.advancedCores.toString()
        if (forticladStock != savedForticlad) forticladStock = savedForticlad
        if (advancedStock != savedAdvanced) advancedStock = savedAdvanced
    }
    var buildingId by remember(profileId) { mutableStateOf(savedBuildingId) }
    var currentLevel by remember(profileId) { mutableStateOf(ForticladSelection.normalizeCurrentLevel(savedCurrentLevel)) }
    var targetLevel by remember(profileId) { mutableStateOf(ForticladSelection.targetAfterCurrentChange(savedCurrentLevel, savedTargetLevel)) }
    var completedStages by remember(profileId) { mutableStateOf(ForticladSelection.normalizeCompletedSteps(savedCompletedStages)) }
    LaunchedEffect(profileId, savedBuildingId, savedCurrentLevel, savedTargetLevel, savedCompletedStages) {
        buildingId = savedBuildingId
        currentLevel = ForticladSelection.normalizeCurrentLevel(savedCurrentLevel)
        targetLevel = ForticladSelection.targetAfterCurrentChange(savedCurrentLevel, savedTargetLevel)
        completedStages = ForticladSelection.normalizeCompletedSteps(savedCompletedStages)
    }
    fun label(fr: String, en: String, de: String, tr: String, ru: String, zh: String, it: String) =
        when (language) {
            AppLanguage.FR -> fr; AppLanguage.EN -> en; AppLanguage.DE -> de
            AppLanguage.TR -> tr; AppLanguage.RU -> ru; AppLanguage.ZH -> zh; AppLanguage.IT -> it
            AppLanguage.JA -> progressionNativeLabel(language, en)
            AppLanguage.KO -> progressionNativeLabel(language, en)
        }
    fun buildingName(id: String) = when (id) {
        "wardens_office" -> label("Bureau du directeur", "Warden's Office", "Direktorenbüro", "Müdür Ofisi", "Офис директора", "典狱长办公室", "Ufficio del Direttore")
        "shieldbearer_barracks" -> label("Caserne de boucliers", "Shieldbearer Barracks", "Schildträger-Kaserne", "Kalkanlı Kışlası", "Казарма щитоносцев", "盾卫兵营", "Caserma scudieri")
        "bomber_barracks" -> label("Caserne de bombardiers", "Bomber Barracks", "Bomber-Kaserne", "Bombacı Kışlası", "Казарма бомбардировщиков", "轰炸兵营", "Caserma bombardieri")
        "shooter_barracks" -> label("Caserne de tireurs", "Shooter Barracks", "Schützenkaserne", "Nişancı Kışlası", "Казарма стрелков", "射手兵营", "Caserma tiratori")
        "communication_center" -> label("Centre des communications", "Communication Center", "Kommunikationszentrum", "İletişim Merkezi", "Центр связи", "通讯中心", "Centro comunicazioni")
        "medical_station" -> label("Infirmerie", "Medical Station", "Krankenstation", "Revir", "Медпункт", "医疗站", "Infermeria")
        "command_center" -> label("Centre de commandement", "Command Center", "Kommandozentrale", "Komuta Merkezi", "Командный центр", "指挥中心", "Centro di comando")
        else -> label("Laboratoire Forticlad", "Forticlad Lab", "Forticlad-Labor", "Forticlad Laboratuvarı", "Лаборатория Forticlad", "Forticlad 实验室", "Laboratorio Forticlad")
    }
    val estimate = ForticladCatalog.estimate(buildingId, currentLevel, completedStages, targetLevel)
    val inventory = ForticladInventory.parse(forticladStock, advancedStock)
    val missing = estimate?.let(inventory::missingFor)
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(label("Calculateur Forticlad", "Forticlad calculator", "Forticlad-Rechner", "Forticlad hesaplayıcı", "Калькулятор Forticlad", "Forticlad 计算器", "Calcolatore Forticlad"),
                style = MaterialTheme.typography.titleMedium)
            Text(label("Choisis un bâtiment.", "Choose a building.", "Gebäude auswählen.", "Bir bina seç.", "Выбери здание.", "选择建筑。", "Scegli un edificio."),
                style = MaterialTheme.typography.bodySmall)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(ForticladCatalog.eligibleBuildingIds.sorted()) { id ->
                    FilterChip(selected = buildingId == id, onClick = {
                        if (buildingId != id) {
                            buildingId = id
                            completedStages = 0
                            onSelectionChange(buildingId, currentLevel, targetLevel, completedStages)
                        }
                    }, label = { Text(buildingName(id)) })
                }
            }
            Text(label("Niveau Forticlad actuel", "Current Forticlad level", "Aktuelles Forticlad-Level", "Mevcut Forticlad seviyesi", "Текущий уровень Forticlad", "当前 Forticlad 等级", "Livello Forticlad attuale"))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.testTag("forticlad-current-level-row")) {
                items(ForticladSelection.currentLevels().toList()) { level ->
                    FilterChip(
                        selected = currentLevel == level,
                        onClick = {
                            val normalizedLevel = ForticladSelection.normalizeCurrentLevel(level)
                            if (currentLevel != normalizedLevel) completedStages = 0
                            currentLevel = normalizedLevel
                            targetLevel = ForticladSelection.targetAfterCurrentChange(currentLevel, targetLevel)
                            onSelectionChange(buildingId, currentLevel, targetLevel, completedStages)
                        },
                        modifier = Modifier.testTag("forticlad-current-level-$level"),
                        label = { Text(if (level == 0) "30" else level.toString()) }
                    )
                }
            }
            Text(label("Le niveau 30 est le point de départ avant Forticlad 1.", "Level 30 is the starting point before Forticlad 1.", "Level 30 ist der Ausgangspunkt vor Forticlad 1.", "Seviye 30, Forticlad 1 öncesindeki başlangıçtır.", "Уровень 30 — исходная точка перед Forticlad 1.", "30级是升级至 Forticlad 1 之前的起点。", "Il livello 30 è il punto di partenza prima di Forticlad 1."), style = MaterialTheme.typography.bodySmall)
            Text(label("Niveau cible", "Target level", "Ziel-Level", "Hedef seviye", "Целевой уровень", "目标等级", "Livello obiettivo"))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.testTag("forticlad-target-level-row")) {
                items(ForticladSelection.targetLevels(currentLevel).toList()) { level ->
                    FilterChip(selected = targetLevel == level, onClick = {
                        targetLevel = level
                        onSelectionChange(buildingId, currentLevel, targetLevel, completedStages)
                    },
                        modifier = Modifier.testTag("forticlad-target-level-$level"), label = { Text(level.toString()) })
                }
            }
            Text(label("Étapes déjà terminées vers le niveau suivant (0 à 4)",
                "Stages already completed toward the next level (0–4)",
                "Bereits abgeschlossene Stufen für das nächste Level (0–4)",
                "Sonraki seviyeye doğru tamamlanan aşamalar (0–4)",
                "Этапы, уже пройденные для следующего уровня (0–4)",
                "升至下一级已完成阶段（0–4）",
                "Fasi già completate verso il livello successivo (0–4)"))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                items(ForticladSelection.completedSteps().toList()) { stage ->
                    FilterChip(selected = completedStages == stage, onClick = {
                        completedStages = ForticladSelection.normalizeCompletedSteps(stage)
                        onSelectionChange(buildingId, currentLevel, targetLevel, completedStages)
                    }, label = { Text(stage.toString()) })
                }
            }
            Text(label("Stock disponible", "Available inventory", "Verfügbarer Bestand", "Mevcut stok", "Доступный запас", "可用库存", "Scorta disponibile"))
            OutlinedTextField(
                value = forticladStock,
                onValueChange = { value ->
                    val digits = value.filter(Char::isDigit)
                    forticladStock = digits
                    onInventoryChange(ForticladInventory.parse(digits, advancedStock))
                },
                label = { Text(label("Noyaux Forticlad", "Forticlad Cores", "Forticlad-Kerne", "Forticlad çekirdekleri", "Ядра Forticlad", "Forticlad 核心", "Nuclei Forticlad")) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = advancedStock,
                onValueChange = { value ->
                    val digits = value.filter(Char::isDigit)
                    advancedStock = digits
                    onInventoryChange(ForticladInventory.parse(forticladStock, digits))
                },
                label = { Text(label("Noyaux avancés", "Advanced Cores", "Erweiterte Kerne", "Gelişmiş çekirdekler", "Улучшенные ядра", "高级核心", "Nuclei avanzati")) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            if (estimate == null) {
                Text(label("Coût non publié pour cette plage : aucune estimation n'est inventée.",
                    "No published cost for this range; no estimate is invented.",
                    "Für diesen Bereich sind keine Kosten veröffentlicht; es wird nichts geschätzt.",
                    "Bu aralık için yayımlanmış maliyet yok; tahmin yapılmaz.",
                    "Для этого диапазона стоимость не опубликована; оценка не выдумывается.",
                    "此范围没有已发布费用；不会虚构估算。",
                    "Nessun costo pubblicato per questo intervallo; non viene inventata alcuna stima."),
                    style = MaterialTheme.typography.bodySmall)
            } else {
                Text("${label("Noyaux Forticlad", "Forticlad Cores", "Forticlad-Kerne", "Forticlad çekirdekleri", "Ядра Forticlad", "Forticlad 核心", "Nuclei Forticlad")}: ${NumberFormat.getIntegerInstance().format(estimate.forticladCores)}", modifier = Modifier.testTag("forticlad-estimated-forticlad-cores"))
                Text("${label("Noyaux avancés", "Advanced Cores", "Erweiterte Kerne", "Gelişmiş çekirdekler", "Улучшенные ядра", "高级核心", "Nuclei avanzati")}: ${NumberFormat.getIntegerInstance().format(estimate.advancedCores)}")
                Text(label("Étapes incluses", "Included stages", "Enthaltene Stufen", "Dahil edilen aşamalar", "Включённые этапы", "包含阶段", "Fasi incluse") + ": ${estimate.includedStages}")
                Text(label("Il te manque encore", "Still needed", "Noch benötigt", "Hâlâ gereken", "Ещё требуется", "仍需准备", "Ancora necessari"))
                Text("${label("Noyaux Forticlad", "Forticlad Cores", "Forticlad-Kerne", "Forticlad çekirdekleri", "Ядра Forticlad", "Forticlad 核心", "Nuclei Forticlad")}: ${NumberFormat.getIntegerInstance().format(missing?.forticladCores ?: 0L)}")
                Text("${label("Noyaux avancés", "Advanced Cores", "Erweiterte Kerne", "Gelişmiş çekirdekler", "Улучшенные ядра", "高级核心", "Nuclei avanzati")}: ${NumberFormat.getIntegerInstance().format(missing?.advancedCores ?: 0L)}")
                Text(label("Estimation issue d'une référence communautaire, non vérifiée en jeu.",
                    "Community-reference estimate, not verified in-game.",
                    "Schätzung aus Community-Quelle, nicht im Spiel bestätigt.",
                    "Topluluk kaynağı tahmini; oyunda doğrulanmadı.",
                    "Оценка по сообществу, не проверена в игре.",
                    "社区参考估算，未经游戏内验证。",
                    "Stima da fonte comunitaria, non verificata nel gioco."),
                    style = MaterialTheme.typography.bodySmall)
            }
            Text(estimate?.sourceUrl ?: ForticladCatalog.SOURCE_URL, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
fun ProgressionCoachScreen(
    profileId: String,
    language: AppLanguage,
    resources: List<ResourceRecord>,
    buildingObservations: List<ProgressionLevelRecord> = emptyList()
) {
    val context = LocalContext.current
    val profileStore = remember(context, profileId) { ProgressionProfileStore(context, profileId) }
    var profile by remember(profileId) {
        mutableStateOf(ProgressionPlayerProfile(profileId = profileId))
    }
    var profileLoaded by remember(profileId) { mutableStateOf(false) }
    LaunchedEffect(profileStore) {
        profile = profileStore.load()
        profileLoaded = true
    }
    LaunchedEffect(profile, profileLoaded) {
        if (profileLoaded) profileStore.save(profile)
    }
    LaunchedEffect(profileStore, profileLoaded, buildingObservations) {
        if (profileLoaded && buildingObservations.isNotEmpty()) {
            val mergedLevels = mergeProgressionLevelObservations(profile.levels, buildingObservations)
            if (mergedLevels != profile.levels) {
                profile = profile.copy(levels = mergedLevels, updatedAtEpochMillis = System.currentTimeMillis())
            }
        }
    }
    if (!profileLoaded) {
        Text("Loading progression profile…")
        return
    }
    var selectedDomain by remember(profileId) { mutableStateOf(ProgressionDomain.BUILDING) }
    var targetId by remember(profileId) { mutableStateOf("warden_office") }
    var currentLevel by remember(profileId) { mutableStateOf("") }
    var targetLevel by remember(profileId) { mutableStateOf("") }
    var statusMessage by remember(profileId) { mutableStateOf("") }
    val supportedBuildingGoal = profile.objectives.sortedByDescending { it.isPrimary }.firstOrNull {
        it.domain == ProgressionDomain.BUILDING &&
            it.targetId.trim().lowercase() in setOf(
                "lab", "laboratory", "labo", "laboratoire",
                "warden_office", "warden's office", "bureau_du_directeur", "bureau du directeur", "hq",
                "gate", "porte", "kitchen", "cuisine", "cell", "cellule",
                "factory", "usine", "utility_room", "utility room", "salle utilitaire",
                "guard_room", "guard room", "salle de garde",
                "inventory", "warehouse", "entrepot", "entrepôt", "lager",
                "laundry", "buanderie", "wäsche", "playground", "terrain de jeu", "spielplatz", "shower_room", "shower room", "douche", "shower", "cafeteria", "cafétéria", "cantine", "kafeterya",
                "medical_station", "medical station", "medical", "infirmerie", "krankenstation",
                "communication_center", "communication center", "communications center", "centre des communications", "kommunikationszentrum",
                "command_center", "command center", "centre de commandement", "kommandozentrale",
                "shieldbearer_barracks", "shieldbearer barracks", "caserne bouclier", "caserne des boucliers",
                "shooter_barracks", "shooter barracks", "caserne tireurs", "caserne des tireurs",
                "bomber_barracks", "bomber barracks", "caserne bombardiers", "caserne des bombardiers"
            )
    }
    val isLabGoal = supportedBuildingGoal?.targetId?.trim()?.lowercase()?.let {
        it in setOf("lab", "laboratory", "labo", "laboratoire")
    } == true
    val buildingTargetKey = supportedBuildingGoal?.targetId?.trim()?.lowercase().orEmpty()
    val isGateGoal = buildingTargetKey in setOf("gate", "porte")
    val buildingCatalog = when (buildingTargetKey) {
        "lab", "laboratory", "labo", "laboratoire" -> ProgressionCatalog.labBuilding
        "gate", "porte" -> ProgressionCatalog.gateBuilding
        "kitchen", "cuisine" -> ProgressionCatalog.kitchenBuilding
        "cell", "cellule" -> ProgressionCatalog.cellBuilding
        "factory", "usine" -> ProgressionCatalog.factoryBuilding
        "utility_room", "utility room", "salle utilitaire" -> ProgressionCatalog.utilityRoomBuilding
        "guard_room", "guard room", "salle de garde" -> ProgressionCatalog.guardRoomBuilding
        "inventory", "warehouse", "entrepot", "entrepôt", "lager" -> ProgressionCatalog.inventoryBuilding
        "laundry", "buanderie", "wäsche" -> ProgressionCatalog.laundryBuilding
        "playground", "terrain de jeu", "spielplatz" -> ProgressionCatalog.playgroundBuilding
        "shower_room", "shower room", "douche", "shower" -> ProgressionCatalog.showerRoomBuilding
        "cafeteria", "cafétéria", "cantine", "kafeterya" -> ProgressionCatalog.cafeteriaBuilding
        "medical_station", "medical station", "medical", "infirmerie", "krankenstation" -> ProgressionCatalog.medicalStationBuilding
        "communication_center", "communication center", "communications center", "centre des communications", "kommunikationszentrum" -> ProgressionCatalog.communicationCenterBuilding
        "command_center", "command center", "centre de commandement", "kommandozentrale" -> ProgressionCatalog.commandCenterBuilding
        "shieldbearer_barracks", "shieldbearer barracks", "caserne bouclier", "caserne des boucliers" -> ProgressionCatalog.shieldbearerBarrackBuilding
        "shooter_barracks", "shooter barracks", "caserne tireurs", "caserne des tireurs" -> ProgressionCatalog.shooterBarrackBuilding
        "bomber_barracks", "bomber barracks", "caserne bombardiers", "caserne des bombardiers" -> ProgressionCatalog.bomberBarrackBuilding
        "warden_office", "warden's office", "bureau_du_directeur", "bureau du directeur", "hq" -> ProgressionCatalog.wardensOffice
        else -> emptyList()
    }
    val buildingMaxLevel = buildingCatalog.maxOfOrNull { it.step.toLevel } ?: 0
    val buildingCurrentLevel = supportedBuildingGoal?.let { profile.confirmedBuildingLevel(it.targetId) }
    val latestBuildingObservation = supportedBuildingGoal?.let { profile.latestBuildingObservation(it.targetId) }
    val supportedNonBuildingGoals = profile.objectives
        .sortedByDescending { it.isPrimary }
        .filter { it.domain in setOf(
            ProgressionDomain.HERO,
            ProgressionDomain.ROBOT,
            ProgressionDomain.ROBOT_CORE,
            ProgressionDomain.EQUIPMENT,
            ProgressionDomain.RESEARCH,
            ProgressionDomain.TROOPS
        ) }
    fun text(fr: String, en: String, de: String, tr: String, ru: String, zh: String, it: String) =
        when (language) {
            AppLanguage.FR -> fr; AppLanguage.EN -> en; AppLanguage.DE -> de
            AppLanguage.TR -> tr; AppLanguage.RU -> ru; AppLanguage.ZH -> zh; AppLanguage.IT -> it
            AppLanguage.JA -> progressionNativeLabel(language, en)
            AppLanguage.KO -> progressionNativeLabel(language, en)
        }

    val buildingDisplayName = when (buildingTargetKey) {
        "lab", "laboratory", "labo", "laboratoire" -> text("Laboratoire", "Laboratory", "Labor", "Laboratuvar", "Лаборатория", "实验室", "Laboratorio")
        "gate", "porte" -> text("Porte", "Gate", "Tor", "Kapı", "Ворота", "大门", "Cancello")
        "kitchen", "cuisine" -> text("Cuisine", "Kitchen", "Küche", "Mutfak", "Кухня", "厨房", "Cucina")
        "cell", "cellule" -> text("Cellule", "Cell", "Zelle", "Hücre", "Камера", "牢房", "Cella")
        "factory", "usine" -> text("Usine", "Factory", "Fabrik", "Fabrika", "Фабрика", "工厂", "Fabbrica")
        "utility_room", "utility room", "salle utilitaire" -> text("Salle utilitaire", "Utility Room", "Geräteraum", "Malzeme Odası", "Подсобное помещение", "杂物间", "Locale attrezzi")
        "guard_room", "guard room", "salle de garde" -> text("Salle de garde", "Guard Room", "Wachraum", "Nöbetçi Odası", "Караульная", "警卫室", "Sala di guardia")
        "inventory", "warehouse", "entrepot", "entrepôt", "lager" -> text("Entrepôt", "Inventory", "Lager", "Depo", "Склад", "仓库", "Magazzino")
        "laundry", "buanderie", "wäsche" -> text("Buanderie", "Laundry", "Wäscherei", "Çamaşırhane", "Прачечная", "洗衣房", "Lavanderia")
        "playground", "terrain de jeu", "spielplatz" -> text("Terrain de jeu", "Playground", "Spielplatz", "Oyun alanı", "Игровая площадка", "游乐场", "Parco giochi")
        "shower_room", "shower room", "douche", "shower" -> text("Salle de douche", "Shower Room", "Duschraum", "Duş Odası", "Душевая", "淋浴间", "Sala docce")
        "cafeteria", "cafétéria", "cantine", "kafeterya" -> text("Cafétéria", "Cafeteria", "Kantine", "Kafeterya", "Столовая", "食堂", "Caffetteria")
        "medical_station", "medical station", "medical", "infirmerie", "krankenstation" -> text("Infirmerie", "Medical Station", "Krankenstation", "Revir", "Медпункт", "医疗站", "Infermeria")
        "communication_center", "communication center", "communications center", "centre des communications", "kommunikationszentrum" -> text("Centre des communications", "Communication Center", "Kommunikationszentrum", "İletişim Merkezi", "Центр связи", "通讯中心", "Centro comunicazioni")
        "command_center", "command center", "centre de commandement", "kommandozentrale" -> text("Centre de commandement", "Command Center", "Kommandozentrale", "Komuta Merkezi", "Командный центр", "指挥中心", "Centro di comando")
        "shieldbearer_barracks", "shieldbearer barracks", "caserne bouclier", "caserne des boucliers" -> text("Caserne de boucliers", "Shieldbearer Barracks", "Schildträger-Kaserne", "Kalkanlı Kışlası", "Казарма щитоносцев", "盾卫兵营", "Caserma scudieri")
        "shooter_barracks", "shooter barracks", "caserne tireurs", "caserne des tireurs" -> text("Caserne de tireurs", "Shooter Barracks", "Schützenkaserne", "Nişancı Kışlası", "Казарма стрелков", "射手兵营", "Caserma tiratori")
        "bomber_barracks", "bomber barracks", "caserne bombardiers", "caserne des bombardiers" -> text("Caserne de bombardiers", "Bomber Barracks", "Bomber-Kaserne", "Bombacı Kışlası", "Казарма бомбардировщиков", "轰炸兵营", "Caserma bombardieri")
        else -> text("Bureau du directeur", "Warden's Office", "Büro des Direktors", "Müdür Ofisi", "Офис директора", "典狱长办公室", "Ufficio del Direttore")
    }

    // Keep the coach inventory synchronized with every new resource capture.
    // Empty or uncertain OCR observations cannot erase confirmed quantities.
    LaunchedEffect(profileId, resources, profileLoaded) {
        if (!profileLoaded) return@LaunchedEffect
        val now = System.currentTimeMillis()
        var updatedProfile = profile
        val observedStocks = resources.mapNotNull { resource ->
            val quantity = resource.quantiteNumerique?.takeIf { it.isFinite() && it >= 0 }?.toLong()
            if (quantity == null) null else {
                updatedProfile = updatedProfile.recordResourceCapture(
                    resource.nom, quantity, resource.incertain, now
                )
                // Keep captures as suggestions in the legacy list; provenance
                // and mode-aware activation live in calculatorObservations.
                PlayerResourceStock(canonicalProgressionResourceId(resource.nom), quantity, false, now)
            }
        }
        val mergedStocks = mergeProgressionStocks(profile.resourceStocks, observedStocks)
        if (mergedStocks != profile.resourceStocks || updatedProfile != profile) {
            profile = updatedProfile.copy(resourceStocks = mergedStocks, updatedAtEpochMillis = now)
        }
    }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().heightIn(max = 640.dp).testTag("progression-coach-list")) {
        item {
            Text(
                text(fr = "Coach de progression", en = "Progression coach", de = "Fortschrittscoach",
                    tr = "İlerleme koçu", ru = "Помощник прогресса", zh = "成长助手", it = "Coach di progressione"),
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                text(fr = "Profil local : les objectifs et valeurs confirmées restent sur cet appareil.",
                    en = "Local profile: goals and confirmed values stay on this device.",
                    de = "Lokales Profil: Ziele und bestätigte Werte bleiben auf diesem Gerät.",
                    tr = "Yerel profil: hedefler ve onaylanan değerler bu cihazda kalır.",
                    ru = "Локальный профиль: цели и подтверждённые значения хранятся на устройстве.",
                    zh = "本地档案：目标和已确认的数据保存在此设备上。",
                    it = "Profilo locale: obiettivi e valori confermati restano su questo dispositivo."),
                style = MaterialTheme.typography.bodySmall
            )
        }
        item {
            Card(Modifier.fillMaxWidth().testTag("calculator-data-mode-card")) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text(fr = "Mode des calculateurs", en = "Calculator data mode", de = "Datenmodus der Rechner",
                            tr = "Hesaplayıcı veri modu", ru = "Режим данных калькуляторов", zh = "计算器数据模式", it = "Modalità dati calcolatori"),
                        style = MaterialTheme.typography.titleMedium
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item {
                        FilterChip(
                            selected = profile.calculatorDataMode == CalculatorDataMode.MANUAL,
                            onClick = { profile = profile.copy(calculatorDataMode = CalculatorDataMode.MANUAL, updatedAtEpochMillis = System.currentTimeMillis()) },
                            label = { Text(text(fr = "Manuel", en = "Manual", de = "Manuell", tr = "Manuel", ru = "Ручной", zh = "手动", it = "Manual")) },
                            modifier = Modifier.testTag("calculator-mode-manual")
                        )
                        }
                        item {
                        FilterChip(
                            selected = profile.calculatorDataMode == CalculatorDataMode.AUTOMATIC,
                            onClick = { profile = profile.copy(calculatorDataMode = CalculatorDataMode.AUTOMATIC, updatedAtEpochMillis = System.currentTimeMillis()) },
                            label = { Text(text(fr = "Automatique", en = "Automatic", de = "Automatisch", tr = "Otomatik", ru = "Автоматический", zh = "自动", it = "Automatico")) },
                            modifier = Modifier.testTag("calculator-mode-automatic")
                        )
                        }
                        item {
                        FilterChip(
                            selected = profile.calculatorDataMode == CalculatorDataMode.MIXED,
                            onClick = { profile = profile.copy(calculatorDataMode = CalculatorDataMode.MIXED, updatedAtEpochMillis = System.currentTimeMillis()) },
                            label = { Text(text(fr = "Mixte", en = "Mixed", de = "Gemischt", tr = "Karma", ru = "Смешанный", zh = "混合", it = "Misto")) },
                            modifier = Modifier.testTag("calculator-mode-mixed")
                        )
                        }
                    }
                    Text(
                        text = when (profile.calculatorDataMode) {
                            CalculatorDataMode.MANUAL -> text(fr = "Seules les valeurs saisies ou confirmées manuellement alimentent les calculateurs. Les captures restent conservées comme suggestions.",
                                en = "Only manually entered or confirmed values feed calculators. Captures remain saved as suggestions.",
                                de = "Nur manuell eingegebene oder bestätigte Werte fließen ein. Erfassungen bleiben Vorschläge.",
                                tr = "Hesaplayıcılara yalnızca manuel girilen veya onaylanan değerler aktarılır. Ekran okumaları öneri olarak saklanır.",
                                ru = "В расчёты попадают только введённые или подтверждённые вручную значения. Распознавания сохраняются как подсказки.",
                                zh = "只有手动输入或确认的数值会参与计算；截图识别结果保留为建议。",
                                it = "Nei calcoli entrano solo valori inseriti o confermati manualmente. Le acquisizioni restano suggerimenti.")
                            CalculatorDataMode.AUTOMATIC -> text(fr = "Les captures validées alimentent les calculateurs. Les valeurs incertaines restent exclues.",
                                en = "Validated captures feed calculators. Uncertain values remain excluded.",
                                de = "Bestätigte Erfassungen fließen ein. Unsichere Werte bleiben ausgeschlossen.",
                                tr = "Doğrulanmış ekran okumaları hesaplamalara girer. Belirsiz değerler hariç tutulur.",
                                ru = "Проверенные распознавания участвуют в расчётах. Неуверенные значения исключаются.",
                                zh = "已验证的截图识别结果参与计算；不确定的数值不会使用。",
                                it = "Le acquisizioni validate alimentano i calcoli. I valori incerti sono esclusi.")
                            CalculatorDataMode.MIXED -> text(fr = "Les captures validées complètent les champs inconnus. Les corrections manuelles restent prioritaires jusqu'à leur réinitialisation.",
                                en = "Validated captures fill unknown fields. Manual corrections stay authoritative until reset.",
                                de = "Bestätigte Erfassungen füllen unbekannte Felder. Manuelle Korrekturen bleiben bis zum Zurücksetzen vorrangig.",
                                tr = "Doğrulanmış okumalar bilinmeyen alanları doldurur. Manuel düzeltmeler sıfırlanana kadar önceliklidir.",
                                ru = "Проверенные распознавания заполняют неизвестные поля. Ручные исправления главнее до сброса.",
                                zh = "已验证的识别结果补充未知字段；手动修正会保持优先，直到重置。",
                                it = "Le acquisizioni validate completano i campi sconosciuti. Le correzioni manuali restano prioritarie fino al ripristino.")
                        },
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
        item {
            val forticladInventory = ForticladInventory(
                profile.confirmedStock("forticlad cores") ?: 0L,
                profile.confirmedStock("advanced forticlad cores") ?: 0L
            )
            ForticladPlannerCard(
                language = language,
                profileId = profileId,
                inventory = forticladInventory,
                savedBuildingId = profile.forticladBuildingId,
                savedCurrentLevel = profile.forticladCurrentLevel,
                savedTargetLevel = profile.forticladTargetLevel,
                savedCompletedStages = profile.forticladCompletedStages,
                onSelectionChange = { buildingId, currentLevel, targetLevel, completedStages ->
                    profile = profile.copy(
                        forticladBuildingId = buildingId,
                        forticladCurrentLevel = currentLevel,
                        forticladTargetLevel = targetLevel,
                        forticladCompletedStages = completedStages,
                        updatedAtEpochMillis = System.currentTimeMillis()
                    )
                },
                onInventoryChange = { updated ->
                    val now = System.currentTimeMillis()
                    profile = profile.copy(
                        resourceStocks = upsertForticladInventoryStocks(
                            profile.resourceStocks, updated.forticladCores, updated.advancedCores, now
                        ),
                        updatedAtEpochMillis = now
                    ).recordManualResourceValue("forticlad cores", updated.forticladCores, now)
                        .recordManualResourceValue("advanced forticlad cores", updated.advancedCores, now)
                }
            )
        }
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(text(fr = "Nouvel objectif", en = "New goal", de = "Neues Ziel", tr = "Yeni hedef", ru = "Новая цель", zh = "新目标", it = "Nuovo obiettivo"),
                        style = MaterialTheme.typography.titleMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(progressionDomains) { domain ->
                            FilterChip(
                                selected = selectedDomain == domain,
                                onClick = {
                                    if (selectedDomain != domain) {
                                        selectedDomain = domain
                                        targetId = ""
                                        currentLevel = ""
                                        targetLevel = ""
                                        statusMessage = ""
                                    }
                                },
                                label = { Text(progressionLabel(domain, language)) }
                            )
                        }
                    }
                    Text(
                        when (selectedDomain) {
                            ProgressionDomain.BUILDING -> text(
                                "Les coûts sourcés sont disponibles uniquement pour les bâtiments présents dans le catalogue. Les niveaux absents restent inconnus.",
                                "Sourced costs are available only for buildings present in the catalog. Missing levels remain unknown.",
                                "Belegte Kosten gibt es nur für Gebäude im Katalog. Fehlende Stufen bleiben unbekannt.",
                                "Kaynaklı maliyetler yalnızca katalogdaki binalar için vardır. Eksik seviyeler bilinmiyor.",
                                "Стоимость из источников доступна только для зданий в каталоге. Остальные уровни неизвестны.",
                                "仅目录中列出的建筑提供有来源的费用，缺失等级保持未知。",
                                "I costi documentati sono disponibili solo per gli edifici nel catalogo. I livelli mancanti restano sconosciuti."
                            )
                            ProgressionDomain.HERO -> text(
                                "Les fragments sont communs à tous les héros. Utilise l'étape 0–31 : 0 = non recruté, 1 = recruté, 31 = 5★.",
                                "Shard costs are shared by all heroes. Use stage 0–31: 0 = not recruited, 1 = recruited, 31 = 5★.",
                                "Splitterkosten sind für alle Helden gleich. Stufe 0–31: 0 = nicht rekrutiert, 1 = rekrutiert, 31 = 5★.",
                                "Parça maliyetleri tüm kahramanlarda aynıdır. 0–31 aşamasını kullan: 0 = alınmadı, 1 = alındı, 31 = 5★.",
                                "Стоимость осколков одинакова для всех героев. Этап 0–31: 0 — не нанят, 1 — нанят, 31 — 5★.",
                                "所有英雄的碎片费用相同。使用阶段 0–31：0=未招募，1=已招募，31=5★。",
                                "I costi dei frammenti sono uguali per tutti gli eroi. Usa la fase 0–31: 0 = non reclutato, 1 = reclutato, 31 = 5★."
                            )
                            ProgressionDomain.ROBOT -> text(
                                "Les coûts des robots sont publiés par tranches de 10 niveaux. Les tranches partielles ne sont pas estimées ; le coût des modules avancés 60–70 reste à confirmer.",
                                "Robot costs are published in 10-level bands. Partial bands are not estimated; the 60–70 Advanced Power Module value needs confirmation.",
                                "Roboterkosten sind in 10-Level-Bereichen veröffentlicht. Teilbereiche werden nicht geschätzt; der Wert für erweiterte Module 60–70 muss bestätigt werden.",
                                "Robot maliyetleri 10 seviyelik aralıklarla yayımlanır. Kısmi aralıklar tahmin edilmez; 60–70 gelişmiş modül değeri doğrulanmalıdır.",
                                "Стоимость роботов опубликована диапазонами по 10 уровней. Частичные диапазоны не оцениваются; значение улучшенных модулей 60–70 требует подтверждения.",
                                "机器人费用按 10 级区间发布，不估算部分区间；60–70 级高级能量模块费用待确认。",
                                "I costi dei robot sono pubblicati per fasce di 10 livelli. Le fasce parziali non vengono stimate; il valore dei moduli avanzati 60–70 va confermato."
                            )
                            ProgressionDomain.ROBOT_CORE -> text(
                                "Les coûts Core I–V sont par module : Solo, Barrière ou Formation.",
                                "Core I–V costs are per module: Solo, Barrier or Formation.",
                                "Core-I–V-Kosten gelten pro Modul: Solo, Barriere oder Formation.",
                                "Core I–V maliyetleri modül başınadır: Solo, Bariyer veya Formasyon.",
                                "Стоимость Core I–V указана за модуль: Solo, Barrier или Formation.",
                                "Core I–V 费用按单个模块计算：Solo、Barrier 或 Formation。",
                                "I costi Core I–V sono per modulo: Solo, Barriera o Formazione."
                            )
                            ProgressionDomain.EQUIPMENT -> text(
                                "Les promotions d'équipement sont publiées par tranches de 20 niveaux. Pour la réforme séparée, utilise l'identifiant « reform ».",
                                "Equipment promotions are published in 20-level bands. For the separate reform track, use ID “reform”.",
                                "Ausrüstungsaufwertungen sind in 20-Level-Bereichen veröffentlicht. Für die separate Reform verwende die ID „reform“.",
                                "Ekipman yükseltmeleri 20 seviyelik aralıklarla yayımlanır. Ayrı reform için “reform” kimliğini kullan.",
                                "Улучшение снаряжения опубликовано диапазонами по 20 уровней. Для отдельной реформы используй ID «reform».",
                                "装备晋升按 20 级区间发布。单独的改造路线请使用 ID“reform”。",
                                "Le promozioni dell'equipaggiamento sono pubblicate per fasce di 20 livelli. Per la riforma separata usa l'ID «reform»."
                            )
                            else -> text(
                                "Les objectifs de cette catégorie peuvent être enregistrés, mais son catalogue détaillé de coûts et prérequis reste à compléter.",
                                "Goals in this category can be saved, but its detailed cost and prerequisite catalog is still pending.",
                                "Ziele dieser Kategorie können gespeichert werden; der detaillierte Kosten- und Voraussetzungenkatalog fehlt noch.",
                                "Bu kategorideki hedefler kaydedilebilir; ayrıntılı maliyet ve ön koşul kataloğu henüz tamamlanmadı.",
                                "Цели этой категории можно сохранить, но подробный каталог затрат и требований еще не готов.",
                                "可以保存此类别的目标，但详细费用和前置条件目录仍待补充。",
                                "Gli obiettivi di questa categoria possono essere salvati, ma il catalogo dettagliato di costi e prerequisiti è ancora da completare."
                            )
                        },
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (selectedDomain == ProgressionDomain.TROOPS) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(com.landsofjail.assistant.model.TroopTrainingType.values().toList()) { type ->
                                FilterChip(
                                    selected = troopTrainingType(targetId) == type,
                                    onClick = { targetId = type.name.lowercase() },
                                    label = { Text(troopTrainingTypeLabel(type, language)) }
                                )
                            }
                        }
                    } else {
                        OutlinedTextField(
                            value = targetId,
                            onValueChange = { targetId = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text(text(fr = "Identifiant / nom (ex. ADA, Solo, casque, reform)", en = "ID / name (e.g. ADA, Solo, helmet, reform)", de = "ID / Name (z. B. ADA, Solo, Helm, reform)", tr = "Kimlik / ad (örn. ADA, Solo, miğfer, reform)", ru = "ID / название (например ADA, Solo, шлем, reform)", zh = "标识/名称（如 ADA、Solo、头盔、reform）", it = "ID / nome (es. ADA, Solo, elmo, reform)")) },
                            singleLine = true
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = currentLevel, onValueChange = { currentLevel = it.filter(Char::isDigit) },
                            modifier = Modifier.weight(1f), singleLine = true,
                            label = { Text(text(fr = "Niveau actuel", en = "Current level", de = "Aktuelles Level", tr = "Mevcut seviye", ru = "Текущий уровень", zh = "当前等级", it = "Livello attuale")) }
                        )
                        OutlinedTextField(
                            value = targetLevel, onValueChange = { targetLevel = it.filter(Char::isDigit) },
                            modifier = Modifier.weight(1f), singleLine = true,
                            label = { Text(text(fr = "Niveau cible", en = "Target level", de = "Ziel-Level", tr = "Hedef seviye", ru = "Целевой уровень", zh = "目标等级", it = "Livello obiettivo")) }
                        )
                    }
                    Button(
                        onClick = {
                            val target = targetLevel.toIntOrNull()
                            val current = currentLevel.toIntOrNull()
                            if (targetId.isNotBlank() && target != null && current != null && target > current) {
                                val id = "${selectedDomain.name.lowercase()}-${targetId.trim().lowercase()}-$target"
                                val now = System.currentTimeMillis()
                                val objectives = upsertProgressionObjective(
                                    profile.objectives,
                                    ProgressionObjective(
                                        id, selectedDomain, targetId.trim(), target,
                                        isPrimary = false, createdAtEpochMillis = now
                                    )
                                )
                                // Keep the confirmed level history; confirmedLevel() selects the newest
                                // confirmed record and ignores later uncertain observations.
                                val levels = profile.levels +
                                    ProgressionLevelRecord(targetId.trim(), current, true, now)
                                var updatedProfile = profile
                                val observedStocks = resources.mapNotNull { resource ->
                                    val quantity = resource.quantiteNumerique?.takeIf { it.isFinite() && it >= 0 }?.toLong()
                                    if (quantity == null) null else {
                                        updatedProfile = updatedProfile.recordResourceCapture(
                                            resource.nom, quantity, resource.incertain, now
                                        )
                                        PlayerResourceStock(canonicalProgressionResourceId(resource.nom), quantity, false, now)
                                    }
                                }
                                val stocks = mergeProgressionStocks(profile.resourceStocks, observedStocks)
                                profile = updatedProfile.copy(objectives = objectives, levels = levels,
                                    resourceStocks = stocks, updatedAtEpochMillis = now)
                                statusMessage = text(fr = "Objectif enregistré.", en = "Goal saved.", de = "Ziel gespeichert.",
                                    tr = "Hedef kaydedildi.", ru = "Цель сохранена.", zh = "目标已保存。", it = "Obiettivo salvato.")
                                currentLevel = ""
                                targetLevel = ""
                            } else {
                                statusMessage = text(fr = "Indique un niveau cible supérieur au niveau actuel.",
                                    en = "Enter a target level higher than the current level.",
                                    de = "Das Ziel-Level muss höher als das aktuelle Level sein.",
                                    tr = "Hedef seviye mevcut seviyeden yüksek olmalı.",
                                    ru = "Целевой уровень должен быть выше текущего.",
                                    zh = "目标等级必须高于当前等级。",
                                    it = "Il livello obiettivo deve essere superiore a quello attuale.")
                            }
                        }
                    ) {
                        Text(text(fr = "Enregistrer l’objectif", en = "Save goal", de = "Ziel speichern",
                            tr = "Hedefi kaydet", ru = "Сохранить цель", zh = "保存目标", it = "Salva obiettivo"))
                    }
                    if (statusMessage.isNotBlank()) Text(statusMessage, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        item {
            Text(text(fr = "Objectifs enregistrés", en = "Saved goals", de = "Gespeicherte Ziele",
                tr = "Kaydedilen hedefler", ru = "Сохранённые цели", zh = "已保存目标", it = "Obiettivi salvati"),
                style = MaterialTheme.typography.titleMedium)
        }
        if (profile.objectives.isEmpty()) {
            item {
                Text(text(fr = "Aucun objectif pour le moment.", en = "No goals yet.", de = "Noch keine Ziele.",
                    tr = "Henüz hedef yok.", ru = "Пока нет целей.", zh = "暂无目标。", it = "Nessun obiettivo."),
                    style = MaterialTheme.typography.bodySmall)
            }
        } else {
            items(profile.objectives.size) { index ->
                val goal = profile.objectives[index]
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Text("${progressionLabel(goal.domain, language)} · ${goal.targetId}",
                            style = MaterialTheme.typography.titleSmall)
                        val savedCurrentLevel = if (goal.domain == ProgressionDomain.BUILDING) {
                            profile.confirmedBuildingLevel(goal.targetId)
                        } else {
                            profile.confirmedLevel(goal.targetId)
                        }
                        Text(text(
                            fr = "Niveau actuel : ${savedCurrentLevel?.toString() ?: "inconnu"} · Cible : ${goal.targetLevel}",
                            en = "Current level: ${savedCurrentLevel?.toString() ?: "unknown"} · Target: ${goal.targetLevel}",
                            de = "Aktuelles Level: ${savedCurrentLevel?.toString() ?: "unbekannt"} · Ziel: ${goal.targetLevel}",
                            tr = "Mevcut seviye: ${savedCurrentLevel?.toString() ?: "bilinmiyor"} · Hedef: ${goal.targetLevel}",
                            ru = "Текущий уровень: ${savedCurrentLevel?.toString() ?: "неизвестно"} · Цель: ${goal.targetLevel}",
                            zh = "当前等级：${savedCurrentLevel?.toString() ?: "未知"} · 目标：${goal.targetLevel}",
                            it = "Livello attuale: ${savedCurrentLevel?.toString() ?: "sconosciuto"} · Obiettivo: ${goal.targetLevel}"
                        ))
                        if (goal.domain == ProgressionDomain.BUILDING) {
                            val observation = profile.latestBuildingObservation(goal.targetId)
                            if (observation != null) {
                                Text(text(
                                    fr = "Capture détectée : niveau ${observation.level} (non confirmé).",
                                    en = "Capture detected: level ${observation.level} (unconfirmed).",
                                    de = "Erkannt: Level ${observation.level} (unbestätigt).",
                                    tr = "Ekran görüntüsü: ${observation.level}. seviye (doğrulanmadı).",
                                    ru = "На снимке обнаружен уровень ${observation.level} (не подтверждён).",
                                    zh = "截图识别等级：${observation.level}（未确认）。",
                                    it = "Livello rilevato: ${observation.level} (non confermato)."
                                ), style = MaterialTheme.typography.bodySmall)
                                Button(onClick = {
                                    val now = System.currentTimeMillis()
                                    val confirmed = ProgressionLevelRecord(
                                        canonicalProgressionBuildingId(goal.targetId),
                                        observation.level,
                                        true,
                                        now
                                    )
                                    profile = profile.copy(
                                        levels = profile.levels + confirmed,
                                        updatedAtEpochMillis = now
                                    )
                                }) {
                                    Text(text(
                                        fr = "Confirmer le niveau détecté",
                                        en = "Confirm detected level",
                                        de = "Erkanntes Level bestätigen",
                                        tr = "Algılanan seviyeyi doğrula",
                                        ru = "Подтвердить обнаруженный уровень",
                                        zh = "确认识别等级",
                                        it = "Conferma il livello rilevato"
                                    ))
                                }
                            }
                        }
                        if (goal.isPrimary) Text(text(fr = "Objectif principal", en = "Primary goal", de = "Hauptziel",
                            tr = "Ana hedef", ru = "Основная цель", zh = "主要目标", it = "Obiettivo principale"),
                            color = MaterialTheme.colorScheme.primary)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = {
                                profile = profile.copy(objectives = profile.objectives.map {
                                    it.copy(isPrimary = it.id == goal.id)
                                }, updatedAtEpochMillis = System.currentTimeMillis())
                            }) {
                                Text(text(fr = "Principal", en = "Make primary", de = "Als Hauptziel", tr = "Ana yap",
                                    ru = "Сделать главной", zh = "设为主要目标", it = "Imposta principale"))
                            }
                            Button(onClick = {
                                profile = profile.copy(
                                    objectives = removeProgressionObjective(profile.objectives, goal.id),
                                    updatedAtEpochMillis = System.currentTimeMillis()
                                )
                            }) {
                                Text(text(fr = "Supprimer", en = "Delete", de = "Löschen", tr = "Sil", ru = "Удалить", zh = "删除", it = "Elimina"))
                            }
                        }
                    }
                }
            }
        }

        if (supportedBuildingGoal != null) {
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(text(fr = "Calculateur : $buildingDisplayName", en = "$buildingDisplayName calculator",
                            de = "$buildingDisplayName-Rechner", tr = "$buildingDisplayName hesaplayıcısı",
                            ru = "Калькулятор: $buildingDisplayName", zh = "$buildingDisplayName 计算器",
                            it = "Calcolatore: $buildingDisplayName"), style = MaterialTheme.typography.titleMedium)
                        Text(text(fr = "Référence communautaire LOJ Wiki · consultée le 25/11/2026 · temps de base sans bonus.",
                            en = "LOJ Wiki community reference · checked 25/11/2026 · base time before bonuses.",
                            de = "Community-Referenz LOJ Wiki · geprüft am 25.11.2026 · Grundzeit ohne Boni.",
                            tr = "LOJ Wiki topluluk kaynağı · 25.11.2026 tarihinde kontrol edildi · bonuslar hariç temel süre.",
                            ru = "Сообщество LOJ Wiki · проверено 25.11.2026 · базовое время без бонусов.",
                            zh = "LOJ Wiki 社区参考数据 · 2026/11/25 核对 · 不含加成的基础时间。",
                            it = "Riferimento community LOJ Wiki · verificato il 25/11/2026 · tempo base senza bonus."),
                            style = MaterialTheme.typography.bodySmall)
                        if (latestBuildingObservation != null) {
                            Text(text(
                                fr = "Capture détectée : niveau ${latestBuildingObservation.level} (non confirmé).",
                                en = "Capture detected: level ${latestBuildingObservation.level} (unconfirmed).",
                                de = "Erkannt: Level ${latestBuildingObservation.level} (unbestätigt).",
                                tr = "Ekran görüntüsü: ${latestBuildingObservation.level}. seviye (doğrulanmadı).",
                                ru = "На снимке обнаружен уровень ${latestBuildingObservation.level} (не подтверждён).",
                                zh = "截图识别等级：${latestBuildingObservation.level}（未确认）。",
                                it = "Livello rilevato: ${latestBuildingObservation.level} (non confermato)."
                            ), style = MaterialTheme.typography.bodySmall)
                            Button(onClick = {
                                val now = System.currentTimeMillis()
                                val confirmed = ProgressionLevelRecord(
                                    canonicalProgressionBuildingId(supportedBuildingGoal.targetId),
                                    latestBuildingObservation.level,
                                    true,
                                    now
                                )
                                profile = profile.copy(
                                    levels = profile.levels + confirmed,
                                    updatedAtEpochMillis = now
                                )
                            }) {
                                Text(text(
                                    fr = "Confirmer le niveau détecté",
                                    en = "Confirm detected level",
                                    de = "Erkanntes Level bestätigen",
                                    tr = "Algılanan seviyeyi doğrula",
                                    ru = "Подтвердить обнаруженный уровень",
                                    zh = "确认识别等级",
                                    it = "Conferma il livello rilevato"
                                ))
                            }
                        }
                        if (buildingCurrentLevel == null) {
                            Text(text(fr = "Niveau actuel non confirmé : renseigne-le dans l’objectif.",
                                en = "Current level is not confirmed: enter it in the goal.",
                                de = "Das aktuelle Level ist nicht bestätigt: Gib es im Ziel ein.",
                                tr = "Mevcut seviye doğrulanmadı: hedefe gir.",
                                ru = "Текущий уровень не подтверждён: укажи его в цели.",
                                zh = "当前等级尚未确认，请在目标中填写。",
                                it = "Il livello attuale non è confermato: inseriscilo nell'obiettivo."),
                                style = MaterialTheme.typography.bodySmall)
                        } else if (supportedBuildingGoal.targetLevel <= buildingCurrentLevel) {
                            Text(text(fr = "Objectif déjà atteint.", en = "Target already reached.", de = "Ziel bereits erreicht.",
                                tr = "Hedefe ulaşıldı.", ru = "Цель уже достигнута.", zh = "目标已达成。",
                                it = "Obiettivo già raggiunto."), style = MaterialTheme.typography.bodySmall)
                        } else if (supportedBuildingGoal.targetLevel > buildingMaxLevel) {
                            Text(text(fr = "Les données sourcées disponibles couvrent ce bâtiment jusqu’au niveau $buildingMaxLevel seulement. Les coûts suivants restent inconnus et ne sont pas estimés.",
                                en = "Sourced data currently covers this building only through level $buildingMaxLevel. Later costs remain unknown and are not estimated.",
                                de = "Belegte Daten decken dieses Gebäude nur bis Level $buildingMaxLevel ab. Weitere Kosten sind unbekannt.",
                                tr = "Kaynaklı veriler bu binayı yalnızca $buildingMaxLevel. seviyeye kadar kapsar. Sonraki maliyetler bilinmiyor.",
                                ru = "Источники содержат данные по этому зданию только до уровня $buildingMaxLevel. Дальнейшие затраты неизвестны.",
                                zh = "有来源的数据仅覆盖此建筑至 $buildingMaxLevel 级，之后费用未知，不作估算。",
                                it = "I dati documentati coprono questo edificio solo fino al livello $buildingMaxLevel. I costi successivi restano sconosciuti."),
                                style = MaterialTheme.typography.bodySmall)
                        } else {
                            val catalogRows = buildingCatalog
                                .filter { it.step.toLevel > buildingCurrentLevel && it.step.toLevel <= supportedBuildingGoal.targetLevel }
                            val steps = catalogRows.map { it.step }
                            val normalizedStocks = profile.calculatorResourceStocks().map {
                                it.copy(resourceId = canonicalProgressionResourceId(it.resourceId))
                            }
                            val plan = ProgressionCoach.calculate(steps, normalizedStocks)
                            val prerequisiteSummary = catalogRows.flatMap { it.prerequisiteNotes }.distinct()
                            if (prerequisiteSummary.isNotEmpty()) {
                                Text(text(fr = "Prérequis : ${prerequisiteSummary.joinToString()}",
                                    en = "Prerequisites: ${prerequisiteSummary.joinToString()}",
                                    de = "Voraussetzungen: ${prerequisiteSummary.joinToString()}",
                                    tr = "Ön koşullar: ${prerequisiteSummary.joinToString()}",
                                    ru = "Требования: ${prerequisiteSummary.joinToString()}",
                                    zh = "前置条件：${prerequisiteSummary.joinToString()}",
                                    it = "Prerequisiti: ${prerequisiteSummary.joinToString()}"),
                                    style = MaterialTheme.typography.bodySmall)
                            }
                            Text(text(fr = "$buildingDisplayName : $buildingCurrentLevel → ${supportedBuildingGoal.targetLevel}",
                                en = "$buildingDisplayName: $buildingCurrentLevel → ${supportedBuildingGoal.targetLevel}",
                                de = "$buildingDisplayName: $buildingCurrentLevel → ${supportedBuildingGoal.targetLevel}",
                                tr = "$buildingDisplayName: $buildingCurrentLevel → ${supportedBuildingGoal.targetLevel}",
                                ru = "$buildingDisplayName: $buildingCurrentLevel → ${supportedBuildingGoal.targetLevel}",
                                zh = "$buildingDisplayName：$buildingCurrentLevel → ${supportedBuildingGoal.targetLevel}",
                                it = "$buildingDisplayName: $buildingCurrentLevel → ${supportedBuildingGoal.targetLevel}"))
                            Text(text(fr = "Détail des étapes", en = "Step-by-step costs", de = "Kosten je Stufe",
                                tr = "Aşama maliyetleri", ru = "Стоимость каждого этапа", zh = "逐级费用", it = "Costi per livello"),
                                style = MaterialTheme.typography.titleSmall)
                            plan.steps.forEach { step ->
                                val stepCosts = step.costs.joinToString(" · ") { cost ->
                                    val resourceLabel = when (canonicalProgressionResourceId(cost.resourceId)) {
                                        "food" -> text("Nourriture", "Food", "Nahrung", "Yiyecek", "Еда", "食物", "Cibo")
                                        "wood" -> text("Bois", "Wood", "Holz", "Odun", "Дерево", "木材", "Legno")
                                        "steel" -> text("Acier", "Steel", "Stahl", "Çelik", "Сталь", "钢材", "Acciaio")
                                        "gasoline" -> text("Essence", "Gasoline", "Benzin", "Benzin", "Бензин", "汽油", "Benzina")
                                        "gold" -> text("Argent", "Cash", "Bargeld", "Nakit", "Наличные", "现金", "Contanti")
                                        "diamonds" -> text("Diamants", "Diamonds", "Diamanten", "Elmas", "Алмазы", "钻石", "Diamanti")
                                        else -> cost.resourceId
                                    }
                                    "$resourceLabel ${NumberFormat.getIntegerInstance().format(cost.quantity)}"
                                }
                                Text(text(fr = "Niv. ${step.fromLevel} → ${step.toLevel} : $stepCosts",
                                    en = "Lv. ${step.fromLevel} → ${step.toLevel}: $stepCosts",
                                    de = "Lvl. ${step.fromLevel} → ${step.toLevel}: $stepCosts",
                                    tr = "Sv. ${step.fromLevel} → ${step.toLevel}: $stepCosts",
                                    ru = "Ур. ${step.fromLevel} → ${step.toLevel}: $stepCosts",
                                    zh = "等级 ${step.fromLevel} → ${step.toLevel}：$stepCosts",
                                    it = "Liv. ${step.fromLevel} → ${step.toLevel}: $stepCosts"),
                                    style = MaterialTheme.typography.bodySmall)
                                catalogRows.firstOrNull { it.step.id == step.id }
                                    ?.prerequisiteNotes
                                    ?.takeIf { it.isNotEmpty() }
                                    ?.let { prerequisites ->
                                        Text(text(fr = "Prérequis : ${prerequisites.joinToString()}",
                                            en = "Prerequisites: ${prerequisites.joinToString()}",
                                            de = "Voraussetzungen: ${prerequisites.joinToString()}",
                                            tr = "Ön koşullar: ${prerequisites.joinToString()}",
                                            ru = "Требования: ${prerequisites.joinToString()}",
                                            zh = "前置条件：${prerequisites.joinToString()}",
                                            it = "Prerequisiti: ${prerequisites.joinToString()}"),
                                            style = MaterialTheme.typography.labelSmall)
                                    }
                            }
                            plan.requirements.forEach { requirement ->
                                val label = when (requirement.resourceId) {
                                    "food" -> text("Nourriture", "Food", "Nahrung", "Yiyecek", "Еда", "食物", "Cibo")
                                    "wood" -> text("Bois", "Wood", "Holz", "Odun", "Дерево", "木材", "Legno")
                                    "steel" -> text("Acier", "Steel", "Stahl", "Çelik", "Сталь", "钢材", "Acciaio")
                                    "gasoline" -> text("Essence", "Gasoline", "Benzin", "Benzin", "Бензин", "汽油", "Benzina")
                                    "gold" -> text("Argent liquide", "Cash", "Bargeld", "Nakit", "Наличные", "现金", "Contanti")
                                    "diamonds" -> text("Diamants", "Diamonds", "Diamanten", "Elmas", "Алмазы", "钻石", "Diamanti")
                                    else -> requirement.resourceId
                                }
                                val required = NumberFormat.getIntegerInstance().format(requirement.required)
                                val owned = requirement.ownedConfirmed?.let { NumberFormat.getIntegerInstance().format(it) }
                                val missing = requirement.missing?.let { NumberFormat.getIntegerInstance().format(it) }
                                Text(if (owned == null) "$label : $required · " +
                                    text("stock inconnu", "stock unknown", "Bestand unbekannt", "stok bilinmiyor", "запас неизвестен", "库存未知", "scorta sconosciuta")
                                    else "$label : $required · " +
                                    text("possédé", "owned", "vorhanden", "mevcut", "есть", "拥有", "disponibile") + " $owned · " +
                                    text("manque", "missing", "fehlen", "eksik", "не хватает", "缺少", "mancano") + " $missing")
                            }
                            plan.totalKnownDurationSeconds?.let { duration ->
                                Text(text(fr = "Temps de base : ${duration / 86400} j ${(duration % 86400) / 3600} h ${(duration % 3600) / 60} min",
                                    en = "Base time: ${duration / 86400} d ${(duration % 86400) / 3600} h ${(duration % 3600) / 60} min",
                                    de = "Grundzeit: ${duration / 86400} T ${(duration % 86400) / 3600} Std. ${(duration % 3600) / 60} Min.",
                                    tr = "Temel süre: ${duration / 86400} g ${(duration % 86400) / 3600} sa ${(duration % 3600) / 60} dk",
                                    ru = "Базовое время: ${duration / 86400} д ${(duration % 86400) / 3600} ч ${(duration % 3600) / 60} мин",
                                    zh = "基础时间：${duration / 86400} 天 ${(duration % 86400) / 3600} 小时 ${(duration % 3600) / 60} 分",
                                    it = "Tempo base: ${duration / 86400} g ${(duration % 86400) / 3600} h ${(duration % 3600) / 60} min"))
                            }
                            Text(text(fr = "Coûts issus d’une référence communautaire, non testés en direct dans le jeu. Vérifie les prérequis du Bureau du directeur avant l’amélioration.",
                                en = "Costs come from a community reference, not live in-game testing. Check Warden's Office prerequisites before upgrading.",
                                de = "Kosten aus Community-Referenz, nicht live im Spiel getestet. Voraussetzungen des Büros vor dem Upgrade prüfen.",
                                tr = "Maliyetler topluluk kaynağından alınmıştır, oyunda canlı test edilmemiştir. Yükseltmeden önce gereksinimleri kontrol et.",
                                ru = "Стоимость взята из сообщества, не проверена в игре. Перед улучшением проверь требования.",
                                zh = "费用来自社区参考，未经游戏内实时测试。升级前请确认典狱长办公室前置条件。",
                                it = "Costi da una fonte community, non testati in gioco. Verifica i prerequisiti prima di migliorare."),
                                style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
        items(supportedNonBuildingGoals.size) { index ->
            val goal = supportedNonBuildingGoals[index]
            val catalog = when (goal.domain) {
                ProgressionDomain.HERO -> ProgressionCatalog.heroShardProgression
                ProgressionDomain.ROBOT -> ProgressionCatalog.robotLeveling
                ProgressionDomain.ROBOT_CORE -> ProgressionCatalog.robotCore
                ProgressionDomain.EQUIPMENT -> if (goal.targetId.trim().lowercase() in
                    setOf("reform", "equipment_reform", "reformation")
                ) ProgressionCatalog.heroEquipmentReform else ProgressionCatalog.heroEquipmentLeveling
                else -> emptyList()
            }
            val trainingType = if (goal.domain == ProgressionDomain.TROOPS) troopTrainingType(goal.targetId) else null
            if (trainingType != null) {
                TroopTrainingCalculatorCard(goal, profile, language, trainingType)
            } else if (goal.domain == ProgressionDomain.RESEARCH &&
                ResearchCatalog.treeForTarget(goal.targetId) != null) {
                ResearchTreeSummaryCard(goal, language)
            } else if (catalog.isNotEmpty()) {
                ProgressionCatalogGoalCard(goal, profile, catalog, language)
            } else {
                val current = profile.confirmedLevel(goal.targetId)
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "${progressionLabel(goal.domain, language)} · ${goal.targetId}",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = if (current == null) {
                                text(
                                    "Niveau actuel non confirmé · cible : ${goal.targetLevel}.",
                                    "Current level unconfirmed · target: ${goal.targetLevel}.",
                                    "Aktuelles Level unbestätigt · Ziel: ${goal.targetLevel}.",
                                    "Mevcut seviye doğrulanmadı · hedef: ${goal.targetLevel}.",
                                    "Текущий уровень не подтверждён · цель: ${goal.targetLevel}.",
                                    "当前等级未确认 · 目标：${goal.targetLevel}。",
                                    "Livello attuale non confermato · obiettivo: ${goal.targetLevel}."
                                )
                            } else {
                                text(
                                    "Progression : $current → ${goal.targetLevel}.",
                                    "Progress: $current → ${goal.targetLevel}.",
                                    "Fortschritt: $current → ${goal.targetLevel}.",
                                    "İlerleme: $current → ${goal.targetLevel}.",
                                    "Прогресс: $current → ${goal.targetLevel}.",
                                    "进度：$current → ${goal.targetLevel}。",
                                    "Progressione: $current → ${goal.targetLevel}."
                                )
                            },
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            text = text(
                                "Catalogue de coûts et prérequis sourcés non encore intégré. Aucun coût, durée ou prérequis n'est estimé ; cet objectif sert uniquement au suivi du niveau.",
                                "Sourced cost and prerequisite catalogue not integrated yet. No cost, duration or prerequisite is estimated; this goal currently tracks level only.",
                                "Belegter Kosten- und Voraussetzungskatalog noch nicht integriert. Kosten, Dauer und Voraussetzungen werden nicht geschätzt; dieses Ziel verfolgt vorerst nur das Level.",
                                "Kaynaklı maliyet ve ön koşul kataloğu henüz entegre edilmedi. Maliyet, süre veya ön koşul tahmin edilmez; bu hedef şimdilik yalnızca seviyeyi izler.",
                                "Каталог подтверждённых затрат и требований ещё не подключён. Стоимость, время и требования не оцениваются; цель пока отслеживает только уровень.",
                                "尚未接入有来源的费用和前置条件目录。不估算费用、时间或前置条件；此目标目前仅跟踪等级。",
                                "Il catalogo dei costi e dei prerequisiti con fonti non è ancora integrato. Non vengono stimati costi, durata o prerequisiti; per ora l'obiettivo segue solo il livello."
                            ),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }
        item {
            Spacer(Modifier.height(4.dp))
            Text(text(fr = "Ressources connues", en = "Known resources", de = "Bekannte Ressourcen",
                tr = "Bilinen kaynaklar", ru = "Известные ресурсы", zh = "已知资源", it = "Risorse note"),
                style = MaterialTheme.typography.titleMedium)
            val confirmed = profile.calculatorResourceStocks()
            val excludedResourceIds = profile.resourceStocks.filterNot { it.confirmed }
                .map { canonicalProgressionResourceId(it.resourceId) }
                .distinct()
                .filter { profile.confirmedStock(it) == null }
            if (confirmed.isEmpty() && excludedResourceIds.isEmpty()) {
                Text(text(fr = "Aucun stock confirmé. Les captures incertaines ne sont pas utilisées.",
                    en = "No confirmed stock. Uncertain captures are not used.",
                    de = "Kein bestätigter Bestand. Unsichere Erfassungen werden nicht verwendet.",
                    tr = "Onaylanmış stok yok. Belirsiz ekran okumaları kullanılmaz.",
                    ru = "Нет подтверждённых запасов. Неуверенные распознавания не учитываются.",
                    zh = "没有已确认库存。不会使用不确定的截图识别结果。",
                    it = "Nessuna scorta confermata. Le letture incerte non vengono utilizzate."),
                    style = MaterialTheme.typography.bodySmall)
            } else {
                confirmed.forEach { stock ->
                    val resourceLabel = when (canonicalProgressionResourceId(stock.resourceId)) {
                        "food" -> text("Nourriture", "Food", "Nahrung", "Yiyecek", "Еда", "食物", "Cibo")
                        "wood" -> text("Bois", "Wood", "Holz", "Odun", "Дерево", "木材", "Legno")
                        "steel" -> text("Acier", "Steel", "Stahl", "Çelik", "Сталь", "钢材", "Acciaio")
                        "gasoline" -> text("Essence", "Gasoline", "Benzin", "Benzin", "Бензин", "汽油", "Benzina")
                        "gold" -> text("Argent liquide", "Cash", "Bargeld", "Nakit", "Наличные", "现金", "Contanti")
                        "diamonds" -> text("Diamants", "Diamonds", "Diamanten", "Elmas", "Алмазы", "钻石", "Diamanti")
                        "forticlad cores" -> text("Noyaux Forticlad", "Forticlad Cores", "Forticlad-Kerne", "Forticlad Çekirdekleri", "Ядра Forticlad", "Forticlad 核心", "Nuclei Forticlad")
                        "advanced forticlad cores" -> text("Noyaux Forticlad avancés", "Advanced Forticlad Cores", "Erweiterte Forticlad-Kerne", "Gelişmiş Forticlad Çekirdekleri", "Улучшенные ядра Forticlad", "高级 Forticlad 核心", "Nuclei Forticlad avanzati")
                        else -> stock.resourceId
                    }
                    Text("$resourceLabel: ${NumberFormat.getIntegerInstance().format(stock.quantity)}")
                }
                if (excludedResourceIds.isNotEmpty()) {
                    Text(text(fr = "\${excludedResourceIds.size} capture(s) non validée(s) ou non utilisable(s) dans ce mode.",
                        en = "\${excludedResourceIds.size} capture(s) are unvalidated or unavailable in this mode.",
                        de = "\${excludedResourceIds.size} Erfassungen sind unbestätigt oder in diesem Modus nicht verfügbar.",
                        tr = "\${excludedResourceIds.size} kayıt doğrulanmadı veya bu modda kullanılamıyor.",
                        ru = "Не подтверждено или недоступно в этом режиме: \${excludedResourceIds.size}.",
                        zh = "\${excludedResourceIds.size} 项识别未验证或在此模式下不可用。",
                        it = "\${excludedResourceIds.size} acquisizioni non validate o non disponibili in questa modalità."),
                        style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        item {
            Text(text(fr = "Les coûts et prérequis détaillés seront affichés quand les données du jeu seront sourcées et vérifiées. Aucun coût inconnu n’est estimé.",
                en = "Detailed costs and prerequisites will appear when game data is sourced and verified. Unknown costs are never estimated.",
                de = "Detaillierte Kosten und Voraussetzungen erscheinen nach Quellenprüfung. Unbekannte Kosten werden nicht geschätzt.",
                tr = "Ayrıntılı maliyetler ve ön koşullar, oyun verileri doğrulandığında gösterilir. Bilinmeyen maliyetler tahmin edilmez.",
                ru = "Подробные затраты и требования появятся после проверки данных. Неизвестные затраты не оцениваются.",
                zh = "游戏数据经来源核实后才显示详细成本和前置条件；不会估算未知成本。",
                it = "Costi e prerequisiti dettagliati appariranno quando i dati saranno verificati. I costi sconosciuti non vengono stimati."),
                style = MaterialTheme.typography.bodySmall)
        }
    }
}

package com.landsofjail.assistant.model

import kotlinx.serialization.Serializable

enum class AppLanguage(val code: String, val label: String, val wikiPrefix: String) {
    FR("fr", "FR", "/fr"),
    TR("tr", "TR", "/tr"),
    RU("ru", "RU", "/ru"),
    ZH("zh-CN", "ZH", "/zh-cn"),
    DE("de", "DE", "/de"),
    EN("en", "EN", ""),
    IT("it", "IT", "/it")
}

enum class PlayerRole(val labelFr: String, val descriptionFr: String) {
    LEADER_RALLIEMENT("Leader de ralliement", "Optimise la capacité de ralliement et les dégâts de groupe."),
    ASSAUT_DPS("Assaut / DPS", "Maximise les dégâts bruts en escarmouche et duel."),
    DEFENSEUR_GARNISON("Défenseur / Garnison", "Protège la base avec tanks, boucliers et contre-attaques."),
    SOUTIEN_CONTROLE("Soutien / Contrôle", "Soins, réductions de dégâts et effets de contrôle."),
    POLYVALENT_F2P("Polyvalent / F2P", "Progression équilibrée et gestion stricte des ressources.")
}

enum class AdviceMode(
    val apiId: String,
    val searchKeyword: String,
    val wikiSlugs: List<String>,
    val labelFr: String,
    val labelTr: String,
    val labelRu: String,
    val labelZh: String,
    val labelDe: String,
    val labelEn: String,
    val labelIt: String
) {
    TRIAL_CAGE(
        apiId = "trial_cage",
        searchKeyword = "cage",
        wikiSlugs = listOf("/events/ultimate-trial/", "/guides/ultimate-trial/", "/events/"),
        labelFr = "Trial Cage",
        labelTr = "Deneme Kafesi",
        labelRu = "Испытание клетки",
        labelZh = "终极试炼",
        labelDe = "Trial Cage",
        labelEn = "Trial Cage",
        labelIt = "Gabbia della Prova"
    ),
    CRYSTAL_CLASH(
        apiId = "crystal_clash",
        searchKeyword = "crystal clash",
        wikiSlugs = listOf("/events/crystal-clash/", "/events/"),
        labelFr = "Crystal Clash",
        labelTr = "Kristal Çatışması",
        labelRu = "Кристальная схватка",
        labelZh = "水晶争夺战",
        labelDe = "Kristallkampf",
        labelEn = "Crystal Clash",
        labelIt = "Scontro Cristallino"
    ),
    SANDSEA_CONQUEST(
        apiId = "sandsea_conquest",
        searchKeyword = "sandsea",
        wikiSlugs = listOf("/events/sandsea-conquest/", "/events/"),
        labelFr = "Conquête de sable",
        labelTr = "Kum Denizi Fethi",
        labelRu = "Песчаное море",
        labelZh = "沙海征服",
        labelDe = "Sandmeer",
        labelEn = "Sandsea Conquest",
        labelIt = "Conquista del Mare di Sabbia"
    ),
    SVS(
        apiId = "svs",
        searchKeyword = "svs",
        wikiSlugs = listOf("/events/supreme-honor/", "/events/"),
        labelFr = "SvS / Honneur",
        labelTr = "SvS / Yüce Onur",
        labelRu = "SvS / Высшее отличие",
        labelZh = "跨服战 SvS",
        labelDe = "SvS / Ehre",
        labelEn = "SvS / Supreme Honor",
        labelIt = "SvS / Onore Supremo"
    ),
    TURMOIL_SURGE(
        apiId = "turmoil_surge",
        searchKeyword = "turmoil",
        wikiSlugs = listOf("/events/turmoil-surge/", "/events/"),
        labelFr = "Turmoil Surge",
        labelTr = "Kargaşa Dalgası",
        labelRu = "Волна смуты",
        labelZh = "动乱危机",
        labelDe = "Turmoil Surge",
        labelEn = "Turmoil Surge",
        labelIt = "Ondata del Tumulto"
    ),
    GORILLA_LEGION(
        apiId = "gorilla_legion",
        searchKeyword = "gorilla legion",
        wikiSlugs = listOf("/events/gorilla-legion/", "/events/"),
        labelFr = "Gorilla Legion",
        labelTr = "Goril Lejyonu",
        labelRu = "Легион горилл",
        labelZh = "大猩猩军团",
        labelDe = "Gorilla-Legion",
        labelEn = "Gorilla Legion",
        labelIt = "Legione dei Gorilla"
    ),
    GOLD_HUNTER(
        apiId = "gold_hunter",
        searchKeyword = "gold hunter",
        wikiSlugs = listOf("/events/gold-hunter/", "/guides/gold-hunter/", "/events/"),
        labelFr = "Gold Hunter",
        labelTr = "Altın Avcısı",
        labelRu = "Охотник за золотом",
        labelZh = "黄金猎人",
        labelDe = "Goldjäger",
        labelEn = "Gold Hunter",
        labelIt = "Cacciatore d'Oro"
    );

    fun titleFor(lang: AppLanguage): String = when (lang) {
        AppLanguage.FR -> labelFr
        AppLanguage.TR -> labelTr
        AppLanguage.RU -> labelRu
        AppLanguage.ZH -> labelZh
        AppLanguage.DE -> labelDe
        AppLanguage.EN -> labelEn
        AppLanguage.IT -> labelIt
    }

    fun briefFor(lang: AppLanguage): String = when (this) {
        TRIAL_CAGE -> when (lang) {
            AppLanguage.FR -> "Coach distinct : chef = choisir les 3 héros réellement présents dans le profil et vérifier leurs compétences de guerre ; participant = choisir le premier héros possédé et confirmer sa compétence dans Rally Bonus. Comparer les bonus pour éviter les doublons. Ratios candidats : 0/10/90, 1/9/90 sous conditions, ou 0/0/100 ; vérifier la règle et les rapports en jeu. En Cage, le score porte sur les dégâts infligés : les bonus de défense ou de PV ne sont pas des dégâts. Vérifier les compétences et niveaux des héros du profil : ADA apporte un soutien offensif, tandis qu’EDWIN peut renforcer les dégâts tactiques au tour 3."
            AppLanguage.TR -> "Lider: profilde gerçekten bulunan üç kahramanı ve Savaş becerilerini seç. Katılımcı: sahip olunan ilk kahramanı seç ve Rally Bonus'ta becerisinin uygulandığını doğrula. Aynı bonusları tekrarlama. 0/10/90, koşullu 1/9/90 veya 0/0/100 oranlarını oyun raporlarıyla doğrula; evrensel oran doğrulanmadı. Cage puanı verilen hasara dayanır; savunma veya HP desteği doğrudan hasar değildir. Profilindeki kahramanların gerçek beceri seviyelerini kontrol et: ADA saldırı desteği sağlar; EDWIN 3. turda taktik hasarı artırabilir."
            AppLanguage.RU -> "Лидер: выбери трёх героев, действительно имеющихся в профиле, и их военные навыки. Участник: выбери первого героя из профиля и проверь применение его навыка в Rally Bonus. Избегай повторения бонусов. Соотношения 0/10/90, условное 1/9/90 или 0/0/100 проверяй по игровым отчётам. В Cage оценивается нанесённый урон: бонусы защиты или HP сами по себе не являются уроном. Проверяй реальные навыки и уровни героев профиля: ADA усиливает атакующую поддержку, а EDWIN может повысить тактический урон на 3-м ходу."
            AppLanguage.ZH -> "队长：选择档案中实际拥有的三名英雄及其战争技能。参与者：选择已拥有的首位英雄，并在集结加成中确认其技能生效。避免重复相同增益。0/10/90、条件式1/9/90或0/0/100比例都需通过游戏战报验证。Cage评分看造成的伤害；防御或生命值辅助本身不等于伤害。请核实档案英雄的实际技能与等级：ADA提供进攻辅助，EDWIN可在第3回合提高战术伤害。"
            AppLanguage.DE -> "Anführer: drei tatsächlich im Profil vorhandene Helden und ihre Kriegstalente auswählen. Teilnehmer: einen besessenen Helden wählen und die Anwendung seines Talents unter Rally Bonus prüfen. Doppelte Boni vermeiden. Verhältnisse 0/10/90, bedingt 1/9/90 oder 0/0/100 anhand von Kampfberichten prüfen. In Cage zählt verursachter Schaden; Verteidigungs- oder LP-Unterstützung ist selbst kein Schaden. Tatsächliche Fähigkeiten und Stufen der Profilhelden prüfen: ADA bietet offensive Unterstützung, EDWIN kann den taktischen Schaden in Runde 3 erhöhen."
            AppLanguage.IT -> "Leader: scegli tre eroi realmente presenti nel profilo e verifica le loro abilità di guerra. Partecipante: scegli un eroe posseduto e conferma la sua abilità in Rally Bonus. Evita bonus duplicati. Verifica nei rapporti di battaglia i rapporti 0/10/90, 1/9/90 condizionale e 0/0/100. In Cage conta il danno inflitto: i bonus di difesa o HP non sono danno. Verifica abilità e livelli effettivi degli eroi del profilo: ADA offre supporto offensivo, EDWIN può aumentare i danni tattici al turno 3."
            AppLanguage.EN -> "Leader: choose three heroes actually present in the profile and verify their War skills. Joiner: choose an owned first hero and confirm its skill under Rally Bonus. Avoid duplicate bonuses. Treat 0/10/90, conditional 1/9/90, and 0/0/100 as candidates to verify in battle reports. Cage scoring is based on damage dealt; defense or HP support is not damage by itself. Verify the actual skills and levels of heroes in the profile: ADA provides offensive support, while EDWIN can increase tactical damage on turn 3."
        }
        CRYSTAL_CLASH -> when (lang) {
            AppLanguage.FR -> "Capturez Crystal Prisons, Ironholds & Energy Hubs en Phase 1, poussez Central Ironprison en Phase 2 et utilisez les fenêtres de soin (~12 min)."
            AppLanguage.TR -> "1. Aşamada Crystal Prisons ve Energy Hubs alın, 2. Aşamada Central Ironprison’a yüklenin ve iyileşme sürelerini kullanın."
            AppLanguage.RU -> "В 1-й фазе берите Crystal Prisons и Energy Hubs, во 2-й — Central Ironprison, используя окна лечения."
            AppLanguage.ZH -> "第1阶段夺取Crystal Prisons与Energy Hubs，第2阶段强攻Central Ironprison并利用治疗窗口。"
            AppLanguage.DE -> "Phase 1 Crystal Prisons & Energy Hubs sichern, Phase 2 Central Ironprison angreifen, Heilzyklen nutzen."
            AppLanguage.IT -> "Conquista Crystal Prisons, Ironholds ed Energy Hubs nella fase 1, attacca Central Ironprison nella fase 2 e sfrutta i cicli di cura di 12 minuti."
            AppLanguage.EN -> "Secure Crystal Prisons, Ironholds & Energy Hubs in Phase 1, push Central Ironprison in Phase 2, use 12-min healing cycles."
        }
        SANDSEA_CONQUEST -> when (lang) {
            AppLanguage.FR -> "Économisez le Carburant (Fuel) sur les routes, protégez les Vessel Stations, capturez les Phares et poussez vers S100 avec le Tacticien."
            AppLanguage.TR -> "Yakıtı (Fuel) koruyun, Gemi İstasyonlarını savunun, Deniz Fenerlerini alın ve Taktikçi ile S100'e ilerleyin."
            AppLanguage.RU -> "Экономьте топливо, защищайте станции судов, захватывайте маяки и атакуйте S100 с тактиком."
            AppLanguage.ZH -> "节省队伍燃料，保护船坞站点，占领灯塔，配合战术官推进至S100。"
            AppLanguage.DE -> "Treibstoff sparen, Vessel Stations schützen, Leuchttürme einnehmen und koordiniert auf S100 vorrücken."
            AppLanguage.IT -> "Risparmia il carburante della squadra sulle strade di sabbia, proteggi le Vessel Stations, conquista i fari e coordina l'avanzata verso S100."
            AppLanguage.EN -> "Save squad Fuel on sand roads, protect Vessel Stations, capture Lighthouses and coordinate pushes toward S100."
        }
        SVS -> when (lang) {
            AppLanguage.FR -> "Optimisez la puissance avant le matchmaking, gardez accélérations & éclats pour la Préparation, puis défendez/attaquez en Phase Guerre."
            AppLanguage.TR -> "Eşleşme öncesi gücü düzenleyin, hızlandırma ve parçaları Hazırlık Aşamasına saklayın, Savaşta saldırın/savunun."
            AppLanguage.RU -> "Оптимизируйте силу до подбора, копите ускорения и осколки к фазе подготовки, затем воюйте в фазе войны."
            AppLanguage.ZH -> "匹配前优化战力，加速道具和碎片留给准备阶段，战争阶段协同攻防。"
            AppLanguage.DE -> "Macht vor Matchmaking prüfen, Beschleuniger/Splitter für Vorbereitung sparen, dann Kriegsphase."
            AppLanguage.IT -> "Gestisci la potenza prima del matchmaking, conserva accelerazioni e frammenti degli eroi per la fase di preparazione, poi combatti nella fase di guerra."
            AppLanguage.EN -> "Manage matchmaking power, save speedups & hero shards for Preparation Phase, then fight in War Phase."
        }
        TURMOIL_SURGE -> when (lang) {
            AppLanguage.FR -> "Défense d'alliance : séparer garnison personnelle, renfort d'un allié et défense des deux Tourelles. Vagues 7/14/17 : joueurs en ligne ; vagues 10/20 : tourelles. Minyeon & Taehun (Bombardier) sont un candidat : compétence 1 annoncée à +30 % de dégâts contre les ennemis du Tumulte, à vérifier au niveau réel et dans le rapport. Aucun ratio universel confirmé : calculer selon l'effectif, les consignes et les troupes disponibles."
            AppLanguage.TR -> "İttifak savunması: kendi hapishane garnizonunu, müttefik takviyesini ve iki nöbetçi kulesinin savunmasını ayrı planla. 7/14/17. dalgalar çevrimiçi oyuncuları, 10/20. dalgalar kuleleri hedefler. Minyeon & Taehun'un 1. Savaş becerisi Tumult düşmanlarına karşı +%30 hasar adayıdır; gerçek seviyeyi ve savaş raporunu doğrula. Evrensel birlik oranı doğrulanmadı."
            AppLanguage.RU -> "Оборона альянса: отдельно планируй гарнизон своей тюрьмы, подкрепление союзника и защиту двух турелей. Волны 7/14/17 атакуют игроков онлайн, 10/20 — турели. Первый военный навык Minyeon & Taehun заявлен как +30% урона врагам Tumult; проверь уровень и боевой отчёт. Универсальное соотношение войск не подтверждено."
            AppLanguage.ZH -> "联盟防守：分别规划自己的监狱驻军、支援盟友和两座哨戒炮塔防守。第7/14/17波攻击在线玩家，第10/20波攻击炮塔。Minyeon & Taehun的首个战争技能据称对动乱敌人造成+30%伤害，需核实技能等级和战报。没有已确认的通用兵种比例。"
            AppLanguage.DE -> "Allianzverteidigung: eigene Gefängnisgarnison, Verstärkung eines Verbündeten und Verteidigung beider Wachtürme getrennt planen. Wellen 7/14/17 treffen Online-Spieler, 10/20 die Türme. Minyeon & Taehun sind Kandidaten: Ihr erstes Kriegstalent soll +30 % Schaden gegen Tumult-Gegner gewähren; Skillstufe und Kampfbericht prüfen. Kein universelles Truppenverhältnis bestätigt."
            AppLanguage.IT -> "Difesa dell'alleanza: pianifica separatamente la guarnigione della tua prigione, i rinforzi agli alleati e la difesa delle due torrette. Le ondate 7/14/17 colpiscono i giocatori online; le 10/20 le torrette. Minyeon e Taehun sono candidati: la prima abilità di guerra risulterebbe infliggere +30% danni ai nemici di Tumulto; verifica livello e rapporto di battaglia. Nessun rapporto truppe universale è confermato."
            AppLanguage.EN -> "Alliance defense: plan your own prison garrison, ally reinforcements and both Sentry Turrets separately. Waves 7/14/17 target online players; 10/20 target turrets. Minyeon & Taehun are a candidate: their first War skill is reported to deal +30% damage to Turmoil enemies; verify its level and battle report. No universal troop ratio is confirmed."
        }
        GORILLA_LEGION -> when (lang) {
            AppLanguage.FR -> "Boss individuel à dégâts : vérifiez le gorille et son bonus actif. Commencez par 0/15/85 (Shield/Bomber/Shooter), puis comparez 0/0/100 ou le ratio du guide du jour. Les sources divergent : testez à héros, équipement et effectif constants."
            AppLanguage.TR -> "Bireysel hasar bossu: goril türünü ve aktif bonusu doğrulayın. 0/15/85 ile başlayıp 0/0/100 veya günlük oranla karşılaştırın."
            AppLanguage.RU -> "Индивидуальный босс на урон: проверьте гориллу и бонус. Начните с 0/15/85, сравните с 0/0/100 или дневным вариантом."
            AppLanguage.ZH -> "个人伤害首领：确认大猩猩类型和当天加成。先测0/15/85，再与0/0/100或当日比例比较。"
            AppLanguage.DE -> "Einzelboss: Gorilla und Tagesbonus prüfen. Mit 0/15/85 starten und 0/0/100 oder Tagesverhältnis vergleichen."
            AppLanguage.IT -> "Boss a danno individuale: verifica il gorilla e il bonus giornaliero. Inizia con 0/15/85, poi confronta 0/0/100 o il rapporto specifico del giorno."
            AppLanguage.EN -> "Individual damage boss: verify gorilla and daily bonus. Start at 0/15/85, then compare 0/0/100 or the day-specific ratio."
        }
        GOLD_HUNTER -> when (lang) {
            AppLanguage.FR -> "Réservez éclats, livres de compétences, matériaux d'Arsenal et gros bâtiments exclusivement pour les paliers d'événement."
            AppLanguage.TR -> "Parçaları, beceri kitaplarını, ekipman malzemelerini ve büyük yükseltmeleri sadece etkinlik günlerinde harcayın."
            AppLanguage.RU -> "Храните осколки, книги навыков, материалы арсенала и крупные стройки для этапов события."
            AppLanguage.ZH -> "将英雄碎片、技能书、军械材料与大型建筑升级留到活动窗口再集中使用。"
            AppLanguage.DE -> "Splitter, Skillbücher, Ausrüstungsmaterialien und große Ausbauten für Event-Tage aufsparen."
            AppLanguage.IT -> "Conserva frammenti degli eroi, libri abilità, materiali dell'Arsenale e potenziamenti lunghi per i giorni delle tappe evento."
            AppLanguage.EN -> "Save hero shards, skill books, Arsenal materials and long upgrades exclusively for event milestone days."
        }
    }
}

/** Event-only inputs sent to the tactical advice endpoint after mode validation. */
data class TacticalAdviceRequestContext(
    val eventPosition: String,
    val marchCapacity: Long?,
    val gorillaName: String?
)

/** UI inputs that must still match before an asynchronous Coach result can be displayed. */
data class TacticalAdviceUiContext(
    val profileId: String,
    val mode: AdviceMode,
    val language: AppLanguage,
    val playerRole: PlayerRole,
    val eventPosition: String,
    val marchCapacity: Long?,
    val gorillaName: String?,
    val heroRosterSnapshot: String,
    val robotRosterSnapshot: String,
    val powerSnapshot: String
)

fun isTacticalAdviceUiContextCurrent(
    requested: TacticalAdviceUiContext,
    current: TacticalAdviceUiContext
): Boolean = requested == current

fun normalizeTacticalAdviceRequestContext(
    mode: AdviceMode,
    eventPosition: String,
    marchCapacity: Long?,
    gorillaName: String?
): TacticalAdviceRequestContext {
    val safePosition = when (mode) {
        AdviceMode.TRIAL_CAGE ->
            eventPosition.takeIf { it == "leader" || it == "joiner" } ?: "joiner"
        AdviceMode.TURMOIL_SURGE ->
            eventPosition.takeIf { it in setOf("garrison", "reinforcement", "turret") } ?: "reinforcement"
        else -> "joiner"
    }
    val supportsMarchCapacity = mode == AdviceMode.TRIAL_CAGE || mode == AdviceMode.TURMOIL_SURGE
    return TacticalAdviceRequestContext(
        eventPosition = safePosition,
        marchCapacity = marchCapacity?.takeIf { supportsMarchCapacity && it > 0L },
        gorillaName = gorillaName?.trim()?.takeIf { mode == AdviceMode.GORILLA_LEGION && it.isNotEmpty() }
    )
}

@Serializable
enum class FieldProvenance {
    MANUAL_CONFIRMED,
    OCR_UNVERIFIED,
    SERVER_UNVERIFIED,
    LEGACY_TRUSTED,
    LEGACY_UNVERIFIED,
    UNKNOWN
}

/**
 * Resolve nullable provenance without promoting an unverified source.
 * Callers must pass whether this specific field contains a usable value and
 * the legacy uncertainty flag belonging to that field or its owning record.
 */
fun resolveFieldProvenance(
    hasValue: Boolean,
    explicit: FieldProvenance?,
    legacyUncertain: Boolean
): FieldProvenance {
    if (!hasValue) return FieldProvenance.UNKNOWN
    return explicit ?: if (legacyUncertain) {
        FieldProvenance.LEGACY_UNVERIFIED
    } else {
        FieldProvenance.LEGACY_TRUSTED
    }
}

/** Only reviewed values and compatible historical trusted values may guide Coach. */
fun FieldProvenance.isCoachUsable(): Boolean =
    this == FieldProvenance.MANUAL_CONFIRMED || this == FieldProvenance.LEGACY_TRUSTED

@Serializable
data class HeroSkill(
    val nom: String,
    val niveau: String,
    val description: String? = null,
    val iconUrl: String? = null,
    val incertain: Boolean = false,
    val raisonIncertitude: String? = null,
    // Null preserves legacy JSON; resolve it using the owning record's source context.
    val niveauProvenance: FieldProvenance? = null
)

/**
 * Stable hero identity across case, accents and OCR punctuation differences.
 * Unknown names remain distinct; blank names are rejected by the merge.
 */
/**
 * Only send fully reviewed roster entries to the tactical engine. The local
 * profile remains untouched; uncertain OCR rows stay available for user review.
 */
/** Placeholder values are not evidence of a reviewed level. Keep this in sync with the API validator. */
fun isKnownTacticalLevel(value: String?): Boolean {
    val normalized = value?.trim()?.lowercase().orEmpty()
    return normalized.isNotEmpty() &&
        normalized !in setOf("inconnu", "unknown", "n/a", "na", "-", "—", "?")
}

/** Select only the fields required by tactical advice; unrelated missing stats do not block a roster entry. */
fun trustedHeroesForTacticalAdvice(heroes: List<HeroRecord>): List<HeroRecord> =
    heroes.filter { hero ->
        resolveFieldProvenance(
            hasValue = (hero.niveau != null && hero.niveau in 1..999) ||
                isKnownTacticalLevel(hero.niveauTexte),
            explicit = hero.niveauProvenance,
            legacyUncertain = hero.incertain
        ).isCoachUsable() &&
            hero.competences.isNotEmpty() &&
            hero.competences.all { skill ->
                isKnownTacticalLevel(skill.niveau) &&
                    resolveFieldProvenance(
                        hasValue = isKnownTacticalLevel(skill.niveau),
                        explicit = skill.niveauProvenance,
                        // Old profiles stored uncertainty only on the owning hero.
                        // A missing per-skill flag must inherit that legacy uncertainty.
                        legacyUncertain = skill.incertain ||
                            (skill.niveauProvenance == null && hero.incertain)
                    ).isCoachUsable()
            }
    }

fun trustedRobotsForTacticalAdvice(robots: List<RobotRecord>): List<RobotRecord> =
    robots.filter { robot ->
        (robot.niveau.isNullOrBlank() || (
            isKnownTacticalLevel(robot.niveau) &&
                resolveFieldProvenance(
                    hasValue = true,
                    explicit = robot.niveauProvenance,
                    legacyUncertain = robot.incertain
                ).isCoachUsable()
        )) &&
            robot.competences.isNotEmpty() &&
            robot.competences.all { skill ->
                isKnownTacticalLevel(skill.niveau) &&
                    resolveFieldProvenance(
                        hasValue = isKnownTacticalLevel(skill.niveau),
                        explicit = skill.niveauProvenance,
                        // Old profiles stored uncertainty only on the owning robot.
                        // Do not promote its unannotated skills during legacy decoding.
                        legacyUncertain = skill.incertain ||
                            (skill.niveauProvenance == null && robot.incertain)
                    ).isCoachUsable()
            }
    }

fun canonicalHeroIdentity(name: String): String {
    val normalized = java.text.Normalizer.normalize(name.trim(), java.text.Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "")
        .lowercase()
        .replace(Regex("[^\\p{L}\\p{N}]+"), " ")
        .trim()
        .replace(Regex("\\s+"), " ")
    // The game/catalog uses both labels for the same hero; keep one roster identity.
    return if (normalized == "ryuichi" || normalized == "ryuichi ito") "ryuichi" else normalized
}

/**
 * Merge a new capture into the saved roster without allowing an uncertain OCR
 * row to erase a previously reviewed hero. Confirmed rows enrich old records,
 * while omitted fields and skills are retained.
 */
/**
 * Select a field and its provenance atomically. Confirmed/legacy-trusted data
 * wins over OCR/server suggestions; when both are unverified, keep the older
 * value. An unverified value may fill a genuinely empty field.
 */
private fun <T : Any> chooseProvenancedValue(
    oldValue: T?,
    oldProvenance: FieldProvenance?,
    oldUncertain: Boolean,
    newValue: T?,
    newProvenance: FieldProvenance?,
    newUncertain: Boolean,
    isUsable: (T) -> Boolean = { true },
    preserveOldWhenBothLegacyTrusted: Boolean = false
): Pair<T?, FieldProvenance> {
    val oldValid = oldValue?.takeIf(isUsable)
    val newValid = newValue?.takeIf(isUsable)
    val oldState = resolveFieldProvenance(oldValid != null, oldProvenance, oldUncertain)
    val newState = resolveFieldProvenance(newValid != null, newProvenance, newUncertain)
    return when {
        oldValid == null && newValid == null -> null to FieldProvenance.UNKNOWN
        oldValid == null -> newValid to newState
        newValid == null -> oldValid to oldState
        oldState == FieldProvenance.MANUAL_CONFIRMED &&
            newState != FieldProvenance.MANUAL_CONFIRMED -> oldValid to oldState
        preserveOldWhenBothLegacyTrusted &&
            oldState == FieldProvenance.LEGACY_TRUSTED &&
            newState == FieldProvenance.LEGACY_TRUSTED -> oldValid to oldState
        newState.isCoachUsable() -> newValid to newState
        oldState.isCoachUsable() -> oldValid to oldState
        else -> oldValid to oldState
    }
}

private fun <T : Any> preferIncomingValue(
    oldValue: T?,
    oldProvenance: FieldProvenance?,
    oldUncertain: Boolean,
    newValue: T?,
    newProvenance: FieldProvenance?,
    newUncertain: Boolean,
    isUsable: (T) -> Boolean = { true }
): Boolean {
    val oldValid = oldValue?.takeIf(isUsable)
    val newValid = newValue?.takeIf(isUsable)
    if (newValid == null) return false
    if (oldValid == null) return true
    val oldState = resolveFieldProvenance(true, oldProvenance, oldUncertain)
    val newState = resolveFieldProvenance(true, newProvenance, newUncertain)
    return when {
        oldState == FieldProvenance.MANUAL_CONFIRMED &&
            newState != FieldProvenance.MANUAL_CONFIRMED -> false
        newState.isCoachUsable() -> true
        else -> false
    }
}

private fun knownHeroText(value: String?): Boolean =
    !value.isNullOrBlank() && isKnownTacticalLevel(value)

private fun mergeHeroSkill(old: HeroSkill?, fresh: HeroSkill): HeroSkill {
    if (old == null) {
        val state = resolveFieldProvenance(
            isKnownTacticalLevel(fresh.niveau), fresh.niveauProvenance, fresh.incertain
        )
        return fresh.copy(
            niveauProvenance = state,
            incertain = !state.isCoachUsable()
        )
    }
    val (level, state) = chooseProvenancedValue(
        old.niveau, old.niveauProvenance, old.incertain,
        fresh.niveau, fresh.niveauProvenance, fresh.incertain,
        ::isKnownTacticalLevel
    )
    val oldState = resolveFieldProvenance(
        isKnownTacticalLevel(old.niveau), old.niveauProvenance, old.incertain
    )
    val selected = if (!oldState.isCoachUsable() && preferIncomingValue(
        old.niveau, old.niveauProvenance, old.incertain,
        fresh.niveau, fresh.niveauProvenance, fresh.incertain,
        ::isKnownTacticalLevel
    )) fresh else old
    return selected.copy(
        niveau = level ?: old.niveau,
        description = selected.description ?: old.description ?: fresh.description,
        iconUrl = selected.iconUrl ?: old.iconUrl ?: fresh.iconUrl,
        niveauProvenance = state,
        incertain = !state.isCoachUsable(),
        raisonIncertitude = if (state.isCoachUsable()) null else
            selected.raisonIncertitude ?: old.raisonIncertitude ?: fresh.raisonIncertitude
    )
}

/** Merge hero statistics independently; never let one uncertain stat taint another. */
fun mergeHeroRecords(
    existing: List<HeroRecord>,
    incoming: List<HeroRecord>
): List<HeroRecord> {
    val merged = linkedMapOf<String, HeroRecord>()
    fun merge(old: HeroRecord, fresh: HeroRecord): HeroRecord {
        val (level, levelState) = chooseProvenancedValue(
            old.niveau, old.niveauProvenance, old.incertain,
            fresh.niveau, fresh.niveauProvenance, fresh.incertain,
            isUsable = { it in 1..999 }
        )
        val selectedLevelText = when {
            level == null && preferIncomingValue(
                old.niveauTexte, old.niveauProvenance, old.incertain,
                fresh.niveauTexte, fresh.niveauProvenance, fresh.incertain,
                ::knownHeroText
            ) -> fresh.niveauTexte
            level == null -> old.niveauTexte.ifBlank { fresh.niveauTexte }
            preferIncomingValue(
                old.niveau, old.niveauProvenance, old.incertain,
                fresh.niveau, fresh.niveauProvenance, fresh.incertain
            ) -> fresh.niveauTexte
            else -> old.niveauTexte
        }
        fun stat(oldValue: String?, oldState: FieldProvenance?, newValue: String?, newState: FieldProvenance?): Pair<String?, FieldProvenance> =
            chooseProvenancedValue(oldValue, oldState, old.incertain, newValue, newState, fresh.incertain, ::knownHeroText)

        val (rarity, rarityState) = stat(old.rarete, old.rareteProvenance, fresh.rarete, fresh.rareteProvenance)
        val (stars, starsState) = stat(old.etoiles, old.etoilesProvenance, fresh.etoiles, fresh.etoilesProvenance)
        val (role, roleState) = stat(old.roleHero, old.roleProvenance, fresh.roleHero, fresh.roleProvenance)
        val (power, powerState) = stat(old.puissanceHero, old.puissanceProvenance, fresh.puissanceHero, fresh.puissanceProvenance)

        val skills = linkedMapOf<String, HeroSkill>()
        (old.competences + fresh.competences).forEach { skill ->
            val key = canonicalHeroIdentity(skill.nom)
            if (key.isBlank()) return@forEach
            skills[key] = skills[key]?.let { mergeHeroSkill(it, skill) } ?: mergeHeroSkill(null, skill)
        }
        val mergedSkills = skills.values.toList()
        val requiredUncertain = !levelState.isCoachUsable() ||
            mergedSkills.any { !resolveFieldProvenance(
                isKnownTacticalLevel(it.niveau), it.niveauProvenance, it.incertain
            ).isCoachUsable() }
        return fresh.copy(
            nom = old.nom.ifBlank { fresh.nom },
            niveau = level,
            niveauTexte = selectedLevelText,
            rarete = rarity,
            etoiles = stars,
            roleHero = role,
            puissanceHero = power,
            niveauProvenance = levelState,
            rareteProvenance = rarityState,
            etoilesProvenance = starsState,
            roleProvenance = roleState,
            puissanceProvenance = powerState,
            imageUrl = old.imageUrl ?: fresh.imageUrl,
            avatarUrl = old.avatarUrl ?: fresh.avatarUrl,
            titre = old.titre ?: fresh.titre,
            typeTroupe = old.typeTroupe ?: fresh.typeTroupe,
            categorie = old.categorie ?: fresh.categorie,
            saison = old.saison ?: fresh.saison,
            puissanceMax5Etoiles = old.puissanceMax5Etoiles ?: fresh.puissanceMax5Etoiles,
            resumeBio = old.resumeBio ?: fresh.resumeBio,
            idealPour = old.idealPour ?: fresh.idealPour,
            wikiUrl = old.wikiUrl ?: fresh.wikiUrl,
            competences = mergedSkills,
            incertain = requiredUncertain,
            raisonIncertitude = if (requiredUncertain) old.raisonIncertitude
                ?: fresh.raisonIncertitude ?: mergedSkills.firstOrNull { it.incertain }?.raisonIncertitude
            else null
        )
    }
    (existing + incoming).forEach { hero ->
        val key = canonicalHeroIdentity(hero.nom)
        if (key.isBlank()) return@forEach
        val old = merged[key]
        merged[key] = if (old == null) {
            val state = resolveFieldProvenance(hero.niveau != null, hero.niveauProvenance, hero.incertain)
            hero.copy(niveauProvenance = state)
        } else merge(old, hero)
    }
    return merged.values.sortedBy { canonicalHeroIdentity(it.nom) }
}

fun updateHeroAtIndex(
    existing: List<HeroRecord>,
    index: Int,
    expected: HeroRecord,
    updated: HeroRecord
): List<HeroRecord>? {
    if (existing.getOrNull(index) != expected) return null
    return existing.toMutableList().also { it[index] = updated }
}

/**
 * Apply a manual hero edit without treating a partial edit as verification of
 * every OCR-derived field. Only an explicit full-review confirmation clears
 * uncertainty on the hero and its skills.
 */
fun applyManualHeroEdit(
    previous: HeroRecord,
    updated: HeroRecord,
    confirmAllData: Boolean,
    confirmedFields: Set<String> = emptySet(),
    confirmedSkillNames: Set<String> = emptySet()
): HeroRecord {
    fun confirmed(field: String, present: Boolean) = present && (confirmAllData || field in confirmedFields)
    val levelValid = updated.niveau != null && updated.niveau in 1..999
    val levelState = when {
        !levelValid -> FieldProvenance.UNKNOWN
        confirmed("level", true) -> FieldProvenance.MANUAL_CONFIRMED
        updated.niveau != previous.niveau -> FieldProvenance.LEGACY_UNVERIFIED
        else -> resolveFieldProvenance(true, previous.niveauProvenance ?: updated.niveauProvenance, previous.incertain)
    }
    fun fieldState(key: String, present: Boolean, old: FieldProvenance?, fresh: FieldProvenance?): FieldProvenance =
        when {
            !present -> FieldProvenance.UNKNOWN
            confirmed(key, true) -> FieldProvenance.MANUAL_CONFIRMED
            when (key) {
                "stars" -> updated.etoiles != previous.etoiles
                "power" -> updated.puissanceHero != previous.puissanceHero
                "role" -> updated.roleHero != previous.roleHero
                else -> false
            } -> FieldProvenance.LEGACY_UNVERIFIED
            else -> resolveFieldProvenance(true, old ?: fresh, previous.incertain)
        }
    val starsState = fieldState("stars", !updated.etoiles.isNullOrBlank(), previous.etoilesProvenance, updated.etoilesProvenance)
    val powerState = fieldState("power", !updated.puissanceHero.isNullOrBlank(), previous.puissanceProvenance, updated.puissanceProvenance)
    val roleState = fieldState("role", !updated.roleHero.isNullOrBlank(), previous.roleProvenance, updated.roleProvenance)
    val skills = updated.competences.map { skill ->
        val old = previous.competences.firstOrNull { canonicalHeroIdentity(it.nom) == canonicalHeroIdentity(skill.nom) }
        val valid = isKnownTacticalLevel(skill.niveau)
        // Keep an unchanged unreadable legacy skill byte-for-byte equivalent at the model
        // level: adding UNKNOWN provenance here would rewrite old data during an unrelated edit.
        if (old != null && !valid && old.niveau == skill.niveau) {
            return@map old.copy(
                incertain = true,
                raisonIncertitude = old.raisonIncertitude ?: "Niveau de compétence non confirmé"
            )
        }
        val state = when {
            !valid -> FieldProvenance.UNKNOWN
            (confirmAllData || canonicalHeroIdentity(skill.nom) in confirmedSkillNames) &&
                levelState.isCoachUsable() -> FieldProvenance.MANUAL_CONFIRMED
            // Changing a value in the editor is not proof that the new value was reviewed.
            // Keep it out of Coach inputs until explicit confirmation.
            old != null && old.niveau != skill.niveau -> FieldProvenance.LEGACY_UNVERIFIED
            old != null -> resolveFieldProvenance(true, old.niveauProvenance ?: skill.niveauProvenance, old.incertain)
            skill.niveauProvenance != null -> skill.niveauProvenance
            else -> FieldProvenance.LEGACY_UNVERIFIED
        }
        skill.copy(
            niveauProvenance = state,
            incertain = !state.isCoachUsable(),
            raisonIncertitude = if (state.isCoachUsable()) null else
                skill.raisonIncertitude ?: old?.raisonIncertitude ?: when {
                    !valid -> "Niveau de compétence non confirmé"
                    old == null || old.niveau != skill.niveau -> "Compétence nouvelle ou modifiée sans revue complète"
                    else -> "Compétence non confirmée"
                }
        )
    }
    val uncertain = !levelState.isCoachUsable() || skills.any { !(it.niveauProvenance ?: FieldProvenance.UNKNOWN).isCoachUsable() }
    return updated.copy(
        niveauProvenance = levelState,
        etoilesProvenance = starsState,
        puissanceProvenance = powerState,
        roleProvenance = roleState,
        competences = skills,
        incertain = uncertain,
        raisonIncertitude = if (uncertain) {
            previous.raisonIncertitude ?: if (!levelState.isCoachUsable()) "Niveau du héros non confirmé"
            else "Compétence du héros à vérifier"
        } else null
    )
}

@Serializable
data class HeroRecord(
    val nom: String,
    val niveau: Int? = null,
    val niveauTexte: String,
    val rarete: String? = null,
    val etoiles: String? = null,
    val roleHero: String? = null,
    val puissanceHero: String? = null,
    val imageUrl: String? = null,
    val avatarUrl: String? = null,
    val titre: String? = null,
    val typeTroupe: String? = null,
    val categorie: String? = null,
    val saison: String? = null,
    val puissanceMax5Etoiles: String? = null,
    val resumeBio: String? = null,
    val idealPour: String? = null,
    val wikiUrl: String? = null,
    val competences: List<HeroSkill> = emptyList(),
    val incertain: Boolean = false,
    val raisonIncertitude: String? = null,
    val niveauProvenance: FieldProvenance? = null,
    val rareteProvenance: FieldProvenance? = null,
    val etoilesProvenance: FieldProvenance? = null,
    val roleProvenance: FieldProvenance? = null,
    val puissanceProvenance: FieldProvenance? = null
)

@Serializable
data class HeroCatalogEntry(
    val slug: String,
    val nom: String,
    val avatarUrl: String? = null,
    val imageUrl: String? = null,
    val rarete: String? = null,
    val typeTroupe: String? = null,
    val categorie: String? = null,
    val wikiUrl: String = ""
)

@Serializable
data class HeroWikiDetails(
    val slug: String,
    val nom: String,
    val titre: String? = null,
    val avatarUrl: String? = null,
    val imageUrl: String? = null,
    val rarete: String? = null,
    val typeTroupe: String? = null,
    val categorie: String? = null,
    val saison: String? = null,
    val puissanceMax5Etoiles: String? = null,
    val resumeBio: String? = null,
    val idealPour: String? = null,
    val wikiUrl: String = "",
    val competences: List<HeroSkill> = emptyList()
)

@Serializable
data class HeroCatalogResponse(val heroes: List<HeroCatalogEntry> = emptyList())

@Serializable
data class HeroDetailsResponse(val details: List<HeroWikiDetails> = emptyList())

@Serializable
data class RobotSkill(
    val nom: String,
    val niveau: String = "Inconnu",
    val description: String? = null,
    val incertain: Boolean = false,
    val raisonIncertitude: String? = null,
    val niveauProvenance: FieldProvenance? = null
)

/**
 * Parse the editable robot skill list. Accept ASCII and full-width colons so
 * Chinese/Japanese keyboard input is not silently stored as part of the name.
 */
fun parseRobotSkillInputLines(text: String, unknownLevel: String): List<RobotSkill> =
    text.lineSequence().mapNotNull { line ->
        val parts = line.split(Regex("[:：]"), limit = 2)
        val skillName = parts.firstOrNull()?.trim()?.takeIf { it.isNotBlank() }
            ?: return@mapNotNull null
        val skillLevel = parts.getOrNull(1)?.trim().orEmpty().ifBlank { unknownLevel }
        RobotSkill(nom = skillName, niveau = skillLevel)
    }.toList()

@Serializable
data class RobotRecord(
    val nom: String,
    val niveau: String? = null,
    val puissance: String? = null,
    val rarete: String? = null,
    val competences: List<RobotSkill> = emptyList(),
    val incertain: Boolean = false,
    val raisonIncertitude: String? = null,
    val niveauProvenance: FieldProvenance? = null,
    val puissanceProvenance: FieldProvenance? = null,
    val rareteProvenance: FieldProvenance? = null
)

/**
 * Canonical identity for known robot name variants and OCR punctuation/case
 * differences. Unknown names remain distinct after Unicode normalization.
 */
fun canonicalRobotIdentity(name: String): String {
    val normalized = java.text.Normalizer.normalize(name.trim(), java.text.Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "")
        .lowercase()
        .replace(Regex("[^\\p{L}\\p{N}]+"), " ")
        .trim()
        .replace(Regex("\\s+"), " ")
    if (normalized.isBlank()) return ""
    return when (normalized) {
        "hercules alpha" -> "hercules α"
        "chat fantome" -> "phantom cat"
        else -> normalized
    }
}

/**
 * Merge OCR robot observations without replacing already trusted profile
 * values. Since this model has no per-field provenance, non-empty values from
 * a non-uncertain saved record are treated as user-confirmed and take priority.
 */
/**
 * Applies an explicit manual robot edit without silently trusting OCR fields.
 * Existing uncertainty survives unless the user deliberately confirms all data.
 */
fun applyManualRobotEdit(
    previous: RobotRecord?,
    name: String,
    level: String?,
    power: String?,
    rarity: String?,
    skills: List<RobotSkill>,
    confirmAllData: Boolean,
    confirmedFields: Set<String> = emptySet(),
    confirmedSkillNames: Set<String> = emptySet()
): RobotRecord {
    require(name.isNotBlank()) { "Le nom du robot est obligatoire." }
    fun known(value: String?) = !value.isNullOrBlank() &&
        value.trim().lowercase() !in setOf("inconnu", "unknown", "-", "?", "n/a")
    val normalizedLevel = level?.trim()?.ifBlank { null }
    val normalizedPower = power?.trim()?.ifBlank { null }
    val normalizedRarity = rarity?.trim()?.ifBlank { null }
    fun state(key: String, valid: Boolean, old: FieldProvenance?, fresh: FieldProvenance?): FieldProvenance =
        when {
            !valid -> FieldProvenance.UNKNOWN
            confirmAllData || key in confirmedFields -> FieldProvenance.MANUAL_CONFIRMED
            previous != null && when (key) {
                "level" -> normalizedLevel != previous.niveau
                "power" -> normalizedPower != previous.puissance
                "rarity" -> normalizedRarity != previous.rarete
                else -> false
            } -> FieldProvenance.MANUAL_CONFIRMED
            previous != null -> resolveFieldProvenance(valid, old, previous.incertain)
            else -> fresh ?: FieldProvenance.UNKNOWN
        }
    val levelState = state("level", known(normalizedLevel), previous?.niveauProvenance, null)
    val powerState = state("power", known(normalizedPower), previous?.puissanceProvenance, null)
    val rarityState = state("rarity", known(normalizedRarity), previous?.rareteProvenance, null)
    val oldSkills = previous?.competences.orEmpty().associateBy { canonicalRobotIdentity(it.nom) }
    val reviewedSkills = skills.map { skill ->
        val old = oldSkills[canonicalRobotIdentity(skill.nom)]
        val valid = known(skill.niveau)
        val skillState = when {
            !valid -> FieldProvenance.UNKNOWN
            confirmAllData || canonicalRobotIdentity(skill.nom) in confirmedSkillNames -> FieldProvenance.MANUAL_CONFIRMED
            old != null && old.niveau != skill.niveau -> FieldProvenance.LEGACY_UNVERIFIED
            old != null -> resolveFieldProvenance(true, old.niveauProvenance ?: skill.niveauProvenance, old.incertain)
            skill.niveauProvenance != null -> skill.niveauProvenance
            else -> FieldProvenance.LEGACY_UNVERIFIED
        }
        skill.copy(
            description = skill.description ?: old?.description,
            niveauProvenance = skillState,
            incertain = !skillState.isCoachUsable(),
            raisonIncertitude = if (skillState.isCoachUsable()) null else
                skill.raisonIncertitude ?: old?.raisonIncertitude ?: when {
                    !valid -> "Niveau de compétence non confirmé"
                    old == null -> "Compétence ajoutée sans vérification complète"
                    old.niveau != skill.niveau -> "Compétence modifiée sans vérification complète"
                    else -> "Niveau de compétence non confirmé"
                }
        )
    }
    val uncertain = !levelState.isCoachUsable() ||
        reviewedSkills.any { !(it.niveauProvenance ?: FieldProvenance.UNKNOWN).isCoachUsable() }
    return RobotRecord(
        nom = name.trim(), niveau = normalizedLevel, puissance = normalizedPower, rarete = normalizedRarity,
        competences = reviewedSkills, incertain = uncertain,
        raisonIncertitude = if (uncertain) {
            when {
                // An explicit full review cannot confirm a missing level; report that
                // blocking field instead of retaining a stale, less precise OCR reason.
                confirmAllData && !levelState.isCoachUsable() -> "Niveau du robot non confirmé"
                previous?.raisonIncertitude != null -> previous.raisonIncertitude
                !levelState.isCoachUsable() -> "Niveau du robot en attente de vérification"
                else -> reviewedSkills.firstOrNull { !(it.niveauProvenance ?: FieldProvenance.UNKNOWN).isCoachUsable() }?.raisonIncertitude
                    ?: "Données du robot non entièrement vérifiées"
            }
        } else null,
        niveauProvenance = levelState, puissanceProvenance = powerState, rareteProvenance = rarityState
    )
}

/**
 * Normalize a robot accepted through the screenshot review dialog.
 * Review acceptance is not equivalent to explicit field-by-field verification:
 * preserve OCR uncertainty on the robot and on each skill until the user uses
 * the dedicated manual confirmation flow.
 */
/**
 * Keep a screenshot-reviewed hero out of trusted tactical inputs when the
 * review still contains an unknown level or incomplete skill data.
 * Confirming the dialog validates the visible values; it cannot confirm blanks.
 */
fun preserveHeroReviewUncertainty(hero: HeroRecord): HeroRecord {
    val missingLevel = hero.niveau == null || hero.niveau !in 1..999
    val uncertainSkill = hero.competences.any { skill ->
        skill.incertain || skill.niveau.isBlank() || skill.niveau.equals("Inconnu", true) ||
            skill.niveau.equals("Unknown", true) || skill.niveau == "-" || skill.niveau == "?"
    }
    // Accepting the screenshot review is not a full manual confirmation.
    // Preserve OCR uncertainty even when the displayed value is syntactically complete.
    val uncertain = hero.incertain || missingLevel || uncertainSkill
    val reason = if (!uncertain) null else hero.raisonIncertitude
        ?: if (missingLevel) "Niveau du héros non confirmé"
        else hero.competences.firstOrNull { it.incertain }?.raisonIncertitude
        ?: if (uncertainSkill) "Compétence du héros à vérifier"
        else "Données du héros non entièrement vérifiées"
    return hero.copy(
        nom = hero.nom.trim(),
        incertain = uncertain,
        raisonIncertitude = reason,
        competences = hero.competences.map { skill ->
            val skillUncertain = skill.incertain || skill.niveau.isBlank() ||
                skill.niveau.equals("Inconnu", true) || skill.niveau.equals("Unknown", true) ||
                skill.niveau == "-" || skill.niveau == "?"
            skill.copy(
                incertain = skillUncertain,
                raisonIncertitude = if (skillUncertain) skill.raisonIncertitude
                    ?: "Niveau de compétence non confirmé" else null
            )
        }
    )
}

fun preserveRobotReviewUncertainty(robot: RobotRecord): RobotRecord {
    val missingLevel = robot.niveau.isNullOrBlank()
    val uncertainSkill = robot.competences.any { skill ->
        skill.incertain || skill.niveau.isBlank() || skill.niveau.equals("Inconnu", true)
    }
    val uncertain = robot.incertain || missingLevel || uncertainSkill
    val reason = if (!uncertain) null else robot.raisonIncertitude
        ?: robot.competences.firstOrNull { it.incertain }?.raisonIncertitude
        ?: if (missingLevel) "Niveau du robot non confirmé" else "Compétence du robot à vérifier"
    return robot.copy(
        nom = robot.nom.trim(),
        incertain = uncertain,
        raisonIncertitude = reason
    )
}

fun mergeRobotRecords(
    existing: List<RobotRecord>,
    incoming: List<RobotRecord>
): List<RobotRecord> {
    fun mergeSkill(old: RobotSkill?, fresh: RobotSkill): RobotSkill {
        if (old == null) {
            val state = resolveFieldProvenance(
                isKnownTacticalLevel(fresh.niveau), fresh.niveauProvenance, fresh.incertain
            )
            return fresh.copy(niveauProvenance = state, incertain = !state.isCoachUsable())
        }
        val (level, state) = chooseProvenancedValue(
            old.niveau, old.niveauProvenance, old.incertain,
            fresh.niveau, fresh.niveauProvenance, fresh.incertain,
            ::isKnownTacticalLevel,
            preserveOldWhenBothLegacyTrusted = true
        )
        val oldState = resolveFieldProvenance(
            isKnownTacticalLevel(old.niveau), old.niveauProvenance, old.incertain
        )
        val selected = if (!oldState.isCoachUsable() && preferIncomingValue(
            old.niveau, old.niveauProvenance, old.incertain,
            fresh.niveau, fresh.niveauProvenance, fresh.incertain,
            ::isKnownTacticalLevel
        )) fresh else old
        return selected.copy(
            niveau = level ?: old.niveau,
            description = selected.description ?: old.description ?: fresh.description,
            niveauProvenance = state,
            incertain = !state.isCoachUsable(),
            raisonIncertitude = if (state.isCoachUsable()) null else
                selected.raisonIncertitude ?: old.raisonIncertitude ?: fresh.raisonIncertitude
        )
    }
    fun normalizeIncomingCapture(record: RobotRecord): RobotRecord {
        fun captureState(value: String?, explicit: FieldProvenance?, uncertain: Boolean): FieldProvenance =
            explicit ?: when {
                value.isNullOrBlank() -> FieldProvenance.UNKNOWN
                uncertain -> FieldProvenance.OCR_UNVERIFIED
                else -> FieldProvenance.LEGACY_TRUSTED
            }
        return record.copy(
            niveauProvenance = captureState(record.niveau, record.niveauProvenance, record.incertain),
            puissanceProvenance = captureState(record.puissance, record.puissanceProvenance, record.incertain),
            rareteProvenance = captureState(record.rarete, record.rareteProvenance, record.incertain),
            competences = record.competences.map { skill ->
                val skillState = captureState(skill.niveau, skill.niveauProvenance, skill.incertain)
                skill.copy(
                    niveauProvenance = skillState,
                    incertain = skill.incertain || !skillState.isCoachUsable()
                )
            }
        )
    }
    val merged = linkedMapOf<String, RobotRecord>()
    (existing.map { it to false } + incoming.map { it to true }).forEach { (sourceRecord, isCapture) ->
        val record = if (isCapture) normalizeIncomingCapture(sourceRecord) else sourceRecord
        val key = canonicalRobotIdentity(record.nom)
        if (key.isBlank()) return@forEach
        val old = merged[key]
        if (old == null) {
            merged[key] = record.copy(
                nom = record.nom.trim(),
                niveauProvenance = resolveFieldProvenance(
                    isKnownTacticalLevel(record.niveau), record.niveauProvenance, record.incertain
                ),
                puissanceProvenance = resolveFieldProvenance(
                    !record.puissance.isNullOrBlank(), record.puissanceProvenance, record.incertain
                ),
                rareteProvenance = resolveFieldProvenance(
                    !record.rarete.isNullOrBlank(), record.rareteProvenance, record.incertain
                ),
                competences = record.competences.map { mergeSkill(null, it) }
            )
            return@forEach
        }
        val (level, levelState) = chooseProvenancedValue(
            old.niveau, old.niveauProvenance, old.incertain,
            record.niveau, record.niveauProvenance, record.incertain,
            ::isKnownTacticalLevel, preserveOldWhenBothLegacyTrusted = true
        )
        val (power, powerState) = chooseProvenancedValue(
            old.puissance, old.puissanceProvenance, old.incertain,
            record.puissance, record.puissanceProvenance, record.incertain,
            isUsable = { !it.isBlank() }, preserveOldWhenBothLegacyTrusted = true
        )
        val (rarity, rarityState) = chooseProvenancedValue(
            old.rarete, old.rareteProvenance, old.incertain,
            record.rarete, record.rareteProvenance, record.incertain,
            isUsable = { !it.isBlank() }, preserveOldWhenBothLegacyTrusted = true
        )
        val skills = linkedMapOf<String, RobotSkill>()
        (old.competences + record.competences).forEach { skill ->
            val skillKey = canonicalRobotIdentity(skill.nom)
            if (skillKey.isBlank()) return@forEach
            skills[skillKey] = skills[skillKey]?.let { mergeSkill(it, skill) } ?: mergeSkill(null, skill)
        }
        val mergedSkills = skills.values.toList()
        val uncertain = !levelState.isCoachUsable() || mergedSkills.any {
            !resolveFieldProvenance(
                isKnownTacticalLevel(it.niveau), it.niveauProvenance, it.incertain
            ).isCoachUsable()
        }
        merged[key] = old.copy(
            niveau = level,
            puissance = power,
            rarete = rarity,
            niveauProvenance = levelState,
            puissanceProvenance = powerState,
            rareteProvenance = rarityState,
            competences = mergedSkills,
            incertain = uncertain,
            raisonIncertitude = if (uncertain) old.raisonIncertitude ?: record.raisonIncertitude
                ?: mergedSkills.firstOrNull { it.incertain }?.raisonIncertitude else null
        )
    }
    return merged.values.sortedBy { it.nom.lowercase() }
}

@Serializable
enum class ResourceOrigin {
    /** No trustworthy screen/source context was supplied; never infer one from the amount. */
    UNKNOWN,
    BAG,
    MAIN_DISPLAY
}

@Serializable
data class ResourceRecord(
    val nom: String,
    val quantiteTexte: String,
    val quantiteNumerique: Double? = null,
    val incertain: Boolean = false,
    val raisonIncertitude: String? = null,
    /** Explicit capture origin. Missing fields in older JSON decode as UNKNOWN. */
    val origin: ResourceOrigin = ResourceOrigin.UNKNOWN
)

/**
 * Converts an OCR resource quantity only when it is a finite, non-negative,
 * whole value representable by Long. Never silently truncate or saturate OCR data.
 */
internal fun Double?.toNonNegativeWholeLongOrNull(): Long? {
    val value = this ?: return null
    if (!value.isFinite() || value < 0.0 || value % 1.0 != 0.0 ||
        value >= 9_223_372_036_854_775_808.0
    ) return null
    return value.toLong()
}

/**
 * Returns a stock only when exactly one matching, confirmed OCR/manual row exists.
 * Ambiguous duplicates and uncertain observations remain unknown rather than
 * being selected arbitrarily by display order.
 */
internal fun resolveUniqueConfirmedResourceQuantity(
    resources: List<ResourceRecord>,
    matches: (ResourceRecord) -> Boolean
): Long? {
    val candidates = resources.filter { !it.incertain && matches(it) }
    if (candidates.size != 1) return null
    return candidates.single().quantiteNumerique.toNonNegativeWholeLongOrNull()
}

@Serializable
data class PowerMetric(
    val puissanceTotaleTexte: String,
    val puissanceTotaleNumerique: Long? = null,
    val niveauPrisonOuQG: String? = null,
    val incertain: Boolean = false,
    val raisonIncertitude: String? = null
)

/**
 * Keep a previously reviewed power reading when a later capture is uncertain.
 * A newer trusted reading may update the total while retaining optional fields
 * that were not visible on that particular screen.
 */
fun mergePowerMetric(existing: PowerMetric?, incoming: PowerMetric): PowerMetric {
    if (existing == null) return incoming
    if (!existing.incertain && incoming.incertain) return existing
    // Keep the text/numeric pair from the last usable reading together.
    // A trusted-looking payload with no parsed number must not erase a known total
    // or leave a new text label paired with an old numeric value.
    val incomingText = incoming.puissanceTotaleTexte.trim()
    val canReplaceTotal = incoming.puissanceTotaleNumerique != null ||
        existing.puissanceTotaleNumerique == null
    return incoming.copy(
        puissanceTotaleTexte = if (canReplaceTotal) {
            incomingText.takeIf { it.isNotBlank() } ?: existing.puissanceTotaleTexte
        } else {
            existing.puissanceTotaleTexte
        },
        puissanceTotaleNumerique = incoming.puissanceTotaleNumerique
            ?: existing.puissanceTotaleNumerique,
        niveauPrisonOuQG = incoming.niveauPrisonOuQG
            ?.trim()?.takeIf { it.isNotBlank() } ?: existing.niveauPrisonOuQG
    )
}

/** Tactical requests may use only a player power value that has been reviewed. */
fun trustedPowerText(metric: PowerMetric?): String? = metric
    ?.takeUnless { it.incertain }
    ?.puissanceTotaleTexte
    ?.trim()
    ?.takeIf { it.isNotBlank() }

@Serializable
data class UncertainItem(
    val champ: String,
    val valeurObservee: String,
    val raison: String
)

@Serializable
data class BuildingLevelObservation(
    val buildingId: String,
    val level: Int,
    val confidence: Float? = null,
    val confirmed: Boolean = false,
    val reason: String? = "Niveau lu par OCR ; confirmation du joueur requise"
) {
    init {
        require(buildingId.isNotBlank())
        require(level >= 0)
        require(confidence == null || confidence in 0f..1f)
    }
}

@Serializable
data class ScreenshotAnalysis(
    val id: String = "",
    val analyzedAtIso: String = "",
    // Original device capture time; null for legacy/unknown provenance (fail closed for image retention).
    val sourceCapturedAtEpochMillis: Long? = null,
    val imageUriString: String = "",
    val typeCapture: String = "autre",
    val resumeCapture: String = "",
    val puissance: PowerMetric? = null,
    val ressources: List<ResourceRecord> = emptyList(),
    val heros: List<HeroRecord> = emptyList(),
    val robots: List<RobotRecord> = emptyList(),
    val champsIncertains: List<UncertainItem> = emptyList(),
    val niveauxBatiments: List<BuildingLevelObservation> = emptyList()
)

@Serializable
data class GroundedWebSource(
    val title: String,
    val url: String,
    val detectedDate: String? = null,
    val imageUrl: String? = null
)

/**
 * Restrict explicit hero targets returned by remote advice to heroes actually
 * present in the selected profile. Missing or uncertain skill data is surfaced
 * as uncertainty rather than silently treated as a verified recommendation.
 */
fun constrainAdviceTargetsToOwnedRoster(
    advice: TacticalAdviceResult,
    heroes: List<HeroRecord>,
    language: AppLanguage,
    robots: List<RobotRecord> = emptyList()
): TacticalAdviceResult {
    fun identity(value: String): String =
        java.text.Normalizer.normalize(value.trim(), java.text.Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .lowercase()
            .replace(Regex("[^\\p{L}\\p{N}]+"), " ")
            .trim()
            .replace(Regex("\\s+"), " ")

    // Canonical names may collide after normalization; never choose one silently.
    val owned = heroes.filter { it.nom.isNotBlank() }.groupBy { identity(it.nom) }
    var removedUnownedTarget = false
    var ambiguousTarget = false
    var targetNeedsReview = false

    val recommendations = advice.recommandations.map { recommendation ->
        var recommendationNeedsReview = false
        val allowedTargets = recommendation.herosCibles.filter { target ->
            val matches = owned[identity(target)].orEmpty()
            if (matches.size != 1) {
                if (matches.size > 1) ambiguousTarget = true else removedUnownedTarget = true
                false
            } else {
                val hero = matches.single()
                val heroLevelTrusted = resolveFieldProvenance(
                    (hero.niveau != null && hero.niveau in 1..999) || isKnownTacticalLevel(hero.niveauTexte),
                    hero.niveauProvenance,
                    hero.incertain
                ).isCoachUsable()
                val skillsNeedReview = hero.competences.isEmpty() ||
                    hero.competences.any { skill ->
                        !isKnownTacticalLevel(skill.niveau) ||
                            !resolveFieldProvenance(
                                isKnownTacticalLevel(skill.niveau),
                                skill.niveauProvenance,
                                skill.incertain
                            ).isCoachUsable()
                    }
                if (!heroLevelTrusted || skillsNeedReview) {
                    targetNeedsReview = true
                    recommendationNeedsReview = true
                }
                true
            }
        }
        val targetWasRemoved = allowedTargets.size != recommendation.herosCibles.size
        if (targetWasRemoved || recommendationNeedsReview) {
            val reason = when (language) {
                AppLanguage.FR -> if (targetWasRemoved) "Cible retirée : héros absent du profil sélectionné." else "Compétences ou niveaux du héros à vérifier dans le profil."
                AppLanguage.IT -> if (targetWasRemoved) "Obiettivo rimosso: eroe assente dal profilo selezionato." else "Verificare abilità o livelli dell'eroe nel profilo."
                AppLanguage.DE -> if (targetWasRemoved) "Ziel entfernt: Held ist nicht im ausgewählten Profil." else "Fähigkeiten oder Stufen des Helden im Profil prüfen."
                AppLanguage.TR -> if (targetWasRemoved) "Hedef kaldırıldı: kahraman seçili profilde yok." else "Kahramanın profildeki becerileri veya seviyeleri doğrulanmalı."
                AppLanguage.RU -> if (targetWasRemoved) "Цель удалена: героя нет в выбранном профиле." else "Проверьте навыки или уровни героя в профиле."
                AppLanguage.ZH -> if (targetWasRemoved) "已移除目标：该英雄不在所选档案中。" else "请核实档案中的英雄技能或等级。"
                AppLanguage.EN -> if (targetWasRemoved) "Target removed: hero is not in the selected profile." else "Verify the hero's skills or levels in the profile."
            }
            val safeDetail = if (targetWasRemoved || recommendationNeedsReview) when (language) {
                AppLanguage.FR -> "Recommandation masquée : elle cite un héros absent ou ambigu dans le profil actif. Actualisez le roster avant de demander un nouveau conseil."
                AppLanguage.EN -> "Recommendation hidden: it names a hero missing from or ambiguous in the active profile. Refresh the roster before requesting new advice."
                AppLanguage.DE -> "Empfehlung ausgeblendet: Sie nennt einen Helden, der im aktiven Profil fehlt oder mehrdeutig ist. Aktualisiere das Heldenverzeichnis und fordere den Rat erneut an."
                AppLanguage.TR -> "Öneri gizlendi: etkin profilde bulunmayan veya adı belirsiz bir kahramanı içeriyor. Yeni tavsiye istemeden önce kadroyu yenileyin."
                AppLanguage.RU -> "Рекомендация скрыта: в ней указан герой, отсутствующий в активном профиле или имеющий неоднозначное имя. Обновите список героев и запросите совет снова."
                AppLanguage.ZH -> "已隐藏该建议：其中提到的英雄不在当前档案中或名称存在歧义。请刷新英雄名单后重新获取建议。"
                AppLanguage.IT -> "Raccomandazione nascosta: cita un eroe assente o ambiguo nel profilo attivo. Aggiorna il roster prima di richiedere un nuovo consiglio."
            } else recommendation.detail
            recommendation.copy(
                titre = when (language) {
                    AppLanguage.FR -> "Conseil à vérifier"
                    AppLanguage.EN -> "Advice to verify"
                    AppLanguage.DE -> "Empfehlung prüfen"
                    AppLanguage.TR -> "Doğrulanacak öneri"
                    AppLanguage.RU -> "Рекомендацию нужно проверить"
                    AppLanguage.ZH -> "需要核实的建议"
                    AppLanguage.IT -> "Consiglio da verificare"
                },
                detail = safeDetail,
                herosCibles = allowedTargets,
                imageUrl = null,
                incertain = true,
                raisonIncertitude = listOfNotNull(recommendation.raisonIncertitude?.takeIf { it.isNotBlank() }, reason)
                    .distinct()
                    .joinToString(" ")
            )
        } else {
            recommendation.copy(herosCibles = allowedTargets)
        }
    }

    val robotName = advice.robotRecommande?.trim()?.takeIf { it.isNotBlank() }
    val robotMatches = robotName?.let { name ->
        robots.filter { canonicalRobotIdentity(it.nom) == canonicalRobotIdentity(name) }
    }
    val robotWasRemoved = robotName != null && robotMatches.orEmpty().size != 1
    val robotNeedsReview = robotMatches?.singleOrNull()?.let { robot ->
        (!robot.niveau.isNullOrBlank() && (
            !isKnownTacticalLevel(robot.niveau) ||
                !resolveFieldProvenance(true, robot.niveauProvenance, robot.incertain).isCoachUsable()
        )) || robot.competences.isEmpty() ||
            robot.competences.any { skill ->
                !isKnownTacticalLevel(skill.niveau) ||
                    !resolveFieldProvenance(
                        isKnownTacticalLevel(skill.niveau),
                        skill.niveauProvenance,
                        skill.incertain
                    ).isCoachUsable()
            }
    } == true

    if (!removedUnownedTarget && !ambiguousTarget && !targetNeedsReview &&
        !robotWasRemoved && !robotNeedsReview
    ) {
        return advice.copy(recommandations = recommendations)
    }

    val robotWarning = when (language) {
        AppLanguage.FR -> if (robotWasRemoved) "Robot recommandé retiré : absent du profil ou nom ambigu." else "Robot possédé, mais fiche ou compétences à vérifier."
        AppLanguage.IT -> if (robotWasRemoved) "Robot consigliato rimosso: assente dal profilo o nome ambiguo." else "Robot posseduto, ma scheda o abilità da verificare."
        AppLanguage.DE -> if (robotWasRemoved) "Empfohlener Roboter entfernt: nicht im Profil oder mehrdeutiger Name." else "Roboter vorhanden, aber Datenblatt oder Fähigkeiten prüfen."
        AppLanguage.TR -> if (robotWasRemoved) "Önerilen robot kaldırıldı: profilde yok veya adı belirsiz." else "Robot profilde var, ancak kayıt veya beceriler doğrulanmalı."
        AppLanguage.RU -> if (robotWasRemoved) "Рекомендованный робот удалён: его нет в профиле или имя неоднозначно." else "Робот есть в профиле, но его данные или навыки нужно проверить."
        AppLanguage.ZH -> if (robotWasRemoved) "已移除推荐机器人：档案中不存在或名称有歧义。" else "机器人已拥有，但资料或技能仍需核实。"
        AppLanguage.EN -> if (robotWasRemoved) "Recommended robot removed: absent from the profile or name is ambiguous." else "Robot is owned, but its record or skills need verification."
    }

    val warning = when (language) {
        AppLanguage.FR -> "Contrôle du profil : les héros absents ou ambigus ont été exclus des cibles ; les compétences manquantes ou incertaines restent à vérifier."
        AppLanguage.IT -> "Controllo del profilo: gli eroi assenti o ambigui sono stati esclusi; le abilità mancanti o incerte devono essere verificate."
        AppLanguage.DE -> "Profilprüfung: fehlende oder mehrdeutige Helden wurden als Ziele ausgeschlossen; fehlende oder unsichere Fähigkeiten müssen geprüft werden."
        AppLanguage.TR -> "Profil kontrolü: profilde olmayan kahramanlar hedeflerden çıkarıldı; eksik veya belirsiz beceriler doğrulanmalı."
        AppLanguage.RU -> "Проверка профиля: отсутствующие или неоднозначные герои исключены из целей; отсутствующие или сомнительные навыки требуют проверки."
        AppLanguage.ZH -> "档案检查：已排除档案中不存在或名称有歧义的英雄；缺失或不确定的技能仍需核实。"
        AppLanguage.EN -> "Profile check: heroes absent from the roster or with ambiguous names were excluded; missing or uncertain skills still need verification."
    }
    val profileWarnings = buildList {
        if (removedUnownedTarget || ambiguousTarget || targetNeedsReview) add(warning)
        if (robotWasRemoved || robotNeedsReview) add(robotWarning)
    }

    val robotCannotBeTrusted = robotWasRemoved || robotNeedsReview
    val safeRobotText = if (robotCannotBeTrusted) when (language) {
        AppLanguage.FR -> "Robot non recommandé : fiche absente, ambiguë ou compétences non vérifiées dans le profil actif."
        AppLanguage.EN -> "Robot not recommended: its record is missing, ambiguous, or its skills are unverified in the active profile."
        AppLanguage.DE -> "Roboter nicht empfohlen: Datensatz fehlt, ist mehrdeutig oder Fähigkeiten sind im aktiven Profil nicht bestätigt."
        AppLanguage.TR -> "Robot önerilmedi: kayıt eksik, belirsiz veya etkin profilde becerileri doğrulanmamış."
        AppLanguage.RU -> "Робот не рекомендован: запись отсутствует, неоднозначна или навыки не подтверждены в активном профиле."
        AppLanguage.ZH -> "不推荐该机器人：当前档案中的资料缺失、存在歧义或技能尚未验证。"
        AppLanguage.IT -> "Robot non consigliato: scheda assente, ambigua o abilità non verificate nel profilo attivo."
    } else null

    return advice.copy(
        robotRecommande = if (robotCannotBeTrusted) null else advice.robotRecommande,
        synthese = if (robotCannotBeTrusted) safeRobotText.orEmpty() else advice.synthese,
        compositionRecommandee = if (robotCannotBeTrusted) safeRobotText.orEmpty() else advice.compositionRecommandee,
        recommandations = if (robotCannotBeTrusted) recommendations.map { recommendation ->
            recommendation.copy(
                titre = safeRobotText.orEmpty(),
                detail = safeRobotText.orEmpty(),
                herosCibles = emptyList(),
                imageUrl = null,
                incertain = true,
                raisonIncertitude = safeRobotText
            )
        } else recommendations,
        informationsIncertaines = (advice.informationsIncertaines + profileWarnings).distinct()
    )
}

@Serializable
data class AdviceRecommendation(
    val titre: String,
    val detail: String,
    val herosCibles: List<String> = emptyList(),
    val incertain: Boolean = false,
    val raisonIncertitude: String? = null,
    val imageUrl: String? = null
)

@Serializable
data class TroopRatioPercentages(
    val shieldPercent: Int,
    val bomberPercent: Int,
    val shooterPercent: Int
)

@Serializable
data class TacticalAdviceResult(
    val mode: String = "",
    val language: String? = null,
    val generatedAt: String = "",
    val generatedAtIso: String = "",
    val synthese: String = "",
    val compositionRecommandee: String = "",
    val robotRecommande: String? = null,
    val ratioTroupes: String? = null,
    val ratioTroupesStructure: TroopRatioPercentages? = null,
    val recommandations: List<AdviceRecommendation> = emptyList(),
    val informationsIncertaines: List<String> = emptyList(),
    val sources: List<GroundedWebSource> = emptyList(),
    val geminiWarning: String? = null
)


@Serializable
data class ForticladBuildingProgress(
    val level: Int = 0,
    val completedStages: Int = 0,
    val targetLevel: Int = 1
)

/** Canonical UI/calculation bounds for one Forticlad building progress row. */
fun normalizeForticladBuildingProgress(
    progress: ForticladBuildingProgress
): ForticladBuildingProgress {
    val level = progress.level.coerceIn(0, 10)
    val completed = progress.completedStages.coerceIn(0, 4)
    val target = if (level >= 10) 10 else progress.targetLevel.coerceIn(level + 1, 10)
    return progress.copy(level = level, completedStages = completed, targetLevel = target)
}

@Serializable
data class ForticladLabProgress(
    val tier1: Int = 0,
    val tier2: List<Int> = listOf(0, 0, 0, 0),
    val tier3: Int = 0,
    val tier4: Boolean = false,
    val tier5: List<Int> = listOf(0, 0)
)

@Serializable
data class EventProgressRecord(
    val id: String,
    val eventId: String,
    val eventName: String,
    val date: String,
    val score: String = "",
    val notes: String = "",
    val updatedAtIso: String
)

@Serializable
data class SavedPlayerProfile(
    val id: String,
    val name: String,
    val languageCode: String = "fr",
    val playerRoleName: String = "POLYVALENT_F2P",
    val analyses: List<ScreenshotAnalysis> = emptyList(),
    val heroes: List<HeroRecord> = emptyList(),
    val robots: List<RobotRecord> = emptyList(),
    val resources: List<ResourceRecord> = emptyList(),
    val currentPower: PowerMetric? = null,
    val forticladLevel: Int = 0,
    val forticladBuildings: Map<String, ForticladBuildingProgress> = emptyMap(),
    val forticladLabProgress: Map<String, ForticladLabProgress> = emptyMap(),
    val gorillaRuns: List<GorillaDamageRecord> = emptyList(),
    val eventRecords: List<EventProgressRecord> = emptyList(),
    val allianceWorkspace: AllianceWorkspace = AllianceWorkspace(),
    val cloudAllianceId: String = "",
    val svsPreparationChecks: List<Boolean> = List(5) { false },
    val objectivePower: String = "",
    val objectiveTroops: String = "",
    val objectiveResources: String = ""
)

/**
 * A blank persisted image URI is a retention tombstone. An autosave snapshot
 * prepared before cleanup must not resurrect that pointer after the image file
 * has been deleted. Profile and analysis IDs scope the tombstone precisely.
 */
fun preserveRetainedAnalysisImagePointers(
    candidateProfiles: List<SavedPlayerProfile>,
    persistedProfiles: List<SavedPlayerProfile>
): List<SavedPlayerProfile> {
    val persistedByProfile = persistedProfiles.associateBy { it.id }
    return candidateProfiles.map { candidate ->
        val persistedAnalyses = persistedByProfile[candidate.id]
            ?.analyses
            ?.associateBy { it.id }
            .orEmpty()
        candidate.copy(
            analyses = candidate.analyses.map { analysis ->
                val persisted = persistedAnalyses[analysis.id]
                if (analysis.imageUriString.isNotBlank() &&
                    persisted != null &&
                    persisted.imageUriString.isBlank()
                ) {
                    analysis.copy(imageUriString = "")
                } else {
                    analysis
                }
            }
        )
    }
}

@Serializable
data class GorillaDamageRecord(
    val id: String,
    val date: String,
    val gorilla: String,
    val damage: Long,
    val shield: Int,
    val bomber: Int,
    val shooter: Int,
    val heroes: String = "",
    val robot: String = "",
    val notes: String = "",
    val bonus: String = ""
)

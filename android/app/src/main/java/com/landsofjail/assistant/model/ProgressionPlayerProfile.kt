package com.landsofjail.assistant.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull

/**
 * Persistent, local-first player progression profile.
 * Values are only marked confirmed when the player or a validated in-game
 * capture explicitly confirms them. Empty values are intentionally unknown.
 */
@Serializable
data class ProgressionObjective(
    val id: String,
    val domain: ProgressionDomain,
    val targetId: String,
    val targetLevel: Int,
    val isPrimary: Boolean = false,
    val createdAtEpochMillis: Long = 0L
) {
    init {
        require(id.isNotBlank() && targetId.isNotBlank())
        require(targetLevel >= 0)
        require(createdAtEpochMillis >= 0L)
    }
}

/**
 * A calculator must not silently choose the first of several eligible objectives.
 * Prefer exactly one explicitly primary candidate; otherwise use the sole candidate.
 * Ambiguous or malformed multiple-primary input intentionally resolves to no selection.
 */
internal fun selectUnambiguousPrimaryOrSingleObjective(
    candidates: List<ProgressionObjective>
): ProgressionObjective? {
    val primary = candidates.filter { it.isPrimary }
    return when {
        primary.size == 1 -> primary.single()
        primary.size > 1 -> null
        candidates.size == 1 -> candidates.single()
        else -> null
    }
}

/**
 * Applies an explicit player choice and guarantees that exactly the selected
 * objective is primary. Unknown IDs are rejected instead of silently clearing
 * or redirecting the player's selection.
 */
internal fun selectPrimaryProgressionObjective(
    objectives: List<ProgressionObjective>,
    selectedObjectiveId: String
): List<ProgressionObjective> {
    require(objectives.any { it.id == selectedObjectiveId }) {
        "L'objectif sélectionné n'existe plus."
    }
    return objectives.map { objective ->
        objective.copy(isPrimary = objective.id == selectedObjectiveId)
    }
}


@Serializable
data class ProgressionLevelRecord(
    val itemId: String,
    val level: Int,
    val confirmed: Boolean,
    val updatedAtEpochMillis: Long
) {
    init {
        require(itemId.isNotBlank() && level >= 0)
        require(updatedAtEpochMillis >= 0L)
    }
}

@Serializable
data class ProgressionPlayerProfile(
    val schemaVersion: Int = 2,
    val profileId: String,
    val objectives: List<ProgressionObjective> = emptyList(),
    val levels: List<ProgressionLevelRecord> = emptyList(),
    val resourceStocks: List<PlayerResourceStock> = emptyList(),
    val updatedAtEpochMillis: Long = 0L,
    val forticladBuildingId: String = "wardens_office",
    val forticladCurrentLevel: Int = 0,
    val forticladTargetLevel: Int = 1,
    val forticladCompletedStages: Int = 0,
    val calculatorDataMode: CalculatorDataMode = CalculatorDataMode.MIXED,
    val calculatorObservations: List<CalculatorFieldObservation> = emptyList(),
    val dismissedAutomaticBuildingObjectiveKeys: List<String> = emptyList()
) {
    init {
        require(profileId.isNotBlank())
        require(schemaVersion == 2)
        require(updatedAtEpochMillis >= 0L)
        require(objectives.map { it.id }.distinct().size == objectives.size)
    }

    /** Returns null rather than guessing when legacy data contains ambiguous primary objectives. */
    val primaryObjective: ProgressionObjective?
        get() = selectUnambiguousPrimaryOrSingleObjective(objectives)

    fun confirmedLevel(itemId: String): Int? {
        val key = "progression:level:${canonicalProgressionBuildingId(itemId)}"
        val legacy = levels.filter { canonicalProgressionBuildingId(it.itemId) == canonicalProgressionBuildingId(itemId) }
            .map { record ->
                CalculatorFieldObservation(
                    fieldKey = key,
                    value = record.level.toString(),
                    source = if (record.confirmed) CalculatorValueSource.MANUAL_CONFIRMATION
                        else CalculatorValueSource.AUTOMATIC_UNCERTAIN,
                    updatedAtEpochMillis = record.updatedAtEpochMillis,
                    confidence = if (record.confirmed) 1f else null,
                    manualOverride = record.confirmed
                )
            }
        // Imported profiles can retain a localized building suffix, e.g.
        // progression:level:Bureau du directeur. Normalize it before resolving
        // so aliases share conflict detection and manual-override precedence.
        val matchingObservations = calculatorObservations.asSequence()
            .filter { it.fieldKey.startsWith("progression:level:") }
            .mapNotNull { observation ->
                val buildingId = canonicalProgressionBuildingId(
                    observation.fieldKey.removePrefix("progression:level:")
                ).takeIf { it.isNotBlank() } ?: return@mapNotNull null
                if (buildingId != canonicalProgressionBuildingId(itemId)) return@mapNotNull null
                val canonicalKey = "progression:level:$buildingId"
                if (observation.fieldKey == canonicalKey) observation
                else observation.copy(fieldKey = canonicalKey)
            }.toList()
        return CalculatorDataResolver.resolve(
            key, matchingObservations + legacy, calculatorDataMode
        ).value?.toIntOrNull()?.takeIf { it >= 0 }
    }

    private fun resolveStock(resourceId: String): CalculatorFieldResolution {
        val canonicalId = canonicalProgressionResourceId(resourceId)
        val key = "progression:stock:$canonicalId"
        val legacy = resourceStocks.asSequence()
            .filter { canonicalProgressionResourceId(it.resourceId) == canonicalId }
            .map { record ->
                CalculatorFieldObservation(
                    fieldKey = key,
                    value = record.quantity.toString(),
                    source = if (record.confirmed) CalculatorValueSource.MANUAL_CONFIRMATION
                        else CalculatorValueSource.AUTOMATIC_UNCERTAIN,
                    updatedAtEpochMillis = record.updatedAtEpochMillis,
                    confidence = if (record.confirmed) 1f else null,
                    manualOverride = record.confirmed
                )
            }.toList()
        // Imported/legacy observations may contain a localized resource suffix
        // (for example progression:stock:Bois). Resolve them under the same
        // canonical key as manual entries and OCR-created stock records.
        val matchingObservations = calculatorObservations.asSequence()
            .filter { it.fieldKey.startsWith("progression:stock:") }
            .filter {
                canonicalProgressionResourceId(
                    it.fieldKey.removePrefix("progression:stock:")
                ) == canonicalId
            }
            .map { observation ->
                if (observation.fieldKey == key) observation
                else observation.copy(fieldKey = key)
            }.toList()
        return CalculatorDataResolver.resolve(
            key, matchingObservations + legacy, calculatorDataMode
        )
    }

    fun confirmedStock(resourceId: String): Long? {
        if (canonicalProgressionResourceId(resourceId).isBlank()) return null
        return resolveStock(resourceId).value?.toLongOrNull()?.takeIf { it >= 0L }
    }

    fun recordCalculatorObservation(observation: CalculatorFieldObservation): ProgressionPlayerProfile {
        if (observation.fieldKey.startsWith("progression:level:")) {
            val itemId = observation.fieldKey.removePrefix("progression:level:")
            require(canonicalProgressionBuildingId(itemId).isNotBlank()) {
                "L'observation de niveau doit identifier un bâtiment valide."
            }
        }
        if (observation.fieldKey.startsWith("progression:stock:")) {
            val resourceId = observation.fieldKey.removePrefix("progression:stock:")
            require(canonicalProgressionResourceId(resourceId).isNotBlank()) {
                "L'observation de stock doit identifier une ressource valide."
            }
        }
        return copy(
            calculatorObservations = CalculatorObservationHistory.upsert(
                calculatorObservations,
                observation
            )
        )
    }

    fun recordManualResourceValue(
        resourceId: String,
        quantity: Long,
        enteredAtEpochMillis: Long
    ): ProgressionPlayerProfile {
        require(quantity >= 0L) { "La quantité de ressource ne peut pas être négative." }
        val canonicalId = canonicalProgressionResourceId(resourceId)
        require(canonicalId.isNotBlank()) { "La ressource doit avoir un identifiant valide." }
        return recordCalculatorObservation(CalculatorFieldObservation(
            fieldKey = "progression:stock:$canonicalId",
            value = quantity.toString(),
            source = CalculatorValueSource.MANUAL_ENTRY,
            updatedAtEpochMillis = enteredAtEpochMillis,
            confidence = 1f,
            manualOverride = true
        ))
    }

    /**
     * Persist a player-confirmed level in both the legacy level list and the
     * provenance-aware calculator history. Keeping these views in sync prevents
     * an older observation from masking a newly entered level.
     */
    fun recordManualLevelValue(
        itemId: String,
        level: Int,
        enteredAtEpochMillis: Long
    ): ProgressionPlayerProfile {
        require(level >= 0) { "Le niveau ne peut pas être négatif." }
        val canonicalId = canonicalProgressionBuildingId(itemId)
        require(canonicalId.isNotBlank()) { "L'élément doit avoir un identifiant valide." }
        val updatedLevels = levels.filterNot { it.itemId == itemId.trim() } +
            ProgressionLevelRecord(itemId.trim(), level, true, enteredAtEpochMillis)
        return copy(levels = updatedLevels).recordCalculatorObservation(
            CalculatorFieldObservation(
                fieldKey = "progression:level:$canonicalId",
                value = level.toString(),
                source = CalculatorValueSource.MANUAL_CONFIRMATION,
                updatedAtEpochMillis = enteredAtEpochMillis,
                confidence = 1f,
                manualOverride = true
            )
        )
    }

    fun recordResourceCapture(
        resourceId: String,
        quantity: Long,
        uncertain: Boolean,
        capturedAtEpochMillis: Long
    ): ProgressionPlayerProfile {
        require(quantity >= 0L) { "La quantité OCR ne peut pas être négative." }
        val canonicalId = canonicalProgressionResourceId(resourceId)
        require(canonicalId.isNotBlank()) { "La ressource OCR doit avoir un identifiant valide." }
        return recordCalculatorObservation(CalculatorFieldObservation(
            fieldKey = "progression:stock:$canonicalId",
            value = quantity.toString(),
            source = if (uncertain) CalculatorValueSource.AUTOMATIC_UNCERTAIN
                else CalculatorValueSource.AUTOMATIC_VALIDATED,
            updatedAtEpochMillis = capturedAtEpochMillis,
            confidence = if (uncertain) null else 0.95f,
            manualOverride = false
        ))
    }


    /**
     * Store building levels from an approved screenshot without treating OCR
     * as player-confirmed input. Provenance and confidence remain explicit.
     */
    fun recordBuildingLevelCapture(
        observations: List<BuildingLevelObservation>,
        capturedAtEpochMillis: Long
    ): ProgressionPlayerProfile {
        require(capturedAtEpochMillis >= 0L)
        val updated = observations.fold(this) { current, observed ->
            val buildingId = canonicalProgressionBuildingId(observed.buildingId)
            if (buildingId.isBlank()) current else current.recordCalculatorObservation(
                CalculatorFieldObservation(
                    fieldKey = "progression:level:$buildingId",
                    value = observed.level.toString(),
                    source = if (observed.confirmed) CalculatorValueSource.AUTOMATIC_VALIDATED
                        else CalculatorValueSource.AUTOMATIC_UNCERTAIN,
                    updatedAtEpochMillis = capturedAtEpochMillis,
                    confidence = observed.confidence,
                    manualOverride = false
                )
            )
        }
        return updated.copy(updatedAtEpochMillis = maxOf(updated.updatedAtEpochMillis, capturedAtEpochMillis))
    }

    /**
     * Merge all numeric resource rows from one approved screenshot into the Coach
     * profile. Ambiguous duplicate quantities remain review-only; uncertain rows
     * never erase a previously confirmed stock.
     */
    fun recordResourceCaptureBatch(
        resources: List<ResourceRecord>,
        capturedAtEpochMillis: Long
    ): ProgressionPlayerProfile {
        require(capturedAtEpochMillis >= 0L)
        val parsed = resources.mapNotNull { resource ->
            val resourceId = canonicalProgressionResourceId(resource.nom)
            val quantity = resource.quantiteNumerique.toNonNegativeWholeLongOrNull()
            if (resourceId.isBlank() || quantity == null) null
            else Triple(resource, resourceId, quantity)
        }
        var updated = this
        parsed.groupBy { it.second }.forEach { (resourceId, rows) ->
            val quantities = rows.map { it.third }.distinct()
            if (quantities.size == 1) {
                updated = updated.recordResourceCapture(
                    resourceId = resourceId,
                    quantity = quantities.single(),
                    uncertain = rows.all { it.first.incertain },
                    capturedAtEpochMillis = capturedAtEpochMillis
                )
            }
        }
        // A player-entered value is an explicit override in MIXED mode.
        // Do not mirror a later OCR reading into the legacy stock list: legacy
        // confirmed rows are interpreted as manual confirmations on reload and
        // would otherwise outrank the real manual override by timestamp.
        val manualOverrideIds = buildSet {
            calculatorObservations.asSequence()
                .filter {
                    it.fieldKey.startsWith("progression:stock:") &&
                        it.manualOverride &&
                        (it.source == CalculatorValueSource.MANUAL_ENTRY ||
                            it.source == CalculatorValueSource.MANUAL_CONFIRMATION)
                }
                .map { canonicalProgressionResourceId(it.fieldKey.removePrefix("progression:stock:")) }
                .filter { it.isNotBlank() }
                .forEach(::add)
            // Mixed-version profiles can contain legacy confirmed rows alongside
            // newer observations for other fields. Legacy confirmed stocks are
            // still manual confirmations even when the observation history is non-empty.
            resourceStocks.asSequence()
                .filter { it.confirmed }
                .map { canonicalProgressionResourceId(it.resourceId) }
                .filter { it.isNotBlank() }
                .forEach(::add)
        }
        val stockRows = parsed
            .filterNot { (_, resourceId, _) -> resourceId in manualOverrideIds }
            .map { (resource, resourceId, quantity) ->
                PlayerResourceStock(
                    resourceId = resourceId,
                    quantity = quantity,
                    // OCR provenance is stored in calculatorObservations; legacy confirmed=true
                    // is reserved for player-confirmed values and must never be inferred from OCR.
                    confirmed = false,
                    updatedAtEpochMillis = capturedAtEpochMillis
                )
            }
        return updated.copy(
            resourceStocks = mergeProgressionStocks(updated.resourceStocks, stockRows),
            updatedAtEpochMillis = maxOf(updated.updatedAtEpochMillis, capturedAtEpochMillis)
        )
    }

    /** Stocks exposed to calculators after applying this profile's selected data mode. */
    fun calculatorResourceStocks(): List<PlayerResourceStock> {
        // Index history once. Resolving each resource against the full history
        // independently made this export O(resources × observations).
        val legacyByResource = resourceStocks.groupBy {
            canonicalProgressionResourceId(it.resourceId)
        }
        val observationsByResource = calculatorObservations.asSequence()
            .filter { it.fieldKey.startsWith("progression:stock:") }
            .mapNotNull { observation ->
                val resourceId = canonicalProgressionResourceId(
                    observation.fieldKey.removePrefix("progression:stock:")
                ).takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val key = "progression:stock:$resourceId"
                resourceId to if (observation.fieldKey == key) observation
                    else observation.copy(fieldKey = key)
            }
            .groupBy({ it.first }, { it.second })
        val ids = (legacyByResource.keys + observationsByResource.keys)
            .filter { it.isNotBlank() }
            .distinct()
            .sorted()
        return ids.mapNotNull { resourceId ->
            val key = "progression:stock:$resourceId"
            val legacy = legacyByResource[resourceId].orEmpty().map { record ->
                CalculatorFieldObservation(
                    fieldKey = key,
                    value = record.quantity.toString(),
                    source = if (record.confirmed) CalculatorValueSource.MANUAL_CONFIRMATION
                        else CalculatorValueSource.AUTOMATIC_UNCERTAIN,
                    updatedAtEpochMillis = record.updatedAtEpochMillis,
                    confidence = if (record.confirmed) 1f else null,
                    manualOverride = record.confirmed
                )
            }
            val resolution = CalculatorDataResolver.resolve(
                key, observationsByResource[resourceId].orEmpty() + legacy, calculatorDataMode
            )
            val quantity = resolution.value?.toLongOrNull()?.takeIf { it >= 0L }
                ?: return@mapNotNull null
            val timestamp = resolution.observation?.updatedAtEpochMillis
                ?: return@mapNotNull null
            PlayerResourceStock(resourceId, quantity, true, timestamp)
        }
    }
}

/**
 * Normalize building names shared by OCR observations and progression goals.
 * Ambiguous generic labels (for example "barracks") deliberately remain
 * separate instead of being assigned to a specific troop barracks.
 */
fun canonicalProgressionBuildingId(rawId: String): String {
    val key = rawId.trim().lowercase()
        .replace("é", "e").replace("è", "e").replace("ê", "e")
        .replace("à", "a").replace("â", "a").replace("î", "i")
        .replace("ô", "o").replace("û", "u").replace("ç", "c")
        .replace("ü", "u").replace("ö", "o")
        .replace(Regex("[^\\p{L}\\p{N}]+"), " ")
        .trim().replace(Regex("\\s+"), " ")
    return when (key) {
        "lab", "laboratory", "laboratoire", "laboratorio", "labor", "лаборатория", "实验室" -> "lab"
        "warehouse", "inventory", "entrepot", "lager", "magazzino", "depo", "склад", "仓库" -> "warehouse"
        "infirmary", "medical station", "medical", "infirmerie", "infermeria", "krankenstation", "медпункт", "医疗站" -> "infirmary"
        "comms", "communication center", "communications center", "centre des communications", "centro comunicazioni", "kommunikationszentrum", "центр связи", "通讯中心" -> "communication_center"
        "command center", "centre de commandement", "centro di comando", "kommandozentrum", "командный центр", "指挥中心", "司令部" -> "command_center"
        "gate", "porte", "cancello", "tor", "kapı", "ворота", "大门", "門" -> "gate"
        "kitchen", "cuisine", "cucina", "kuche", "mutfak", "кухня", "厨房" -> "kitchen"
        "cell", "cellule", "cella", "zelle", "hücre", "камера", "牢房", "独房" -> "cell"
        "factory", "usine", "fabbrica", "fabrik", "fabrika", "завод", "工厂" -> "factory"
        "robot center", "centre robot", "centro robot", "roboterzentrum", "robot merkezi", "центр роботов", "机器人中心" -> "robot_center"
        "yard", "cour", "cortile", "hof", "avlu", "двор", "院子" -> "yard"
        "warden office", "wardens office", "warden s office", "bureau du directeur", "bureau directeur", "hq", "qg" -> "warden_office"
        else -> key.replace(' ', '_').ifBlank {
            // Preserve a non-empty custom label made only of punctuation; blank IDs stay blank.
            rawId.trim().lowercase()
        }
    }
}

/** Merge OCR level hints without promoting them to confirmed player data. */
fun mergeProgressionLevelObservations(
    existing: List<ProgressionLevelRecord>,
    observed: List<ProgressionLevelRecord>
): List<ProgressionLevelRecord> {
    // Existing profile records may belong to heroes, robots or equipment;
    // normalize only incoming building observations, never unrelated IDs.
    val normalized = existing + observed.mapNotNull { record ->
        val canonicalId = canonicalProgressionBuildingId(record.itemId)
        // Malformed blank OCR labels are discarded; they must not abort valid observations.
        canonicalId.takeIf { it.isNotBlank() }?.let { id ->
            record.copy(itemId = id, confirmed = false)
        }
    }
    return normalized.distinctBy { listOf(it.itemId, it.level, it.confirmed, it.updatedAtEpochMillis) }
        .sortedWith(compareBy<ProgressionLevelRecord> { it.itemId }
            .thenBy { it.updatedAtEpochMillis }
            .thenBy { it.confirmed }
            .thenBy { it.level })
}

fun ProgressionPlayerProfile.latestBuildingObservation(itemId: String): ProgressionLevelRecord? {
    val key = canonicalProgressionBuildingId(itemId)
    if (key.isBlank()) return null
    val fieldKey = "progression:level:$key"

    // New approved captures are stored in calculatorObservations. Keep reading
    // legacy levels too so profiles created by earlier app versions still work.
    val legacyHints = levels.asSequence()
        .filter { !it.confirmed && canonicalProgressionBuildingId(it.itemId) == key }
        .map {
            CalculatorFieldObservation(
                fieldKey = fieldKey,
                value = it.level.toString(),
                source = CalculatorValueSource.AUTOMATIC_UNCERTAIN,
                updatedAtEpochMillis = it.updatedAtEpochMillis
            )
        }
    val capturedHints = calculatorObservations.asSequence()
        .filter { it.fieldKey.startsWith("progression:level:") }
        .filter {
            canonicalProgressionBuildingId(it.fieldKey.removePrefix("progression:level:")) == key &&
                it.source == CalculatorValueSource.AUTOMATIC_UNCERTAIN
        }
        .map { it.copy(fieldKey = fieldKey) }
    val hints = (legacyHints + capturedHints).toList()
    if (hints.isEmpty()) return null

    val latestTimestamp = hints.maxOf { it.updatedAtEpochMillis }
    val latest = hints.filter { it.updatedAtEpochMillis == latestTimestamp }
        .mapNotNull { it.value.toIntOrNull()?.takeIf { level -> level >= 0 } }
        .distinct()
        .singleOrNull() ?: return null

    // A later validated/manual value supersedes an older uncertain OCR hint.
    val confirmedTimestamp = listOfNotNull(
        levels.asSequence()
            .filter { it.confirmed && canonicalProgressionBuildingId(it.itemId) == key }
            .maxOfOrNull { it.updatedAtEpochMillis },
        calculatorObservations.asSequence()
            .filter { it.fieldKey.startsWith("progression:level:") }
            .filter {
                canonicalProgressionBuildingId(it.fieldKey.removePrefix("progression:level:")) == key &&
                    it.source != CalculatorValueSource.AUTOMATIC_UNCERTAIN
            }
            .maxOfOrNull { it.updatedAtEpochMillis }
    ).maxOrNull()
    if (confirmedTimestamp != null && confirmedTimestamp >= latestTimestamp) return null
    return ProgressionLevelRecord(key, latest, confirmed = false, latestTimestamp)
}

fun ProgressionPlayerProfile.confirmedBuildingLevel(itemId: String): Int? {
    // Use the same provenance-aware resolver as the calculator. Approved OCR
    // values marked validated live in calculatorObservations, not the legacy
    // levels list; reading only levels would incorrectly report them as unknown.
    return confirmedLevel(itemId)
}

/**
 * Merge fresh OCR observations without letting uncertain values erase a
 * previously confirmed stock. An empty observation preserves saved values.
 */
fun canonicalProgressionResourceId(rawId: String): String {
    // Preserve non-Latin labels before the ASCII fallback below removes them.
    when (rawId.trim().lowercase()) {
        "еда", "粮食", "食物", "食料", "식량" -> return "food"
        "дерево", "木材" -> return "wood"
        "сталь", "钢材", "鋼材", "강철" -> return "steel"
        "бензин", "汽油", "ガソリン", "휘발유" -> return "gasoline"
        "наличные", "现金", "黄金", "黃金" -> return "gold"
        "алмазы", "钻石", "鑽石" -> return "diamonds"
        "bargeld", "nakit" -> return "gold"
        "ядра forticlad" -> return "forticlad cores"
        "улучшенные ядра forticlad" -> return "advanced forticlad cores"
        "forticlad 核心" -> return "forticlad cores"
        "高级核心" -> return "advanced forticlad cores"
        "diamanten", "elmas", "diamanti" -> return "diamonds"
        "contanti" -> return "gold"
    }
    val key = rawId.trim().lowercase()
        .replace("é", "e").replace("è", "e").replace("ê", "e")
        .replace("à", "a").replace("â", "a").replace("î", "i")
        .replace("ô", "o").replace("û", "u").replace("ç", "c")
        .replace("ı", "i").replace("ş", "s").replace("ğ", "g").replace("ü", "u").replace("ö", "o")
        .replace(Regex("[^a-z0-9]+"), " ")
        .trim()
        .replace(Regex("\\s+"), " ")
    return when (key) {
        "food", "nourriture", "alimento", "essen", "cibo", "nahrung", "yiyecek",
        "nourriture food" -> "food"
        "wood", "bois", "holz", "madera", "legno", "odun", "bois wood" -> "wood"
        "steel", "acier", "stahl", "acero", "acciaio", "celik", "acier steel" -> "steel"
        "gasoline", "gas", "essence", "benzine", "benzin", "gasolina", "benzina",
        "essence gasoline" -> "gasoline"
        "gold", "or", "cash", "argent", "oro", "altin", "gold cash or", "cash or" -> "gold"
        "diamond", "diamonds", "diamant", "diamants", "gem", "gems", "gemme",
        "diamants gems" -> "diamonds"
        "prisoner armor data", "donnees armure prisonnier", "donnees d armure prisonnier" -> "prisoner armor data"
        "power modules", "module de puissance", "modules de puissance" -> "power modules"
        "advanced power modules", "modules de puissance avances", "module de puissance avance" -> "advanced power modules"
        "forticlad cores", "forticlad core", "forticlad nuclei", "noyaux forticlad", "noyau forticlad", "forticlad kerne", "forticlad cekirdekleri", "nuclei forticlad" -> "forticlad cores"
        "advanced forticlad cores", "advanced forticlad core", "advanced forticlad nuclei", "noyaux forticlad avances", "noyaux avances forticlad", "advanced cores", "erweiterte forticlad kerne", "gelismis cekirdekler", "gelismis forticlad cekirdekleri", "nuclei forticlad avanzati" -> "advanced forticlad cores"
        "core chips", "puces de noyau", "puces noyau" -> "core chips"
        "equipment exp", "exp equipement", "experience equipement" -> "equipment exp"
        "magnets", "aimants", "magneti" -> "magnets"
        "potential coils", "bobines de potentiel" -> "potential coils"
        "precision gears", "engrenages de precision" -> "precision gears"
        "hero shards", "fragments de heros" -> "hero shards"
        else -> key.ifBlank {
            // Keep future/custom resource labels in their original script instead
            // of producing an empty ID that would later violate PlayerResourceStock.
            rawId.trim().lowercase()
                .replace(Regex("[^\\p{L}\\p{N}]+"), " ")
                .trim()
                .replace(Regex("\\s+"), "_")
                .ifBlank { rawId.trim().lowercase() }
        }
    }
}

fun mergeProgressionStocks(
    existing: List<PlayerResourceStock>,
    observed: List<PlayerResourceStock>
): List<PlayerResourceStock> {
    // Merge by canonical resource ID. Confirmed observations take precedence
    // over uncertain OCR, then the newest confirmed observation wins.
    // If equally recent confirmed observations disagree, keep the quantity
    // only as an unconfirmed hint: a tie must never silently become fact.
    return (existing + observed)
        .groupBy { canonicalProgressionResourceId(it.resourceId) }
        .map { (key, entries) ->
            val confirmed = entries.filter { it.confirmed }
            val candidates = if (confirmed.isNotEmpty()) confirmed else entries
            val latestTimestamp = candidates.maxOf { it.updatedAtEpochMillis }
            val latest = candidates.filter { it.updatedAtEpochMillis == latestTimestamp }
            val conflictingConfirmedValues = confirmed.isNotEmpty() &&
                latest.map { it.quantity }.distinct().size > 1
            val chosen = latest.sortedWith(
                compareBy<PlayerResourceStock> { it.quantity }
                    .thenBy { it.resourceId.lowercase() }
                    .thenBy { it.resourceId }
            ).first()
            chosen.copy(
                resourceId = key,
                confirmed = chosen.confirmed && !conflictingConfirmedValues
            )
        }
        .sortedBy { it.resourceId }
}


/** Replace the manually confirmed Forticlad quantities in the shared player inventory. */
fun upsertForticladInventoryStocks(existing: List<PlayerResourceStock>, forticladCores: Long, advancedCores: Long, updatedAtEpochMillis: Long): List<PlayerResourceStock> {
    require(forticladCores >= 0L && advancedCores >= 0L) { "Les stocks Forticlad ne peuvent pas être négatifs." }
    require(updatedAtEpochMillis >= 0L) { "Date d'inventaire Forticlad invalide." }
    val ids = setOf("forticlad cores", "advanced forticlad cores")
    return (existing.filterNot { canonicalProgressionResourceId(it.resourceId) in ids } + listOf(
        PlayerResourceStock("forticlad cores", forticladCores, true, updatedAtEpochMillis),
        PlayerResourceStock("advanced forticlad cores", advancedCores, true, updatedAtEpochMillis)
    )).sortedBy { canonicalProgressionResourceId(it.resourceId) }
}

/**
 * Insert or replace a goal without accidentally losing the primary-goal flag.
 * Also normalizes legacy profiles to exactly one primary objective.
 */
fun upsertProgressionObjective(
    objectives: List<ProgressionObjective>,
    objective: ProgressionObjective
): List<ProgressionObjective> {
    val replaced = objectives.firstOrNull { it.id == objective.id }
    val shouldBePrimary = replaced?.isPrimary ?: objectives.none { it.isPrimary }
    val updated = objectives.filterNot { it.id == objective.id } +
        objective.copy(isPrimary = shouldBePrimary)
    // When normalizing a legacy profile with multiple primary flags, editing
    // one of those primary goals must preserve that exact goal's identity.
    // Otherwise an earlier stale primary flag could silently steal priority.
    val primaryId = when {
        replaced?.isPrimary == true -> objective.id
        else -> updated.firstOrNull { it.isPrimary }?.id
            ?: updated.firstOrNull()?.id
    }
    return updated.map { it.copy(isPrimary = it.id == primaryId) }
}

/**
 * Remove one objective and keep exactly one primary objective when any remain.
 * An existing primary is preserved; otherwise the first remaining objective
 * becomes primary.
 */
fun removeProgressionObjective(
    objectives: List<ProgressionObjective>,
    objectiveId: String
): List<ProgressionObjective> {
    val remaining = objectives.filterNot { it.id == objectiveId }
    val primaryId = remaining.firstOrNull { it.isPrimary }?.id
        ?: remaining.firstOrNull()?.id
    return remaining.map { it.copy(isPrimary = it.id == primaryId) }
}

fun dismissProgressionObjective(
    profile: ProgressionPlayerProfile,
    objectiveId: String
): ProgressionPlayerProfile {
    val objective = profile.objectives.firstOrNull { it.id == objectiveId }
    val key = objective?.takeIf {
        it.domain == ProgressionDomain.BUILDING &&
            it.id == "building-${canonicalProgressionBuildingId(it.targetId)}-${it.targetLevel}"
    }?.let { "building:${canonicalProgressionBuildingId(it.targetId)}:${it.targetLevel}" }
    val dismissed = key?.let { (profile.dismissedAutomaticBuildingObjectiveKeys + it).distinct() }
        ?: profile.dismissedAutomaticBuildingObjectiveKeys
    return profile.copy(
        objectives = removeProgressionObjective(profile.objectives, objectiveId),
        dismissedAutomaticBuildingObjectiveKeys = dismissed
    )
}


/** Convert legacy confirmed/hint records once, preserving their original values and timestamps. */
private fun migrateLegacyCalculatorObservations(
    profile: ProgressionPlayerProfile
): ProgressionPlayerProfile {
    if (profile.calculatorObservations.isNotEmpty()) return profile
    val legacy = buildList {
        profile.levels.forEach { record ->
            val key = "progression:level:${canonicalProgressionBuildingId(record.itemId)}"
            add(CalculatorFieldObservation(
                fieldKey = key,
                value = record.level.toString(),
                source = if (record.confirmed) CalculatorValueSource.MANUAL_CONFIRMATION
                    else CalculatorValueSource.AUTOMATIC_UNCERTAIN,
                updatedAtEpochMillis = record.updatedAtEpochMillis,
                confidence = if (record.confirmed) 1f else null,
                manualOverride = record.confirmed
            ))
        }
        profile.resourceStocks.forEach { record ->
            val key = "progression:stock:${canonicalProgressionResourceId(record.resourceId)}"
            add(CalculatorFieldObservation(
                fieldKey = key,
                value = record.quantity.toString(),
                source = if (record.confirmed) CalculatorValueSource.MANUAL_CONFIRMATION
                    else CalculatorValueSource.AUTOMATIC_UNCERTAIN,
                updatedAtEpochMillis = record.updatedAtEpochMillis,
                confidence = if (record.confirmed) 1f else null,
                manualOverride = record.confirmed
            ))
        }
    }
    return profile.copy(calculatorObservations = legacy)
}

object ProgressionProfileCodec {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encode(profile: ProgressionPlayerProfile): String = json.encodeToString(profile)

    /** Returns null for corrupt or foreign-profile data so migrations can preserve and retry it. */
    fun decodeOrNull(encoded: String?, profileId: String): ProgressionPlayerProfile? {
        if (encoded.isNullOrBlank()) return null
        return runCatching {
            val parsed = json.parseToJsonElement(encoded)
            val objectValue = parsed as? JsonObject ?: return@runCatching null
            val versionElement = objectValue["schemaVersion"]
            val storedVersion = if (versionElement == null) {
                1
            } else {
                // A present but malformed version must not be silently treated as
                // legacy schema 1: that could reinterpret an unknown payload.
                (versionElement as? JsonPrimitive)
                    ?.takeUnless { it.isString }
                    ?.intOrNull ?: return@runCatching null
            }
            // Schema 1 had no mode/provenance metadata. Preserve all records
            // and adopt MIXED, the least disruptive policy for existing users.
            val migrated = when (storedVersion) {
                1 -> JsonObject(objectValue.toMutableMap().apply {
                    put("schemaVersion", JsonPrimitive(2))
                    put("calculatorDataMode", JsonPrimitive(CalculatorDataMode.MIXED.name))
                })
                2 -> objectValue
                else -> return@runCatching null
            }
            json.decodeFromJsonElement<ProgressionPlayerProfile>(migrated)
                .takeIf { profile ->
                    profile.profileId == profileId &&
                        profile.updatedAtEpochMillis >= 0L &&
                        profile.objectives.all { it.createdAtEpochMillis >= 0L } &&
                        profile.levels.all { it.updatedAtEpochMillis >= 0L } &&
                        profile.resourceStocks.all { it.updatedAtEpochMillis >= 0L }
                }
                ?.let(::migrateLegacyCalculatorObservations)
        }.onFailure { error ->
            // Corrupt user data is recoverable, but VM exhaustion, thread death,
            // and broken runtime linkage must never be downgraded to a missing profile.
            if (error is VirtualMachineError || error is ThreadDeath || error is LinkageError) {
                throw error
            }
        }.getOrNull()
    }

    fun decodeOrDefault(encoded: String?, profileId: String): ProgressionPlayerProfile =
        decodeOrNull(encoded, profileId) ?: ProgressionPlayerProfile(profileId = profileId)
}

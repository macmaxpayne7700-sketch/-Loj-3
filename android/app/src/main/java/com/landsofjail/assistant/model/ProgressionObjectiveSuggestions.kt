package com.landsofjail.assistant.model

/**
 * A next-step suggestion derived from a player's captured building level.
 * Unconfirmed OCR levels are surfaced for player review and are never saved
 * as confirmed until the player accepts the suggestion.
 */
data class ProgressionObjectiveSuggestion(
    val buildingId: String,
    val currentLevel: Int,
    val targetLevel: Int,
    val levelConfirmed: Boolean,
    val observedAtEpochMillis: Long
)

/**
 * Proposes only the immediately following level when an exact catalog row exists.
 * Unknown/rounded catalog levels, ambiguous observations, and buildings that
 * already have an objective are intentionally omitted.
 */
fun suggestNextBuildingObjectives(
    profile: ProgressionPlayerProfile
): List<ProgressionObjectiveSuggestion> {
    val catalogs = linkedMapOf(
        "warden_office" to ProgressionCatalog.wardensOffice,
        "lab" to ProgressionCatalog.labBuilding,
        "gate" to ProgressionCatalog.gateBuilding,
        "kitchen" to ProgressionCatalog.kitchenBuilding,
        "cell" to ProgressionCatalog.cellBuilding,
        "factory" to ProgressionCatalog.factoryBuilding,
        "utility_room" to ProgressionCatalog.utilityRoomBuilding,
        "guard_room" to ProgressionCatalog.guardRoomBuilding,
        "warehouse" to ProgressionCatalog.inventoryBuilding,
        "laundry" to ProgressionCatalog.laundryBuilding,
        "playground" to ProgressionCatalog.playgroundBuilding,
        "shower_room" to ProgressionCatalog.showerRoomBuilding
    )

    return catalogs.mapNotNull { (buildingId, rows) ->
        val confirmedLevel = profile.confirmedLevel(buildingId)
        val uncertainObservation = if (confirmedLevel == null) {
            profile.latestBuildingObservation(buildingId)
        } else null
        val currentLevel = confirmedLevel ?: uncertainObservation?.level
            ?: return@mapNotNull null
        val nextLevel = currentLevel + 1
        val activeFutureGoal = profile.objectives.any {
            it.domain == ProgressionDomain.BUILDING &&
                canonicalProgressionBuildingId(it.targetId) == buildingId &&
                it.targetLevel >= nextLevel
        }
        if (activeFutureGoal) return@mapNotNull null
        if ("building:$buildingId:$nextLevel" in profile.dismissedAutomaticBuildingObjectiveKeys) {
            return@mapNotNull null
        }
        val nextStep = rows.firstOrNull {
            it.step.fromLevel == currentLevel &&
                it.step.toLevel == nextLevel &&
                it.step.dataComplete &&
                it.step.costs.isNotEmpty() &&
                it.step.costs.all { cost -> cost.confidence != CostConfidence.NEEDS_CONFIRMATION }
        } ?: return@mapNotNull null

        ProgressionObjectiveSuggestion(
            buildingId = buildingId,
            currentLevel = currentLevel,
            targetLevel = nextStep.step.toLevel,
            levelConfirmed = confirmedLevel != null,
            observedAtEpochMillis = if (confirmedLevel != null) {
                profile.calculatorObservations.asSequence()
                    .filter { it.fieldKey == "progression:level:$buildingId" }
                    .maxOfOrNull { it.updatedAtEpochMillis }
                    ?: profile.levels.filter {
                        canonicalProgressionBuildingId(it.itemId) == buildingId && it.confirmed
                    }.maxOfOrNull { it.updatedAtEpochMillis } ?: 0L
            } else uncertainObservation!!.updatedAtEpochMillis
        )
    }.sortedWith(compareBy<ProgressionObjectiveSuggestion> { it.levelConfirmed.not() }
        .thenBy { it.buildingId })
}


/**
 * Persist next-step goals only when the underlying building level is confirmed.
 * Uncertain OCR remains a suggestion for review and cannot silently become an
 * active goal. Repeated calls are idempotent.
 */
fun addConfirmedBuildingObjectivesAutomatically(
    profile: ProgressionPlayerProfile,
    createdAtEpochMillis: Long
): ProgressionPlayerProfile {
    require(createdAtEpochMillis >= 0L)
    // Count only objectives created by this automatic-building flow. Player-created
    // building objectives have their own IDs and must not consume this quota.
    // Existing automatic objectives are preserved; only the remaining slots may be filled.
    val automaticBuildingGoalCount = profile.objectives.count { objective ->
        objective.domain == ProgressionDomain.BUILDING &&
            objective.id == "building-${canonicalProgressionBuildingId(objective.targetId)}-${objective.targetLevel}" &&
            (profile.confirmedLevel(objective.targetId)?.let { currentLevel ->
                currentLevel < objective.targetLevel
            } ?: true)
    }
    val remainingAutomaticSlots = (3 - automaticBuildingGoalCount).coerceAtLeast(0)
    if (remainingAutomaticSlots == 0) return profile

    val confirmed = suggestNextBuildingObjectives(profile)
        .filter { it.levelConfirmed }
        .take(remainingAutomaticSlots)
    if (confirmed.isEmpty()) return profile

    // Automatically generated goals must never become the player's primary
    // objective merely because no primary was selected yet. Preserve one
    // unambiguous pre-existing primary; otherwise leave all generated goals
    // secondary until the player explicitly chooses a priority.
    val existingPrimaryId = profile.objectives.filter { it.isPrimary }
        .singleOrNull()?.id
    val objectives = confirmed.fold(profile.objectives) { current, suggestion ->
        upsertProgressionObjective(
            current,
            ProgressionObjective(
                id = "building-${canonicalProgressionBuildingId(suggestion.buildingId)}-${suggestion.targetLevel}",
                domain = ProgressionDomain.BUILDING,
                targetId = suggestion.buildingId,
                targetLevel = suggestion.targetLevel,
                createdAtEpochMillis = createdAtEpochMillis
            )
        )
    }.map { objective ->
        objective.copy(isPrimary = objective.id == existingPrimaryId)
    }
    return if (objectives == profile.objectives) profile else profile.copy(
        objectives = objectives,
        updatedAtEpochMillis = maxOf(profile.updatedAtEpochMillis, createdAtEpochMillis)
    )
}

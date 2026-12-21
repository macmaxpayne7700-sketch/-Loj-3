package com.landsofjail.assistant.model

import kotlinx.serialization.Serializable
import java.net.URI
import java.util.ArrayDeque

/**
 * Offline-first progression calculator. Verified in-game and sourced community-reference
 * costs are included with their confidence preserved; NEEDS_CONFIRMATION rows are excluded.
 * Unknown rows stay explicitly unknown and are never estimated by interpolation.
 */
@Serializable
enum class ProgressionDomain {
    BUILDING, HERO, RESEARCH, ROBOT, ROBOT_CORE, EQUIPMENT, TROOPS
}

enum class CostConfidence {
    VERIFIED_IN_GAME, COMMUNITY_REFERENCE, NEEDS_CONFIRMATION
}

data class ResourceCost(
    val resourceId: String,
    val quantity: Long,
    val confidence: CostConfidence,
    val sourceUrl: String? = null
) {
    init {
        require(resourceId.isNotBlank())
        require(quantity >= 0)
    }
}

data class ProgressionStep(
    val id: String,
    val domain: ProgressionDomain,
    val itemName: String,
    val fromLevel: Int,
    val toLevel: Int,
    val costs: List<ResourceCost>,
    val prerequisites: List<String> = emptyList(),
    val durationSeconds: Long? = null,
    val dataComplete: Boolean = true
) {
    init {
        require(id.isNotBlank() && itemName.isNotBlank())
        require(fromLevel >= 0 && toLevel > fromLevel)
        require(durationSeconds == null || durationSeconds >= 0)
    }
}

@Serializable
data class PlayerResourceStock(
    val resourceId: String,
    val quantity: Long,
    val confirmed: Boolean,
    val updatedAtEpochMillis: Long
) {
    init {
        require(resourceId.isNotBlank() && quantity >= 0)
        require(updatedAtEpochMillis >= 0L)
    }
}

data class ResourceRequirement(
    val resourceId: String,
    val required: Long,
    val ownedConfirmed: Long?,
    val missing: Long?,
    val confidence: CostConfidence,
    val sources: List<String>
)

data class ProgressionPlan(
    val steps: List<ProgressionStep>,
    val requirements: List<ResourceRequirement>,
    val unknownStepIds: List<String>,
    val missingPrerequisiteIds: List<String>,
    val cyclicStepIds: List<String>,
    val blockedStepIds: List<String>,
    val totalKnownDurationSeconds: Long?
)

object ProgressionCoach {
    fun calculate(
        steps: List<ProgressionStep>,
        stocks: List<PlayerResourceStock>
    ): ProgressionPlan {
        require(steps.map { it.id }.distinct().size == steps.size) {
            "Progression step IDs must be unique"
        }
        val byId = steps.associateBy { it.id }
        val missingPrerequisites = steps.flatMap { it.prerequisites }
            .filterNot { it in byId }.distinct()

        // Stable, layer-by-layer Kahn ordering. A missing prerequisite is NOT
        // satisfied: that step and its dependents remain unresolved and blocked.
        // Build reverse edges once so a long imported chain is O(V + E), rather
        // than rescanning every step on every topological layer.
        val dependents = steps.associate { it.id to mutableListOf<String>() }
        val remainingPrerequisiteCounts = mutableMapOf<String, Int>()
        val hasMissingPrerequisite = mutableSetOf<String>()
        steps.forEach { step ->
            val knownPrerequisites = step.prerequisites.filter { it in byId }
            if (knownPrerequisites.size != step.prerequisites.size) {
                hasMissingPrerequisite += step.id
            }
            remainingPrerequisiteCounts[step.id] = knownPrerequisites.size
            knownPrerequisites.forEach { prerequisite ->
                dependents.getValue(prerequisite).add(step.id)
            }
        }
        val inputOrder = steps.mapIndexed { index, step -> step.id to index }.toMap()
        var readyIds = steps.asSequence()
            .filter { it.id !in hasMissingPrerequisite && remainingPrerequisiteCounts.getValue(it.id) == 0 }
            .map { it.id }
            .toList()
        val ordered = mutableListOf<ProgressionStep>()
        while (readyIds.isNotEmpty()) {
            val nextReady = mutableSetOf<String>()
            readyIds.forEach { id ->
                ordered += byId.getValue(id)
                dependents.getValue(id).forEach { dependentId ->
                    val nextCount = remainingPrerequisiteCounts.getValue(dependentId) - 1
                    remainingPrerequisiteCounts[dependentId] = nextCount
                    if (nextCount == 0 && dependentId !in hasMissingPrerequisite) {
                        nextReady += dependentId
                    }
                }
            }
            readyIds = nextReady.sortedBy { inputOrder.getValue(it) }
        }
        val orderedIds = ordered.mapTo(mutableSetOf()) { it.id }
        val unresolvedIds = byId.keys - orderedIds

        // Identify strongly connected components iteratively. This avoids recursive
        // graph traversal, which could overflow the JVM stack on a large imported plan.
        val unresolvedGraph = unresolvedIds.associateWith { id ->
            byId[id]?.prerequisites.orEmpty().filter { it in unresolvedIds }
        }
        val reverseGraph = unresolvedIds.associateWith { mutableListOf<String>() }.toMutableMap()
        unresolvedGraph.forEach { (id, prerequisites) ->
            prerequisites.forEach { prerequisite -> reverseGraph.getValue(prerequisite).add(id) }
        }

        // First Kosaraju pass: compute finishing order with explicit DFS frames.
        val visited = mutableSetOf<String>()
        val finishingOrder = mutableListOf<String>()
        unresolvedIds.forEach { root ->
            if (visited.add(root)) {
                val stack = ArrayDeque<Pair<String, Iterator<String>>>()
                stack.addLast(root to unresolvedGraph.getValue(root).iterator())
                while (stack.isNotEmpty()) {
                    val (current, neighbors) = stack.peekLast()
                    if (neighbors.hasNext()) {
                        val next = neighbors.next()
                        if (visited.add(next)) {
                            stack.addLast(next to unresolvedGraph.getValue(next).iterator())
                        }
                    } else {
                        stack.removeLast()
                        finishingOrder += current
                    }
                }
            }
        }

        // Second pass on the reversed graph: components with multiple nodes,
        // or a single node with a self-edge, are actual dependency cycles.
        val assigned = mutableSetOf<String>()
        val cyclicIds = mutableSetOf<String>()
        finishingOrder.asReversed().forEach { root ->
            if (assigned.add(root)) {
                val component = mutableListOf<String>()
                val stack = ArrayDeque<String>()
                stack.addLast(root)
                while (stack.isNotEmpty()) {
                    val current = stack.removeLast()
                    component += current
                    reverseGraph.getValue(current).forEach { next ->
                        if (assigned.add(next)) stack.addLast(next)
                    }
                }
                if (component.size > 1 ||
                    unresolvedGraph.getValue(root).any { it == root }) {
                    cyclicIds.addAll(component)
                }
            }
        }
        val blockedIds = unresolvedIds - cyclicIds

        // Match mergeProgressionStocks policy: uncertain OCR is only a hint and
        // must not erase a previously confirmed inventory value. Conflicting
        // latest confirmed observations remain unknown.
        val confirmedStocks = stocks.filter { it.confirmed }
            .groupBy { canonicalProgressionResourceId(it.resourceId) }
            .mapValues { (_, entries) ->
                val latestTimestamp = entries.maxOf { it.updatedAtEpochMillis }
                val latestQuantities = entries
                    .filter { it.updatedAtEpochMillis == latestTimestamp }
                    .map { it.quantity }
                    .distinct()
                latestQuantities.singleOrNull()
            }

        // Normalize localized resource names at the calculation boundary too:
        // callers outside the UI must get the same safe totals.
        // Costs flagged NEEDS_CONFIRMATION are deliberately excluded from totals.
        // A step with an unresolved prerequisite is not part of the actionable
        // estimate. Never include its cost as if the player could start it.
        val actionableSteps = steps.filter { it.id !in blockedIds && it.id !in cyclicIds }
        val allCosts = actionableSteps.flatMap { step ->
            step.costs.filter { it.confidence != CostConfidence.NEEDS_CONFIRMATION }
                .map { it.copy(resourceId = canonicalProgressionResourceId(it.resourceId)) }
        }.groupBy { it.resourceId }
        val requirements = allCosts.map { (resourceId, costs) ->
            // Saturate instead of wrapping to a negative requirement on very large totals.
            val required = costs.fold(0L) { total, cost ->
                if (Long.MAX_VALUE - total < cost.quantity) Long.MAX_VALUE
                else total + cost.quantity
            }
            val owned = confirmedStocks[resourceId]
            ResourceRequirement(
                resourceId = resourceId,
                required = required,
                ownedConfirmed = owned,
                missing = owned?.let { (required - it).coerceAtLeast(0L) },
                confidence = costs.maxByOrNull { it.confidence.ordinal }!!.confidence,
                sources = costs.mapNotNull { it.sourceUrl?.takeIf(::isSafeProgressionSourceUrl) }.distinct()
            )
        }.sortedByDescending { it.missing ?: it.required }

        val unknownIds = steps.filter { step ->
            !step.dataComplete ||
                step.costs.any { it.confidence == CostConfidence.NEEDS_CONFIRMATION } ||
                step.prerequisites.any { it !in byId } ||
                step.id in blockedIds || step.id in cyclicIds
        }.map { it.id }

        return ProgressionPlan(
            steps = ordered + steps.filter { it.id in unresolvedIds },
            requirements = requirements,
            unknownStepIds = unknownIds,
            missingPrerequisiteIds = missingPrerequisites,
            cyclicStepIds = cyclicIds.toList(),
            blockedStepIds = blockedIds.sorted(),
            totalKnownDurationSeconds = if (steps.all { it.dataComplete && it.durationSeconds != null } &&
                missingPrerequisites.isEmpty() && cyclicIds.isEmpty() && blockedIds.isEmpty())
                steps.fold(0L) { total, step ->
                    val duration = step.durationSeconds!!
                    if (Long.MAX_VALUE - total < duration) Long.MAX_VALUE else total + duration
                } else null
        )
    }

    fun freeSourceAdvice(resourceId: String, unlockedSources: Map<String, List<String>>): List<String> =
        unlockedSources[resourceId].orEmpty().distinct()
}


/**
 * A target ID and its levels are meaningful only inside the selected progression domain.
 * Switching domains must clear the draft so a building level cannot be saved as a hero,
 * research, robot, equipment, or troop objective by mistake.
 */
fun shouldResetProgressionTargetInputs(
    previousDomain: ProgressionDomain,
    nextDomain: ProgressionDomain
): Boolean = previousDomain != nextDomain


/**
 * Progression source references are untrusted imported/community data.
 * Only absolute HTTP(S) links with a host and without embedded credentials
 * may be exposed as clickable sources by the UI.
 */
internal fun isSafeProgressionSourceUrl(value: String): Boolean {
    val uri = runCatching { URI(value.trim()) }.getOrNull() ?: return false
    return (uri.scheme.equals("https", ignoreCase = true) ||
        uri.scheme.equals("http", ignoreCase = true)) &&
        !uri.host.isNullOrBlank() &&
        uri.rawUserInfo == null
}

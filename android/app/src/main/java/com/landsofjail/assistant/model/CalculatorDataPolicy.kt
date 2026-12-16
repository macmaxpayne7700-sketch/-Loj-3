package com.landsofjail.assistant.model

import kotlinx.serialization.Serializable

/**
 * Policy used to decide which stored observations may feed calculator inputs.
 * Changing this value never deletes observations or their history.
 */
@Serializable
enum class CalculatorDataMode {
    MANUAL,
    AUTOMATIC,
    MIXED
}

/** Origin of a value. Uncertain OCR is deliberately never an active input. */
@Serializable
enum class CalculatorValueSource {
    MANUAL_ENTRY,
    MANUAL_CONFIRMATION,
    AUTOMATIC_VALIDATED,
    AUTOMATIC_UNCERTAIN
}

/**
 * A durable observation for one stable calculator field key.
 *
 * Values are stored as strings so this policy can be shared by numeric,
 * textual and enum-backed calculators. Each calculator parses and validates
 * the selected value into its domain type after resolution.
 */
@Serializable
data class CalculatorFieldObservation(
    val fieldKey: String,
    val value: String,
    val source: CalculatorValueSource,
    val updatedAtEpochMillis: Long,
    val confidence: Float? = null,
    /** Set for player edits/confirmations that must win in MIXED mode. */
    val manualOverride: Boolean = source == CalculatorValueSource.MANUAL_ENTRY ||
        source == CalculatorValueSource.MANUAL_CONFIRMATION
) {
    init {
        require(fieldKey.isNotBlank())
        require(value.isNotBlank())
        require(updatedAtEpochMillis >= 0L)
        require(confidence == null || confidence.isFinite() && confidence in 0f..1f)
        require(!manualOverride || source == CalculatorValueSource.MANUAL_ENTRY ||
            source == CalculatorValueSource.MANUAL_CONFIRMATION)
    }
}

enum class CalculatorResolutionStatus {
    SELECTED,
    UNKNOWN,
    CONFLICT
}

data class CalculatorFieldResolution(
    val status: CalculatorResolutionStatus,
    val observation: CalculatorFieldObservation? = null
) {
    val value: String?
        get() = observation?.value
}

object CalculatorDataResolver {
    /**
     * Resolve one field without discarding any input observations.
     *
     * Equal-time disagreement is always a conflict rather than an arbitrary
     * choice. In MIXED mode a manual override wins regardless of capture time.
     */
    fun resolve(
        fieldKey: String,
        observations: List<CalculatorFieldObservation>,
        mode: CalculatorDataMode
    ): CalculatorFieldResolution {
        require(fieldKey.isNotBlank())
        val matching = observations.filter { it.fieldKey == fieldKey }
        if (matching.isEmpty()) return CalculatorFieldResolution(CalculatorResolutionStatus.UNKNOWN)

        val eligible = when (mode) {
            CalculatorDataMode.MANUAL -> matching.filter { it.source.isManual() }
            CalculatorDataMode.AUTOMATIC -> matching.filter {
                it.source.isManual() || it.source == CalculatorValueSource.AUTOMATIC_VALIDATED
            }
            CalculatorDataMode.MIXED -> {
                val manualOverrides = matching.filter { it.manualOverride && it.source.isManual() }
                if (manualOverrides.isNotEmpty()) manualOverrides
                else matching.filter {
                    it.source.isManual() || it.source == CalculatorValueSource.AUTOMATIC_VALIDATED
                }
            }
        }
        if (eligible.isEmpty()) return CalculatorFieldResolution(CalculatorResolutionStatus.UNKNOWN)

        val latestTimestamp = eligible.maxOf { it.updatedAtEpochMillis }
        val latest = eligible.filter { it.updatedAtEpochMillis == latestTimestamp }
        val distinctValues = latest.map { it.value }.distinct()
        if (distinctValues.size != 1) {
            return CalculatorFieldResolution(CalculatorResolutionStatus.CONFLICT)
        }

        // If duplicate equivalent observations share the timestamp, prefer the
        // strongest provenance deterministically, then the best known confidence.
        val chosen = latest.sortedWith(
            compareByDescending<CalculatorFieldObservation> { it.source.priority() }
                .thenByDescending { it.confidence ?: -1f }
                .thenBy { it.value }
        ).first()
        return CalculatorFieldResolution(CalculatorResolutionStatus.SELECTED, chosen)
    }

    /** Explicitly release a manual override while retaining its history. */
    fun releaseManualOverride(
        fieldKey: String,
        observations: List<CalculatorFieldObservation>
    ): List<CalculatorFieldObservation> {
        require(fieldKey.isNotBlank())
        return observations.map { observation ->
            if (observation.fieldKey == fieldKey && observation.manualOverride) {
                observation.copy(manualOverride = false)
            } else observation
        }
    }

    private fun CalculatorValueSource.isManual(): Boolean =
        this == CalculatorValueSource.MANUAL_ENTRY ||
            this == CalculatorValueSource.MANUAL_CONFIRMATION

    private fun CalculatorValueSource.priority(): Int = when (this) {
        CalculatorValueSource.MANUAL_CONFIRMATION -> 4
        CalculatorValueSource.MANUAL_ENTRY -> 3
        CalculatorValueSource.AUTOMATIC_VALIDATED -> 2
        CalculatorValueSource.AUTOMATIC_UNCERTAIN -> 1
    }
}


/** Append observations without overwriting prior provenance/history. */
object CalculatorObservationHistory {
    fun upsert(
        existing: List<CalculatorFieldObservation>,
        incoming: CalculatorFieldObservation
    ): List<CalculatorFieldObservation> {
        val duplicateIndices = existing.indices.filter { index ->
            val observation = existing[index]
            observation.fieldKey == incoming.fieldKey &&
                observation.value == incoming.value &&
                observation.source == incoming.source &&
                observation.updatedAtEpochMillis == incoming.updatedAtEpochMillis &&
                observation.manualOverride == incoming.manualOverride
        }
        if (duplicateIndices.isNotEmpty()) {
            val bestConfidence = (duplicateIndices.map { existing[it].confidence } +
                incoming.confidence).filterNotNull().maxOrNull()
            val firstIndex = duplicateIndices.first()
            val first = existing[firstIndex]
            val replacement = first.copy(confidence = bestConfidence)
            val duplicateIndexSet = duplicateIndices.toSet()
            val result = existing.mapIndexedNotNull { index, observation ->
                when {
                    index == firstIndex -> replacement
                    index in duplicateIndexSet -> null
                    else -> observation
                }
            }
            if (result == existing) return existing
            return result
        }
        return (existing + incoming).sortedWith(
            compareBy<CalculatorFieldObservation> { it.fieldKey }
                .thenBy { it.updatedAtEpochMillis }
                .thenBy { it.source.name }
                .thenBy { it.value }
        )
    }
}

package com.landsofjail.assistant.ui

import com.landsofjail.assistant.model.CalculatorDataResolver
import com.landsofjail.assistant.model.CalculatorFieldObservation
import com.landsofjail.assistant.model.CalculatorResolutionStatus
import com.landsofjail.assistant.model.CalculatorValueSource
import com.landsofjail.assistant.model.ProgressionPlayerProfile
import com.landsofjail.assistant.model.canonicalProgressionResourceId

internal enum class ProgressionResourceDisplaySource {
    MANUAL,
    OCR,
    REVIEW
}

internal data class ProgressionResourceDisplayRow(
    val resourceId: String,
    val quantity: Long,
    val source: ProgressionResourceDisplaySource
)

/**
 * Builds one display row per canonical resource. Active quantities come only
 * from calculatorResourceStocks(), which applies the profile's own data policy.
 * When no value is selected, the newest observation is shown only as REVIEW.
 */
internal fun progressionResourceDisplayRows(
    profile: ProgressionPlayerProfile
): List<ProgressionResourceDisplayRow> {
    val legacyObservations = profile.resourceStocks.map { stock ->
        CalculatorFieldObservation(
            fieldKey = "progression:stock:${canonicalProgressionResourceId(stock.resourceId)}",
            value = stock.quantity.toString(),
            source = if (stock.confirmed) CalculatorValueSource.MANUAL_CONFIRMATION
                else CalculatorValueSource.AUTOMATIC_UNCERTAIN,
            updatedAtEpochMillis = stock.updatedAtEpochMillis,
            confidence = if (stock.confirmed) 1f else null,
            manualOverride = stock.confirmed
        )
    }
    val storedObservations = profile.calculatorObservations
        .filter { it.fieldKey.startsWith("progression:stock:") }
        .mapNotNull { observation ->
            val resourceId = canonicalProgressionResourceId(
                observation.fieldKey.removePrefix("progression:stock:")
            )
            if (resourceId.isBlank()) null
            else observation.copy(fieldKey = "progression:stock:$resourceId") to resourceId
        }
    val legacyById = legacyObservations.mapNotNull { observation ->
        val id = canonicalProgressionResourceId(
            observation.fieldKey.removePrefix("progression:stock:")
        ).takeIf { it.isNotBlank() } ?: return@mapNotNull null
        observation to id
    }
    val ids = (storedObservations.map { it.second } + legacyById.map { it.second })
        .distinct()
        .sorted()
    val activeStocks = profile.calculatorResourceStocks()
        .associateBy { canonicalProgressionResourceId(it.resourceId) }

    return ids.mapNotNull { resourceId ->
        val key = "progression:stock:$resourceId"
        val observations = storedObservations.filter { it.second == resourceId }.map { it.first } +
            legacyById.filter { it.second == resourceId }.map { it.first }
        val resolution = CalculatorDataResolver.resolve(
            key,
            observations,
            profile.calculatorDataMode
        )
        val active = activeStocks[resourceId]
        if (resolution.status == CalculatorResolutionStatus.SELECTED && active != null) {
            val source = when (resolution.observation?.source) {
                CalculatorValueSource.MANUAL_ENTRY,
                CalculatorValueSource.MANUAL_CONFIRMATION -> ProgressionResourceDisplaySource.MANUAL
                CalculatorValueSource.AUTOMATIC_VALIDATED -> ProgressionResourceDisplaySource.OCR
                else -> ProgressionResourceDisplaySource.REVIEW
            }
            ProgressionResourceDisplayRow(resourceId, active.quantity, source)
        } else {
            val latest = observations.maxWithOrNull(
                compareBy<CalculatorFieldObservation> { it.updatedAtEpochMillis }
                    .thenBy { it.source.name }
                    .thenBy { it.value }
            ) ?: return@mapNotNull null
            val quantity = latest.value.toLongOrNull()?.takeIf { it >= 0L }
                ?: return@mapNotNull null
            ProgressionResourceDisplayRow(
                resourceId,
                quantity,
                ProgressionResourceDisplaySource.REVIEW
            )
        }
    }
}

package com.landsofjail.assistant.model

/**
 * Inserts or replaces an item by its stable identifier without allowing
 * replayed work to create duplicate history entries.
 */
internal fun <T> prependOrReplaceById(
    current: List<T>,
    incoming: T,
    idOf: (T) -> String,
    limit: Int = Int.MAX_VALUE
): List<T> {
    require(limit > 0) { "History limit must be positive." }
    val incomingId = idOf(incoming)
    require(incomingId.isNotBlank()) { "History identifiers must not be blank." }
    return (listOf(incoming) + current.filterNot { idOf(it) == incomingId }).take(limit)
}

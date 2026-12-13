package com.landsofjail.assistant.data

/**
 * Enforces the durability boundary between user confirmation and queue completion.
 * A failed profile commit leaves the review pending so the queue can recover it.
 */
internal suspend fun commitProfileBeforeCompletingReview(
    persistProfile: suspend () -> Boolean,
    completeReview: () -> Unit
): Boolean {
    if (!persistProfile()) return false
    completeReview()
    return true
}

/**
 * Stable analysis identity for a durable queue item. Reprocessing the same item
 * after process death must replace its prior history record rather than duplicate it.
 */
internal fun captureAnalysisIdForQueueItem(queueItemId: String): String {
    require(queueItemId.isNotBlank()) { "Capture queue item ID must not be blank." }
    return "capture-$queueItemId"
}

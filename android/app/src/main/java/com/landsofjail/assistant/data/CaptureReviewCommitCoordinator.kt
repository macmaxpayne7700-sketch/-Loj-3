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

package com.landsofjail.assistant.ui

/**
 * Coalesces lifecycle refresh triggers for the same account while allowing
 * account switches and explicit refreshes to supersede an in-flight read.
 */
internal fun shouldStartImprovementRequestRefresh(
    isLoading: Boolean,
    sameAccount: Boolean,
    force: Boolean
): Boolean = force || !isLoading || !sameAccount

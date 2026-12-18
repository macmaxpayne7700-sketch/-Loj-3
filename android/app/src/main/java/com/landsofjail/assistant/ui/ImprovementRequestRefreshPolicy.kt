package com.landsofjail.assistant.ui

/**
 * Prevents lifecycle/initial refresh triggers from issuing overlapping requests.
 * Explicit user or post-mutation refreshes may supersede an in-flight read.
 */
internal fun shouldStartImprovementRequestRefresh(isLoading: Boolean, force: Boolean): Boolean =
    force || !isLoading

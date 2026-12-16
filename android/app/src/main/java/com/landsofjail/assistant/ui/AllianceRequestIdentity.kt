package com.landsofjail.assistant.ui

/**
 * Rejects asynchronous Alliance results unless both the authenticated account and
 * the linked alliance still match the identity captured when the request started.
 */
internal fun isAllianceRequestIdentityCurrent(
    expectedAllianceId: String,
    expectedUserId: String,
    currentAllianceId: String,
    currentUserId: String
): Boolean =
    expectedAllianceId.isNotBlank() &&
        expectedUserId.isNotBlank() &&
        expectedAllianceId == currentAllianceId &&
        expectedUserId == currentUserId

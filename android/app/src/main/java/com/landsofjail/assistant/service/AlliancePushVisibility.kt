package com.landsofjail.assistant.service

/**
 * Rejects stale alliance pushes after sign-out and pushes routed to a different
 * account than the one currently active on this installation.
 */
internal fun shouldDisplayAlliancePush(
    hasNotificationPermission: Boolean,
    activeUserId: String?,
    recipientUserId: String?,
    hasMessageBody: Boolean
): Boolean =
    hasNotificationPermission &&
        !activeUserId.isNullOrBlank() &&
        !recipientUserId.isNullOrBlank() &&
        activeUserId == recipientUserId &&
        hasMessageBody

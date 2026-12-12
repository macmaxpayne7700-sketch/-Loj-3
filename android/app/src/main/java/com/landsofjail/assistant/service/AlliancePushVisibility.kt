package com.landsofjail.assistant.service

/** Prevents stale alliance pushes from being shown after the user has signed out. */
internal fun shouldDisplayAlliancePush(
    hasNotificationPermission: Boolean,
    hasActiveSession: Boolean,
    hasMessageBody: Boolean
): Boolean = hasNotificationPermission && hasActiveSession && hasMessageBody

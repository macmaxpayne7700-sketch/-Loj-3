package com.landsofjail.assistant.service

/**
 * Pure reducer for ordered UsageStats foreground/background transitions.
 * A background transition deliberately clears the foreground package.
 */
internal class UsageForegroundEventState {
    private var latestTimestamp = 0L
    private var latestPackage: String? = null
    private var latestWasForeground = false

    fun record(packageName: String, timestamp: Long, isForeground: Boolean) {
        if (timestamp < latestTimestamp) return
        latestTimestamp = timestamp
        latestPackage = packageName
        latestWasForeground = isForeground
    }

    fun currentPackage(): String? = latestPackage.takeIf { latestWasForeground }
}

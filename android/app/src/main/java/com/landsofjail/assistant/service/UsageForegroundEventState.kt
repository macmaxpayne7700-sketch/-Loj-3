package com.landsofjail.assistant.service

/**
 * Pure reducer for ordered UsageStats foreground/background transitions.
 *
 * Android does not document a tie-break rule for distinct events with the same
 * timestamp. A conflicting tie therefore clears the known foreground state
 * until a strictly newer event arrives, rather than trusting iteration order.
 */
internal class UsageForegroundEventState {
    private var hasEvent = false
    private var latestTimestamp = 0L
    private var latestPackage: String? = null
    private var latestWasForeground = false
    private var latestTimestampAmbiguous = false

    fun record(packageName: String, timestamp: Long, isForeground: Boolean) {
        if (hasEvent && timestamp < latestTimestamp) return

        if (hasEvent && timestamp == latestTimestamp) {
            if (latestTimestampAmbiguous) return
            val sameTransition = latestPackage == packageName &&
                latestWasForeground == isForeground
            if (!sameTransition) {
                latestPackage = null
                latestWasForeground = false
                latestTimestampAmbiguous = true
            }
            return
        }

        hasEvent = true
        latestTimestamp = timestamp
        latestPackage = packageName
        latestWasForeground = isForeground
        latestTimestampAmbiguous = false
    }

    fun currentPackage(): String? =
        latestPackage.takeIf { hasEvent && !latestTimestampAmbiguous && latestWasForeground }

    fun reset() {
        hasEvent = false
        latestTimestamp = 0L
        latestPackage = null
        latestWasForeground = false
        latestTimestampAmbiguous = false
    }
}

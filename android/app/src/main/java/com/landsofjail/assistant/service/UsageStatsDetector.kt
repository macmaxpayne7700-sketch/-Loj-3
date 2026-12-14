package com.landsofjail.assistant.service

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.Settings

internal data class UsageEventsQueryWindow(
    val startTimeMs: Long,
    val endTimeMs: Long
)

/** Treat permission revocation between the AppOps check and query as unavailable access. */
internal fun <T> queryUsageEventsSafely(query: () -> T): T? = try {
    query()
} catch (_: SecurityException) {
    null
}

/** Builds a strictly ordered, overflow-safe UsageStats query interval. */
internal fun usageEventsQueryWindow(
    lastQueriedAtMs: Long,
    endTimeMs: Long,
    windowMs: Long
): UsageEventsQueryWindow? {
    if (endTimeMs <= 0L) return null
    val safeWindow = windowMs.coerceAtLeast(1L)
    val fallbackStart = if (safeWindow >= endTimeMs) 0L else endTimeMs - safeWindow
    val overlapStart = if (lastQueriedAtMs <= 0L || endTimeMs <= lastQueriedAtMs) {
        fallbackStart
    } else {
        val overlap = if (lastQueriedAtMs <= 2_000L) 0L else lastQueriedAtMs - 2_000L
        maxOf(overlap, fallbackStart)
    }
    val start = overlapStart.coerceAtMost(endTimeMs - 1L)
    return UsageEventsQueryWindow(start, endTimeMs)
}

object UsageStatsDetector {

    private val foregroundStateLock = Any()
    private var lastQueriedAt = 0L
    private val foregroundEventState = UsageForegroundEventState()

    /** Clear cached UsageStats events when monitoring stops or access is revoked. */
    fun resetForegroundState() {
        synchronized(foregroundStateLock) {
            lastQueriedAt = 0L
            foregroundEventState.reset()
        }
    }

    // Vrai identifiant Google Play de Lands of Jail (Just Game Technology)
    const val DEFAULT_GAME_PACKAGE_KEYWORD = "com.justgame.jails"

    fun hasUsageStatsPermission(context: Context): Boolean = try {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        mode == AppOpsManager.MODE_ALLOWED
    } catch (_: SecurityException) {
        false
    }

    fun openUsageAccessSettings(context: Context) {
        val intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun openOverlaySettings(context: Context) {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    /**
     * Suit les transitions de premier plan sans rescanner l'historique complet à
     * chaque interrogation. Le premier appel récupère 24 h d'événements ; les
     * suivants ne relisent qu'une petite fenêtre de chevauchement.
     */
    fun getRecentForegroundPackage(context: Context, windowMs: Long = 86_400_000L): String? {
        if (!hasUsageStatsPermission(context)) {
            resetForegroundState()
            return null
        }
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager

        return synchronized(foregroundStateLock) {
            // Read wall time only after acquiring the lock: otherwise a concurrent
            // caller could capture an older timestamp, wait, then falsely look like
            // a system-clock rollback after the preceding query has completed.
            val endTime = System.currentTimeMillis()
            // Wall-clock corrections can move time backwards. Drop the old event
            // cursor/state so a query is never issued with startTime > endTime.
            if (lastQueriedAt > 0L && endTime <= lastQueriedAt) {
                lastQueriedAt = 0L
                foregroundEventState.reset()
            }
            val interval = usageEventsQueryWindow(lastQueriedAt, endTime, windowMs)
                ?: return@synchronized null
            // Usage Access can be revoked in Settings after the permission check above.
            // Android may then throw SecurityException from queryEvents; clear the cached
            // cursor so a later re-grant starts with a fresh history window.
            val events = queryUsageEventsSafely {
                usm.queryEvents(interval.startTimeMs, interval.endTimeMs)
            } ?: run {
                lastQueriedAt = 0L
                foregroundEventState.reset()
                return@synchronized null
            }
            val event = UsageEvents.Event()

            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                val (isForegroundEvent, isBackgroundEvent) =
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        (event.eventType == UsageEvents.Event.ACTIVITY_RESUMED) to
                            (event.eventType == UsageEvents.Event.ACTIVITY_PAUSED ||
                                event.eventType == UsageEvents.Event.ACTIVITY_STOPPED)
                    } else {
                        @Suppress("DEPRECATION")
                        val type = event.eventType
                        @Suppress("DEPRECATION")
                        (type == UsageEvents.Event.MOVE_TO_FOREGROUND) to
                            (type == UsageEvents.Event.MOVE_TO_BACKGROUND)
                    }

                if (isForegroundEvent || isBackgroundEvent) {
                    foregroundEventState.record(
                        event.packageName,
                        event.timeStamp,
                        isForegroundEvent
                    )
                }
            }

            lastQueriedAt = endTime
            foregroundEventState.currentPackage()
        }
    }

    fun isLandsOfJailPackage(packageName: String?, targetFilter: String): Boolean {
        if (packageName.isNullOrBlank()) return false
        val normalizedPkg = packageName.lowercase()
        val normalizedFilter = targetFilter.trim().lowercase()
        val knownKeywords = listOf(
            "com.justgame.jails",
            "justgame.jails",
            "landsofjail",
            "lands.of.jail"
        )
        if (knownKeywords.any { normalizedPkg == it || normalizedPkg.contains(it) }) {
            return true
        }
        return normalizedFilter.isNotEmpty() &&
            (normalizedPkg == normalizedFilter || normalizedPkg.contains(normalizedFilter))
    }
}

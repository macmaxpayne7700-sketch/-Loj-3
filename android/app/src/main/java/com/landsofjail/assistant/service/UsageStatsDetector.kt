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

object UsageStatsDetector {

    // Vrai identifiant Google Play de Lands of Jail (Just Game Technology)
    const val DEFAULT_GAME_PACKAGE_KEYWORD = "com.justgame.jails"

    fun hasUsageStatsPermission(context: Context): Boolean {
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
        return mode == AppOpsManager.MODE_ALLOWED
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
     * Retourne le dernier package dont l'activité est réellement au premier plan.
     * Une transition vers l'arrière-plan annule le dernier événement de reprise :
     * queryUsageStats.lastTimeUsed ne permet pas, à lui seul, de prouver qu'une
     * application est encore au premier plan.
     */
    fun getRecentForegroundPackage(context: Context, windowMs: Long = 86_400_000L): String? {
        if (!hasUsageStatsPermission(context)) return null
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val endTime = System.currentTimeMillis()
        val startTime = endTime - windowMs.coerceAtLeast(1L)
        val events = usm.queryEvents(startTime, endTime)
        val event = UsageEvents.Event()
        var latestPackage: String? = null
        var latestTimestamp = 0L
        var latestIsForeground = false

        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            val isForegroundEvent: Boolean
            val isBackgroundEvent: Boolean
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                isForegroundEvent = event.eventType == UsageEvents.Event.ACTIVITY_RESUMED
                isBackgroundEvent = event.eventType == UsageEvents.Event.ACTIVITY_PAUSED ||
                    event.eventType == UsageEvents.Event.ACTIVITY_STOPPED
            } else {
                @Suppress("DEPRECATION")
                val type = event.eventType
                @Suppress("DEPRECATION")
                run {
                    isForegroundEvent = type == UsageEvents.Event.MOVE_TO_FOREGROUND
                    isBackgroundEvent = type == UsageEvents.Event.MOVE_TO_BACKGROUND
                }
            }

            if ((isForegroundEvent || isBackgroundEvent) && event.timeStamp >= latestTimestamp) {
                latestTimestamp = event.timeStamp
                latestPackage = event.packageName
                latestIsForeground = isForegroundEvent
            }
        }

        return latestPackage?.takeIf { latestIsForeground }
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

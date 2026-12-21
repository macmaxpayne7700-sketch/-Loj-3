package com.landsofjail.assistant

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import java.util.Calendar

/**
 * Selects the launcher artwork from the real calendar seasons in the
 * Northern Hemisphere (meteorological seasons). No network or permissions.
 */
internal object SeasonalLauncherIcon {
    private val aliases = listOf(
        "MainActivityWinter",
        "MainActivitySpring",
        "MainActivitySummer",
        "MainActivityAutumn"
    )

    internal fun aliasForMonth(month: Int): String = when (month) {
        12, 1, 2 -> "MainActivityWinter"
        3, 4, 5 -> "MainActivitySpring"
        6, 7, 8 -> "MainActivitySummer"
        9, 10, 11 -> "MainActivityAutumn"
        else -> throw IllegalArgumentException("Month must be between 1 and 12")
    }

    /** Drawable used by the in-app Coach mascot; it follows the same seasonal calendar as the launcher. */
    internal fun drawableForMonth(month: Int): Int = when (month) {
        12, 1, 2 -> R.drawable.wolf_launcher_winter
        3, 4, 5 -> R.drawable.wolf_launcher_spring
        6, 7, 8 -> R.drawable.wolf_launcher_summer
        9, 10, 11 -> R.drawable.wolf_launcher_autumn
        else -> throw IllegalArgumentException("Month must be between 1 and 12")
    }

    /** Returns the complete desired launcher-alias state, with exactly one enabled alias. */
    internal fun enabledAliasesForMonth(month: Int): Set<String> =
        setOf(aliasForMonth(month))

    /**
     * Enables the new season before disabling the previous alias, so a month
     * boundary never leaves the launcher temporarily without an active icon.
     */
    internal fun aliasUpdateOrderForMonth(month: Int): List<String> {
        val selected = aliasForMonth(month)
        return listOf(selected) + aliases.filterNot { it == selected }
    }

    fun refresh(context: Context) {
        val month = Calendar.getInstance().get(Calendar.MONTH) + 1
        val enabledAliases = enabledAliasesForMonth(month)
        val packageManager = context.packageManager
        aliasUpdateOrderForMonth(month).forEach { alias ->
            val state = if (alias in enabledAliases) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            } else {
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            }
            packageManager.setComponentEnabledSetting(
                ComponentName(context, "${context.packageName}.$alias"),
                state,
                PackageManager.DONT_KILL_APP
            )
        }
    }
}

package com.landsofjail.assistant.ui

/**
 * Seasonal dashboard accent palette shared by the app theme.
 * Month values follow java.util.Calendar: 1 = January, 12 = December.
 */
internal fun seasonalAccentArgbForMonth(month: Int): Long = when (month) {
    12, 1, 2 -> 0xFF60A5FA // Winter: glacier blue
    3, 4, 5 -> 0xFF4ADE80 // Spring: fresh green
    6, 7, 8 -> 0xFFFBBF24 // Summer: sunny gold
    9, 10, 11 -> 0xFFF97316 // Autumn: copper orange
    else -> throw IllegalArgumentException("Month must be between 1 and 12")
}

/**
 * A coordinated secondary highlight keeps the dashboard's decorative details
 * seasonal instead of leaving spring, summer and autumn with winter-blue accents.
 */
internal fun seasonalSecondaryArgbForMonth(month: Int): Long = when (month) {
    12, 1, 2 -> 0xFF8DDCFF // Winter: ice
    3, 4, 5 -> 0xFFA7F3D0 // Spring: mint
    6, 7, 8 -> 0xFFFFE7A3 // Summer: warm light
    9, 10, 11 -> 0xFFFDBA74 // Autumn: amber
    else -> throw IllegalArgumentException("Month must be between 1 and 12")
}

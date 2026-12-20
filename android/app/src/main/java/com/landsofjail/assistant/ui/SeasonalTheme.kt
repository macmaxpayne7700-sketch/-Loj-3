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

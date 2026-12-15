package com.landsofjail.assistant.data

/**
 * Accept only server offsets explainable by the single chunk currently being sent.
 * A larger jump could otherwise make the client skip bytes it never confirmed.
 */
internal fun isTusOffsetReconciliable(
    currentOffset: Long,
    chunkLength: Long,
    totalSize: Long,
    serverOffset: Long
): Boolean {
    if (currentOffset < 0L || chunkLength <= 0L || totalSize < 0L) return false
    if (currentOffset > totalSize || chunkLength > totalSize - currentOffset) return false
    val chunkEnd = currentOffset + chunkLength
    return serverOffset in currentOffset..chunkEnd
}

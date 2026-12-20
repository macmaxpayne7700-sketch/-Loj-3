package com.landsofjail.assistant.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TusUploadOffsetTest {
    @Test
    fun acceptsUnchangedOffsetWhenServerDidNotReceiveChunk() {
        assertTrue(isTusOffsetReconciliable(12L, 6L, 30L, 12L))
    }

    @Test
    fun acceptsPartialOrCompleteProgressWithinCurrentChunk() {
        assertTrue(isTusOffsetReconciliable(12L, 6L, 30L, 15L))
        assertTrue(isTusOffsetReconciliable(12L, 6L, 30L, 18L))
    }

    @Test
    fun rejectsServerOffsetBeyondCurrentChunk() {
        assertFalse(isTusOffsetReconciliable(12L, 6L, 30L, 19L))
        assertFalse(isTusOffsetReconciliable(12L, 6L, 30L, 30L))
    }

    @Test
    fun rejectsInvalidCurrentChunkBounds() {
        assertFalse(isTusOffsetReconciliable(-1L, 6L, 30L, 0L))
        assertFalse(isTusOffsetReconciliable(12L, 0L, 30L, 12L))
        assertFalse(isTusOffsetReconciliable(12L, 6L, 30L, 31L))
        assertFalse(isTusOffsetReconciliable(28L, 6L, 30L, 28L))
    }
    @Test
    fun acceptsChunkEndingExactlyAtLongMaximumWithoutOverflow() {
        assertTrue(
            isTusOffsetReconciliable(
                Long.MAX_VALUE - 10L,
                10L,
                Long.MAX_VALUE,
                Long.MAX_VALUE
            )
        )
    }

    @Test
    fun rejectsNegativeTotalAndOffsetBeyondTotal() {
        assertFalse(isTusOffsetReconciliable(0L, 1L, -1L, 0L))
        assertFalse(isTusOffsetReconciliable(11L, 1L, 10L, 11L))
    }

    @Test
    fun rejectsServerOffsetBeforeCurrentOffset() {
        assertFalse(isTusOffsetReconciliable(12L, 6L, 30L, 11L))
    }


    @Test
    fun acceptsOnlyConfirmedBytesInFinalPartialChunk() {
        assertTrue(isTusOffsetReconciliable(24L, 6L, 30L, 30L))
        assertTrue(isTusOffsetReconciliable(24L, 6L, 30L, 27L))
        assertFalse(isTusOffsetReconciliable(24L, 6L, 30L, 31L))
    }

    @Test
    fun acceptsEveryOffsetInsideSmallChunksAndRejectsBothOutsideBoundaries() {
        for (total in 1L..64L) {
            for (start in 0L until total) {
                for (length in 1L..(total - start)) {
                    val end = start + length
                    for (serverOffset in start..end) {
                        assertTrue(
                            "expected offset $serverOffset in [$start,$end] for total $total",
                            isTusOffsetReconciliable(start, length, total, serverOffset)
                        )
                    }
                    assertFalse(
                        "accepted offset before chunk: start=$start length=$length total=$total",
                        isTusOffsetReconciliable(start, length, total, start - 1L)
                    )
                    assertFalse(
                        "accepted offset after chunk: end=$end total=$total",
                        isTusOffsetReconciliable(start, length, total, end + 1L)
                    )
                }
            }
        }
    }

    @Test
    fun rejectsEmptyArchiveAndZeroLengthFinalChunk() {
        assertFalse(isTusOffsetReconciliable(0L, 1L, 0L, 0L))
        assertFalse(isTusOffsetReconciliable(0L, 0L, 0L, 0L))
    }

}

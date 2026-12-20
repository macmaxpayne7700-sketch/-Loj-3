package com.landsofjail.assistant.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CloudArchivePaginationTest {
    @Test
    fun fullServerPageAdvancesByRawRowsEvenWhenSomeRowsAreFiltered() {
        // The server returned 100 rows; only a subset may be recognized as ZIP archives.
        assertEquals(100, nextCloudArchivePageOffset(
            currentOffset = 0,
            rawPageSize = 100,
            pageLimit = 100
        ))
    }

    @Test
    fun shortServerPageStopsPaginationRegardlessOfParsedArchiveCount() {
        // Even if all rows are ignored, the raw short page is the end of the listing.
        assertNull(nextCloudArchivePageOffset(
            currentOffset = 100,
            rawPageSize = 7,
            pageLimit = 100
        ))
    }

    @Test
    fun fullServerPageContinuesFromCurrentRawOffset() {
        assertEquals(250, nextCloudArchivePageOffset(
            currentOffset = 150,
            rawPageSize = 100,
            pageLimit = 100
        ))
    }

    @Test(expected = IllegalArgumentException::class)
    fun oversizedServerPageIsRejectedInsteadOfSkippingRows() {
        nextCloudArchivePageOffset(currentOffset = 0, rawPageSize = 101, pageLimit = 100)
    }

    @Test(expected = IllegalArgumentException::class)
    fun negativeCurrentOffsetIsRejected() {
        nextCloudArchivePageOffset(currentOffset = -1, rawPageSize = 0, pageLimit = 100)
    }

    @Test(expected = IllegalArgumentException::class)
    fun negativeServerPageSizeIsRejected() {
        nextCloudArchivePageOffset(currentOffset = 0, rawPageSize = -1)
    }

    @Test(expected = IllegalArgumentException::class)
    fun zeroPageLimitIsRejected() {
        nextCloudArchivePageOffset(currentOffset = 0, rawPageSize = 0, pageLimit = 0)
    }

    @Test(expected = ArithmeticException::class)
    fun offsetOverflowIsRejectedRatherThanWrapping() {
        nextCloudArchivePageOffset(
            currentOffset = Int.MAX_VALUE - 10,
            rawPageSize = 100,
            pageLimit = 100
        )
    }

    @Test
    fun validCloudArchiveSizesAreParsedWithinTheLimit() {
        assertEquals(1L, parseCloudProfileArchiveSize("1"))
        assertEquals(160L * 1024L * 1024L, parseCloudProfileArchiveSize("167772160"))
    }

    @Test
    fun missingAndMalformedCloudArchiveSizesAreRejected() {
        listOf(null, "", " ", "0", "-1", "12.5", "abc", "167772161").forEach { raw ->
            val result = runCatching { parseCloudProfileArchiveSize(raw) }
            org.junit.Assert.assertTrue("Expected rejection for size=$raw", result.isFailure)
        }
    }

    @Test
    fun excessivelyLongCloudArchiveSizeMetadataIsRejectedBeforeNumericParsing() {
        val result = runCatching { parseCloudProfileArchiveSize("9".repeat(100_000)) }
        org.junit.Assert.assertTrue(result.isFailure)
    }

    @Test
    fun cloudArchiveSizeOverflowIsRejected() {
        val result = runCatching { parseCloudProfileArchiveSize("999999999999999999999999999") }
        org.junit.Assert.assertTrue(result.isFailure)
    }
}

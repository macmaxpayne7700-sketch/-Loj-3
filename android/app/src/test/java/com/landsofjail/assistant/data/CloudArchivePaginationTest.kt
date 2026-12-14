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
    fun negativeServerPageSizeIsRejected() {
        nextCloudArchivePageOffset(currentOffset = 0, rawPageSize = -1)
    }
}

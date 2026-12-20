package com.landsofjail.assistant.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UsageEventsQuerySafelyTest {
    @Test
    fun convertsPermissionRevocationToUnavailableResult() {
        assertNull(
            queryUsageEventsSafely<String> {
                throw SecurityException("Usage Access revoked")
            }
        )
    }

    @Test
    fun returnsSuccessfulQueryResultUnchanged() {
        val result = Any()
        val actual = queryUsageEventsSafely { result }

        assertEquals(result, actual)
    }

    @Test(expected = IllegalStateException::class)
    fun doesNotHideUnexpectedQueryFailures() {
        queryUsageEventsSafely<String> {
            throw IllegalStateException("unexpected provider failure")
        }
    }

    @Test(expected = LinkageError::class)
    fun doesNotHideFatalRuntimeFailures() {
        queryUsageEventsSafely<String> {
            throw LinkageError("runtime linkage failure")
        }
    }
}

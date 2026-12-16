package com.landsofjail.assistant.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CloudProfileBatchIdentityTest {
    @Test
    fun acceptsTokenRefreshForTheSameAccount() {
        val batch = CloudProfileBatchIdentity("user-a")
        val result = runCatching { batch.requireSameAccount("user-a") }
        assertTrue(result.isSuccess)
    }

    @Test
    fun rejectsAccountSwitchBeforeTheNextProfileUpload() {
        val batch = CloudProfileBatchIdentity("user-a")
        val result = runCatching { batch.requireSameAccount("user-b") }
        assertFalse(result.isSuccess)
    }

    @Test
    fun rejectsStartingAccountWithSurroundingWhitespaceOrControlCharacters() {
        assertFalse(runCatching { CloudProfileBatchIdentity(" user-a") }.isSuccess)
        assertFalse(runCatching { CloudProfileBatchIdentity("user-a\n") }.isSuccess)
    }

    @Test
    fun rejectsMalformedActiveIdentityEvenIfItCouldBeNormalized() {
        val batch = CloudProfileBatchIdentity("user-a")
        assertFalse(runCatching { batch.requireSameAccount(" user-a") }.isSuccess)
        assertFalse(runCatching { batch.requireSameAccount("user-a\n") }.isSuccess)
        assertFalse(runCatching { batch.requireSameAccount("") }.isSuccess)
    }

    @Test
    fun rejectsMissingStartingAccount() {
        val result = runCatching { CloudProfileBatchIdentity(" ") }
        assertFalse(result.isSuccess)
    }
}

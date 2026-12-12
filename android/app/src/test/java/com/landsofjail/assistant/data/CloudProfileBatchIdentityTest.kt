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
    fun rejectsMissingStartingAccount() {
        val result = runCatching { CloudProfileBatchIdentity(" ") }
        assertFalse(result.isSuccess)
    }
}

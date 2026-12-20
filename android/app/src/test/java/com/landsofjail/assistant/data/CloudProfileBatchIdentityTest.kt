package com.landsofjail.assistant.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CloudProfileBatchIdentityTest {
    private val userA = "123e4567-e89b-12d3-a456-426614174000"
    private val userB = "123e4567-e89b-12d3-a456-426614174001"

    @Test
    fun acceptsTokenRefreshForTheSameAccount() {
        val batch = CloudProfileBatchIdentity(userA)
        val result = runCatching { batch.requireSameAccount(userA) }
        assertTrue(result.isSuccess)
    }

    @Test
    fun rejectsAccountSwitchBeforeTheNextProfileUpload() {
        val batch = CloudProfileBatchIdentity(userA)
        val result = runCatching { batch.requireSameAccount(userB) }
        assertFalse(result.isSuccess)
    }

    @Test
    fun rejectsStartingAccountThatIsNotACanonicalSupabaseUuid() {
        listOf("", " ", "user-a", " user-a", "user-a\\n",
            "123e4567-e89b-12d3-a456", "123e4567-e89b-12d3-a456-42661417400Z")
            .forEach { invalid ->
                assertFalse("Expected rejection for $invalid", runCatching {
                    CloudProfileBatchIdentity(invalid)
                }.isSuccess)
            }
    }

    @Test
    fun rejectsMalformedActiveIdentityEvenIfItCouldBeNormalized() {
        val batch = CloudProfileBatchIdentity(userA)
        listOf("", " ", " $userA", "$userA\\n", "user-a",
            "123e4567-e89b-12d3-a456").forEach { invalid ->
            assertFalse("Expected rejection for $invalid", runCatching {
                batch.requireSameAccount(invalid)
            }.isSuccess)
        }
    }

    @Test
    fun rejectsMissingStartingAccount() {
        assertFalse(runCatching { CloudProfileBatchIdentity("") }.isSuccess)
    }
}

package com.landsofjail.assistant.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SupabaseSessionIdentityValidationTest {
    private val userA = "123e4567-e89b-12d3-a456-426614174000"
    private val userB = "123e4567-e89b-12d3-a456-426614174001"

    @Test
    fun acceptsOnlyUuidAuthenticatedUserIds() {
        assertTrue(isValidSupabaseUserId(userA))
        assertFalse(isValidSupabaseUserId(""))
        assertFalse(isValidSupabaseUserId(" "))
        assertFalse(isValidSupabaseUserId("profile-main"))
        assertFalse(isValidSupabaseUserId("123e4567-e89b-12d3-a456"))
    }

    @Test
    fun refreshKeepsTheExistingAccountWhenUserObjectIsOmitted() {
        assertTrue(isSupabaseRefreshIdentityCurrent(userA, null))
        assertTrue(isSupabaseRefreshIdentityCurrent(userA, ""))
    }

    @Test
    fun refreshRejectsAResponseForAnotherAccount() {
        assertFalse(isSupabaseRefreshIdentityCurrent(userA, userB))
    }

    @Test
    fun accessTokenExpiryUsesEpochSecondsAndCurrentTime() {
        assertTrue(supabaseExpiryRemainingMillis(2_000L, 1_000_000L) == 1_000_000L)
        assertTrue(supabaseExpiryRemainingMillis(2_000L, 2_000_000L) == 0L)
    }

    @Test
    fun accessTokenExpiryRejectsOverflow() {
        assertTrue(supabaseExpiryRemainingMillis(Long.MAX_VALUE, 0L) == null)
    }

    @Test
    fun refreshRejectsAnInvalidStartingIdentity() {
        assertFalse(isSupabaseRefreshIdentityCurrent("", userA))
        assertFalse(isSupabaseRefreshIdentityCurrent("profile-main", null))
    }
}

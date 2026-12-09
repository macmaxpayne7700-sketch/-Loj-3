package com.landsofjail.assistant.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalProfileOwnershipPolicyTest {
    private val userA = "2f1c0d7e-6b5a-4c3d-8e9f-0123456789ab"
    private val userB = "3a2d1e8f-7c6b-5d4e-9f01-123456789abc"

    @Test
    fun missingMarkerWithExistingDataRemainsUnclaimed() {
        assertEquals(
            LocalProfileOwnership.UnclaimedLegacy,
            LocalProfileOwnershipPolicy.parse(null, hasLocalData = true)
        )
    }

    @Test
    fun missingMarkerOnEmptyCollectionDefaultsToGuest() {
        assertEquals(
            LocalProfileOwnership.Guest,
            LocalProfileOwnershipPolicy.parse(null, hasLocalData = false)
        )
    }

    @Test
    fun explicitGuestMarkerIsRecognized() {
        assertEquals(
            LocalProfileOwnership.Guest,
            LocalProfileOwnershipPolicy.parse(LocalProfileOwnershipPolicy.GUEST_MARKER, true)
        )
    }

    @Test
    fun canonicalAccountMarkerParses() {
        assertEquals(
            LocalProfileOwnership.Account(userA),
            LocalProfileOwnershipPolicy.parse("account:$userA", true)
        )
    }

    @Test
    fun uppercaseUuidIsCanonicalized() {
        assertEquals(
            LocalProfileOwnership.Account(userA),
            LocalProfileOwnershipPolicy.parse("account:${userA.uppercase()}", true)
        )
    }

    @Test
    fun malformedOrUnknownMarkersAreInvalid() {
        assertEquals(LocalProfileOwnership.Invalid, LocalProfileOwnershipPolicy.parse("account:not-a-uuid", true))
        assertEquals(LocalProfileOwnership.Invalid, LocalProfileOwnershipPolicy.parse("unknown", true))
        assertEquals(LocalProfileOwnership.Invalid, LocalProfileOwnershipPolicy.parse("account: $userA", true))
    }

    @Test
    fun accountCanSyncOnlyWithSameAuthenticatedUuid() {
        val owner = LocalProfileOwnership.Account(userA)
        assertTrue(LocalProfileOwnershipPolicy.canSync(owner, userA))
        assertFalse(LocalProfileOwnershipPolicy.canSync(owner, userB))
    }

    @Test
    fun guestLegacyAndInvalidOwnersNeverSync() {
        listOf(
            LocalProfileOwnership.Guest,
            LocalProfileOwnership.UnclaimedLegacy,
            LocalProfileOwnership.Invalid
        ).forEach { owner ->
            assertFalse(LocalProfileOwnershipPolicy.canSync(owner, userA))
        }
    }

    @Test
    fun missingOrMalformedSessionNeverSyncs() {
        val owner = LocalProfileOwnership.Account(userA)
        assertFalse(LocalProfileOwnershipPolicy.canSync(owner, null))
        assertFalse(LocalProfileOwnershipPolicy.canSync(owner, ""))
        assertFalse(LocalProfileOwnershipPolicy.canSync(owner, "not-a-uuid"))
        assertNull(LocalProfileOwnershipPolicy.accountMarker("not-a-uuid"))
    }
}

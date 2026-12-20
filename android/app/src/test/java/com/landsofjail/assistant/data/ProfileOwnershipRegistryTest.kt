package com.landsofjail.assistant.data

import org.junit.Assert.*
import org.junit.Test

class ProfileOwnershipRegistryTest {
    private val accountA = "11111111-1111-4111-8111-111111111111"
    private val accountB = "22222222-2222-4222-8222-222222222222"
    private val profileId = "profile_12345678"

    @Test fun missingMarkerOnExistingProfileIsUnclaimed() {
        assertEquals(PlayerProfileOwnership.UnclaimedLegacy, ProfileOwnershipRegistry().ownerOf(profileId))
    }

    @Test fun missingMarkerOnEmptyCollectionIsGuest() {
        assertEquals(PlayerProfileOwnership.Guest, ProfileOwnershipRegistry().ownerOf(profileId, hasLocalData = false))
    }

    @Test fun newProfileIsRegisteredAsGuestWithoutOverwritingExistingOwner() {
        val registry = ProfileOwnershipRegistry().registerNewGuest(profileId)
        assertEquals(PlayerProfileOwnership.Guest, registry.ownerOf(profileId))
        val unchanged = registry.registerNewGuest(profileId)
        assertEquals(registry, unchanged)
    }

    @Test fun guestAndUnclaimedProfilesNeverSync() {
        val unclaimed = ProfileOwnershipRegistry()
        val guest = unclaimed.registerNewGuest(profileId)
        assertFalse(unclaimed.canSync(profileId, accountA))
        assertFalse(guest.canSync(profileId, accountA))
    }

    @Test fun accountProfileSyncsOnlyToMatchingUuid() {
        val registry = ProfileOwnershipRegistry(mapOf(profileId to "account:$accountA"))
        assertTrue(registry.canSync(profileId, accountA))
        assertTrue(registry.canSync(profileId, accountA.uppercase()))
        assertFalse(registry.canSync(profileId, accountB))
        assertFalse(registry.canSync(profileId, "not-a-uuid"))
    }

    @Test fun adoptionRequiresVerifiedBackupExplicitConfirmationAndStableSnapshot() {
        val registry = ProfileOwnershipRegistry()
        val fingerprint = ProfileOwnershipRegistry.fingerprint("""{"heroes":[1]}""")
        assertEquals(
            AdoptionBlock.BACKUP_NOT_VERIFIED,
            (registry.adoptLegacyProfile(profileId, accountA, fingerprint, fingerprint, false, true) as AdoptionResult.Blocked).reason
        )
        assertEquals(
            AdoptionBlock.CONFIRMATION_REQUIRED,
            (registry.adoptLegacyProfile(profileId, accountA, fingerprint, fingerprint, true, false) as AdoptionResult.Blocked).reason
        )
        assertEquals(
            AdoptionBlock.SNAPSHOT_CHANGED,
            (registry.adoptLegacyProfile(profileId, accountA, "changed", fingerprint, true, true) as AdoptionResult.Blocked).reason
        )
    }

    @Test fun explicitAdoptionAssignsOnlyTheSelectedAccount() {
        val registry = ProfileOwnershipRegistry().registerNewGuest(profileId)
        val fingerprint = ProfileOwnershipRegistry.fingerprint("profile snapshot")
        val result = registry.adoptLegacyProfile(profileId, accountA, fingerprint, fingerprint, true, true)
            as AdoptionResult.Accepted
        assertFalse(result.alreadyOwned)
        assertTrue(result.registry.canSync(profileId, accountA))
        assertFalse(result.registry.canSync(profileId, accountB))
    }

    @Test fun anotherAccountCannotAdoptAlreadyOwnedProfile() {
        val registry = ProfileOwnershipRegistry(mapOf(profileId to "account:$accountA"))
        val fingerprint = ProfileOwnershipRegistry.fingerprint("profile snapshot")
        val result = registry.adoptLegacyProfile(profileId, accountB, fingerprint, fingerprint, true, true)
        assertEquals(AdoptionBlock.OWNED_BY_ANOTHER_ACCOUNT, (result as AdoptionResult.Blocked).reason)
    }

    @Test fun firstSignupCanClaimOnlyExplicitGuestWhenCloudIsEmptyAndSnapshotMatches() {
        val guest = ProfileOwnershipRegistry().registerNewGuest(profileId)
        val fingerprint = ProfileOwnershipRegistry.fingerprint("signup snapshot")
        val result = guest.claimGuestForNewAccount(
            profileId, accountA, accountA,
            cloudAccountProof = CloudAccountEmptyProof.verified(accountA),
            explicitlyConfirmed = true,
            currentSnapshotFingerprint = fingerprint,
            approvedSnapshotFingerprint = fingerprint
        ) as AdoptionResult.Accepted
        assertFalse(result.alreadyOwned)
        assertTrue(result.registry.canSync(profileId, accountA))
        assertFalse(result.registry.canSync(profileId, accountB))
    }

    @Test fun firstSignupClaimFailsClosedForLegacyOrNonEmptyCloudOrChangedSnapshot() {
        val fingerprint = ProfileOwnershipRegistry.fingerprint("signup snapshot")
        val legacy = ProfileOwnershipRegistry().claimGuestForNewAccount(
            profileId, accountA, accountA, CloudAccountEmptyProof.verified(accountA), true, fingerprint, fingerprint
        ) as AdoptionResult.Blocked
        assertEquals(AdoptionBlock.LEGACY_ADOPTION_REQUIRED, legacy.reason)

        val guest = ProfileOwnershipRegistry().registerNewGuest(profileId)
        val existingCloud = guest.claimGuestForNewAccount(
            profileId, accountA, accountA, null, true, fingerprint, fingerprint
        ) as AdoptionResult.Blocked
        assertEquals(AdoptionBlock.CLOUD_EMPTY_PROOF_REQUIRED, existingCloud.reason)

        val wrongProof = guest.claimGuestForNewAccount(
            profileId, accountA, accountB, CloudAccountEmptyProof.verified(accountB), true, fingerprint, fingerprint
        ) as AdoptionResult.Blocked
        assertEquals(AdoptionBlock.SESSION_MISMATCH, wrongProof.reason)

        val changed = guest.claimGuestForNewAccount(
            profileId, accountA, accountA, CloudAccountEmptyProof.verified(accountA), true, "changed", fingerprint
        ) as AdoptionResult.Blocked
        assertEquals(AdoptionBlock.SNAPSHOT_CHANGED, changed.reason)
    }

    @Test fun firstSignupClaimRequiresExplicitConfirmationAndMatchingSession() {
        val guest = ProfileOwnershipRegistry().registerNewGuest(profileId)
        val fingerprint = ProfileOwnershipRegistry.fingerprint("signup snapshot")
        val noConfirmation = guest.claimGuestForNewAccount(
            profileId, accountA, accountA, CloudAccountEmptyProof.verified(accountA), false, fingerprint, fingerprint
        ) as AdoptionResult.Blocked
        assertEquals(AdoptionBlock.EXPLICIT_SIGNUP_REQUIRED, noConfirmation.reason)

        val wrongSession = guest.claimGuestForNewAccount(
            profileId, accountA, accountB, CloudAccountEmptyProof.verified(accountA), true, fingerprint, fingerprint
        ) as AdoptionResult.Blocked
        assertEquals(AdoptionBlock.SESSION_MISMATCH, wrongSession.reason)
    }

    @Test fun restoredCloudProfileRequiresMatchingAuthenticatedAccount() {
        val registry = ProfileOwnershipRegistry()
        val mismatch = registry.assignRestoredCloudProfile(profileId, accountA, accountB)
        assertEquals(AdoptionBlock.SESSION_MISMATCH, (mismatch as AdoptionResult.Blocked).reason)
        val accepted = registry.assignRestoredCloudProfile(profileId, accountA, accountA) as AdoptionResult.Accepted
        assertTrue(accepted.registry.canSync(profileId, accountA))
    }

    @Test fun malformedRegistryFailsClosed() {
        val registry = ProfileOwnershipRegistry(corrupt = true)
        assertEquals(PlayerProfileOwnership.Invalid, registry.ownerOf(profileId))
        assertFalse(registry.canSync(profileId, accountA))
        val result = registry.registerNewGuest(profileId)
        assertTrue(result.corrupt)
    }

    @Test fun malformedMarkersAndIdsFailClosed() {
        val invalid = ProfileOwnershipRegistry(mapOf(profileId to "account:not-a-uuid"))
        assertEquals(PlayerProfileOwnership.Invalid, invalid.ownerOf(profileId))
        assertFalse(invalid.canSync(profileId, accountA))
        assertEquals(PlayerProfileOwnership.Invalid, ProfileOwnershipRegistry().ownerOf("../unsafe"))
    }

    @Test fun fingerprintIsDeterministicAndContentSensitive() {
        val first = ProfileOwnershipRegistry.fingerprint("snapshot-a")
        assertEquals(first, ProfileOwnershipRegistry.fingerprint("snapshot-a"))
        assertNotEquals(first, ProfileOwnershipRegistry.fingerprint("snapshot-b"))
        assertEquals(64, first.length)
    }
}

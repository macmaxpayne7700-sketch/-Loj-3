package com.landsofjail.assistant.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class WorkspaceStorageNamespaceTest {
    private val accountA = LocalProfileOwnership.Account("11111111-1111-4111-8111-111111111111")
    private val accountB = LocalProfileOwnership.Account("22222222-2222-4222-8222-222222222222")

    @Test
    fun playerStoresAreSeparatedBetweenAccountsAndGuest() {
        val key = "heroes"
        assertNotEquals(
            WorkspaceStorageNamespace.playerKey(accountA, key),
            WorkspaceStorageNamespace.playerKey(accountB, key)
        )
        assertNotEquals(
            WorkspaceStorageNamespace.playerKey(accountA, key),
            WorkspaceStorageNamespace.playerKey(LocalProfileOwnership.Guest, key)
        )
    }

    @Test
    fun ownerPreferenceFilesAreStableAndDistinct() {
        assertEquals(
            WorkspaceStorageNamespace.preferencesFileName(accountA),
            WorkspaceStorageNamespace.preferencesFileName(accountA.copy(userId = accountA.userId.uppercase()))
        )
        assertNotEquals(
            WorkspaceStorageNamespace.preferencesFileName(accountA),
            WorkspaceStorageNamespace.preferencesFileName(accountB)
        )
    }

    @Test
    fun auxiliaryStoresAreSeparatedByOwnerProfileAndStoreType() {
        val routineA = WorkspaceStorageNamespace.profilePreferencesFileName(
            accountA, "profile-1", WorkspaceStorageNamespace.ProfileStore.OFFLINE_ROUTINE
        )
        val routineB = WorkspaceStorageNamespace.profilePreferencesFileName(
            accountB, "profile-1", WorkspaceStorageNamespace.ProfileStore.OFFLINE_ROUTINE
        )
        val developmentA = WorkspaceStorageNamespace.profilePreferencesFileName(
            accountA, "profile-1", WorkspaceStorageNamespace.ProfileStore.DEVELOPMENT_TRACKER
        )
        assertNotEquals(routineA, routineB)
        assertNotEquals(routineA, developmentA)
    }

    @Test
    fun profileIdsAreEncodedWithoutPathOrSeparatorCollisions() {
        val first = WorkspaceStorageNamespace.profilePreferencesFileName(
            accountA, "profile/a", WorkspaceStorageNamespace.ProfileStore.OFFLINE_ROUTINE
        )
        val second = WorkspaceStorageNamespace.profilePreferencesFileName(
            accountA, "profile:a", WorkspaceStorageNamespace.ProfileStore.OFFLINE_ROUTINE
        )
        assertNotEquals(first, second)
        assertEquals(
            first,
            WorkspaceStorageNamespace.profilePreferencesFileName(
                accountA, "profile/a", WorkspaceStorageNamespace.ProfileStore.OFFLINE_ROUTINE
            )
        )
    }

    @Test
    fun unclaimedOrInvalidOwnersCannotGetNamespace() {
        assertThrows(IllegalArgumentException::class.java) {
            WorkspaceStorageNamespace.preferencesFileName(LocalProfileOwnership.UnclaimedLegacy)
        }
        assertThrows(IllegalArgumentException::class.java) {
            WorkspaceStorageNamespace.preferencesFileName(LocalProfileOwnership.Invalid)
        }
    }

    @Test
    fun malformedAccountUuidCannotGetNamespace() {
        assertThrows(IllegalArgumentException::class.java) {
            WorkspaceStorageNamespace.preferencesFileName(LocalProfileOwnership.Account("bad-id"))
        }
    }

    @Test
    fun unknownPlayerKeysAreRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            WorkspaceStorageNamespace.playerKey(accountA, "gift_codes_cache")
        }
    }

    @Test
    fun invalidProfileIdsAreRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            WorkspaceStorageNamespace.profilePreferencesFileName(
                accountA, "  ", WorkspaceStorageNamespace.ProfileStore.OFFLINE_ROUTINE
            )
        }
    }
}

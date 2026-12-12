package com.landsofjail.assistant.data

import android.content.Context
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ProfileOwnershipStoreTest {
    private val profileId = "profile_12345678"
    private val accountId = "11111111-1111-4111-8111-111111111111"

    private fun freshPreferences() =
        RuntimeEnvironment.getApplication()
            .getSharedPreferences("ownership-store-test", Context.MODE_PRIVATE)
            .also { it.edit().clear().commit() }

    @Test
    fun newGuestMarkerSurvivesStoreRecreation() {
        val preferences = freshPreferences()
        assertTrue(ProfileOwnershipStore(preferences).registerNewGuest(profileId))

        val restored = ProfileOwnershipStore(preferences).read()
        assertEquals(PlayerProfileOwnership.Guest, restored.ownerOf(profileId))
        assertFalse(restored.canSync(profileId, accountId))
    }

    @Test
    fun absentRegistryLeavesExistingProfileUnclaimed() {
        val store = ProfileOwnershipStore(freshPreferences())
        assertEquals(PlayerProfileOwnership.UnclaimedLegacy, store.read().ownerOf(profileId))
        assertFalse(store.canSync(profileId, accountId))
    }

    @Test
    fun wrongPreferenceTypeFailsClosed() {
        val preferences = freshPreferences()
        preferences.edit().putBoolean(ProfileOwnershipStore.KEY, true).commit()

        val store = ProfileOwnershipStore(preferences)
        assertTrue(store.read().corrupt)
        assertFalse(store.registerNewGuest(profileId))
        assertFalse(store.canSync(profileId, accountId))
    }

    @Test
    fun persistedAccountMarkerAllowsOnlyMatchingAccount() {
        val preferences = freshPreferences()
        val registry = ProfileOwnershipRegistry(mapOf(profileId to "account:$accountId"))
        assertTrue(ProfileOwnershipStore(preferences).persist(registry))

        val store = ProfileOwnershipStore(preferences)
        assertTrue(store.canSync(profileId, accountId))
        assertFalse(store.canSync(profileId, "22222222-2222-4222-8222-222222222222"))
    }
    @Test
    fun cloudRestoreOwnershipIsPersistedForTheAuthenticatedOwner() {
        val preferences = freshPreferences()
        val store = ProfileOwnershipStore(preferences)
        val accepted = store.read().assignRestoredCloudProfile(profileId, accountId, accountId)
            as AdoptionResult.Accepted

        val editor = preferences.edit().putString("player_profiles_v1", "[]")
        store.writeTo(editor, accepted.registry)
        assertTrue(editor.commit())

        val reopened = ProfileOwnershipStore(preferences)
        assertTrue(reopened.canSync(profileId, accountId))
    }

    @Test
    fun cloudRestoreCannotAssignProfileWhenSessionOwnerDiffers() {
        val preferences = freshPreferences()
        val store = ProfileOwnershipStore(preferences)
        val result = store.read().assignRestoredCloudProfile(
            profileId,
            accountId,
            "22222222-2222-4222-8222-222222222222"
        )

        assertTrue(result is AdoptionResult.Blocked)
        assertFalse(store.canSync(profileId, accountId))
    }

    @Test
    fun cloudRestoreCannotReassignProfileOwnedByAnotherAccount() {
        val preferences = freshPreferences()
        val store = ProfileOwnershipStore(preferences)
        assertTrue(store.persist(ProfileOwnershipRegistry(mapOf(profileId to "account:$accountId"))))

        val otherAccount = "22222222-2222-4222-8222-222222222222"
        val result = store.read().assignRestoredCloudProfile(profileId, otherAccount, otherAccount)
        assertEquals(AdoptionBlock.OWNED_BY_ANOTHER_ACCOUNT, (result as AdoptionResult.Blocked).reason)
        assertTrue(store.canSync(profileId, accountId))
        assertFalse(store.canSync(profileId, otherAccount))
    }

}

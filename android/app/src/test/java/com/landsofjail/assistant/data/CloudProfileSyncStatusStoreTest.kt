package com.landsofjail.assistant.data

import android.content.Context
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CloudProfileSyncStatusStoreTest {
    private val profileId = "profile_12345678"
    private val accountA = "11111111-1111-4111-8111-111111111111"
    private val accountB = "22222222-2222-4222-8222-222222222222"

    private fun preferences() = RuntimeEnvironment.getApplication()
        .getSharedPreferences("cloud-sync-status-test", Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }

    @Test
    fun statusSurvivesStoreRecreationAndIsBoundToAccount() {
        val prefs = preferences()
        val first = CloudProfileSyncStatusStore(prefs) { 1234L }
        assertTrue(first.write(profileId, accountA, CloudProfileSyncStatusStore.State.QUEUED))
        val reopened = CloudProfileSyncStatusStore(prefs) { 9999L }

        assertEquals(CloudProfileSyncStatusStore.State.QUEUED, reopened.read(profileId, accountA)?.state)
        assertEquals(1234L, reopened.read(profileId, accountA)?.updatedAtMs)
        assertNull(reopened.read(profileId, accountB))
    }

    @Test
    fun syncedStateRequiresExplicitSuccessfulWrite() {
        val store = CloudProfileSyncStatusStore(preferences()) { 50L }
        assertNull(store.read(profileId, accountA))
        assertTrue(store.write(profileId, accountA, CloudProfileSyncStatusStore.State.SYNCING))
        assertEquals(CloudProfileSyncStatusStore.State.SYNCING, store.read(profileId, accountA)?.state)
        assertTrue(store.write(profileId, accountA, CloudProfileSyncStatusStore.State.SYNCED))
        assertEquals(CloudProfileSyncStatusStore.State.SYNCED, store.read(profileId, accountA)?.state)
    }

    @Test
    fun conflictAndErrorRemainDistinctFromSuccess() {
        val store = CloudProfileSyncStatusStore(preferences())
        assertTrue(store.write(profileId, accountA, CloudProfileSyncStatusStore.State.CONFLICT, "CAS conflict"))
        assertEquals(CloudProfileSyncStatusStore.State.CONFLICT, store.read(profileId, accountA)?.state)
        assertTrue(store.write(profileId, accountA, CloudProfileSyncStatusStore.State.ERROR, "network unavailable"))
        assertEquals(CloudProfileSyncStatusStore.State.ERROR, store.read(profileId, accountA)?.state)
    }

    @Test
    fun malformedOrForeignAccountStatusFailsClosed() {
        val prefs = preferences()
        prefs.edit().putString("profile:$profileId", "not-json").commit()
        val store = CloudProfileSyncStatusStore(prefs)
        assertNull(store.read(profileId, accountA))
        try {
            store.write(profileId, "not-a-uuid", CloudProfileSyncStatusStore.State.SYNCED)
            fail("Invalid account identifier must be rejected")
        } catch (_: IllegalArgumentException) {
            // Expected: invalid account identifiers are rejected before persistence.
        }
    }

    @Test
    fun mismatchedStoredProfileIdentityFailsClosed() {
        val prefs = preferences()
        val forged = """{"profileId":"profile_87654321","accountId":"$accountA","state":"SYNCED","updatedAtMs":12,"message":""}"""
        prefs.edit().putString("profile:$profileId", forged).commit()

        assertNull(CloudProfileSyncStatusStore(prefs).read(profileId, accountA))
    }

    @Test
    fun clearRemovesOnlySelectedProfileStatus() {
        val prefs = preferences()
        val store = CloudProfileSyncStatusStore(prefs)
        val secondProfile = "profile_87654321"
        assertTrue(store.write(profileId, accountA, CloudProfileSyncStatusStore.State.ERROR))
        assertTrue(store.write(secondProfile, accountA, CloudProfileSyncStatusStore.State.QUEUED))
        assertTrue(store.clear(profileId))
        assertNull(store.read(profileId, accountA))
        assertEquals(CloudProfileSyncStatusStore.State.QUEUED, store.read(secondProfile, accountA)?.state)
    }
}

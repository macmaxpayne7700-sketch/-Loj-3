package com.landsofjail.assistant.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CloudProfileBatchRestoreRecoveryCoordinatorTest {
    private val accountId = "11111111-1111-4111-8111-111111111111"
    private val otherProfileId = "profile_other123"
    private val targetId = "profile_target123"
    private val operationId = "batch_restore_456"
    private val cloudProfile = """{"id":"$targetId","name":"Cloud target","analyses":[]}"""

    private fun context(): Context = RuntimeEnvironment.getApplication().also { context ->
        File(context.noBackupFilesDir, "cloud_profile_batch_restore_recovery_v1").deleteRecursively()
    }

    private fun coordinator(context: Context, profilePrefs: android.content.SharedPreferences,
                            statusPrefs: android.content.SharedPreferences) =
        CloudProfileBatchRestoreRecoveryCoordinator(context, profilePrefs, statusPrefs) { 5000L }

    private fun preparedStore(
        context: Context,
        previousScopedSyncStatusRaw: String? = null,
        previousOwnershipMarker: String? = null
    ): CloudProfileBatchRestoreRecoveryStore {
        val store = CloudProfileBatchRestoreRecoveryStore(context)
        val entry = CloudProfileBatchRestoreRecoveryStore.Entry(
            profileId = targetId,
            previousProfileJson = null,
            previousProgressionJson = null,
            previousOwnershipMarker = previousOwnershipMarker,
            previousProgressionMigrationFlag = null,
            previousScopedSyncStatusRaw = previousScopedSyncStatusRaw,
            previousLegacySyncStatusRaw = null,
            cloudProfileJson = cloudProfile,
            cloudProgressionJson = null,
            cloudOwnerUserId = accountId,
            cloudRevision = "revision-1"
        )
        val snapshot = store.prepare(operationId, accountId, listOf(entry))!!
        return store.also {
            // The marker models the same durable editor commit as the imported rows.
            val prefs = context.getSharedPreferences("batch-profile-prefs", Context.MODE_PRIVATE)
            prefs.edit()
                .putString("cloud_profile_batch_restore_operation_$operationId",
                    store.operationMarkerValue(snapshot))
                .commit()
        }
    }

    @Test
    fun localDecisionRemovesOnlyBatchTargetsAndRestoresStatusAndOwnership() {
        val context = context()
        val profilePrefs = context.getSharedPreferences("batch-profile-prefs", Context.MODE_PRIVATE)
        val statusPrefs = context.getSharedPreferences(CloudProfileSyncStatusStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        val previousStatus = """{"profileId":"$targetId","accountId":"$accountId","state":"ERROR","updatedAtMs":123,"message":"previous"}"""
        preparedStore(
            context,
            previousScopedSyncStatusRaw = previousStatus,
            previousOwnershipMarker = ProfileOwnershipRegistry.GUEST_MARKER
        )
        profilePrefs.edit().putString("player_profiles_v1", JSONArray()
            .put(JSONObject(cloudProfile))
            .put(JSONObject("""{"id":"$otherProfileId","name":"Keep me","analyses":[]}"""))
            .toString()).commit()
        ProfileOwnershipStore(profilePrefs).persist(
            ProfileOwnershipRegistry(mapOf(
                targetId to "account:$accountId",
                otherProfileId to "account:$accountId"
            ))
        )
        statusPrefs.edit().putString("profile:$targetId:account:$accountId", previousStatus).commit()

        assertTrue(coordinator(context, profilePrefs, statusPrefs).restoreLocalCopy(operationId, accountId))
        val profiles = JSONArray(profilePrefs.getString("player_profiles_v1", "[]"))
        assertEquals(1, profiles.length())
        assertEquals(otherProfileId, profiles.getJSONObject(0).getString("id"))
        val restoredOwnership = ProfileOwnershipStore(profilePrefs).read()
        assertEquals(setOf(otherProfileId, targetId), restoredOwnership.markers.keys)
        assertEquals(ProfileOwnershipRegistry.GUEST_MARKER, restoredOwnership.markers[targetId])
        assertEquals(previousStatus, statusPrefs.getString("profile:$targetId:account:$accountId", null))
        assertFalse(profilePrefs.contains("cloud_profile_batch_restore_operation_$operationId"))
        assertFalse(CloudProfileBatchRestoreRecoveryStore(context).hasAnyUnresolved())
    }

    @Test
    fun cloudDecisionVerifiesImportedProfileAndWritesScopedSyncedStatus() {
        val context = context()
        val profilePrefs = context.getSharedPreferences("batch-profile-prefs", Context.MODE_PRIVATE)
        val statusPrefs = context.getSharedPreferences(CloudProfileSyncStatusStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        preparedStore(context)
        profilePrefs.edit().putString("player_profiles_v1", JSONArray().put(JSONObject(cloudProfile)).toString()).commit()
        ProfileOwnershipStore(profilePrefs).persist(
            ProfileOwnershipRegistry(mapOf(targetId to "account:$accountId"))
        )

        assertTrue(coordinator(context, profilePrefs, statusPrefs).keepCloudCopy(operationId, accountId))
        val status = CloudProfileSyncStatusStore(statusPrefs)
            .readScopedWithoutMigration(targetId, accountId)
        assertEquals(CloudProfileSyncStatusStore.State.SYNCED, status?.state)
        assertEquals("revision-1", status?.remoteRevision)
        assertFalse(profilePrefs.contains("cloud_profile_batch_restore_operation_$operationId"))
        assertFalse(CloudProfileBatchRestoreRecoveryStore(context).hasAnyUnresolved())
    }

    @Test
    fun retriesLocalDecisionAfterRollbackCommitBeforeStatusRestore() {
        val context = context()
        val profilePrefs = context.getSharedPreferences("batch-profile-prefs", Context.MODE_PRIVATE)
        val statusPrefs = context.getSharedPreferences(CloudProfileSyncStatusStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        val previousStatus = """{"profileId":"$targetId","accountId":"$accountId","state":"ERROR","updatedAtMs":321,"message":"before batch"}"""
        val store = preparedStore(context, previousScopedSyncStatusRaw = previousStatus)
        assertNotNull(store.markCommitted(operationId, accountId))

        // Simulate process death after the atomic profile/ownership rollback commit:
        // the batch target and marker are already gone, while the journal is COMMITTED
        // and the independent sync-status preferences have not yet been restored.
        profilePrefs.edit().putString("player_profiles_v1", JSONArray()
            .put(JSONObject("""{"id":"$otherProfileId","name":"Keep me","analyses":[]}"""))
            .toString())
            .remove("cloud_profile_batch_restore_operation_$operationId")
            .commit()
        ProfileOwnershipStore(profilePrefs).persist(
            ProfileOwnershipRegistry(mapOf(otherProfileId to "account:$accountId"))
        )

        assertTrue(coordinator(context, profilePrefs, statusPrefs).restoreLocalCopy(operationId, accountId))
        assertEquals(previousStatus, statusPrefs.getString("profile:$targetId:account:$accountId", null))
        assertEquals(setOf(otherProfileId), ProfileOwnershipStore(profilePrefs).read().markers.keys)
        assertFalse(CloudProfileBatchRestoreRecoveryStore(context).hasAnyUnresolved())
    }

    @Test
    fun preparedJournalWithoutDurableMarkerIsDiscardedAndWrongAccountCannotResolve() {
        val context = context()
        val profilePrefs = context.getSharedPreferences("batch-profile-prefs", Context.MODE_PRIVATE)
        val statusPrefs = context.getSharedPreferences(CloudProfileSyncStatusStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        preparedStore(context)
        profilePrefs.edit().remove("cloud_profile_batch_restore_operation_$operationId").commit()

        val recovery = coordinator(context, profilePrefs, statusPrefs)
        assertFalse(recovery.restoreLocalCopy(operationId, "22222222-2222-4222-8222-222222222222"))
        assertTrue(recovery.restoreLocalCopy(operationId, accountId))
        assertFalse(CloudProfileBatchRestoreRecoveryStore(context).hasAnyUnresolved())
        assertEquals("[]", profilePrefs.getString("player_profiles_v1", "[]"))
    }

    @Test
    fun cloudDecisionRetriesAfterMarkerRemovalBeforeJournalFinalization() {
        val context = context()
        val profilePrefs = context.getSharedPreferences("batch-profile-prefs", Context.MODE_PRIVATE)
        val statusPrefs = context.getSharedPreferences(CloudProfileSyncStatusStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        val store = preparedStore(context)
        val activeId = "profile_active123"
        val otherProfile = JSONObject("""{"id":"$otherProfileId","name":"Keep me","analyses":[]}""")
        profilePrefs.edit()
            .putString("active_profile_id", activeId)
            .putString("player_profiles_v1", JSONArray()
                .put(JSONObject(cloudProfile))
                .put(otherProfile)
                .toString())
            .commit()
        ProfileOwnershipStore(profilePrefs).persist(
            ProfileOwnershipRegistry(mapOf(
                targetId to "account:$accountId",
                otherProfileId to "account:$accountId"
            ))
        )
        assertNotNull(store.markCommitted(operationId, accountId))

        // Simulate process death after the durable operation marker was removed,
        // but before the journal could be marked RESOLUTION_APPLIED.
        profilePrefs.edit()
            .remove("cloud_profile_batch_restore_operation_$operationId")
            .commit()

        assertTrue(coordinator(context, profilePrefs, statusPrefs).keepCloudCopy(operationId, accountId))
        assertEquals(activeId, profilePrefs.getString("active_profile_id", null))
        val profiles = JSONArray(profilePrefs.getString("player_profiles_v1", "[]"))
        assertEquals(2, profiles.length())
        assertEquals(targetId, profiles.getJSONObject(0).getString("id"))
        assertEquals(otherProfileId, profiles.getJSONObject(1).getString("id"))
        val status = CloudProfileSyncStatusStore(statusPrefs)
            .readScopedWithoutMigration(targetId, accountId)
        assertNotNull(status)
        assertEquals(CloudProfileSyncStatusStore.State.SYNCED, status?.state)
        assertEquals("revision-1", status?.remoteRevision)
        assertFalse(CloudProfileBatchRestoreRecoveryStore(context).hasAnyUnresolved())
    }
}

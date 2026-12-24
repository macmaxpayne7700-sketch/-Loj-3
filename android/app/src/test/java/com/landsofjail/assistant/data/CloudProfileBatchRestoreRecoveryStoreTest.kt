package com.landsofjail.assistant.data

import android.content.Context
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CloudProfileBatchRestoreRecoveryStoreTest {
    private val accountId = "11111111-1111-4111-8111-111111111111"
    private val otherAccountId = "22222222-2222-4222-8222-222222222222"
    private val operationId = "batch_restore_123"
    private val profileA = "profile_12345678"
    private val profileB = "profile_87654321"

    private fun context(): Context = RuntimeEnvironment.getApplication().also {
        File(it.noBackupFilesDir, "cloud_profile_batch_restore_recovery_v1").deleteRecursively()
    }

    private fun entry(
        id: String,
        owner: String = accountId
    ) = CloudProfileBatchRestoreRecoveryStore.Entry(
        profileId = id,
        previousProfileJson = null,
        previousProgressionJson = null,
        previousOwnershipMarker = null,
        previousProgressionMigrationFlag = null,
        previousScopedSyncStatusRaw = null,
        previousLegacySyncStatusRaw = null,
        cloudProfileJson = """{"id":"$id","name":"Cloud $id","analyses":[]}""",
        cloudProgressionJson = null,
        cloudOwnerUserId = owner,
        cloudRevision = "revision-$id"
    )

    @Test
    fun preparePersistsAndVerifiesAllEntriesAcrossStoreInstances() {
        val context = context()
        val store = CloudProfileBatchRestoreRecoveryStore(context) { 1234L }
        val entries = listOf(entry(profileA), entry(profileB))
        val prepared = store.prepare(operationId, accountId, entries)

        assertNotNull(prepared)
        assertEquals(CloudProfileBatchRestoreRecoveryStore.State.PREPARED, prepared?.state)
        assertEquals(entries, CloudProfileBatchRestoreRecoveryStore(context).read(operationId, accountId)?.entries)
        assertTrue(store.hasAnyUnresolved())
    }

    @Test
    fun rejectsWrongCloudOwnerDuplicateTargetsAndInvalidProfilePayload() {
        val store = CloudProfileBatchRestoreRecoveryStore(context())
        try {
            store.prepare(operationId, accountId, listOf(entry(profileA, otherAccountId)))
            fail("A batch row owned by another account must be rejected")
        } catch (_: IllegalArgumentException) {
            // Expected.
        }
        try {
            store.prepare(operationId, accountId, listOf(entry(profileA), entry(profileA)))
            fail("Duplicate profile targets must be rejected")
        } catch (_: IllegalArgumentException) {
            // Expected.
        }
        try {
            store.prepare(operationId, accountId, listOf(entry(profileA).copy(
                cloudProfileJson = """{"id":"$profileB"}"""
            )))
            fail("A mismatched cloud payload must be rejected")
        } catch (_: IllegalArgumentException) {
            // Expected.
        }
        assertFalse(store.hasAnyUnresolved())
    }

    @Test
    fun exactBatchMarkerReconcilesPreparedJournalAfterCommitInterruption() {
        val store = CloudProfileBatchRestoreRecoveryStore(context())
        val prepared = store.prepare(operationId, accountId, listOf(entry(profileA), entry(profileB)))!!
        val marker = store.operationMarkerValue(prepared)

        assertEquals(CloudProfileBatchRestoreRecoveryStore.State.PREPARED,
            store.read(operationId, accountId)?.state)
        assertNull(store.reconcileCommitted(operationId, accountId, marker + " "))
        assertNull(store.reconcileCommitted(operationId, otherAccountId, marker))
        val committed = store.reconcileCommitted(operationId, accountId, marker)

        assertEquals(CloudProfileBatchRestoreRecoveryStore.State.COMMITTED, committed?.state)
        assertTrue(store.hasAnyUnresolved())
    }

    @Test
    fun preparedJournalCanBeAbandonedOnlyWhenCommitMarkerIsAbsent() {
        val store = CloudProfileBatchRestoreRecoveryStore(context())
        store.prepare(operationId, accountId, listOf(entry(profileA)))!!

        assertFalse(store.discardPreparedIfMarkerAbsent(operationId, accountId, "{}"))
        assertTrue(store.hasAnyUnresolved())
        assertTrue(store.discardPreparedIfMarkerAbsent(operationId, accountId, null))
        assertFalse(store.hasAnyUnresolved())
        assertNull(store.read(operationId, accountId))
    }

    @Test
    fun committedJournalCannotBeAbandonedEvenWhenMarkerIsAbsent() {
        val store = CloudProfileBatchRestoreRecoveryStore(context())
        store.prepare(operationId, accountId, listOf(entry(profileA)))!!
        store.markCommitted(operationId, accountId)!!

        assertFalse(store.discardPreparedIfMarkerAbsent(operationId, accountId, null))
        assertTrue(store.hasAnyUnresolved())
    }

    @Test
    fun committedJournalCannotBeDeletedUntilResolutionIsDurablyApplied() {
        val store = CloudProfileBatchRestoreRecoveryStore(context())
        store.prepare(operationId, accountId, listOf(entry(profileA)))!!
        assertNotNull(store.markCommitted(operationId, accountId))
        assertFalse(store.resolve(operationId, accountId))
        assertTrue(store.hasAnyUnresolved())

        assertNotNull(store.markResolutionApplied(operationId, accountId))
        assertTrue(store.resolve(operationId, accountId))
        assertFalse(store.hasAnyUnresolved())
        assertNull(store.read(operationId, accountId))
    }

    @Test
    fun resolutionAppliedJournalFinishesCleanupAfterProcessRestart() {
        val context = context()
        val store = CloudProfileBatchRestoreRecoveryStore(context)
        store.prepare(operationId, accountId, listOf(entry(profileA)))!!
        store.markCommitted(operationId, accountId)!!
        store.markResolutionApplied(operationId, accountId)!!

        val reopened = CloudProfileBatchRestoreRecoveryStore(context)
        assertTrue(reopened.readAll().isEmpty())
        assertFalse(reopened.hasAnyUnresolved())
        assertNull(reopened.read(operationId, accountId))
    }

    @Test
    fun corruptJournalFailsClosedAndIsNotSilentlyDeleted() {
        val context = context()
        val store = CloudProfileBatchRestoreRecoveryStore(context)
        store.prepare(operationId, accountId, listOf(entry(profileA)))!!
        val journal = File(
            File(context.noBackupFilesDir, "cloud_profile_batch_restore_recovery_v1"),
            "$accountId-$operationId.batch.json"
        )
        journal.writeText("""{"body":"tampered","sha256":"0000000000000000000000000000000000000000000000000000000000000000"}""")

        assertTrue(CloudProfileBatchRestoreRecoveryStore(context).hasAnyUnresolved())
        assertTrue(journal.exists())
    }
}

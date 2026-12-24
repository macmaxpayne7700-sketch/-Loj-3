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
    fun sameLocalProfileKeepsIndependentStatusForTwoAccounts() {
        val prefs = preferences()
        val store = CloudProfileSyncStatusStore(prefs) { 50L }

        assertTrue(store.write(profileId, accountA, CloudProfileSyncStatusStore.State.SYNCED, "A"))
        assertTrue(store.write(profileId, accountB, CloudProfileSyncStatusStore.State.ERROR, "B"))

        assertEquals("A", store.read(profileId, accountA)?.message)
        assertEquals(CloudProfileSyncStatusStore.State.SYNCED, store.read(profileId, accountA)?.state)
        assertEquals("B", store.read(profileId, accountB)?.message)
        assertEquals(CloudProfileSyncStatusStore.State.ERROR, store.read(profileId, accountB)?.state)
    }

    @Test
    fun wrongSharedPreferenceTypesFailClosedWithoutCrashingOrOverwriting() {
        val prefs = preferences()
        val scopedKey = "profile:$profileId:account:$accountA"
        val legacyKey = "profile:$profileId"
        prefs.edit().putInt(scopedKey, 17).commit()

        val store = CloudProfileSyncStatusStore(prefs) { 500L }
        assertNull("A non-string scoped status must not crash or be surfaced", store.read(profileId, accountA))
        assertEquals("The malformed scoped value must remain untouched", 17, prefs.all[scopedKey])
        assertFalse("Recovery must ignore a non-string status", store.requeueStaleSyncing(profileId, accountA, 1000L))
        assertEquals("Recovery must preserve the malformed value", 17, prefs.all[scopedKey])

        prefs.edit().remove(scopedKey).putBoolean(legacyKey, true).commit()
        assertNull("A non-string legacy status must not crash or migrate", store.read(profileId, accountA))
        assertEquals("The malformed legacy value must remain untouched", true, prefs.all[legacyKey])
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
    fun lastAcknowledgedRemoteRevisionSurvivesQueuedAndSyncingTransitions() {
        val prefs = preferences()
        val store = CloudProfileSyncStatusStore(prefs) { 50L }
        assertTrue(store.write(
            profileId, accountA, CloudProfileSyncStatusStore.State.SYNCED,
            remoteRevision = "2026-12-17T01:02:03.123Z"
        ))
        assertTrue(store.write(profileId, accountA, CloudProfileSyncStatusStore.State.QUEUED))
        assertTrue(store.write(profileId, accountA, CloudProfileSyncStatusStore.State.SYNCING))
        val reopened = CloudProfileSyncStatusStore(prefs)
        assertEquals("2026-12-17T01:02:03.123Z", reopened.read(profileId, accountA)?.remoteRevision)
        assertTrue(reopened.write(
            profileId, accountA, CloudProfileSyncStatusStore.State.SYNCED,
            remoteRevision = "2026-12-17T01:05:03.456Z"
        ))
        assertEquals("2026-12-17T01:05:03.456Z", reopened.read(profileId, accountA)?.remoteRevision)
    }

    @Test
    fun malformedRemoteRevisionFailsClosedAndRemainsAvailableForDiagnosis() {
        val prefs = preferences()
        val key = "profile:$profileId:account:$accountA"
        val invalid = """{"profileId":"$profileId","accountId":"$accountA","state":"SYNCED","updatedAtMs":12,"message":"","remoteRevision":123}"""
        prefs.edit().putString(key, invalid).commit()
        assertNull(CloudProfileSyncStatusStore(prefs).read(profileId, accountA))
        assertEquals(invalid, prefs.getString(key, null))
    }

    @Test
    fun conflictKeepsLastAcknowledgedRevisionForSafeManualRecovery() {
        val store = CloudProfileSyncStatusStore(preferences()) { 100L }
        assertTrue(store.write(
            profileId, accountA, CloudProfileSyncStatusStore.State.SYNCED,
            remoteRevision = "remote-rev-17"
        ))

        assertTrue(store.write(
            profileId, accountA, CloudProfileSyncStatusStore.State.CONFLICT,
            message = "Conflit de révision"
        ))

        val conflict = store.read(profileId, accountA)
        assertEquals(CloudProfileSyncStatusStore.State.CONFLICT, conflict?.state)
        assertEquals("remote-rev-17", conflict?.remoteRevision)
        assertEquals("Conflit de révision", conflict?.message)
    }

    @Test
    fun newerQueuedEditCannotBeAcknowledgedByOlderInFlightUpload() {
        val store = CloudProfileSyncStatusStore(preferences()) { 100L }
        assertTrue(store.write(profileId, accountA, CloudProfileSyncStatusStore.State.QUEUED))
        assertTrue(store.write(profileId, accountA, CloudProfileSyncStatusStore.State.SYNCING))
        val oldClaim = store.read(profileId, accountA)!!.updatedAtMs

        // A second local edit arrives while the first network request is still in flight.
        assertTrue(store.write(profileId, accountA, CloudProfileSyncStatusStore.State.QUEUED))
        assertFalse(store.writeSyncedIfClaimUnchanged(
            profileId, accountA, oldClaim, "remote-rev-from-old-upload"
        ))

        val pending = store.read(profileId, accountA)
        assertEquals(CloudProfileSyncStatusStore.State.QUEUED, pending?.state)
        assertNull("An older upload must not acknowledge a newer local snapshot", pending?.remoteRevision)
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
    fun legacyProfileOnlyStatusMigratesOnlyForItsOwningAccount() {
        val prefs = preferences()
        val legacy = """{"profileId":"$profileId","accountId":"$accountA","state":"QUEUED","updatedAtMs":77,"message":"legacy"}"""
        prefs.edit().putString("profile:$profileId", legacy).commit()
        val store = CloudProfileSyncStatusStore(prefs)

        assertNull(store.read(profileId, accountB))
        assertEquals("legacy", store.read(profileId, accountA)?.message)
        assertNull(prefs.getString("profile:$profileId", null))
        assertEquals(CloudProfileSyncStatusStore.State.QUEUED, store.read(profileId, accountA)?.state)
    }

    @Test
    fun staleSyncingStatusIsRequeuedOnlyAfterThresholdAndOnlyForItsAccount() {
        val prefs = preferences()
        val store = CloudProfileSyncStatusStore(prefs) { 50_000L }
        assertTrue(store.write(profileId, accountA, CloudProfileSyncStatusStore.State.SYNCING))
        assertFalse(store.requeueStaleSyncing(profileId, accountB, 10_000L))
        assertFalse(store.requeueStaleSyncing(profileId, accountA, 49_999L))
        assertTrue(store.requeueStaleSyncing(profileId, accountA, 50_000L))
        val recovered = store.read(profileId, accountA)
        assertEquals(CloudProfileSyncStatusStore.State.QUEUED, recovered?.state)
        assertEquals(50_001L, recovered?.updatedAtMs)
        assertTrue(recovered?.message.orEmpty().contains("interrompue"))
        assertFalse(store.requeueStaleSyncing(profileId, accountA, 50_000L))
    }

    @Test
    fun staleQueuedStatusIsReenqueuedOnceAndOnlyForItsAccount() {
        val prefs = preferences()
        val originalStore = CloudProfileSyncStatusStore(prefs) { 40_000L }
        assertTrue(originalStore.write(profileId, accountA, CloudProfileSyncStatusStore.State.QUEUED))
        val recoveryStore = CloudProfileSyncStatusStore(prefs) { 60_000L }
        assertFalse(recoveryStore.requeueStaleQueued(profileId, accountB, 10_000L))
        assertFalse(recoveryStore.requeueStaleQueued(profileId, accountA, 39_999L))
        assertTrue(recoveryStore.requeueStaleQueued(profileId, accountA, 50_000L))
        val recovered = recoveryStore.read(profileId, accountA)
        assertEquals(CloudProfileSyncStatusStore.State.QUEUED, recovered?.state)
        assertEquals(60_000L, recovered?.updatedAtMs)
        assertTrue(recovered?.message.orEmpty().contains("planifiée"))
        assertFalse(recoveryStore.requeueStaleQueued(profileId, accountA, 50_000L))
    }

    @Test
    fun clearRemovesOnlySelectedAccountAndProfileStatus() {
        val prefs = preferences()
        val store = CloudProfileSyncStatusStore(prefs)
        val secondProfile = "profile_87654321"
        assertTrue(store.write(profileId, accountA, CloudProfileSyncStatusStore.State.ERROR))
        assertTrue(store.write(profileId, accountB, CloudProfileSyncStatusStore.State.QUEUED))
        assertTrue(store.write(secondProfile, accountA, CloudProfileSyncStatusStore.State.SYNCED))
        assertTrue(store.clear(profileId, accountA))

        assertNull(store.read(profileId, accountA))
        assertEquals(CloudProfileSyncStatusStore.State.QUEUED, store.read(profileId, accountB)?.state)
        assertEquals(CloudProfileSyncStatusStore.State.SYNCED, store.read(secondProfile, accountA)?.state)
    }


    @Test
    fun malformedStatusMessageTypesFailClosedAndRemainAvailableForDiagnosis() {
        val prefs = preferences()
        val key = "profile:$profileId:account:$accountA"
        val store = CloudProfileSyncStatusStore(prefs)
        val invalid = listOf(
            """{"profileId":"$profileId","accountId":"$accountA","state":"SYNCED","updatedAtMs":12,"message":123}""",
            """{"profileId":"$profileId","accountId":"$accountA","state":"SYNCED","updatedAtMs":12,"message":[]}""",
            """{"profileId":"$profileId","accountId":"$accountA","state":"SYNCED","updatedAtMs":12,"message":{}}""",
            """{"profileId":"$profileId","accountId":"$accountA","state":"SYNCED","updatedAtMs":12,"message":null}"""
        )

        invalid.forEach { raw ->
            prefs.edit().putString(key, raw).commit()
            assertNull("Non-string status message must not be surfaced", store.read(profileId, accountA))
            assertEquals("Malformed status must remain available for diagnosis", raw, prefs.getString(key, null))
        }
    }

    @Test
    fun statusTimestampRejectsStringsFractionsAndOverflow() {
        val prefs = preferences()
        val key = "profile:$profileId:account:$accountA"
        val store = CloudProfileSyncStatusStore(prefs)
        val invalid = listOf(
            """{"profileId":"$profileId","accountId":"$accountA","state":"SYNCED","updatedAtMs":"12","message":""}""",
            """{"profileId":"$profileId","accountId":"$accountA","state":"SYNCED","updatedAtMs":12.5,"message":""}""",
            """{"profileId":"$profileId","accountId":"$accountA","state":"SYNCED","updatedAtMs":9223372036854775808,"message":""}"""
        )

        invalid.forEach { raw ->
            prefs.edit().putString(key, raw).commit()
            assertNull("Malformed timestamp must not be surfaced as a valid status", store.read(profileId, accountA))
            assertEquals("Invalid status remains available for diagnosis", raw, prefs.getString(key, null))
        }
    }



    @Test
    fun statusMessageAcceptsMaximumLengthAndRejectsOneCharacterBeyondIt() {
        val prefs = preferences()
        val store = CloudProfileSyncStatusStore(prefs) { 123L }
        val maximum = "x".repeat(240)

        assertTrue(store.write(profileId, accountA, CloudProfileSyncStatusStore.State.ERROR, maximum))
        assertEquals(maximum, store.read(profileId, accountA)?.message)

        try {
            store.write(profileId, accountB, CloudProfileSyncStatusStore.State.ERROR, "x".repeat(241))
            fail("A status message beyond the persisted limit must be rejected")
        } catch (_: IllegalArgumentException) {
            // Expected: reject before writing an oversized status.
        }
        assertNull(store.read(profileId, accountB))
    }

    @Test
    fun negativeStatusTimestampFailsClosedAndRemainsAvailableForDiagnosis() {
        val prefs = preferences()
        val key = "profile:$profileId:account:$accountA"
        val raw = """{"profileId":"$profileId","accountId":"$accountA","state":"SYNCED","updatedAtMs":-1,"message":""}"""
        prefs.edit().putString(key, raw).commit()

        assertNull(CloudProfileSyncStatusStore(prefs).read(profileId, accountA))
        assertEquals(raw, prefs.getString(key, null))
    }

    @Test
    fun invalidProfileIdentifiersAreRejectedBeforeStatusPersistence() {
        val prefs = preferences()
        val store = CloudProfileSyncStatusStore(prefs)
        listOf("", "short", "profile with spaces", "profile/12345678", "x".repeat(81))
            .forEach { invalidProfileId ->
                assertFalse(
                    "Expected invalid profile ID to be rejected: $invalidProfileId",
                    runCatching {
                        store.write(invalidProfileId, accountA, CloudProfileSyncStatusStore.State.QUEUED)
                    }.isSuccess
                )
            }
        assertTrue(prefs.all.keys.none { it.startsWith("profile:") })
    }


    @Test
    fun nonStringStatusIdentityAndStateFieldsFailClosedAndRemainAvailable() {
        val prefs = preferences()
        val key = "profile:$profileId:account:$accountA"
        val store = CloudProfileSyncStatusStore(prefs)
        val invalid = listOf(
            """{"profileId":123,"accountId":"$accountA","state":"SYNCED","updatedAtMs":12,"message":""}""",
            """{"profileId":[],"accountId":"$accountA","state":"SYNCED","updatedAtMs":12,"message":""}""",
            """{"profileId":"$profileId","accountId":{},"state":"SYNCED","updatedAtMs":12,"message":""}""",
            """{"profileId":"$profileId","accountId":false,"state":"SYNCED","updatedAtMs":12,"message":""}""",
            """{"profileId":"$profileId","accountId":"$accountA","state":1,"updatedAtMs":12,"message":""}""",
            """{"profileId":"$profileId","accountId":"$accountA","state":{},"updatedAtMs":12,"message":""}"""
        )

        invalid.forEach { raw ->
            prefs.edit().putString(key, raw).commit()
            assertNull("Non-string identity/state fields must not be surfaced", store.read(profileId, accountA))
            assertEquals("Rejected status must remain available for diagnosis", raw, prefs.getString(key, null))
        }
    }


    @Test
    fun duplicateStatusJsonPropertiesAreRejectedAndPreservedAtEveryObjectDepth() {
        val prefs = preferences()
        val key = "profile:$profileId:account:$accountA"
        val store = CloudProfileSyncStatusStore(prefs)
        val invalid = listOf(
            """{"profileId":"$profileId","accountId":"$accountA","state":"ERROR","state":"SYNCED","updatedAtMs":12,"message":"duplicate"}""",
            """{"profileId":"$profileId","accountId":"$accountA","state":"SYNCED","updatedAtMs":12,"message":"","metadata":{"source":"local","source":"cloud"}}""",
            """{"profileId":"$profileId","accountId":"$accountA","state":"SYNCED","updatedAtMs":12,"message":"","metadata":{"state":"ERROR","st\u0061te":"SYNCED"}}"""
        )

        invalid.forEach { raw ->
            assertTrue(prefs.edit().putString(key, raw).commit())
            assertNull("Duplicate JSON properties must never be surfaced as a valid status", store.read(profileId, accountA))
            assertEquals("Rejected status must remain available for diagnosis", raw, prefs.getString(key, null))
        }
    }


    @Test
    fun trailingGarbageInStatusJsonIsRejectedAndPreserved() {
        val prefs = preferences()
        val key = "profile:$profileId:account:$accountA"
        val valid = """{"profileId":"$profileId","accountId":"$accountA","state":"SYNCED","updatedAtMs":12,"message":""}"""
        val malformed = "$valid trailing"
        assertTrue(prefs.edit().putString(key, malformed).commit())

        assertNull("Trailing data must not be accepted as a valid status",
            CloudProfileSyncStatusStore(prefs).read(profileId, accountA))
        assertEquals("Rejected status must remain available for diagnosis", malformed, prefs.getString(key, null))
    }

    @Test
    fun futureSyncingTimestampIsNotRequeuedWhenDeviceClockMovesBackwards() {
        val prefs = preferences()
        val store = CloudProfileSyncStatusStore(prefs) { 40_000L }
        assertTrue(store.write(profileId, accountA, CloudProfileSyncStatusStore.State.SYNCING))
        // Simulate a status written by a device whose clock is ahead of this device.
        val key = "profile:$profileId:account:$accountA"
        val future = """{"profileId":"$profileId","accountId":"$accountA","state":"SYNCING","updatedAtMs":90000,"message":""}"""
        assertTrue(prefs.edit().putString(key, future).commit())

        assertFalse(store.requeueStaleSyncing(profileId, accountA, 40_000L))
        assertEquals(CloudProfileSyncStatusStore.State.SYNCING, store.read(profileId, accountA)?.state)
        assertEquals(90_000L, store.read(profileId, accountA)?.updatedAtMs)
    }

    @Test
    fun statusWritesRemainStrictlyMonotonicWhenClockDoesNotAdvance() {
        val prefs = preferences()
        val store = CloudProfileSyncStatusStore(prefs) { 500L }

        assertTrue(store.write(profileId, accountA, CloudProfileSyncStatusStore.State.QUEUED))
        val queuedAt = store.read(profileId, accountA)!!.updatedAtMs
        assertTrue(store.write(profileId, accountA, CloudProfileSyncStatusStore.State.QUEUED))
        val newerQueuedAt = store.read(profileId, accountA)!!.updatedAtMs
        assertTrue(store.write(profileId, accountA, CloudProfileSyncStatusStore.State.SYNCING))
        val claimedAt = store.read(profileId, accountA)!!.updatedAtMs

        assertTrue(newerQueuedAt > queuedAt)
        assertTrue(claimedAt > newerQueuedAt)
    }

    @Test
    fun queuedSnapshotClaimRejectsNewerEditAndPreservesItsQueuedMarker() {
        val prefs = preferences()
        var now = 100L
        val store = CloudProfileSyncStatusStore(prefs) { now }
        assertTrue(store.write(profileId, accountA, CloudProfileSyncStatusStore.State.QUEUED))
        val observed = store.read(profileId, accountA)!!.updatedAtMs

        now = 200L
        assertTrue(store.write(profileId, accountA, CloudProfileSyncStatusStore.State.QUEUED))
        val newer = store.read(profileId, accountA)!!

        assertNull(store.claimQueuedIfUnchanged(profileId, accountA, observed))
        assertEquals(CloudProfileSyncStatusStore.State.QUEUED, store.read(profileId, accountA)?.state)
        assertEquals(newer.updatedAtMs, store.read(profileId, accountA)?.updatedAtMs)
    }

    @Test
    fun queuedSnapshotClaimAtomicallyTransitionsOnlyTheObservedStatusToSyncing() {
        val prefs = preferences()
        var now = 100L
        val store = CloudProfileSyncStatusStore(prefs) { now }
        assertTrue(store.write(profileId, accountA, CloudProfileSyncStatusStore.State.QUEUED))
        val observed = store.read(profileId, accountA)!!.updatedAtMs

        now = 200L
        val claim = store.claimQueuedIfUnchanged(profileId, accountA, observed)

        assertNotNull(claim)
        assertEquals(CloudProfileSyncStatusStore.State.SYNCING, store.read(profileId, accountA)?.state)
        assertEquals(claim, store.read(profileId, accountA)?.updatedAtMs)
    }

    @Test
    fun firstSyncClaimFailsIfAQueuedEditAppearsAfterSnapshotWasPrepared() {
        val prefs = preferences()
        var now = 100L
        val store = CloudProfileSyncStatusStore(prefs) { now }
        assertNull(store.read(profileId, accountA))

        now = 200L
        assertTrue(store.write(profileId, accountA, CloudProfileSyncStatusStore.State.QUEUED))
        val queued = store.read(profileId, accountA)!!

        assertNull(store.claimQueuedIfUnchanged(profileId, accountA, null))
        assertEquals(CloudProfileSyncStatusStore.State.QUEUED, store.read(profileId, accountA)?.state)
        assertEquals(queued.updatedAtMs, store.read(profileId, accountA)?.updatedAtMs)
    }


    @Test
    fun staleSyncRecoveryKeepsTimestampMonotonicWhenDeviceClockMovesBackwards() {
        val prefs = preferences()
        var now = 500L
        val store = CloudProfileSyncStatusStore(prefs) { now }

        assertTrue(store.write(profileId, accountA, CloudProfileSyncStatusStore.State.SYNCING))
        val originalSyncingAt = store.read(profileId, accountA)!!.updatedAtMs
        now = 1L

        assertTrue(store.requeueStaleSyncing(profileId, accountA, originalSyncingAt))
        val recovered = store.read(profileId, accountA)!!

        assertEquals(CloudProfileSyncStatusStore.State.QUEUED, recovered.state)
        assertTrue("Recovery must not move the claim timestamp backwards", recovered.updatedAtMs > originalSyncingAt)
    }

    @Test
    fun staleQueuedRecoveryKeepsTimestampMonotonicWhenDeviceClockMovesBackwards() {
        val prefs = preferences()
        var now = 500L
        val store = CloudProfileSyncStatusStore(prefs) { now }

        assertTrue(store.write(profileId, accountA, CloudProfileSyncStatusStore.State.QUEUED))
        val originalQueuedAt = store.read(profileId, accountA)!!.updatedAtMs
        now = 1L

        assertTrue(store.requeueStaleQueued(profileId, accountA, originalQueuedAt))
        val recovered = store.read(profileId, accountA)!!

        assertEquals(CloudProfileSyncStatusStore.State.QUEUED, recovered.state)
        assertTrue("Recovery must create a newer durable outbox marker", recovered.updatedAtMs > originalQueuedAt)
    }

    @Test
    fun exactStatusWriteDoesNotReadOrMigrateLegacyAndUsesExpectedRevision() {
        val prefs = preferences()
        val legacyKey = "profile:$profileId"
        val scopedKey = "profile:$profileId:account:$accountA"
        val legacyRaw = """{"profileId":"$profileId","accountId":"$accountA","state":"QUEUED","updatedAtMs":10}"""
        prefs.edit().putString(legacyKey, legacyRaw).commit()

        val store = CloudProfileSyncStatusStore(prefs) { 9999L }
        val expected = CloudProfileSyncStatusStore.Status(
            profileId, accountA, CloudProfileSyncStatusStore.State.SYNCED,
            123456L, "", "cloud-revision-exact"
        )
        assertTrue(store.writeExact(expected))
        val raw = prefs.getString(scopedKey, null)
        assertNotNull(raw)
        assertEquals(CloudProfileSyncStatusStore.State.SYNCED, store.read(profileId, accountA)?.state)
        assertEquals(123456L, store.read(profileId, accountA)?.updatedAtMs)
        assertEquals("cloud-revision-exact", store.read(profileId, accountA)?.remoteRevision)
        assertFalse(prefs.contains(legacyKey))
    }

    @Test
    fun restoreCapturedRawRestoresBothKeysAndTheirAbsenceExactly() {
        val prefs = preferences()
        val store = CloudProfileSyncStatusStore(prefs) { 1L }
        val scopedKey = "profile:$profileId:account:$accountA"
        val legacyKey = "profile:$profileId"
        val oldScoped = """{"legacy":"scoped-exact"}"""
        val oldLegacy = """{"legacy":"legacy-exact"}"""

        assertTrue(store.writeExact(CloudProfileSyncStatusStore.Status(
            profileId, accountA, CloudProfileSyncStatusStore.State.SYNCED, 1L
        )))
        assertTrue(store.restoreCapturedRaw(profileId, accountA, oldScoped, oldLegacy))
        assertEquals(oldScoped, prefs.getString(scopedKey, null))
        assertEquals(oldLegacy, prefs.getString(legacyKey, null))

        assertTrue(store.restoreCapturedRaw(profileId, accountA, null, null))
        assertFalse(prefs.contains(scopedKey))
        assertFalse(prefs.contains(legacyKey))
    }

    @Test
    fun restoreCapturedRawReplacesUnexpectedStoredTypeWithExactCapturedString() {
        val prefs = preferences()
        val store = CloudProfileSyncStatusStore(prefs) { 1L }
        val scopedKey = "profile:$profileId:account:$accountA"
        prefs.edit().putInt(scopedKey, 42).commit()
        val captured = """{"raw":"captured-before-transaction"}"""
        assertTrue(store.restoreCapturedRaw(profileId, accountA, captured, null))
        assertEquals(captured, prefs.getString(scopedKey, null))
    }

}

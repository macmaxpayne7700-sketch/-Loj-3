package com.landsofjail.assistant.data

import org.junit.Assert.assertSame
import org.junit.Assert.fail
import org.junit.Test

class CloudProfileAutoSyncWorkerPolicyTest {
    @Test
    fun virtualMachineErrorsAreRethrownInsteadOfConvertedToWorkerFailure() {
        val failure = OutOfMemoryError("simulated VM exhaustion")

        try {
            rethrowFatalCloudSyncFailure(failure)
            fail("A VirtualMachineError must escape the worker failure policy.")
        } catch (actual: OutOfMemoryError) {
            assertSame(failure, actual)
        }
    }

    @Test
    fun threadDeathIsRethrownInsteadOfConvertedToWorkerFailure() {
        val failure = ThreadDeath()

        try {
            rethrowFatalCloudSyncFailure(failure)
            fail("ThreadDeath must escape the worker failure policy.")
        } catch (actual: ThreadDeath) {
            assertSame(failure, actual)
        }
    }

    @Test
    fun linkageErrorsAreRethrownInsteadOfConvertedToWorkerFailure() {
        val failure = LinkageError("simulated linkage failure")

        try {
            rethrowFatalCloudSyncFailure(failure)
            fail("A LinkageError must escape the worker failure policy.")
        } catch (actual: LinkageError) {
            assertSame(failure, actual)
        }
    }

    @Test
    fun ordinaryApplicationFailuresAreLeftForRetryClassification() {
        rethrowFatalCloudSyncFailure(IllegalStateException("ordinary failure"))
    }

    @Test
    fun wrappedCompareAndSwapConflictIsTerminalEvenWhenWrappedInIoException() {
        val failure = java.io.IOException(
            "remote request failed",
            IllegalStateException("Conflit de sauvegarde : révision modifiée sur un autre appareil")
        )
        assertSame(false, isRetryableCloudSyncFailure(failure))
        assertSame(true, isCloudSyncConflict(failure))
    }

    @Test
    fun wrappedTransientHttpFailureIsRetryable() {
        val failure = IllegalStateException(
            "repository failure",
            java.io.IOException("HTTP 503: service unavailable")
        )
        assertSame(true, isRetryableCloudSyncFailure(failure))
        assertSame(false, isCloudSyncConflict(failure))
    }

    @Test
    fun ordinaryLocalIoFailureIsNotRetriedAsNetworkFailure() {
        assertSame(false, isRetryableCloudSyncFailure(java.io.IOException("local snapshot is corrupt")))
    }

    @Test
    fun wrappedSocketTimeoutIsRetryable() {
        val failure = IllegalStateException(
            "repository failure",
            java.net.SocketTimeoutException("read timed out")
        )
        assertSame(true, isRetryableCloudSyncFailure(failure))
    }    @Test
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


}

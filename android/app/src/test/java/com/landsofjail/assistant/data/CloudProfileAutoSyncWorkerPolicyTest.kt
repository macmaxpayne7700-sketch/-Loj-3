package com.landsofjail.assistant.data

import org.junit.Assert.assertSame
import org.junit.Assert.fail
import org.junit.Test

class CloudProfileAutoSyncWorkerPolicyTest {
    @Test
    fun cloudSyncRequiresTheSameAccountAndAValidAccessToken() {
        val account = "11111111-1111-4111-8111-111111111111"
        assertSame(
            CloudSyncSessionStatus.VALID,
            cloudSyncSessionStatus(account, account, accessTokenValid = true)
        )
        assertSame(
            CloudSyncSessionStatus.EXPIRED,
            cloudSyncSessionStatus(account, account, accessTokenValid = false)
        )
        assertSame(
            CloudSyncSessionStatus.ACCOUNT_CHANGED,
            cloudSyncSessionStatus(account, "22222222-2222-4222-8222-222222222222", accessTokenValid = true)
        )
        assertSame(
            CloudSyncSessionStatus.ACCOUNT_CHANGED,
            cloudSyncSessionStatus(account, null, accessTokenValid = false)
        )
    }

    @Test
    fun onlyUninitializedOrQueuedProfilesAreSelectedForUpload() {
        assertSame(true, shouldSyncCloudProfile(null))
        fun status(state: CloudProfileSyncStatusStore.State) = CloudProfileSyncStatusStore.Status(
            profileId = "profile_12345678",
            accountId = "11111111-1111-4111-8111-111111111111",
            state = state,
            updatedAtMs = 1L
        )
        assertSame(true, shouldSyncCloudProfile(status(CloudProfileSyncStatusStore.State.QUEUED)))
        assertSame(false, shouldSyncCloudProfile(status(CloudProfileSyncStatusStore.State.SYNCED)))
        assertSame(false, shouldSyncCloudProfile(status(CloudProfileSyncStatusStore.State.SYNCING)))
        assertSame(false, shouldSyncCloudProfile(status(CloudProfileSyncStatusStore.State.CONFLICT)))
        assertSame(false, shouldSyncCloudProfile(status(CloudProfileSyncStatusStore.State.ERROR)))
    }

    @Test
    fun workerRejectsPreparedPayloadWhenLocalProfileChangedBeforeNetworkLock() {
        val account = "11111111-1111-4111-8111-111111111111"
        val profile = "profile_12345678"
        val claim = CloudProfileSyncStatusStore.Status(
            profileId = profile,
            accountId = account,
            state = CloudProfileSyncStatusStore.State.SYNCING,
            updatedAtMs = 42L
        )

        assertSame(
            true,
            isClaimedCloudUploadCurrent("old-payload", "old-payload", claim, 42L)
        )
        assertSame(
            false,
            isClaimedCloudUploadCurrent("old-payload", "new-local-payload", claim, 42L)
        )
        assertSame(
            false,
            isClaimedCloudUploadCurrent("old-payload", "old-payload", claim.copy(
                state = CloudProfileSyncStatusStore.State.QUEUED,
                updatedAtMs = 43L
            ), 42L)
        )
        assertSame(
            false,
            isClaimedCloudUploadCurrent("old-payload", null, claim, 42L)
        )
    }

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
    }

    @Test
    fun cloudRevisionMustMatchLastAcknowledgedValueBeforeOverwrite() {
        requireMatchingCloudRevision(null, null)
        requireMatchingCloudRevision("rev-1", "rev-1")
        listOf(
            runCatching { requireMatchingCloudRevision(null, "rev-1") }.exceptionOrNull(),
            runCatching { requireMatchingCloudRevision("rev-1", null) }.exceptionOrNull(),
            runCatching { requireMatchingCloudRevision("rev-1", "rev-2") }.exceptionOrNull()
        ).forEach { conflict ->
            assertSame(true, conflict != null && isCloudSyncConflict(conflict))
            assertSame(false, conflict?.let(::isRetryableCloudSyncFailure) ?: true)
        }
    }
}

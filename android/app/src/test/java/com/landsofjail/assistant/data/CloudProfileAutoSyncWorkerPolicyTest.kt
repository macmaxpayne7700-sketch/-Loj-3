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

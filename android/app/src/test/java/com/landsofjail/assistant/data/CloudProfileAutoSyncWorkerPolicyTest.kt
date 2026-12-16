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
}

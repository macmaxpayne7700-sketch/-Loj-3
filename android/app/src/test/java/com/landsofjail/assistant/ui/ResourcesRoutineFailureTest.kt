package com.landsofjail.assistant.ui

import org.junit.Assert.assertSame
import org.junit.Assert.fail
import org.junit.Test

class ResourcesRoutineFailureTest {
    @Test
    fun fatalRuntimeFailuresAreRethrownInsteadOfConvertedToRoutineFallback() {
        val failures = listOf(
            OutOfMemoryError("test"),
            ThreadDeath(),
            LinkageError("test")
        )

        failures.forEach { expected ->
            try {
                rethrowFatalRoutineFailure(expected)
                fail("Expected fatal failure to be rethrown: ${expected::class.java.simpleName}")
            } catch (actual: Throwable) {
                assertSame(expected, actual)
            }
        }
    }

    @Test
    fun ordinaryRoutineFailureCanStillUseRecoveryHandling() {
        rethrowFatalRoutineFailure(IllegalStateException("recoverable routine storage error"))
    }
}

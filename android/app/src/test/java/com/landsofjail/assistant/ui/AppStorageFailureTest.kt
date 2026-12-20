package com.landsofjail.assistant.ui

import org.junit.Assert.assertSame
import org.junit.Test

class AppStorageFailureTest {
    @Test
    fun startupStorageRecoveryRethrowsFatalRuntimeFailures() {
        val failures = listOf(
            OutOfMemoryError("profile load allocation failed"),
            ThreadDeath(),
            LinkageError("storage linkage failed")
        )
        failures.forEach { expected ->
            try {
                rethrowFatalAppStorageFailure(expected)
                throw AssertionError("Fatal startup failure was swallowed: $expected")
            } catch (actual: Throwable) {
                assertSame(expected, actual)
            }
        }
    }

    @Test
    fun startupStorageRecoveryCanHandleOrdinaryCorruption() {
        rethrowFatalAppStorageFailure(IllegalStateException("corrupt local JSON"))
    }

    @Test
    fun coroutineStorageRecoveryRethrowsCancellationAndFatalFailures() {
        val failures = listOf(
            kotlinx.coroutines.CancellationException("autosave cancelled"),
            OutOfMemoryError("profile save allocation failed"),
            ThreadDeath(),
            LinkageError("storage linkage failed")
        )
        failures.forEach { expected ->
            try {
                rethrowCancellationOrFatalAppStorageFailure(expected)
                throw AssertionError("Cancellation/fatal failure was swallowed: $expected")
            } catch (actual: Throwable) {
                assertSame(expected, actual)
            }
        }
        rethrowCancellationOrFatalAppStorageFailure(IllegalStateException("ordinary storage failure"))
    }

}

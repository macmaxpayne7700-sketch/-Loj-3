package com.landsofjail.assistant.ocr

import org.junit.Assert.assertSame
import org.junit.Test

class RussianTesseractOcrFailureTest {
    @Test
    fun fatalVmAndNativeLinkageFailuresAreRethrown() {
        val failures = listOf(
            OutOfMemoryError("test"),
            ThreadDeath(),
            LinkageError("test")
        )

        failures.forEach { expected ->
            try {
                rethrowFatalTesseractFailure(expected)
                throw AssertionError("Expected fatal failure to be rethrown")
            } catch (actual: Throwable) {
                assertSame(expected, actual)
            }
        }
    }

    @Test
    fun ordinaryNativeEngineFailureCanUseOfflineFallback() {
        rethrowFatalTesseractFailure(IllegalStateException("optional model unavailable"))
    }
}

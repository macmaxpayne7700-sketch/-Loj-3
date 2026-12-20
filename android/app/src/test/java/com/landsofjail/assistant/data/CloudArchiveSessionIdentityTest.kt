package com.landsofjail.assistant.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class CloudArchiveSessionIdentityTest {
    @Test
    fun acceptsTheSameAccountAfterDownload() {
        assertTrue(isCloudArchiveSessionCurrent("user-a", "user-a"))
    }

    @Test
    fun rejectsAnAccountSwitchDuringDownload() {
        assertFalse(isCloudArchiveSessionCurrent("user-a", "user-b"))
    }

    @Test
    fun rejectsMissingSessionAfterDownload() {
        assertFalse(isCloudArchiveSessionCurrent("user-a", null))
        assertFalse(isCloudArchiveSessionCurrent("user-a", ""))
    }

    @Test
    fun rejectsMissingStartingIdentity() {
        assertFalse(isCloudArchiveSessionCurrent("", "user-a"))
        assertFalse(isCloudArchiveSessionCurrent(" ", "user-a"))
    }

    @Test
    fun acceptsOnlyFreshRestoreZipInsidePrivateCache() {
        val root = createTempDir(prefix = "cloud-restore-test-")
        try {
            val cache = File(root, "cache").apply { mkdirs() }
            val valid = File.createTempFile("loj-cloud-restore-", ".zip", cache)
            assertTrue(isSafeCloudArchiveDestination(valid, cache))

            val outside = File.createTempFile("loj-cloud-restore-", ".zip", root)
            assertFalse(isSafeCloudArchiveDestination(outside, cache))

            val wrongName = File.createTempFile("other-restore-", ".zip", cache)
            assertFalse(isSafeCloudArchiveDestination(wrongName, cache))

            valid.writeText("already contains data")
            assertFalse(isSafeCloudArchiveDestination(valid, cache))
        } finally {
            root.deleteRecursively()
        }
    }
}

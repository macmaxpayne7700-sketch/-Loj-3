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
}

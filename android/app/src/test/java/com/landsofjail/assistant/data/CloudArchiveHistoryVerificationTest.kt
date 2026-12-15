package com.landsofjail.assistant.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CloudArchiveHistoryVerificationTest {
    private val uploaded = SupabaseAuthRepository.CloudProfileArchiveInfo(
        path = "account/archive-uuid-digest.zip",
        createdAt = "2026-12-15T00:00:00Z",
        sizeBytes = 1024L,
        sha256 = "a".repeat(64)
    )

    @Test
    fun exactPathAndDigestConfirmArchivePresence() {
        assertTrue(isCloudArchiveHistoryVerified(uploaded, listOf(uploaded)))
    }

    @Test
    fun samePathWithDifferentDigestDoesNotConfirmPresence() {
        val differentDigest = uploaded.copy(sha256 = "b".repeat(64))
        assertFalse(isCloudArchiveHistoryVerified(uploaded, listOf(differentDigest)))
    }

    @Test
    fun sameDigestAtDifferentPathDoesNotConfirmPresence() {
        val differentPath = uploaded.copy(path = "account/another-uuid-digest.zip")
        assertFalse(isCloudArchiveHistoryVerified(uploaded, listOf(differentPath)))
    }


    @Test
    fun samePathAndDigestWithDifferentSizeDoesNotConfirmPresence() {
        val differentSize = uploaded.copy(sizeBytes = uploaded.sizeBytes + 1L)
        assertFalse(isCloudArchiveHistoryVerified(uploaded, listOf(differentSize)))
    }

    @Test
    fun emptyHistoryDoesNotConfirmPresence() {
        assertFalse(isCloudArchiveHistoryVerified(uploaded, emptyList()))
    }
}

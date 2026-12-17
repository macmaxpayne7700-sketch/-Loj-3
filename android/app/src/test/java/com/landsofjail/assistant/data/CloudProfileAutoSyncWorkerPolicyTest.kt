package com.landsofjail.assistant.data

import org.junit.Assert.assertSame
import org.junit.Test

class CloudProfileAutoSyncWorkerPolicyTest {
    @Test
    fun cloudRevisionMustMatchLastAcknowledgedValueBeforeOverwrite() {
        requireMatchingCloudRevision(null, null)
        requireMatchingCloudRevision("rev-1", "rev-1")
        assertSame(true, runCatching { requireMatchingCloudRevision(null, "rev-1") }.isFailure)
        assertSame(true, runCatching { requireMatchingCloudRevision("rev-1", null) }.isFailure)
        assertSame(true, runCatching { requireMatchingCloudRevision("rev-1", "rev-2") }.isFailure)
    }
}

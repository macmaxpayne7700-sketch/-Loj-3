package com.landsofjail.assistant.data

import kotlinx.serialization.json.Json
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CloudProfileIdempotencyTest {
    private val expectedState = Json.parseToJsonElement(
        """{"heroes":{"alpha":12,"beta":7},"resources":{"food":"1.2B"}}"""
    )

    @Test
    fun structurallyIdenticalRemotePayloadIsRecognizedAfterLostPatchResponse() {
        val remoteState = Json.parseToJsonElement(
            """{ "resources" : { "food" : "1.2B" }, "heroes" : { "beta" : 7, "alpha" : 12 } }"""
        )

        assertTrue(
            isCloudProfilePayloadAlreadyApplied(
                remoteProfileName = "Main",
                remoteState = remoteState,
                expectedProfileName = "Main",
                expectedState = expectedState
            )
        )
    }

    @Test
    fun identicalPayloadAlsoRecognizesCreateWhoseResponseWasLost() {
        assertTrue(
            isCloudProfilePayloadAlreadyApplied(
                remoteProfileName = "Main",
                remoteState = expectedState,
                expectedProfileName = "Main",
                expectedState = expectedState
            )
        )
    }

    @Test
    fun differentRemoteContentRemainsAConflictCandidate() {
        val changedState = Json.parseToJsonElement(
            """{"heroes":{"alpha":13,"beta":7},"resources":{"food":"1.2B"}}"""
        )

        assertFalse(
            isCloudProfilePayloadAlreadyApplied(
                remoteProfileName = "Main",
                remoteState = changedState,
                expectedProfileName = "Main",
                expectedState = expectedState
            )
        )
        assertFalse(
            isCloudProfilePayloadAlreadyApplied(
                remoteProfileName = "Renamed",
                remoteState = expectedState,
                expectedProfileName = "Main",
                expectedState = expectedState
            )
        )
    }

    @Test
    fun nullOrMissingRemoteStateIsNeverAcknowledged() {
        assertFalse(
            isCloudProfilePayloadAlreadyApplied(
                remoteProfileName = "Main",
                remoteState = null,
                expectedProfileName = "Main",
                expectedState = expectedState
            )
        )
    }
}

package com.landsofjail.assistant.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AllianceRequestedRankNormalizationTest {
    @Test
    fun preservesEveryExplicitSupportedRank() {
        listOf("R1", "R2", "R3", "R4", "R5").forEach { rank ->
            assertEquals(rank, normalizeRequestedAllianceRank(rank))
        }
    }

    @Test
    fun normalizesWhitespaceAndCaseWithoutChangingRank() {
        assertEquals("R4", normalizeRequestedAllianceRank(" r4 "))
    }

    @Test
    fun missingOrMalformedRankRemainsUnknown() {
        listOf(null, "", " ", "R0", "R6", "leader", "R1;R5").forEach { value ->
            assertNull("Unexpected fallback for $value", normalizeRequestedAllianceRank(value))
        }
    }
}

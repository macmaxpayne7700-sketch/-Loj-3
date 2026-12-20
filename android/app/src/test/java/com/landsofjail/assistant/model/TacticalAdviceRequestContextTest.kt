package com.landsofjail.assistant.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TacticalAdviceRequestContextTest {
    @Test
    fun trialCageAcceptsOnlyLeaderOrJoinerAndPositiveCapacity() {
        val leader = normalizeTacticalAdviceRequestContext(
            AdviceMode.TRIAL_CAGE, "leader", 125_000L, "Space Gorilla"
        )
        assertEquals("leader", leader.eventPosition)
        assertEquals(125_000L, leader.marchCapacity)
        assertNull(leader.gorillaName)

        val invalid = normalizeTacticalAdviceRequestContext(
            AdviceMode.TRIAL_CAGE, "turret", 0L, "Space Gorilla"
        )
        assertEquals("joiner", invalid.eventPosition)
        assertNull(invalid.marchCapacity)
        assertNull(invalid.gorillaName)
    }

    @Test
    fun turmoilAcceptsOnlyItsThreeAssignments() {
        val reinforcement = normalizeTacticalAdviceRequestContext(
            AdviceMode.TURMOIL_SURGE, "reinforcement", 80_000L, "Wise Gorilla"
        )
        assertEquals("reinforcement", reinforcement.eventPosition)
        assertEquals(80_000L, reinforcement.marchCapacity)
        assertNull(reinforcement.gorillaName)

        val invalid = normalizeTacticalAdviceRequestContext(
            AdviceMode.TURMOIL_SURGE, "leader", -1L, null
        )
        assertEquals("reinforcement", invalid.eventPosition)
        assertNull(invalid.marchCapacity)
    }

    @Test
    fun unrelatedModesDoNotReceiveStaleEventInputs() {
        val context = normalizeTacticalAdviceRequestContext(
            AdviceMode.SVS, "turret", 99_999L, "Cyber Gorilla"
        )
        assertEquals("joiner", context.eventPosition)
        assertNull(context.marchCapacity)
        assertNull(context.gorillaName)
    }

    @Test
    fun gorillaNameIsTrimmedAndOnlySentForGorillaLegion() {
        val context = normalizeTacticalAdviceRequestContext(
            AdviceMode.GORILLA_LEGION, "leader", 50_000L, "  Primal Gorilla  "
        )
        assertEquals("Primal Gorilla", context.gorillaName)
        assertNull(context.marchCapacity)
        assertEquals("joiner", context.eventPosition)
    }
}

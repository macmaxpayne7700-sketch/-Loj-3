package com.landsofjail.assistant.ui

import com.landsofjail.assistant.model.AdviceMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AdviceEventPositionVisibilityTest {
    @Test
    fun onlyTrialCageUsesTheGenericLeaderJoinerSelector() {
        assertTrue(showsCagePositionSelector(AdviceMode.TRIAL_CAGE))
        assertFalse(showsCagePositionSelector(AdviceMode.TURMOIL_SURGE))
        listOf(
            AdviceMode.CRYSTAL_CLASH,
            AdviceMode.SANDSEA_CONQUEST,
            AdviceMode.SVS,
            AdviceMode.GORILLA_LEGION,
            AdviceMode.GOLD_HUNTER
        ).forEach { mode -> assertFalse(showsCagePositionSelector(mode)) }
    }

    @Test
    fun cageSelectionFallsBackToVisibleJoinerAfterSwitchingFromAnotherEvent() {
        assertEquals("joiner", displayedTacticalEventPosition(AdviceMode.TRIAL_CAGE, "turret"))
        assertEquals("leader", displayedTacticalEventPosition(AdviceMode.TRIAL_CAGE, "leader"))
        assertEquals("joiner", displayedTacticalEventPosition(AdviceMode.TRIAL_CAGE, "joiner"))
    }

    @Test
    fun turmoilSelectionFallsBackToVisibleReinforcementAfterSwitchingFromCage() {
        assertEquals("reinforcement", displayedTacticalEventPosition(AdviceMode.TURMOIL_SURGE, "leader"))
        assertEquals("reinforcement", displayedTacticalEventPosition(AdviceMode.TURMOIL_SURGE, "joiner"))
        assertEquals("garrison", displayedTacticalEventPosition(AdviceMode.TURMOIL_SURGE, "garrison"))
        assertEquals("reinforcement", displayedTacticalEventPosition(AdviceMode.TURMOIL_SURGE, "reinforcement"))
        assertEquals("turret", displayedTacticalEventPosition(AdviceMode.TURMOIL_SURGE, "turret"))
    }

    @Test
    fun unrelatedModesDoNotDisplayEventPosition() {
        assertNull(displayedTacticalEventPosition(AdviceMode.SVS, "leader"))
    }
    @Test
    fun adviceIsHiddenWhenItsEventDoesNotMatchTheSelectedMode() {
        assertTrue(isAdviceForSelectedMode("trial_cage", AdviceMode.TRIAL_CAGE))
        assertFalse(isAdviceForSelectedMode("trial_cage", AdviceMode.TURMOIL_SURGE))
        assertFalse(isAdviceForSelectedMode("", AdviceMode.TRIAL_CAGE))
    }
}

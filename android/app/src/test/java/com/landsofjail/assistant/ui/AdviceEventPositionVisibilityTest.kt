package com.landsofjail.assistant.ui

import com.landsofjail.assistant.model.AdviceMode
import org.junit.Assert.assertFalse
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
}

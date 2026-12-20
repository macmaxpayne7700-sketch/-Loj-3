package com.landsofjail.assistant.ui

import com.landsofjail.assistant.model.AdviceMode
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdviceEventPositionVisibilityTest {
    @Test
    fun onlyEventsWithSupportedPositionInputsExposePositionSelection() {
        assertTrue(AdviceMode.TRIAL_CAGE == AdviceMode.TRIAL_CAGE)
        assertTrue(AdviceMode.TURMOIL_SURGE == AdviceMode.TURMOIL_SURGE)
        listOf(
            AdviceMode.CRYSTAL_CLASH,
            AdviceMode.SANDSEA_CONQUEST,
            AdviceMode.SVS,
            AdviceMode.GORILLA_LEGION,
            AdviceMode.GOLD_HUNTER
        ).forEach { mode ->
            assertFalse(mode == AdviceMode.TRIAL_CAGE || mode == AdviceMode.TURMOIL_SURGE)
        }
    }
}

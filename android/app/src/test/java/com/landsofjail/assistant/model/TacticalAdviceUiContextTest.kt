package com.landsofjail.assistant.model

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TacticalAdviceUiContextTest {
    private val baseline = TacticalAdviceUiContext(
        profileId = "profile-a",
        mode = AdviceMode.TRIAL_CAGE,
        language = AppLanguage.FR,
        playerRole = PlayerRole.LEADER_RALLIEMENT,
        eventPosition = "leader",
        marchCapacity = 120_000L,
        gorillaName = null,
        heroRosterSnapshot = "heroes-v1",
        robotRosterSnapshot = "robots-v1",
        powerSnapshot = "12.5M"
    )

    @Test
    fun identicalContextAcceptsTheResponse() {
        assertTrue(isTacticalAdviceUiContextCurrent(baseline, baseline.copy()))
    }

    @Test
    fun changedEventPositionRejectsLateResponse() {
        assertFalse(isTacticalAdviceUiContextCurrent(baseline, baseline.copy(eventPosition = "joiner")))
    }

    @Test
    fun changedModeOrCapacityRejectsLateResponse() {
        assertFalse(isTacticalAdviceUiContextCurrent(baseline, baseline.copy(mode = AdviceMode.TURMOIL_SURGE)))
        assertFalse(isTacticalAdviceUiContextCurrent(baseline, baseline.copy(marchCapacity = 80_000L)))
    }

    @Test
    fun changedProfileRoleOrLanguageRejectsLateResponse() {
        assertFalse(isTacticalAdviceUiContextCurrent(baseline, baseline.copy(profileId = "profile-b")))
        assertFalse(isTacticalAdviceUiContextCurrent(baseline, baseline.copy(playerRole = PlayerRole.ASSAUT_DPS)))
        assertFalse(isTacticalAdviceUiContextCurrent(baseline, baseline.copy(language = AppLanguage.IT)))
    }

    @Test
    fun changedRosterOrPowerRejectsLateResponse() {
        assertFalse(isTacticalAdviceUiContextCurrent(baseline, baseline.copy(heroRosterSnapshot = "heroes-v2")))
        assertFalse(isTacticalAdviceUiContextCurrent(baseline, baseline.copy(robotRosterSnapshot = "robots-v2")))
        assertFalse(isTacticalAdviceUiContextCurrent(baseline, baseline.copy(powerSnapshot = "13M")))
    }

    @Test
    fun gorillaSelectionIsPartOfContextOnlyForGorillaMode() {
        val gorilla = baseline.copy(mode = AdviceMode.GORILLA_LEGION, gorillaName = "Alpha")
        assertFalse(isTacticalAdviceUiContextCurrent(gorilla, gorilla.copy(gorillaName = "Beta")))
    }
}

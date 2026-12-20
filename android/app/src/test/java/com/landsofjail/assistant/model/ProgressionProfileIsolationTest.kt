package com.landsofjail.assistant.model

import org.junit.Assert.assertEquals
import org.junit.Test

class ProgressionProfileIsolationTest {

    @Test
    fun manualBuildingCorrectionSurvivesLaterUncertainOcrAndCodecRoundTrip() {
        val corrected = ProgressionPlayerProfile(profileId = "player-a")
            .recordManualLevelValue("warden_office", 14, 100L)
            .recordCalculatorObservation(
                CalculatorFieldObservation(
                    fieldKey = "progression:level:warden_office",
                    value = "12",
                    source = CalculatorValueSource.AUTOMATIC_UNCERTAIN,
                    updatedAtEpochMillis = 200L,
                    confidence = null,
                    manualOverride = false
                )
            )

        val restored = ProgressionProfileCodec.decodeOrNull(
            ProgressionProfileCodec.encode(corrected),
            "player-a"
        )!!

        assertEquals(14, restored.confirmedLevel("warden_office"))
        assertEquals(14, restored.confirmedBuildingLevel("warden_office"))
    }

    @Test
    fun sameBuildingKeyResolvesIndependentlyForDifferentProfiles() {
        val playerA = ProgressionPlayerProfile(profileId = "player-a")
            .recordManualLevelValue("warden_office", 14, 100L)
        val playerB = ProgressionPlayerProfile(profileId = "player-b")
            .recordManualLevelValue("warden_office", 7, 100L)

        val restoredA = ProgressionProfileCodec.decodeOrNull(
            ProgressionProfileCodec.encode(playerA),
            "player-a"
        )!!
        val restoredB = ProgressionProfileCodec.decodeOrNull(
            ProgressionProfileCodec.encode(playerB),
            "player-b"
        )!!

        assertEquals(14, restoredA.confirmedLevel("warden_office"))
        assertEquals(7, restoredB.confirmedLevel("warden_office"))
    }

    @Test
    fun profileCodecRejectsAnotherPlayersDataInsteadOfImportingIt() {
        val foreign = ProgressionProfileCodec.encode(
            ProgressionPlayerProfile(profileId = "player-a")
                .recordManualLevelValue("warden_office", 14, 100L)
        )

        assertEquals(null, ProgressionProfileCodec.decodeOrNull(foreign, "player-b"))
    }
}

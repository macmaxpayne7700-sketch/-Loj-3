package com.landsofjail.assistant.data

import com.landsofjail.assistant.model.FieldProvenance
import com.landsofjail.assistant.model.HeroRecord
import com.landsofjail.assistant.model.HeroSkill
import com.landsofjail.assistant.model.ProgressionPlayerProfile
import com.landsofjail.assistant.model.RobotRecord
import com.landsofjail.assistant.model.ResourceRecord
import com.landsofjail.assistant.model.ResourceOrigin
import com.landsofjail.assistant.model.RobotSkill
import com.landsofjail.assistant.model.SavedPlayerProfile
import com.landsofjail.assistant.model.isCoachUsable
import com.landsofjail.assistant.model.resolveFieldProvenance
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CloudGameAccountProfilePayloadTest {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    @Test
    fun roundTripKeepsPlayerAndCoachProgressionTogether() {
        val player = SavedPlayerProfile(id = "profile-main", name = "Main")
        val progression = ProgressionPlayerProfile(
            profileId = player.id,
            updatedAtEpochMillis = 5678L
        )
        val encoded = json.encodeToString(
            CloudGameAccountProfilePayload(
                playerProfile = player,
                progressionProfile = progression
            )
        )

        val decoded = decodeCloudGameAccountProfilePayload(encoded, json)

        assertEquals(player, decoded.playerProfile)
        assertEquals(progression, decoded.progressionProfile)
    }

    @Test
    fun resourceOriginsRoundTripInCloudAndLegacyRowsDefaultToUnknown() {
        val player = SavedPlayerProfile(
            id = "resource-origin",
            name = "Resource origin",
            resources = listOf(
                ResourceRecord("Food", "1.2B", 1_200_000_000.0, origin = ResourceOrigin.BAG),
                ResourceRecord("Food", "31.8", 31.8, origin = ResourceOrigin.MAIN_DISPLAY)
            )
        )
        val encoded = json.encodeToString(CloudGameAccountProfilePayload(playerProfile = player))
        val decoded = decodeCloudGameAccountProfilePayload(encoded, json)
        assertEquals(player.resources, decoded.playerProfile.resources)

        val legacy = """{"id":"legacy-resource","name":"Legacy","resources":[{"nom":"Food","quantiteTexte":"10","quantiteNumerique":10.0}]}"""
        val legacyDecoded = decodeCloudGameAccountProfilePayload(legacy, json)
        assertEquals(ResourceOrigin.UNKNOWN, legacyDecoded.playerProfile.resources.single().origin)
    }

    @Test
    fun legacyCloudRowsRemainReadableWithoutInventingProgressionData() {
        val player = SavedPlayerProfile(id = "profile-main", name = "Main")
        val legacyJson = json.encodeToString(player)

        val decoded = decodeCloudGameAccountProfilePayload(legacyJson, json)

        assertEquals(player, decoded.playerProfile)
        assertNull(decoded.progressionProfile)
    }

    @Test
    fun legacyCloudRowCanRestoreMissingIdentityFromAuthoritativeColumns() {
        val legacyJson = """{"languageCode":"fr","playerRoleName":"POLYVALENT_F2P"}"""

        val decoded = decodeCloudGameAccountProfilePayload(
            raw = legacyJson,
            json = json,
            expectedProfileId = "profile-main",
            expectedProfileName = "Main"
        )

        assertEquals("profile-main", decoded.playerProfile.id)
        assertEquals("Main", decoded.playerProfile.name)
        assertNull(decoded.progressionProfile)
    }

    @Test
    fun cloudEnvelopeCanRestoreMissingIdentityWithoutOverwritingExplicitValues() {
        val raw = """{"version":1,"playerProfile":{"languageCode":"fr"}}"""

        val decoded = decodeCloudGameAccountProfilePayload(
            raw = raw,
            json = json,
            expectedProfileId = "profile-main",
            expectedProfileName = "Main"
        )

        assertEquals("profile-main", decoded.playerProfile.id)
        assertEquals("Main", decoded.playerProfile.name)
    }

    @Test
    fun explicitCloudIdentityIsNeverReplacedByRowMetadata() {
        val legacyJson = """{"id":"profile-other","name":"Other"}"""

        val decoded = decodeCloudGameAccountProfilePayload(
            raw = legacyJson,
            json = json,
            expectedProfileId = "profile-main",
            expectedProfileName = "Main"
        )

        assertEquals("profile-other", decoded.playerProfile.id)
        assertEquals("Other", decoded.playerProfile.name)
    }

    @Test
    fun mismatchedProgressionProfileIdIsRejected() {
        val player = SavedPlayerProfile(id = "profile-main", name = "Main")
        val progression = ProgressionPlayerProfile(profileId = "profile-other")

        val result = runCatching {
            CloudGameAccountProfilePayload(
                playerProfile = player,
                progressionProfile = progression
            )
        }

        assertEquals(true, result.isFailure)
    }
    @Test
    fun unsupportedEnvelopeVersionIsRejectedInsteadOfDowngraded() {
        val player = SavedPlayerProfile(id = "profile-main", name = "Main")
        val raw = json.encodeToString(player).let { playerJson ->
            """{"version":2,"playerProfile":$playerJson}"""
        }

        val result = runCatching { decodeCloudGameAccountProfilePayload(raw, json) }

        assertEquals(true, result.isFailure)
    }

    @Test
    fun malformedEnvelopeMarkerIsNotTreatedAsLegacyProfile() {
        val raw = """{"version":"invalid","playerProfile":{}}"""

        val result = runCatching { decodeCloudGameAccountProfilePayload(raw, json) }

        assertEquals(true, result.isFailure)
    }

    @Test
    fun legacyHeroAndRobotJsonDecodesWithoutInventingFieldProvenance() {
        val raw = """{"id":"legacy","name":"Legacy","heroes":[{"nom":"ADA","niveau":50,"niveauTexte":"50","incertain":false,"competences":[{"nom":"War","niveau":"10"}]}],"robots":[{"nom":"Hercules","niveau":"20","puissance":"1.2M","incertain":true,"competences":[{"nom":"Pilot","niveau":"3"}]}]}"""

        val decoded = json.decodeFromString<SavedPlayerProfile>(raw)
        val hero = decoded.heroes.single()
        val robot = decoded.robots.single()

        assertNull(hero.niveauProvenance)
        assertNull(hero.competences.single().niveauProvenance)
        assertNull(robot.niveauProvenance)
        assertNull(robot.puissanceProvenance)
        assertNull(robot.competences.single().niveauProvenance)
    }

    @Test
    fun explicitFieldProvenanceSurvivesCloudJsonRoundTrip() {
        val player = SavedPlayerProfile(
            id = "provenance",
            name = "Provenance",
            heroes = listOf(
                HeroRecord(
                    nom = "ADA",
                    niveau = 50,
                    niveauTexte = "50",
                    niveauProvenance = FieldProvenance.MANUAL_CONFIRMED,
                    competences = listOf(
                        HeroSkill(
                            nom = "War",
                            niveau = "10",
                            niveauProvenance = FieldProvenance.OCR_UNVERIFIED
                        )
                    )
                )
            ),
            robots = listOf(
                RobotRecord(
                    nom = "Hercules",
                    niveau = "20",
                    puissance = "1.2M",
                    niveauProvenance = FieldProvenance.SERVER_UNVERIFIED,
                    puissanceProvenance = FieldProvenance.MANUAL_CONFIRMED,
                    competences = listOf(
                        RobotSkill(
                            nom = "Pilot",
                            niveau = "3",
                            niveauProvenance = FieldProvenance.LEGACY_TRUSTED
                        )
                    )
                )
            )
        )

        val encoded = json.encodeToString(player)
        val decoded = json.decodeFromString<SavedPlayerProfile>(encoded)

        assertEquals(player, decoded)
    }

    @Test
    fun referenceHeroSkillsDoNotReceivePlayerConfirmationByDefault() {
        val referenceSkill = HeroSkill(nom = "Reference", niveau = "10")

        assertNull(referenceSkill.niveauProvenance)
    }

    @Test
    fun legacyProvenanceResolverNeverConfirmsMissingOrUncertainValues() {
        assertEquals(
            FieldProvenance.UNKNOWN,
            resolveFieldProvenance(hasValue = false, explicit = null, legacyUncertain = false)
        )
        assertEquals(
            FieldProvenance.LEGACY_UNVERIFIED,
            resolveFieldProvenance(hasValue = true, explicit = null, legacyUncertain = true)
        )
        assertEquals(
            FieldProvenance.LEGACY_TRUSTED,
            resolveFieldProvenance(hasValue = true, explicit = null, legacyUncertain = false)
        )
    }

    @Test
    fun explicitProvenanceWinsAndCoachUsabilityIsRestricted() {
        assertEquals(
            FieldProvenance.SERVER_UNVERIFIED,
            resolveFieldProvenance(
                hasValue = true,
                explicit = FieldProvenance.SERVER_UNVERIFIED,
                legacyUncertain = false
            )
        )
        assertTrue(FieldProvenance.MANUAL_CONFIRMED.isCoachUsable())
        assertTrue(FieldProvenance.LEGACY_TRUSTED.isCoachUsable())
        assertFalse(FieldProvenance.OCR_UNVERIFIED.isCoachUsable())
        assertFalse(FieldProvenance.SERVER_UNVERIFIED.isCoachUsable())
        assertFalse(FieldProvenance.LEGACY_UNVERIFIED.isCoachUsable())
        assertFalse(FieldProvenance.UNKNOWN.isCoachUsable())
    }

}

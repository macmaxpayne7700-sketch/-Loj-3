package com.landsofjail.assistant.data

import com.landsofjail.assistant.model.SavedPlayerProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CloudProfilePayloadValidatorTest {
    @Test
    fun acceptsDefaultProfilePayload() {
        assertNull(CloudProfilePayloadValidator.validate(SavedPlayerProfile(id = "profile_1234", name = "Main")))
    }

    @Test
    fun rejectsInvalidForticladLevel() {
        val profile = SavedPlayerProfile(id = "profile_1234", name = "Main", forticladLevel = 11)
        assertEquals("Niveau Forticlad hors limites.", CloudProfilePayloadValidator.validate(profile))
    }

    @Test
    fun rejectsUnexpectedSvsPreparationCount() {
        val profile = SavedPlayerProfile(
            id = "profile_1234",
            name = "Main",
            svsPreparationChecks = listOf(true, false)
        )
        assertEquals("Préparatifs SvS invalides.", CloudProfilePayloadValidator.validate(profile))
    }

    @Test
    fun rejectsExcessiveHeroCollection() {
        val profile = SavedPlayerProfile(
            id = "profile_1234",
            name = "Main",
            heroes = List(101) { index ->
                com.landsofjail.assistant.model.HeroRecord(
                    nom = "Hero $index",
                    niveauTexte = "1"
                )
            }
        )
        assertEquals("Trop de héros dans le profil cloud.", CloudProfilePayloadValidator.validate(profile))
    }
    @Test
    fun acceptsNormalProgressionPayload() {
        val progression = com.landsofjail.assistant.model.ProgressionPlayerProfile(
            profileId = "profile_1234",
            objectives = listOf(
                com.landsofjail.assistant.model.ProgressionObjective(
                    "goal-1", com.landsofjail.assistant.model.ProgressionDomain.BUILDING,
                    "warden_office", 10
                )
            ),
            resourceStocks = listOf(
                com.landsofjail.assistant.model.PlayerResourceStock("wood", 500L, true, 10L)
            )
        )
        assertNull(CloudProfilePayloadValidator.validateProgression(progression))
    }

    @Test
    fun rejectsNegativeForticladProgressionValuesInCloudPayload() {
        val cases = listOf(
            com.landsofjail.assistant.model.ProgressionPlayerProfile(
                profileId = "profile_1234", forticladCurrentLevel = -1
            ),
            com.landsofjail.assistant.model.ProgressionPlayerProfile(
                profileId = "profile_1234", forticladTargetLevel = -1
            ),
            com.landsofjail.assistant.model.ProgressionPlayerProfile(
                profileId = "profile_1234", forticladCompletedStages = -1
            )
        )
        cases.forEach { progression ->
            assertEquals(
                "Niveau ou étape Forticlad négatif.",
                CloudProfilePayloadValidator.validateProgression(progression)
            )
        }
    }

    @Test
    fun rejectsForticladProgressionValuesAboveBusinessLimitsInCloudPayload() {
        val cases = listOf(
            com.landsofjail.assistant.model.ProgressionPlayerProfile(
                profileId = "profile_1234", forticladCurrentLevel = 11
            ),
            com.landsofjail.assistant.model.ProgressionPlayerProfile(
                profileId = "profile_1234", forticladTargetLevel = 11
            ),
            com.landsofjail.assistant.model.ProgressionPlayerProfile(
                profileId = "profile_1234", forticladCompletedStages = 5
            )
        )
        cases.forEach { progression ->
            assertEquals(
                "Niveau ou étape Forticlad hors limites.",
                CloudProfilePayloadValidator.validateProgression(progression)
            )
        }
    }

    @Test
    fun acceptsForticladProgressionValuesAtUpperBusinessLimits() {
        val progression = com.landsofjail.assistant.model.ProgressionPlayerProfile(
            profileId = "profile_1234",
            forticladCurrentLevel = 10,
            forticladTargetLevel = 10,
            forticladCompletedStages = 4
        )
        assertNull(CloudProfilePayloadValidator.validateProgression(progression))
    }

    @Test
    fun rejectsExcessiveProgressionObservationHistory() {
        val progression = com.landsofjail.assistant.model.ProgressionPlayerProfile(
            profileId = "profile_1234",
            calculatorObservations = List(5_001) { index ->
                com.landsofjail.assistant.model.CalculatorFieldObservation(
                    "progression:stock:wood", "1",
                    com.landsofjail.assistant.model.CalculatorValueSource.MANUAL_ENTRY,
                    index.toLong()
                )
            }
        )
        assertEquals(
            "Trop d’observations de calculateur dans la progression cloud.",
            CloudProfilePayloadValidator.validateProgression(progression)
        )
    }

    @Test
    fun rejectsNegativeLegacyProgressionTimestamps() {
        val progression = com.landsofjail.assistant.model.ProgressionPlayerProfile(
            profileId = "profile_1234",
            levels = listOf(
                com.landsofjail.assistant.model.ProgressionLevelRecord(
                    "warden_office", 10, true, -1L
                )
            )
        )
        assertEquals(
            "Un horodatage de progression est négatif.",
            CloudProfilePayloadValidator.validateProgression(progression)
        )
    }

    @Test
    fun rejectsNegativeObjectiveCreationTimestampInCloudPayload() {
        val progression = com.landsofjail.assistant.model.ProgressionPlayerProfile(
            profileId = "profile_1234",
            objectives = listOf(
                com.landsofjail.assistant.model.ProgressionObjective(
                    "goal-1", com.landsofjail.assistant.model.ProgressionDomain.BUILDING,
                    "warden_office", 10, createdAtEpochMillis = -1L
                )
            )
        )
        assertEquals(
            "Horodatage de progression invalide.",
            CloudProfilePayloadValidator.validateProgression(progression)
        )
    }


    @Test
    fun rejectsOversizedProgressionIdentifiers() {
        val oversized = "x".repeat(161)
        val cases = listOf(
            com.landsofjail.assistant.model.ProgressionPlayerProfile(
                profileId = "profile_1234",
                objectives = listOf(
                    com.landsofjail.assistant.model.ProgressionObjective(
                        oversized, com.landsofjail.assistant.model.ProgressionDomain.BUILDING,
                        "warden_office", 10
                    )
                )
            ),
            com.landsofjail.assistant.model.ProgressionPlayerProfile(
                profileId = "profile_1234",
                objectives = listOf(
                    com.landsofjail.assistant.model.ProgressionObjective(
                        "goal-1", com.landsofjail.assistant.model.ProgressionDomain.BUILDING,
                        oversized, 10
                    )
                )
            ),
            com.landsofjail.assistant.model.ProgressionPlayerProfile(
                profileId = "profile_1234",
                levels = listOf(
                    com.landsofjail.assistant.model.ProgressionLevelRecord(oversized, 1, true, 1L)
                )
            ),
            com.landsofjail.assistant.model.ProgressionPlayerProfile(
                profileId = "profile_1234",
                resourceStocks = listOf(
                    com.landsofjail.assistant.model.PlayerResourceStock(oversized, 1L, true, 1L)
                )
            )
        )

        cases.forEach { progression ->
            assertEquals(
                "Un identifiant de progression dépasse les limites autorisées.",
                CloudProfilePayloadValidator.validateProgression(progression)
            )
        }
    }

    @Test
    fun acceptsProgressionIdentifiersAtMaximumLength() {
        val maximum = "x".repeat(160)
        val progression = com.landsofjail.assistant.model.ProgressionPlayerProfile(
            profileId = "profile_1234",
            objectives = listOf(
                com.landsofjail.assistant.model.ProgressionObjective(
                    maximum, com.landsofjail.assistant.model.ProgressionDomain.BUILDING,
                    maximum, 10
                )
            ),
            levels = listOf(
                com.landsofjail.assistant.model.ProgressionLevelRecord(maximum, 1, true, 1L)
            ),
            resourceStocks = listOf(
                com.landsofjail.assistant.model.PlayerResourceStock(maximum, 1L, true, 1L)
            )
        )
        assertNull(CloudProfilePayloadValidator.validateProgression(progression))
    }


    @Test
    fun rejectsExcessiveObjectiveCollection() {
        val progression = com.landsofjail.assistant.model.ProgressionPlayerProfile(
            profileId = "profile_1234",
            objectives = List(501) { index ->
                com.landsofjail.assistant.model.ProgressionObjective(
                    "goal-$index",
                    com.landsofjail.assistant.model.ProgressionDomain.BUILDING,
                    "warden_office",
                    10
                )
            }
        )
        assertEquals(
            "Trop d’objectifs dans la progression cloud.",
            CloudProfilePayloadValidator.validateProgression(progression)
        )
    }

    @Test
    fun rejectsExcessiveLevelHistoryCollection() {
        val progression = com.landsofjail.assistant.model.ProgressionPlayerProfile(
            profileId = "profile_1234",
            levels = List(1_001) { index ->
                com.landsofjail.assistant.model.ProgressionLevelRecord(
                    "building-$index", 1, true, index.toLong()
                )
            }
        )
        assertEquals(
            "Trop de niveaux dans la progression cloud.",
            CloudProfilePayloadValidator.validateProgression(progression)
        )
    }

    @Test
    fun rejectsExcessiveResourceStockCollection() {
        val progression = com.landsofjail.assistant.model.ProgressionPlayerProfile(
            profileId = "profile_1234",
            resourceStocks = List(501) { index ->
                com.landsofjail.assistant.model.PlayerResourceStock(
                    "resource-$index", 1L, true, index.toLong()
                )
            }
        )
        assertEquals(
            "Trop de stocks dans la progression cloud.",
            CloudProfilePayloadValidator.validateProgression(progression)
        )
    }

}

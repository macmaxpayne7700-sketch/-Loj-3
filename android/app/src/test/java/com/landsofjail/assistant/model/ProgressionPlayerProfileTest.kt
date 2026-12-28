package com.landsofjail.assistant.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgressionPlayerProfileTest {
    @Test
    fun malformedBlankStockObservationKeyIsIgnoredByCalculatorInventoryProjection() {
        val profile = ProgressionPlayerProfile(
            profileId = "main",
            calculatorObservations = listOf(
                CalculatorFieldObservation(
                    fieldKey = "progression:stock:",
                    value = "7",
                    source = CalculatorValueSource.AUTOMATIC_VALIDATED,
                    updatedAtEpochMillis = 10L
                ),
                CalculatorFieldObservation(
                    fieldKey = "progression:stock:   ",
                    value = "9",
                    source = CalculatorValueSource.AUTOMATIC_VALIDATED,
                    updatedAtEpochMillis = 11L
                )
            )
        )
        assertEquals(emptyList<PlayerResourceStock>(), profile.calculatorResourceStocks())
    }


    @Test
    fun approvedResourceCaptureBatchKeepsUncertainAndConflictingRowsOutOfConfirmedStocks() {
        val initial = ProgressionPlayerProfile(profileId = "main")
            .recordManualResourceValue("wood", 500L, 100L)
        val updated = initial.recordResourceCaptureBatch(
            listOf(
                ResourceRecord("Bois", "200", 200.0, false),
                ResourceRecord("Acier", "100", 100.0, true),
                ResourceRecord("Essence", "50", 50.0, false),
                ResourceRecord("Essence", "70", 70.0, false)
            ),
            200L
        )

        assertEquals(500L, updated.confirmedStock("wood"))
        assertTrue(updated.resourceStocks.any {
            it.resourceId == "steel" && it.quantity == 100L && !it.confirmed
        })
        assertTrue(updated.resourceStocks.any {
            it.resourceId == "gasoline" && !it.confirmed
        })
        assertTrue(updated.calculatorObservations.any {
            it.fieldKey == "progression:stock:steel" &&
                it.source == CalculatorValueSource.AUTOMATIC_UNCERTAIN
        })
        assertTrue(updated.calculatorObservations.none {
            it.fieldKey == "progression:stock:gasoline"
        })
    }

    @Test
    fun batchOcrDoesNotMirrorOverLegacyConfirmedStockWhenOtherObservationsExist() {
        val mixedVersionProfile = ProgressionPlayerProfile(
            profileId = "main",
            resourceStocks = listOf(PlayerResourceStock("Bois", 500L, true, 100L)),
            calculatorObservations = listOf(
                CalculatorFieldObservation(
                    fieldKey = "progression:level:warden_office",
                    value = "12",
                    source = CalculatorValueSource.AUTOMATIC_VALIDATED,
                    updatedAtEpochMillis = 150L,
                    confidence = 0.95f,
                    manualOverride = false
                )
            )
        )

        val updated = mixedVersionProfile.recordResourceCaptureBatch(
            listOf(ResourceRecord("Wood", "900", 900.0, false)),
            200L
        )

        assertEquals(500L, updated.confirmedStock("wood"))
        assertEquals(1, updated.resourceStocks.size)
        assertEquals(500L, updated.resourceStocks.single().quantity)
        assertTrue(updated.calculatorObservations.any {
            it.fieldKey == "progression:stock:wood" &&
                it.source == CalculatorValueSource.AUTOMATIC_VALIDATED &&
                it.value == "900"
        })
    }

    @Test
    fun successiveValidatedOcrCapturesUpdateStockWithoutBecomingManualOverrides() {
        val first = ProgressionPlayerProfile(profileId = "main").recordResourceCaptureBatch(
            listOf(ResourceRecord("Bois", "1 500", 1500.0, false)),
            500L
        )
        val second = first.recordResourceCaptureBatch(
            listOf(ResourceRecord("Wood", "1 700", 1700.0, false)),
            600L
        )

        assertEquals(1_700L, second.confirmedStock("wood"))
        assertEquals(1_700L, second.resourceStocks.single().quantity)
        assertFalse(second.resourceStocks.single().confirmed)
        assertTrue(second.calculatorObservations.any {
            it.fieldKey == "progression:stock:wood" &&
                it.value == "1700" &&
                it.source == CalculatorValueSource.AUTOMATIC_VALIDATED &&
                !it.manualOverride
        })
    }

    @Test
    fun olderOcrCaptureCannotReplaceNewerConfirmedResourceStock() {
        val newer = ProgressionPlayerProfile(profileId = "main").recordResourceCaptureBatch(
            listOf(ResourceRecord("Bois", "1 500", 1500.0, false)),
            500L
        )
        val older = newer.recordResourceCaptureBatch(
            listOf(ResourceRecord("Bois", "900", 900.0, false)),
            400L
        )

        assertEquals(1_500L, older.confirmedStock("wood"))
        assertEquals(500L, older.resourceStocks.single { it.resourceId == "wood" }.updatedAtEpochMillis)
        assertEquals("1500", older.calculatorObservations.last {
            it.fieldKey == "progression:stock:wood" &&
                it.source == CalculatorValueSource.AUTOMATIC_VALIDATED
        }.value)
    }

    @Test
    fun laterOcrCaptureCannotOverridePlayerConfirmedBuildingLevel() {
        val manual = ProgressionPlayerProfile(profileId = "main")
            .recordManualLevelValue("warden_office", 18, 500L)
        val laterOcr = manual.recordCalculatorObservation(
            CalculatorFieldObservation(
                fieldKey = "progression:level:warden_office",
                value = "21",
                source = CalculatorValueSource.AUTOMATIC_VALIDATED,
                updatedAtEpochMillis = 900L,
                confidence = 0.99f,
                manualOverride = false
            )
        )

        assertEquals(18, laterOcr.confirmedLevel("warden_office"))
    }

    @Test
    fun outOfOrderBuildingCapturesResolveToNewestCaptureTimestamp() {
        val newer = ProgressionPlayerProfile(profileId = "main").recordCalculatorObservation(
            CalculatorFieldObservation(
                fieldKey = "progression:level:warden_office",
                value = "20",
                source = CalculatorValueSource.AUTOMATIC_VALIDATED,
                updatedAtEpochMillis = 800L,
                confidence = 0.95f,
                manualOverride = false
            )
        )
        val older = newer.recordCalculatorObservation(
            CalculatorFieldObservation(
                fieldKey = "progression:level:warden_office",
                value = "17",
                source = CalculatorValueSource.AUTOMATIC_VALIDATED,
                updatedAtEpochMillis = 700L,
                confidence = 0.95f,
                manualOverride = false
            )
        )

        assertEquals(20, older.confirmedLevel("warden_office"))
    }

    @Test
    fun outOfOrderApprovedBuildingCapturesKeepNewestValidatedLevel() {
        val newer = ProgressionPlayerProfile(profileId = "main").recordBuildingLevelCapture(
            listOf(BuildingLevelObservation(
                buildingId = "warden_office",
                level = 20,
                confidence = 0.96f,
                confirmed = true
            )),
            800L
        )
        val older = newer.recordBuildingLevelCapture(
            listOf(BuildingLevelObservation(
                buildingId = "Bureau du directeur",
                level = 17,
                confidence = 0.97f,
                confirmed = true
            )),
            700L
        )

        assertEquals(20, older.confirmedLevel("warden_office"))
        assertEquals(20, older.confirmedBuildingLevel("warden_office"))
    }

    @Test
    fun blankResourceIdsCannotBeReadOrWrittenThroughPublicProfileMethods() {
        val profile = ProgressionPlayerProfile(profileId = "main")

        assertNull(profile.confirmedStock(""))
        assertNull(profile.confirmedStock("   "))
        assertTrue(runCatching {
            profile.recordManualResourceValue("", 10L, 100L)
        }.isFailure)
        assertTrue(runCatching {
            profile.recordManualResourceValue("   ", 10L, 100L)
        }.isFailure)
        assertTrue(runCatching {
            profile.recordResourceCapture("", 10L, false, 100L)
        }.isFailure)
        assertTrue(runCatching {
            profile.recordResourceCapture("   ", 10L, true, 100L)
        }.isFailure)
        assertTrue(runCatching {
            profile.recordCalculatorObservation(
                CalculatorFieldObservation(
                    fieldKey = "progression:stock:",
                    value = "10",
                    source = CalculatorValueSource.MANUAL_ENTRY,
                    updatedAtEpochMillis = 100L
                )
            )
        }.isFailure)
        assertTrue(runCatching {
            profile.recordCalculatorObservation(
                CalculatorFieldObservation(
                    fieldKey = "progression:stock:   ",
                    value = "10",
                    source = CalculatorValueSource.MANUAL_ENTRY,
                    updatedAtEpochMillis = 100L
                )
            )
        }.isFailure)
        assertEquals(emptyList<PlayerResourceStock>(), profile.calculatorResourceStocks())
    }

    @Test
    fun forticladInventoryUsesSharedConfirmedStocksAndPreservesOtherResources() {
        val existing = listOf(
            PlayerResourceStock("wood", 500L, true, 10L),
            PlayerResourceStock("Forticlad Cores", 7L, false, 20L)
        )
        val updated = upsertForticladInventoryStocks(existing, 1_250L, 80L, 30L)
        val profile = ProgressionPlayerProfile(profileId = "p1", resourceStocks = updated)
        assertEquals(500L, profile.confirmedStock("wood"))
        assertEquals(1_250L, profile.confirmedStock("forticlad cores"))
        assertEquals(80L, profile.confirmedStock("advanced forticlad cores"))
        assertEquals(2, updated.count { it.confirmed && it.resourceId.contains("forticlad") })
    }

    @Test
    fun codecRoundTripsObjectivesLevelsAndConfirmedStocks() {
        val profile = ProgressionPlayerProfile(
            profileId = "main",
            objectives = listOf(
                ProgressionObjective("goal-hq-20", ProgressionDomain.BUILDING, "warden_office", 20, true, 100L),
                ProgressionObjective("goal-lab-10", ProgressionDomain.RESEARCH, "main_lab", 10, false, 110L)
            ),
            levels = listOf(
                ProgressionLevelRecord("warden_office", 16, true, 200L),
                ProgressionLevelRecord("main_lab", 8, false, 210L)
            ),
            resourceStocks = listOf(
                PlayerResourceStock("wood", 500L, true, 300L),
                PlayerResourceStock("steel", 200L, false, 310L)
            ),
            updatedAtEpochMillis = 400L,
            forticladBuildingId = "shooter_barracks",
            forticladCurrentLevel = 4,
            forticladTargetLevel = 7,
            forticladCompletedStages = 3,
            dismissedAutomaticBuildingObjectiveKeys = listOf("building:lab:3")
        )

        val restored = ProgressionProfileCodec.decodeOrDefault(
            ProgressionProfileCodec.encode(profile), "main"
        )
        // Decoding also migrates legacy level/stock records into provenance observations.
        assertEquals(profile.copy(calculatorObservations = restored.calculatorObservations), restored)
        assertEquals(listOf("building:lab:3"), restored.dismissedAutomaticBuildingObjectiveKeys)
        assertTrue(restored.calculatorObservations.any {
            it.fieldKey == "progression:level:warden_office" && it.value == "16"
        })
        assertTrue(restored.calculatorObservations.any {
            it.fieldKey == "progression:stock:wood" && it.value == "500"
        })
        assertEquals("warden_office", restored.primaryObjective?.targetId)
        assertEquals(16, restored.confirmedLevel("warden_office"))
        assertNull(restored.confirmedLevel("main_lab"))
        assertEquals(500L, restored.confirmedStock("wood"))
        assertNull(restored.confirmedStock("steel"))
    }

    @Test
    fun schemaOneProfileMigratesLegacyValuesIntoMixedModeObservations() {
        val legacyProfile = ProgressionPlayerProfile(
            profileId = "main",
            levels = listOf(
                ProgressionLevelRecord("warden_office", 12, true, 200L),
                ProgressionLevelRecord("main_lab", 7, false, 210L)
            ),
            resourceStocks = listOf(
                PlayerResourceStock("wood", 900L, true, 300L),
                PlayerResourceStock("steel", 450L, false, 310L)
            )
        )
        // Schema 1 predates both the schema marker and provenance/data-mode fields.
        val schemaOneJson = ProgressionProfileCodec.encode(legacyProfile)
            .replace("\"schemaVersion\":2,", "")
            .replace("\"calculatorDataMode\":\"MIXED\",", "")

        val restored = ProgressionProfileCodec.decodeOrNull(schemaOneJson, "main")

        assertNotNull(restored)
        assertEquals(CalculatorDataMode.MIXED, restored!!.calculatorDataMode)
        assertEquals(12, restored.confirmedLevel("warden_office"))
        assertNull(restored.confirmedLevel("main_lab"))
        assertEquals(900L, restored.confirmedStock("wood"))
        assertNull(restored.confirmedStock("steel"))
        assertTrue(restored.calculatorObservations.any {
            it.fieldKey == "progression:level:warden_office" &&
                it.source == CalculatorValueSource.MANUAL_CONFIRMATION &&
                it.manualOverride
        })
        assertTrue(restored.calculatorObservations.any {
            it.fieldKey == "progression:stock:steel" &&
                it.source == CalculatorValueSource.AUTOMATIC_UNCERTAIN &&
                !it.manualOverride
        })
    }

    @Test
    fun codecReturnsEmptyProfileForCorruptOrForeignData() {
        val corrupt = ProgressionProfileCodec.decodeOrDefault("{broken", "main")
        assertEquals("main", corrupt.profileId)
        assertEquals(emptyList<ProgressionObjective>(), corrupt.objectives)

        val foreign = ProgressionProfileCodec.decodeOrDefault(
            ProgressionProfileCodec.encode(ProgressionPlayerProfile(profileId = "other")),
            "main"
        )
        assertEquals("main", foreign.profileId)
        assertEquals(emptyList<ProgressionObjective>(), foreign.objectives)
    }

    @Test
    fun strictCodecDistinguishesCorruptAndForeignLegacyDataFromValidEmptyProfile() {
        assertNull(ProgressionProfileCodec.decodeOrNull("{broken", "main"))
        assertNull(ProgressionProfileCodec.decodeOrNull(
            ProgressionProfileCodec.encode(ProgressionPlayerProfile(profileId = "other")),
            "main"
        ))
        assertEquals(
            ProgressionPlayerProfile(profileId = "main"),
            ProgressionProfileCodec.decodeOrNull(
                ProgressionProfileCodec.encode(ProgressionPlayerProfile(profileId = "main")),
                "main"
            )
        )
        assertNull(ProgressionProfileCodec.decodeOrNull("", "main"))
    }

    @Test
    fun objectivesCanBeAddedWithoutOverwritingOtherGoals() {
        val initial = ProgressionPlayerProfile(
            profileId = "main",
            objectives = listOf(ProgressionObjective(
                "primary", ProgressionDomain.BUILDING, "warden_office", 18, true
            ))
        )
        val updated = initial.copy(objectives = initial.objectives + ProgressionObjective(
            "secondary", ProgressionDomain.HERO, "ada", 5
        ))
        assertEquals(2, updated.objectives.size)
        assertNotNull(updated.primaryObjective)
        assertEquals("warden_office", updated.primaryObjective?.targetId)
    }
    @Test
    fun approvedCaptureAutomaticallyCreatesGoalsFromExistingConfirmedLevels() {
        val initial = ProgressionPlayerProfile(
            profileId = "main",
            levels = listOf(ProgressionLevelRecord("warden_office", 1, true, 100L)),
            updatedAtEpochMillis = 100L
        )
        val withCapture = initial.recordBuildingLevelCapture(
            listOf(BuildingLevelObservation(
                buildingId = "warden_office",
                level = 2,
                confidence = 0.7f,
                confirmed = false
            )),
            200L
        )
        val refreshed = addConfirmedBuildingObjectivesAutomatically(withCapture, 200L)
        assertTrue(refreshed.objectives.any {
            it.domain == ProgressionDomain.BUILDING &&
                it.targetId == "warden_office" &&
                it.targetLevel == 2
        })
        assertTrue(refreshed.calculatorObservations.any {
            it.fieldKey == "progression:level:warden_office" &&
                it.value == "2" &&
                it.source == CalculatorValueSource.AUTOMATIC_UNCERTAIN
        })
    }

    @Test
    fun approvedCaptureStoresBuildingLevelAsUncertainAndPreservesManualConfirmation() {
        val initial = ProgressionPlayerProfile(
            profileId = "main",
            calculatorObservations = listOf(
                CalculatorFieldObservation(
                    "progression:level:warden_office", "15",
                    CalculatorValueSource.MANUAL_CONFIRMATION, 100L, 1f, true
                )
            ),
            updatedAtEpochMillis = 100L
        )
        val updated = initial.recordBuildingLevelCapture(
            listOf(BuildingLevelObservation(
                buildingId = "warden_office",
                level = 16,
                confidence = 0.72f,
                confirmed = false
            )),
            200L
        )
        assertEquals(200L, updated.updatedAtEpochMillis)
        assertEquals(15, updated.confirmedLevel("warden_office"))
        assertTrue(updated.calculatorObservations.any {
            it.fieldKey == "progression:level:warden_office" &&
                it.value == "16" &&
                it.source == CalculatorValueSource.AUTOMATIC_UNCERTAIN &&
                !it.manualOverride &&
                it.confidence == 0.72f
        })
    }

    @Test
    fun localizedImportedBuildingLevelObservationResolvesToCanonicalId() {
        val profile = ProgressionPlayerProfile(
            profileId = "main",
            calculatorObservations = listOf(
                CalculatorFieldObservation(
                    "progression:level:Bureau du directeur",
                    "16",
                    CalculatorValueSource.AUTOMATIC_VALIDATED,
                    250L,
                    0.95f,
                    false
                )
            )
        )

        assertEquals(16, profile.confirmedLevel("warden_office"))
        assertEquals(16, profile.confirmedLevel("Bureau du directeur"))
    }

    @Test
    fun conflictingLocalizedBuildingLevelAliasesRemainUnknown() {
        val profile = ProgressionPlayerProfile(
            profileId = "main",
            calculatorObservations = listOf(
                CalculatorFieldObservation(
                    "progression:level:warden_office", "16",
                    CalculatorValueSource.AUTOMATIC_VALIDATED, 250L, 0.95f, false
                ),
                CalculatorFieldObservation(
                    "progression:level:Bureau du directeur", "17",
                    CalculatorValueSource.AUTOMATIC_VALIDATED, 250L, 0.95f, false
                )
            )
        )

        assertNull(profile.confirmedLevel("warden_office"))
    }

    @Test
    fun simultaneousApprovedBuildingCapturesWithDifferentLevelsRemainAmbiguous() {
        val first = ProgressionPlayerProfile(profileId = "main").recordBuildingLevelCapture(
            listOf(BuildingLevelObservation("warden_office", 18, 0.96f, true)), 700L
        )
        val second = first.recordBuildingLevelCapture(
            listOf(BuildingLevelObservation("Bureau du directeur", 19, 0.96f, true)), 700L
        )

        assertNull(second.confirmedLevel("warden_office"))
        assertEquals(2, second.calculatorObservations.count {
            it.fieldKey == "progression:level:warden_office" &&
                it.updatedAtEpochMillis == 700L &&
                it.source == CalculatorValueSource.AUTOMATIC_VALIDATED
        })
    }

    @Test
    fun identicalSimultaneousBuildingCapturesResolveWithoutFalseConflict() {
        val first = ProgressionPlayerProfile(profileId = "main").recordBuildingLevelCapture(
            listOf(BuildingLevelObservation("warden_office", 18, 0.90f, true)), 700L
        )
        val second = first.recordBuildingLevelCapture(
            listOf(BuildingLevelObservation("Bureau du directeur", 18, 0.98f, true)), 700L
        )

        assertEquals(18, second.confirmedLevel("warden_office"))
    }

    @Test
    fun simultaneousConflictingResourceRowsRemainUnconfirmed() {
        val profile = ProgressionPlayerProfile(profileId = "main").recordResourceCaptureBatch(
            listOf(
                ResourceRecord("Bois", "700", 700.0, false),
                ResourceRecord("Wood", "900", 900.0, false)
            ),
            700L
        )

        assertNull(profile.confirmedStock("wood"))
        assertEquals(1, profile.resourceStocks.size)
        assertTrue(!profile.resourceStocks.single().confirmed)
        assertEquals(700L, profile.resourceStocks.single().updatedAtEpochMillis)
    }

    @Test(expected = IllegalArgumentException::class)
    fun blankBuildingLevelObservationIsRejectedAtModelBoundary() {
        ProgressionPlayerProfile(profileId = "main").recordCalculatorObservation(
            CalculatorFieldObservation(
                "progression:level:   ", "12",
                CalculatorValueSource.MANUAL_ENTRY, 100L
            )
        )
    }

    @Test
    fun confirmedLevelPrefersNewestConfirmedRecordAndIgnoresUncertainUpdates() {
        val profile = ProgressionPlayerProfile(
            profileId = "main",
            levels = listOf(
                ProgressionLevelRecord("warden_office", 12, true, 100L),
                ProgressionLevelRecord("warden_office", 14, false, 300L),
                ProgressionLevelRecord("warden_office", 13, true, 200L)
            )
        )

        assertEquals(13, profile.confirmedLevel("warden_office"))
    }

    @Test
    fun confirmedBuildingLevelIncludesValidatedOcrAndSharesConflictRules() {
        val validated = ProgressionPlayerProfile(profileId = "main")
            .recordBuildingLevelCapture(
                listOf(BuildingLevelObservation(buildingId = "gate", level = 12, confidence = 0.96f, confirmed = true)),
                500L
            )

        assertEquals(12, validated.confirmedLevel("gate"))
        assertEquals(12, validated.confirmedBuildingLevel("gate"))

        val conflict = validated.recordBuildingLevelCapture(
            listOf(BuildingLevelObservation(buildingId = "porte", level = 13, confidence = 0.96f, confirmed = true)),
            500L
        )
        assertNull(conflict.confirmedLevel("gate"))
        assertNull(conflict.confirmedBuildingLevel("gate"))
    }

    @Test
    fun confirmedLevelIsUnknownWhenOnlyUnconfirmedObservationsExist() {
        val profile = ProgressionPlayerProfile(
            profileId = "main",
            levels = listOf(
                ProgressionLevelRecord("main_lab", 9, false, 500L)
            )
        )

        assertNull(profile.confirmedLevel("main_lab"))
    }

    @Test
    fun confirmedStockLookupReturnsUnknownWhenLatestConfirmedAliasesConflict() {
        val profile = ProgressionPlayerProfile(
            profileId = "main",
            resourceStocks = listOf(
                PlayerResourceStock("wood", 700L, true, 500L),
                PlayerResourceStock("Bois", 900L, true, 500L),
                PlayerResourceStock("Holz", 600L, true, 400L)
            )
        )

        assertNull(profile.confirmedStock("wood"))
    }

    @Test
    fun confirmedLevelLookupReturnsUnknownWhenLatestConfirmedRecordsConflict() {
        val profile = ProgressionPlayerProfile(
            profileId = "main",
            levels = listOf(
                ProgressionLevelRecord("warden_office", 18, true, 500L),
                ProgressionLevelRecord("warden_office", 19, true, 500L),
                ProgressionLevelRecord("warden_office", 17, true, 400L)
            )
        )

        assertNull(profile.confirmedLevel("warden_office"))
    }

    @Test
    fun stockMergeNeverLetsAnUncertainCaptureReplaceAConfirmedValue() {
        val existing = listOf(PlayerResourceStock("wood", 900L, true, 100L))
        val observed = listOf(PlayerResourceStock("Bois (Wood)", 120L, false, 200L))

        val merged = mergeProgressionStocks(existing, observed)

        assertEquals(1, merged.size)
        assertEquals("wood", merged.single().resourceId)
        assertEquals(900L, merged.single().quantity)
        assertEquals(true, merged.single().confirmed)
        assertEquals(100L, merged.single().updatedAtEpochMillis)
    }

    @Test
    fun stockMergeUsesNewestConfirmedObservationAcrossLocalizedAliases() {
        val existing = listOf(PlayerResourceStock("Nourriture", 500L, true, 100L))
        val observed = listOf(PlayerResourceStock("Food", 750L, true, 200L))

        val merged = mergeProgressionStocks(existing, observed)

        assertEquals(1, merged.size)
        assertEquals("food", merged.single().resourceId)
        assertEquals(750L, merged.single().quantity)
        assertEquals(200L, merged.single().updatedAtEpochMillis)
    }

    @Test
    fun conflictingConfirmedAliasesAtSameTimestampBecomeUnconfirmedRegardlessOfOrder() {
        val first = PlayerResourceStock("wood", 700L, true, 500L)
        val second = PlayerResourceStock("Bois", 900L, true, 500L)

        val forward = mergeProgressionStocks(listOf(first, second), emptyList())
        val reverse = mergeProgressionStocks(listOf(second, first), emptyList())

        assertEquals(forward, reverse)
        assertEquals(1, forward.size)
        assertEquals(false, forward.single().confirmed)
        assertEquals(500L, forward.single().updatedAtEpochMillis)
    }

    @Test
    fun newestConfirmedStockWinsOverNewerUncertainObservation() {
        val merged = mergeProgressionStocks(
            listOf(PlayerResourceStock("wood", 700L, true, 500L)),
            listOf(PlayerResourceStock("Bois", 900L, false, 900L))
        )

        assertEquals(700L, merged.single().quantity)
        assertEquals(true, merged.single().confirmed)
        assertEquals(500L, merged.single().updatedAtEpochMillis)
    }

    @Test
    fun confirmedStockLookupAcceptsLocalizedAliasesAndPrefersLatestConfirmedValue() {
        val profile = ProgressionPlayerProfile(
            profileId = "main",
            resourceStocks = listOf(
                PlayerResourceStock("Bois", 400L, true, 100L),
                PlayerResourceStock("wood", 650L, true, 200L),
                PlayerResourceStock("Holz", 999L, false, 300L)
            )
        )

        assertEquals(650L, profile.confirmedStock("Bois"))
        assertEquals(650L, profile.confirmedStock("WOOD"))
        assertNull(profile.confirmedStock("acier"))
    }

    @Test
    fun stockMergeWithNoNewObservationPreservesExistingConfirmedAndUnknownValues() {
        val existing = listOf(
            PlayerResourceStock("wood", 700L, true, 100L),
            PlayerResourceStock("steel", 250L, false, 110L)
        )

        val merged = mergeProgressionStocks(existing, emptyList()).associateBy { it.resourceId }
        assertEquals(700L, merged.getValue("wood").quantity)
        assertEquals(true, merged.getValue("wood").confirmed)
        assertEquals(250L, merged.getValue("steel").quantity)
        assertEquals(false, merged.getValue("steel").confirmed)
    }

    @Test
    fun canonicalResourceIdsNormalizeAllSixMainResourceFamilies() {
        val aliases = mapOf(
            "Nourriture (Food)" to "food",
            "Bois (Wood)" to "wood",
            "Acier (Steel)" to "steel",
            "Essence (Gasoline)" to "gasoline",
            "Cash / Or" to "gold",
            "Diamants (Gems)" to "diamonds"
        )

        aliases.forEach { (input, expected) ->
            assertEquals(input, expected, canonicalProgressionResourceId(input))
        }
    }
    @Test
    fun deletingObjectivePreservesExactlyOnePrimaryGoal() {
        val objectives = listOf(
            ProgressionObjective("first", ProgressionDomain.BUILDING, "gate", 8, false),
            ProgressionObjective("primary", ProgressionDomain.BUILDING, "warden_office", 20, true),
            ProgressionObjective("secondary", ProgressionDomain.HERO, "ada", 5, false)
        )

        val afterDeletingSecondary = removeProgressionObjective(objectives, "secondary")
        assertEquals(listOf("primary"), afterDeletingSecondary.filter { it.isPrimary }.map { it.id })

        val afterDeletingPrimary = removeProgressionObjective(objectives, "primary")
        assertEquals(listOf("first"), afterDeletingPrimary.filter { it.isPrimary }.map { it.id })

        val afterDeletingLast = removeProgressionObjective(afterDeletingPrimary, "secondary")
            .let { removeProgressionObjective(it, "first") }
        assertEquals(emptyList<ProgressionObjective>(), afterDeletingLast)
    }

    @Test
    fun deletingFromLegacyMultiplePrimaryObjectivesNormalizesToOne() {
        val objectives = listOf(
            ProgressionObjective("one", ProgressionDomain.BUILDING, "gate", 8, true),
            ProgressionObjective("two", ProgressionDomain.BUILDING, "lab", 10, true)
        )
        val remaining = removeProgressionObjective(objectives, "missing-id")
        assertEquals(listOf("one"), remaining.filter { it.isPrimary }.map { it.id })
    }

    @Test
    fun updatingExistingPrimaryGoalKeepsItPrimary() {
        val existing = listOf(
            ProgressionObjective("primary", ProgressionDomain.BUILDING, "warden_office", 20, true),
            ProgressionObjective("secondary", ProgressionDomain.HERO, "ada", 5, false)
        )
        val updated = upsertProgressionObjective(
            existing,
            ProgressionObjective("primary", ProgressionDomain.BUILDING, "warden_office", 22)
        )

        assertEquals(listOf("primary"), updated.filter { it.isPrimary }.map { it.id })
        assertEquals(22, updated.first { it.id == "primary" }.targetLevel)
    }

    @Test
    fun editingSecondLegacyPrimaryPreservesTheEditedGoalAsPrimary() {
        val existing = listOf(
            ProgressionObjective("legacy-one", ProgressionDomain.BUILDING, "gate", 8, true),
            ProgressionObjective("legacy-two", ProgressionDomain.BUILDING, "lab", 10, true)
        )

        val updated = upsertProgressionObjective(
            existing,
            ProgressionObjective("legacy-two", ProgressionDomain.BUILDING, "lab", 12)
        )

        assertEquals(listOf("legacy-two"), updated.filter { it.isPrimary }.map { it.id })
        assertEquals(12, updated.single { it.id == "legacy-two" }.targetLevel)
    }

    @Test
    fun updatingSecondaryGoalDoesNotStealPrimaryStatus() {
        val existing = listOf(
            ProgressionObjective("primary", ProgressionDomain.BUILDING, "warden_office", 20, true),
            ProgressionObjective("secondary", ProgressionDomain.HERO, "ada", 5, false)
        )
        val updated = upsertProgressionObjective(
            existing,
            ProgressionObjective("secondary", ProgressionDomain.HERO, "ada", 7)
        )

        assertEquals(listOf("primary"), updated.filter { it.isPrimary }.map { it.id })
        assertEquals(7, updated.first { it.id == "secondary" }.targetLevel)
    }

    @Test
    fun firstGoalBecomesPrimaryAndLegacyMultiplePrimaryGoalsAreNormalized() {
        val first = upsertProgressionObjective(
            emptyList(),
            ProgressionObjective("first", ProgressionDomain.BUILDING, "gate", 8)
        )
        assertEquals(listOf("first"), first.filter { it.isPrimary }.map { it.id })

        val normalized = upsertProgressionObjective(
            listOf(
                ProgressionObjective("one", ProgressionDomain.BUILDING, "gate", 8, true),
                ProgressionObjective("two", ProgressionDomain.HERO, "ada", 5, true)
            ),
            ProgressionObjective("three", ProgressionDomain.ROBOT, "robot-a", 3)
        )
        assertEquals(listOf("one"), normalized.filter { it.isPrimary }.map { it.id })
    }

    @Test
    fun canonicalResourceIdsDoNotMatchSimilarButUnknownNames() {
        assertEquals("seafood", canonicalProgressionResourceId("Seafood"))
        assertEquals("wooden", canonicalProgressionResourceId("Wooden"))
        assertEquals("diamonds", canonicalProgressionResourceId("Diamants"))
        assertEquals("food", canonicalProgressionResourceId("Food"))
        assertEquals("wood", canonicalProgressionResourceId("Wood"))
    }

    @Test
    fun canonicalResourceIdsSupportRussianChineseAndLocalizedLabels() {
        val aliases = mapOf(
            "Еда" to "food",
            "食物" to "food",
            "Дерево" to "wood",
            "木材" to "wood",
            "Сталь" to "steel",
            "钢材" to "steel",
            "Бензин" to "gasoline",
            "汽油" to "gasoline",
            "Наличные" to "gold",
            "现金" to "gold",
            "Bargeld" to "gold",
            "Nakit" to "gold",
            "Алмазы" to "diamonds",
            "钻石" to "diamonds",
            "Diamanten" to "diamonds",
            "Elmas" to "diamonds",
            "Diamanti" to "diamonds",
            "Contanti" to "gold",
            "Noyaux Forticlad" to "forticlad cores",
            "Forticlad Çekirdekleri" to "forticlad cores",
            "Ядра Forticlad" to "forticlad cores",
            "Forticlad 核心" to "forticlad cores",
            "Noyaux Forticlad avancés" to "advanced forticlad cores",
            "高级核心" to "advanced forticlad cores",
            "Gelişmiş Forticlad Çekirdekleri" to "advanced forticlad cores"
        )
        aliases.forEach { (input, expected) ->
            assertEquals(input, expected, canonicalProgressionResourceId(input))
        }
    }

    @Test
    fun canonicalResourceIdsNormalizeRobotEquipmentAndHeroMaterials() {
        val aliases = mapOf(
            "Prisoner Armor Data" to "prisoner armor data",
            "Données d'armure prisonnier" to "prisoner armor data",
            "Power Modules" to "power modules",
            "Modules de puissance" to "power modules",
            "Advanced Power Modules" to "advanced power modules",
            "Modules de puissance avancés" to "advanced power modules",
            "Core Chips" to "core chips",
            "Puces de noyau" to "core chips",
            "Equipment EXP" to "equipment exp",
            "EXP équipement" to "equipment exp",
            "Magnets" to "magnets",
            "Aimants" to "magnets",
            "Potential Coils" to "potential coils",
            "Bobines de potentiel" to "potential coils",
            "Precision Gears" to "precision gears",
            "Engrenages de précision" to "precision gears",
            "Hero Shards" to "hero shards",
            "Fragments de héros" to "hero shards",
            "Forticlad Cores" to "forticlad cores",
            "Advanced Forticlad Cores" to "advanced forticlad cores"
        )
        aliases.forEach { (input, expected) ->
            assertEquals(input, expected, canonicalProgressionResourceId(input))
        }
    }


    @Test
    fun buildingAliasesConnectOcrIdsToProgressionGoalIds() {
        assertEquals("warehouse", canonicalProgressionBuildingId("inventory"))
        assertEquals("warehouse", canonicalProgressionBuildingId("Entrepôt"))
        assertEquals("infirmary", canonicalProgressionBuildingId("medical_station"))
        assertEquals("communication_center", canonicalProgressionBuildingId("comms"))
        assertEquals("command_center", canonicalProgressionBuildingId("command_center"))
        assertEquals("gate", canonicalProgressionBuildingId("Porte"))
        assertEquals("kitchen", canonicalProgressionBuildingId("cuisine"))
        assertEquals("cell", canonicalProgressionBuildingId("cellule"))
        assertEquals("factory", canonicalProgressionBuildingId("usine"))
        // A generic barracks label must not be assigned to one troop type.
        assertEquals("barracks", canonicalProgressionBuildingId("barracks"))
    }

    @Test
    fun mergingBuildingObservationsNeverPromotesThemOrRewritesOtherIds() {
        val existing = listOf(
            ProgressionLevelRecord("ADA", 12, true, 100L),
            ProgressionLevelRecord("warden_office", 15, true, 200L)
        )
        val observed = listOf(
            ProgressionLevelRecord("warehouse", 9, true, 300L)
        )

        val merged = mergeProgressionLevelObservations(existing, observed)

        assertEquals("ADA", merged.first { it.itemId == "ADA" }.itemId)
        assertEquals(12, ProgressionPlayerProfile(profileId = "p", levels = merged).confirmedLevel("ADA"))
        assertEquals(15, ProgressionPlayerProfile(profileId = "p", levels = merged).confirmedBuildingLevel("warden_office"))
        assertEquals(false, merged.single { it.itemId == "warehouse" }.confirmed)
        assertNull(ProgressionPlayerProfile(profileId = "p", levels = merged).confirmedBuildingLevel("warehouse"))
    }

    @Test
    fun latestBuildingObservationIsSuggestedButRequiresExplicitConfirmation() {
        val merged = mergeProgressionLevelObservations(
            listOf(ProgressionLevelRecord("gate", 8, false, 100L)),
            listOf(ProgressionLevelRecord("porte", 9, false, 200L))
        )
        val profile = ProgressionPlayerProfile(profileId = "p", levels = merged)

        assertEquals(9, profile.latestBuildingObservation("gate")?.level)
        assertNull(profile.confirmedBuildingLevel("gate"))

        val confirmed = profile.copy(levels = profile.levels + ProgressionLevelRecord("gate", 9, true, 300L))
        assertEquals(9, confirmed.confirmedBuildingLevel("porte"))
    }

    @Test
    fun conflictingLatestBuildingObservationsRemainAmbiguous() {
        val profile = ProgressionPlayerProfile(
            profileId = "p",
            levels = listOf(
                ProgressionLevelRecord("warehouse", 8, false, 500L),
                ProgressionLevelRecord("inventory", 9, false, 500L)
            )
        )

        assertNull(profile.latestBuildingObservation("inventory"))
        assertNull(profile.confirmedBuildingLevel("warehouse"))
    }

    @Test
    fun newerUnconfirmedBuildingObservationDoesNotReplaceConfirmedLevel() {
        val profile = ProgressionPlayerProfile(
            profileId = "p",
            levels = listOf(
                ProgressionLevelRecord("gate", 8, true, 100L),
                ProgressionLevelRecord("porte", 11, false, 300L)
            )
        )

        assertEquals(8, profile.confirmedBuildingLevel("gate"))
        assertEquals(11, profile.latestBuildingObservation("gate")?.level)
    }

    @Test
    fun confirmedBuildingLevelDismissesOlderOcrSuggestion() {
        val profile = ProgressionPlayerProfile(
            profileId = "p",
            levels = listOf(
                ProgressionLevelRecord("gate", 8, false, 100L),
                ProgressionLevelRecord("gate", 8, true, 200L)
            )
        )

        assertEquals(8, profile.confirmedBuildingLevel("gate"))
        assertNull(profile.latestBuildingObservation("gate"))
    }

    @Test
    fun schemaOneProfilesMigrateToMixedModeWithoutLosingExistingValues() {
        val legacy = """{"schemaVersion":1,"profileId":"legacy-player","levels":[{"itemId":"warden_office","level":12,"confirmed":true,"updatedAtEpochMillis":100}],"resourceStocks":[{"resourceId":"wood","quantity":750,"confirmed":true,"updatedAtEpochMillis":110}],"updatedAtEpochMillis":120}"""

        val migrated = ProgressionProfileCodec.decodeOrNull(legacy, "legacy-player")

        assertNotNull(migrated)
        assertEquals(2, migrated?.schemaVersion)
        assertEquals(CalculatorDataMode.MIXED, migrated?.calculatorDataMode)
        assertEquals(12, migrated?.confirmedBuildingLevel("warden_office"))
        assertEquals(750L, migrated?.confirmedStock("wood"))
    }

    @Test
    fun schemaTwoPersistsSelectedModeAndRejectsUnsupportedFutureSchema() {
        val profile = ProgressionPlayerProfile(
            profileId = "player",
            calculatorDataMode = CalculatorDataMode.MANUAL
        )
        val restored = ProgressionProfileCodec.decodeOrNull(
            ProgressionProfileCodec.encode(profile), "player"
        )

        assertEquals(CalculatorDataMode.MANUAL, restored?.calculatorDataMode)
        assertNull(ProgressionProfileCodec.decodeOrNull(
            """{"schemaVersion":99,"profileId":"player"}""", "player"
        ))
    }

    @Test
    fun calculatorModeIsIsolatedPerProgressionProfile() {
        val manual = ProgressionPlayerProfile(
            profileId = "player-a",
            calculatorDataMode = CalculatorDataMode.MANUAL
        )
        val automatic = ProgressionPlayerProfile(
            profileId = "player-b",
            calculatorDataMode = CalculatorDataMode.AUTOMATIC
        )

        val restoredManual = ProgressionProfileCodec.decodeOrNull(
            ProgressionProfileCodec.encode(manual), "player-a"
        )
        val restoredAutomatic = ProgressionProfileCodec.decodeOrNull(
            ProgressionProfileCodec.encode(automatic), "player-b"
        )

        assertEquals(CalculatorDataMode.MANUAL, restoredManual?.calculatorDataMode)
        assertEquals(CalculatorDataMode.AUTOMATIC, restoredAutomatic?.calculatorDataMode)
        assertNull(ProgressionProfileCodec.decodeOrNull(
            ProgressionProfileCodec.encode(manual), "player-b"
        ))
    }

    @Test
    fun legacyConfirmedAndUnconfirmedValuesBecomeManualAndSuggestionObservations() {
        val legacy = """{"schemaVersion":1,"profileId":"legacy","levels":[{"itemId":"warehouse","level":11,"confirmed":true,"updatedAtEpochMillis":100},{"itemId":"gate","level":8,"confirmed":false,"updatedAtEpochMillis":110}],"resourceStocks":[{"resourceId":"wood","quantity":900,"confirmed":true,"updatedAtEpochMillis":120},{"resourceId":"steel","quantity":300,"confirmed":false,"updatedAtEpochMillis":130}]}"""
        val migrated = ProgressionProfileCodec.decodeOrNull(legacy, "legacy")!!

        assertEquals(11, migrated.confirmedLevel("warehouse"))
        assertNull(migrated.confirmedLevel("gate"))
        assertEquals(900L, migrated.confirmedStock("wood"))
        assertNull(migrated.confirmedStock("steel"))
        assertEquals(4, migrated.calculatorObservations.size)
        assertEquals(
            CalculatorValueSource.MANUAL_CONFIRMATION,
            migrated.calculatorObservations.first { it.fieldKey == "progression:level:warehouse" }.source
        )
        assertEquals(
            CalculatorValueSource.AUTOMATIC_UNCERTAIN,
            migrated.calculatorObservations.first { it.fieldKey == "progression:stock:steel" }.source
        )
    }

    @Test
    fun progressionConfirmedInputsRespectTheSelectedModeForNewObservations() {
        val initial = ProgressionPlayerProfile(profileId = "p")
        val key = "progression:stock:wood"
        val withCapture = initial.recordCalculatorObservation(
            CalculatorFieldObservation(
                key, "1200", CalculatorValueSource.AUTOMATIC_VALIDATED, 200L, 0.99f, false
            )
        )
        assertEquals(1200L, withCapture.confirmedStock("wood"))

        val manualOnly = withCapture.copy(calculatorDataMode = CalculatorDataMode.MANUAL)
        assertNull(manualOnly.confirmedStock("wood"))
        assertEquals(1200L, withCapture.copy(calculatorDataMode = CalculatorDataMode.AUTOMATIC).confirmedStock("wood"))
    }

    @Test
    fun addingRepeatedObservationDoesNotDuplicateHistory() {
        val observation = CalculatorFieldObservation(
            "progression:level:gate", "9", CalculatorValueSource.AUTOMATIC_VALIDATED, 500L, 0.9f, false
        )
        val profile = ProgressionPlayerProfile(profileId = "p")
            .recordCalculatorObservation(observation)
            .recordCalculatorObservation(observation)
        assertEquals(1, profile.calculatorObservations.size)
    }

    @Test
    fun automaticResourceCaptureIsNotPromotedToManualAndRespectsMode() {
        val captured = ProgressionPlayerProfile(profileId = "p")
            .recordResourceCapture("Bois", 1400L, uncertain = false, capturedAtEpochMillis = 500L)

        assertNull(captured.copy(calculatorDataMode = CalculatorDataMode.MANUAL).confirmedStock("wood"))
        assertEquals(1400L, captured.copy(calculatorDataMode = CalculatorDataMode.AUTOMATIC).confirmedStock("wood"))
        assertEquals(1400L, captured.copy(calculatorDataMode = CalculatorDataMode.MIXED).confirmedStock("wood"))
        assertEquals(false, captured.resourceStocks.any { it.confirmed })
    }

    @Test
    fun uncertainResourceCaptureNeverFeedsAnyCalculatorMode() {
        val captured = ProgressionPlayerProfile(profileId = "p")
            .recordResourceCapture("Acier", 800L, uncertain = true, capturedAtEpochMillis = 600L)

        CalculatorDataMode.values().forEach { mode ->
            assertNull(captured.copy(calculatorDataMode = mode).confirmedStock("steel"))
            assertTrue(captured.copy(calculatorDataMode = mode).calculatorResourceStocks().isEmpty())
        }
    }

    @Test
    fun calculatorResourceStockProjectionContainsOnlyModeEligibleValues() {
        val profile = ProgressionPlayerProfile(profileId = "p")
            .recordResourceCapture("Bois", 1400L, uncertain = false, capturedAtEpochMillis = 500L)
            .recordResourceCapture("Acier", 800L, uncertain = true, capturedAtEpochMillis = 600L)

        val active = profile.copy(calculatorDataMode = CalculatorDataMode.AUTOMATIC)
            .calculatorResourceStocks()
        assertEquals(1, active.size)
        assertEquals("wood", active.single().resourceId)
        assertEquals(1400L, active.single().quantity)
        assertTrue(active.single().confirmed)
    }

    @Test
    fun forticladManualInventoryOverrideSurvivesLaterAutomaticCaptureInMixedMode() {
        val manual = ProgressionPlayerProfile(profileId = "p")
            .recordManualResourceValue("forticlad cores", 75L, 100L)
        val laterCapture = manual.recordResourceCapture(
            "forticlad cores", 120L, uncertain = false, capturedAtEpochMillis = 200L
        )
        val mixed = laterCapture.copy(calculatorDataMode = CalculatorDataMode.MIXED)

        assertEquals(75L, mixed.confirmedStock("forticlad cores"))
        assertEquals(120L, laterCapture.copy(calculatorDataMode = CalculatorDataMode.AUTOMATIC)
            .confirmedStock("forticlad cores"))
        assertEquals(2, mixed.calculatorObservations.count {
            it.fieldKey == "progression:stock:forticlad cores"
        })
    }

    @Test
    fun manualForticladInventoryIsEligibleInManualAndAutomaticModes() {
        val profile = ProgressionPlayerProfile(profileId = "p")
            .recordManualResourceValue("advanced forticlad cores", 18L, 100L)

        CalculatorDataMode.values().forEach { mode ->
            assertEquals(18L, profile.copy(calculatorDataMode = mode)
                .confirmedStock("advanced forticlad cores"))
        }
    }
    @Test
    fun malformedPresentSchemaVersionIsRejectedInsteadOfTreatedAsLegacy() {
        val malformed = """{"schemaVersion":"2","profileId":"profile-main"}"""
        val result = ProgressionProfileCodec.decodeOrNull(malformed, "profile-main")
        assertNull(result)
    }

    @Test
    fun negativeCalculatorObservationsAreNeverReturnedAsConfirmedValues() {
        val profile = ProgressionPlayerProfile(
            profileId = "main",
            calculatorObservations = listOf(
                CalculatorFieldObservation("progression:level:warden_office", "-3", CalculatorValueSource.MANUAL_ENTRY, 100L),
                CalculatorFieldObservation("progression:stock:wood", "-500", CalculatorValueSource.MANUAL_ENTRY, 100L)
            )
        )
        assertNull(profile.confirmedLevel("warden_office"))
        assertNull(profile.confirmedStock("wood"))
    }

    @Test
    fun malformedCalculatorObservationNumbersAreNeverConfirmed() {
        val profile = ProgressionPlayerProfile(
            profileId = "main",
            calculatorObservations = listOf(
                CalculatorFieldObservation("progression:level:warden_office", "not-a-level", CalculatorValueSource.MANUAL_ENTRY, 100L),
                CalculatorFieldObservation("progression:stock:wood", "9223372036854775808", CalculatorValueSource.MANUAL_ENTRY, 100L)
            )
        )
        assertNull(profile.confirmedLevel("warden_office"))
        assertNull(profile.confirmedStock("wood"))
    }

    @Test
    fun rejectsNegativeProfileTimestampOnDecode() {
        val valid = ProgressionProfileCodec.encode(
            ProgressionPlayerProfile(profileId = "profile-main")
        )
        val malformed = valid.replace(
            "\"updatedAtEpochMillis\":0",
            "\"updatedAtEpochMillis\":-1"
        )
        assertNull(ProgressionProfileCodec.decodeOrNull(malformed, "profile-main"))
    }

    @Test
    fun rejectsNegativeLevelAndResourceTimestampsOnDecode() {
        val validLevel = ProgressionProfileCodec.encode(
            ProgressionPlayerProfile(
                profileId = "profile-main",
                levels = listOf(ProgressionLevelRecord("warden_office", 10, true, 1L))
            )
        )
        val validStock = ProgressionProfileCodec.encode(
            ProgressionPlayerProfile(
                profileId = "profile-main",
                resourceStocks = listOf(PlayerResourceStock("wood", 500L, true, 1L))
            )
        )

        assertNull(ProgressionProfileCodec.decodeOrNull(
            validLevel.replace("\"updatedAtEpochMillis\":1", "\"updatedAtEpochMillis\":-1"),
            "profile-main"
        ))
        assertNull(ProgressionProfileCodec.decodeOrNull(
            validStock.replace("\"updatedAtEpochMillis\":1", "\"updatedAtEpochMillis\":-1"),
            "profile-main"
        ))
    }

    @Test
    fun rejectsNegativeObjectiveCreationTimestampOnDecode() {
        val valid = ProgressionProfileCodec.encode(
            ProgressionPlayerProfile(
                profileId = "profile-main",
                objectives = listOf(
                    ProgressionObjective(
                        "goal-1", ProgressionDomain.BUILDING,
                        "warden_office", 10, createdAtEpochMillis = 1L
                    )
                )
            )
        )
        val malformed = valid.replace(
            "\"createdAtEpochMillis\":1",
            "\"createdAtEpochMillis\":-1"
        )
        assertNull(ProgressionProfileCodec.decodeOrNull(malformed, "profile-main"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun negativeManualResourceQuantityIsRejectedAtModelBoundary() {
        ProgressionPlayerProfile(profileId = "profile-main")
            .recordManualResourceValue("wood", -1L, 100L)
    }

    @Test(expected = IllegalArgumentException::class)
    fun negativeCapturedResourceQuantityIsRejectedAtModelBoundary() {
        ProgressionPlayerProfile(profileId = "profile-main")
            .recordResourceCapture("wood", -1L, uncertain = false, capturedAtEpochMillis = 100L)
    }

    @Test(expected = IllegalArgumentException::class)
    fun negativeForticladInventoryQuantityIsRejectedInsteadOfClampedToZero() {
        upsertForticladInventoryStocks(emptyList(), -1L, 0L, 100L)
    }

    @Test(expected = IllegalArgumentException::class)
    fun negativeForticladInventoryTimestampIsRejected() {
        upsertForticladInventoryStocks(emptyList(), 0L, 0L, -1L)
    }

    @Test
    fun punctuationOnlyResourceLabelsRemainNonBlankAndDoNotCrashStockMerge() {
        val rawId = "!!!"
        val canonical = canonicalProgressionResourceId(rawId)
        assertEquals("!!!", canonical)
        val merged = mergeProgressionStocks(
            emptyList(),
            listOf(PlayerResourceStock(rawId, 17L, true, 100L))
        )
        assertEquals(1, merged.size)
        assertEquals(canonical, merged.single().resourceId)
        assertEquals(17L, merged.single().quantity)
        assertTrue(merged.single().confirmed)
    }

    @Test
    fun unknownNonLatinResourceIdRemainsUsableWhenMergingStocks() {
        val resourceId = canonicalProgressionResourceId("晶体碎片")
        assertTrue(resourceId.isNotBlank())
        val merged = mergeProgressionStocks(
            emptyList(),
            listOf(PlayerResourceStock("晶体碎片", 42L, true, 100L))
        )
        assertEquals(1, merged.size)
        assertEquals(resourceId, merged.single().resourceId)
        assertEquals(42L, merged.single().quantity)
        assertTrue(merged.single().confirmed)
    }

    @Test(expected = IllegalArgumentException::class)
    fun negativeProfileTimestampIsRejectedAtModelBoundary() {
        ProgressionPlayerProfile(
            profileId = "profile-main",
            updatedAtEpochMillis = -1L
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun negativeObjectiveTimestampIsRejectedAtModelBoundary() {
        ProgressionObjective(
            id = "objective-invalid-time",
            domain = ProgressionDomain.BUILDING,
            targetId = "wardens_office",
            targetLevel = 2,
            createdAtEpochMillis = -1L
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun negativeLevelTimestampIsRejectedAtModelBoundary() {
        ProgressionLevelRecord(
            itemId = "wardens_office",
            level = 2,
            confirmed = true,
            updatedAtEpochMillis = -1L
        )
    }


    @Test
    fun primaryObjectiveReturnsNullWhenLegacyProfileHasMultiplePrimaryObjectives() {
        val profile = ProgressionPlayerProfile(
            profileId = "p",
            objectives = listOf(
                ProgressionObjective("first", ProgressionDomain.BUILDING, "lab", 5, isPrimary = true),
                ProgressionObjective("second", ProgressionDomain.BUILDING, "gate", 4, isPrimary = true)
            )
        )
        assertNull(profile.primaryObjective)
    }

    @Test
    fun primaryObjectiveUsesTheOnlyObjectiveWhenNoPrimaryIsMarked() {
        val only = ProgressionObjective("only", ProgressionDomain.BUILDING, "lab", 5)
        assertEquals(only, ProgressionPlayerProfile(profileId = "p", objectives = listOf(only)).primaryObjective)
    }

    @Test
    fun calculatorObjectiveSelectionDoesNotGuessWhenSeveralCandidatesExist() {
        val first = ProgressionObjective("first", ProgressionDomain.BUILDING, "lab", 5)
        val second = ProgressionObjective("second", ProgressionDomain.BUILDING, "gate", 4)
        assertNull(selectUnambiguousPrimaryOrSingleObjective(listOf(first, second)))
    }

    @Test
    fun calculatorObjectiveSelectionPrefersOneExplicitPrimaryCandidate() {
        val first = ProgressionObjective("first", ProgressionDomain.BUILDING, "lab", 5)
        val primary = ProgressionObjective("primary", ProgressionDomain.BUILDING, "gate", 4, isPrimary = true)
        assertEquals(primary, selectUnambiguousPrimaryOrSingleObjective(listOf(first, primary)))
    }

    @Test
    fun calculatorObjectiveSelectionUsesSoleCandidateAsFallback() {
        val only = ProgressionObjective("only", ProgressionDomain.BUILDING, "lab", 5)
        assertEquals(only, selectUnambiguousPrimaryOrSingleObjective(listOf(only)))
    }

    @Test
    fun calculatorObjectiveSelectionRejectsMultiplePrimaryCandidates() {
        val first = ProgressionObjective("first", ProgressionDomain.BUILDING, "lab", 5, isPrimary = true)
        val second = ProgressionObjective("second", ProgressionDomain.BUILDING, "gate", 4, isPrimary = true)
        assertNull(selectUnambiguousPrimaryOrSingleObjective(listOf(first, second)))
    }

    @Test
    fun calculatorStockTimestampComesFromResolvedObservationNotNewerUncertainDuplicate() {
        val profile = ProgressionPlayerProfile(
            profileId = "profile-main",
            calculatorObservations = listOf(
                CalculatorFieldObservation(
                    fieldKey = "progression:stock:food",
                    value = "1200",
                    source = CalculatorValueSource.MANUAL_ENTRY,
                    updatedAtEpochMillis = 1_000L,
                    confidence = 1f,
                    manualOverride = true
                ),
                CalculatorFieldObservation(
                    fieldKey = "progression:stock:food",
                    value = "1200",
                    source = CalculatorValueSource.AUTOMATIC_UNCERTAIN,
                    updatedAtEpochMillis = 5_000L,
                    confidence = null,
                    manualOverride = false
                )
            ),
            calculatorDataMode = CalculatorDataMode.MIXED
        )

        val stock = profile.calculatorResourceStocks().single()

        assertEquals(1_200L, stock.quantity)
        assertTrue(stock.confirmed)
        assertEquals(1_000L, stock.updatedAtEpochMillis)
    }

    @Test
    fun punctuationOnlyBuildingLabelsRemainNonBlankWhenMergingLevelObservations() {
        val rawId = "!!!"
        assertEquals("!!!", canonicalProgressionBuildingId(rawId))

        val merged = mergeProgressionLevelObservations(
            emptyList(),
            listOf(ProgressionLevelRecord(rawId, 7, true, 100L))
        )

        assertEquals(1, merged.size)
        assertEquals("!!!", merged.single().itemId)
        assertEquals(7, merged.single().level)
        assertEquals(false, merged.single().confirmed)
        assertEquals(100L, merged.single().updatedAtEpochMillis)
        assertEquals("", canonicalProgressionBuildingId("   "))
    }

    @Test
    fun blankBuildingOcrLabelsAreRejectedAtModelBoundaryWithoutDiscardingValidObservations() {
        val existing = listOf(ProgressionLevelRecord("gate", 8, true, 50L))
        // ProgressionLevelRecord rejects blank identifiers before merge can receive
        // them; verify that boundary and that valid OCR rows still merge normally.
        assertTrue(runCatching { ProgressionLevelRecord("   ", 99, true, 100L) }.isFailure)
        val observed = listOf(ProgressionLevelRecord("warehouse", 12, true, 110L))

        val merged = mergeProgressionLevelObservations(existing, observed)

        assertEquals(2, merged.size)
        assertEquals(8, merged.single { it.itemId == "gate" }.level)
        assertEquals(false, merged.single { it.itemId == "warehouse" }.confirmed)
        assertEquals(12, merged.single { it.itemId == "warehouse" }.level)
        assertEquals(110L, merged.single { it.itemId == "warehouse" }.updatedAtEpochMillis)
    }

    @Test
    fun localizedResourceSuffixInImportedObservationResolvesToCanonicalStock() {
        val profile = ProgressionPlayerProfile(
            profileId = "profile-main",
            calculatorObservations = listOf(
                CalculatorFieldObservation(
                    fieldKey = "progression:stock:Bois",
                    value = "875",
                    source = CalculatorValueSource.AUTOMATIC_VALIDATED,
                    updatedAtEpochMillis = 250L,
                    confidence = 0.95f,
                    manualOverride = false
                )
            )
        )

        assertEquals(875L, profile.confirmedStock("wood"))
        assertEquals(875L, profile.confirmedStock("Bois"))
        assertEquals(
            PlayerResourceStock("wood", 875L, true, 250L),
            profile.calculatorResourceStocks().single()
        )
    }

    @Test
    fun calculatorStockExportIndexesLargeObservationHistoryAndKeepsCanonicalResources() {
        val observations = (0 until 2_000).map { index ->
            CalculatorFieldObservation(
                fieldKey = "progression:stock:custom-resource-$index",
                value = (index + 10L).toString(),
                source = CalculatorValueSource.AUTOMATIC_VALIDATED,
                updatedAtEpochMillis = index.toLong(),
                confidence = 0.95f,
                manualOverride = false
            )
        }
        val profile = ProgressionPlayerProfile(
            profileId = "profile-main",
            calculatorObservations = observations
        )

        val stocks = profile.calculatorResourceStocks()

        assertEquals(2_000, stocks.size)
        // The export is sorted by canonical resource ID (lexicographically), not by
        // the numeric suffix embedded in these synthetic test IDs.
        assertEquals(
            PlayerResourceStock("custom resource 0", 10L, true, 0L),
            stocks.single { it.resourceId == "custom resource 0" }
        )
        assertEquals(
            PlayerResourceStock("custom resource 1999", 2_009L, true, 1_999L),
            stocks.single { it.resourceId == "custom resource 1999" }
        )
    }

    @Test
    fun canonicalizesSimplifiedAndTraditionalChineseResourceAliases() {
        assertEquals("food", canonicalProgressionResourceId("粮食"))
        assertEquals("food", canonicalProgressionResourceId("食物"))
        assertEquals("wood", canonicalProgressionResourceId("木材"))
        assertEquals("steel", canonicalProgressionResourceId("钢材"))
        assertEquals("steel", canonicalProgressionResourceId("鋼材"))
        assertEquals("gasoline", canonicalProgressionResourceId("汽油"))
        assertEquals("diamonds", canonicalProgressionResourceId("钻石"))
        assertEquals("diamonds", canonicalProgressionResourceId("鑽石"))
        assertEquals("gold", canonicalProgressionResourceId("黄金"))
        assertEquals("gold", canonicalProgressionResourceId("黃金"))
    }

    @Test
    fun manualLevelEntryUpdatesCalculatorHistoryWithoutDiscardingOlderObservations() {
        val initial = ProgressionPlayerProfile(
            profileId = "main",
            calculatorObservations = listOf(
                CalculatorFieldObservation(
                    fieldKey = "progression:level:warden_office",
                    value = "12",
                    source = CalculatorValueSource.AUTOMATIC_VALIDATED,
                    updatedAtEpochMillis = 100L,
                    confidence = 0.95f,
                    manualOverride = false
                )
            )
        )

        val updated = initial.recordManualLevelValue("warden_office", 15, 200L)

        assertEquals(15, updated.confirmedLevel("warden_office"))
        assertEquals(15, updated.confirmedBuildingLevel("warden_office"))
        assertTrue(updated.calculatorObservations.any {
            it.value == "12" && it.updatedAtEpochMillis == 100L
        })
        assertTrue(updated.calculatorObservations.any {
            it.fieldKey == "progression:level:warden_office" &&
                it.value == "15" &&
                it.source == CalculatorValueSource.MANUAL_CONFIRMATION &&
                it.manualOverride
        })
        assertEquals(15, updated.levels.single { it.itemId == "warden_office" }.level)
    }


    @Test
    fun explicitPrimarySelectionMarksOnlyTheChosenGoalAndRejectsUnknownIds() {
        val goals = listOf(
            ProgressionObjective("goal-a", ProgressionDomain.BUILDING, "warden_office", 12, true),
            ProgressionObjective("goal-b", ProgressionDomain.RESEARCH, "main_lab", 8, false),
            ProgressionObjective("goal-c", ProgressionDomain.HERO, "ada", 5, false)
        )

        val selected = selectPrimaryProgressionObjective(goals, "goal-c")

        assertEquals(listOf("goal-c"), selected.filter { it.isPrimary }.map { it.id })
        assertEquals("goal-c", selectUnambiguousPrimaryOrSingleObjective(selected)?.id)
        assertEquals(goals.map { it.id }, selected.map { it.id })
        assertTrue(runCatching {
            selectPrimaryProgressionObjective(selected, "missing-goal")
        }.isFailure)
        assertEquals(listOf("goal-c"), selected.filter { it.isPrimary }.map { it.id })
    }

    @Test
    fun explicitlySelectedPrimaryGoalSurvivesProfileCodecRoundTrip() {
        val profile = ProgressionPlayerProfile(
            profileId = "main",
            objectives = selectPrimaryProgressionObjective(
                listOf(
                    ProgressionObjective("goal-a", ProgressionDomain.BUILDING, "warden_office", 12),
                    ProgressionObjective("goal-b", ProgressionDomain.RESEARCH, "main_lab", 8)
                ),
                "goal-b"
            )
        )

        val restored = ProgressionProfileCodec.decodeOrNull(
            ProgressionProfileCodec.encode(profile), "main"
        )!!

        assertEquals("goal-b", restored.primaryObjective?.id)
        assertEquals(listOf("goal-b"), restored.objectives.filter { it.isPrimary }.map { it.id })
    }
}

package com.landsofjail.assistant.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgressionCatalogTest {
    @Test
    fun laboratoryCatalogContainsEveryLevelFromTwoToThirtyInOrder() {
        val rows = ProgressionCatalog.labBuilding

        assertEquals(29, rows.size)
        assertEquals((2..30).toList(), rows.map { it.step.toLevel })
        assertTrue(rows.all { it.step.fromLevel == it.step.toLevel - 1 })
        assertTrue(rows.all { it.step.itemName == "Laboratory" })
    }

    @Test
    fun everyLaboratoryCostHasSourceDateAndCommunityConfidence() {
        ProgressionCatalog.labBuilding.forEach { row ->
            assertEquals(ProgressionCatalog.LAB_BUILDING_SOURCE, row.sourceUrl)
            assertEquals(ProgressionCatalog.SOURCE_CHECKED_ON, row.checkedOn)
            assertTrue(row.prerequisiteNotes.isNotEmpty())
            assertTrue(row.step.costs.isNotEmpty())
            assertTrue(row.step.costs.all {
                it.confidence == CostConfidence.COMMUNITY_REFERENCE &&
                    it.sourceUrl == ProgressionCatalog.LAB_BUILDING_SOURCE
            })
            assertFalse(row.step.costs.any {
                it.confidence == CostConfidence.VERIFIED_IN_GAME
            })
        }
    }

    @Test
    fun knownLabRangeTotalsOnlyItsPublishedCostsAndBaseTimes() {
        val firstFiveLevels = ProgressionCatalog.labBuilding
            .filter { it.step.toLevel in 2..6 }
            .map { it.step }
        val plan = ProgressionCoach.calculate(firstFiveLevels, emptyList())

        assertEquals(53_800L, plan.requirements.single { it.resourceId == "wood" }.required)
        assertEquals(10_400L, plan.requirements.single { it.resourceId == "steel" }.required)
        assertEquals(1_750L, plan.requirements.single { it.resourceId == "gasoline" }.required)
        assertEquals(999L, plan.totalKnownDurationSeconds)
        assertTrue(plan.unknownStepIds.isEmpty())
    }

    @Test
    fun laboratoryPrerequisiteNotesAreNotMisrepresentedAsCalculatedSteps() {
        val levelTen = ProgressionCatalog.labBuilding.single { it.step.toLevel == 10 }

        assertEquals(listOf("Warden's Office Lv.10"), levelTen.prerequisiteNotes)
        assertTrue(levelTen.step.prerequisites.isEmpty())
    }
    @Test
    fun gateCatalogContainsOnlyPreciselyPublishedLevelsTwoToSeven() {
        val rows = ProgressionCatalog.gateBuilding

        assertEquals((2..7).toList(), rows.map { it.step.toLevel })
        assertTrue(rows.all { it.step.fromLevel == it.step.toLevel - 1 })
        assertTrue(rows.all { it.step.itemName == "Gate" })
        assertTrue(rows.all { it.step.dataComplete })
        assertTrue(rows.all { it.sourceUrl == ProgressionCatalog.GATE_SOURCE })
        assertTrue(rows.all { it.checkedOn == ProgressionCatalog.SOURCE_CHECKED_ON })
        assertTrue(rows.all { it.prerequisiteNotes.isNotEmpty() })
        assertTrue(rows.all { row ->
            row.step.costs.isNotEmpty() && row.step.costs.all {
                it.confidence == CostConfidence.COMMUNITY_REFERENCE &&
                    it.sourceUrl == ProgressionCatalog.GATE_SOURCE
            }
        })
    }

    @Test
    fun gateLevelThreeHasPublishedCostsAndBaseDuration() {
        val levelThree = ProgressionCatalog.gateBuilding.single { it.step.toLevel == 3 }.step

        assertEquals(1_290L, levelThree.durationSeconds)
        assertEquals(180_000L, levelThree.costs.single { it.resourceId == "wood" }.quantity)
        assertEquals(36_000L, levelThree.costs.single { it.resourceId == "steel" }.quantity)
        assertEquals(9_000L, levelThree.costs.single { it.resourceId == "gasoline" }.quantity)
    }

    @Test
    fun gateHigherLevelsAreNotEstimatedFromRoundedWikiAmounts() {
        assertTrue(ProgressionCatalog.gateBuilding.none { it.step.toLevel > 7 })
    }


    @Test
    fun fiveAdditionalBuildingCatalogsContainOnlyPublishedExactEarlyLevels() {
        val catalogs = listOf(
            ProgressionCatalog.kitchenBuilding to ProgressionCatalog.KITCHEN_SOURCE,
            ProgressionCatalog.cellBuilding to ProgressionCatalog.CELL_SOURCE,
            ProgressionCatalog.factoryBuilding to ProgressionCatalog.FACTORY_SOURCE,
            ProgressionCatalog.utilityRoomBuilding to ProgressionCatalog.UTILITY_ROOM_SOURCE,
            ProgressionCatalog.guardRoomBuilding to ProgressionCatalog.GUARD_ROOM_SOURCE
        )

        catalogs.forEach { (rows, source) ->
            assertEquals((2..6).toList(), rows.map { it.step.toLevel })
            assertTrue(rows.all { it.step.fromLevel == it.step.toLevel - 1 })
            assertTrue(rows.all { it.step.costs.size == 1 })
            assertTrue(rows.all { it.step.costs.single().resourceId == "gold" })
            assertTrue(rows.all { it.step.costs.single().confidence == CostConfidence.COMMUNITY_REFERENCE })
            assertTrue(rows.all { it.step.costs.single().sourceUrl == source })
            assertTrue(rows.all { it.sourceUrl == source && it.checkedOn == ProgressionCatalog.SOURCE_CHECKED_ON })
            assertTrue(rows.all { it.prerequisiteNotes.isNotEmpty() && it.step.durationSeconds != null })
        }
    }

    @Test
    fun cashOnlyBuildingCatalogsDoNotInventRoundedHigherLevelCosts() {
        val catalogs = listOf(
            ProgressionCatalog.kitchenBuilding,
            ProgressionCatalog.cellBuilding,
            ProgressionCatalog.factoryBuilding,
            ProgressionCatalog.utilityRoomBuilding,
            ProgressionCatalog.guardRoomBuilding
        )
        assertTrue(catalogs.all { rows -> rows.none { it.step.toLevel > 6 } })
    }


    @Test
    fun inventoryCatalogContainsOnlyExactSourcedLevelsTwoToSeven() {
        val rows = ProgressionCatalog.inventoryBuilding
        assertEquals((2..7).toList(), rows.map { it.step.toLevel })
        assertTrue(rows.all { it.step.fromLevel == it.step.toLevel - 1 })
        assertTrue(rows.all { it.step.itemName == "Inventory" })
        assertTrue(rows.all { it.sourceUrl == ProgressionCatalog.INVENTORY_SOURCE })
        assertTrue(rows.all { it.checkedOn == ProgressionCatalog.SOURCE_CHECKED_ON })
        assertTrue(rows.all { it.prerequisiteNotes == listOf("Warden's Office Lv.9") })
        assertTrue(rows.all { it.step.durationSeconds != null && it.step.costs.isNotEmpty() })
        assertTrue(rows.all { row -> row.step.costs.all {
            it.confidence == CostConfidence.COMMUNITY_REFERENCE &&
                it.sourceUrl == ProgressionCatalog.INVENTORY_SOURCE
        } })
        val levelFour = rows.single { it.step.toLevel == 4 }.step.costs.associate { it.resourceId to it.quantity }
        assertEquals(mapOf("wood" to 2_000L, "steel" to 400L), levelFour)
        assertTrue(rows.none { it.step.toLevel > 7 })
    }


    @Test
    fun laundryCatalogPreservesItsNonLinearWardenOfficePrerequisites() {
        val rows = ProgressionCatalog.laundryBuilding
        assertEquals((2..7).toList(), rows.map { it.step.toLevel })
        assertEquals(listOf(5, 5, 5, 5, 6, 7), rows.map {
            it.prerequisiteNotes.single().substringAfter("Lv.").toInt()
        })
        assertEquals(listOf(113L, 136L, 163L, 733L, 1_834L, 3_667L),
            rows.map { it.step.costs.single().quantity })
        assertEquals(listOf(7L, 12L, 20L, 80L, 152L, 293L),
            rows.map { it.step.durationSeconds })
        assertTrue(rows.all { it.step.costs.single().resourceId == "gold" })
        assertTrue(rows.all { it.sourceUrl == ProgressionCatalog.LAUNDRY_SOURCE })
        assertTrue(rows.all { it.checkedOn == ProgressionCatalog.SOURCE_CHECKED_ON })
        assertTrue(rows.none { it.step.toLevel > 7 })
    }


    @Test
    fun playgroundCatalogStopsBeforeRoundedCashValues() {
        val rows = ProgressionCatalog.playgroundBuilding
        assertEquals((2..6).toList(), rows.map { it.step.toLevel })
        assertEquals(listOf(319L, 383L, 459L, 2_067L, 5_167L),
            rows.map { it.step.costs.single().quantity })
        assertEquals(listOf(20L, 33L, 57L, 226L, 428L),
            rows.map { it.step.durationSeconds })
        assertEquals((2..6).toList(), rows.map {
            it.prerequisiteNotes.single().substringAfter("Lv.").toInt()
        })
        assertTrue(rows.all { it.step.costs.single().resourceId == "gold" })
        assertTrue(rows.all { it.sourceUrl == ProgressionCatalog.PLAYGROUND_SOURCE })
        assertTrue(rows.all { it.checkedOn == ProgressionCatalog.SOURCE_CHECKED_ON })
        assertTrue(rows.none { it.step.toLevel > 6 })
    }


    @Test
    fun showerRoomCatalogContainsExactCashCostsThroughLevelTen() {
        val rows = ProgressionCatalog.showerRoomBuilding
        assertEquals((2..10).toList(), rows.map { it.step.toLevel })
        assertEquals(listOf(174L, 208L, 250L, 1_125L, 2_813L, 5_626L, 18_600L, 22_300L, 26_700L),
            rows.map { it.step.costs.single().quantity })
        assertEquals(listOf(11L, 18L, 31L, 123L, 233L, 450L, 640L, 883L, 1_104L),
            rows.map { it.step.durationSeconds })
        assertEquals((2..10).toList(), rows.map {
            it.prerequisiteNotes.single().substringAfter("Lv.").toInt()
        })
        assertTrue(rows.all { it.step.costs.single().resourceId == "gold" })
        assertTrue(rows.all { it.sourceUrl == ProgressionCatalog.SHOWER_ROOM_SOURCE })
        assertTrue(rows.all { it.checkedOn == ProgressionCatalog.SOURCE_CHECKED_ON })
        assertTrue(rows.none { it.step.toLevel > 10 })
    }

    @Test
    fun wardensOfficeCatalogHasContinuousLevelsAndExplicitCommunityProvenance() {
        val rows = ProgressionCatalog.wardensOffice

        assertEquals((2..30).toList(), rows.map { it.step.toLevel })
        assertTrue(rows.all { it.step.fromLevel == it.step.toLevel - 1 })
        assertTrue(rows.all { it.step.itemName == "Warden's Office" })
        assertTrue(rows.all { it.sourceUrl == ProgressionCatalog.WARDENS_OFFICE_SOURCE })
        assertTrue(rows.all { it.checkedOn == ProgressionCatalog.SOURCE_CHECKED_ON })
        assertTrue(rows.all { it.sourceLabel.isNotBlank() && it.prerequisiteNotes.isNotEmpty() })
        assertTrue(rows.all { row ->
            row.step.costs.isNotEmpty() && row.step.costs.all {
                it.confidence == CostConfidence.COMMUNITY_REFERENCE &&
                    it.sourceUrl == ProgressionCatalog.WARDENS_OFFICE_SOURCE
            }
        })
        assertFalse(rows.any { row ->
            row.step.costs.any { it.confidence == CostConfidence.VERIFIED_IN_GAME }
        })
    }

    @Test
    fun wardensOfficeForticladLevelsAreNotSilentlyIncludedInStandardCatalog() {
        assertEquals(29, ProgressionCatalog.wardensOffice.size)
        assertTrue(ProgressionCatalog.wardensOffice.none { it.step.toLevel > 30 })
    }


    @Test
    fun everyPublishedCatalogRowHasUniqueIdentityValidAmountsAndTraceableProvenance() {
        val catalogs = listOf(
            ProgressionCatalog.labBuilding,
            ProgressionCatalog.wardensOffice,
            ProgressionCatalog.kitchenBuilding,
            ProgressionCatalog.cellBuilding,
            ProgressionCatalog.factoryBuilding,
            ProgressionCatalog.utilityRoomBuilding,
            ProgressionCatalog.guardRoomBuilding,
            ProgressionCatalog.showerRoomBuilding,
            ProgressionCatalog.playgroundBuilding,
            ProgressionCatalog.laundryBuilding,
            ProgressionCatalog.inventoryBuilding,
            ProgressionCatalog.gateBuilding
        )
        val rows = catalogs.flatten()

        assertTrue(rows.isNotEmpty())
        assertEquals(rows.size, rows.map { it.step.id }.toSet().size)
        rows.forEach { row ->
            assertTrue(row.step.id.isNotBlank())
            assertTrue(row.step.itemName.isNotBlank())
            assertTrue(row.step.fromLevel >= 0)
            assertTrue(row.step.toLevel > row.step.fromLevel)
            assertTrue(row.sourceLabel.isNotBlank())
            assertTrue(row.checkedOn.matches(Regex("\\d{4}-\\d{2}-\\d{2}")))
            assertTrue(isSafeProgressionSourceUrl(row.sourceUrl))
            assertEquals(row.sourceUrl, row.step.costs.mapNotNull { it.sourceUrl }.distinct().singleOrNull())
            assertTrue(row.step.durationSeconds == null || row.step.durationSeconds > 0L)
            assertTrue(row.step.costs.isNotEmpty())
            assertTrue(row.step.costs.all { cost ->
                cost.resourceId.isNotBlank() &&
                    cost.quantity > 0L &&
                    cost.sourceUrl == row.sourceUrl &&
                    cost.confidence == CostConfidence.COMMUNITY_REFERENCE
            })
        }
    }

    @Test
    fun explicitCatalogPrerequisiteNotesExposeStructuredBuildingAndMinimumLevel() {
        val labLevelTen = ProgressionCatalog.labBuilding.single { it.step.toLevel == 10 }
        assertEquals(
            listOf(ProgressionCatalogPrerequisite("warden_office", 10)),
            labLevelTen.structuredPrerequisites
        )

        val officeLevelSix = ProgressionCatalog.wardensOffice.single { it.step.toLevel == 6 }
        assertEquals(
            listOf(
                ProgressionCatalogPrerequisite("supply_center", 1),
                ProgressionCatalogPrerequisite("shower_room_1", 5)
            ),
            officeLevelSix.structuredPrerequisites
        )
    }

    @Test
    fun malformedOrUnrecognizedPrerequisiteNotesAreNotInvented() {
        assertEquals(null, parseProgressionCatalogPrerequisite("Warden's Office"))
        assertEquals(null, parseProgressionCatalogPrerequisite("Warden's Office Lv.0"))
        assertEquals(null, parseProgressionCatalogPrerequisite("Lv.8"))
        assertEquals(
            ProgressionCatalogPrerequisite("cell_3", 3),
            parseProgressionCatalogPrerequisite("Cell 3 Lv.3")
        )
    }

    @Test
    fun catalogStepsAreBlockedUntilEveryPrerequisiteIsConfirmedAndCostsAreExcluded() {
        val row = ProgressionCatalog.labBuilding.single { it.step.toLevel == 10 }
        val missingProfile = ProgressionPlayerProfile(profileId = "missing-prerequisite")
        val gated = gateCatalogStepsByProfile(listOf(row), missingProfile)
        val plan = ProgressionCoach.calculate(gated, emptyList())

        assertTrue(row.step.id in plan.blockedStepIds)
        assertTrue(plan.requirements.isEmpty())
        assertEquals(null, plan.totalKnownDurationSeconds)

        val satisfiedProfile = ProgressionPlayerProfile(
            profileId = "satisfied-prerequisite",
            levels = listOf(ProgressionLevelRecord("Warden's Office", 10, true, 100L))
        )
        val readyPlan = ProgressionCoach.calculate(
            gateCatalogStepsByProfile(listOf(row), satisfiedProfile), emptyList()
        )
        assertTrue(row.step.id !in readyPlan.blockedStepIds)
        assertEquals(row.step.costs.sumOf { it.quantity }, readyPlan.requirements.sumOf { it.required })
        assertEquals(row.step.durationSeconds, readyPlan.totalKnownDurationSeconds)
    }

    @Test
    fun objectiveTargetLevelAloneDoesNotSatisfyAnotherBuildingsPrerequisite() {
        val labLevelTen = ProgressionCatalog.labBuilding.single { it.step.toLevel == 10 }
        val profile = ProgressionPlayerProfile(
            profileId = "objective-is-not-confirmation",
            objectives = listOf(
                ProgressionObjective(
                    id = "planned-office-level-ten",
                    domain = ProgressionDomain.BUILDING,
                    targetId = "warden_office",
                    targetLevel = 10
                )
            )
        )

        val check = evaluateProgressionPrerequisites(
            labLevelTen.structuredPrerequisites,
            profile
        ).single()

        assertEquals(ProgressionPrerequisiteState.UNKNOWN, check.state)
        assertEquals(null, check.confirmedLevel)
        assertTrue(labLevelTen.step.id in ProgressionCoach.calculate(
            gateCatalogStepsByProfile(listOf(labLevelTen), profile),
            emptyList()
        ).blockedStepIds)
    }

    @Test
    fun crossBuildingStepInSamePlanDoesNotSatisfyConfirmedCataloguePrerequisite() {
        val labLevelTen = ProgressionCatalog.labBuilding.single { it.step.toLevel == 10 }
        val officeLevelTen = ProgressionCatalog.wardensOffice.single { it.step.toLevel == 10 }
        val profile = ProgressionPlayerProfile(profileId = "cross-building-plan-only")

        // Merely planning the Warden's Office upgrade is not proof that the
        // player has already reached the required level.
        val gatedLab = gateCatalogStepsByProfile(listOf(labLevelTen), profile)
        val plan = ProgressionCoach.calculate(gatedLab + officeLevelTen.step, emptyList())

        assertTrue(labLevelTen.step.id in plan.blockedStepIds)
        assertTrue(labLevelTen.step.id in plan.unknownStepIds)
        assertFalse(officeLevelTen.step.id in plan.blockedStepIds)
        assertTrue(plan.requirements.any { requirement ->
            requirement.resourceId == "wood" && requirement.required > 0L
        })
        assertEquals(null, plan.totalKnownDurationSeconds)
    }

    @Test
    fun blockedCataloguePrerequisiteAlsoBlocksEveryDownstreamStepAndCost() {
        val row = ProgressionCatalog.labBuilding.single { it.step.toLevel == 10 }
        val downstream = ProgressionStep(
            id = "lab-follow-up",
            domain = ProgressionDomain.BUILDING,
            itemName = "Lab follow-up",
            fromLevel = 10,
            toLevel = 11,
            costs = listOf(ResourceCost("wood", 500L, CostConfidence.COMMUNITY_REFERENCE)),
            prerequisites = listOf(row.step.id),
            durationSeconds = 60L
        )
        val profile = ProgressionPlayerProfile(profileId = "downstream-gate")
        val plan = ProgressionCoach.calculate(
            gateCatalogStepsByProfile(listOf(row), profile) + downstream,
            emptyList()
        )

        assertTrue(row.step.id in plan.blockedStepIds)
        assertTrue(downstream.id in plan.blockedStepIds)
        assertTrue(row.step.id in plan.unknownStepIds)
        assertTrue(downstream.id in plan.unknownStepIds)
        assertTrue(plan.requirements.isEmpty())
        assertEquals(null, plan.totalKnownDurationSeconds)
    }

    @Test
    fun unparsedCataloguePrerequisiteFailsClosedInsteadOfBeingIgnored() {
        val original = ProgressionCatalog.labBuilding.single { it.step.toLevel == 10 }
        val row = original.copy(prerequisiteNotes = original.prerequisiteNotes + "Special condition")
        val gated = gateCatalogStepsByProfile(
            listOf(row),
            ProgressionPlayerProfile(
                profileId = "known-level",
                levels = listOf(ProgressionLevelRecord("Warden's Office", 10, true, 100L))
            )
        )
        val plan = ProgressionCoach.calculate(gated, emptyList())

        assertTrue(row.step.id in plan.blockedStepIds)
        assertTrue(plan.requirements.isEmpty())
    }

    @Test
    fun laboratoryAliasesResolveToTheSameConfirmedBuildingLevel() {
        assertEquals("lab", canonicalProgressionBuildingId("Lab"))
        assertEquals("lab", canonicalProgressionBuildingId("Laboratory"))
        val profile = ProgressionPlayerProfile(
            profileId = "lab-alias",
            levels = listOf(ProgressionLevelRecord("Laboratory", 4, true, 10L))
        )
        assertEquals(4, profile.confirmedLevel("lab"))
    }

    @Test
    fun prerequisitesAreSatisfiedOnlyByConfirmedProfileLevels() {
        val prerequisite = ProgressionCatalogPrerequisite("warden_office", 10)
        val satisfied = ProgressionPlayerProfile(
            profileId = "p1",
            levels = listOf(ProgressionLevelRecord("Warden's Office", 10, true, 100L))
        )
        val below = ProgressionPlayerProfile(
            profileId = "p2",
            levels = listOf(ProgressionLevelRecord("warden_office", 9, true, 100L))
        )
        val uncertain = ProgressionPlayerProfile(
            profileId = "p3",
            levels = listOf(ProgressionLevelRecord("warden_office", 30, false, 100L))
        )
        val missing = ProgressionPlayerProfile(profileId = "p4")

        assertEquals(ProgressionPrerequisiteState.SATISFIED,
            evaluateProgressionPrerequisites(listOf(prerequisite), satisfied).single().state)
        assertEquals(10, evaluateProgressionPrerequisites(listOf(prerequisite), satisfied).single().confirmedLevel)
        assertEquals(ProgressionPrerequisiteState.BELOW_REQUIRED,
            evaluateProgressionPrerequisites(listOf(prerequisite), below).single().state)
        assertEquals(ProgressionPrerequisiteState.UNKNOWN,
            evaluateProgressionPrerequisites(listOf(prerequisite), uncertain).single().state)
        assertEquals(ProgressionPrerequisiteState.UNKNOWN,
            evaluateProgressionPrerequisites(listOf(prerequisite), missing).single().state)
    }

    @Test
    fun equalTimestampConflictingConfirmedPrerequisiteLevelsRemainUnknown() {
        val profile = ProgressionPlayerProfile(
            profileId = "p5",
            levels = listOf(
                ProgressionLevelRecord("warden_office", 9, true, 100L),
                ProgressionLevelRecord("Warden's Office", 11, true, 100L)
            )
        )
        val check = evaluateProgressionPrerequisites(
            listOf(ProgressionCatalogPrerequisite("warden_office", 10)), profile
        ).single()
        assertEquals(null, check.confirmedLevel)
        assertEquals(ProgressionPrerequisiteState.UNKNOWN, check.state)
    }

}

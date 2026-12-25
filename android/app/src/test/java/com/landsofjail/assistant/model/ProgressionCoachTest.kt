package com.landsofjail.assistant.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgressionCoachTest {

    @Test
    fun changingCoachDomainRequiresFreshTargetAndLevelInputs() {
        assertTrue(shouldResetProgressionTargetInputs(
            ProgressionDomain.BUILDING, ProgressionDomain.HERO
        ))
        assertTrue(shouldResetProgressionTargetInputs(
            ProgressionDomain.HERO, ProgressionDomain.TROOPS
        ))
        assertTrue(!shouldResetProgressionTargetInputs(
            ProgressionDomain.BUILDING, ProgressionDomain.BUILDING
        ))
    }

    @Test(expected = IllegalArgumentException::class)
    fun negativeResourceStockTimestampIsRejectedAtModelBoundary() {
        PlayerResourceStock("wood", 100L, true, -1L)
    }

    @Test
    fun duplicateStepIdsAreRejectedInsteadOfSilentlyOverwritingObjectives() {
        val step = ProgressionStep(
            "hq-1-2", ProgressionDomain.BUILDING, "Warden's Office", 1, 2,
            listOf(ResourceCost("wood", 100L, CostConfidence.VERIFIED_IN_GAME))
        )

        try {
            ProgressionCoach.calculate(listOf(step, step.copy(itemName = "Duplicate")), emptyList())
            throw AssertionError("Duplicate progression IDs must be rejected")
        } catch (expected: IllegalArgumentException) {
            assertEquals("Progression step IDs must be unique", expected.message)
        }
    }

    @Test
    fun totalsCostsAcrossIntermediateStepsAndSubtractsOnlyConfirmedStock() {
        val steps = listOf(
            ProgressionStep("hq-6-7", ProgressionDomain.BUILDING, "Bureau", 6, 7,
                listOf(ResourceCost("wood", 100, CostConfidence.VERIFIED_IN_GAME))),
            ProgressionStep("hq-7-8", ProgressionDomain.BUILDING, "Bureau", 7, 8,
                listOf(ResourceCost("wood", 150, CostConfidence.COMMUNITY_REFERENCE),
                    ResourceCost("steel", 40, CostConfidence.COMMUNITY_REFERENCE)))
        )
        val plan = ProgressionCoach.calculate(steps, listOf(
            PlayerResourceStock("wood", 120, true, 10),
            PlayerResourceStock("steel", 100, false, 20)
        ))

        assertEquals(250L, plan.requirements.first { it.resourceId == "wood" }.required)
        assertEquals(130L, plan.requirements.first { it.resourceId == "wood" }.missing)
        assertNull(plan.requirements.first { it.resourceId == "steel" }.missing)
        assertEquals(40L, plan.requirements.first { it.resourceId == "steel" }.required)
        assertEquals(CostConfidence.COMMUNITY_REFERENCE,
            plan.requirements.first { it.resourceId == "wood" }.confidence)
    }

    @Test
    fun unknownDataIsFlaggedAndDurationIsNotInvented() {
        val step = ProgressionStep("robot-1-2", ProgressionDomain.ROBOT, "Robot", 1, 2,
            emptyList(), dataComplete = false)
        val plan = ProgressionCoach.calculate(listOf(step), emptyList())

        assertEquals(listOf("robot-1-2"), plan.unknownStepIds)
        assertNull(plan.totalKnownDurationSeconds)
    }

    @Test
    fun uncertainCostsAreNotAddedToConfirmedTotals() {
        val step = ProgressionStep("hq-8-9", ProgressionDomain.BUILDING, "Bureau", 8, 9,
            listOf(
                ResourceCost("wood", 100, CostConfidence.VERIFIED_IN_GAME),
                ResourceCost("steel", 900, CostConfidence.NEEDS_CONFIRMATION)
            ))
        val plan = ProgressionCoach.calculate(listOf(step), emptyList())

        assertEquals(100L, plan.requirements.single().required)
        assertEquals("wood", plan.requirements.single().resourceId)
        assertEquals(listOf("hq-8-9"), plan.unknownStepIds)
    }

    @Test
    fun prerequisitesAreOrderedAndMissingOrCyclicLinksAreReported() {
        val dependent = ProgressionStep("lab-2", ProgressionDomain.RESEARCH, "Lab", 1, 2,
            emptyList(), prerequisites = listOf("lab-1"))
        val prerequisite = ProgressionStep("lab-1", ProgressionDomain.BUILDING, "Lab building", 1, 2,
            emptyList())
        val plan = ProgressionCoach.calculate(listOf(dependent, prerequisite), emptyList())
        assertEquals(listOf("lab-1", "lab-2"), plan.steps.map { it.id })
        assertTrue(plan.missingPrerequisiteIds.isEmpty())
        assertTrue(plan.cyclicStepIds.isEmpty())

        val missing = ProgressionCoach.calculate(
            listOf(dependent.copy(prerequisites = listOf("not-in-plan"))), emptyList())
        assertEquals(listOf("not-in-plan"), missing.missingPrerequisiteIds)
        assertEquals(listOf("lab-2"), missing.blockedStepIds)
        assertTrue(missing.steps.any { it.id == "lab-2" })
        assertNull(missing.totalKnownDurationSeconds)

        val cycle = ProgressionCoach.calculate(
            listOf(
                prerequisite.copy(prerequisites = listOf("lab-2")),
                dependent.copy(prerequisites = listOf("lab-1"))
            ), emptyList())
        assertEquals(setOf("lab-1", "lab-2"), cycle.cyclicStepIds.toSet())
    }

    @Test
    fun downstreamStepIsBlockedButNotMislabelledAsPartOfCycle() {
        val cycleA = ProgressionStep("cycle-a", ProgressionDomain.BUILDING, "A", 1, 2,
            emptyList(), prerequisites = listOf("cycle-b"))
        val cycleB = ProgressionStep("cycle-b", ProgressionDomain.BUILDING, "B", 1, 2,
            emptyList(), prerequisites = listOf("cycle-a"))
        val downstream = ProgressionStep("after-cycle", ProgressionDomain.RESEARCH, "C", 1, 2,
            emptyList(), prerequisites = listOf("cycle-a"))

        val plan = ProgressionCoach.calculate(listOf(downstream, cycleA, cycleB), emptyList())

        assertEquals(setOf("cycle-a", "cycle-b"), plan.cyclicStepIds.toSet())
        assertEquals(listOf("after-cycle"), plan.blockedStepIds)
        assertNull(plan.totalKnownDurationSeconds)
    }

    @Test
    fun freeSourceAdviceReturnsOnlyConfiguredSourcesWithoutInventingAny() {
        assertEquals(listOf("Alliance shop", "Daily missions"),
            ProgressionCoach.freeSourceAdvice("steel", mapOf("steel" to listOf("Alliance shop", "Daily missions"))))
        assertEquals(emptyList<String>(), ProgressionCoach.freeSourceAdvice("unknown", emptyMap()))
    }
    @Test
    fun localizedResourceAliasesAreCanonicalizedForCostsAndConfirmedStocks() {
        val steps = listOf(
            ProgressionStep("hq-1-2", ProgressionDomain.BUILDING, "Bureau", 1, 2,
                listOf(
                    ResourceCost("Bois", 100, CostConfidence.VERIFIED_IN_GAME),
                    ResourceCost("Wood", 50, CostConfidence.COMMUNITY_REFERENCE),
                    ResourceCost("Acier", 25, CostConfidence.COMMUNITY_REFERENCE)
                ))
        )
        val plan = ProgressionCoach.calculate(steps, listOf(
            PlayerResourceStock("Bois", 80, true, 10),
            PlayerResourceStock("wood", 90, true, 20),
            PlayerResourceStock("Wood", 500, false, 30)
        ))

        val wood = plan.requirements.single { it.resourceId == "wood" }
        assertEquals(150L, wood.required)
        assertEquals(90L, wood.ownedConfirmed)
        assertEquals(60L, wood.missing)
        assertEquals("steel", plan.requirements.single { it.resourceId == "steel" }.resourceId)
    }

    @Test
    fun calculatorTreatsConflictingLatestConfirmedStockAliasesAsUnknown() {
        val step = ProgressionStep(
            "hq-1-2", ProgressionDomain.BUILDING, "Bureau", 1, 2,
            listOf(ResourceCost("wood", 1_000L, CostConfidence.VERIFIED_IN_GAME))
        )
        val plan = ProgressionCoach.calculate(
            listOf(step),
            listOf(
                PlayerResourceStock("wood", 700L, true, 500L),
                PlayerResourceStock("Bois", 900L, true, 500L),
                PlayerResourceStock("Holz", 600L, true, 400L)
            )
        )

        assertNull(plan.requirements.single().ownedConfirmed)
        assertNull(plan.requirements.single().missing)
    }

    @Test
    fun uncertainNewerOcrDoesNotErasePreviouslyConfirmedInventory() {
        val step = ProgressionStep(
            "hq-stock-freshness", ProgressionDomain.BUILDING, "Bureau", 1, 2,
            listOf(ResourceCost("wood", 1_000L, CostConfidence.VERIFIED_IN_GAME))
        )
        val plan = ProgressionCoach.calculate(
            listOf(step),
            listOf(
                PlayerResourceStock("wood", 700L, true, 500L),
                PlayerResourceStock("Bois", 200L, false, 600L)
            )
        )

        val wood = plan.requirements.single()
        assertEquals(700L, wood.ownedConfirmed)
        assertEquals(300L, wood.missing)
    }

    @Test
    fun latestConfirmedStockWinsOverOlderUnconfirmedObservation() {
        val step = ProgressionStep(
            "hq-stock-confirmed", ProgressionDomain.BUILDING, "Bureau", 1, 2,
            listOf(ResourceCost("wood", 1_000L, CostConfidence.VERIFIED_IN_GAME))
        )
        val plan = ProgressionCoach.calculate(
            listOf(step),
            listOf(
                PlayerResourceStock("wood", 200L, false, 400L),
                PlayerResourceStock("Bois", 700L, true, 500L)
            )
        )

        val wood = plan.requirements.single()
        assertEquals(700L, wood.ownedConfirmed)
        assertEquals(300L, wood.missing)
    }

    @Test
    fun resourceTotalsSaturateInsteadOfOverflowing() {
        val step = ProgressionStep(
            "hq-overflow", ProgressionDomain.BUILDING, "Bureau", 1, 2,
            listOf(
                ResourceCost("wood", Long.MAX_VALUE, CostConfidence.VERIFIED_IN_GAME),
                ResourceCost("wood", 1L, CostConfidence.VERIFIED_IN_GAME)
            )
        )
        val plan = ProgressionCoach.calculate(listOf(step), emptyList())

        assertEquals(Long.MAX_VALUE, plan.requirements.single().required)
        assertNull(plan.requirements.single().missing)
    }

    @Test
    fun knownDurationTotalsSaturateInsteadOfOverflowing() {
        val steps = listOf(
            ProgressionStep("build-a", ProgressionDomain.BUILDING, "A", 1, 2,
                emptyList(), durationSeconds = Long.MAX_VALUE),
            ProgressionStep("build-b", ProgressionDomain.BUILDING, "B", 1, 2,
                emptyList(), durationSeconds = 1L)
        )
        val plan = ProgressionCoach.calculate(steps, emptyList())

        assertEquals(Long.MAX_VALUE, plan.totalKnownDurationSeconds)
    }

    @Test
    fun calculatorMatchesRussianAndChineseResourceNamesToSameStock() {
        val step = ProgressionStep(
            "gate-1-2", ProgressionDomain.BUILDING, "Gate", 1, 2,
            listOf(ResourceCost("木材", 100L, CostConfidence.VERIFIED_IN_GAME))
        )
        val plan = ProgressionCoach.calculate(
            listOf(step),
            listOf(PlayerResourceStock("Дерево", 60L, true, 10L))
        )
        val wood = plan.requirements.single()
        assertEquals("wood", wood.resourceId)
        assertEquals(60L, wood.ownedConfirmed)
        assertEquals(40L, wood.missing)
    }

    @Test
    fun japaneseAndKoreanResourceNamesAreCanonicalizedForCostsAndStocks() {
        val steps = listOf(
            ProgressionStep("jp-wood", ProgressionDomain.BUILDING, "Gate", 1, 2,
                listOf(ResourceCost("木材", 100L, CostConfidence.VERIFIED_IN_GAME))),
            ProgressionStep("kr-steel", ProgressionDomain.BUILDING, "Gate", 1, 2,
                listOf(ResourceCost("강철", 50L, CostConfidence.VERIFIED_IN_GAME))),
            ProgressionStep("jp-food", ProgressionDomain.BUILDING, "Gate", 1, 2,
                listOf(ResourceCost("食料", 80L, CostConfidence.VERIFIED_IN_GAME))),
            ProgressionStep("kr-gasoline", ProgressionDomain.BUILDING, "Gate", 1, 2,
                listOf(ResourceCost("휘발유", 20L, CostConfidence.VERIFIED_IN_GAME)))
        )
        val stocks = listOf(
            PlayerResourceStock("木材", 40L, true, 10L),
            PlayerResourceStock("鋼材", 20L, true, 10L),
            PlayerResourceStock("식량", 30L, true, 10L),
            PlayerResourceStock("ガソリン", 5L, true, 10L)
        )

        val requirements = ProgressionCoach.calculate(steps, stocks).requirements.associateBy { it.resourceId }

        assertEquals(60L, requirements.getValue("wood").missing)
        assertEquals(30L, requirements.getValue("steel").missing)
        assertEquals(50L, requirements.getValue("food").missing)
        assertEquals(15L, requirements.getValue("gasoline").missing)
    }

    @Test
    fun unknownNonLatinResourceNamesRemainDistinctInProgressionTotals() {
        val steps = listOf(
            ProgressionStep(
                "custom-a", ProgressionDomain.BUILDING, "Custom A", 1, 2,
                listOf(ResourceCost("未確認資源甲", 100L, CostConfidence.COMMUNITY_REFERENCE))
            ),
            ProgressionStep(
                "custom-b", ProgressionDomain.BUILDING, "Custom B", 1, 2,
                listOf(ResourceCost("未確認資源乙", 200L, CostConfidence.COMMUNITY_REFERENCE))
            )
        )
        val stocks = listOf(
            PlayerResourceStock("未確認資源甲", 40L, true, 10L),
            PlayerResourceStock("未確認資源乙", 75L, true, 10L)
        )

        val requirements = ProgressionCoach.calculate(steps, stocks).requirements.associateBy { it.resourceId }

        assertEquals(2, requirements.size)
        assertEquals(60L, requirements.getValue("未確認資源甲").missing)
        assertEquals(125L, requirements.getValue("未確認資源乙").missing)
    }

    @Test
    fun selfReferencingStepIsReportedAsCycle() {
        val selfCycle = ProgressionStep(
            "self-cycle", ProgressionDomain.BUILDING, "Self", 1, 2,
            emptyList(), prerequisites = listOf("self-cycle")
        )

        val plan = ProgressionCoach.calculate(listOf(selfCycle), emptyList())

        assertEquals(listOf("self-cycle"), plan.cyclicStepIds)
        assertTrue(plan.blockedStepIds.isEmpty())
        assertEquals(listOf("self-cycle"), plan.unknownStepIds)
        assertNull(plan.totalKnownDurationSeconds)
    }

    @Test
    fun missingPrerequisiteBlocksItsDownstreamDependents() {
        val root = ProgressionStep(
            "missing-root", ProgressionDomain.BUILDING, "Root", 1, 2,
            emptyList(), prerequisites = listOf("not-in-catalog")
        )
        val downstream = ProgressionStep(
            "downstream", ProgressionDomain.RESEARCH, "Research", 1, 2,
            emptyList(), prerequisites = listOf("missing-root")
        )

        val plan = ProgressionCoach.calculate(listOf(downstream, root), emptyList())

        assertEquals(listOf("not-in-catalog"), plan.missingPrerequisiteIds)
        assertTrue(plan.cyclicStepIds.isEmpty())
        assertEquals(setOf("missing-root", "downstream"), plan.blockedStepIds.toSet())
        assertEquals(setOf("missing-root", "downstream"), plan.unknownStepIds.toSet())
        assertNull(plan.totalKnownDurationSeconds)
    }

    @Test
    fun missingPrerequisiteBlocksEveryDownstreamDependentWithoutCallingThemCycles() {
        val root = ProgressionStep(
            "root", ProgressionDomain.BUILDING, "Root", 1, 2,
            emptyList(), prerequisites = listOf("absent")
        )
        val middle = ProgressionStep(
            "middle", ProgressionDomain.RESEARCH, "Middle", 1, 2,
            emptyList(), prerequisites = listOf("root")
        )
        val leaf = ProgressionStep(
            "leaf", ProgressionDomain.ROBOT, "Leaf", 1, 2,
            emptyList(), prerequisites = listOf("middle")
        )

        val plan = ProgressionCoach.calculate(listOf(leaf, middle, root), emptyList())

        assertEquals(listOf("absent"), plan.missingPrerequisiteIds)
        assertEquals(setOf("root", "middle", "leaf"), plan.blockedStepIds.toSet())
        assertTrue(plan.cyclicStepIds.isEmpty())
        assertEquals(setOf("root", "middle", "leaf"), plan.unknownStepIds.toSet())
        assertNull(plan.totalKnownDurationSeconds)
    }

    @Test
    fun independentReadyStepsKeepInputOrderAndWaitForAllPrerequisites() {
        val finalStep = ProgressionStep(
            "final", ProgressionDomain.BUILDING, "Final", 1, 2,
            emptyList(), prerequisites = listOf("first", "second")
        )
        val first = ProgressionStep(
            "first", ProgressionDomain.BUILDING, "First", 1, 2,
            emptyList()
        )
        val second = ProgressionStep(
            "second", ProgressionDomain.RESEARCH, "Second", 1, 2,
            emptyList()
        )

        val plan = ProgressionCoach.calculate(listOf(finalStep, first, second), emptyList())

        assertEquals(listOf("first", "second", "final"), plan.steps.map { it.id })
        assertTrue(plan.blockedStepIds.isEmpty())
        assertTrue(plan.cyclicStepIds.isEmpty())
    }

    @Test
    fun requirementsPreserveDistinctSourceUrlsAndPreferCommunityConfidenceWhenMixed() {
        val step = ProgressionStep(
            "sources", ProgressionDomain.BUILDING, "Sources", 1, 2,
            listOf(
                ResourceCost("wood", 10L, CostConfidence.VERIFIED_IN_GAME, "https://example.test/verified"),
                ResourceCost("Bois", 20L, CostConfidence.COMMUNITY_REFERENCE, "https://example.test/community"),
                ResourceCost("wood", 5L, CostConfidence.COMMUNITY_REFERENCE, "https://example.test/verified")
            )
        )

        val requirement = ProgressionCoach.calculate(listOf(step), emptyList()).requirements.single()

        assertEquals(35L, requirement.required)
        assertEquals(CostConfidence.COMMUNITY_REFERENCE, requirement.confidence)
        assertEquals(
            listOf("https://example.test/verified", "https://example.test/community"),
            requirement.sources
        )
    }


    @Test
    fun largeDependencyCycleIsDetectedWithoutRecursiveTraversal() {
        val count = 12_000
        val steps = (0 until count).map { index ->
            val next = (index + 1) % count
            ProgressionStep(
                "large-cycle-$index", ProgressionDomain.RESEARCH, "Step $index", 1, 2,
                emptyList(), prerequisites = listOf("large-cycle-$next")
            )
        }

        val plan = ProgressionCoach.calculate(steps, emptyList())

        assertEquals(count, plan.cyclicStepIds.size)
        assertTrue(plan.blockedStepIds.isEmpty())
        assertNull(plan.totalKnownDurationSeconds)
    }

    @Test
    fun progressionSourceLinksRejectUnsafeOrMalformedSchemes() {
        assertTrue(isSafeProgressionSourceUrl("https://guideloj.com/fr/events"))
        assertTrue(isSafeProgressionSourceUrl("HTTP://example.test/reference"))
        assertTrue(!isSafeProgressionSourceUrl("javascript:alert(1)"))
        assertTrue(!isSafeProgressionSourceUrl("file:///etc/passwd"))
        assertTrue(!isSafeProgressionSourceUrl("https:///missing-host"))
        assertTrue(!isSafeProgressionSourceUrl("https://user:password@example.test/path"))
        assertTrue(!isSafeProgressionSourceUrl("not a url"))
    }

    @Test
    fun calculatorOmitsUnsafeSourceReferencesButKeepsVerifiedCosts() {
        val step = ProgressionStep(
            "source-filter", ProgressionDomain.BUILDING, "Bureau", 1, 2,
            listOf(
                ResourceCost("wood", 10L, CostConfidence.VERIFIED_IN_GAME,
                    "https://example.test/valid"),
                ResourceCost("wood", 5L, CostConfidence.COMMUNITY_REFERENCE,
                    "javascript:alert(1)"),
                ResourceCost("wood", 2L, CostConfidence.COMMUNITY_REFERENCE,
                    "file:///private/data")
            )
        )

        val requirement = ProgressionCoach.calculate(listOf(step), emptyList()).requirements.single()

        assertEquals(17L, requirement.required)
        assertEquals(listOf("https://example.test/valid"), requirement.sources)
    }

    @Test
    fun largeAcyclicDependencyChainIsOrderedWithoutRepeatedWholePlanScans() {
        val steps = (0 until 12_000).map { index ->
            ProgressionStep(
                id = "chain-$index",
                domain = ProgressionDomain.BUILDING,
                itemName = "Building $index",
                fromLevel = 1,
                toLevel = 2,
                costs = emptyList(),
                prerequisites = if (index == 0) emptyList() else listOf("chain-${index - 1}"),
                durationSeconds = 1L
            )
        }

        val plan = ProgressionCoach.calculate(steps.reversed(), emptyList())

        assertEquals(12_000, plan.steps.size)
        assertEquals("chain-0", plan.steps.first().id)
        assertEquals("chain-11999", plan.steps.last().id)
        assertTrue(plan.cyclicStepIds.isEmpty())
        assertTrue(plan.blockedStepIds.isEmpty())
        assertTrue(plan.unknownStepIds.isEmpty())
        assertEquals(12_000L, plan.totalKnownDurationSeconds)
    }


    @Test
    fun zeroConfirmedStockIsDifferentFromMissingOrUnconfirmedStock() {
        val step = ProgressionStep(
            "stock-known-zero", ProgressionDomain.BUILDING, "Bureau", 1, 2,
            listOf(ResourceCost("wood", 250L, CostConfidence.VERIFIED_IN_GAME))
        )
        val zero = ProgressionCoach.calculate(
            listOf(step),
            listOf(PlayerResourceStock("wood", 0L, true, 100L))
        ).requirements.single()
        val absent = ProgressionCoach.calculate(listOf(step), emptyList()).requirements.single()
        val unconfirmed = ProgressionCoach.calculate(
            listOf(step),
            listOf(PlayerResourceStock("wood", 0L, false, 100L))
        ).requirements.single()

        assertEquals(0L, zero.ownedConfirmed)
        assertEquals(250L, zero.missing)
        assertNull(absent.ownedConfirmed)
        assertNull(absent.missing)
        assertNull(unconfirmed.ownedConfirmed)
        assertNull(unconfirmed.missing)
    }

    @Test
    fun legacyRecordUncertaintyAlsoAppliesToUnannotatedHeroAndRobotSkills() {
        val legacyHero = HeroRecord(
            nom = "ADA",
            niveau = 50,
            niveauTexte = "50",
            incertain = true,
            competences = listOf(HeroSkill(nom = "War", niveau = "10"))
        )
        val legacyRobot = RobotRecord(
            nom = "Hercules",
            niveau = "20",
            incertain = true,
            competences = listOf(RobotSkill(nom = "Pilot", niveau = "3"))
        )

        assertTrue(trustedHeroesForTacticalAdvice(listOf(legacyHero)).isEmpty())
        assertTrue(trustedRobotsForTacticalAdvice(listOf(legacyRobot)).isEmpty())
    }

    @Test
    fun explicitManualSkillProvenanceOverridesLegacyOwnerUncertainty() {
        val hero = HeroRecord(
            nom = "ADA",
            niveau = 50,
            niveauTexte = "50",
            niveauProvenance = FieldProvenance.MANUAL_CONFIRMED,
            incertain = true,
            competences = listOf(
                HeroSkill(
                    nom = "War",
                    niveau = "10",
                    niveauProvenance = FieldProvenance.MANUAL_CONFIRMED
                )
            )
        )
        val robot = RobotRecord(
            nom = "Hercules",
            niveau = "20",
            niveauProvenance = FieldProvenance.MANUAL_CONFIRMED,
            incertain = true,
            competences = listOf(
                RobotSkill(
                    nom = "Pilot",
                    niveau = "3",
                    niveauProvenance = FieldProvenance.MANUAL_CONFIRMED
                )
            )
        )

        assertEquals(1, trustedHeroesForTacticalAdvice(listOf(hero)).size)
        assertEquals(1, trustedRobotsForTacticalAdvice(listOf(robot)).size)
    }
}

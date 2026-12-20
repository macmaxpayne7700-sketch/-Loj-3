package com.landsofjail.assistant.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ResearchPlannerTest {
    @Test
    fun planIncludesEveryIntermediateLevelAndMissingPrerequisiteBeforeTarget() {
        val catalog = listOf(
            row("logistics", 1, power = 10),
            row("logistics", 2, power = 20),
            row("military", 1, power = 30, prerequisites = listOf(ResearchRequirement("logistics", 2)))
        )

        val result = ResearchPlanner.build(
            catalog,
            ResearchPlanRequest(targets = mapOf("military" to 1), currentLevels = emptyMap(), labLevel = 30)
        )

        assertEquals(
            listOf("logistics#1", "logistics#2", "military#1"),
            result.steps.map { it.data.key }
        )
        assertEquals(60L, result.steps.sumOf { it.data.power })
    }

    @Test
    fun currentPrerequisiteLevelsAreNotScheduledAgain() {
        val catalog = listOf(
            row("logistics", 1),
            row("logistics", 2),
            row("military", 1, prerequisites = listOf(ResearchRequirement("logistics", 2)))
        )
        val result = ResearchPlanner.build(
            catalog,
            ResearchPlanRequest(
                targets = mapOf("military" to 1),
                currentLevels = mapOf("logistics" to 1),
                labLevel = 30
            )
        )
        assertEquals(listOf("logistics#2", "military#1"), result.steps.map { it.data.key })
    }

    @Test
    fun prerequisiteAlreadyAboveRequiredLevelIsSatisfied() {
        val catalog = listOf(
            row("logistics", 1),
            row("logistics", 2),
            row("military", 1, prerequisites = listOf(ResearchRequirement("logistics", 2)))
        )
        val result = ResearchPlanner.build(
            catalog,
            ResearchPlanRequest(
                targets = mapOf("military" to 1),
                currentLevels = mapOf("logistics" to 5),
                labLevel = 30
            )
        )
        assertEquals(listOf("military#1"), result.steps.map { it.data.key })
    }

    @Test
    fun timeUsesResearchSpeedReturnBonusAllianceHelpAndSpeedupsInOrder() {
        val catalog = listOf(row("logistics", 1, duration = 1_000L))
        val result = ResearchPlanner.build(
            catalog,
            ResearchPlanRequest(
                targets = mapOf("logistics" to 1),
                currentLevels = emptyMap(),
                labLevel = 30,
                researchSpeedBonus = 0.25,
                returningPlayerTechnologyBonus = true,
                allianceHelpCount = 2,
                secondsPerAllianceHelp = 30,
                speedups = ResearchSpeedupInventory(
                    researchMinutes = mapOf(5 to 1, 1 to 1),
                    universalMinutes = mapOf(1 to 1)
                )
            )
        )

        val step = result.steps.single()
        assertEquals(635L, step.requiredSeconds)
        assertEquals(60L, step.allianceHelpSeconds)
        assertEquals(360L, step.researchSpeedupSeconds)
        assertEquals(60L, step.universalSpeedupSeconds)
        assertEquals(96L, step.diamondCost)
        assertEquals(96L, result.totalDiamonds)
    }

    @Test
    fun costsAreSummedAndLabRequirementsAreReportedWithoutBeingHidden() {
        val catalog = listOf(
            row("economy", 1, lab = 10, cost = ResearchResources(food = 100, wood = 50)),
            row("economy", 2, lab = 12, cost = ResearchResources(food = 200, steel = 25))
        )
        val result = ResearchPlanner.build(
            catalog,
            ResearchPlanRequest(
                targets = mapOf("economy" to 2),
                currentLevels = emptyMap(),
                labLevel = 9
            )
        )

        assertEquals(ResearchResources(food = 300, wood = 50, steel = 25), result.totalCost)
        assertEquals(mapOf("economy#1" to 10, "economy#2" to 12), result.missingLabLevels)
    }

    @Test
    fun targetAlreadyAtIntMaximumDoesNotOverflowTheNextLevelRange() {
        val result = ResearchPlanner.build(
            emptyList(),
            ResearchPlanRequest(
                targets = mapOf("logistics" to Int.MAX_VALUE),
                currentLevels = mapOf("logistics" to Int.MAX_VALUE),
                labLevel = 30
            )
        )
        assertTrue(result.steps.isEmpty())
        assertEquals(ResearchResources(), result.totalCost)
        assertEquals(0L, result.totalBaseSeconds)
    }

    @Test(expected = IllegalArgumentException::class)
    fun paddedResearchTechnologyIdIsRejected() {
        row(" logistics ", 1)
    }

    @Test(expected = IllegalArgumentException::class)
    fun paddedResearchPrerequisiteIdIsRejected() {
        ResearchRequirement(" logistics ", 1)
    }

    @Test(expected = IllegalArgumentException::class)
    fun paddedCurrentResearchIdIsRejectedAtRequestBoundary() {
        ResearchPlanRequest(
            targets = mapOf("logistics" to 1),
            currentLevels = mapOf(" logistics " to 0),
            labLevel = 30
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun blankResearchTargetIdIsRejectedAtRequestBoundary() {
        ResearchPlanRequest(targets = mapOf(" " to 1), currentLevels = emptyMap(), labLevel = 30)
    }

    @Test(expected = IllegalArgumentException::class)
    fun blankCurrentResearchIdIsRejectedAtRequestBoundary() {
        ResearchPlanRequest(targets = mapOf("logistics" to 1), currentLevels = mapOf("" to 0), labLevel = 30)
    }

    @Test(expected = IllegalArgumentException::class)
    fun missingResearchRowsAreRejectedInsteadOfEstimated() {
        ResearchPlanner.build(
            emptyList(),
            ResearchPlanRequest(targets = mapOf("unknown" to 1), currentLevels = emptyMap(), labLevel = 30)
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun dependencyCyclesAreRejected() {
        val catalog = listOf(
            row("a", 1, prerequisites = listOf(ResearchRequirement("b", 1))),
            row("b", 1, prerequisites = listOf(ResearchRequirement("a", 1)))
        )
        ResearchPlanner.build(
            catalog,
            ResearchPlanRequest(targets = mapOf("a" to 1), currentLevels = emptyMap(), labLevel = 30)
        )
    }

    @Test(expected = ArithmeticException::class)
    fun resourceCostTotalsRejectLongOverflow() {
        ResearchResources(food = Long.MAX_VALUE) + ResearchResources(food = 1L)
    }

    @Test(expected = ArithmeticException::class)
    fun allianceHelpMultiplicationRejectsLongOverflow() {
        ResearchPlanner.build(
            listOf(row("logistics", 1, duration = Long.MAX_VALUE)),
            ResearchPlanRequest(
                targets = mapOf("logistics" to 1),
                currentLevels = emptyMap(),
                labLevel = 30,
                allianceHelpCount = Int.MAX_VALUE,
                secondsPerAllianceHelp = Long.MAX_VALUE
            )
        )
    }

    @Test(expected = ArithmeticException::class)
    fun aggregateBaseDurationRejectsLongOverflow() {
        ResearchPlanner.build(
            listOf(
                row("logistics", 1, duration = Long.MAX_VALUE),
                row("logistics", 2, duration = 1L)
            ),
            ResearchPlanRequest(
                targets = mapOf("logistics" to 2),
                currentLevels = emptyMap(),
                labLevel = 30
            )
        )
    }

    @Test
    fun diamondCostUsesExactIntegerRoundingForSmallDurations() {
        val catalog = listOf(
            row("a", 1, duration = 9L),
            row("b", 1, duration = 10L)
        )
        val result = ResearchPlanner.build(
            catalog,
            ResearchPlanRequest(
                targets = mapOf("a" to 1, "b" to 1),
                currentLevels = emptyMap(),
                labLevel = 30
            )
        )
        assertEquals(listOf(4L, 5L), result.steps.map { it.diamondCost })
        assertEquals(9L, result.totalDiamonds)
    }

    @Test
    fun researchSpeedBonusKeepsExactLongDurationPrecision() {
        val result = ResearchPlanner.build(
            listOf(row("a", 1, duration = Long.MAX_VALUE)),
            ResearchPlanRequest(
                targets = mapOf("a" to 1),
                currentLevels = emptyMap(),
                labLevel = 30,
                researchSpeedBonus = 0.25
            )
        )
        assertEquals(7_378_697_629_483_820_645L, result.steps.single().requiredSeconds)
    }

    @Test
    fun combinedResearchAndReturningBonusesKeepExactLongDurationPrecision() {
        val result = ResearchPlanner.build(
            listOf(row("a", 1, duration = Long.MAX_VALUE)),
            ResearchPlanRequest(
                targets = mapOf("a" to 1),
                currentLevels = emptyMap(),
                labLevel = 30,
                researchSpeedBonus = 0.25,
                returningPlayerTechnologyBonus = true
            )
        )
        assertEquals(6_416_258_808_246_800_561L, result.steps.single().requiredSeconds)
    }

    @Test
    fun diamondCostDoesNotLosePrecisionAtLongMaximum() {
        val result = ResearchPlanner.build(
            listOf(row("a", 1, duration = Long.MAX_VALUE)),
            ResearchPlanRequest(
                targets = mapOf("a" to 1),
                currentLevels = emptyMap(),
                labLevel = 30
            )
        )
        assertEquals(4_099_276_460_824_344_804L, result.steps.single().diamondCost)
    }

    private fun row(
        id: String,
        level: Int,
        lab: Int = 1,
        duration: Long = 100L,
        power: Long = 0L,
        cost: ResearchResources = ResearchResources(),
        prerequisites: List<ResearchRequirement> = emptyList()
    ) = ResearchLevelData(
        technologyId = id,
        level = level,
        labLevel = lab,
        baseDurationSeconds = duration,
        power = power,
        cost = cost,
        prerequisites = prerequisites
    )
}

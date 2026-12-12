package com.landsofjail.assistant.model

import org.junit.Assert.assertEquals
import org.junit.Test

class ForticladProgressNormalizationTest {
    @Test
    fun validProgressIsPreserved() {
        val progress = ForticladBuildingProgress(level = 4, completedStages = 2, targetLevel = 8)
        assertEquals(progress, normalizeForticladBuildingProgress(progress))
    }

    @Test
    fun levelAndCompletedStagesAreClampedToSupportedBounds() {
        assertEquals(
            ForticladBuildingProgress(level = 0, completedStages = 0, targetLevel = 1),
            normalizeForticladBuildingProgress(
                ForticladBuildingProgress(level = -5, completedStages = -2, targetLevel = -1)
            )
        )
        assertEquals(
            ForticladBuildingProgress(level = 10, completedStages = 4, targetLevel = 10),
            normalizeForticladBuildingProgress(
                ForticladBuildingProgress(level = 99, completedStages = 99, targetLevel = 99)
            )
        )
    }

    @Test
    fun targetAlwaysStaysAboveCurrentLevelAndAtMostTen() {
        assertEquals(
            6,
            normalizeForticladBuildingProgress(
                ForticladBuildingProgress(level = 5, completedStages = 0, targetLevel = 1)
            ).targetLevel
        )
        assertEquals(
            10,
            normalizeForticladBuildingProgress(
                ForticladBuildingProgress(level = 9, completedStages = 0, targetLevel = 99)
            ).targetLevel
        )
    }

    @Test
    fun maxLevelHasNoRemainingTarget() {
        val normalized = normalizeForticladBuildingProgress(
            ForticladBuildingProgress(level = 10, completedStages = 3, targetLevel = 4)
        )
        assertEquals(10, normalized.level)
        assertEquals(10, normalized.targetLevel)
        assertEquals(3, normalized.completedStages)
    }
}

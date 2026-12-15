package com.landsofjail.assistant.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AllianceUiPermissionsTest {
    @Test
    fun ordinaryMembersCannotManageAlliance() {
        listOf("R1", "R2", "R3", null, "").forEach { rank ->
            val permissions = allianceUiPermissions(rank, isAppDeveloper = false)
            assertFalse(permissions.canManageAlliance)
            assertFalse(permissions.canManageRanks)
            assertFalse(permissions.canManageMessages)
        }
    }

    @Test
    fun ordinaryR4CanPublishAndReviewButCannotChangeRanksOrModerateMessages() {
        val permissions = allianceUiPermissions("R4", isAppDeveloper = false)
        assertTrue(permissions.canManageAlliance)
        assertFalse(permissions.canManageRanks)
        assertFalse(permissions.canManageMessages)
    }

    @Test
    fun currentR5CanManageAllianceRanksAndMessages() {
        val permissions = allianceUiPermissions("R5", isAppDeveloper = false)
        assertTrue(permissions.canManageAlliance)
        assertTrue(permissions.canManageRanks)
        assertTrue(permissions.canManageMessages)
    }

    @Test
    fun appDeveloperServingAsR4GetsExplicitElevatedCapabilities() {
        val permissions = allianceUiPermissions("R4", isAppDeveloper = true)
        assertTrue(permissions.canManageAlliance)
        assertTrue(permissions.canManageRanks)
        assertTrue(permissions.canManageMessages)
    }

    @Test
    fun developerStatusDoesNotPromoteAnOrdinaryMember() {
        val permissions = allianceUiPermissions("R2", isAppDeveloper = true)
        assertFalse(permissions.canManageAlliance)
        assertFalse(permissions.canManageRanks)
        assertFalse(permissions.canManageMessages)
    }
    @Test
    fun serverRankNormalizationTrimsWhitespaceAndIgnoresCase() {
        val r4 = allianceUiPermissions("  r4  ", isAppDeveloper = false)
        val r5 = allianceUiPermissions(" r5 ", isAppDeveloper = false)

        assertTrue(r4.canManageAlliance)
        assertFalse(r4.canManageRanks)
        assertTrue(r5.canManageAlliance)
        assertTrue(r5.canManageRanks)
        assertTrue(r5.canManageMessages)
    }

    @Test
    fun developerPrivilegesDoNotApplyWithoutServerConfirmedR4OrR5() {
        listOf(null, "", "R1", "R2", "R3", "R6", "OWNER").forEach { rank ->
            val permissions = allianceUiPermissions(rank, isAppDeveloper = true)
            assertFalse(permissions.canManageAlliance)
            assertFalse(permissions.canManageRanks)
            assertFalse(permissions.canManageMessages)
        }
    }

}

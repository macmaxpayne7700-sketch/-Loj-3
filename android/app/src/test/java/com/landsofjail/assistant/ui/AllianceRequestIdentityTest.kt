package com.landsofjail.assistant.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AllianceRequestIdentityTest {
    @Test
    fun acceptsResultWhenAccountAndAllianceAreUnchanged() {
        assertTrue(
            isAllianceRequestIdentityCurrent(
                expectedAllianceId = "alliance-a",
                expectedUserId = "user-x",
                currentAllianceId = "alliance-a",
                currentUserId = "user-x"
            )
        )
    }

    @Test
    fun rejectsResultAfterAllianceSwitch() {
        assertFalse(
            isAllianceRequestIdentityCurrent(
                expectedAllianceId = "alliance-a",
                expectedUserId = "user-x",
                currentAllianceId = "alliance-b",
                currentUserId = "user-x"
            )
        )
    }

    @Test
    fun rejectsResultAfterAccountSwitch() {
        assertFalse(
            isAllianceRequestIdentityCurrent(
                expectedAllianceId = "alliance-a",
                expectedUserId = "user-x",
                currentAllianceId = "alliance-a",
                currentUserId = "user-y"
            )
        )
    }

    @Test
    fun rejectsUnauthenticatedRequestIdentity() {
        assertFalse(
            isAllianceRequestIdentityCurrent(
                expectedAllianceId = "",
                expectedUserId = "",
                currentAllianceId = "",
                currentUserId = ""
            )
        )
    }
}

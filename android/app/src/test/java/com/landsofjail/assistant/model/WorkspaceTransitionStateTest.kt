package com.landsofjail.assistant.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkspaceTransitionStateTest {
    private val accountA = LocalProfileOwnership.Account("11111111-1111-4111-8111-111111111111")
    private val accountB = LocalProfileOwnership.Account("22222222-2222-4222-8222-222222222222")

    @Test
    fun accountSwitchHidesPreviousWorkspaceUntilMatchingLoadCompletes() {
        val initial = WorkspaceTransitionState(owner = accountA)
        val transition = initial.begin(accountB)

        assertNull(transition.state.visibleOwner)
        assertTrue(transition.state.transitioning)
        assertEquals(accountB, transition.state.complete(transition.token).visibleOwner)
    }

    @Test
    fun logoutSwitchesToGuestOnlyAfterGuestWorkspaceIsLoaded() {
        val transition = WorkspaceTransitionState(owner = accountA).begin(LocalProfileOwnership.Guest)
        assertNull(transition.state.visibleOwner)
        assertEquals(LocalProfileOwnership.Guest, transition.state.complete(transition.token).visibleOwner)
    }

    @Test
    fun staleCompletionCannotReplaceNewerTransition() {
        val first = WorkspaceTransitionState(owner = accountA).begin(accountB)
        val second = first.state.begin(LocalProfileOwnership.Guest)
        assertSame(second.state, second.state.complete(first.token))
        assertEquals(LocalProfileOwnership.Guest, second.state.complete(second.token).visibleOwner)
    }

    @Test
    fun failedTransitionRemainsLockedAndDoesNotRevealPreviousOwner() {
        val transition = WorkspaceTransitionState(owner = accountA).begin(accountB)
        val failed = transition.state.fail(transition.token)
        assertNull(failed.visibleOwner)
        assertTrue(failed.transitioning)
        assertNull(failed.issueSyncLease())
    }

    @Test
    fun transitionInvalidatesPreviouslyIssuedSyncLease() {
        val initial = WorkspaceTransitionState(owner = accountA)
        val lease = initial.issueSyncLease()!!
        val transition = initial.begin(accountB)
        assertFalse(transition.state.accepts(lease))
        val completed = transition.state.complete(transition.token)
        assertFalse(completed.accepts(lease))
    }

    @Test
    fun currentWorkspaceAcceptsOnlyItsOwnCurrentLease() {
        val state = WorkspaceTransitionState(owner = accountA)
        val lease = state.issueSyncLease()!!
        assertTrue(state.accepts(lease))
        assertFalse(state.accepts(lease.copy(owner = accountB)))
        assertFalse(state.accepts(lease.copy(generation = lease.generation + 1)))
    }

    @Test
    fun guestWorkspaceCannotIssueCloudSyncLease() {
        val guest = WorkspaceTransitionState(owner = LocalProfileOwnership.Guest)
        assertNull(guest.issueSyncLease())
    }

    @Test
    fun malformedAccountUuidCannotBecomeActiveWorkspace() {
        val initial = WorkspaceTransitionState(owner = null)
        runCatching { initial.begin(LocalProfileOwnership.Account("not-a-uuid")) }
            .onSuccess { throw AssertionError("Malformed account UUID must be rejected.") }
    }

    @Test
    fun unclaimedOrInvalidLegacyDataCannotBecomeActiveWorkspace() {
        val initial = WorkspaceTransitionState(owner = null)
        listOf(LocalProfileOwnership.UnclaimedLegacy, LocalProfileOwnership.Invalid).forEach { invalid ->
            runCatching { initial.begin(invalid) }
                .onSuccess { throw AssertionError("Unowned legacy data must not be activated.") }
        }
    }
}

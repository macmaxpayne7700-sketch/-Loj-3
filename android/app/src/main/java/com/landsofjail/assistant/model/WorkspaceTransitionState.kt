package com.landsofjail.assistant.model

/**
 * Pure transition gate for the root player workspace.
 *
 * While a transition is pending, no workspace is exposed and all previously
 * issued sync leases become stale. The UI/persistence layer must only load a
 * workspace after completing the matching transition token.
 */
data class WorkspaceTransitionState(
    val owner: LocalProfileOwnership?,
    val generation: Long = 0,
    val transitioning: Boolean = false,
    val pendingTarget: LocalProfileOwnership? = null
) {
    /** Null while switching or locked; callers must not display prior-owner data. */
    val visibleOwner: LocalProfileOwnership?
        get() = owner.takeIf { !transitioning }

    fun begin(target: LocalProfileOwnership): WorkspaceTransition {
        require(target == LocalProfileOwnership.Guest || target is LocalProfileOwnership.Account) {
            "Only a guest or a validated account can become the active workspace."
        }
        return WorkspaceTransition(
            state = copy(
                generation = generation + 1,
                transitioning = true,
                pendingTarget = target
            ),
            token = WorkspaceTransitionToken(generation + 1, target)
        )
    }

    /** Completes only the latest transition; stale asynchronous completions are ignored. */
    fun complete(token: WorkspaceTransitionToken): WorkspaceTransitionState {
        if (!transitioning || token.generation != generation || token.target != pendingTarget) return this
        return copy(owner = token.target, transitioning = false, pendingTarget = null)
    }

    /** A failed load remains locked rather than exposing the previous workspace. */
    fun fail(token: WorkspaceTransitionToken): WorkspaceTransitionState {
        if (!transitioning || token.generation != generation || token.target != pendingTarget) return this
        return copy(owner = null, transitioning = true, pendingTarget = null)
    }

    fun issueSyncLease(): WorkspaceSyncLease? {
        val activeOwner = visibleOwner ?: return null
        if (activeOwner != LocalProfileOwnership.Guest && activeOwner !is LocalProfileOwnership.Account) return null
        return WorkspaceSyncLease(generation, activeOwner)
    }

    fun accepts(lease: WorkspaceSyncLease): Boolean =
        !transitioning && generation == lease.generation && owner == lease.owner &&
            (owner == LocalProfileOwnership.Guest || owner is LocalProfileOwnership.Account)
}

data class WorkspaceTransition(
    val state: WorkspaceTransitionState,
    val token: WorkspaceTransitionToken
)

data class WorkspaceTransitionToken(
    val generation: Long,
    val target: LocalProfileOwnership
)

data class WorkspaceSyncLease(
    val generation: Long,
    val owner: LocalProfileOwnership
)

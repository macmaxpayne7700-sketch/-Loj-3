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
        get() = owner.takeIf { !transitioning && it.isValidWorkspaceOwner() }

    fun begin(target: LocalProfileOwnership): WorkspaceTransition {
        val safeTarget = when (target) {
            LocalProfileOwnership.Guest -> LocalProfileOwnership.Guest
            is LocalProfileOwnership.Account -> {
                val canonicalId = LocalProfileOwnershipPolicy.accountMarker(target.userId)
                    ?.removePrefix("account:")
                    ?: throw IllegalArgumentException("The account UUID is invalid.")
                LocalProfileOwnership.Account(canonicalId)
            }
            else -> throw IllegalArgumentException("Only a guest or a validated account can become the active workspace.")
        }
        return WorkspaceTransition(
            state = copy(
                generation = generation + 1,
                transitioning = true,
                pendingTarget = safeTarget
            ),
            token = WorkspaceTransitionToken(generation + 1, safeTarget)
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
        val activeOwner = visibleOwner as? LocalProfileOwnership.Account ?: return null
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

private fun LocalProfileOwnership.isValidWorkspaceOwner(): Boolean = when (this) {
    LocalProfileOwnership.Guest -> true
    is LocalProfileOwnership.Account ->
        LocalProfileOwnershipPolicy.accountMarker(userId) != null
    else -> false
}

package com.landsofjail.assistant.model

import java.util.UUID

/**
 * Ownership of one local profile collection.
 *
 * The marker is deliberately independent from player names, e-mail addresses,
 * alliance identifiers and profile IDs. Unknown or malformed markers fail closed.
 */
sealed class LocalProfileOwnership {
    data object UnclaimedLegacy : LocalProfileOwnership()
    data object Guest : LocalProfileOwnership()
    data class Account(val userId: String) : LocalProfileOwnership()
    data object Invalid : LocalProfileOwnership()
}

object LocalProfileOwnershipPolicy {
    const val GUEST_MARKER = "guest"
    private const val ACCOUNT_PREFIX = "account:"

    /**
     * Interpret a persisted marker. A missing marker on a non-empty legacy
     * collection is unclaimed, never implicitly assigned to the current user.
     * An empty collection without a marker is treated as guest-local.
     */
    fun parse(marker: String?, hasLocalData: Boolean): LocalProfileOwnership {
        if (marker == null) {
            return if (hasLocalData) LocalProfileOwnership.UnclaimedLegacy
            else LocalProfileOwnership.Guest
        }
        if (marker == GUEST_MARKER) return LocalProfileOwnership.Guest
        if (!marker.startsWith(ACCOUNT_PREFIX)) return LocalProfileOwnership.Invalid

        val rawUserId = marker.removePrefix(ACCOUNT_PREFIX)
        val canonicalUserId = canonicalUuid(rawUserId) ?: return LocalProfileOwnership.Invalid
        return LocalProfileOwnership.Account(canonicalUserId)
    }

    fun accountMarker(userId: String): String? =
        canonicalUuid(userId)?.let { ACCOUNT_PREFIX + it }

    /**
     * Cloud sync is allowed only for a valid account owner matching the
     * authenticated Supabase UUID. Guest, legacy, malformed and mismatched
     * states are denied by default.
     */
    fun canSync(ownership: LocalProfileOwnership, authenticatedUserId: String?): Boolean {
        val owner = ownership as? LocalProfileOwnership.Account ?: return false
        val sessionUserId = canonicalUuid(authenticatedUserId) ?: return false
        return owner.userId == sessionUserId
    }

    private fun canonicalUuid(value: String?): String? {
        if (value.isNullOrBlank() || value != value.trim()) return null
        return runCatching { UUID.fromString(value).toString() }
            .getOrNull()
            ?.takeIf { it.equals(value, ignoreCase = true) }
    }
}

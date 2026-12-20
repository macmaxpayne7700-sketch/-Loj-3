package com.landsofjail.assistant.data

import java.security.MessageDigest
import java.util.UUID

/** Proof issued only after a fresh, same-session cloud listing returned no profiles. */
class CloudAccountEmptyProof private constructor(val userId: String) {
    companion object {
        internal fun verified(userId: String): CloudAccountEmptyProof {
            require(isValidSupabaseUserId(userId)) { "Invalid cloud account identity." }
            return CloudAccountEmptyProof(userId.lowercase())
        }
    }
}

sealed class PlayerProfileOwnership {
    data object UnclaimedLegacy : PlayerProfileOwnership()
    data object Guest : PlayerProfileOwnership()
    data class Account(val userId: String) : PlayerProfileOwnership()
    data object Invalid : PlayerProfileOwnership()
}

data class ProfileOwnershipRegistry(
    val markers: Map<String, String> = emptyMap(),
    val corrupt: Boolean = false
) {
    fun ownerOf(profileId: String, hasLocalData: Boolean = true): PlayerProfileOwnership {
        if (corrupt || !isValidProfileId(profileId)) return PlayerProfileOwnership.Invalid
        val marker = markers[profileId] ?: return if (hasLocalData) {
            PlayerProfileOwnership.UnclaimedLegacy
        } else {
            PlayerProfileOwnership.Guest
        }
        if (marker == GUEST_MARKER) return PlayerProfileOwnership.Guest
        if (!marker.startsWith(ACCOUNT_PREFIX)) return PlayerProfileOwnership.Invalid
        val userId = canonicalUuid(marker.removePrefix(ACCOUNT_PREFIX))
            ?: return PlayerProfileOwnership.Invalid
        return PlayerProfileOwnership.Account(userId)
    }

    /** New profiles are guest-local by default; existing ownership is never overwritten. */
    fun registerNewGuest(profileId: String): ProfileOwnershipRegistry {
        require(isValidProfileId(profileId)) { "Invalid local profile ID." }
        if (corrupt || profileId in markers) return this
        return copy(markers = markers + (profileId to GUEST_MARKER))
    }

    fun canSync(profileId: String, authenticatedUserId: String): Boolean {
        val owner = ownerOf(profileId) as? PlayerProfileOwnership.Account ?: return false
        val sessionId = canonicalUuid(authenticatedUserId) ?: return false
        return owner.userId == sessionId
    }

    /**
     * Adoption is a deliberate operation. The caller must attest that a ZIP backup
     * was exported and verified, confirm the action, and pass the exact snapshot
     * fingerprint captured when the confirmation was opened.
     */
    fun adoptLegacyProfile(
        profileId: String,
        targetUserId: String,
        currentSnapshotFingerprint: String,
        approvedSnapshotFingerprint: String,
        backupVerified: Boolean,
        explicitlyConfirmed: Boolean
    ): AdoptionResult {
        if (corrupt || !isValidProfileId(profileId)) return AdoptionResult.Blocked(AdoptionBlock.INVALID_PROFILE)
        val target = canonicalUuid(targetUserId)
            ?: return AdoptionResult.Blocked(AdoptionBlock.INVALID_TARGET_ACCOUNT)
        if (!backupVerified) return AdoptionResult.Blocked(AdoptionBlock.BACKUP_NOT_VERIFIED)
        if (!explicitlyConfirmed) return AdoptionResult.Blocked(AdoptionBlock.CONFIRMATION_REQUIRED)
        if (currentSnapshotFingerprint.isBlank() ||
            currentSnapshotFingerprint != approvedSnapshotFingerprint
        ) return AdoptionResult.Blocked(AdoptionBlock.SNAPSHOT_CHANGED)

        when (val owner = ownerOf(profileId)) {
            PlayerProfileOwnership.UnclaimedLegacy, PlayerProfileOwnership.Guest -> Unit
            is PlayerProfileOwnership.Account -> {
                if (owner.userId != target) {
                    return AdoptionResult.Blocked(AdoptionBlock.OWNED_BY_ANOTHER_ACCOUNT)
                }
                return AdoptionResult.Accepted(this, alreadyOwned = true)
            }
            PlayerProfileOwnership.Invalid -> return AdoptionResult.Blocked(AdoptionBlock.INVALID_OWNER)
        }
        val updated = copy(markers = markers + (profileId to ACCOUNT_PREFIX + target))
        return AdoptionResult.Accepted(updated, alreadyOwned = false)
    }

    /**
     * Narrow first-signup claim for a profile explicitly created as a guest on this device.
     * It is intentionally unavailable for legacy profiles and accounts that already have
     * cloud profiles. The caller must pass the same authenticated identity and the exact
     * snapshot fingerprint reviewed immediately before signup completion.
     */
    fun claimGuestForNewAccount(
        profileId: String,
        targetUserId: String,
        authenticatedUserId: String,
        cloudAccountProof: CloudAccountEmptyProof?,
        explicitlyConfirmed: Boolean,
        currentSnapshotFingerprint: String,
        approvedSnapshotFingerprint: String
    ): AdoptionResult {
        if (corrupt || !isValidProfileId(profileId)) {
            return AdoptionResult.Blocked(AdoptionBlock.INVALID_PROFILE)
        }
        val target = canonicalUuid(targetUserId)
            ?: return AdoptionResult.Blocked(AdoptionBlock.INVALID_TARGET_ACCOUNT)
        val session = canonicalUuid(authenticatedUserId)
            ?: return AdoptionResult.Blocked(AdoptionBlock.INVALID_TARGET_ACCOUNT)
        if (target != session) return AdoptionResult.Blocked(AdoptionBlock.SESSION_MISMATCH)
        if (!explicitlyConfirmed) return AdoptionResult.Blocked(AdoptionBlock.EXPLICIT_SIGNUP_REQUIRED)
        if (cloudAccountProof == null) return AdoptionResult.Blocked(AdoptionBlock.CLOUD_EMPTY_PROOF_REQUIRED)
        if (cloudAccountProof.userId != target) return AdoptionResult.Blocked(AdoptionBlock.SESSION_MISMATCH)
        if (currentSnapshotFingerprint.isBlank() ||
            currentSnapshotFingerprint != approvedSnapshotFingerprint
        ) return AdoptionResult.Blocked(AdoptionBlock.SNAPSHOT_CHANGED)

        return when (val owner = ownerOf(profileId)) {
            PlayerProfileOwnership.Guest -> AdoptionResult.Accepted(
                copy(markers = markers + (profileId to ACCOUNT_PREFIX + target)),
                alreadyOwned = false
            )
            PlayerProfileOwnership.UnclaimedLegacy ->
                AdoptionResult.Blocked(AdoptionBlock.LEGACY_ADOPTION_REQUIRED)
            is PlayerProfileOwnership.Account -> if (owner.userId == target) {
                AdoptionResult.Accepted(this, alreadyOwned = true)
            } else {
                AdoptionResult.Blocked(AdoptionBlock.OWNED_BY_ANOTHER_ACCOUNT)
            }
            PlayerProfileOwnership.Invalid ->
                AdoptionResult.Blocked(AdoptionBlock.INVALID_OWNER)
        }
    }

    /** A fetched cloud row may be attributed only to the same authenticated account. */
    fun assignRestoredCloudProfile(
        profileId: String,
        cloudOwnerUserId: String,
        authenticatedUserId: String
    ): AdoptionResult {
        if (corrupt || !isValidProfileId(profileId)) return AdoptionResult.Blocked(AdoptionBlock.INVALID_PROFILE)
        val cloudOwner = canonicalUuid(cloudOwnerUserId)
            ?: return AdoptionResult.Blocked(AdoptionBlock.INVALID_TARGET_ACCOUNT)
        val sessionOwner = canonicalUuid(authenticatedUserId)
            ?: return AdoptionResult.Blocked(AdoptionBlock.INVALID_TARGET_ACCOUNT)
        if (cloudOwner != sessionOwner) return AdoptionResult.Blocked(AdoptionBlock.SESSION_MISMATCH)
        when (val current = ownerOf(profileId)) {
            is PlayerProfileOwnership.Account -> if (current.userId != cloudOwner) {
                return AdoptionResult.Blocked(AdoptionBlock.OWNED_BY_ANOTHER_ACCOUNT)
            }
            PlayerProfileOwnership.Invalid -> return AdoptionResult.Blocked(AdoptionBlock.INVALID_OWNER)
            PlayerProfileOwnership.Guest, PlayerProfileOwnership.UnclaimedLegacy -> Unit
        }
        return AdoptionResult.Accepted(
            copy(markers = markers + (profileId to ACCOUNT_PREFIX + cloudOwner)),
            alreadyOwned = currentOwnerIs(cloudOwner, profileId)
        )
    }

    companion object {
        const val GUEST_MARKER = "guest"
        private const val ACCOUNT_PREFIX = "account:"
        private val PROFILE_ID = Regex("[A-Za-z0-9_-]{8,80}")

        fun fingerprint(snapshot: String): String =
            MessageDigest.getInstance("SHA-256")
                .digest(snapshot.toByteArray(Charsets.UTF_8))
                .joinToString("") { "%02x".format(it.toInt() and 0xff) }

        private fun isValidProfileId(value: String): Boolean =
            PROFILE_ID.matches(value)

        private fun canonicalUuid(value: String?): String? {
            if (value.isNullOrBlank() || value != value.trim()) return null
            return runCatching { UUID.fromString(value).toString() }
                .getOrElse { error ->
                    rethrowFatalOwnershipFailure(error)
                    null
                }
                ?.takeIf { it.equals(value, ignoreCase = true) }
        }
    }

    private fun currentOwnerIs(userId: String, profileId: String): Boolean =
        markers[profileId] == ACCOUNT_PREFIX + userId
}

sealed class AdoptionResult {
    data class Accepted(
        val registry: ProfileOwnershipRegistry,
        val alreadyOwned: Boolean
    ) : AdoptionResult()

    data class Blocked(val reason: AdoptionBlock) : AdoptionResult()
}

enum class AdoptionBlock {
    INVALID_PROFILE,
    INVALID_TARGET_ACCOUNT,
    BACKUP_NOT_VERIFIED,
    CONFIRMATION_REQUIRED,
    SNAPSHOT_CHANGED,
    OWNED_BY_ANOTHER_ACCOUNT,
    INVALID_OWNER,
    SESSION_MISMATCH,
    SESSION_UNAVAILABLE,
    PROFILE_NOT_FOUND,
    STORAGE_WRITE_FAILED,
    CLOUD_ACCOUNT_NOT_EMPTY,
    CLOUD_EMPTY_PROOF_REQUIRED,
    EXPLICIT_SIGNUP_REQUIRED,
    LEGACY_ADOPTION_REQUIRED
}

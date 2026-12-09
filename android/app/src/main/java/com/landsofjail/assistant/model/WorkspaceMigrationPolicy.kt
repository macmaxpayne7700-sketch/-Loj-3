package com.landsofjail.assistant.model

import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.security.MessageDigest

/** Supported SharedPreferences value types, copied without string coercion. */
sealed class WorkspacePreferenceValue {
    data class Text(val value: String) : WorkspacePreferenceValue()
    data class Integer(val value: Int) : WorkspacePreferenceValue()
    data class LongInteger(val value: Long) : WorkspacePreferenceValue()
    data class Decimal(val value: Float) : WorkspacePreferenceValue()
    data class Flag(val value: Boolean) : WorkspacePreferenceValue()
    data class TextSet(val value: Set<String>) : WorkspacePreferenceValue()
}

data class LegacyWorkspaceSnapshot(
    val ownerMarker: String?,
    val entries: Map<String, WorkspacePreferenceValue>
) {
    val hasLocalData: Boolean get() = entries.isNotEmpty()
    val fingerprint: String get() = WorkspaceMigrationPolicy.fingerprint(ownerMarker, entries)
}

data class WorkspaceMigrationAuthorization(
    val targetOwner: LocalProfileOwnership,
    val sourceFingerprint: String,
    val backupVerified: Boolean,
    val explicitLegacyAdoptionConfirmed: Boolean
)

data class WorkspacePreferenceCopy(
    val sourceKey: String,
    val targetKey: String,
    val value: WorkspacePreferenceValue
)

data class WorkspaceMigrationPlan(
    val targetOwner: LocalProfileOwnership,
    val sourceFingerprint: String,
    val copies: List<WorkspacePreferenceCopy>,
    val ignoredKeys: List<String>,
    /** Always true: the migration executor must preserve the legacy source. */
    val preserveLegacySource: Boolean = true
)

sealed class WorkspaceMigrationDecision {
    data class Ready(val plan: WorkspaceMigrationPlan) : WorkspaceMigrationDecision()
    data class Blocked(val reason: Reason) : WorkspaceMigrationDecision()

    enum class Reason {
        INVALID_TARGET_OWNER,
        MISSING_AUTHORIZATION,
        AUTHORIZATION_TARGET_MISMATCH,
        SNAPSHOT_CHANGED,
        BACKUP_NOT_VERIFIED,
        LEGACY_ADOPTION_NOT_CONFIRMED,
        SOURCE_OWNED_BY_ANOTHER_ACCOUNT,
        TARGET_ALREADY_CONTAINS_DATA,
        EMPTY_SNAPSHOT
    }
}

/**
 * Pure planning only. It never writes preferences or deletes legacy data.
 * A caller must first create and verify a complete backup of all player data.
 */
object WorkspaceMigrationPolicy {
    private val migratableKeys = setOf(
        "alliance_workspace", "analyses", "heroes", "resources", "current_power",
        "local_game_profiles_v1", "active_game_profile_v1"
    )

    fun plan(
        snapshot: LegacyWorkspaceSnapshot,
        targetOwner: LocalProfileOwnership,
        authorization: WorkspaceMigrationAuthorization?,
        existingTargetKeys: Set<String> = emptySet()
    ): WorkspaceMigrationDecision {
        val canonicalTarget = when (targetOwner) {
            LocalProfileOwnership.Guest -> LocalProfileOwnership.Guest
            is LocalProfileOwnership.Account -> {
                val canonicalId = LocalProfileOwnershipPolicy.accountMarker(targetOwner.userId)
                    ?.removePrefix("account:")
                    ?: return blocked(WorkspaceMigrationDecision.Reason.INVALID_TARGET_OWNER)
                LocalProfileOwnership.Account(canonicalId)
            }
            else -> return blocked(WorkspaceMigrationDecision.Reason.INVALID_TARGET_OWNER)
        }
        if (snapshot.entries.isEmpty()) return blocked(WorkspaceMigrationDecision.Reason.EMPTY_SNAPSHOT)
        val approval = authorization ?: return blocked(WorkspaceMigrationDecision.Reason.MISSING_AUTHORIZATION)
        val approvedOwner = when (val approved = approval.targetOwner) {
            LocalProfileOwnership.Guest -> LocalProfileOwnership.Guest
            is LocalProfileOwnership.Account -> {
                val canonicalId = LocalProfileOwnershipPolicy.accountMarker(approved.userId)
                    ?.removePrefix("account:")
                    ?: return blocked(WorkspaceMigrationDecision.Reason.AUTHORIZATION_TARGET_MISMATCH)
                LocalProfileOwnership.Account(canonicalId)
            }
            else -> return blocked(WorkspaceMigrationDecision.Reason.AUTHORIZATION_TARGET_MISMATCH)
        }
        if (approvedOwner != canonicalTarget) return blocked(WorkspaceMigrationDecision.Reason.AUTHORIZATION_TARGET_MISMATCH)
        if (approval.sourceFingerprint != snapshot.fingerprint) return blocked(WorkspaceMigrationDecision.Reason.SNAPSHOT_CHANGED)
        if (!approval.backupVerified) return blocked(WorkspaceMigrationDecision.Reason.BACKUP_NOT_VERIFIED)
        if (!approval.explicitLegacyAdoptionConfirmed) {
            return blocked(WorkspaceMigrationDecision.Reason.LEGACY_ADOPTION_NOT_CONFIRMED)
        }

        val sourceOwner = LocalProfileOwnershipPolicy.parse(snapshot.ownerMarker, snapshot.hasLocalData)
        when (sourceOwner) {
            is LocalProfileOwnership.Account -> {
                if (canonicalTarget !is LocalProfileOwnership.Account || sourceOwner.userId != canonicalTarget.userId) {
                    return blocked(WorkspaceMigrationDecision.Reason.SOURCE_OWNED_BY_ANOTHER_ACCOUNT)
                }
            }
            LocalProfileOwnership.UnclaimedLegacy -> Unit // only explicit, backed-up adoption may claim it
            LocalProfileOwnership.Guest -> {
                if (canonicalTarget !is LocalProfileOwnership.Guest) {
                    return blocked(WorkspaceMigrationDecision.Reason.SOURCE_OWNED_BY_ANOTHER_ACCOUNT)
                }
            }
            LocalProfileOwnership.Invalid -> return blocked(WorkspaceMigrationDecision.Reason.SOURCE_OWNED_BY_ANOTHER_ACCOUNT)
        }

        val selected = snapshot.entries.filterKeys { it in migratableKeys }
        if (selected.isEmpty()) return blocked(WorkspaceMigrationDecision.Reason.EMPTY_SNAPSHOT)
        val destinations = selected.keys.map { WorkspaceStorageNamespace.playerKey(canonicalTarget, it) }
        if (destinations.any { it in existingTargetKeys }) {
            return blocked(WorkspaceMigrationDecision.Reason.TARGET_ALREADY_CONTAINS_DATA)
        }
        val copies = selected.entries.map { (key, value) ->
            WorkspacePreferenceCopy(key, WorkspaceStorageNamespace.playerKey(canonicalTarget, key), value)
        }
        return WorkspaceMigrationDecision.Ready(
            WorkspaceMigrationPlan(
                targetOwner = canonicalTarget,
                sourceFingerprint = snapshot.fingerprint,
                copies = copies,
                ignoredKeys = snapshot.entries.keys.filterNot { it in migratableKeys }.sorted()
            )
        )
    }

    fun fingerprint(
        ownerMarker: String?,
        entries: Map<String, WorkspacePreferenceValue>
    ): String {
        val buffer = ByteArrayOutputStream()
        DataOutputStream(buffer).use { output ->
            fun writeString(value: String) {
                val encoded = value.toByteArray(Charsets.UTF_8)
                output.writeInt(encoded.size)
                output.write(encoded)
            }
            output.writeBoolean(ownerMarker != null)
            ownerMarker?.let { writeString(it) }
            output.writeInt(entries.size)
            entries.toSortedMap().forEach { (key, value) ->
                writeString(key)
                when (value) {
                    is WorkspacePreferenceValue.Text -> {
                        output.writeByte(1)
                        writeString(value.value)
                    }
                    is WorkspacePreferenceValue.Integer -> {
                        output.writeByte(2)
                        output.writeInt(value.value)
                    }
                    is WorkspacePreferenceValue.LongInteger -> {
                        output.writeByte(3)
                        output.writeLong(value.value)
                    }
                    is WorkspacePreferenceValue.Decimal -> {
                        output.writeByte(4)
                        output.writeInt(value.value.toRawBits())
                    }
                    is WorkspacePreferenceValue.Flag -> {
                        output.writeByte(5)
                        output.writeBoolean(value.value)
                    }
                    is WorkspacePreferenceValue.TextSet -> {
                        output.writeByte(6)
                        val sorted = value.value.sorted()
                        output.writeInt(sorted.size)
                        sorted.forEach { writeString(it) }
                    }
                }
            }
        }
        val bytes = MessageDigest.getInstance("SHA-256").digest(buffer.toByteArray())
        return bytes.joinToString("") { "%02x".format(it.toInt() and 0xff) }
    }

    private fun blocked(reason: WorkspaceMigrationDecision.Reason) =
        WorkspaceMigrationDecision.Blocked(reason)
}

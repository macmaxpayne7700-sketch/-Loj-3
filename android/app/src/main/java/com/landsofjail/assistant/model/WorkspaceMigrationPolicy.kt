package com.landsofjail.assistant.model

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
        if (targetOwner !is LocalProfileOwnership.Guest && targetOwner !is LocalProfileOwnership.Account) {
            return blocked(WorkspaceMigrationDecision.Reason.INVALID_TARGET_OWNER)
        }
        if (snapshot.entries.isEmpty()) return blocked(WorkspaceMigrationDecision.Reason.EMPTY_SNAPSHOT)
        val approval = authorization ?: return blocked(WorkspaceMigrationDecision.Reason.MISSING_AUTHORIZATION)
        if (approval.targetOwner != targetOwner) return blocked(WorkspaceMigrationDecision.Reason.AUTHORIZATION_TARGET_MISMATCH)
        if (approval.sourceFingerprint != snapshot.fingerprint) return blocked(WorkspaceMigrationDecision.Reason.SNAPSHOT_CHANGED)
        if (!approval.backupVerified) return blocked(WorkspaceMigrationDecision.Reason.BACKUP_NOT_VERIFIED)
        if (!approval.explicitLegacyAdoptionConfirmed) {
            return blocked(WorkspaceMigrationDecision.Reason.LEGACY_ADOPTION_NOT_CONFIRMED)
        }

        val sourceOwner = LocalProfileOwnershipPolicy.parse(snapshot.ownerMarker, snapshot.hasLocalData)
        when (sourceOwner) {
            is LocalProfileOwnership.Account -> {
                if (targetOwner !is LocalProfileOwnership.Account || sourceOwner.userId != targetOwner.userId) {
                    return blocked(WorkspaceMigrationDecision.Reason.SOURCE_OWNED_BY_ANOTHER_ACCOUNT)
                }
            }
            LocalProfileOwnership.UnclaimedLegacy -> Unit // only explicit, backed-up adoption may claim it
            LocalProfileOwnership.Guest -> {
                if (targetOwner !is LocalProfileOwnership.Guest) {
                    return blocked(WorkspaceMigrationDecision.Reason.SOURCE_OWNED_BY_ANOTHER_ACCOUNT)
                }
            }
            LocalProfileOwnership.Invalid -> return blocked(WorkspaceMigrationDecision.Reason.SOURCE_OWNED_BY_ANOTHER_ACCOUNT)
        }

        val selected = snapshot.entries.filterKeys { it in migratableKeys }
        val destinations = selected.keys.map { WorkspaceStorageNamespace.playerKey(targetOwner, it) }
        if (destinations.any { it in existingTargetKeys }) {
            return blocked(WorkspaceMigrationDecision.Reason.TARGET_ALREADY_CONTAINS_DATA)
        }
        val copies = selected.entries.map { (key, value) ->
            WorkspacePreferenceCopy(key, WorkspaceStorageNamespace.playerKey(targetOwner, key), value)
        }
        return WorkspaceMigrationDecision.Ready(
            WorkspaceMigrationPlan(
                targetOwner = targetOwner,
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
        val canonical = buildString {
            append(ownerMarker ?: "<missing>").append('\n')
            entries.toSortedMap().forEach { (key, value) ->
                append(key).append('=')
                when (value) {
                    is WorkspacePreferenceValue.Text -> append("s:").append(value.value)
                    is WorkspacePreferenceValue.Integer -> append("i:").append(value.value)
                    is WorkspacePreferenceValue.LongInteger -> append("l:").append(value.value)
                    is WorkspacePreferenceValue.Decimal -> append("f:").append(value.value.toRawBits())
                    is WorkspacePreferenceValue.Flag -> append("b:").append(value.value)
                    is WorkspacePreferenceValue.TextSet -> append("ss:").append(value.value.sorted().joinToString("\u001f"))
                }
                append('\n')
            }
        }
        val bytes = MessageDigest.getInstance("SHA-256").digest(canonical.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it.toInt() and 0xff) }
    }

    private fun blocked(reason: WorkspaceMigrationDecision.Reason) =
        WorkspaceMigrationDecision.Blocked(reason)
}

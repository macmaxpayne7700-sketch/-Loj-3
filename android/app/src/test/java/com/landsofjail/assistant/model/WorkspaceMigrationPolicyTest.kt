package com.landsofjail.assistant.model

import org.junit.Assert.*
import org.junit.Test

class WorkspaceMigrationPolicyTest {
    private val accountA = LocalProfileOwnership.Account("11111111-1111-4111-8111-111111111111")
    private val accountB = LocalProfileOwnership.Account("22222222-2222-4222-8222-222222222222")

    private fun snapshot(marker: String? = null) = LegacyWorkspaceSnapshot(
        marker,
        mapOf(
            "heroes" to WorkspacePreferenceValue.Text("[hero]"),
            "current_power" to WorkspacePreferenceValue.LongInteger(123456L),
            "alliance_workspace" to WorkspacePreferenceValue.Flag(true),
            "gift_codes_cache" to WorkspacePreferenceValue.Text("cache-only")
        )
    )

    private fun authorization(
        data: LegacyWorkspaceSnapshot,
        target: LocalProfileOwnership = accountA,
        backup: Boolean = true,
        confirmed: Boolean = true,
        fingerprint: String = data.fingerprint
    ) = WorkspaceMigrationAuthorization(target, fingerprint, backup, confirmed)

    private fun ready(data: LegacyWorkspaceSnapshot, target: LocalProfileOwnership = accountA) =
        WorkspaceMigrationPolicy.plan(data, target, authorization(data, target)) as WorkspaceMigrationDecision.Ready

    @Test fun copiesOnlyWhitelistedPlayerKeys() {
        val data = snapshot()
        val plan = ready(data).plan
        assertEquals(setOf("heroes", "current_power", "alliance_workspace"), plan.copies.map { it.sourceKey }.toSet())
        assertEquals(listOf("gift_codes_cache"), plan.ignoredKeys)
    }

    @Test fun preservesOriginalPreferenceTypes() {
        val plan = ready(snapshot()).plan
        assertTrue(plan.copies.first { it.sourceKey == "current_power" }.value is WorkspacePreferenceValue.LongInteger)
        assertTrue(plan.copies.first { it.sourceKey == "alliance_workspace" }.value is WorkspacePreferenceValue.Flag)
    }

    @Test fun destinationKeysAreOwnerScoped() {
        val plan = ready(snapshot()).plan
        assertTrue(plan.copies.all { it.targetKey.startsWith("11111111-1111-4111-8111-111111111111:") })
    }

    @Test fun missingAuthorizationBlocksMigration() {
        val result = WorkspaceMigrationPolicy.plan(snapshot(), accountA, null)
        assertEquals(WorkspaceMigrationDecision.Reason.MISSING_AUTHORIZATION, (result as WorkspaceMigrationDecision.Blocked).reason)
    }

    @Test fun changedSnapshotInvalidatesAuthorization() {
        val data = snapshot()
        val changed = data.copy(entries = data.entries + ("resources" to WorkspacePreferenceValue.Text("new")))
        val result = WorkspaceMigrationPolicy.plan(changed, accountA, authorization(data))
        assertEquals(WorkspaceMigrationDecision.Reason.SNAPSHOT_CHANGED, (result as WorkspaceMigrationDecision.Blocked).reason)
    }

    @Test fun backupMustBeVerified() {
        val data = snapshot()
        val result = WorkspaceMigrationPolicy.plan(data, accountA, authorization(data, backup = false))
        assertEquals(WorkspaceMigrationDecision.Reason.BACKUP_NOT_VERIFIED, (result as WorkspaceMigrationDecision.Blocked).reason)
    }

    @Test fun legacyAdoptionRequiresExplicitConfirmation() {
        val data = snapshot()
        val result = WorkspaceMigrationPolicy.plan(data, accountA, authorization(data, confirmed = false))
        assertEquals(WorkspaceMigrationDecision.Reason.LEGACY_ADOPTION_NOT_CONFIRMED, (result as WorkspaceMigrationDecision.Blocked).reason)
    }

    @Test fun anotherAccountsDataCannotBeClaimed() {
        val data = snapshot("account:22222222-2222-4222-8222-222222222222")
        val result = WorkspaceMigrationPolicy.plan(data, accountA, authorization(data))
        assertEquals(WorkspaceMigrationDecision.Reason.SOURCE_OWNED_BY_ANOTHER_ACCOUNT, (result as WorkspaceMigrationDecision.Blocked).reason)
    }

    @Test fun accountDataCannotBeCopiedToGuest() {
        val data = snapshot("account:11111111-1111-4111-8111-111111111111")
        val result = WorkspaceMigrationPolicy.plan(data, LocalProfileOwnership.Guest, authorization(data, LocalProfileOwnership.Guest))
        assertEquals(WorkspaceMigrationDecision.Reason.SOURCE_OWNED_BY_ANOTHER_ACCOUNT, (result as WorkspaceMigrationDecision.Blocked).reason)
    }

    @Test fun guestDataCanOnlyRemainGuest() {
        val data = snapshot("guest")
        assertTrue(WorkspaceMigrationPolicy.plan(data, LocalProfileOwnership.Guest, authorization(data, LocalProfileOwnership.Guest)) is WorkspaceMigrationDecision.Ready)
        val denied = WorkspaceMigrationPolicy.plan(data, accountA, authorization(data))
        assertEquals(WorkspaceMigrationDecision.Reason.SOURCE_OWNED_BY_ANOTHER_ACCOUNT, (denied as WorkspaceMigrationDecision.Blocked).reason)
    }

    @Test fun existingDestinationPreventsOverwrite() {
        val data = snapshot()
        val destination = WorkspaceStorageNamespace.playerKey(accountA, "heroes")
        val result = WorkspaceMigrationPolicy.plan(data, accountA, authorization(data), setOf(destination))
        assertEquals(WorkspaceMigrationDecision.Reason.TARGET_ALREADY_CONTAINS_DATA, (result as WorkspaceMigrationDecision.Blocked).reason)
    }

    @Test fun sourceIsAlwaysPreservedByThePlan() {
        assertTrue(ready(snapshot()).plan.preserveLegacySource)
    }

    @Test fun invalidOwnerMarkerFailsClosed() {
        val data = snapshot("account:not-a-uuid")
        val result = WorkspaceMigrationPolicy.plan(data, accountA, authorization(data))
        assertEquals(WorkspaceMigrationDecision.Reason.SOURCE_OWNED_BY_ANOTHER_ACCOUNT, (result as WorkspaceMigrationDecision.Blocked).reason)
    }

    @Test fun emptySnapshotIsNotMigrated() {
        val data = LegacyWorkspaceSnapshot(null, emptyMap())
        val result = WorkspaceMigrationPolicy.plan(data, accountA, authorization(data))
        assertEquals(WorkspaceMigrationDecision.Reason.EMPTY_SNAPSHOT, (result as WorkspaceMigrationDecision.Blocked).reason)
    }

    @Test fun invalidTargetOwnerIsRejected() {
        val data = snapshot()
        val result = WorkspaceMigrationPolicy.plan(data, LocalProfileOwnership.UnclaimedLegacy, authorization(data, LocalProfileOwnership.UnclaimedLegacy))
        assertEquals(WorkspaceMigrationDecision.Reason.INVALID_TARGET_OWNER, (result as WorkspaceMigrationDecision.Blocked).reason)
    }

    @Test fun fingerprintIsOrderIndependentButValueSensitive() {
        val first = mapOf("a" to WorkspacePreferenceValue.Text("one"), "b" to WorkspacePreferenceValue.Integer(2))
        val reversed = linkedMapOf("b" to WorkspacePreferenceValue.Integer(2), "a" to WorkspacePreferenceValue.Text("one"))
        assertEquals(WorkspaceMigrationPolicy.fingerprint(null, first), WorkspaceMigrationPolicy.fingerprint(null, reversed))
        assertNotEquals(
            WorkspaceMigrationPolicy.fingerprint(null, first),
            WorkspaceMigrationPolicy.fingerprint(null, first + ("a" to WorkspacePreferenceValue.Text("two")))
        )
    }

    @Test fun valueTypeIsPartOfFingerprint() {
        val text = mapOf("power" to WorkspacePreferenceValue.Text("42"))
        val number = mapOf("power" to WorkspacePreferenceValue.LongInteger(42L))
        assertNotEquals(WorkspaceMigrationPolicy.fingerprint(null, text), WorkspaceMigrationPolicy.fingerprint(null, number))
    }
    @Test fun uppercaseAccountUuidIsCanonicalizedForDestination() {
        val data = snapshot("account:11111111-1111-4111-8111-111111111111")
        val uppercase = LocalProfileOwnership.Account(accountA.userId.uppercase())
        val approval = authorization(data, uppercase)
        val result = WorkspaceMigrationPolicy.plan(data, uppercase, approval) as WorkspaceMigrationDecision.Ready
        assertEquals(accountA, result.plan.targetOwner)
        assertTrue(result.plan.copies.all { it.targetKey.startsWith(accountA.userId + ":") })
    }

    @Test fun malformedTargetUuidReturnsBlockedInsteadOfThrowing() {
        val data = snapshot()
        val invalid = LocalProfileOwnership.Account("not-a-uuid")
        val result = WorkspaceMigrationPolicy.plan(data, invalid, authorization(data, invalid))
        assertEquals(WorkspaceMigrationDecision.Reason.INVALID_TARGET_OWNER, (result as WorkspaceMigrationDecision.Blocked).reason)
    }

    @Test fun cacheOnlySnapshotDoesNotProduceEmptyReadyPlan() {
        val data = LegacyWorkspaceSnapshot(null, mapOf("gift_codes_cache" to WorkspacePreferenceValue.Text("cache")))
        val result = WorkspaceMigrationPolicy.plan(data, accountA, authorization(data))
        assertEquals(WorkspaceMigrationDecision.Reason.EMPTY_SNAPSHOT, (result as WorkspaceMigrationDecision.Blocked).reason)
    }

    @Test fun stringSetFingerprintDoesNotDependOnSetIterationOrder() {
        val first = mapOf("set" to WorkspacePreferenceValue.TextSet(linkedSetOf("a", "b", "c")))
        val second = mapOf("set" to WorkspacePreferenceValue.TextSet(linkedSetOf("c", "a", "b")))
        assertEquals(WorkspaceMigrationPolicy.fingerprint(null, first), WorkspaceMigrationPolicy.fingerprint(null, second))
    }

    @Test fun delimiterCharactersCannotCreateFingerprintCollisions() {
        val first = mapOf("x" to WorkspacePreferenceValue.Text("a\\nb=y"))
        val second = mapOf("x" to WorkspacePreferenceValue.Text("a"), "b" to WorkspacePreferenceValue.Text("y"))
        assertNotEquals(WorkspaceMigrationPolicy.fingerprint(null, first), WorkspaceMigrationPolicy.fingerprint(null, second))
    }

}

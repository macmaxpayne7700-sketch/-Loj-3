package com.landsofjail.assistant.data

import android.content.Context
import com.landsofjail.assistant.model.SavedPlayerProfile
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LocalProfileRestoreRecoveryCoordinatorTest {
    private val targetId = "profile_12345678"
    private val otherId = "profile_87654321"
    private val accountId = "11111111-1111-4111-8111-111111111111"
    private val json = Json { ignoreUnknownKeys = true }

    private fun context(): Context = RuntimeEnvironment.getApplication().also {
        File(it.noBackupFilesDir, "local_profile_restore_recovery_v1").deleteRecursively()
        File(it.noBackupFilesDir, "local_profile_restore_images_v1").deleteRecursively()
        File(it.filesDir, "profile-backup-images").deleteRecursively()
    }

    private fun localPreferences(context: Context) =
        context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE).also { prefs ->
            prefs.edit().clear()
                .putString("active_profile_id", targetId)
                .putBoolean("gorilla_history_profile_migrated_v1", true)
                .putBoolean("progression_profile_migrated_$targetId", true)
                .commit()
        }

    private fun profile(name: String, id: String) = SavedPlayerProfile(id = id, name = name)

    private fun prepareCommitted(
        context: Context,
        profilePreferences: android.content.SharedPreferences,
        syncPreferences: android.content.SharedPreferences,
        previousProfiles: List<SavedPlayerProfile>,
        previousCoach: String?,
        previousOwnership: String
    ): LocalProfileRestoreRecoveryStore.Snapshot {
        val operation = "restore_coord123"
        val imageProfile = profile(targetId, targetId)
        val manifest = LocalProfileRestoreImageStore(context).prepare(
            targetId,
            accountId,
            operation,
            LocalProfileRestoreImageInspector.inspect(context, imageProfile, 1_800_000_000_000L)
        )!!
        val store = LocalProfileRestoreRecoveryStore(context)
        val captured = store.captureAdditionalPreferences(
            profilePreferences, syncPreferences, targetId, accountId
        )
        val snapshot = store.prepare(
            profileId = targetId,
            accountId = accountId,
            operationId = operation,
            profileJson = json.encodeToString(previousProfiles),
            progressionJson = previousCoach,
            ownershipRegistryJson = previousOwnership,
            additionalPreferences = captured,
            imageManifest = manifest,
            cloudProfileJson = """{"id":"$targetId","name":"Cloud"}""",
            cloudProgressionJson = null,
            cloudOwnerUserId = accountId,
            cloudUpdatedAt = "cloud-revision-rollback"
        )!!
        return store.markCommitted(targetId, accountId, operation)!!
    }

    @Test
    fun rollbackRestoresOnlyTargetAndPreservesNewProfilesAndExactCoachAndCloudStatus() {
        val context = context()
        val profilePrefs = localPreferences(context)
        val syncPrefs = context.getSharedPreferences(
            CloudProfileSyncStatusStore.PREFERENCES_NAME, Context.MODE_PRIVATE
        )
        val statusStore = CloudProfileSyncStatusStore(syncPrefs)
        assertTrue(statusStore.writeExact(CloudProfileSyncStatusStore.Status(
            targetId, accountId, CloudProfileSyncStatusStore.State.ERROR, 10L, "old scoped"
        )))
        val oldScopedRaw = syncPrefs.getString("profile:$targetId:account:$accountId", null)
        val oldLegacyRaw = """{"legacy":"preserve-exactly"}"""
        syncPrefs.edit().putString("profile:$targetId", oldLegacyRaw).commit()

        val previousTarget = profile("Local before cloud", targetId)
        val previousOther = profile("Other at snapshot", otherId)
        val previousOwnership = """{"$targetId":"guest","$otherId":"guest"}"""
        profilePrefs.edit()
            .putString("player_profiles_v1", json.encodeToString(listOf(previousTarget, previousOther)))
            .putString("progression_profile_$targetId", """{"goal":"local-before"}""")
            .putString(ProfileOwnershipStore.KEY, previousOwnership)
            .commit()

        val journal = prepareCommitted(
            context, profilePrefs, syncPrefs,
            listOf(previousTarget, previousOther),
            """{"goal":"local-before"}""",
            previousOwnership
        )

        val addedAfterSnapshot = profile("Added after snapshot", "profile_new12345")
        val cloudTarget = profile("Cloud version", targetId)
        val newOwnership = ProfileOwnershipRegistry(mapOf(
            targetId to "account:$accountId",
            otherId to "guest",
            addedAfterSnapshot.id to "guest"
        ))
        ProfileOwnershipStore(profilePrefs).persist(newOwnership)
        profilePrefs.edit()
            .putString("player_profiles_v1", json.encodeToString(listOf(cloudTarget, previousOther, addedAfterSnapshot)))
            .putString("progression_profile_$targetId", """{"goal":"cloud"}""")
            .putString("active_profile_id", otherId)
            .commit()
        assertTrue(statusStore.writeExact(CloudProfileSyncStatusStore.Status(
            targetId, accountId, CloudProfileSyncStatusStore.State.SYNCED, 99L, "cloud"
        )))

        val coordinator = LocalProfileRestoreRecoveryCoordinator(
            context, profilePrefs, syncPrefs, json
        )
        assertTrue(coordinator.restoreLocalCopy(targetId, accountId))

        val restored = json.decodeFromString<List<SavedPlayerProfile>>(
            profilePrefs.getString("player_profiles_v1", "[]")!!
        )
        assertEquals(previousTarget, restored.single { it.id == targetId })
        assertEquals(previousOther, restored.single { it.id == otherId })
        assertEquals(addedAfterSnapshot, restored.single { it.id == addedAfterSnapshot.id })
        assertEquals(3, restored.size)
        assertEquals("""{"goal":"local-before"}""", profilePrefs.getString("progression_profile_$targetId", null))
        assertEquals("guest", ProfileOwnershipStore(profilePrefs).read().markers[targetId])
        assertEquals("guest", ProfileOwnershipStore(profilePrefs).read().markers[addedAfterSnapshot.id])
        assertEquals(otherId, profilePrefs.getString("active_profile_id", null))
        assertEquals(oldScopedRaw, syncPrefs.getString("profile:$targetId:account:$accountId", null))
        assertEquals(oldLegacyRaw, syncPrefs.getString("profile:$targetId", null))
        assertNull(LocalProfileRestoreRecoveryStore(context).read(targetId, accountId))
        assertFalse(journal.state == LocalProfileRestoreRecoveryStore.State.PREPARED)
    }

    @Test
    fun rollbackRemovesTargetWhenItWasAbsentFromSnapshotWithoutRemovingOtherProfiles() {
        val context = context()
        val profilePrefs = localPreferences(context)
        val syncPrefs = context.getSharedPreferences(
            CloudProfileSyncStatusStore.PREFERENCES_NAME, Context.MODE_PRIVATE
        )
        val previousOther = profile("Other local", otherId)
        val previousOwnership = """{"$otherId":"guest"}"""
        profilePrefs.edit().putString("active_profile_id", otherId).commit()
        profilePrefs.edit()
            .putString("player_profiles_v1", json.encodeToString(listOf(previousOther)))
            .putString(ProfileOwnershipStore.KEY, previousOwnership)
            .commit()

        val operation = "restore_absent123"
        val manifest = LocalProfileRestoreImageStore(context).prepare(
            targetId, accountId, operation,
            LocalProfileRestoreImageInspector.inspect(context, profile(targetId, targetId), 1_800_000_000_000L)
        )!!
        val recovery = LocalProfileRestoreRecoveryStore(context)
        val captured = recovery.captureAdditionalPreferences(profilePrefs, syncPrefs, targetId, accountId)
        recovery.prepare(
            targetId, accountId, operation, null, null, previousOwnership,
            captured, manifest, """{"id":"$targetId"}""", null, accountId, "cloud-revision-absent"
        )!!
        recovery.markCommitted(targetId, accountId, operation)!!

        val currentOwnership = ProfileOwnershipRegistry(mapOf(
            targetId to "account:$accountId",
            otherId to "guest"
        ))
        ProfileOwnershipStore(profilePrefs).persist(currentOwnership)
        profilePrefs.edit().putString(
            "player_profiles_v1",
            json.encodeToString(listOf(profile("Cloud target", targetId), previousOther))
        ).commit()

        assertTrue(LocalProfileRestoreRecoveryCoordinator(context, profilePrefs, syncPrefs, json)
            .restoreLocalCopy(targetId, accountId))
        val restored = json.decodeFromString<List<SavedPlayerProfile>>(
            profilePrefs.getString("player_profiles_v1", "[]")!!
        )
        assertEquals(listOf(previousOther), restored)
        assertFalse(ProfileOwnershipStore(profilePrefs).read().markers.containsKey(targetId))
        assertEquals("guest", ProfileOwnershipStore(profilePrefs).read().markers[otherId])
        assertFalse(profilePrefs.contains("progression_profile_$targetId"))
    }
    @Test
    fun preparedJournalWithExactCommittedOperationMarkerIsReconciledBeforeRollback() {
        val context = context()
        val profilePrefs = localPreferences(context)
        val syncPrefs = context.getSharedPreferences(
            CloudProfileSyncStatusStore.PREFERENCES_NAME, Context.MODE_PRIVATE
        )
        val oldTarget = profile("Before interrupted cloud restore", targetId)
        val oldOwnership = """{"$targetId":"guest"}"""
        profilePrefs.edit()
            .putString("player_profiles_v1", json.encodeToString(listOf(oldTarget)))
            .putString(ProfileOwnershipStore.KEY, oldOwnership)
            .putString("progression_profile_$targetId", """{"goal":"old"}""")
            .commit()

        val operation = "restore_prepared1"
        val manifest = LocalProfileRestoreImageStore(context).prepare(
            targetId, accountId, operation,
            LocalProfileRestoreImageInspector.inspect(context, oldTarget, 1_800_000_000_000L)
        )!!
        val recovery = LocalProfileRestoreRecoveryStore(context)
        val captured = recovery.captureAdditionalPreferences(profilePrefs, syncPrefs, targetId, accountId)
        assertNotNull(recovery.prepare(
            targetId, accountId, operation,
            json.encodeToString(listOf(oldTarget)),
            """{"goal":"old"}""",
            oldOwnership,
            captured,
            manifest,
            """{"id":"$targetId","name":"Cloud"}""",
            null,
            accountId,
            "cloud-revision-prepared"
        ))

        val cloudTarget = profile("Cloud committed before process death", targetId)
        profilePrefs.edit()
            .putString("player_profiles_v1", json.encodeToString(listOf(cloudTarget)))
            .putString("progression_profile_$targetId", """{"goal":"cloud"}""")
            .putString("restore_operation_$targetId", recovery.operationMarkerValue(
                targetId, accountId, operation
            ))
            .putString(ProfileOwnershipStore.KEY, """{"$targetId":"account:$accountId"}""")
            .commit()

        assertEquals(
            LocalProfileRestoreRecoveryStore.State.PREPARED,
            recovery.read(targetId, accountId)?.state
        )
        assertTrue(LocalProfileRestoreRecoveryCoordinator(context, profilePrefs, syncPrefs, json)
            .restoreLocalCopy(targetId, accountId))
        val restored = json.decodeFromString<List<SavedPlayerProfile>>(
            profilePrefs.getString("player_profiles_v1", "[]")!!
        )
        assertEquals(listOf(oldTarget), restored)
        assertEquals("""{"goal":"old"}""", profilePrefs.getString("progression_profile_$targetId", null))
        assertFalse(profilePrefs.contains("restore_operation_$targetId"))
    }

    @Test
    fun keepCloudCopyVerifiesProfileCoachOwnershipAndPublishesExactSyncedRevision() {
        val context = context()
        val profilePrefs = localPreferences(context)
        val syncPrefs = context.getSharedPreferences(
            CloudProfileSyncStatusStore.PREFERENCES_NAME, Context.MODE_PRIVATE
        )
        val oldLocal = profile("Local before interrupted restore", targetId)
        profilePrefs.edit()
            .putString("player_profiles_v1", json.encodeToString(listOf(oldLocal)))
            .putString(ProfileOwnershipStore.KEY, """{"$targetId":"guest"}""")
            .putString("progression_profile_$targetId", """{"goal":"local"}""")
            .commit()

        val cloudProfile = profile("Cloud committed", targetId)
        val operation = "restore_keepcloud1"
        val imageManifest = LocalProfileRestoreImageStore(context).prepare(
            targetId,
            accountId,
            operation,
            LocalProfileRestoreImageInspector.inspect(context, oldLocal, 1_800_000_000_000L)
        )!!
        val store = LocalProfileRestoreRecoveryStore(context)
        val captured = store.captureAdditionalPreferences(profilePrefs, syncPrefs, targetId, accountId)
        assertNotNull(store.prepare(
            targetId,
            accountId,
            operation,
            json.encodeToString(listOf(oldLocal)),
            """{"goal":"local"}""",
            """{"$targetId":"guest"}""",
            captured,
            imageManifest,
            json.encodeToString(cloudProfile),
            """{"goal":"cloud"}""",
            accountId,
            "cloud-revision-keep"
        ))

        profilePrefs.edit()
            .putString("player_profiles_v1", json.encodeToString(listOf(cloudProfile)))
            .putString("progression_profile_$targetId", """{"goal":"cloud"}""")
            .putString(ProfileOwnershipStore.KEY, """{"$targetId":"account:$accountId"}""")
            .putString("restore_operation_$targetId", store.operationMarkerValue(
                targetId, accountId, operation
            ))
            .commit()
        assertNotNull(store.markCommitted(targetId, accountId, operation))

        val coordinator = LocalProfileRestoreRecoveryCoordinator(
            context, profilePrefs, syncPrefs, json
        )
        assertFalse(coordinator.keepCloudCopy(targetId, "22222222-2222-4222-8222-222222222222"))
        assertTrue(coordinator.keepCloudCopy(targetId, accountId))

        assertEquals(
            listOf(cloudProfile),
            json.decodeFromString<List<SavedPlayerProfile>>(
                profilePrefs.getString("player_profiles_v1", "[]")!!
            )
        )
        assertEquals("""{"goal":"cloud"}""", profilePrefs.getString("progression_profile_$targetId", null))
        assertEquals("account:$accountId", ProfileOwnershipStore(profilePrefs).read().markers[targetId])
        assertFalse(profilePrefs.contains("restore_operation_$targetId"))
        val status = CloudProfileSyncStatusStore(syncPrefs).readScopedWithoutMigration(targetId, accountId)
        assertNotNull(status)
        assertEquals(CloudProfileSyncStatusStore.State.SYNCED, status?.state)
        assertEquals("cloud-revision-keep", status?.remoteRevision)
        assertNull(store.read(targetId, accountId))
    }

    @Test
    fun preparedWithoutOperationMarkerRetainsExactLocalCopyAndResolvesJournal() {
        val context = context()
        val profilePrefs = localPreferences(context)
        val syncPrefs = context.getSharedPreferences(
            CloudProfileSyncStatusStore.PREFERENCES_NAME, Context.MODE_PRIVATE
        )
        val localTarget = profile("Local unchanged", targetId)
        val localProfiles = json.encodeToString(listOf(localTarget))
        val coach = """{"goal":"local-unchanged"}"""
        val ownership = """{"$targetId":"guest"}"""
        profilePrefs.edit()
            .putString("player_profiles_v1", localProfiles)
            .putString("progression_profile_$targetId", coach)
            .putString(ProfileOwnershipStore.KEY, ownership)
            .commit()

        val operation = "restore_localkeep1"
        val imageManifest = LocalProfileRestoreImageStore(context).prepare(
            targetId, accountId, operation,
            LocalProfileRestoreImageInspector.inspect(context, localTarget, 1_800_000_000_000L)
        )!!
        val store = LocalProfileRestoreRecoveryStore(context)
        assertNotNull(store.prepare(
            targetId, accountId, operation, localProfiles, coach, ownership,
            store.captureAdditionalPreferences(profilePrefs, syncPrefs, targetId, accountId),
            imageManifest, """{"id":"$targetId","name":"Cloud"}""", null,
            accountId, "cloud-revision-not-committed"
        ))

        // The active selection is a live UI choice and is intentionally excluded.
        profilePrefs.edit().putString("active_profile_id", otherId).commit()
        val coordinator = LocalProfileRestoreRecoveryCoordinator(
            context, profilePrefs, syncPrefs, json
        )
        assertTrue(coordinator.keepLocalCopyWhenPrepared(targetId, accountId))
        assertEquals(localProfiles, profilePrefs.getString("player_profiles_v1", null))
        assertEquals(coach, profilePrefs.getString("progression_profile_$targetId", null))
        assertEquals(ownership, profilePrefs.getString(ProfileOwnershipStore.KEY, null))
        assertEquals(otherId, profilePrefs.getString("active_profile_id", null))
        assertFalse(store.hasAnyUnresolved())
        assertNull(store.read(targetId, accountId))
    }

    @Test
    fun preparedWithoutMarkerRefusesLocalRetentionWhenCapturedDataChanged() {
        val context = context()
        val profilePrefs = localPreferences(context)
        val syncPrefs = context.getSharedPreferences(
            CloudProfileSyncStatusStore.PREFERENCES_NAME, Context.MODE_PRIVATE
        )
        val localTarget = profile("Local before interruption", targetId)
        val localProfiles = json.encodeToString(listOf(localTarget))
        val coach = """{"goal":"local-before"}"""
        val ownership = """{"$targetId":"guest"}"""
        profilePrefs.edit()
            .putString("player_profiles_v1", localProfiles)
            .putString("progression_profile_$targetId", coach)
            .putString(ProfileOwnershipStore.KEY, ownership)
            .commit()

        val operation = "restore_localchange1"
        val imageManifest = LocalProfileRestoreImageStore(context).prepare(
            targetId, accountId, operation,
            LocalProfileRestoreImageInspector.inspect(context, localTarget, 1_800_000_000_000L)
        )!!
        val store = LocalProfileRestoreRecoveryStore(context)
        assertNotNull(store.prepare(
            targetId, accountId, operation, localProfiles, coach, ownership,
            store.captureAdditionalPreferences(profilePrefs, syncPrefs, targetId, accountId),
            imageManifest, """{"id":"$targetId","name":"Cloud"}""", null,
            accountId, "cloud-revision-not-committed"
        ))

        profilePrefs.edit().putString("progression_profile_$targetId", """{"goal":"changed"}""").commit()
        val coordinator = LocalProfileRestoreRecoveryCoordinator(
            context, profilePrefs, syncPrefs, json
        )
        assertFalse(coordinator.keepLocalCopyWhenPrepared(targetId, accountId))
        assertEquals(
            LocalProfileRestoreRecoveryStore.State.PREPARED,
            store.read(targetId, accountId)?.state
        )
        assertTrue(store.hasAnyUnresolved())
    }

    @Test
    fun preparedWithoutMarkerRefusesRetentionWhenStaleMarkerExists() {
        val context = context()
        val profilePrefs = localPreferences(context)
        val syncPrefs = context.getSharedPreferences(
            CloudProfileSyncStatusStore.PREFERENCES_NAME, Context.MODE_PRIVATE
        )
        val target = profile("Local unchanged", targetId)
        val profiles = json.encodeToString(listOf(target))
        val coach = """{"goal":"local"}"""
        val ownership = """{"$targetId":"guest"}"""
        profilePrefs.edit()
            .putString("player_profiles_v1", profiles)
            .putString("progression_profile_$targetId", coach)
            .putString(ProfileOwnershipStore.KEY, ownership)
            .commit()
        val operation = "restore_stalemarker1"
        val images = LocalProfileRestoreImageStore(context).prepare(
            targetId, accountId, operation,
            LocalProfileRestoreImageInspector.inspect(context, target, 1_800_000_000_000L)
        )!!
        val store = LocalProfileRestoreRecoveryStore(context)
        assertNotNull(store.prepare(
            targetId, accountId, operation, profiles, coach, ownership,
            store.captureAdditionalPreferences(profilePrefs, syncPrefs, targetId, accountId),
            images, """{"id":"$targetId"}""", null, accountId, "revision"
        ))
        profilePrefs.edit().putString("restore_operation_$targetId", """{"stale":true}""").commit()

        assertFalse(LocalProfileRestoreRecoveryCoordinator(context, profilePrefs, syncPrefs, json)
            .keepLocalCopyWhenPrepared(targetId, accountId))
        assertEquals(
            LocalProfileRestoreRecoveryStore.State.PREPARED,
            store.read(targetId, accountId)?.state
        )
    }

    @Test
    fun preparedWithoutMarkerRefusesRetentionWhenMarkerHasUnexpectedPreferenceType() {
        val context = context()
        val profilePrefs = localPreferences(context)
        val syncPrefs = context.getSharedPreferences(
            CloudProfileSyncStatusStore.PREFERENCES_NAME, Context.MODE_PRIVATE
        )
        val target = profile("Local unchanged", targetId)
        val profiles = json.encodeToString(listOf(target))
        val coach = """{"goal":"local"}"""
        val ownership = """{"$targetId":"guest"}"""
        profilePrefs.edit()
            .putString("player_profiles_v1", profiles)
            .putString("progression_profile_$targetId", coach)
            .putString(ProfileOwnershipStore.KEY, ownership)
            .commit()
        val operation = "restore_badmarker1"
        val images = LocalProfileRestoreImageStore(context).prepare(
            targetId, accountId, operation,
            LocalProfileRestoreImageInspector.inspect(context, target, 1_800_000_000_000L)
        )!!
        val store = LocalProfileRestoreRecoveryStore(context)
        assertNotNull(store.prepare(
            targetId, accountId, operation, profiles, coach, ownership,
            store.captureAdditionalPreferences(profilePrefs, syncPrefs, targetId, accountId),
            images, """{"id":"$targetId"}""", null, accountId, "revision"
        ))

        // A non-string marker must not be interpreted as an absent marker.
        profilePrefs.edit().putInt("restore_operation_$targetId", 7).commit()

        assertFalse(LocalProfileRestoreRecoveryCoordinator(context, profilePrefs, syncPrefs, json)
            .keepLocalCopyWhenPrepared(targetId, accountId))
        assertEquals(
            LocalProfileRestoreRecoveryStore.State.PREPARED,
            store.read(targetId, accountId)?.state
        )
        assertTrue(store.hasAnyUnresolved())
    }

    @Test
    fun preparedRestoreLocalCopyRefusesUnexpectedMarkerTypeAndKeepsJournal() {
        val context = context()
        val profilePrefs = localPreferences(context)
        val syncPrefs = context.getSharedPreferences(
            CloudProfileSyncStatusStore.PREFERENCES_NAME, Context.MODE_PRIVATE
        )
        val target = profile("Local unchanged", targetId)
        val profiles = json.encodeToString(listOf(target))
        val coach = """{"goal":"local"}"""
        val ownership = """{"$targetId":"guest"}"""
        profilePrefs.edit()
            .putString("player_profiles_v1", profiles)
            .putString("progression_profile_$targetId", coach)
            .putString(ProfileOwnershipStore.KEY, ownership)
            .commit()
        val operation = "restore_badlocalmark1"
        val images = LocalProfileRestoreImageStore(context).prepare(
            targetId, accountId, operation,
            LocalProfileRestoreImageInspector.inspect(context, target, 1_800_000_000_000L)
        )!!
        val store = LocalProfileRestoreRecoveryStore(context)
        assertNotNull(store.prepare(
            targetId, accountId, operation, profiles, coach, ownership,
            store.captureAdditionalPreferences(profilePrefs, syncPrefs, targetId, accountId),
            images, """{"id":"$targetId"}""", null, accountId, "revision"
        ))
        profilePrefs.edit().putInt("restore_operation_$targetId", 9).commit()

        val coordinator = LocalProfileRestoreRecoveryCoordinator(context, profilePrefs, syncPrefs, json)
        assertFalse(coordinator.restoreLocalCopy(targetId, accountId))
        assertEquals(LocalProfileRestoreRecoveryStore.State.PREPARED, store.read(targetId, accountId)?.state)
        assertTrue(store.hasAnyUnresolved())
        assertEquals(profiles, profilePrefs.getString("player_profiles_v1", null))
    }

    @Test
    fun preparedKeepCloudCopyRefusesUnexpectedMarkerTypeAndKeepsJournal() {
        val context = context()
        val profilePrefs = localPreferences(context)
        val syncPrefs = context.getSharedPreferences(
            CloudProfileSyncStatusStore.PREFERENCES_NAME, Context.MODE_PRIVATE
        )
        val target = profile("Local unchanged", targetId)
        val profiles = json.encodeToString(listOf(target))
        val coach = """{"goal":"local"}"""
        val ownership = """{"$targetId":"guest"}"""
        profilePrefs.edit()
            .putString("player_profiles_v1", profiles)
            .putString("progression_profile_$targetId", coach)
            .putString(ProfileOwnershipStore.KEY, ownership)
            .commit()
        val operation = "restore_badcloudmark1"
        val images = LocalProfileRestoreImageStore(context).prepare(
            targetId, accountId, operation,
            LocalProfileRestoreImageInspector.inspect(context, target, 1_800_000_000_000L)
        )!!
        val store = LocalProfileRestoreRecoveryStore(context)
        assertNotNull(store.prepare(
            targetId, accountId, operation, profiles, coach, ownership,
            store.captureAdditionalPreferences(profilePrefs, syncPrefs, targetId, accountId),
            images, """{"id":"$targetId"}""", null, accountId, "revision"
        ))
        profilePrefs.edit().putInt("restore_operation_$targetId", 11).commit()

        val coordinator = LocalProfileRestoreRecoveryCoordinator(context, profilePrefs, syncPrefs, json)
        assertFalse(coordinator.keepCloudCopy(targetId, accountId))
        assertEquals(LocalProfileRestoreRecoveryStore.State.PREPARED, store.read(targetId, accountId)?.state)
        assertTrue(store.hasAnyUnresolved())
        assertEquals(profiles, profilePrefs.getString("player_profiles_v1", null))
    }


    @Test
    fun failedCloudStatusRollbackKeepsCommittedJournalAndDoesNotCleanUp() {
        val context = context()
        val profilePrefs = localPreferences(context)
        val syncPrefs = context.getSharedPreferences(
            CloudProfileSyncStatusStore.PREFERENCES_NAME, Context.MODE_PRIVATE
        )
        val localTarget = profile("Local snapshot survives status failure", targetId)
        val localProfiles = json.encodeToString(listOf(localTarget))
        val coach = """{"goal":"local-coach"}"""
        val ownership = """{"$targetId":"guest"}"""
        profilePrefs.edit()
            .putString("player_profiles_v1", localProfiles)
            .putString("progression_profile_$targetId", coach)
            .putString(ProfileOwnershipStore.KEY, ownership)
            .commit()
        val snapshot = prepareCommitted(
            context, profilePrefs, syncPrefs, listOf(localTarget), coach, ownership
        )

        val coordinator = LocalProfileRestoreRecoveryCoordinator(
            context, profilePrefs, syncPrefs, json,
            restoreCapturedSyncStatusForTest = { _, _, _, _ -> false }
        )

        assertFalse(coordinator.restoreLocalCopy(targetId, accountId))
        val recovery = LocalProfileRestoreRecoveryStore(context)
        assertEquals(
            LocalProfileRestoreRecoveryStore.State.COMMITTED,
            recovery.read(targetId, accountId)?.state
        )
        assertEquals(snapshot.operationId, recovery.read(targetId, accountId)?.operationId)
        assertTrue(recovery.hasAnyUnresolved())
        assertEquals(localProfiles, profilePrefs.getString("player_profiles_v1", null))
        assertEquals(coach, profilePrefs.getString("progression_profile_$targetId", null))
        assertEquals(ownership, profilePrefs.getString(ProfileOwnershipStore.KEY, null))
        assertTrue("The journal and its image archive must remain available for retry",
            File(context.noBackupFilesDir, "local_profile_restore_recovery_v1").listFiles()
                ?.isNotEmpty() == true
        )
    }
}

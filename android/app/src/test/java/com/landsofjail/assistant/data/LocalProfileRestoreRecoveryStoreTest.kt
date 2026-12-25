package com.landsofjail.assistant.data

import android.content.Context
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import java.security.MessageDigest

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LocalProfileRestoreRecoveryStoreTest {
    private val profileId = "profile_12345678"
    private val accountA = "11111111-1111-4111-8111-111111111111"
    private val accountB = "22222222-2222-4222-8222-222222222222"

    private fun context(): Context = RuntimeEnvironment.getApplication().also {
        File(it.noBackupFilesDir, "local_profile_restore_recovery_v1").deleteRecursively()
        File(it.noBackupFilesDir, "local_profile_restore_images_v1").deleteRecursively()
        File(it.filesDir, "analysis-captures").deleteRecursively()
    }

    private fun preferences(id: String = profileId, account: String = accountA) = mapOf(
        "active_profile_id" to LocalProfileRestoreRecoveryStore.PreferenceValue.string(id),
        "gorilla_history_profile_migrated_v1" to LocalProfileRestoreRecoveryStore.PreferenceValue.boolean(true),
        "gorilla_damage_log_v1" to LocalProfileRestoreRecoveryStore.PreferenceValue.absent(),
        "progression_profile_migrated_$id" to LocalProfileRestoreRecoveryStore.PreferenceValue.boolean(false),
        "restore_operation_$id" to LocalProfileRestoreRecoveryStore.PreferenceValue.absent(),
        "${CloudProfileSyncStatusStore.PREFERENCES_NAME}:profile:$id:account:$account" to LocalProfileRestoreRecoveryStore.PreferenceValue.absent(),
        "${CloudProfileSyncStatusStore.PREFERENCES_NAME}:profile:$id" to LocalProfileRestoreRecoveryStore.PreferenceValue.absent()
    )

    private fun emptyImageManifest(
        operation: String,
        profile: String = profileId,
        account: String = accountA
    ): LocalProfileRestoreImageStore.Manifest {
        val app = RuntimeEnvironment.getApplication()
        val emptyProfile = com.landsofjail.assistant.model.SavedPlayerProfile(
            id = profile, name = "Recovery", analyses = emptyList()
        )
        val report = LocalProfileRestoreImageInspector.inspect(app, emptyProfile, 1_800_000_000_000L)
        return LocalProfileRestoreImageStore(app) { 1_800_000_000_000L }
            .prepare(profile, account, operation, report)!!
    }

    private fun prepare(store: LocalProfileRestoreRecoveryStore, operation: String = "restore_123456") =
        store.prepare(
            profileId = profileId,
            accountId = accountA,
            operationId = operation,
            profileJson = """{"name":"Local","power":123}""",
            progressionJson = """{"profileId":"$profileId","goal":"local"}""",
            ownershipRegistryJson = """{"$profileId":"guest"}""",
            additionalPreferences = preferences(),
            imageManifest = emptyImageManifest(operation),
            cloudProfileJson = """{"id":"$profileId"}""",
            cloudProgressionJson = null,
            cloudOwnerUserId = accountA,
            cloudUpdatedAt = "2026-12-24T00:00:00Z"
        )

    @Test
    fun preparedSnapshotSurvivesStoreRecreationAndPreservesRawValues() {
        val context = context()
        assertNotNull(prepare(LocalProfileRestoreRecoveryStore(context)) )
        val reopened = LocalProfileRestoreRecoveryStore(context)
        val snapshot = reopened.read(profileId, accountA)
        assertEquals(LocalProfileRestoreRecoveryStore.State.PREPARED, snapshot?.state)
        assertEquals("""{"name":"Local","power":123}""", snapshot?.profileJson)
        assertEquals("""{"profileId":"$profileId","goal":"local"}""", snapshot?.progressionJson)
        assertEquals("""{"$profileId":"guest"}""", snapshot?.ownershipRegistryJson)
    }

    @Test
    fun absentProfileAndCoachProgressionAreRepresentedExplicitly() {
        val store = LocalProfileRestoreRecoveryStore(context())
        val snapshot = store.prepare(profileId, accountA, "restore_absent1", null, null, null, preferences(), emptyImageManifest("restore_absent1"), """{"id":"$profileId"}""", null, accountA, "2026-12-24T00:00:00Z")
        assertNotNull(snapshot)
        assertNull(store.read(profileId, accountA)?.profileJson)
        assertNull(store.read(profileId, accountA)?.progressionJson)
    }

    @Test
    fun journalIsScopedToProfileAndAccount() {
        val store = LocalProfileRestoreRecoveryStore(context())
        assertNotNull(prepare(store))
        assertNull(store.read(profileId, accountB))
        assertNull(store.read("profile_87654321", accountA))
    }

    @Test
    fun unresolvedPreparedOrCommittedSnapshotCannotBeOverwritten() {
        val store = LocalProfileRestoreRecoveryStore(context())
        assertNotNull(prepare(store))
        assertFalse(store.resolve(profileId, accountA, "restore_123456"))
        assertNull(store.prepare(profileId, accountA, "restore_second1", "{}", null, null, preferences(), emptyImageManifest("restore_second1"), """{"id":"$profileId"}""", null, accountA, "2026-12-24T00:00:00Z"))
        assertNotNull(store.markCommitted(profileId, accountA, "restore_123456"))
        assertNull(store.prepare(profileId, accountA, "restore_third123", "{}", null, null, preferences(), emptyImageManifest("restore_third123"), """{"id":"$profileId"}""", null, accountA, "2026-12-24T00:00:00Z"))
    }

    @Test
    fun commitTransitionRequiresMatchingOperationAndPreparedState() {
        val store = LocalProfileRestoreRecoveryStore(context())
        assertNotNull(prepare(store))
        assertNull(store.markCommitted(profileId, accountA, "restore_other12"))
        val committed = store.markCommitted(profileId, accountA, "restore_123456")
        assertEquals(LocalProfileRestoreRecoveryStore.State.COMMITTED, committed?.state)
        assertNull(store.markCommitted(profileId, accountA, "restore_123456"))
    }

    @Test
    fun reconcileRequiresExactDurableMarkerAndKeepsPreparedOnMismatch() {
        val store = LocalProfileRestoreRecoveryStore(context())
        assertNotNull(prepare(store))
        assertNull(store.reconcileCommitted(profileId, accountA, "restore_123456", null))
        assertNull(store.reconcileCommitted(profileId, accountA, "restore_123456", "{}"))
        val wrongOperation = store.operationMarkerValue(profileId, accountA, "restore_other12")
        assertNull(store.reconcileCommitted(profileId, accountA, "restore_123456", wrongOperation))
        assertEquals(LocalProfileRestoreRecoveryStore.State.PREPARED, store.read(profileId, accountA)?.state)
    }

    @Test
    fun matchingDurableMarkerReconcilesPreparedJournalButDoesNotResolveIt() {
        val store = LocalProfileRestoreRecoveryStore(context())
        assertNotNull(prepare(store))
        assertEquals(
            "restore_operation_$profileId",
            store.operationMarkerPreferenceKey(profileId)
        )
        val marker = store.operationMarkerValue(profileId, accountA, "restore_123456")
        val reconciled = store.reconcileCommitted(profileId, accountA, "restore_123456", marker)
        assertEquals(LocalProfileRestoreRecoveryStore.State.COMMITTED, reconciled?.state)
        assertNotNull("Journal must remain until an explicit recovery decision", store.read(profileId, accountA))
        assertTrue(store.hasAnyUnresolved())
    }

    @Test
    fun explicitResolveIsRequiredAndMustMatchOperation() {
        val store = LocalProfileRestoreRecoveryStore(context())
        assertNotNull(prepare(store))
        assertFalse(store.resolve(profileId, accountA, "restore_other12"))
        assertNotNull(store.read(profileId, accountA))
        // PREPARED journals must remain available until the profile write is verified.
        assertFalse(store.resolve(profileId, accountA, "restore_123456"))
        assertNotNull(store.markCommitted(profileId, accountA, "restore_123456"))
        assertTrue(store.resolve(profileId, accountA, "restore_123456"))
        assertNull(store.read(profileId, accountA))
        assertFalse("Journal and its durable images must both be resolved", store.hasAnyUnresolved())
    }

    @Test
    fun corruptJournalIsRejectedAndRetainedForDiagnosis() {
        val context = context()
        val store = LocalProfileRestoreRecoveryStore(context)
        assertNotNull(prepare(store))
        val directory = File(context.noBackupFilesDir, "local_profile_restore_recovery_v1")
        val file = File(directory, "$accountA-$profileId.restore.json")
        file.writeText("""{"body":"tampered","sha256":"0000"}""")
        assertNull(LocalProfileRestoreRecoveryStore(context).read(profileId, accountA))
        assertTrue("Corrupt journal must not be deleted automatically", file.exists())
        assertNull(store.prepare(profileId, accountA, "restore_second1", "{}", null, null, preferences(), emptyImageManifest("restore_second1"), """{"id":"$profileId"}""", null, accountA, "2026-12-24T00:00:00Z"))
    }

    @Test
    fun recoveryPointRetainsCoachAbsenceAndOwnershipAbsenceSeparately() {
        val store = LocalProfileRestoreRecoveryStore(context())
        assertNotNull(store.prepare(profileId, accountA, "restore_empty01", """{"id":"$profileId"}""", null, null, preferences(), emptyImageManifest("restore_empty01"), """{"id":"$profileId"}""", null, accountA, "2026-12-24T00:00:00Z"))
        val snapshot = store.read(profileId, accountA)
        assertNotNull(snapshot?.profileJson)
        assertNull(snapshot?.progressionJson)
        assertNull(snapshot?.ownershipRegistryJson)
    }

    @Test
    fun startupGateIsClearOnlyWhenRecoveryDirectoryIsEmpty() {
        val context = context()
        val store = LocalProfileRestoreRecoveryStore(context)
        assertFalse(store.hasAnyUnresolved())
        assertNotNull(prepare(store))
        assertTrue(store.hasAnyUnresolved())
        assertTrue(LocalProfileRestoreRecoveryStore(context).hasAnyUnresolved())
    }

    @Test
    fun startupGateTreatsCorruptAndUnknownEntriesAsUnresolved() {
        val context = context()
        val store = LocalProfileRestoreRecoveryStore(context)
        val directory = File(context.noBackupFilesDir, "local_profile_restore_recovery_v1")
        File(directory, "unrecognized.restore.json.bak").writeText("broken")
        assertTrue(store.hasAnyUnresolved())
    }

    @Test
    fun startupGateRemainsClosedAfterCorruptJournalRead() {
        val context = context()
        val store = LocalProfileRestoreRecoveryStore(context)
        assertNotNull(prepare(store))
        val file = File(
            File(context.noBackupFilesDir, "local_profile_restore_recovery_v1"),
            "$accountA-$profileId.restore.json"
        )
        file.writeText("corrupt")
        assertNull(store.read(profileId, accountA))
        assertTrue(store.hasAnyUnresolved())
    }

    @Test
    fun readAllReturnsEveryPendingSnapshotForRecoveryUi() {
        val context = context()
        val store = LocalProfileRestoreRecoveryStore(context)
        val secondProfile = "profile_87654321"
        assertNotNull(prepare(store))
        assertNotNull(store.prepare(
            profileId = secondProfile,
            accountId = accountB,
            operationId = "restore_second1",
            profileJson = """{"name":"Second local"}""",
            progressionJson = null,
            ownershipRegistryJson = null,
            additionalPreferences = preferences(secondProfile, accountB),
            imageManifest = emptyImageManifest("restore_second1", secondProfile, accountB),
            cloudProfileJson = """{"id":"$secondProfile"}""",
            cloudProgressionJson = null,
            cloudOwnerUserId = accountB,
            cloudUpdatedAt = "2026-12-24T00:00:00Z"
        ))
        val snapshots = store.readAll()
        assertEquals(2, snapshots.size)
        assertEquals(setOf(profileId, secondProfile), snapshots.map { it.profileId }.toSet())
        assertEquals(setOf(accountA, accountB), snapshots.map { it.accountId }.toSet())
    }

    @Test
    fun readAllFailsClosedInsteadOfReturningPartialListWhenAnyJournalIsCorrupt() {
        val context = context()
        val store = LocalProfileRestoreRecoveryStore(context)
        assertNotNull(prepare(store))
        val directory = File(context.noBackupFilesDir, "local_profile_restore_recovery_v1")
        File(directory, "$accountB-profile_87654321.restore.json").writeText("corrupt")
        try {
            store.readAll()
            fail("A corrupt journal must prevent a misleading partial recovery list")
        } catch (_: IllegalStateException) {
            assertTrue(store.hasAnyUnresolved())
        }
    }

    @Test
    fun readAllFailsClosedOnUnknownDirectoryEntry() {
        val context = context()
        val store = LocalProfileRestoreRecoveryStore(context)
        val directory = File(context.noBackupFilesDir, "local_profile_restore_recovery_v1")
        File(directory, "unexpected.tmp").writeText("unknown")
        try {
            store.readAll()
            fail("Unknown entries must not be silently ignored")
        } catch (_: IllegalStateException) {
            assertTrue(store.hasAnyUnresolved())
        }
    }
    @Test
    fun v2SnapshotPreservesTypedPreferenceValuesAndExplicitAbsence() {
        val store = LocalProfileRestoreRecoveryStore(context())
        val original = preferences()
        assertNotNull(prepare(store))
        val snapshot = store.read(profileId, accountA)!!
        assertTrue(snapshot.preferenceStateCaptured)
        assertEquals(original, snapshot.additionalPreferences)
        assertEquals(LocalProfileRestoreRecoveryStore.PreferenceType.STRING,
            snapshot.additionalPreferences.getValue("active_profile_id").type)
        assertEquals(LocalProfileRestoreRecoveryStore.PreferenceType.BOOLEAN,
            snapshot.additionalPreferences.getValue("gorilla_history_profile_migrated_v1").type)
        assertEquals(LocalProfileRestoreRecoveryStore.PreferenceType.ABSENT,
            snapshot.additionalPreferences.getValue("gorilla_damage_log_v1").type)
    }

    @Test
    fun prepareRejectsMissingRequiredPreferenceKey() {
        val store = LocalProfileRestoreRecoveryStore(context())
        try {
            store.prepare(profileId, accountA, "restore_missing1", "{}", null, null,
                preferences().minus("gorilla_damage_log_v1"),
                LocalProfileRestoreImageStore.Manifest(
                    "restore_missing1", profileId, accountA, 1L, emptyList(), "0".repeat(64), 0L
                ),
                """{"id":"$profileId"}""", null, accountA, "2026-12-24T00:00:00Z")
            fail("A complete rollback snapshot must include every tracked preference key")
        } catch (_: IllegalArgumentException) {
            assertFalse(store.hasAnyUnresolved())
        }
    }

    @Test
    fun legacyV1JournalRemainsReadableButCannotBeCommittedAsFullRollback() {
        val context = context()
        val body = org.json.JSONObject()
            .put("version", 1)
            .put("operationId", "restore_legacy1")
            .put("profileId", profileId)
            .put("accountId", accountA)
            .put("savedAtMs", 123L)
            .put("state", "PREPARED")
            .put("profileJson", """{"name":"legacy"}""")
            .put("progressionJson", org.json.JSONObject.NULL)
            .put("ownershipRegistryJson", org.json.JSONObject.NULL)
            .toString()
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(body.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        val envelope = org.json.JSONObject().put("body", body).put("sha256", digest).toString()
        val directory = File(context.noBackupFilesDir, "local_profile_restore_recovery_v1").apply { mkdirs() }
        File(directory, "$accountA-$profileId.restore.json").writeText(envelope)

        val store = LocalProfileRestoreRecoveryStore(context)
        val snapshot = store.read(profileId, accountA)
        assertNotNull(snapshot)
        assertFalse(snapshot!!.preferenceStateCaptured)
        assertTrue(snapshot.additionalPreferences.isEmpty())
        assertNull(store.markCommitted(profileId, accountA, "restore_legacy1"))
        assertEquals(LocalProfileRestoreRecoveryStore.State.PREPARED, store.read(profileId, accountA)?.state)
    }

    @Test
    fun v2JournalRejectsWrongPreferenceTypeEvenWithRecomputedDigest() {
        val context = context()
        assertNotNull(prepare(LocalProfileRestoreRecoveryStore(context)))
        val file = File(
            File(context.noBackupFilesDir, "local_profile_restore_recovery_v1"),
            "$accountA-$profileId.restore.json"
        )
        val envelope = org.json.JSONObject(file.readText())
        val body = org.json.JSONObject(envelope.getString("body"))
        val prefs = body.getJSONObject("additionalPreferences")
        prefs.put("gorilla_history_profile_migrated_v1",
            org.json.JSONObject().put("type", "BOOLEAN").put("value", "true"))
        val changedBody = body.toString()
        val changedDigest = MessageDigest.getInstance("SHA-256")
            .digest(changedBody.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        file.writeText(org.json.JSONObject().put("body", changedBody).put("sha256", changedDigest).toString())

        assertNull(LocalProfileRestoreRecoveryStore(context).read(profileId, accountA))
        assertTrue("Malformed journal must remain available for diagnosis", file.exists())
        assertTrue(LocalProfileRestoreRecoveryStore(context).hasAnyUnresolved())
    }

    @Test
    fun preferenceCapturePreservesActualSharedPreferencesTypesAndAbsence() {
        val context = context()
        val prefs = context.getSharedPreferences("restore-source", Context.MODE_PRIVATE)
        prefs.edit()
            .putString("active_profile_id", profileId)
            .putBoolean("gorilla_history_profile_migrated_v1", true)
            .putBoolean("progression_profile_migrated_$profileId", false)
            .remove("gorilla_damage_log_v1")
            .commit()
        val captured = LocalProfileRestoreRecoveryStore(context)
            .captureAdditionalPreferences(
                prefs,
                context.getSharedPreferences(CloudProfileSyncStatusStore.PREFERENCES_NAME, Context.MODE_PRIVATE),
                profileId,
                accountA
            )
        assertEquals(preferences(), captured)
    }

    @Test
    fun preferenceCaptureRejectsUnexpectedStoredTypeInsteadOfGuessing() {
        val context = context()
        val prefs = context.getSharedPreferences("restore-wrong-type", Context.MODE_PRIVATE)
        prefs.edit().putString("gorilla_history_profile_migrated_v1", "true").commit()
        try {
            LocalProfileRestoreRecoveryStore(context).captureAdditionalPreferences(
                prefs,
                context.getSharedPreferences(CloudProfileSyncStatusStore.PREFERENCES_NAME, Context.MODE_PRIVATE),
                profileId,
                accountA
            )
            fail("A preference with the wrong SharedPreferences type must fail closed")
        } catch (_: ClassCastException) {
            assertTrue(true)
        }
    }

    @Test
    fun preferenceCapturePreservesExistingRestoreOperationMarker() {
        val context = context()
        val prefs = context.getSharedPreferences("restore-existing-marker", Context.MODE_PRIVATE)
        val priorMarker = """{"version":2,"profileId":"$profileId","accountId":"$accountA","operationId":"restore_previous1"}"""
        prefs.edit().putString("restore_operation_$profileId", priorMarker).commit()
        val captured = LocalProfileRestoreRecoveryStore(context)
            .captureAdditionalPreferences(
                prefs,
                context.getSharedPreferences(CloudProfileSyncStatusStore.PREFERENCES_NAME, Context.MODE_PRIVATE),
                profileId,
                accountA
            )
        assertEquals(
            LocalProfileRestoreRecoveryStore.PreferenceValue.string(priorMarker),
            captured.getValue("restore_operation_$profileId")
        )
    }

    @Test
    fun v4JournalBindsImageManifestAndSanitizedCloudSnapshot() {
        val store = LocalProfileRestoreRecoveryStore(context())
        val snapshot = prepare(store)!!
        assertTrue(snapshot.preferenceStateCaptured)
        assertTrue(snapshot.imageManifestCaptured)
        assertEquals(0, snapshot.imageCount)
        assertEquals(0L, snapshot.imageTotalBytes)
        assertEquals(64, snapshot.imageManifestSha256!!.length)
        assertEquals("""{"id":"$profileId"}""", snapshot.cloudProfileJson)
        assertNull(snapshot.cloudProgressionJson)
        assertEquals(accountA, snapshot.cloudOwnerUserId)
        assertEquals("2026-12-24T00:00:00Z", snapshot.cloudUpdatedAt)
        assertTrue(snapshot.cloudSnapshotCaptured)
        assertEquals(snapshot, store.read(profileId, accountA))
    }

    @Test
    fun previousV2JournalIsReadableButCannotBeCommittedWithoutImageManifest() {
        val context = context()
        val body = org.json.JSONObject()
            .put("version", 2)
            .put("operationId", "restore_legacy2")
            .put("profileId", profileId)
            .put("accountId", accountA)
            .put("savedAtMs", 123L)
            .put("state", "PREPARED")
            .put("profileJson", """{"name":"legacy"}""")
            .put("progressionJson", org.json.JSONObject.NULL)
            .put("ownershipRegistryJson", org.json.JSONObject.NULL)
            .put("preferenceStateCaptured", true)
            .put("additionalPreferences", org.json.JSONObject().apply {
                put("active_profile_id", org.json.JSONObject().put("type", "STRING").put("value", profileId))
                put("gorilla_history_profile_migrated_v1", org.json.JSONObject().put("type", "BOOLEAN").put("value", true))
                put("gorilla_damage_log_v1", org.json.JSONObject().put("type", "ABSENT"))
                put("progression_profile_migrated_$profileId", org.json.JSONObject().put("type", "BOOLEAN").put("value", false))
                put("restore_operation_$profileId", org.json.JSONObject().put("type", "ABSENT"))
            })
            .toString()
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(body.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        val envelope = org.json.JSONObject().put("body", body).put("sha256", digest).toString()
        val directory = File(context.noBackupFilesDir, "local_profile_restore_recovery_v1").apply { mkdirs() }
        File(directory, "$accountA-$profileId.restore.json").writeText(envelope)

        val store = LocalProfileRestoreRecoveryStore(context)
        val snapshot = store.read(profileId, accountA)
        assertNotNull(snapshot)
        assertTrue(snapshot!!.preferenceStateCaptured)
        assertFalse(snapshot.imageManifestCaptured)
        assertNull(snapshot.imageManifestSha256)
        assertNull(store.markCommitted(profileId, accountA, "restore_legacy2"))
        assertEquals(LocalProfileRestoreRecoveryStore.State.PREPARED, store.read(profileId, accountA)?.state)
    }

    @Test
    fun journalReadAndCommitFailClosedWhenDurableImageCopyIsCorrupted() {
        val context = context()
        val sourceDirectory = File(context.filesDir, "analysis-captures").apply { mkdirs() }
        val source = File(sourceDirectory, "12345678-1234-1234-1234-123456789abc.jpg")
            .apply { writeBytes(ByteArray(1024) { it.toByte() }) }
        val profile = com.landsofjail.assistant.model.SavedPlayerProfile(
            id = profileId,
            name = "Local",
            analyses = listOf(
                com.landsofjail.assistant.model.ScreenshotAnalysis(
                    id = "analysis_123456",
                    analyzedAtIso = java.time.Instant.ofEpochMilli(1_799_996_400_000L).toString(),
                    imageUriString = android.net.Uri.fromFile(source).toString()
                )
            )
        )
        val report = LocalProfileRestoreImageInspector.inspect(context, profile, 1_800_000_000_000L)
        val imageStore = LocalProfileRestoreImageStore(context) { 1_800_000_000_000L }
        val manifest = imageStore.prepare(profileId, accountA, "restore_image123", report)!!
        val store = LocalProfileRestoreRecoveryStore(context)
        val snapshot = store.prepare(
            profileId, accountA, "restore_image123", """{"id":"$profileId"}""", null, null,
            preferences(), manifest,
            cloudProfileJson = """{"id":"$profileId"}""",
            cloudProgressionJson = null,
            cloudOwnerUserId = accountA,
            cloudUpdatedAt = "2026-12-24T00:00:00Z"
        )
        assertNotNull(snapshot)
        val imagePath = "local_profile_restore_images_v1/" + accountA + "/" + profileId +
            "/restore_image123/" + manifest.images.single().fileName
        val imageFile = File(context.noBackupFilesDir, imagePath)
        imageFile.writeBytes(byteArrayOf(7, 7, 7))
        assertNull(store.read(profileId, accountA))
        assertNull(store.markCommitted(profileId, accountA, "restore_image123"))
        assertTrue(store.hasAnyUnresolved())
        assertTrue("Corrupted recovery image must be retained for diagnosis", imageFile.exists())
    }

    @Test
    fun orphanedImageManifestBlocksStartupWhenJournalWasNeverWritten() {
        val context = context()
        val profile = com.landsofjail.assistant.model.SavedPlayerProfile(
            id = profileId, name = "No images", analyses = emptyList()
        )
        val report = LocalProfileRestoreImageInspector.inspect(context, profile, 1_800_000_000_000L)
        assertNotNull(
            LocalProfileRestoreImageStore(context) { 1_800_000_000_000L }
                .prepare(profileId, accountA, "restore_orphan1", report)
        )
        assertTrue(LocalProfileRestoreRecoveryStore(context).hasAnyUnresolved())
    }

    @Test
    fun readAllRejectsImageOperationWithoutMatchingRecoveryJournal() {
        val context = context()
        val profile = com.landsofjail.assistant.model.SavedPlayerProfile(
            id = profileId, name = "No images", analyses = emptyList()
        )
        val report = LocalProfileRestoreImageInspector.inspect(context, profile, 1_800_000_000_000L)
        assertNotNull(
            LocalProfileRestoreImageStore(context) { 1_800_000_000_000L }
                .prepare(profileId, accountA, "restore_orphan1", report)
        )
        try {
            LocalProfileRestoreRecoveryStore(context).readAll()
            fail("An image-only recovery operation must not be hidden from recovery enumeration")
        } catch (_: IllegalStateException) {
            assertTrue(true)
        }
    }

    @Test
    fun preferenceCapturePreservesScopedAndLegacyCloudSyncStatus() {
        val context = context()
        val profilePrefs = context.getSharedPreferences("restore-sync-source", Context.MODE_PRIVATE)
        val syncPrefs = context.getSharedPreferences(CloudProfileSyncStatusStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        val scopedKey = "profile:$profileId:account:$accountA"
        val legacyKey = "profile:$profileId"
        val scopedValue = """{"profileId":"$profileId","accountId":"$accountA","state":"ERROR","updatedAtMs":12}"""
        val legacyValue = """{"profileId":"$profileId","accountId":"$accountA","state":"QUEUED","updatedAtMs":10}"""
        syncPrefs.edit().putString(scopedKey, scopedValue).putString(legacyKey, legacyValue).commit()

        val captured = LocalProfileRestoreRecoveryStore(context)
            .captureAdditionalPreferences(profilePrefs, syncPrefs, profileId, accountA)
        assertEquals(
            LocalProfileRestoreRecoveryStore.PreferenceValue.string(scopedValue),
            captured.getValue("${CloudProfileSyncStatusStore.PREFERENCES_NAME}:$scopedKey")
        )
        assertEquals(
            LocalProfileRestoreRecoveryStore.PreferenceValue.string(legacyValue),
            captured.getValue("${CloudProfileSyncStatusStore.PREFERENCES_NAME}:$legacyKey")
        )
    }

    @Test
    fun preferenceCaptureRejectsUnexpectedCloudSyncStatusType() {
        val context = context()
        val profilePrefs = context.getSharedPreferences("restore-sync-wrong-type", Context.MODE_PRIVATE)
        val syncPrefs = context.getSharedPreferences(CloudProfileSyncStatusStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        syncPrefs.edit().putBoolean("profile:$profileId:account:$accountA", true).commit()
        try {
            LocalProfileRestoreRecoveryStore(context)
                .captureAdditionalPreferences(profilePrefs, syncPrefs, profileId, accountA)
            fail("A cloud sync status stored with a non-string type must fail closed")
        } catch (_: ClassCastException) {
            assertTrue(true)
        }
    }

    @Test
    fun v3JournalRemainsReadableButCannotBeCommittedWithoutCloudCopy() {
        val context = context()
        val manifest = emptyImageManifest("restore_previous3")
        val values = preferences()
        val preferenceJson = org.json.JSONObject()
        values.forEach { (key, value) ->
            val item = org.json.JSONObject().put("type", value.type.name)
            when (value.type) {
                LocalProfileRestoreRecoveryStore.PreferenceType.ABSENT -> Unit
                LocalProfileRestoreRecoveryStore.PreferenceType.STRING -> item.put("value", value.stringValue)
                LocalProfileRestoreRecoveryStore.PreferenceType.BOOLEAN -> item.put("value", value.booleanValue)
            }
            preferenceJson.put(key, item)
        }
        val body = org.json.JSONObject()
            .put("version", 3)
            .put("operationId", "restore_previous3")
            .put("profileId", profileId)
            .put("accountId", accountA)
            .put("savedAtMs", 123L)
            .put("state", "PREPARED")
            .put("profileJson", """{"id":"$profileId"}""")
            .put("progressionJson", org.json.JSONObject.NULL)
            .put("ownershipRegistryJson", org.json.JSONObject.NULL)
            .put("preferenceStateCaptured", true)
            .put("additionalPreferences", preferenceJson)
            .put("imageManifestSha256", manifest.manifestSha256)
            .put("imageCount", manifest.images.size)
            .put("imageTotalBytes", manifest.totalBytes)
            .put("imageManifestCaptured", true)
            .toString()
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(body.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        val envelope = org.json.JSONObject().put("body", body).put("sha256", digest).toString()
        val directory = File(context.noBackupFilesDir, "local_profile_restore_recovery_v1").apply { mkdirs() }
        File(directory, "$accountA-$profileId.restore.json").writeText(envelope)

        val store = LocalProfileRestoreRecoveryStore(context)
        val snapshot = store.read(profileId, accountA)
        assertNotNull(snapshot)
        assertTrue(snapshot!!.imageManifestCaptured)
        assertFalse(snapshot.cloudSnapshotCaptured)
        assertNull(snapshot.cloudProfileJson)
        assertNull(store.markCommitted(profileId, accountA, "restore_previous3"))
    }

    @Test
    fun prepareRejectsCloudSnapshotContainingUntrustedImageUri() {
        val store = LocalProfileRestoreRecoveryStore(context())
        val fakeManifest = LocalProfileRestoreImageStore.Manifest(
            "restore_clouduri1", profileId, accountA, 1L, emptyList(), "0".repeat(64), 0L
        )
        try {
            store.prepare(
                profileId, accountA, "restore_clouduri1", "{}", null, null,
                preferences(), fakeManifest,
                cloudProfileJson = """{"id":"$profileId","analyses":[{"id":"analysis_123","imageUriString":"content://remote/image"}]}""",
                cloudProgressionJson = null,
                cloudOwnerUserId = accountA,
                cloudUpdatedAt = "2026-12-24T00:00:00Z"
            )
            fail("Cloud image URIs must not be trusted or stored in the recovery copy")
        } catch (_: IllegalArgumentException) {
            assertFalse(store.hasAnyUnresolved())
        }
    }

    @Test
    fun v4JournalPreservesIncomingCloudCoachSnapshotExactly() {
        val store = LocalProfileRestoreRecoveryStore(context())
        val operation = "restore_cloudcoach1"
        val cloudProfile = """{"id":"$profileId","name":"Cloud","analyses":[]}"""
        val cloudCoach = """{"profileId":"$profileId","goal":"cloud"}"""
        val manifest = emptyImageManifest(operation)
        val snapshot = store.prepare(
            profileId, accountA, operation, """{"id":"$profileId","name":"Local"}""", null, null,
            preferences(), manifest,
            cloudProfileJson = cloudProfile,
            cloudProgressionJson = cloudCoach,
            cloudOwnerUserId = accountA,
            cloudUpdatedAt = "cloud-revision-42"
        )!!
        assertEquals(cloudProfile, snapshot.cloudProfileJson)
        assertEquals(cloudCoach, snapshot.cloudProgressionJson)
        assertEquals(snapshot, store.read(profileId, accountA))
    }


    @Test
    fun resolutionCleanupCanResumeAfterImageArchiveWasDeletedBeforeJournal() {
        val context = context()
        val store = LocalProfileRestoreRecoveryStore(context)
        val operation = "restore_cleanup1"
        assertNotNull(prepare(store, operation))

        assertNotNull(store.markCommitted(profileId, accountA, operation))
        val applied = store.markResolutionApplied(profileId, accountA, operation)
        assertEquals(LocalProfileRestoreRecoveryStore.State.RESOLUTION_APPLIED, applied?.state)

        // Simulate process death after the entire image archive was deleted,
        // but before the RESOLUTION_APPLIED journal itself was removed.
        val imageArchive = File(
            context.noBackupFilesDir,
            "local_profile_restore_images_v1/$accountA/$profileId/$operation"
        )
        assertTrue(imageArchive.isDirectory)
        assertTrue(imageArchive.deleteRecursively())
        assertFalse(imageArchive.exists())
        val reopened = LocalProfileRestoreRecoveryStore(context)
        assertEquals(
            LocalProfileRestoreRecoveryStore.State.RESOLUTION_APPLIED,
            reopened.read(profileId, accountA)?.state
        )
        assertTrue(reopened.readAll().isEmpty())
        assertFalse(LocalProfileRestoreImageStore(context).hasAnyUnresolved())
        assertFalse(reopened.hasAnyUnresolved())
        assertNull(reopened.read(profileId, accountA))
    }

    @Test
    fun resolveRemovesImageArchiveBeforeDeletingTheRecoveryJournal() {
        val context = context()
        val store = LocalProfileRestoreRecoveryStore(context)
        val operation = "restore_cleanup2"
        assertNotNull(prepare(store, operation))

        assertNotNull(store.markCommitted(profileId, accountA, operation))
        assertTrue(store.resolve(profileId, accountA, operation))
        assertFalse(store.hasAnyUnresolved())
        assertNull(store.read(profileId, accountA))
    }

    @Test
    fun capturedProfilePreferencesRestoreExactValuesAndAbsenceWithoutTouchingCloudKeys() {
        val context = context()
        val store = LocalProfileRestoreRecoveryStore(context)
        val snapshot = prepare(store)!!
        val prefs = context.getSharedPreferences("restore-exact-target", Context.MODE_PRIVATE)
        val scopedCloudKey = "${CloudProfileSyncStatusStore.PREFERENCES_NAME}:profile:$profileId:account:$accountA"
        val legacyCloudKey = "${CloudProfileSyncStatusStore.PREFERENCES_NAME}:profile:$profileId"
        prefs.edit()
            .putString("active_profile_id", "profile_other123")
            .putBoolean("gorilla_history_profile_migrated_v1", false)
            .putString("gorilla_damage_log_v1", "new-damage")
            .putBoolean("progression_profile_migrated_$profileId", true)
            .putString("restore_operation_$profileId", "new-operation")
            .putString(scopedCloudKey, "leave-scoped-alone")
            .putString(legacyCloudKey, "leave-legacy-alone")
            .commit()

        val editor = store.writeCapturedProfilePreferencesTo(prefs.edit(), snapshot)
        assertTrue(editor.commit())
        assertTrue(store.verifyCapturedProfilePreferences(prefs, snapshot))
        // A targeted rollback must not change which profile the user currently selected.
        assertEquals("profile_other123", prefs.getString("active_profile_id", null))
        assertTrue(prefs.getBoolean("gorilla_history_profile_migrated_v1", false))
        assertFalse(prefs.contains("gorilla_damage_log_v1"))
        assertFalse(prefs.getBoolean("progression_profile_migrated_$profileId", true))
        assertFalse(prefs.contains("restore_operation_$profileId"))
        assertEquals("leave-scoped-alone", prefs.getString(scopedCloudKey, null))
        assertEquals("leave-legacy-alone", prefs.getString(legacyCloudKey, null))
    }

    @Test
    fun capturedProfilePreferenceWriterRejectsUnknownOrCloudNamespacedKeys() {
        val context = context()
        val store = LocalProfileRestoreRecoveryStore(context)
        val snapshot = prepare(store)!!
        val prefs = context.getSharedPreferences("restore-reject-unknown", Context.MODE_PRIVATE)
        val corrupted = snapshot.copy(
            additionalPreferences = snapshot.additionalPreferences +
                ("unrelated_profile_setting" to LocalProfileRestoreRecoveryStore.PreferenceValue.absent())
        )
        try {
            store.writeCapturedProfilePreferencesTo(prefs.edit(), corrupted)
            fail("Unknown keys must never be written by the rollback helper")
        } catch (_: IllegalArgumentException) {
            assertFalse(prefs.contains("active_profile_id"))
        }
    }

    @Test
    fun capturedProfilePreferenceVerificationFailsClosedOnWrongStoredType() {
        val context = context()
        val store = LocalProfileRestoreRecoveryStore(context)
        val snapshot = prepare(store)!!
        val prefs = context.getSharedPreferences("restore-verify-wrong-type", Context.MODE_PRIVATE)
        prefs.edit().putString("gorilla_history_profile_migrated_v1", "true").commit()
        assertFalse(store.verifyCapturedProfilePreferences(prefs, snapshot))
    }

}

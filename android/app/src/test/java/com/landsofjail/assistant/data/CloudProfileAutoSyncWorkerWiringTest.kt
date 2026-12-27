package com.landsofjail.assistant.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.IOException

class CloudProfileAutoSyncWorkerWiringTest {
    private fun readProjectFile(path: String): String {
        val roots = generateSequence(File(System.getProperty("user.dir"))) { it.parentFile }.take(6)
        return roots.map { File(it, path) }.firstOrNull { it.isFile }?.readText()
            ?: error("Cannot locate $path")
    }

    @Test
    fun everyPublicOutboxOperationUsesTheSharedOsLock() {
        val store = readProjectFile(
            "android/app/src/main/java/com/landsofjail/assistant/data/CloudProfilePendingSnapshotStore.kt"
        )
        listOf("writeNext", "write", "read", "acknowledgeIfGeneration").forEach { name ->
            val declaration = Regex("fun $name\\(").find(store)
            assertTrue("Missing public store operation: $name", declaration != null)
            val bodyStart = declaration!!.range.first
            val nextDeclaration = store.indexOf("\n    fun ", declaration.range.last + 1)
                .takeIf { it >= 0 } ?: store.length
            val body = store.substring(bodyStart, nextDeclaration)
            assertTrue("$name must enter through withStoreLock", body.contains("withStoreLock(profileId, accountId)"))
        }
        assertTrue(!store.contains("synchronized(lockFor(profileId, accountId))"))
    }

    @Test
    fun activeProfileAutosaveHandsOffToPersistentWorkerInsteadOfSendingInCompose() {
        val app = readProjectFile("android/app/src/main/java/com/landsofjail/assistant/ui/LandsOfJailApp.kt")
        val worker = readProjectFile("android/app/src/main/java/com/landsofjail/assistant/data/CloudProfileAutoSyncWorker.kt")
        assertTrue(app.contains("CloudProfileAutoSyncWorker.enqueue(context, expectedUserId)"))
        assertTrue(app.contains("CloudProfileSyncStatusStore.State.QUEUED"))
        assertTrue(!app.contains("authRepository.syncGameAccountProfile("))
        val autosaveStart = app.indexOf("LaunchedEffect(currentLang,")
        val localCommit = app.indexOf(".commit()", autosaveStart)
        val queuedMarker = app.indexOf("CloudProfileSyncStatusStore.State.QUEUED", localCommit)
        val enqueue = app.indexOf("CloudProfileAutoSyncWorker.enqueue(context, expectedUserId)", queuedMarker)
        assertTrue(autosaveStart >= 0 && localCommit > autosaveStart)
        assertTrue(queuedMarker > localCommit && enqueue > queuedMarker)
        assertTrue(worker.contains("WorkManager is the sole sender for account-owned profiles"))
        assertTrue(!worker.contains("profiles.filterNot { it.id == activeProfileId }"))
    }
    @Test
    fun enqueueSchedulingExceptionsAreContainedAndLeaveQueuedRecoveryAvailable() {
        val worker = readProjectFile(
            "android/app/src/main/java/com/landsofjail/assistant/data/CloudProfileAutoSyncWorker.kt"
        )
        val enqueue = worker.substringAfter("fun enqueue(context: Context, accountId: String): Boolean")
        assertTrue(enqueue.contains("return try"))
        assertTrue(enqueue.contains("catch (error: Exception)"))
        assertTrue(enqueue.contains("The stale-QUEUED recovery path will retry scheduling"))
        assertTrue(enqueue.contains("false"))
        assertTrue(enqueue.contains("ExistingWorkPolicy.APPEND_OR_REPLACE"))
    }

    @Test
    fun workerRevalidatesDurablePayloadAndClaimInsideSharedLockBeforeRemotePatch() {
        val worker = readProjectFile(
            "android/app/src/main/java/com/landsofjail/assistant/data/CloudProfileAutoSyncWorker.kt"
        )
        val lockStart = worker.indexOf("BackupStorageCoordinator.withExclusive {", worker.indexOf("val sync = withContext"))
        val payloadCheck = worker.indexOf("isClaimedCloudUploadCurrent(", lockStart)
        val remoteCall = worker.indexOf("auth.syncGameAccountProfile(", payloadCheck)
        assertTrue(lockStart >= 0)
        assertTrue("Durable payload and claim must be revalidated under the shared lock", payloadCheck > lockStart)
        assertTrue("Remote PATCH must follow the in-lock snapshot check", remoteCall > payloadCheck)
        assertTrue(worker.contains("ProgressionProfileMigration.loadForBackup(applicationContext, profileId)"))
        assertTrue(worker.contains("statusStore.writeIfClaimUnchanged("))
        assertTrue(worker.contains("Snapshot local modifié avant l'envoi"))
    }

    @Test
    fun initialSessionRefreshIsInsideRetryClassificationBoundary() {
        val worker = readProjectFile(
            "android/app/src/main/java/com/landsofjail/assistant/data/CloudProfileAutoSyncWorker.kt"
        )
        val validation = worker.indexOf("when (validateOrRefreshSession(auth, expectedUserId))")
        val guardedTry = worker.lastIndexOf("try {", validation)
        val catchStart = worker.indexOf("} catch (error: Throwable)", validation)
        val retry = worker.indexOf("isRetryableCloudSyncFailure(error)", catchStart)
        assertTrue("Initial refresh must execute inside try", guardedTry >= 0 && guardedTry < validation)
        assertTrue("Refresh failures must be classified for WorkManager retry", catchStart > validation && retry > catchStart)
        assertTrue(worker.substring(catchStart, retry).contains("CancellationException"))
        assertTrue(worker.substring(catchStart, retry).contains("rethrowFatalCloudSyncFailure"))
    }

    @Test
    fun workerIsAccountPinnedAndWaitsForNetwork() {
        val worker = readProjectFile(
            "android/app/src/main/java/com/landsofjail/assistant/data/CloudProfileAutoSyncWorker.kt"
        )
        assertTrue(worker.contains("KEY_ACCOUNT_ID"))
        assertTrue(worker.contains("validateOrRefreshSession(auth, expectedUserId)") && worker.contains("current?.user_id"))
        assertTrue(worker.contains("NetworkType.CONNECTED"))
        assertTrue(worker.contains("BackoffPolicy.EXPONENTIAL"))
        assertTrue(worker.contains("ExistingWorkPolicy.APPEND_OR_REPLACE"))
        assertTrue(worker.contains("Preserve a follow-up run"))
    }

    @Test
    fun workerNeverStoresTokensAndProcessesActiveAndSecondaryOwnedProfiles() {
        val worker = readProjectFile(
            "android/app/src/main/java/com/landsofjail/assistant/data/CloudProfileAutoSyncWorker.kt"
        )
        assertTrue(worker.contains("putString(KEY_ACCOUNT_ID, accountId)"))
        assertTrue("Tokens may be read in memory but never persisted by the worker", !worker.contains("putString(\"access_token\"") && !worker.contains("putString(\"refresh_token\""))
        assertTrue(worker.contains("WorkManager is the sole sender for account-owned profiles"))
        assertTrue(!worker.contains("profiles.filterNot { it.id == activeProfileId }"))
        assertTrue(worker.contains(".filter { ownership.canSync(it.id, expectedUserId) }"))
        assertTrue(worker.contains("shouldSyncCloudProfile(observedStatus)"))
        assertTrue(worker.contains("status == null || status.state == CloudProfileSyncStatusStore.State.QUEUED"))
    }

    @Test
    fun successfulAuthenticationSchedulesPersistentSync() {
        val repository = readProjectFile(
            "android/app/src/main/java/com/landsofjail/assistant/data/SupabaseAuthRepository.kt"
        )
        assertTrue(repository.contains("CloudProfileAutoSyncWorker.enqueue(appContext, authenticated.user_id)"))
    }
    @Test
    fun successfulRemoteCasIsNotBlindlyRetriedWhenLocalSyncedStatusCommitFails() {
        val worker = readProjectFile(
            "android/app/src/main/java/com/landsofjail/assistant/data/CloudProfileAutoSyncWorker.kt"
        )
        val syncedCommit = worker.substringAfter("CloudProfileSyncStatusStore.State.SYNCED")
        assertTrue(syncedCommit.contains("return Result.success()"))
    }

    @Test
    fun retryPolicyRetriesTransientFailuresButNotAccountOrRevisionConflicts() {
        assertTrue(isRetryableCloudSyncFailure(IllegalStateException("HTTP 503")))
        assertTrue(isRetryableCloudSyncFailure(IllegalStateException("HTTP 408: request timeout")))
        assertTrue(isRetryableCloudSyncFailure(IllegalStateException("HTTP 425: too early")))
        assertTrue(isRetryableCloudSyncFailure(IllegalStateException("HTTP 429: rate limit exceeded")))
        assertFalse(isRetryableCloudSyncFailure(IllegalStateException("HTTP 400: invalid payload")))
        assertFalse(isRetryableCloudSyncFailure(IllegalStateException("HTTP 409: duplicate request")))
        assertTrue(isRetryableCloudSyncFailure(IllegalStateException("Connection reset")))
        assertTrue(!isRetryableCloudSyncFailure(IllegalStateException("Conflit de sauvegarde : révision modifiée")))
        assertTrue(!isRetryableCloudSyncFailure(IllegalStateException("Le compte a changé pendant la synchronisation.")))
        assertTrue(!isRetryableCloudSyncFailure(IOException("HTTP conflict: revision changed")))
        assertTrue(isRetryableCloudSyncFailure(IOException("Connection reset")))
        assertTrue(isRetryableCloudSyncFailure(
            IOException("Request failed", java.net.SocketTimeoutException("read timed out"))
        ))
        assertTrue(!isRetryableCloudSyncFailure(IOException("Local snapshot file is not readable")))
        assertTrue(!isRetryableCloudSyncFailure(
            IOException("Request failed", IllegalStateException("Revision conflict"))
        ))
    }


    @Test
    fun profileSyncPreservesHttpStatusForRetryClassification() {
        val repository = readProjectFile(
            "android/app/src/main/java/com/landsofjail/assistant/data/SupabaseAuthRepository.kt"
        )
        val start = repository.indexOf("suspend fun syncGameAccountProfile(")
        val end = repository.indexOf("\n    /** Metadata for one immutable", start)
        assertTrue(start >= 0 && end > start)
        val sync = repository.substring(start, end)
        val statusMarker = "HTTP \${response.code}: \${extractApiError(body, response.code)}"
        assertTrue(sync.indexOf(statusMarker) >= 0)
        assertTrue(sync.indexOf(statusMarker) != sync.lastIndexOf(statusMarker))
        assertFalse(sync.contains("error(extractApiError(body, response.code))"))
    }

    @Test
    fun wrappedCloudConflictsKeepTheConflictStatusClassification() {
        val wrappedRevisionConflict = IOException(
            "Remote request failed",
            IllegalStateException("Revision conflict: expected revision changed")
        )
        val wrappedAccountChange = IOException(
            "Sync failed",
            IllegalStateException("The account changed during synchronization")
        )

        val wrappedConcurrentWrite = IOException(
            "Remote request failed",
            IllegalStateException("Concurrent update detected while saving profile")
        )

        assertTrue(isCloudSyncConflict(wrappedConcurrentWrite))
        assertFalse(isRetryableCloudSyncFailure(wrappedConcurrentWrite))
        assertTrue(isCloudSyncConflict(wrappedRevisionConflict))
        assertTrue(isCloudSyncConflict(wrappedAccountChange))
        assertTrue(!isRetryableCloudSyncFailure(wrappedRevisionConflict))
        assertTrue(!isRetryableCloudSyncFailure(wrappedAccountChange))
        assertTrue(!isCloudSyncConflict(IOException("Local snapshot file is not readable")))
    }

    @Test
    fun explicitOwnershipAdoptionQueuesSyncOnlyAfterDurableCommit() {
        val adoption = readProjectFile(
            "android/app/src/main/java/com/landsofjail/assistant/data/ProfileOwnershipAdoption.kt"
        )
        val commit = adoption.indexOf("if (!committed)")
        val enqueue = adoption.indexOf("CloudProfileAutoSyncWorker.enqueue(app, userId)")
        assertTrue(commit >= 0)
        assertTrue(enqueue > commit)
        assertTrue(adoption.contains("explicitlyConfirmed = true"))
    }

    @Test
    fun backupUiRecoversStaleSyncMarkersForActiveAndSecondaryProfiles() {
        val ui = readProjectFile(
            "android/app/src/main/java/com/landsofjail/assistant/ui/CloudPlayerProfileBackupCard.kt"
        )
        assertTrue(ui.contains("statusStore.requeueStaleSyncing(profile.id, accountId, staleBeforeMs)"))
        assertTrue(ui.contains("statusStore.requeueStaleQueued(profile.id, accountId, staleBeforeMs)"))
        assertTrue(ui.contains("if (recoveredSync && auth.currentSession()?.user_id == accountId)"))
        assertTrue(ui.contains("15L * 60L * 1000L"))
        assertTrue(ui.contains("CloudProfileAutoSyncWorker.enqueue(context, accountId)"))
        assertTrue(!ui.contains("profile.id != activeProfileId"))
    }

    @Test
    fun backupUiShowsSevenLanguageAccountScopedSyncStates() {
        val ui = readProjectFile(
            "android/app/src/main/java/com/landsofjail/assistant/ui/CloudPlayerProfileBackupCard.kt"
        )
        assertTrue(ui.contains("CloudProfileSyncStatusStore(") && ui.contains("CloudProfileSyncStatusStore.PREFERENCES_NAME"))
        assertTrue(ui.contains("CloudProfileSyncStatusStore.State.CONFLICT"))
        assertTrue(ui.contains("Conflitto da risolvere"))
        assertTrue(ui.contains("En attente du premier envoi"))
    }

    @Test
    fun backupStatusUiRefreshesWhileVisibleAndCancelsWithComposition() {
        val ui = readProjectFile("android/app/src/main/java/com/landsofjail/assistant/ui/CloudPlayerProfileBackupCard.kt")
        assertTrue(ui.contains("while (kotlin.coroutines.coroutineContext.isActive)"))
        assertTrue(ui.contains("delay(2_000L)"))
        assertTrue(ui.contains("auth.currentSession()?.user_id != accountId"))
    }

    @Test
    fun activityQueuesOnlyWellFormedSupabaseAccountIds() {
        val activity = readProjectFile("android/app/src/main/java/com/landsofjail/assistant/MainActivity.kt")
        assertTrue(activity.contains("CloudProfileAutoSyncWorker.enqueue") && readProjectFile("android/app/src/main/java/com/landsofjail/assistant/data/CloudProfileAutoSyncWorker.kt").contains("?.takeIf(::isValidSupabaseUserId)"))
    }

    @Test
    fun workerUsesLastAcknowledgedCloudRevisionAndPersistsReturnedRevision() {
        val worker = readProjectFile("android/app/src/main/java/com/landsofjail/assistant/data/CloudProfileAutoSyncWorker.kt")
        val repository = readProjectFile("android/app/src/main/java/com/landsofjail/assistant/data/SupabaseAuthRepository.kt")
        assertTrue(worker.contains("statusStore.read(profileId, expectedUserId)?.remoteRevision"))
        assertTrue(worker.contains("expectedRemoteUpdatedAt = expectedRemoteUpdatedAt"))
        assertTrue(worker.contains("remoteRevision = committedRevision"))
        assertTrue(repository.contains("requireMatchingCloudRevision(expectedRemoteUpdatedAt, existingUpdatedAt)"))
        assertTrue(repository.contains("changedRows.single().jsonObject[\"updated_at\"]"))
    }

    @Test
    fun manualCloudBackupUsesAndPersistsTheSameAcknowledgedRevisionAsWorker() {
        val ui = readProjectFile(
            "android/app/src/main/java/com/landsofjail/assistant/ui/CloudPlayerProfileBackupCard.kt"
        )
        val manualLoop = ui.substringAfter("totalProfileCount = cloudPayloads.size")
            .substringBefore("allProfilesUploaded = true")
        assertTrue(manualLoop.contains("statusStore.read(profileId, batchIdentity.userId)?.remoteRevision"))
        assertTrue(manualLoop.contains("expectedRemoteUpdatedAt = expectedRemoteUpdatedAt"))
        assertTrue(manualLoop.contains("remoteRevision = committedRevision"))
        assertTrue(manualLoop.contains("batchIdentity.requireSameAccount"))
        assertTrue(manualLoop.contains("CloudProfileSyncStatusStore.State.CONFLICT"))
    }

    @Test
    fun workerDurablyClaimsTheObservedSnapshotBeforeAnyRemoteWrite() {
        val worker = readProjectFile(
            "android/app/src/main/java/com/landsofjail/assistant/data/CloudProfileAutoSyncWorker.kt"
        )
        val claim = worker.indexOf("statusStore.claimQueuedIfUnchanged(")
        val networkWrite = worker.indexOf("auth.syncGameAccountProfile(")
        val syncedWrite = worker.indexOf("statusStore.writeSyncedIfClaimUnchanged(")
        assertTrue(claim >= 0)
        assertTrue(networkWrite > claim)
        assertTrue(syncedWrite > networkWrite)
        assertTrue(worker.contains("upload.observedStatusUpdatedAtMs"))
        assertTrue(worker.contains("val syncClaimedAt = statusStore.claimQueuedIfUnchanged("))
    }


    @Test
    fun workerOwnsConflictClassificationForForegroundAndSecondaryProfiles() {
        val worker = readProjectFile(
            "android/app/src/main/java/com/landsofjail/assistant/data/CloudProfileAutoSyncWorker.kt"
        )
        assertTrue(worker.contains("if (isCloudSyncConflict(error)) return false"))
        assertTrue(worker.contains("CloudProfileSyncStatusStore.State.CONFLICT"))
        assertTrue(worker.contains("CloudProfileSyncStatusStore.State.QUEUED"))
    }

    @Test
    fun foregroundAutosaveLeavesQueuedStateForWorkerAndReportsEnqueueFailure() {
        val app = readProjectFile(
            "android/app/src/main/java/com/landsofjail/assistant/ui/LandsOfJailApp.kt"
        )
        assertTrue(app.contains("CloudProfileSyncStatusStore.State.QUEUED"))
        assertTrue(app.contains("val enqueueResult = runCatching"))
        assertTrue(app.contains("CloudProfileAutoSyncWorker.enqueue(context, expectedUserId)"))
        assertTrue(app.contains("reprise Cloud en attente"))
        assertTrue(!app.contains("CloudProfileSyncStatusStore.State.SYNCING"))
    }
    @Test
    fun cloudRestoreClearsOrphanedCoachStateWhenLegacyRowHasNoProgression() {
        val app = readProjectFile("android/app/src/main/java/com/landsofjail/assistant/ui/LandsOfJailApp.kt")
        val start = app.indexOf("fun restoreMissingCloudProfiles(")
        val end = app.indexOf("\n    }", start)
        assertTrue(start >= 0 && end > start)
        val restore = app.substring(start, end)
        val legacyBranch = restore.substringAfter("if (progression != null)")
        assertTrue(legacyBranch.contains("editor.remove(progressionKey).putBoolean(migrationKey, true)"))
        assertTrue(legacyBranch.contains("Clear any"))
        assertTrue(restore.contains("ProgressionProfileCodec.encode(progression)"))
    }

    @Test
    fun workerClaimsOnlyTheStatusObservedWithItsPreparedSnapshot() {
        val worker = readProjectFile(
            "android/app/src/main/java/com/landsofjail/assistant/data/CloudProfileAutoSyncWorker.kt"
        )
        val status = readProjectFile(
            "android/app/src/main/java/com/landsofjail/assistant/data/CloudProfileSyncStatusStore.kt"
        )
        assertTrue(worker.contains("observedStatus?.updatedAtMs"))
        assertTrue(worker.contains("upload.observedStatusUpdatedAtMs"))
        assertTrue(worker.contains("statusStore.claimQueuedIfUnchanged("))
        assertTrue(status.contains("fun claimQueuedIfUnchanged("))
        assertTrue(status.contains("current?.updatedAtMs != expectedUpdatedAtMs"))
        assertTrue(status.contains("current.state != State.QUEUED"))
        assertTrue(status.contains("write(profileId, accountId, State.SYNCING)"))
    }

    @Test
    fun workerDoesNotClearANewerQueuedEditWhenAnOlderUploadCompletes() {
        val worker = readProjectFile(
            "android/app/src/main/java/com/landsofjail/assistant/data/CloudProfileAutoSyncWorker.kt"
        )
        val status = readProjectFile(
            "android/app/src/main/java/com/landsofjail/assistant/data/CloudProfileSyncStatusStore.kt"
        )
        assertTrue(worker.contains("val syncClaimedAt = statusStore.claimQueuedIfUnchanged("))
        assertTrue(worker.contains("upload.observedStatusUpdatedAtMs"))
        assertTrue(worker.contains("statusStore.writeSyncedIfClaimUnchanged("))
        assertTrue(status.contains("fun claimQueuedIfUnchanged("))
        assertTrue(status.contains("fun writeSyncedIfClaimUnchanged("))
        assertTrue(status.contains("current.state != State.SYNCING || current.updatedAtMs != claimedAtMs"))
        assertTrue(status.contains("synchronized(processLock)"))
        assertTrue(status.contains("previous?.updatedAtMs ?: -1L"))
    }

    @Test
    fun manualBackupAndWorkerOnlyCommitCompletionForTheirOwnSyncClaim() {
        val manual = readProjectFile(
            "android/app/src/main/java/com/landsofjail/assistant/ui/CloudPlayerProfileBackupCard.kt"
        )
        val worker = readProjectFile(
            "android/app/src/main/java/com/landsofjail/assistant/data/CloudProfileAutoSyncWorker.kt"
        )
        val status = readProjectFile(
            "android/app/src/main/java/com/landsofjail/assistant/data/CloudProfileSyncStatusStore.kt"
        )
        assertTrue(manual.contains("val syncClaimedAt = statusStore.read("))
        assertTrue(manual.contains("statusStore.writeIfClaimUnchanged("))
        assertTrue(manual.contains("statusStore.writeSyncedIfClaimUnchanged("))
        assertTrue(worker.contains("statusStore.writeIfClaimUnchanged("))
        assertTrue(status.contains("fun writeIfClaimUnchanged("))
        assertTrue(status.contains("current.state != State.SYNCING || current.updatedAtMs != claimedAtMs"))
    }

    @Test
    fun allSyncStatusReadsAndTransitionsShareOneCrossInstanceLock() {
        val status = readProjectFile(
            "android/app/src/main/java/com/landsofjail/assistant/data/CloudProfileSyncStatusStore.kt"
        )
        listOf(
            "fun read(profileId: String, expectedAccountId: String): Status? = synchronized(processLock)",
            "): Boolean = synchronized(processLock)",
            "fun clear(profileId: String, accountId: String): Boolean = synchronized(processLock)",
            "fun writeIfClaimUnchanged(",
            "fun write(\n        profileId: String,"
        ).forEach { assertTrue("Missing shared-lock transition: $it", status.contains(it)) }
        assertTrue(status.contains("private val processLock = Any()"))
        assertFalse(status.contains("@Synchronized"))
    }


    @Test
    fun accountSwitchStopsOldWorkBeforeReadingProfilesAndLeavesItsOutboxForLaterLogin() {
        val worker = readProjectFile(
            "android/app/src/main/java/com/landsofjail/assistant/data/CloudProfileAutoSyncWorker.kt"
        )
        val sessionGuard = worker.indexOf("when (validateOrRefreshSession(auth, expectedUserId))")
        val accountMismatch = worker.indexOf("CloudSyncSessionStatus.ACCOUNT_CHANGED -> return Result.success()", sessionGuard)
        val profilePreferences = worker.indexOf("getSharedPreferences(\"loj_assistant\", Context.MODE_PRIVATE)", sessionGuard)
        assertTrue("Account guard must be evaluated before profile storage is opened", sessionGuard >= 0 && accountMismatch > sessionGuard)
        assertTrue("A worker pinned to the previous account must stop before reading profiles", profilePreferences > accountMismatch)
        assertTrue(worker.contains("KEY_ACCOUNT_ID = \"expected_account_id\""))
        assertTrue(worker.contains("UNIQUE_PREFIX + accountId"))
    }

    @Test
    fun successfulLoginQueuesOnlyTheNewlyAuthenticatedAccount() {
        val repository = readProjectFile(
            "android/app/src/main/java/com/landsofjail/assistant/data/SupabaseAuthRepository.kt"
        )
        val enqueue = repository.indexOf("CloudProfileAutoSyncWorker.enqueue(appContext, authenticated.user_id)")
        assertTrue("Successful auth must schedule sync using the returned account UUID", enqueue >= 0)
        val surrounding = repository.substring((enqueue - 1200).coerceAtLeast(0), enqueue)
        assertTrue(surrounding.contains("authenticated.user_id"))
    }

    @Test
    fun signOutClearsLocalCredentialsWithoutDeletingAccountScopedSyncStatuses() {
        val repository = readProjectFile(
            "android/app/src/main/java/com/landsofjail/assistant/data/SupabaseAuthRepository.kt"
        )
        val signOutStart = repository.indexOf("suspend fun signOut(): Result<Unit>")
        val signOutEnd = repository.indexOf("\n    }", signOutStart)
        assertTrue(signOutStart >= 0 && signOutEnd > signOutStart)
        val signOut = repository.substring(signOutStart, signOutEnd)
        assertTrue(signOut.contains(".remove(\"iv\")"))
        assertTrue(signOut.contains(".remove(\"payload\")"))
        assertTrue(signOut.contains("commit()"))
        assertFalse("Sign-out must not erase the durable per-account cloud outbox", signOut.contains("CloudProfileSyncStatusStore"))
        assertFalse("Sign-out must not clear other accounts' pending sync state", signOut.contains("cloud_profile_sync_status_v1"))
    }

    @Test
    fun finalUploadRechecksOwnershipAndRepositoryBindsBearerAndRowToExpectedAccount() {
        val worker = readProjectFile(
            "android/app/src/main/java/com/landsofjail/assistant/data/CloudProfileAutoSyncWorker.kt"
        )
        val repository = readProjectFile(
            "android/app/src/main/java/com/landsofjail/assistant/data/SupabaseAuthRepository.kt"
        )
        val finalGuard = worker.indexOf("if (!ownership.canSync(profileId, expectedUserId))")
        val remoteCall = worker.indexOf("auth.syncGameAccountProfile(", finalGuard)
        assertTrue("Ownership must be checked immediately before the remote operation", finalGuard >= 0 && remoteCall > finalGuard)
        val expectedRemoteArgument = worker.indexOf(
            "expectedRemoteUpdatedAt = expectedRemoteUpdatedAt",
            remoteCall
        )
        assertTrue("Remote call must include its expected account", expectedRemoteArgument > remoteCall)
        val call = worker.substring(remoteCall, expectedRemoteArgument)
        assertTrue(call.contains("expectedUserId = expectedUserId"))
        val syncStart = repository.indexOf("suspend fun syncGameAccountProfile(")
        val syncEnd = repository.indexOf("\n    suspend fun ", syncStart + 1).takeIf { it > syncStart } ?: repository.length
        assertTrue(syncStart >= 0 && syncEnd > syncStart)
        val sync = repository.substring(syncStart, syncEnd)
        assertTrue(sync.contains("val active = refreshSession().getOrThrow()"))
        assertTrue(sync.contains("CloudProfileBatchIdentity(expectedUserId).requireSameAccount(active.user_id)"))
        assertTrue(sync.contains("&user_id=eq.\${queryValue(active.user_id)}"))
        assertTrue(sync.contains("put(\"user_id\", active.user_id)"))
        assertTrue(sync.contains("Bearer \${active.access_token}"))
    }

    @Test
    fun progressionSnapshotIsBoundToTheSameLocalPlayerProfileId() {
        val worker = readProjectFile(
            "android/app/src/main/java/com/landsofjail/assistant/data/CloudProfileAutoSyncWorker.kt"
        )
        assertTrue(worker.contains("require(progression.profileId == profile.id)"))
        assertTrue(worker.contains("CloudGameAccountProfilePayload("))
        val payload = readProjectFile(
            "android/app/src/main/java/com/landsofjail/assistant/data/CloudGameAccountProfilePayload.kt"
        )
        assertTrue(payload.contains("require(progressionProfile == null || progressionProfile.profileId == playerProfile.id)"))
    }


    @Test
    fun workerRecoversAbandonedSyncingClaimsWithoutOpeningBackupScreen() {
        val worker = readProjectFile(
            "android/app/src/main/java/com/landsofjail/assistant/data/CloudProfileAutoSyncWorker.kt"
        )
        val recovery = worker.indexOf("statusStore.requeueStaleSyncing(profile.id, expectedUserId, staleBeforeMs)")
        val statusRead = worker.indexOf("val observedStatus = statusStore.read(profile.id, expectedUserId)", recovery)
        val snapshotClaim = worker.indexOf("statusStore.claimQueuedIfUnchanged(", statusRead)
        assertTrue(recovery >= 0)
        assertTrue(statusRead > recovery)
        assertTrue(snapshotClaim > statusRead)
        assertTrue(worker.contains("STALE_SYNC_TIMEOUT_MS = 15L * 60L * 1000L"))
    }
    @Test
    fun retentionWorkerProtectsPendingGameCapturesUsingTheAnalysisQueuePreferences() {
        val worker = readProjectFile(
            "android/app/src/main/java/com/landsofjail/assistant/capture/AnalysisImageRetentionWorker.kt"
        )
        val cleanupCall = worker.indexOf("OrphanedCaptureSourceCleanup.deleteAbandoned(")
        assertTrue(cleanupCall >= 0)
        val cleanupArgs = worker.substring(cleanupCall, worker.indexOf("\n            )", cleanupCall))
        assertTrue(worker.contains("val queues = applicationContext.getSharedPreferences(\"capture_analysis_queue_v1\", Context.MODE_PRIVATE)"))
        assertTrue(cleanupArgs.contains("queues"))
        assertFalse(cleanupArgs.contains("pendingCaptureInbox"))
    }

    @Test
    fun cloudProfileSyncAcknowledgesOnlyAnIdenticalRemotePayloadAfterLostResponse() {
        val repository = readProjectFile(
            "android/app/src/main/java/com/landsofjail/assistant/data/SupabaseAuthRepository.kt"
        )
        val syncStart = repository.indexOf("suspend fun syncGameAccountProfile(")
        val syncEnd = repository.indexOf("\n    /** Metadata for one immutable", syncStart)
        assertTrue(syncStart >= 0 && syncEnd > syncStart)
        val sync = repository.substring(syncStart, syncEnd)
        val lookup = sync.indexOf("?select=updated_at,profile_name,state")
        val acknowledgement = sync.indexOf("isCloudProfilePayloadAlreadyApplied(")
        val revisionGuard = sync.indexOf("requireMatchingCloudRevision(expectedRemoteUpdatedAt, existingUpdatedAt)")
        val sessionGuard = sync.indexOf("currentSession()?.user_id == active.user_id", acknowledgement)
        assertTrue(lookup >= 0)
        assertTrue(acknowledgement > lookup)
        assertTrue(revisionGuard > acknowledgement)
        assertTrue(sessionGuard > acknowledgement)
        assertTrue(sync.contains("return@runCatching acknowledgedRevision"))
        assertTrue(repository.contains("remoteState == expectedState"))
    }

}

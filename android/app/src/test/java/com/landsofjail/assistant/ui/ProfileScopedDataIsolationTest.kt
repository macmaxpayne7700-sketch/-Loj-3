package com.landsofjail.assistant.ui

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ProfileScopedDataIsolationTest {
    private fun source(path: String): String {
        val roots = generateSequence(File(System.getProperty("user.dir"))) { it.parentFile }.take(6)
        return roots.map { File(it, path) }.firstOrNull { it.isFile }?.readText()
            ?: error("Cannot locate $path")
    }

    @Test
    fun captureAnalysisQueuesAreStoredAndLoadedByProfileId() {
        val app = source("android/app/src/main/java/com/landsofjail/assistant/ui/LandsOfJailApp.kt")
        assertTrue(app.contains("val queueKey = \"queue_\$profileId\""))
        assertTrue(app.contains("putString(\"queue_\$profileId\""))
        assertTrue(app.contains("loadPersistedAnalysisQueue(context, analysisQueuePreferences, activeProfileId)"))
    }

    @Test
    fun screenCaptureKeepsTheProfileChosenBeforeSystemConsent() {
        val consent = source("android/app/src/main/java/com/landsofjail/assistant/capture/ScreenCaptureConsentActivity.kt")
        val service = source("android/app/src/main/java/com/landsofjail/assistant/service/GameForegroundMonitorService.kt")
        assertTrue(consent.contains("STATE_REQUESTED_PROFILE_ID"))
        assertTrue(consent.contains("getString(\"active_profile_id\", \"profile-main\")"))
        assertTrue(consent.contains("profileId = requestedProfileId"))
        assertTrue(service.contains("resolveCaptureProfileId("))
        assertTrue(service.contains("val pendingKey = \"pending_screen_captures_\$activeProfileId\""))
        assertTrue(service.contains("CapturedScreenPayload(imageFileUri = savedUri, profileId = activeProfileId)"))
    }

    @Test
    fun capturePayloadIsDrainedOnlyWhenItsOriginProfileIsActive() {
        val app = source("android/app/src/main/java/com/landsofjail/assistant/ui/LandsOfJailApp.kt")
        assertTrue(app.contains("capturedScreenPayload?.profileId == activeProfileId"))
        assertTrue(app.contains("if (payloadBelongsToActiveProfile && capturedScreenPayload != null)"))
        assertTrue(app.contains("pending_screen_captures_\$activeProfileId"))
    }

    @Test
    fun coachProgressionIsKeyedAndValidatedByItsProfileId() {
        val screen = source("android/app/src/main/java/com/landsofjail/assistant/ui/ProgressionCoachScreen.kt")
        val model = source("android/app/src/main/java/com/landsofjail/assistant/model/ProgressionPlayerProfile.kt")
        assertTrue(screen.contains("val restoredProfileKey = \"progression_profile_\$profileId\""))
        assertTrue(screen.contains("ProgressionProfileMigration.load(context, profileId)"))
        assertTrue(model.contains("val profileId: String"))
    }

    @Test
    fun zipImportAndExportTreatAllProfilesAsOneConsistentSnapshot() {
        val archive = source("android/app/src/main/java/com/landsofjail/assistant/data/PlayerProfileBackupArchive.kt")
        assertTrue(archive.contains("applyLocalProgressPreferences"))
        assertTrue(archive.contains("localProgressPreferenceKeys(existingKeys).forEach(editor::remove)"))
        assertTrue(archive.contains("routine_items_v1"))
        assertTrue(archive.contains("routine_items_corrupt_backup_v1"))
    }
    @Test
    fun resourceCalculatorAndEventFormControlsResetWhenPlayerProfileChanges() {
        val screen = source("android/app/src/main/java/com/landsofjail/assistant/ui/ResourcesScreen.kt")
        listOf(
            "showProgressionCoachHelp", "selectedLabTroop", "targetBuildingLvl",
            "starFrom", "starTo", "ownedShardsText", "tomeFrom", "tomeTo",
            "selectedTrackedEvent", "eventDateInput", "eventScoreInput", "eventNotesInput"
        ).forEach { stateName ->
            val declaration = screen.lineSequence().firstOrNull { it.contains("var $stateName by remember") }
            assertTrue("$stateName must be keyed to profileId", declaration?.contains("remember(profileId)") == true)
        }
    }

    @Test
    fun offlineRoutineTimersRemainAppWideAcrossPlayerProfileSwitches() {
        val screen = source("android/app/src/main/java/com/landsofjail/assistant/ui/ResourcesScreen.kt")
        assertTrue(screen.contains("remember(routineContext) { mutableStateOf(initialRoutineLoad.first) }"))
        val app = source("android/app/src/main/java/com/landsofjail/assistant/ui/LandsOfJailApp.kt")
        assertTrue(app.contains("ROUTINE_STATE_KEY"))
    }

    @Test
    fun tacticalAdviceInputsResetForEachPlayerProfile() {
        val app = source("android/app/src/main/java/com/landsofjail/assistant/ui/LandsOfJailApp.kt")
        listOf("selectedAdviceMode", "selectedEventPosition", "marchCapacityInput", "selectedGorilla").forEach { stateName ->
            val declaration = app.lineSequence().firstOrNull { it.contains("var $stateName by remember") }
            assertTrue("$stateName must be keyed to activeProfileId", declaration?.contains("remember(activeProfileId)") == true)
        }
        assertTrue(app.contains("adviceResult = null"))
    }

    @Test
    fun switchingPlayersReturnsToDashboardAndLateAdviceCannotCrossProfiles() {
        val app = source("android/app/src/main/java/com/landsofjail/assistant/ui/LandsOfJailApp.kt")
        val switchStart = app.indexOf("fun switchGameProfile(target: SavedPlayerProfile)")
        val switchEnd = app.indexOf("fun reloadProfilesAfterBackupRestore()", switchStart)
        assertTrue(switchStart >= 0 && switchEnd > switchStart)
        val switchBody = app.substring(switchStart, switchEnd)
        assertTrue(switchBody.contains("adviceResult = null"))
        assertTrue(switchBody.contains("currentTab = AssistantTab.TABLEAU"))
        assertTrue(app.contains("isTacticalAdviceUiContextCurrent(requestContext, currentAdviceContext())"))
        val advice = source("android/app/src/main/java/com/landsofjail/assistant/ui/AdviceScreen.kt")
        assertTrue(advice.contains("var gorillaDamageInput by remember"))
    }

    @Test
    fun heroDetailsResponsesAreBoundToTheCurrentlySelectedHero() {
        val heroes = source("android/app/src/main/java/com/landsofjail/assistant/ui/HeroesScreen.kt")
        assertTrue(heroes.contains("heroDetailsRequestId == requestId && selectedHero?.slug == entry.slug"))
    }

    @Test
    fun profileAutosavePersistsOnlyTheSnapshotCapturedForItsOriginalProfile() {
        val app = source("android/app/src/main/java/com/landsofjail/assistant/ui/LandsOfJailApp.kt")
        val effectStart = app.indexOf("LaunchedEffect(currentLang, playerRole")
        val effectEnd = app.indexOf("DisposableEffect(lifecycleOwner)", effectStart)
        assertTrue(effectStart >= 0 && effectEnd > effectStart)
        val effect = app.substring(effectStart, effectEnd)
        assertTrue(effect.contains("val profileIdToSave = activeProfileId"))
        assertTrue(effect.contains("val snapshot = snapshotProfile(profileIdToSave, currentName)"))
        assertTrue(effect.contains("savedProfiles.filterNot { it.id == profileIdToSave } + snapshot"))
        assertTrue(effect.contains("BackupStorageCoordinator.isLatestProfileGeneration(saveGeneration)"))
        assertTrue(effect.contains(".putString(\"active_profile_id\", profileIdToSave)"))
    }

    @Test
    fun profileSwitchInvalidatesQueuedAutosavesBeforeChangingActiveIdentity() {
        val app = source("android/app/src/main/java/com/landsofjail/assistant/ui/LandsOfJailApp.kt")
        val start = app.indexOf("fun switchGameProfile(target: SavedPlayerProfile)")
        val end = app.indexOf("fun reloadProfilesAfterBackupRestore()", start)
        assertTrue(start >= 0 && end > start)
        val switchBody = app.substring(start, end)
        val invalidate = switchBody.indexOf("BackupStorageCoordinator.invalidatePendingAutosaves()")
        val changeActive = switchBody.indexOf("activeProfileId = target.id")
        assertTrue("Queued writes must be invalidated before the active profile changes", invalidate >= 0 && changeActive > invalidate)
    }


    @Test
    fun staleAutosaveMergesDurableImageRetentionTombstonesInsideStorageLock() {
        val app = source("android/app/src/main/java/com/landsofjail/assistant/ui/LandsOfJailApp.kt")
        val effectStart = app.indexOf("LaunchedEffect(currentLang, playerRole")
        val effectEnd = app.indexOf("DisposableEffect(lifecycleOwner)", effectStart)
        assertTrue(effectStart >= 0 && effectEnd > effectStart)
        val effect = app.substring(effectStart, effectEnd)
        val lockStart = effect.indexOf("BackupStorageCoordinator.withExclusive")
        val merge = effect.indexOf("preserveRetainedAnalysisImagePointers(persisted, durableProfiles)")
        val commit = effect.indexOf(".putString(\"player_profiles_v1\", gorillaJson.encodeToString(safeSnapshot))")
        assertTrue("Durable profile snapshot must be read while holding the storage lock", lockStart >= 0)
        assertTrue("Autosave must merge retention tombstones before writing", merge > lockStart && commit > merge)
    }

    @Test
    fun everyStaleProfileReplacementPreservesDurableCaptureRetentionTombstones() {
        val app = source("android/app/src/main/java/com/landsofjail/assistant/ui/LandsOfJailApp.kt")
        assertTrue("Cloud restore and autosave paths must merge persisted retention tombstones",
            app.contains("val safeNextProfiles = preserveRetainedAnalysisImagePointers(") &&
                app.contains("val safeSnapshot = preserveRetainedAnalysisImagePointers("))
        assertTrue("The same protection must also cover review and profile migration paths",
            Regex("preserveRetainedAnalysisImagePointers\\(").findAll(app).count() >= 4)
    }

    @Test
    fun startupProfileReadAndAllLegacyMigrationsShareOneOuterStorageLock() {
        val app = source("android/app/src/main/java/com/landsofjail/assistant/ui/LandsOfJailApp.kt")
        val start = app.indexOf("val initialProfileLoad = remember")
        val end = app.indexOf("var savedProfiles by remember", start)
        assertTrue(start >= 0 && end > start)
        val block = app.substring(start, end)
        val outerLock = block.indexOf("BackupStorageCoordinator.withExclusive")
        val initialRead = block.indexOf("val raw = profilePreferences.getString")
        val legacyMigration = block.indexOf("LegacyProfileMigration.migrateIfNeeded")
        val finalMigration = block.indexOf("gorillaMigrationKey")
        assertTrue("The storage lock must be acquired before reading the profile snapshot", outerLock >= 0 && initialRead > outerLock)
        assertTrue("Legacy migration must remain inside the same critical section", legacyMigration > outerLock)
        assertTrue("All startup migration stages must remain inside the same critical section", finalMigration > outerLock)
    }

    @Test
    fun startupAndPostBackupMigrationsPreserveCaptureRetentionTombstones() {
        val app = source("android/app/src/main/java/com/landsofjail/assistant/ui/LandsOfJailApp.kt")
        val startupStart = app.indexOf("val initialProfileLoad = remember")
        val startupEnd = app.indexOf("var savedProfiles by remember", startupStart)
        assertTrue(startupStart >= 0 && startupEnd > startupStart)
        val startup = app.substring(startupStart, startupEnd)
        assertTrue("Startup profile migrations must merge retention tombstones", startup.countOccurrences("preserveRetainedAnalysisImagePointers") >= 3)
        assertTrue("Startup profile migrations must serialize with retention", startup.countOccurrences("BackupStorageCoordinator.withExclusive") >= 3)

        val reloadStart = app.indexOf("fun reloadProfilesAfterBackupRestore()")
        val reloadEnd = app.indexOf("LaunchedEffect(currentLang, playerRole", reloadStart)
        assertTrue(reloadStart >= 0 && reloadEnd > reloadStart)
        val reload = app.substring(reloadStart, reloadEnd)
        assertTrue("Post-backup migrations must merge retention tombstones", reload.countOccurrences("preserveRetainedAnalysisImagePointers") >= 2)
        assertTrue("Post-backup migrations must serialize with retention", reload.countOccurrences("BackupStorageCoordinator.withExclusive") >= 2)
    }

    @Test
    fun postBackupProfileReloadAndAllMigrationsShareOneOuterStorageLock() {
        val app = source("android/app/src/main/java/com/landsofjail/assistant/ui/LandsOfJailApp.kt")
        val start = app.indexOf("fun reloadProfilesAfterBackupRestore()")
        val end = app.indexOf("/**\n     * Full cloud ZIP restore.", start)
        assertTrue(start >= 0 && end > start)
        val reload = app.substring(start, end)
        val outerLock = reload.indexOf("BackupStorageCoordinator.withExclusive")
        val initialRead = reload.indexOf("val raw = profilePreferences.getString")
        val cloudIdRead = reload.indexOf("restored_cloud_alliance_id")
        val publishState = reload.indexOf("savedProfiles = restoredWithCloudLink")
        assertTrue("The complete reload must acquire the storage lock at entry", outerLock >= 0 && initialRead > outerLock)
        assertTrue("Cloud-link migration must stay inside the same critical section", cloudIdRead > outerLock)
        assertTrue("In-memory state must publish only after locked migrations", publishState > cloudIdRead)
    }

    @Test
    fun batchCloudRestoreMergesRetentionTombstonesAndPublishesItsCommittedSnapshot() {
        val app = source("android/app/src/main/java/com/landsofjail/assistant/ui/LandsOfJailApp.kt")
        val start = app.indexOf("fun restoreMissingCloudProfiles(")
        val end = app.indexOf("\n    LaunchedEffect(", start)
        assertTrue(start >= 0 && end > start)
        val restore = app.substring(start, end)
        val merge = restore.indexOf("val safeNextProfiles = preserveRetainedAnalysisImagePointers(")
        val commit = restore.indexOf("check(editor.commit())", merge)
        val result = restore.indexOf("Triple(plan.profilesToAdd.size, plan.skippedCount, syncBaselinesSaved) to safeNextProfiles")
        val publish = restore.indexOf("result.onSuccess { (counts, committedProfiles) ->")
        assertTrue("Batch restore must merge tombstones before durable commit", merge >= 0 && commit > merge)
        assertTrue("The result must carry the exact committed snapshot", result > commit)
        assertTrue("Compose must publish the returned committed snapshot", publish > result)
        assertTrue(restore.contains("savedProfiles = committedProfiles"))
        assertTrue(!restore.contains("val refreshed = gorillaJson.decodeFromString"))
    }

    @Test
    fun cloudRestorePublishesTheExactRetentionSafeSnapshotThatWasCommitted() {
        val app = source("android/app/src/main/java/com/landsofjail/assistant/ui/LandsOfJailApp.kt")
        val start = app.indexOf("fun restoreCloudPlayerProfile(")
        val end = app.indexOf("fun restoreMissingCloudProfiles(", start)
        assertTrue(start >= 0 && end > start)
        val restore = app.substring(start, end)
        val safeSnapshot = restore.indexOf("val safeNextProfiles = preserveRetainedAnalysisImagePointers(")
        val commit = restore.indexOf("check(editor.commit())", safeSnapshot)
        val result = restore.indexOf("safeNextProfiles", commit)
        val publish = restore.indexOf("restoredResult.onSuccess { committedProfiles ->")
        assertTrue("Cloud restore must merge durable image-retention tombstones", safeSnapshot >= 0)
        assertTrue("The safe profile snapshot must be committed before it is returned", commit > safeSnapshot && result > commit)
        assertTrue("The UI must receive the exact snapshot returned by the durable commit", publish > result)
        assertTrue("The active UI profile must be selected from the committed snapshot", restore.contains("val committedActive = committedProfiles.firstOrNull"))
        assertTrue("Cloud restore must not publish the stale pre-lock snapshot", !restore.contains("savedProfiles = nextProfiles"))
        assertTrue("Analysis UI state must use the committed profile", restore.contains("analyses = committedActive.analyses"))
    }

    private fun String.countOccurrences(token: String): Int =
        windowed(token.length, 1).count { it == token }

    @Test
    fun ocrReviewPublishesExactlyTheRetentionSafeSnapshotThatWasCommitted() {
        val app = source("android/app/src/main/java/com/landsofjail/assistant/ui/LandsOfJailApp.kt")
        val reviewStart = app.indexOf("val confirmed = review.copy(")
        val completion = app.indexOf("completion.complete(true)", reviewStart)
        assertTrue(reviewStart >= 0 && completion > reviewStart)
        val merge = app.indexOf("preserveRetainedAnalysisImagePointers(", reviewStart)
        val commit = app.indexOf(".commit()", merge)
        assertTrue("OCR review must merge the durable retention tombstones", merge > reviewStart)
        assertTrue("The merged snapshot must be committed before publication", commit > merge && completion > commit)
        assertTrue(app.contains("savedProfiles = committedProfiles"))
        assertTrue(!app.contains("savedProfiles = nextProfiles"))
    }

    @Test
    fun captureQueueCompletesOnlyAfterDurableProfileCommit() {
        val app = source("android/app/src/main/java/com/landsofjail/assistant/ui/LandsOfJailApp.kt")
        val runnerStart = app.indexOf("val nextItem = analysisQueue.firstOrNull")
        val runnerEnd = app.indexOf("val doneCount = analysisQueue.count", runnerStart)
        assertTrue(runnerStart >= 0 && runnerEnd > runnerStart)
        val runner = app.substring(runnerStart, runnerEnd)
        val waitForReview = runner.indexOf("val approved = reviewCompletion.await()")
        val queueCompletion = runner.indexOf("status = if (approved) \"done\" else \"skipped\"")
        assertTrue("Queue status must be updated after review completion", waitForReview >= 0 && queueCompletion > waitForReview)

        val reviewStart = app.indexOf("val confirmed = review.copy(")
        val completion = app.indexOf("completion.complete(true)", reviewStart)
        val merge = app.indexOf("preserveRetainedAnalysisImagePointers(", reviewStart)
        val commit = app.indexOf(".commit()", merge)
        assertTrue("Review must merge and durably commit the profile before queue completion",
            reviewStart >= 0 && merge > reviewStart && commit > merge && completion > commit)
    }

}
}profileId\""))
        assertTrue(screen.contains("ProgressionProfileMigration.load(context, profileId)"))
        assertTrue(model.contains("val profileId: String"))
    }

    @Test
    fun zipImportAndExportTreatAllProfilesAsOneConsistentSnapshot() {
        val archive = source("android/app/src/main/java/com/landsofjail/assistant/data/PlayerProfileBackupArchive.kt")
        assertTrue(archive.contains("applyLocalProgressPreferences"))
        assertTrue(archive.contains("localProgressPreferenceKeys(existingKeys).forEach(editor::remove)"))
        assertTrue(archive.contains("routine_items_v1"))
        assertTrue(archive.contains("routine_items_corrupt_backup_v1"))
    }
    @Test
    fun resourceCalculatorAndEventFormControlsResetWhenPlayerProfileChanges() {
        val screen = source("android/app/src/main/java/com/landsofjail/assistant/ui/ResourcesScreen.kt")
        listOf(
            "showProgressionCoachHelp", "selectedLabTroop", "targetBuildingLvl",
            "starFrom", "starTo", "ownedShardsText", "tomeFrom", "tomeTo",
            "selectedTrackedEvent", "eventDateInput", "eventScoreInput", "eventNotesInput"
        ).forEach { stateName ->
            val declaration = screen.lineSequence().firstOrNull { it.contains("var $stateName by remember") }
            assertTrue("$stateName must be keyed to profileId", declaration?.contains("remember(profileId)") == true)
        }
    }

    @Test
    fun offlineRoutineTimersRemainAppWideAcrossPlayerProfileSwitches() {
        val screen = source("android/app/src/main/java/com/landsofjail/assistant/ui/ResourcesScreen.kt")
        assertTrue(screen.contains("remember(routineContext) { mutableStateOf(initialRoutineLoad.first) }"))
        val app = source("android/app/src/main/java/com/landsofjail/assistant/ui/LandsOfJailApp.kt")
        assertTrue(app.contains("ROUTINE_STATE_KEY"))
    }

    @Test
    fun tacticalAdviceInputsResetForEachPlayerProfile() {
        val app = source("android/app/src/main/java/com/landsofjail/assistant/ui/LandsOfJailApp.kt")
        listOf("selectedAdviceMode", "selectedEventPosition", "marchCapacityInput", "selectedGorilla").forEach { stateName ->
            val declaration = app.lineSequence().firstOrNull { it.contains("var $stateName by remember") }
            assertTrue("$stateName must be keyed to activeProfileId", declaration?.contains("remember(activeProfileId)") == true)
        }
        assertTrue(app.contains("adviceResult = null"))
    }

    @Test
    fun switchingPlayersReturnsToDashboardAndLateAdviceCannotCrossProfiles() {
        val app = source("android/app/src/main/java/com/landsofjail/assistant/ui/LandsOfJailApp.kt")
        val switchStart = app.indexOf("fun switchGameProfile(target: SavedPlayerProfile)")
        val switchEnd = app.indexOf("fun reloadProfilesAfterBackupRestore()", switchStart)
        assertTrue(switchStart >= 0 && switchEnd > switchStart)
        val switchBody = app.substring(switchStart, switchEnd)
        assertTrue(switchBody.contains("adviceResult = null"))
        assertTrue(switchBody.contains("currentTab = AssistantTab.TABLEAU"))
        assertTrue(app.contains("isTacticalAdviceUiContextCurrent(requestContext, currentAdviceContext())"))
        val advice = source("android/app/src/main/java/com/landsofjail/assistant/ui/AdviceScreen.kt")
        assertTrue(advice.contains("var gorillaDamageInput by remember"))
    }

    @Test
    fun heroDetailsResponsesAreBoundToTheCurrentlySelectedHero() {
        val heroes = source("android/app/src/main/java/com/landsofjail/assistant/ui/HeroesScreen.kt")
        assertTrue(heroes.contains("heroDetailsRequestId == requestId && selectedHero?.slug == entry.slug"))
    }

    @Test
    fun profileAutosavePersistsOnlyTheSnapshotCapturedForItsOriginalProfile() {
        val app = source("android/app/src/main/java/com/landsofjail/assistant/ui/LandsOfJailApp.kt")
        val effectStart = app.indexOf("LaunchedEffect(currentLang, playerRole")
        val effectEnd = app.indexOf("DisposableEffect(lifecycleOwner)", effectStart)
        assertTrue(effectStart >= 0 && effectEnd > effectStart)
        val effect = app.substring(effectStart, effectEnd)
        assertTrue(effect.contains("val profileIdToSave = activeProfileId"))
        assertTrue(effect.contains("val snapshot = snapshotProfile(profileIdToSave, currentName)"))
        assertTrue(effect.contains("savedProfiles.filterNot { it.id == profileIdToSave } + snapshot"))
        assertTrue(effect.contains("BackupStorageCoordinator.isLatestProfileGeneration(saveGeneration)"))
        assertTrue(effect.contains(".putString(\"active_profile_id\", profileIdToSave)"))
    }

    @Test
    fun profileSwitchInvalidatesQueuedAutosavesBeforeChangingActiveIdentity() {
        val app = source("android/app/src/main/java/com/landsofjail/assistant/ui/LandsOfJailApp.kt")
        val start = app.indexOf("fun switchGameProfile(target: SavedPlayerProfile)")
        val end = app.indexOf("fun reloadProfilesAfterBackupRestore()", start)
        assertTrue(start >= 0 && end > start)
        val switchBody = app.substring(start, end)
        val invalidate = switchBody.indexOf("BackupStorageCoordinator.invalidatePendingAutosaves()")
        val changeActive = switchBody.indexOf("activeProfileId = target.id")
        assertTrue("Queued writes must be invalidated before the active profile changes", invalidate >= 0 && changeActive > invalidate)
    }


    @Test
    fun staleAutosaveMergesDurableImageRetentionTombstonesInsideStorageLock() {
        val app = source("android/app/src/main/java/com/landsofjail/assistant/ui/LandsOfJailApp.kt")
        val effectStart = app.indexOf("LaunchedEffect(currentLang, playerRole")
        val effectEnd = app.indexOf("DisposableEffect(lifecycleOwner)", effectStart)
        assertTrue(effectStart >= 0 && effectEnd > effectStart)
        val effect = app.substring(effectStart, effectEnd)
        val lockStart = effect.indexOf("BackupStorageCoordinator.withExclusive")
        val merge = effect.indexOf("preserveRetainedAnalysisImagePointers(persisted, durableProfiles)")
        val commit = effect.indexOf(".putString(\"player_profiles_v1\", gorillaJson.encodeToString(safeSnapshot))")
        assertTrue("Durable profile snapshot must be read while holding the storage lock", lockStart >= 0)
        assertTrue("Autosave must merge retention tombstones before writing", merge > lockStart && commit > merge)
    }

    @Test
    fun everyStaleProfileReplacementPreservesDurableCaptureRetentionTombstones() {
        val app = source("android/app/src/main/java/com/landsofjail/assistant/ui/LandsOfJailApp.kt")
        assertTrue("Cloud restore and autosave paths must merge persisted retention tombstones",
            app.contains("val safeNextProfiles = preserveRetainedAnalysisImagePointers(") &&
                app.contains("val safeSnapshot = preserveRetainedAnalysisImagePointers("))
        assertTrue("The same protection must also cover review and profile migration paths",
            Regex("preserveRetainedAnalysisImagePointers\\(").findAll(app).count() >= 4)
    }

    @Test
    fun startupProfileReadAndAllLegacyMigrationsShareOneOuterStorageLock() {
        val app = source("android/app/src/main/java/com/landsofjail/assistant/ui/LandsOfJailApp.kt")
        val start = app.indexOf("val initialProfileLoad = remember")
        val end = app.indexOf("var savedProfiles by remember", start)
        assertTrue(start >= 0 && end > start)
        val block = app.substring(start, end)
        val outerLock = block.indexOf("BackupStorageCoordinator.withExclusive")
        val initialRead = block.indexOf("val raw = profilePreferences.getString")
        val legacyMigration = block.indexOf("LegacyProfileMigration.migrateIfNeeded")
        val finalMigration = block.indexOf("gorillaMigrationKey")
        assertTrue("The storage lock must be acquired before reading the profile snapshot", outerLock >= 0 && initialRead > outerLock)
        assertTrue("Legacy migration must remain inside the same critical section", legacyMigration > outerLock)
        assertTrue("All startup migration stages must remain inside the same critical section", finalMigration > outerLock)
    }

    @Test
    fun startupAndPostBackupMigrationsPreserveCaptureRetentionTombstones() {
        val app = source("android/app/src/main/java/com/landsofjail/assistant/ui/LandsOfJailApp.kt")
        val startupStart = app.indexOf("val initialProfileLoad = remember")
        val startupEnd = app.indexOf("var savedProfiles by remember", startupStart)
        assertTrue(startupStart >= 0 && startupEnd > startupStart)
        val startup = app.substring(startupStart, startupEnd)
        assertTrue("Startup profile migrations must merge retention tombstones", startup.countOccurrences("preserveRetainedAnalysisImagePointers") >= 3)
        assertTrue("Startup profile migrations must serialize with retention", startup.countOccurrences("BackupStorageCoordinator.withExclusive") >= 3)

        val reloadStart = app.indexOf("fun reloadProfilesAfterBackupRestore()")
        val reloadEnd = app.indexOf("LaunchedEffect(currentLang, playerRole", reloadStart)
        assertTrue(reloadStart >= 0 && reloadEnd > reloadStart)
        val reload = app.substring(reloadStart, reloadEnd)
        assertTrue("Post-backup migrations must merge retention tombstones", reload.countOccurrences("preserveRetainedAnalysisImagePointers") >= 2)
        assertTrue("Post-backup migrations must serialize with retention", reload.countOccurrences("BackupStorageCoordinator.withExclusive") >= 2)
    }

    @Test
    fun postBackupProfileReloadAndAllMigrationsShareOneOuterStorageLock() {
        val app = source("android/app/src/main/java/com/landsofjail/assistant/ui/LandsOfJailApp.kt")
        val start = app.indexOf("fun reloadProfilesAfterBackupRestore()")
        val end = app.indexOf("/**\n     * Full cloud ZIP restore.", start)
        assertTrue(start >= 0 && end > start)
        val reload = app.substring(start, end)
        val outerLock = reload.indexOf("BackupStorageCoordinator.withExclusive")
        val initialRead = reload.indexOf("val raw = profilePreferences.getString")
        val cloudIdRead = reload.indexOf("restored_cloud_alliance_id")
        val publishState = reload.indexOf("savedProfiles = restoredWithCloudLink")
        assertTrue("The complete reload must acquire the storage lock at entry", outerLock >= 0 && initialRead > outerLock)
        assertTrue("Cloud-link migration must stay inside the same critical section", cloudIdRead > outerLock)
        assertTrue("In-memory state must publish only after locked migrations", publishState > cloudIdRead)
    }

    @Test
    fun batchCloudRestoreMergesRetentionTombstonesAndPublishesItsCommittedSnapshot() {
        val app = source("android/app/src/main/java/com/landsofjail/assistant/ui/LandsOfJailApp.kt")
        val start = app.indexOf("fun restoreMissingCloudProfiles(")
        val end = app.indexOf("\n    LaunchedEffect(", start)
        assertTrue(start >= 0 && end > start)
        val restore = app.substring(start, end)
        val merge = restore.indexOf("val safeNextProfiles = preserveRetainedAnalysisImagePointers(")
        val commit = restore.indexOf("check(editor.commit())", merge)
        val result = restore.indexOf("Triple(plan.profilesToAdd.size, plan.skippedCount, syncBaselinesSaved) to safeNextProfiles")
        val publish = restore.indexOf("result.onSuccess { (counts, committedProfiles) ->")
        assertTrue("Batch restore must merge tombstones before durable commit", merge >= 0 && commit > merge)
        assertTrue("The result must carry the exact committed snapshot", result > commit)
        assertTrue("Compose must publish the returned committed snapshot", publish > result)
        assertTrue(restore.contains("savedProfiles = committedProfiles"))
        assertTrue(!restore.contains("val refreshed = gorillaJson.decodeFromString"))
    }

    @Test
    fun cloudRestorePublishesTheExactRetentionSafeSnapshotThatWasCommitted() {
        val app = source("android/app/src/main/java/com/landsofjail/assistant/ui/LandsOfJailApp.kt")
        val start = app.indexOf("fun restoreCloudPlayerProfile(")
        val end = app.indexOf("fun restoreMissingCloudProfiles(", start)
        assertTrue(start >= 0 && end > start)
        val restore = app.substring(start, end)
        val safeSnapshot = restore.indexOf("val safeNextProfiles = preserveRetainedAnalysisImagePointers(")
        val commit = restore.indexOf("check(editor.commit())", safeSnapshot)
        val result = restore.indexOf("safeNextProfiles", commit)
        val publish = restore.indexOf("restoredResult.onSuccess { committedProfiles ->")
        assertTrue("Cloud restore must merge durable image-retention tombstones", safeSnapshot >= 0)
        assertTrue("The safe profile snapshot must be committed before it is returned", commit > safeSnapshot && result > commit)
        assertTrue("The UI must receive the exact snapshot returned by the durable commit", publish > result)
        assertTrue("The active UI profile must be selected from the committed snapshot", restore.contains("val committedActive = committedProfiles.firstOrNull"))
        assertTrue("Cloud restore must not publish the stale pre-lock snapshot", !restore.contains("savedProfiles = nextProfiles"))
        assertTrue("Analysis UI state must use the committed profile", restore.contains("analyses = committedActive.analyses"))
    }

    private fun String.countOccurrences(token: String): Int =
        windowed(token.length, 1).count { it == token }

    @Test
    fun ocrReviewPublishesExactlyTheRetentionSafeSnapshotThatWasCommitted() {
        val app = source("android/app/src/main/java/com/landsofjail/assistant/ui/LandsOfJailApp.kt")
        val reviewStart = app.indexOf("val confirmed = review.copy(")
        val completion = app.indexOf("completion.complete(true)", reviewStart)
        assertTrue(reviewStart >= 0 && completion > reviewStart)
        val merge = app.indexOf("preserveRetainedAnalysisImagePointers(", reviewStart)
        val commit = app.indexOf(".commit()", merge)
        assertTrue("OCR review must merge the durable retention tombstones", merge > reviewStart)
        assertTrue("The merged snapshot must be committed before publication", commit > merge && completion > commit)
        assertTrue(app.contains("savedProfiles = committedProfiles"))
        assertTrue(!app.contains("savedProfiles = nextProfiles"))
    }

    @Test
    fun captureQueueCompletesOnlyAfterDurableProfileCommit() {
        val app = source("android/app/src/main/java/com/landsofjail/assistant/ui/LandsOfJailApp.kt")
        val runnerStart = app.indexOf("val nextItem = analysisQueue.firstOrNull")
        val runnerEnd = app.indexOf("val doneCount = analysisQueue.count", runnerStart)
        assertTrue(runnerStart >= 0 && runnerEnd > runnerStart)
        val runner = app.substring(runnerStart, runnerEnd)
        val waitForReview = runner.indexOf("val approved = reviewCompletion.await()")
        val queueCompletion = runner.indexOf("status = if (approved) \"done\" else \"skipped\"")
        assertTrue("Queue status must be updated after review completion", waitForReview >= 0 && queueCompletion > waitForReview)

        val reviewStart = app.indexOf("val confirmed = review.copy(")
        val completion = app.indexOf("completion.complete(true)", reviewStart)
        val merge = app.indexOf("preserveRetainedAnalysisImagePointers(", reviewStart)
        val commit = app.indexOf(".commit()", merge)
        assertTrue("Review must merge and durably commit the profile before queue completion",
            reviewStart >= 0 && merge > reviewStart && commit > merge && completion > commit)
    }

}

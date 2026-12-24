package com.landsofjail.assistant.ui

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class CloudProfileRestoreCompatibilityTest {
    private fun readProjectFile(relativePath: String): String {
        val roots = generateSequence(File(System.getProperty("user.dir"))) { it.parentFile }
            .take(6)
        return roots.map { File(it, relativePath) }.firstOrNull { it.isFile }?.readText()
            ?: error("Cannot locate $relativePath for cloud restore compatibility audit")
    }

    @Test
    fun individualLegacyCloudRestoreClearsOrphanedCoachProgressionAtomically() {
        val app = readProjectFile(
            "android/app/src/main/java/com/landsofjail/assistant/ui/LandsOfJailApp.kt"
        )
        val restoreStart = app.indexOf("fun restoreCloudPlayerProfile(")
        val restoreEnd = app.indexOf("fun restoreMissingCloudProfiles(", restoreStart)
        assertTrue("Individual cloud restore function must exist", restoreStart >= 0)
        assertTrue("Restore function boundary must exist", restoreEnd > restoreStart)
        val restore = app.substring(restoreStart, restoreEnd)
        assertTrue(restore.contains("val progressionKey = \"progression_profile_\${restored.id}\""))
        assertTrue(restore.contains("if (progressionProfile != null)"))
        assertTrue(restore.contains("editor.remove(progressionKey).putBoolean(migrationKey, true)"))
        assertTrue(restore.contains("check(editor.commit())"))
        assertTrue(restore.indexOf("editor.remove(progressionKey)") < restore.indexOf("check(editor.commit())"))
    }

    @Test
    fun groupedLegacyCloudRestoreUsesTheSameFailClosedCoachMigrationPolicy() {
        val app = readProjectFile(
            "android/app/src/main/java/com/landsofjail/assistant/ui/LandsOfJailApp.kt"
        )
        val restoreStart = app.indexOf("fun restoreMissingCloudProfiles(")
        val restoreEnd = app.indexOf("LaunchedEffect(", restoreStart)
        assertTrue(restoreStart >= 0)
        assertTrue(restoreEnd > restoreStart)
        val restore = app.substring(restoreStart, restoreEnd)
        assertTrue(restore.contains("editor.remove(progressionKey).putBoolean(migrationKey, true)"))
    }

    @Test
    fun individualCloudRestorePersistsTheFetchedRemoteRevisionAfterLocalCommit() {
        val app = readProjectFile(
            "android/app/src/main/java/com/landsofjail/assistant/ui/LandsOfJailApp.kt"
        )
        val restoreStart = app.indexOf("fun restoreCloudPlayerProfile(")
        val restoreEnd = app.indexOf("fun restoreMissingCloudProfiles(", restoreStart)
        val restore = app.substring(restoreStart, restoreEnd)
        assertTrue(restore.contains("cloudUpdatedAt: String"))
        assertTrue(restore.contains("remoteRevision = cloudUpdatedAt"))
        assertTrue(restore.indexOf("check(editor.commit())") < restore.indexOf("remoteRevision = cloudUpdatedAt"))
    }

    @Test
    fun groupedCloudRestorePersistsEachAddedRowsFetchedRevision() {
        val app = readProjectFile(
            "android/app/src/main/java/com/landsofjail/assistant/ui/LandsOfJailApp.kt"
        )
        val restoreStart = app.indexOf("fun restoreMissingCloudProfiles(")
        val restoreEnd = app.indexOf("LaunchedEffect(", restoreStart)
        val restore = app.substring(restoreStart, restoreEnd)
        assertTrue(restore.contains("cloudRows.singleOrNull"))
        assertTrue(restore.contains("cloudRevision = cloudRow.updatedAt"))
        assertTrue(restore.contains(".keepCloudCopy(operationId, expectedUserId)"))
    }

    @Test
    fun manualCloudBackupRechecksOwnershipUnderTheArchiveRestoreLockBeforeUpload() {
        val card = readProjectFile(
            "android/app/src/main/java/com/landsofjail/assistant/ui/CloudPlayerProfileBackupCard.kt"
        )
        val uploadStart = card.indexOf("val sync = withContext(Dispatchers.IO)")
        val uploadEnd = card.indexOf("val syncError = sync.exceptionOrNull()", uploadStart)
        assertTrue("Manual upload must have a guarded sync block", uploadStart >= 0)
        assertTrue("Guarded sync block boundary must exist", uploadEnd > uploadStart)
        val upload = card.substring(uploadStart, uploadEnd)
        assertTrue(upload.contains("BackupStorageCoordinator.withExclusive"))
        assertTrue(upload.contains("ProfileOwnershipStore(prefs).canSync"))
        assertTrue(upload.indexOf("ProfileOwnershipStore(prefs).canSync") <
            upload.indexOf("auth.syncGameAccountProfile"))
    }

    @Test
    fun cloudZipRestoreVerifiesOwnerSizeHashAndSessionBeforeLocalImport() {
        val auth = readProjectFile(
            "android/app/src/main/java/com/landsofjail/assistant/data/SupabaseAuthRepository.kt"
        )
        val downloadStart = auth.indexOf("suspend fun downloadPlayerProfileArchive(")
        val downloadEnd = auth.indexOf("\n    }", downloadStart)
        assertTrue(downloadStart >= 0)
        assertTrue(downloadEnd > downloadStart)
        val download = auth.substring(downloadStart, downloadEnd)
        assertTrue(download.contains("refreshSession().getOrThrow()"))
        assertTrue(download.contains("archive.path.startsWith("))
        assertTrue(download.contains("archive.sha256"))
        assertTrue(download.contains("archive.sizeBytes"))
        assertTrue(download.contains("isCloudArchiveSessionCurrent(active.user_id, readSession()?.user_id)"))

        val card = readProjectFile(
            "android/app/src/main/java/com/landsofjail/assistant/ui/CloudPlayerProfileBackupCard.kt"
        )
        val restoreStart = card.indexOf("val result = auth.downloadPlayerProfileArchive(archive, tempFile)")
        val restoreEnd = card.indexOf("busy = false", restoreStart)
        assertTrue(restoreStart >= 0)
        assertTrue(restoreEnd > restoreStart)
        val restore = card.substring(restoreStart, restoreEnd)
        assertTrue(restore.indexOf("result.onSuccess") >= 0)
        assertTrue(restore.indexOf("onRestoreArchive(verifiedFile)") >
            restore.indexOf("result.onSuccess"))
    }

    @Test
    fun cloudZipImportClearsDestinationOwnershipBeforeRestoredProfilesCanSync() {
        val archive = readProjectFile(
            "android/app/src/main/java/com/landsofjail/assistant/data/PlayerProfileBackupArchive.kt"
        )
        assertTrue(archive.contains("clearProfileOwnershipForArchiveImport(editor)"))
        assertTrue(archive.contains("ProfileOwnershipStore.KEY"))
        assertTrue(archive.contains("restorePreferenceValue(rollback, ProfileOwnershipStore.KEY"))
    }

    @Test
    fun cloudZipRestoreAlwaysReleasesBusyStateAndCleansUnacceptedTempFile() {
        val card = readProjectFile(
            "android/app/src/main/java/com/landsofjail/assistant/ui/CloudPlayerProfileBackupCard.kt"
        )
        val restoreStart = card.indexOf("var destination: File? = null")
        val restoreEnd = card.indexOf("Text(say(\"Confirmer la restauration\"", restoreStart)
        assertTrue("ZIP restore block must exist", restoreStart >= 0)
        assertTrue("ZIP restore block boundary must exist", restoreEnd > restoreStart)
        val restore = card.substring(restoreStart, restoreEnd)
        assertTrue(restore.contains("val tempFile = File.createTempFile"))
        assertTrue(restore.contains("restoreAccepted = true"))
        assertTrue(restore.contains("if (!restoreAccepted) destination?.delete()"))
        assertTrue(restore.contains("finally"))
        assertTrue(restore.contains("busy = false"))
        assertTrue(restore.indexOf("finally") < restore.indexOf("busy = false"))
    }


    @Test
    fun individualCloudRestoreChecksTheLiveSessionAndOwnerInsideTheSessionLock() {
        val app = readProjectFile(
            "android/app/src/main/java/com/landsofjail/assistant/ui/LandsOfJailApp.kt"
        )
        val restoreStart = app.indexOf("fun restoreCloudPlayerProfile(")
        val restoreEnd = app.indexOf("fun restoreMissingCloudProfiles(", restoreStart)
        assertTrue(restoreStart >= 0)
        assertTrue(restoreEnd > restoreStart)
        val restore = app.substring(restoreStart, restoreEnd)
        val lockStart = restore.indexOf("authRepository.withSessionLock")
        val lockEnd = restore.indexOf("check(editor.commit())", lockStart)
        assertTrue("Individual restore must hold the session lock through local commit", lockStart >= 0 && lockEnd > lockStart)
        val guardedRestore = restore.substring(lockStart, lockEnd)
        assertTrue(guardedRestore.contains("authRepository.currentSession()?.user_id"))
        assertTrue(guardedRestore.contains("cloudOwnerUserId = cloudOwnerUserId"))
        assertTrue(guardedRestore.contains("authenticatedUserId = authenticatedUserId"))
        assertTrue(guardedRestore.contains("assignRestoredCloudProfile"))
        assertTrue(guardedRestore.contains("ownershipStore.writeTo(editor, acceptedOwnership.registry)"))
    }

    @Test
    fun groupedCloudRestoreRechecksAccountBeforePlanningAndCommitsAllProfilesTogether() {
        val app = readProjectFile(
            "android/app/src/main/java/com/landsofjail/assistant/ui/LandsOfJailApp.kt"
        )
        val restoreStart = app.indexOf("fun restoreMissingCloudProfiles(")
        val restoreEnd = app.indexOf("LaunchedEffect(", restoreStart)
        assertTrue(restoreStart >= 0)
        assertTrue(restoreEnd > restoreStart)
        val restore = app.substring(restoreStart, restoreEnd)
        val lockStart = restore.indexOf("authRepository.withSessionLock")
        val sessionCheck = restore.indexOf("require(currentUserId == expectedUserId)", lockStart)
        val planStart = restore.indexOf("planCloudProfileRestore(", sessionCheck)
        val commit = restore.indexOf("check(editor.commit())", planStart)
        assertTrue("Grouped restore must lock the session", lockStart >= 0)
        assertTrue("Grouped restore must recheck the account under lock", sessionCheck > lockStart)
        assertTrue("Cloud rows must be planned only after account recheck", planStart > sessionCheck)
        assertTrue("All profile data and ownership must commit atomically", commit > planStart)
        val guardedRestore = restore.substring(lockStart, commit)
        assertTrue(guardedRestore.contains("assignRestoredCloudProfile"))
        assertTrue(guardedRestore.contains("ownershipStore.writeTo(editor, updatedRegistry)"))
        assertTrue(guardedRestore.contains("putString(\"player_profiles_v1\""))
    }

    @Test
    fun groupedCloudRestoreDoesNotPublishSyncBaselinesBeforeProfileOwnershipCommit() {
        val app = readProjectFile(
            "android/app/src/main/java/com/landsofjail/assistant/ui/LandsOfJailApp.kt"
        )
        val restoreStart = app.indexOf("fun restoreMissingCloudProfiles(")
        val restoreEnd = app.indexOf("LaunchedEffect(", restoreStart)
        val restore = app.substring(restoreStart, restoreEnd)
        val commit = restore.indexOf("check(editor.commit())")
        val baseline = restore.indexOf(".keepCloudCopy(operationId, expectedUserId)", commit)
        assertTrue("Local restore commit must exist", commit >= 0)
        assertTrue("The recovery coordinator must publish cloud revision baselines only after local commit", baseline > commit)
    }

}

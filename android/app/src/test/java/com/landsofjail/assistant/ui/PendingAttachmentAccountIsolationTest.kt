package com.landsofjail.assistant.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class PendingAttachmentAccountIsolationTest {
    private fun source(path: String): String {
        val roots = generateSequence(File(System.getProperty("user.dir"))) { it.parentFile }.take(6)
        return roots.map { File(it, path) }.firstOrNull { it.isFile }?.readText()
            ?: error("Cannot locate $path")
    }

    @Test
    fun pendingPhotoIsBoundToTheAuthenticatedOwnerAndNotRestoredForAnotherAccount() {
        val screen = source(
            "android/app/src/main/java/com/landsofjail/assistant/ui/ImprovementRequestsScreen.kt"
        )
        assertTrue(screen.contains("pending_idea_photo_owner_id"))
        assertTrue(screen.contains("pendingPhotoOwnerId != session.user_id"))
        assertTrue(screen.contains("auth.currentSession()?.user_id == pendingPhotoOwnerId"))
        assertTrue(screen.contains("Never expose"))
    }

    @Test
    fun signOutDeletesPendingPhotoBytesAndAllOwnershipMetadata() {
        val auth = source(
            "android/app/src/main/java/com/landsofjail/assistant/data/SupabaseAuthRepository.kt"
        )
        val start = auth.indexOf("suspend fun signOut()")
        val end = auth.indexOf("private fun unregisterFcmTokenForSession", start)
        assertTrue(start >= 0 && end > start)
        val signOut = auth.substring(start, end)
        assertTrue(signOut.contains("pending_idea_photo_\$pendingPhotoId.bin"))
        assertTrue(signOut.contains(".remove(\"pending_idea_photo_request_id\")"))
        assertTrue(signOut.contains(".remove(\"pending_idea_photo_mime\")"))
        assertTrue(signOut.contains(".remove(\"pending_idea_photo_owner_id\")"))
        assertTrue(signOut.contains("accountPrefs.edit()"))
        assertFalse(signOut.contains("apply()"))
    }

    @Test
    fun gameProfileSwitchLoadsOnlyTheTargetProfilesGorillaHistory() {
        val app = source(
            "android/app/src/main/java/com/landsofjail/assistant/ui/LandsOfJailApp.kt"
        )
        val start = app.indexOf("fun switchGameProfile(")
        val end = app.indexOf("fun reloadProfilesAfterBackupRestore(", start)
        assertTrue(start >= 0 && end > start)
        val switch = app.substring(start, end)
        assertTrue(switch.contains("gorillaRuns = target.gorillaRuns"))
        assertTrue(switch.contains("BackupStorageCoordinator.invalidatePendingAutosaves()"))
    }
}

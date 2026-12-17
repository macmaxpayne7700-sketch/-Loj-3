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
        assertTrue(restore.contains("remoteRevision = cloudRow.updatedAt"))
        assertTrue(restore.contains("syncBaselinesSaved"))
    }

}

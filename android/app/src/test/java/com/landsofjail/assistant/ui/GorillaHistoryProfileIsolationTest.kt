package com.landsofjail.assistant.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class GorillaHistoryProfileIsolationTest {
    private fun source(path: String): String {
        val roots = generateSequence(File(System.getProperty("user.dir"))) { it.parentFile }.take(6)
        return roots.map { File(it, path) }.firstOrNull { it.isFile }?.readText()
            ?: error("Cannot locate $path")
    }

    @Test
    fun startupMigratesLegacyHistoryOnlyIntoTheLastActiveEmptyProfile() {
        val app = source("android/app/src/main/java/com/landsofjail/assistant/ui/LandsOfJailApp.kt")
        val migrationStart = app.indexOf("val gorillaMigrationKey = \"gorilla_history_profile_migrated_v1\"")
        val migrationEnd = app.indexOf("Triple(profilesWithGorillaHistory", migrationStart)
        assertTrue(migrationStart >= 0 && migrationEnd > migrationStart)
        val migration = app.substring(migrationStart, migrationEnd)
        assertTrue(migration.contains("!profilePreferences.getBoolean(gorillaMigrationKey, false)"))
        assertTrue(migration.contains("profile.id == activeId && profile.gorillaRuns.isEmpty()"))
        assertTrue(migration.contains(".putBoolean(gorillaMigrationKey, true)"))
        assertTrue(migration.contains(".remove(\"gorilla_damage_log_v1\")"))
        assertTrue(migration.contains(".commit()"))
    }

    @Test
    fun activeProfileAndZipReloadNeverReadTheGlobalGorillaHistory() {
        val app = source("android/app/src/main/java/com/landsofjail/assistant/ui/LandsOfJailApp.kt")
        assertTrue(app.contains("initialProfile?.gorillaRuns.orEmpty()"))
        assertTrue(app.contains("gorillaRuns = active.gorillaRuns"))
        val legacyRead = "getString(\"gorilla_damage_log_v1\""
        val reads = app.split(legacyRead).size - 1
        assertTrue("Only the one-time startup migration may read the legacy key", reads == 1)
    }

    @Test
    fun cloudRestoreAndProfileAutosaveDoNotRecreateGlobalHistory() {
        val app = source("android/app/src/main/java/com/landsofjail/assistant/ui/LandsOfJailApp.kt")
        assertFalse(app.contains("putString(\"gorilla_damage_log_v1\""))
        assertTrue(app.contains(".putBoolean(\"gorilla_history_profile_migrated_v1\", true)"))
        assertTrue(app.contains(".remove(\"gorilla_damage_log_v1\")"))
    }

    @Test
    fun zipExportUsesProfileHistoryAndImportClearsDestinationGlobalKey() {
        val archive = source("android/app/src/main/java/com/landsofjail/assistant/data/PlayerProfileBackupArchive.kt")
        assertTrue(archive.contains("val gorillaForBackup = activeProfile.gorillaRuns"))
        assertFalse(archive.contains("readOptionalPreferenceString(preferenceSnapshot, GORILLA_KEY)"))
        // The import maps the profile once to restore image URIs, then applies the
        // legacy v1 Gorilla fallback to that same restored profile instance.
        assertTrue(archive.contains("restored.id == payload.activeProfileId && restored.gorillaRuns.isEmpty()"))
        assertTrue(archive.contains(".putBoolean(\"gorilla_history_profile_migrated_v1\", true)"))
        assertTrue(archive.contains(".remove(GORILLA_KEY)"))
        assertTrue(archive.contains("restorePreferenceValue(rollback, GORILLA_KEY, previousSnapshot[GORILLA_KEY])"))
    }
}

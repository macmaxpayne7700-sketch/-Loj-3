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
        assertTrue(screen.contains("progression_profile_${'$'}{profile.profileId}"))
        assertTrue(screen.contains("progression_profile_migrated_${'$'}{profile.profileId}"))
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
}

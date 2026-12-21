package com.landsofjail.assistant.ui

import android.content.Context
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BackupCaptureQueueGuardTest {
    private lateinit var preferences: android.content.SharedPreferences
    private lateinit var sharedInboxPreferences: android.content.SharedPreferences

    @Before
    fun setUp() {
        preferences = RuntimeEnvironment.getApplication()
            .getSharedPreferences("capture_analysis_queue_v1", Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        sharedInboxPreferences = RuntimeEnvironment.getApplication()
            .getSharedPreferences("pending_shared_screenshot_inbox_v1", Context.MODE_PRIVATE)
        sharedInboxPreferences.edit().clear().commit()
    }

    @Test
    fun waitingAndFailedCaptureItemsBlockBackup() {
        preferences.edit().putString(
            "queue_profile-main",
            """[{"id":"one","uri":"file:///data/capture.jpg","status":"waiting"}]"""
        ).commit()
        assertTrue(hasUnresolvedCaptureBackupState(preferences, sharedInboxPreferences))

        preferences.edit().putString(
            "queue_profile-main",
            """[{"id":"one","uri":"file:///data/capture.jpg","status":"error"}]"""
        ).commit()
        assertTrue(hasUnresolvedCaptureBackupState(preferences, sharedInboxPreferences))
    }

    @Test
    fun completedOrExplicitlySkippedItemsDoNotBlockBackup() {
        preferences.edit().putString(
            "queue_profile-main",
            """[{"id":"one","uri":"file:///data/capture.jpg","status":"done"},{"id":"two","uri":"file:///data/skip.jpg","status":"skipped"}]"""
        ).commit()
        assertFalse(hasUnresolvedCaptureBackupState(preferences, sharedInboxPreferences))
    }

    @Test
    fun pendingCaptureInboxBlocksBackup() {
        preferences.edit().putString(
            "pending_screen_captures_profile-main",
            """["file:///data/captures/pending.jpg"]"""
        ).commit()
        assertTrue(hasUnresolvedCaptureBackupState(preferences, sharedInboxPreferences))
    }

    @Test
    fun quarantinedOrMalformedQueueBlocksBackup() {
        preferences.edit()
            .putString("queue_corrupt_backup_profile-main", """{"original_value":"broken"}""")
            .commit()
        assertTrue(hasUnresolvedCaptureBackupState(preferences, sharedInboxPreferences))

        preferences.edit().clear()
            .putString("queue_profile-main", "not-json")
            .commit()
        assertTrue(hasUnresolvedCaptureBackupState(preferences, sharedInboxPreferences))
    }

    @Test
    fun emptyQueueDoesNotBlockBackup() {
        preferences.edit().putString("queue_profile-main", "[]").commit()
        assertFalse(hasUnresolvedCaptureBackupState(preferences, sharedInboxPreferences))
    }

    @Test
    fun pendingOrQuarantinedSharedScreenshotInboxBlocksBackup() {
        sharedInboxPreferences.edit()
            .putString("pending_uris", """["content://provider/shared-image"]""")
            .commit()
        assertTrue(hasUnresolvedCaptureBackupState(preferences, sharedInboxPreferences))

        sharedInboxPreferences.edit().clear()
            .putString("pending_uris_corrupt_backup_v1", """{"original_value":"broken"}""")
            .commit()
        assertTrue(hasUnresolvedCaptureBackupState(preferences, sharedInboxPreferences))
    }
    @Test
    fun legacySingularInboxAndMalformedInboxValuesBlockBackup() {
        preferences.edit().putString(
            "pending_screen_capture_profile-legacy",
            """["file:///data/captures/legacy.jpg"]"""
        ).commit()
        assertTrue(hasUnresolvedCaptureBackupState(preferences, sharedInboxPreferences))

        preferences.edit().clear().commit()
        preferences.edit().putInt("pending_screen_captures_profile-main", 7).commit()
        assertTrue(hasUnresolvedCaptureBackupState(preferences, sharedInboxPreferences))

        preferences.edit().clear().commit()
        sharedInboxPreferences.edit().putInt("pending_uris", 9).commit()
        assertTrue(hasUnresolvedCaptureBackupState(preferences, sharedInboxPreferences))
    }

    @Test
    fun unresolvedQueueOnInactiveProfileAlsoBlocksBackup() {
        preferences.edit().putString(
            "queue_profile-not-active",
            """[{"id":"other","uri":"file:///data/capture.jpg","status":"error"}]"""
        ).commit()

        assertTrue(hasUnresolvedCaptureBackupState(preferences, sharedInboxPreferences))
    }


    @Test
    fun unknownQueueStatusBlocksBackupInsteadOfBeingTreatedAsComplete() {
        preferences.edit().putString(
            "queue_profile-main",
            """[{"id":"one","uri":"file:///data/capture.jpg","status":"processing"}]"""
        ).commit()

        assertTrue(hasUnresolvedCaptureBackupState(preferences, sharedInboxPreferences))
    }

    @Test
    fun malformedQueueEntryBlocksBackupEvenWhenOtherEntriesAreComplete() {
        preferences.edit().putString(
            "queue_profile-main",
            """[{"id":"done","uri":"file:///data/done.jpg","status":"done"},null]"""
        ).commit()

        assertTrue(hasUnresolvedCaptureBackupState(preferences, sharedInboxPreferences))
    }


    @Test
    fun completedStatusDoesNotHideMissingIdentityOrCaptureUri() {
        val malformedQueues = listOf(
            """[{"uri":"file:///data/capture.jpg","status":"done"}]""",
            """[{"id":"one","status":"done"}]""",
            """[{"id":"one","uri":"content://provider/capture.jpg","status":"done"}]"""
        )

        malformedQueues.forEach { raw ->
            preferences.edit().putString("queue_profile-main", raw).commit()
            assertTrue(hasUnresolvedCaptureBackupState(preferences, sharedInboxPreferences))
        }
    }

    @Test
    fun duplicateQueueIdsBlockBackupEvenWhenItemsAreCompleted() {
        preferences.edit().putString(
            "queue_profile-main",
            """[{"id":"same","uri":"file:///data/one.jpg","status":"done"},{"id":"same","uri":"file:///data/two.jpg","status":"skipped"}]"""
        ).commit()

        assertTrue(hasUnresolvedCaptureBackupState(preferences, sharedInboxPreferences))
    }

}

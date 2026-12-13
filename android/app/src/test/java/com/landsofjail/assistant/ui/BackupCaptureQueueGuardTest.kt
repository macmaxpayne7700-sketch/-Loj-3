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

    @Before
    fun setUp() {
        preferences = RuntimeEnvironment.getApplication()
            .getSharedPreferences("capture_analysis_queue_v1", Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
    }

    @Test
    fun waitingAndFailedCaptureItemsBlockBackup() {
        preferences.edit().putString(
            "queue_profile-main",
            """[{"id":"one","uri":"file:///data/capture.jpg","status":"waiting"}]"""
        ).commit()
        assertTrue(hasUnresolvedCaptureBackupState(preferences))

        preferences.edit().putString(
            "queue_profile-main",
            """[{"id":"one","uri":"file:///data/capture.jpg","status":"error"}]"""
        ).commit()
        assertTrue(hasUnresolvedCaptureBackupState(preferences))
    }

    @Test
    fun completedOrExplicitlySkippedItemsDoNotBlockBackup() {
        preferences.edit().putString(
            "queue_profile-main",
            """[{"id":"one","uri":"file:///data/capture.jpg","status":"done"},{"id":"two","uri":"file:///data/skip.jpg","status":"skipped"}]"""
        ).commit()
        assertFalse(hasUnresolvedCaptureBackupState(preferences))
    }

    @Test
    fun pendingCaptureInboxBlocksBackup() {
        preferences.edit().putString(
            "pending_screen_captures_profile-main",
            """["file:///data/captures/pending.jpg"]"""
        ).commit()
        assertTrue(hasUnresolvedCaptureBackupState(preferences))
    }

    @Test
    fun quarantinedOrMalformedQueueBlocksBackup() {
        preferences.edit()
            .putString("queue_corrupt_backup_profile-main", """{"original_value":"broken"}""")
            .commit()
        assertTrue(hasUnresolvedCaptureBackupState(preferences))

        preferences.edit().clear()
            .putString("queue_profile-main", "not-json")
            .commit()
        assertTrue(hasUnresolvedCaptureBackupState(preferences))
    }

    @Test
    fun emptyQueueDoesNotBlockBackup() {
        preferences.edit().putString("queue_profile-main", "[]").commit()
        assertFalse(hasUnresolvedCaptureBackupState(preferences))
    }
}

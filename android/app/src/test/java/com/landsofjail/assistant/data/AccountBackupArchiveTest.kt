package com.landsofjail.assistant.data

import android.content.Context
import android.net.Uri
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.File

@RunWith(RobolectricTestRunner::class)
class AccountBackupArchiveTest {
    private lateinit var context: Context
    private lateinit var accountPrefs: android.content.SharedPreferences
    private lateinit var routinePrefs: android.content.SharedPreferences

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        accountPrefs = context.getSharedPreferences("lands_of_jail_account_v1", Context.MODE_PRIVATE)
        routinePrefs = context.getSharedPreferences("offline_routine", Context.MODE_PRIVATE)
        accountPrefs.edit().clear().commit()
        routinePrefs.edit().clear().commit()
        context.getSharedPreferences("account_backup_recovery_v1", Context.MODE_PRIVATE)
            .edit().clear().commit()
    }

    @After
    fun tearDown() {
        accountPrefs.edit().clear().commit()
        routinePrefs.edit().clear().commit()
        context.getSharedPreferences("account_backup_recovery_v1", Context.MODE_PRIVATE)
            .edit().clear().commit()
    }

    @Test
    fun zipRoundTripRestoresAccountAndRoutineValuesAndKeepsDeviceSecrets() {
        accountPrefs.edit()
            .putString("heroes", """[{"nom":"Ada","niveau":10}]""")
            .putString("resources", """[{"nom":"Bois","quantiteTexte":"120"}]""")
            .putString("analyses", "[]")
            .putString("pending_background_analyses", "[]")
            .putString("auth_token", "source-secret")
            .commit()
        routinePrefs.edit()
            .putInt("minutes_g1", 15)
            .putBoolean("enabled_g1", true)
            .putLong("end_g1", 1_800_000_000_000L)
            .commit()

        val archive = File(context.cacheDir, "account-backup-test.zip")
        AccountBackupArchive.exportToUri(context, Uri.fromFile(archive))

        accountPrefs.edit()
            .putString("heroes", "[]")
            .putString("auth_token", "target-device-secret")
            .commit()
        routinePrefs.edit().putInt("minutes_g1", 1).commit()

        AccountBackupArchive.importFromUri(context, Uri.fromFile(archive))

        assertEquals("""[{"nom":"Ada","niveau":10}]""", accountPrefs.getString("heroes", null))
        assertEquals("""[{"nom":"Bois","quantiteTexte":"120"}]""", accountPrefs.getString("resources", null))
        assertEquals(15, routinePrefs.getInt("minutes_g1", -1))
        assertEquals(true, routinePrefs.getBoolean("enabled_g1", false))
        assertEquals(1_800_000_000_000L, routinePrefs.getLong("end_g1", -1L))
        assertEquals("target-device-secret", accountPrefs.getString("auth_token", null))
        archive.delete()
    }

    @Test
    fun invalidZipIsRejectedWithoutChangingExistingPreferences() {
        accountPrefs.edit()
            .putString("heroes", """[{"nom":"Profil local"}]""")
            .putString("analyses", "[]")
            .commit()
        val invalidArchive = File(context.cacheDir, "invalid-backup.zip")
        invalidArchive.writeBytes("ceci n'est pas une archive ZIP".toByteArray())

        assertThrows(IllegalArgumentException::class.java) {
            AccountBackupArchive.importFromUri(context, Uri.fromFile(invalidArchive))
        }
        assertEquals("""[{"nom":"Profil local"}]""", accountPrefs.getString("heroes", null))
        invalidArchive.delete()
    }

    @Test
    fun interruptedImportJournalRestoresBothPreferenceFilesBeforeUse() {
        accountPrefs.edit().putString("heroes", "new-profile").commit()
        routinePrefs.edit().putInt("minutes_g1", 99).commit()

        val oldAccount = JSONObject().put(
            "heroes",
            JSONObject().put("type", "string").put("value", "old-profile")
        )
        val oldRoutines = JSONObject().put(
            "minutes_g1",
            JSONObject().put("type", "int").put("value", 12)
        )
        val journal = JSONObject()
            .put("account", oldAccount)
            .put("routines", oldRoutines)
            .put("created_at", "2026-12-10T00:00:00Z")
        context.getSharedPreferences("account_backup_recovery_v1", Context.MODE_PRIVATE)
            .edit().putString("interrupted_import", journal.toString()).commit()

        AccountBackupArchive.recoverInterruptedImport(context)

        assertEquals("old-profile", accountPrefs.getString("heroes", null))
        assertEquals(12, routinePrefs.getInt("minutes_g1", -1))
        assertNull(
            context.getSharedPreferences("account_backup_recovery_v1", Context.MODE_PRIVATE)
                .getString("interrupted_import", null)
        )
    }
}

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
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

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
    fun zipRoundTripRestoresHistoricalAndPendingCaptureImages() {
        val sourceImage = File(context.cacheDir, "source-capture.jpg")
        val imageBytes = byteArrayOf(1, 2, 3, 4, 5, 6)
        sourceImage.writeBytes(imageBytes)
        val imageUri = Uri.fromFile(sourceImage).toString()
        val analyses = """[{"id":"history-1","imageUriString":"$imageUri"}]"""
        val pending = """[{"id":"pending-1","imageUriString":"$imageUri"}]"""
        accountPrefs.edit()
            .putString("heroes", "profile")
            .putString("analyses", analyses)
            .putString("pending_background_analyses", pending)
            .commit()

        val archive = File(context.cacheDir, "capture-backup.zip")
        AccountBackupArchive.exportToUri(context, Uri.fromFile(archive))
        accountPrefs.edit()
            .putString("analyses", "[]")
            .putString("pending_background_analyses", "[]")
            .commit()

        val report = AccountBackupArchive.importFromUri(context, Uri.fromFile(archive))
        val restoredHistoryUri = Uri.parse(
            org.json.JSONArray(accountPrefs.getString("analyses", "[]"))
                .getJSONObject(0).getString("imageUriString")
        )
        val restoredPendingUri = Uri.parse(
            org.json.JSONArray(accountPrefs.getString("pending_background_analyses", "[]"))
                .getJSONObject(0).getString("imageUriString")
        )
        val restoredFile = File(restoredHistoryUri.path!!)

        assertEquals(1, report.restoredImages)
        assertEquals(0, report.missingImages)
        assertEquals(imageBytes.toList(), restoredFile.readBytes().toList())
        assertEquals(restoredHistoryUri.toString(), restoredPendingUri.toString())

        sourceImage.delete()
        archive.delete()
        restoredFile.delete()
    }

    @Test
    fun zipRoundTripPreservesPausedAndCustomizedRoutineState() {
        routinePrefs.edit()
            .putInt("minutes_tr", 27)
            .putString("duration_tr", "00:27")
            .putBoolean("enabled_tr", true)
            .putLong("paused_tr", 420_000L)
            .putLong("end_tr", 0L)
            .putFloat("test_float_value", 1.25f)
            .putStringSet("test_string_set", setOf("alpha", "beta"))
            .commit()
        accountPrefs.edit()
            .putString("heroes", "routine-test-profile")
            .putString("analyses", "[]")
            .commit()

        val archive = File(context.cacheDir, "paused-routine-backup.zip")
        AccountBackupArchive.exportToUri(context, Uri.fromFile(archive))

        routinePrefs.edit().clear().commit()
        AccountBackupArchive.importFromUri(context, Uri.fromFile(archive))

        assertEquals(27, routinePrefs.getInt("minutes_tr", -1))
        assertEquals("00:27", routinePrefs.getString("duration_tr", null))
        assertEquals(true, routinePrefs.getBoolean("enabled_tr", false))
        assertEquals(420_000L, routinePrefs.getLong("paused_tr", -1L))
        assertEquals(0L, routinePrefs.getLong("end_tr", -1L))
        assertEquals(1.25f, routinePrefs.getFloat("test_float_value", -1f), 0.0001f)
        assertEquals(setOf("alpha", "beta"), routinePrefs.getStringSet("test_string_set", emptySet()))
        archive.delete()
    }

    @Test
    fun archiveReferencingMissingCaptureIsRejectedWithoutReplacingLocalProfile() {
        accountPrefs.edit()
            .putString("heroes", "keep-existing-profile")
            .putString("analyses", "[]")
            .commit()
        val accountPayload = """{"analyses":{"type":"string","value":"[{\"id\":\"missing\",\"imageUriString\":\"lojbackup://images/${"a".repeat(64)}.jpg\"}]},"heroes":{"type":"string","value":"replacement-profile"}}"""
            .toByteArray(Charsets.UTF_8)
        val routinePayload = """{"minutes_g1":{"type":"int","value":15}}"""
            .toByteArray(Charsets.UTF_8)
        fun digest(bytes: ByteArray) = MessageDigest.getInstance("SHA-256")
            .digest(bytes).joinToString("") { "%02x".format(it) }
        val checksums = JSONObject()
            .put("account-preferences.json", digest(accountPayload))
            .put("routine-preferences.json", digest(routinePayload))
        val manifest = JSONObject()
            .put("format", "landsofjail-account-backup")
            .put("version", 1)
            .put("created_at", "2026-12-10T00:00:00Z")
            .put("checksums_sha256", checksums)
            .put("image_count", 0)
        val archive = File(context.cacheDir, "missing-capture.zip")
        ZipOutputStream(archive.outputStream()).use { output ->
            listOf(
                "account-preferences.json" to accountPayload,
                "routine-preferences.json" to routinePayload,
                "manifest.json" to manifest.toString().toByteArray(Charsets.UTF_8)
            ).forEach { (name, bytes) ->
                output.putNextEntry(ZipEntry(name))
                output.write(bytes)
                output.closeEntry()
            }
        }

        assertThrows(IllegalArgumentException::class.java) {
            AccountBackupArchive.importFromUri(context, Uri.fromFile(archive))
        }
        assertEquals("keep-existing-profile", accountPrefs.getString("heroes", null))
        archive.delete()
    }

    @Test
    fun exportRejectsAnInaccessibleReferencedCapture() {
        accountPrefs.edit()
            .putString("heroes", "keep-existing-profile")
            .putString(
                "analyses",
                """[{"id":"unavailable","imageUriString":"content://missing.backup.provider/capture/1"}]"""
            )
            .commit()
        val destination = File(context.cacheDir, "incomplete-capture-backup.zip")

        assertThrows(Exception::class.java) {
            AccountBackupArchive.exportToUri(context, Uri.fromFile(destination))
        }
        assertEquals(false, destination.exists() && destination.length() > 0L)
        assertEquals("keep-existing-profile", accountPrefs.getString("heroes", null))
        destination.delete()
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
    fun modifiedZipPayloadIsRejectedByChecksumBeforeReplacingLocalData() {
        accountPrefs.edit()
            .putString("heroes", "source-profile")
            .putString("analyses", "[]")
            .commit()
        val archive = File(context.cacheDir, "checksum-source.zip")
        val corrupted = File(context.cacheDir, "checksum-corrupted.zip")
        AccountBackupArchive.exportToUri(context, Uri.fromFile(archive))

        ZipInputStream(archive.inputStream()).use { input ->
            ZipOutputStream(corrupted.outputStream()).use { output ->
                while (true) {
                    val entry = input.nextEntry ?: break
                    val original = input.readBytes()
                    val changed = if (entry.name == "account-preferences.json") {
                        String(original, Charsets.UTF_8)
                            .replace("source-profile", "tampered-profile")
                            .toByteArray(Charsets.UTF_8)
                    } else original
                    output.putNextEntry(ZipEntry(entry.name))
                    output.write(changed)
                    output.closeEntry()
                    input.closeEntry()
                }
            }
        }

        accountPrefs.edit().putString("heroes", "keep-local-profile").commit()
        assertThrows(IllegalArgumentException::class.java) {
            AccountBackupArchive.importFromUri(context, Uri.fromFile(corrupted))
        }
        assertEquals("keep-local-profile", accountPrefs.getString("heroes", null))
        archive.delete()
        corrupted.delete()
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

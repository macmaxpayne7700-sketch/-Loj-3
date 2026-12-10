package com.landsofjail.assistant.data

import android.content.Context
import android.net.Uri
import com.landsofjail.assistant.model.SavedPlayerProfile
import com.landsofjail.assistant.model.ScreenshotAnalysis
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PlayerProfileBackupArchiveTest {
    private lateinit var context: Context
    private val json = Json { ignoreUnknownKeys = true }

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
            .edit().clear().commit()
    }

    @Test
    fun exportAndImportRestoresAllProfilesAndImageAndPreservesLocalSecret() {
        val prefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val imageBytes = byteArrayOf(1, 3, 5, 7, 9, 11)
        val sourceImage = File(context.cacheDir, "source-capture.jpg").apply {
            writeBytes(imageBytes)
        }
        val profiles = listOf(
            SavedPlayerProfile(
                id = "profile-main",
                name = "Compte principal",
                analyses = listOf(
                    ScreenshotAnalysis(
                        id = "analysis-1",
                        imageUriString = Uri.fromFile(sourceImage).toString(),
                        resumeCapture = "Capture de test"
                    )
                )
            ),
            SavedPlayerProfile(id = "profile-alt", name = "Compte secondaire")
        )
        prefs.edit()
            .putString("player_profiles_v1", json.encodeToString(profiles))
            .putString("active_profile_id", "profile-alt")
            .putString("gorilla_damage_log_v1", "[]")
            .putString("auth_token", "keep-local-only")
            .commit()

        val archive = File(context.cacheDir, "profiles-backup.zip")
        val exported = PlayerProfileBackupArchive.exportToUri(
            context,
            Uri.fromFile(archive)
        )
        assertEquals(2, exported.profiles)
        assertEquals(1, exported.images)

        prefs.edit()
            .putString("player_profiles_v1", "[]")
            .putString("active_profile_id", "profile-main")
            .commit()

        val imported = PlayerProfileBackupArchive.importFromUri(
            context,
            Uri.fromFile(archive)
        )
        assertEquals(2, imported.profiles)
        assertEquals(1, imported.images)
        assertEquals("keep-local-only", prefs.getString("auth_token", null))
        assertEquals("profile-alt", prefs.getString("active_profile_id", null))

        val restored = json.decodeFromString<List<SavedPlayerProfile>>(
            prefs.getString("player_profiles_v1", "[]")!!
        )
        assertEquals(listOf("profile-main", "profile-alt"), restored.map { it.id })
        val restoredUri = Uri.parse(restored.first().analyses.single().imageUriString)
        val restoredBytes = context.contentResolver.openInputStream(restoredUri)!!.use { it.readBytes() }
        assertArrayEquals(imageBytes, restoredBytes)
    }

    @Test
    fun invalidArchiveDoesNotReplaceExistingProfiles() {
        val prefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val original = json.encodeToString(listOf(SavedPlayerProfile(id = "keep", name = "À conserver")))
        prefs.edit()
            .putString("player_profiles_v1", original)
            .putString("active_profile_id", "keep")
            .commit()

        val invalidArchive = File(context.cacheDir, "invalid-backup.zip").apply {
            writeBytes("not a ZIP archive".toByteArray())
        }
        val result = runCatching {
            PlayerProfileBackupArchive.importFromUri(context, Uri.fromFile(invalidArchive))
        }

        assertTrue(result.isFailure)
        assertEquals(original, prefs.getString("player_profiles_v1", null))
        assertEquals("keep", prefs.getString("active_profile_id", null))
    }

    @Test
    fun exportFailsWhenAReferencedImageIsUnavailable() {
        val prefs = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
        val profiles = listOf(
            SavedPlayerProfile(
                id = "profile-main",
                name = "Compte principal",
                analyses = listOf(
                    ScreenshotAnalysis(
                        id = "missing-image",
                        imageUriString = Uri.fromFile(File(context.cacheDir, "does-not-exist.jpg")).toString()
                    )
                )
            )
        )
        val raw = json.encodeToString(profiles)
        prefs.edit()
            .putString("player_profiles_v1", raw)
            .putString("active_profile_id", "profile-main")
            .commit()

        val archive = File(context.cacheDir, "incomplete-backup.zip")
        val result = runCatching {
            PlayerProfileBackupArchive.exportToUri(context, Uri.fromFile(archive))
        }

        assertTrue(result.isFailure)
        assertEquals(raw, prefs.getString("player_profiles_v1", null))
        assertFalse(archive.exists() && archive.length() > 0L)
    }
}

package com.landsofjail.assistant.data

import android.content.Context
import android.net.Uri
import com.landsofjail.assistant.model.SavedPlayerProfile
import com.landsofjail.assistant.model.ScreenshotAnalysis
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
class PlayerProfileBackupCleanupTest {
    private lateinit var context: Context
    private val json = Json { encodeDefaults = true }

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
            .edit().clear().commit()
    }

    @Test
    fun startupCleanupRemovesInterruptedImageTempsAndOrphansButKeepsReferencedAndUnrelatedFiles() {
        val imageFolder = File(context.filesDir, "profile-backup-images").apply { mkdirs() }
        val referenced = File(imageFolder, "${"a".repeat(64)}.bin").apply {
            writeBytes(byteArrayOf(1, 2, 3))
        }
        val orphan = File(imageFolder, "${"b".repeat(64)}.bin").apply {
            writeBytes(byteArrayOf(4, 5, 6))
        }
        val interruptedTemp = File(imageFolder, "${"c".repeat(64)}.tmp").apply {
            writeBytes(byteArrayOf(7, 8))
        }
        val unrelated = File(imageFolder, "user-image.tmp").apply {
            writeBytes(byteArrayOf(9))
        }
        val profile = SavedPlayerProfile(
            id = "tablet0001",
            name = "Profil tablette",
            analyses = listOf(
                ScreenshotAnalysis(
                    id = "kept-analysis",
                    imageUriString = Uri.fromFile(referenced).toString()
                )
            )
        )
        context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
            .edit()
            .putString("player_profiles_v1", json.encodeToString(listOf(profile)))
            .commit()

        val deleted = PlayerProfileBackupArchive.cleanupOrphanedRestoredImages(context)

        assertTrue(deleted >= 2)
        assertTrue(referenced.isFile)
        assertFalse(orphan.exists())
        assertFalse(interruptedTemp.exists())
        assertTrue(unrelated.isFile)
    }

    @Test
    fun cleanupPreservesAllImagesWhenProfilePreferencesAreCorruptedAndOnlyDeletesOwnedZipTemps() {
        val imageFolder = File(context.filesDir, "profile-backup-images").apply { mkdirs() }
        val possibleReference = File(imageFolder, "${"d".repeat(64)}.bin").apply {
            writeBytes(byteArrayOf(1, 2, 3))
        }
        val interruptedImage = File(imageFolder, "${"e".repeat(64)}.tmp").apply {
            writeBytes(byteArrayOf(4, 5))
        }
        val ownedZip = File(context.cacheDir, "loj-profile-backup-interrupted.zip").apply {
            writeBytes(byteArrayOf(6))
        }
        val interruptedImportZip = File(context.cacheDir, "loj-import-check-interrupted.zip").apply {
            writeBytes(byteArrayOf(8))
        }
        val unrelatedZip = File(context.cacheDir, "user-export.zip").apply {
            writeBytes(byteArrayOf(7))
        }
        context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
            .edit()
            .putString("player_profiles_v1", "{invalid-json")
            .commit()

        val deleted = PlayerProfileBackupArchive.cleanupOrphanedRestoredImages(context)

        assertEquals(2, deleted)
        assertTrue(possibleReference.isFile)
        assertTrue(interruptedImage.isFile)
        assertFalse(ownedZip.exists())
        assertFalse(interruptedImportZip.exists())
        assertTrue(unrelatedZip.isFile)
    }

    @Test
    fun cleanupPreservesImagesWhenProfilePreferenceHasWrongStoredType() {
        val imageFolder = File(context.filesDir, "profile-backup-images").apply { mkdirs() }
        val possibleReference = File(imageFolder, "${"f".repeat(64)}.bin").apply {
            writeBytes(byteArrayOf(1, 2, 3))
        }
        val interruptedImage = File(imageFolder, "${"9".repeat(64)}.tmp").apply {
            writeBytes(byteArrayOf(4, 5))
        }
        context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
            .edit()
            .putInt("player_profiles_v1", 42)
            .commit()

        val deleted = PlayerProfileBackupArchive.cleanupOrphanedRestoredImages(context)

        assertEquals(0, deleted)
        assertTrue(possibleReference.isFile)
        assertTrue(interruptedImage.isFile)
    }
}

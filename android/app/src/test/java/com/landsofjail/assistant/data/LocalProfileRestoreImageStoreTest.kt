package com.landsofjail.assistant.data

import android.content.Context
import android.net.Uri
import com.landsofjail.assistant.model.SavedPlayerProfile
import com.landsofjail.assistant.model.ScreenshotAnalysis
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LocalProfileRestoreImageStoreTest {
    private val profileId = "profile_12345678"
    private val accountId = "11111111-1111-4111-8111-111111111111"
    private val operationId = "restore_123456"
    private val now = 1_800_000_000_000L

    private fun context(): Context {
        val context = RuntimeEnvironment.getApplication()
        File(context.noBackupFilesDir, "local_profile_restore_images_v1").deleteRecursively()
        File(context.filesDir, "analysis-captures").deleteRecursively()
        File(context.filesDir, "profile-backup-images").deleteRecursively()
        return context
    }

    private fun profile(uri: String) = SavedPlayerProfile(
        id = profileId,
        name = "Local",
        analyses = listOf(
            ScreenshotAnalysis(
                id = "analysis_123456",
                analyzedAtIso = Instant.ofEpochMilli(now - 60L * 60L * 1000L).toString(),
                imageUriString = uri
            )
        )
    )

    private fun source(context: Context): File {
        val directory = File(context.filesDir, "analysis-captures").apply { mkdirs() }
        return File(directory, "12345678-1234-1234-1234-123456789abc.jpg")
            .apply { writeBytes(ByteArray(4096) { (it % 251).toByte() }) }
    }

    private fun report(context: Context, file: File) =
        LocalProfileRestoreImageInspector.inspect(
            context, profile(Uri.fromFile(file).toString()), now
        )

    @Test
    fun copiesImageToNoBackupStorageAndVerifiesManifest() {
        val context = context()
        val source = source(context)
        val store = LocalProfileRestoreImageStore(context) { now }
        val manifest = store.prepare(profileId, accountId, operationId, report(context, source))
        assertNotNull(manifest)
        val saved = manifest!!
        assertEquals(1, saved.images.size)
        assertEquals(4096L, saved.totalBytes)
        assertEquals(64, saved.manifestSha256.length)
        assertTrue(saved.images.single().sha256.matches(Regex("[0-9a-f]{64}")))
        assertTrue(source.exists())
        source.delete()
        val reopened = LocalProfileRestoreImageStore(context).read(profileId, accountId, operationId)
        assertEquals(saved, reopened)
        val savedPath = "local_profile_restore_images_v1/" + accountId + "/" + profileId +
            "/" + operationId + "/" + saved.images.single().fileName
        assertTrue(File(context.noBackupFilesDir, savedPath).isFile)
    }

    @Test
    fun noImageProfileStillGetsAnExplicitEmptyManifest() {
        val context = context()
        val noImage = SavedPlayerProfile(
            id = profileId,
            name = "Local",
            analyses = listOf(ScreenshotAnalysis(id = "analysis_123456"))
        )
        val report = LocalProfileRestoreImageInspector.inspect(context, noImage, now)
        val manifest = LocalProfileRestoreImageStore(context) { now }
            .prepare(profileId, accountId, operationId, report)
        assertNotNull(manifest)
        assertTrue(manifest!!.images.isEmpty())
        assertEquals(0L, manifest.totalBytes)
        assertEquals(manifest, LocalProfileRestoreImageStore(context).read(profileId, accountId, operationId))
    }

    @Test
    fun refusesUnavailableImageReportWithoutCreatingRecoveryDirectory() {
        val context = context()
        val missing = File(context.filesDir, "analysis-captures/missing.jpg")
        val report = report(context, missing)
        assertFalse(report.canRecoverAllImages)
        val manifest = LocalProfileRestoreImageStore(context)
            .prepare(profileId, accountId, operationId, report)
        assertNull(manifest)
        val savedPath = "local_profile_restore_images_v1/" + accountId + "/" + profileId + "/" + operationId
        assertFalse(File(context.noBackupFilesDir, savedPath).exists())
    }

    @Test
    fun refusesToOverwriteExistingOperationDirectory() {
        val context = context()
        val source = source(context)
        val store = LocalProfileRestoreImageStore(context) { now }
        assertNotNull(store.prepare(profileId, accountId, operationId, report(context, source)))
        assertNull(store.prepare(profileId, accountId, operationId, report(context, source)))
    }

    @Test
    fun corruptedDurableImageMakesManifestUnreadableAndIsNotDeleted() {
        val context = context()
        val source = source(context)
        val store = LocalProfileRestoreImageStore(context) { now }
        val manifest = store.prepare(profileId, accountId, operationId, report(context, source))!!
        val savedPath = "local_profile_restore_images_v1/" + accountId + "/" + profileId +
            "/" + operationId + "/" + manifest.images.single().fileName
        val savedFile = File(context.noBackupFilesDir, savedPath)
        savedFile.writeBytes(byteArrayOf(1, 2, 3))
        assertNull(store.read(profileId, accountId, operationId))
        assertFalse(store.resolve(profileId, accountId, operationId))
        assertTrue(savedFile.exists())
    }

    @Test
    fun resolveDeletesOnlyTheValidatedOperationCopy() {
        val context = context()
        val source = source(context)
        val store = LocalProfileRestoreImageStore(context) { now }
        assertNotNull(store.prepare(profileId, accountId, operationId, report(context, source)))
        assertTrue(store.resolve(profileId, accountId, operationId))
        val savedPath = "local_profile_restore_images_v1/" + accountId + "/" + profileId + "/" + operationId
        assertFalse(File(context.noBackupFilesDir, savedPath).exists())
        assertTrue(source.exists())
    }
    @Test
    fun refusesSourceThatChangesAfterTheReadOnlyInspection() {
        val context = context()
        val source = source(context)
        val report = report(context, source)
        source.writeBytes(ByteArray(4096) { 42 })
        val store = LocalProfileRestoreImageStore(context) { now }
        assertNull(store.prepare(profileId, accountId, operationId, report))
        assertTrue(source.exists())
        assertFalse(store.hasAnyUnresolved())
    }

    @Test
    fun materializesDurableCopyAsStableContentAddressedProfileImageAfterSourceDeletion() {
        val context = context()
        val source = source(context)
        val store = LocalProfileRestoreImageStore(context) { now }
        val manifest = store.prepare(profileId, accountId, operationId, report(context, source))!!
        source.delete()

        val restoredUris = store.materializeForRestore(profileId, accountId, operationId)
        assertNotNull(restoredUris)
        val uri = Uri.parse(restoredUris!!.getValue("analysis_123456"))
        val restoredFile = File(uri.path!!)
        assertEquals("profile-backup-images", restoredFile.parentFile!!.name)
        assertEquals(manifest.images.single().sha256 + ".bin", restoredFile.name)
        assertEquals(manifest.images.single().sha256, java.security.MessageDigest.getInstance("SHA-256").digest(restoredFile.readBytes()).joinToString("") { "%02x".format(it) })

        val restoredProfile = profile(uri.toString())
        val inspected = LocalProfileRestoreImageInspector.inspect(context, restoredProfile, now)
        assertEquals(
            LocalProfileRestoreImageInspector.Status.AVAILABLE_BACKUP_IMAGE,
            inspected.references.single().status
        )
        assertTrue(inspected.canRecoverAllImages)
    }

    @Test
    fun refusesToOverwriteCorruptContentAddressedImageUsedByAnotherProfile() {
        val context = context()
        val source = source(context)
        val store = LocalProfileRestoreImageStore(context) { now }
        val manifest = store.prepare(profileId, accountId, operationId, report(context, source))!!
        val directory = File(context.filesDir, "profile-backup-images").apply { mkdirs() }
        val existing = File(directory, manifest.images.single().sha256 + ".bin")
            .apply { writeBytes(byteArrayOf(1, 2, 3)) }

        assertNull(store.materializeForRestore(profileId, accountId, operationId))
        assertArrayEquals(byteArrayOf(1, 2, 3), existing.readBytes())
    }

    @Test
    fun emptyImageManifestMaterializesToAnEmptyReferenceMap() {
        val context = context()
        val noImage = SavedPlayerProfile(id = profileId, name = "No images")
        val report = LocalProfileRestoreImageInspector.inspect(context, noImage, now)
        val store = LocalProfileRestoreImageStore(context) { now }
        assertNotNull(store.prepare(profileId, accountId, operationId, report))
        assertEquals(emptyMap<String, String>(), store.materializeForRestore(profileId, accountId, operationId))
    }

}

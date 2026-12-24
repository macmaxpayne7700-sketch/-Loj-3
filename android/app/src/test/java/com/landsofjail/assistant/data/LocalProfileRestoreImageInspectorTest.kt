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
import java.security.MessageDigest
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LocalProfileRestoreImageInspectorTest {
    private val now = 1_800_000_000_000L
    private val profileId = "profile_12345678"

    private fun context(): Context = RuntimeEnvironment.getApplication()

    private fun profile(vararg analyses: ScreenshotAnalysis) =
        SavedPlayerProfile(id = profileId, name = "Local", analyses = analyses.toList())

    private fun analysis(
        id: String = "analysis_123456",
        uri: String,
        analyzedAt: String = Instant.ofEpochMilli(now - 60L * 60L * 1000L).toString()
    ) = ScreenshotAnalysis(id = id, imageUriString = uri, analyzedAtIso = analyzedAt)

    private fun ownedAnalysisImage(context: Context, name: String = "12345678-1234-1234-1234-123456789abc.jpg"): File {
        val dir = File(context.filesDir, "analysis-captures").apply { mkdirs() }
        return File(dir, name).apply { writeBytes(byteArrayOf(1, 2, 3, 4, 5)) }
    }

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    @Test
    fun existingRecentAnalysisCaptureIsAvailableAndHasDigest() {
        val context = context()
        val file = ownedAnalysisImage(context)
        val report = LocalProfileRestoreImageInspector.inspect(
            context, profile(analysis(uri = Uri.fromFile(file).toString())), now
        )
        val reference = report.references.single()
        assertEquals(LocalProfileRestoreImageInspector.Status.AVAILABLE_ANALYSIS_CAPTURE, reference.status)
        assertEquals(sha256(file.readBytes()), reference.sha256)
        assertTrue(report.canRecoverAllImages)
    }

    @Test
    fun expiredAnalysisCaptureIsRejectedEvenWhenFileStillExists() {
        val context = context()
        val file = ownedAnalysisImage(context)
        val oldTimestamp = Instant.ofEpochMilli(now - 48L * 60L * 60L * 1000L - 1L).toString()
        val report = LocalProfileRestoreImageInspector.inspect(
            context, profile(analysis(uri = Uri.fromFile(file).toString(), analyzedAt = oldTimestamp)), now
        )
        assertEquals(LocalProfileRestoreImageInspector.Status.EXPIRED, report.references.single().status)
        assertFalse(report.canRecoverAllImages)
    }

    @Test
    fun missingAnalysisCaptureIsNotTreatedAsRecoverable() {
        val context = context()
        val missing = File(context.filesDir, "analysis-captures/12345678-1234-1234-1234-123456789abc.jpg")
        val report = LocalProfileRestoreImageInspector.inspect(
            context, profile(analysis(uri = Uri.fromFile(missing).toString())), now
        )
        assertEquals(LocalProfileRestoreImageInspector.Status.MISSING, report.references.single().status)
        assertFalse(report.canRecoverAllImages)
    }

    @Test
    fun backupRestoredImageMustMatchItsSha256Filename() {
        val context = context()
        val bytes = byteArrayOf(9, 8, 7, 6)
        val dir = File(context.filesDir, "profile-backup-images").apply { mkdirs() }
        val file = File(dir, sha256(bytes) + ".bin").apply { writeBytes(bytes) }
        val report = LocalProfileRestoreImageInspector.inspect(
            context, profile(analysis(uri = Uri.fromFile(file).toString())), now
        )
        assertEquals(LocalProfileRestoreImageInspector.Status.AVAILABLE_BACKUP_IMAGE, report.references.single().status)
        assertTrue(report.canRecoverAllImages)
    }

    @Test
    fun backupRestoredImageWithWrongDigestIsRejected() {
        val context = context()
        val dir = File(context.filesDir, "profile-backup-images").apply { mkdirs() }
        val file = File(dir, "a".repeat(64) + ".bin").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        val report = LocalProfileRestoreImageInspector.inspect(
            context, profile(analysis(uri = Uri.fromFile(file).toString())), now
        )
        assertEquals(LocalProfileRestoreImageInspector.Status.UNREADABLE, report.references.single().status)
        assertFalse(report.canRecoverAllImages)
    }

    @Test
    fun contentAndOutsideFileUrisAreRejected() {
        val context = context()
        val contentReport = LocalProfileRestoreImageInspector.inspect(
            context, profile(analysis(uri = "content://provider/image/1")), now
        )
        assertEquals(LocalProfileRestoreImageInspector.Status.UNSUPPORTED_URI, contentReport.references.single().status)

        val outside = File(context.cacheDir, "not-owned.jpg").apply { writeBytes(byteArrayOf(1)) }
        val outsideReport = LocalProfileRestoreImageInspector.inspect(
            context, profile(analysis(uri = Uri.fromFile(outside).toString())), now
        )
        assertEquals(LocalProfileRestoreImageInspector.Status.OUTSIDE_OWNED_STORAGE, outsideReport.references.single().status)
    }

    @Test
    fun duplicateAnalysisIdsWithImagePointersAreRejected() {
        val context = context()
        val first = ownedAnalysisImage(context)
        val second = File(first.parentFile, "87654321-4321-4321-4321-cba987654321.jpg")
            .apply { writeBytes(byteArrayOf(6, 7, 8)) }
        val report = LocalProfileRestoreImageInspector.inspect(
            context,
            profile(
                analysis(id = "duplicate_123", uri = Uri.fromFile(first).toString()),
                analysis(id = "duplicate_123", uri = Uri.fromFile(second).toString())
            ),
            now
        )
        assertEquals(LocalProfileRestoreImageInspector.Status.AVAILABLE_ANALYSIS_CAPTURE, report.references[0].status)
        assertEquals(LocalProfileRestoreImageInspector.Status.DUPLICATE_ANALYSIS_ID, report.references[1].status)
        assertFalse(report.canRecoverAllImages)
    }

    @Test
    fun malformedTimestampIsRetainedLikeTheExistingRetentionWorker() {
        val context = context()
        val file = ownedAnalysisImage(context)
        val report = LocalProfileRestoreImageInspector.inspect(
            context, profile(analysis(uri = Uri.fromFile(file).toString(), analyzedAt = "not-a-date")), now
        )
        assertEquals(LocalProfileRestoreImageInspector.Status.AVAILABLE_ANALYSIS_CAPTURE, report.references.single().status)
    }

    @Test
    fun blankImagePointerDoesNotBlockProfileRecovery() {
        val report = LocalProfileRestoreImageInspector.inspect(
            context(), profile(ScreenshotAnalysis(id = "analysis_123456")), now
        )
        assertEquals(LocalProfileRestoreImageInspector.Status.NO_IMAGE, report.references.single().status)
        assertTrue(report.canRecoverAllImages)
    }
}

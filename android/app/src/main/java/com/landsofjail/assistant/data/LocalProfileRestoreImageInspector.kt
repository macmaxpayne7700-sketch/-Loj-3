package com.landsofjail.assistant.data

import android.content.Context
import android.net.Uri
import com.landsofjail.assistant.model.SavedPlayerProfile
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest
import java.time.Instant

/**
 * Read-only preflight for local images referenced by a profile before cloud replacement.
 *
 * The caller must hold BackupStorageCoordinator.withExclusive so the 48-hour
 * retention worker, profile autosave and backup import cannot race this inspection.
 * This class does not copy, delete, or rewrite image files.
 */
internal object LocalProfileRestoreImageInspector {
    const val DEFAULT_MAX_AGE_MILLIS = 48L * 60L * 60L * 1000L
    const val MAX_IMAGE_BYTES = 32L * 1024L * 1024L

    enum class Status {
        AVAILABLE_ANALYSIS_CAPTURE,
        AVAILABLE_BACKUP_IMAGE,
        NO_IMAGE,
        EXPIRED,
        MISSING,
        INVALID_ANALYSIS_ID,
        INVALID_URI,
        UNSUPPORTED_URI,
        OUTSIDE_OWNED_STORAGE,
        INVALID_FILE_NAME,
        UNREADABLE,
        TOO_LARGE,
        DUPLICATE_ANALYSIS_ID
    }

    data class ImageReference(
        val analysisId: String,
        val uri: String,
        val status: Status,
        val canonicalPath: String? = null,
        val sizeBytes: Long? = null,
        val sha256: String? = null
    )

    data class Report(val references: List<ImageReference>) {
        val canRecoverAllImages: Boolean
            get() = references.all {
                it.status == Status.NO_IMAGE ||
                    it.status == Status.AVAILABLE_ANALYSIS_CAPTURE ||
                    it.status == Status.AVAILABLE_BACKUP_IMAGE
            }

        val unavailableCount: Int
            get() = references.count {
                it.status != Status.NO_IMAGE &&
                    it.status != Status.AVAILABLE_ANALYSIS_CAPTURE &&
                    it.status != Status.AVAILABLE_BACKUP_IMAGE
            }
    }

    fun inspect(
        context: Context,
        profile: SavedPlayerProfile,
        nowMillis: Long = System.currentTimeMillis(),
        maxAgeMillis: Long = DEFAULT_MAX_AGE_MILLIS
    ): Report {
        require(maxAgeMillis > 0L)
        val app = context.applicationContext
        val analysisDirectory = canonicalDirectory(File(app.filesDir, "analysis-captures")) ?: return Report(
            profile.analyses.map { analysis ->
                ImageReference(analysis.id, analysis.imageUriString, if (analysis.imageUriString.isBlank()) Status.NO_IMAGE else Status.OUTSIDE_OWNED_STORAGE)
            }
        )
        val backupDirectory = canonicalDirectory(File(app.filesDir, "profile-backup-images")) ?: return Report(
            profile.analyses.map { analysis ->
                ImageReference(analysis.id, analysis.imageUriString, if (analysis.imageUriString.isBlank()) Status.NO_IMAGE else Status.OUTSIDE_OWNED_STORAGE)
            }
        )
        val cutoff = if (nowMillis < Long.MIN_VALUE + maxAgeMillis) Long.MIN_VALUE else nowMillis - maxAgeMillis
        val seenIds = mutableSetOf<String>()
        val results = mutableListOf<ImageReference>()

        for (analysis in profile.analyses) {
            val uriText = analysis.imageUriString
            if (uriText.isBlank()) {
                results += ImageReference(analysis.id, uriText, Status.NO_IMAGE)
                continue
            }
            if (analysis.id.isBlank()) {
                results += ImageReference(analysis.id, uriText, Status.INVALID_ANALYSIS_ID)
                continue
            }
            if (!seenIds.add(analysis.id)) {
                results += ImageReference(analysis.id, uriText, Status.DUPLICATE_ANALYSIS_ID)
                continue
            }
            val uri = runCatching { Uri.parse(uriText) }.getOrNull()
                ?: run {
                    results += ImageReference(analysis.id, uriText, Status.INVALID_URI)
                    continue
                }
            if (uri.scheme != "file") {
                results += ImageReference(analysis.id, uriText, Status.UNSUPPORTED_URI)
                continue
            }
            if (uri.isOpaque || !uri.authority.isNullOrEmpty() || uri.query != null ||
                uri.fragment != null || uriText.any { it.isISOControl() } ||
                uri.path.isNullOrBlank() || !uri.path!!.startsWith("/")
            ) {
                results += ImageReference(analysis.id, uriText, Status.INVALID_URI)
                continue
            }
            val file = runCatching { File(uri.path!!).canonicalFile }.getOrNull()
            if (file == null) {
                results += ImageReference(analysis.id, uriText, Status.INVALID_URI)
                continue
            }
            val parent = file.parentFile
            val isAnalysisCapture = parent == analysisDirectory
            val isBackupImage = parent == backupDirectory
            if (!isAnalysisCapture && !isBackupImage) {
                results += ImageReference(analysis.id, uriText, Status.OUTSIDE_OWNED_STORAGE)
                continue
            }
            val validName = if (isAnalysisCapture) {
                ANALYSIS_CAPTURE_NAME.matches(file.name)
            } else {
                BACKUP_IMAGE_NAME.matches(file.name)
            }
            if (!validName) {
                results += ImageReference(analysis.id, uriText, Status.INVALID_FILE_NAME, file.path)
                continue
            }
            if (isAnalysisCapture && cutoff != Long.MIN_VALUE) {
                val analyzedAt = analysis.analyzedAtIso.takeIf { it.isNotBlank() }
                    ?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() }
                // Match the retention worker: malformed/missing timestamps are retained,
                // never interpreted as expired.
                if (analyzedAt != null && analyzedAt < cutoff) {
                    results += ImageReference(analysis.id, uriText, Status.EXPIRED, file.path)
                    continue
                }
            }
            if (!file.isFile) {
                results += ImageReference(analysis.id, uriText, Status.MISSING, file.path)
                continue
            }
            val size = file.length()
            if (size !in 1L..MAX_IMAGE_BYTES) {
                results += ImageReference(analysis.id, uriText, Status.TOO_LARGE, file.path, size)
                continue
            }
            if (!file.canRead()) {
                results += ImageReference(analysis.id, uriText, Status.UNREADABLE, file.path, size)
                continue
            }
            val beforeModified = file.lastModified()
            val hash = runCatching { sha256(file) }.getOrNull()
            if (hash == null || !file.isFile || file.length() != size ||
                file.lastModified() != beforeModified
            ) {
                results += ImageReference(analysis.id, uriText, Status.UNREADABLE, file.path, size)
                continue
            }
            if (isBackupImage && file.name.removeSuffix(".bin") != hash) {
                results += ImageReference(analysis.id, uriText, Status.UNREADABLE, file.path, size, hash)
                continue
            }
            results += ImageReference(
                analysis.id,
                uriText,
                if (isAnalysisCapture) Status.AVAILABLE_ANALYSIS_CAPTURE else Status.AVAILABLE_BACKUP_IMAGE,
                file.path,
                size,
                hash
            )
        }
        return Report(results)
    }

    private fun canonicalDirectory(file: File): File? =
        runCatching {
            if (!file.exists()) file.mkdirs()
            file.canonicalFile.takeIf { it.isDirectory }
        }.getOrNull()

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { input ->
            val buffer = ByteArray(8 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                if (count > 0) digest.update(buffer, 0, count)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private val ANALYSIS_CAPTURE_NAME = Regex(
        "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\.(jpg|jpeg|png|webp|heic|heif|gif|bmp|avif|img)"
    )
    private val BACKUP_IMAGE_NAME = Regex("[0-9a-f]{64}\\.bin")
}

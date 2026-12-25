package com.landsofjail.assistant.data

import android.content.Context
import android.net.Uri
import android.util.AtomicFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest

/**
 * Durable, private copy of profile images needed by a pending local-restore journal.
 *
 * The caller must hold the session lock and then BackupStorageCoordinator.withExclusive
 * for the complete inspect -> prepare -> cloud commit transaction. This store never
 * deletes source images and never follows arbitrary paths supplied by a manifest.
 */
internal class LocalProfileRestoreImageStore(
    context: Context,
    private val clock: () -> Long = System::currentTimeMillis
) {
    data class Image(
        val analysisId: String,
        val fileName: String,
        val sha256: String,
        val sizeBytes: Long,
        val sourceStatus: String
    )

    data class Manifest(
        val operationId: String,
        val profileId: String,
        val accountId: String,
        val createdAtMs: Long,
        val images: List<Image>,
        val manifestSha256: String,
        val totalBytes: Long
    )

    private val appContext = context.applicationContext
    private val root = File(appContext.noBackupFilesDir, ROOT_NAME)

    fun prepare(
        profileId: String,
        accountId: String,
        operationId: String,
        report: LocalProfileRestoreImageInspector.Report
    ): Manifest? {
        validateIdentity(profileId, accountId, operationId)
        if (!report.canRecoverAllImages) return null
        require(report.references.size <= MAX_REFERENCES) { "Trop de références d'image." }
        val parent = File(File(root, accountId), profileId)
        val operationDirectory = File(parent, operationId)
        if (operationDirectory.exists()) return null
        check(operationDirectory.mkdirs()) { "Impossible de créer le dossier de récupération des images." }

        val copied = mutableListOf<Image>()
        try {
            var totalBytes = 0L
            for (reference in report.references) {
                if (reference.status == LocalProfileRestoreImageInspector.Status.NO_IMAGE) continue
                require(
                    reference.status == LocalProfileRestoreImageInspector.Status.AVAILABLE_ANALYSIS_CAPTURE ||
                        reference.status == LocalProfileRestoreImageInspector.Status.AVAILABLE_BACKUP_IMAGE
                )
                val sourcePath = requireNotNull(reference.canonicalPath)
                val source = File(sourcePath).canonicalFile
                val expectedParent = File(rootForSource(reference.status, source), "").canonicalFile
                require(source.parentFile == expectedParent) { "Image source hors répertoire autorisé." }
                require(source.isFile && source.canRead()) { "Image source absente ou illisible." }
                val sourceSize = source.length()
                require(sourceSize in 1L..MAX_IMAGE_BYTES)
                require(reference.sizeBytes == sourceSize)
                val beforeModified = source.lastModified()
                val expectedDigest = requireNotNull(reference.sha256)
                require(expectedDigest.matches(SHA256))
                val fileName = digest(reference.analysisId) + ".img"
                val destination = File(operationDirectory, fileName)
                val temporary = File(operationDirectory, "$fileName.tmp")
                require(!destination.exists() && !temporary.exists())
                val actualDigest = copyAndDigest(source, temporary)
                require(actualDigest == expectedDigest) { "L'image source a changé depuis le précontrôle." }
                require(source.isFile && source.length() == sourceSize && source.lastModified() == beforeModified) {
                    "L'image source a changé pendant sa copie."
                }
                require(temporary.length() == sourceSize && digest(temporary) == expectedDigest)
                check(temporary.renameTo(destination)) { "Impossible de publier la copie durable." }
                totalBytes += sourceSize
                require(totalBytes <= MAX_TOTAL_BYTES) { "Volume total des images trop important." }
                copied += Image(
                    reference.analysisId,
                    fileName,
                    expectedDigest,
                    sourceSize,
                    reference.status.name
                )
            }
            val createdAt = clock().coerceAtLeast(0L)
            val unsigned = Manifest(operationId, profileId, accountId, createdAt, copied, "", totalBytes)
            val manifest = unsigned.copy(manifestSha256 = digest(encodeBody(unsigned)))
            writeManifest(operationDirectory, manifest)
            val verified = read(profileId, accountId, operationId)
                ?: error("Le manifeste de récupération n'a pas pu être relu.")
            require(verified == manifest) { "Le manifeste relu diffère de la copie préparée." }
            return manifest
        } catch (error: Exception) {
            rethrowFatal(error)
            // Do not leave a partial image set that could be mistaken for a valid manifest.
            deleteOperationDirectory(profileId, accountId, operationId)
            return null
        }
    }

    fun read(profileId: String, accountId: String, operationId: String): Manifest? {
        validateIdentity(profileId, accountId, operationId)
        val directory = operationDirectory(profileId, accountId, operationId)
        val file = AtomicFile(File(directory, MANIFEST_NAME))
        return runCatching {
            val bytes = file.openRead().use { input ->
                val out = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(8 * 1024)
                var total = 0
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    require(count <= MAX_MANIFEST_BYTES - total)
                    out.write(buffer, 0, count)
                    total += count
                }
                out.toByteArray()
            }
            decode(String(bytes, Charsets.UTF_8), directory)
        }.getOrElse { error ->
            rethrowFatal(error)
            null
        }
    }

    @Synchronized
    fun matchesJournals(expected: Set<Triple<String, String, String>>): Boolean {
        if (!root.exists()) return expected.isEmpty()
        if (!root.isDirectory) return false
        val actual = mutableSetOf<Triple<String, String, String>>()
        val accounts = root.listFiles() ?: return false
        for (accountDirectory in accounts) {
            if (!accountDirectory.isDirectory || !isValidSupabaseUserId(accountDirectory.name)) return false
            val profiles = accountDirectory.listFiles() ?: return false
            if (profiles.isEmpty()) return false
            for (profileDirectory in profiles) {
                if (!profileDirectory.isDirectory || !profileDirectory.name.matches(PROFILE_ID)) return false
                val operations = profileDirectory.listFiles() ?: return false
                if (operations.isEmpty()) return false
                for (operationDirectory in operations) {
                    if (!operationDirectory.isDirectory || !operationDirectory.name.matches(OPERATION_ID)) return false
                    val files = operationDirectory.list()?.toSet() ?: return false
                    if (files.any { it != MANIFEST_NAME && it != "$MANIFEST_NAME.bak" }) return false
                    if (!actual.add(Triple(accountDirectory.name, profileDirectory.name, operationDirectory.name))) return false
                }
            }
        }
        return actual == expected
    }

    /**
     * Recreates stable content-addressed image files for a local profile rollback.
     * Returned URIs point only into files/profile-backup-images, whose filenames are
     * verified SHA-256 values and which are not subject to the 48-hour capture purge.
     * The caller must hold BackupStorageCoordinator.withExclusive while materializing
     * and committing the restored profile references.
     */
    @Synchronized
    fun materializeForRestore(
        profileId: String,
        accountId: String,
        operationId: String
    ): Map<String, String>? {
        validateIdentity(profileId, accountId, operationId)
        val manifest = read(profileId, accountId, operationId) ?: return null
        val operationDirectory = operationDirectory(profileId, accountId, operationId).canonicalFile
        val backupDirectory = File(appContext.filesDir, "profile-backup-images")
        if (!backupDirectory.exists() && !backupDirectory.mkdirs()) return null
        val canonicalBackupDirectory = runCatching { backupDirectory.canonicalFile }.getOrNull()
            ?: return null
        if (!canonicalBackupDirectory.isDirectory ||
            canonicalBackupDirectory.parentFile != appContext.filesDir.canonicalFile
        ) return null

        val restored = linkedMapOf<String, String>()
        for (image in manifest.images) {
            val source = File(operationDirectory, image.fileName).canonicalFile
            if (source.parentFile != operationDirectory || !source.isFile ||
                source.length() != image.sizeBytes || digest(source) != image.sha256
            ) return null

            val destination = File(canonicalBackupDirectory, image.sha256 + ".bin").canonicalFile
            if (destination.parentFile != canonicalBackupDirectory) return null
            if (destination.exists()) {
                // Content-addressed files may be shared by other profiles. Never overwrite
                // an existing path whose contents do not match its own filename.
                if (!destination.isFile || destination.length() != image.sizeBytes ||
                    digest(destination) != image.sha256
                ) return null
            } else {
                val temporary = File(
                    canonicalBackupDirectory,
                    ".restore-" + digest(operationId) + "-" + image.sha256 + ".tmp"
                )
                if (temporary.exists() && !temporary.delete()) return null
                val copiedDigest = runCatching { copyAndDigest(source, temporary) }.getOrNull()
                if (copiedDigest != image.sha256 || temporary.length() != image.sizeBytes) {
                    temporary.delete()
                    return null
                }
                if (!temporary.renameTo(destination)) {
                    temporary.delete()
                    if (!destination.isFile || destination.length() != image.sizeBytes ||
                        digest(destination) != image.sha256
                    ) return null
                }
            }
            if (!destination.isFile || destination.length() != image.sizeBytes ||
                digest(destination) != image.sha256
            ) return null
            restored[image.analysisId] = Uri.fromFile(destination).toString()
        }
        return restored
    }

    @Synchronized
    fun hasAnyUnresolved(): Boolean {
        if (!root.exists()) return false
        if (!root.isDirectory) return true
        return root.listFiles()?.isNotEmpty() ?: true
    }

    /** Remove only the exact operation directory after the caller has resolved its journal. */
    fun resolve(profileId: String, accountId: String, operationId: String): Boolean {
        validateIdentity(profileId, accountId, operationId)
        val manifest = read(profileId, accountId, operationId) ?: return false
        if (manifest.operationId != operationId) return false
        return deleteOperationDirectory(profileId, accountId, operationId)
    }

    /** Called only after the matching journal is durably marked RESOLUTION_APPLIED. */
    @Synchronized
    fun deleteAfterJournalResolved(profileId: String, accountId: String, operationId: String): Boolean {
        validateIdentity(profileId, accountId, operationId)
        return deleteOperationDirectory(profileId, accountId, operationId)
    }

    private fun deleteOperationDirectory(profileId: String, accountId: String, operationId: String): Boolean {
        val directory = operationDirectory(profileId, accountId, operationId)
        val deleted = runCatching { !directory.exists() || directory.deleteRecursively() }.getOrDefault(false)
        if (!deleted) return false
        var parent = directory.parentFile
        while (parent != null && parent != root && parent.exists() && parent.list()?.isEmpty() == true) {
            if (!parent.delete()) break
            parent = parent.parentFile
        }
        if (root.exists() && root.list()?.isEmpty() == true) root.delete()
        return true
    }

    private fun rootForSource(
        status: LocalProfileRestoreImageInspector.Status,
        source: File
    ): File = when (status) {
        LocalProfileRestoreImageInspector.Status.AVAILABLE_ANALYSIS_CAPTURE ->
            File(source.parentFile!!.parentFile, "analysis-captures")
        LocalProfileRestoreImageInspector.Status.AVAILABLE_BACKUP_IMAGE ->
            File(source.parentFile!!.parentFile, "profile-backup-images")
        else -> error("Statut d'image non pris en charge.")
    }

    private fun operationDirectory(profileId: String, accountId: String, operationId: String): File =
        File(File(File(root, accountId), profileId), operationId)

    private fun validateIdentity(profileId: String, accountId: String, operationId: String) {
        require(profileId.matches(PROFILE_ID))
        require(isValidSupabaseUserId(accountId))
        require(operationId.matches(OPERATION_ID))
    }

    private fun writeManifest(directory: File, manifest: Manifest) {
        val body = encodeBody(manifest)
        val envelope = JSONObject().put("body", body).put("sha256", digest(body)).toString()
        val bytes = envelope.toByteArray(Charsets.UTF_8)
        require(bytes.size <= MAX_MANIFEST_BYTES)
        val atomic = AtomicFile(File(directory, MANIFEST_NAME))
        var stream: FileOutputStream? = null
        try {
            stream = atomic.startWrite()
            stream.write(bytes)
            stream.fd.sync()
            atomic.finishWrite(stream)
            stream = null
        } catch (error: Exception) {
            rethrowFatal(error)
            stream?.let(atomic::failWrite)
            throw error
        }
    }

    private fun encodeBody(manifest: Manifest): String {
        val images = JSONArray()
        manifest.images.forEach { image ->
            images.put(
                JSONObject()
                    .put("analysisId", image.analysisId)
                    .put("fileName", image.fileName)
                    .put("sha256", image.sha256)
                    .put("sizeBytes", image.sizeBytes)
                    .put("sourceStatus", image.sourceStatus)
            )
        }
        return JSONObject()
            .put("version", FORMAT_VERSION)
            .put("operationId", manifest.operationId)
            .put("profileId", manifest.profileId)
            .put("accountId", manifest.accountId)
            .put("createdAtMs", manifest.createdAtMs)
            .put("images", images)
            .toString()
    }

    private fun decode(raw: String, directory: File): Manifest {
        require(raw.toByteArray(Charsets.UTF_8).size <= MAX_MANIFEST_BYTES)
        val envelope = JSONObject(raw)
        val body = envelope.getString("body")
        require(envelope.getString("sha256") == digest(body))
        val json = JSONObject(body)
        require(json.getInt("version") == FORMAT_VERSION)
        val operationId = json.getString("operationId").also { require(it.matches(OPERATION_ID)) }
        val profileId = json.getString("profileId").also { require(it.matches(PROFILE_ID)) }
        val accountId = json.getString("accountId").also { require(isValidSupabaseUserId(it)) }
        val createdAt = json.getLong("createdAtMs").also { require(it >= 0L) }
        val array = json.getJSONArray("images")
        require(array.length() <= MAX_REFERENCES)
        val seen = mutableSetOf<String>()
        var totalBytes = 0L
        val images = (0 until array.length()).map { index ->
            val item = array.getJSONObject(index)
            val analysisId = item.getString("analysisId").also { require(it.isNotBlank() && seen.add(it)) }
            val fileName = item.getString("fileName")
            require(fileName == digest(analysisId) + ".img")
            val hash = item.getString("sha256").also { require(it.matches(SHA256)) }
            val size = item.getLong("sizeBytes").also { require(it in 1L..MAX_IMAGE_BYTES) }
            val status = item.getString("sourceStatus")
            require(
                status == LocalProfileRestoreImageInspector.Status.AVAILABLE_ANALYSIS_CAPTURE.name ||
                    status == LocalProfileRestoreImageInspector.Status.AVAILABLE_BACKUP_IMAGE.name
            )
            totalBytes += size
            require(totalBytes <= MAX_TOTAL_BYTES)
            val imageFile = File(directory, fileName).canonicalFile
            require(imageFile.parentFile == directory.canonicalFile && imageFile.isFile)
            require(imageFile.length() == size && digest(imageFile) == hash)
            Image(analysisId, fileName, hash, size, status)
        }
        require(directory.canonicalFile == operationDirectory(profileId, accountId, operationId).canonicalFile)
        require(totalBytes == images.sumOf { it.sizeBytes })
        require(totalBytes <= MAX_TOTAL_BYTES)
        val manifestDigest = digest(encodeBody(Manifest(operationId, profileId, accountId, createdAt, images, "", totalBytes)))
        require(envelope.getString("sha256") == manifestDigest)
        return Manifest(operationId, profileId, accountId, createdAt, images, manifestDigest, totalBytes)
    }

    private fun copyAndDigest(source: File, target: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(source).use { input ->
            FileOutputStream(target).use { output ->
                val buffer = ByteArray(8 * 1024)
                var total = 0L
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    total += count
                    require(total <= MAX_IMAGE_BYTES)
                    digest.update(buffer, 0, count)
                    output.write(buffer, 0, count)
                }
                output.flush()
                output.fd.sync()
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun digest(raw: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(raw.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    private fun digest(file: File): String {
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

    private fun rethrowFatal(error: Throwable) {
        if (error is VirtualMachineError || error is ThreadDeath || error is LinkageError) throw error
    }

    companion object {
        private const val ROOT_NAME = "local_profile_restore_images_v1"
        private const val MANIFEST_NAME = "manifest.json"
        private const val FORMAT_VERSION = 1
        private const val MAX_IMAGE_BYTES = LocalProfileRestoreImageInspector.MAX_IMAGE_BYTES
        private const val MAX_TOTAL_BYTES = 256L * 1024L * 1024L
        private const val MAX_MANIFEST_BYTES = 2 * 1024 * 1024
        private const val MAX_REFERENCES = 1000
        private val PROFILE_ID = Regex("[A-Za-z0-9_-]{8,80}")
        private val OPERATION_ID = Regex("[A-Za-z0-9_-]{8,80}")
        private val SHA256 = Regex("[0-9a-f]{64}")
    }
}

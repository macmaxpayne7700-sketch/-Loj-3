package com.landsofjail.assistant.data

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.util.AtomicFile
import com.landsofjail.assistant.model.GorillaDamageRecord
import com.landsofjail.assistant.model.SavedPlayerProfile
import com.landsofjail.assistant.model.ProgressionProfileCodec
import com.landsofjail.assistant.model.ProgressionPlayerProfile
import com.landsofjail.assistant.model.CalculatorDataMode
import kotlinx.serialization.Serializable
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.decodeFromStream
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.encodeToStream
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.FileInputStream
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.math.BigDecimal
import java.security.MessageDigest
import java.time.Instant
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking

private fun digestBackupArchiveStream(input: InputStream): Pair<Long, String> {
    val digest = MessageDigest.getInstance("SHA-256")
    var total = 0L
    input.use { stream ->
        val buffer = ByteArray(8192)
        while (true) {
            val count = stream.read(buffer)
            if (count < 0) break
            if (count == 0) {
                val single = stream.read()
                if (single < 0) break
                digest.update(single.toByte())
                total++
            } else {
                total += count
                digest.update(buffer, 0, count)
            }
        }
    }
    return total to digest.digest().joinToString("") { byte -> "%02x".format(byte) }
}

/**
 * Publish a private ZIP through Android AtomicFile while the caller holds
 * BackupStorageCoordinator.withExclusive. AtomicFile protects crash recovery;
 * the coordinator provides the application-level serialization.
 */
internal fun publishBackupArchiveWithAtomicFile(
    staged: File,
    destination: File,
    beforeFinishWrite: () -> Unit = {}
): Pair<Long, String> {
    require(staged.isFile) { "Archive temporaire absente." }
    require(destination.name.isNotBlank()) { "Nom de destination invalide." }
    val parent = requireNotNull(destination.absoluteFile.parentFile) {
        "Répertoire de destination absent."
    }
    require(parent.isDirectory) { "Répertoire de destination indisponible." }
    // AtomicFile can rename an existing base path to its backup name. Reject directories
    // explicitly so a malformed file:// destination can never be displaced as a ZIP file.
    require(!destination.exists() || destination.isFile) {
        "La destination de sauvegarde existe mais n'est pas un fichier."
    }

    val maximumBytes = 160L * 1024L * 1024L
    val expectedLength = staged.length()
    require(expectedLength in 1L..maximumBytes) {
        "Archive temporaire vide ou supérieure à 160 Mio."
    }
    val expected = FileInputStream(staged).use(::digestBackupArchiveStream)
    require(expected.first == expectedLength) {
        "La taille de l'archive préparée a changé pendant sa vérification."
    }

    val atomic = android.util.AtomicFile(destination)
    var activeStream: FileOutputStream? = null
    try {
        val output = atomic.startWrite()
        activeStream = output
        val digest = MessageDigest.getInstance("SHA-256")
        var total = 0L
        FileInputStream(staged).use { input ->
            val buffer = ByteArray(8192)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                if (count == 0) {
                    val single = input.read()
                    if (single < 0) break
                    require(total < maximumBytes) {
                        "Archive temporaire supérieure à 160 Mio."
                    }
                    output.write(single)
                    digest.update(single.toByte())
                    total++
                } else {
                    require(count.toLong() <= maximumBytes - total) {
                        "Archive temporaire supérieure à 160 Mio."
                    }
                    output.write(buffer, 0, count)
                    digest.update(buffer, 0, count)
                    total += count
                }
            }
        }
        output.flush()
        output.fd.sync()
        // Inject a deterministic failure while AtomicFile still owns its pending stream.
        beforeFinishWrite()
        val copied = total to digest.digest().joinToString("") { byte -> "%02x".format(byte) }
        require(copied == expected) {
            "La copie de l'archive ne correspond pas à la source préparée."
        }

        atomic.finishWrite(output)
        activeStream = null

        // Verify the committed bytes through AtomicFile's recovery-aware reader.
        val published = atomic.openRead().use(::digestBackupArchiveStream)
        require(published == expected) {
            "L'archive ZIP publiée ne correspond pas à l'archive préparée."
        }
        return published
    } catch (failure: Throwable) {
        activeStream?.let { stream ->
            try {
                atomic.failWrite(stream)
            } catch (cleanupFailure: Throwable) {
                failure.addSuppressed(cleanupFailure)
            }
        }
        throw failure
    }
}

/** Keep the same 48-hour image-retention boundary when creating offline ZIP backups. */
internal fun shouldIncludeBackupAnalysisImage(
    sourceCapturedAtEpochMillis: Long?,
    nowEpochMillis: Long,
    maxAgeMillis: Long = 48L * 60L * 60L * 1000L
): Boolean {
    require(maxAgeMillis > 0L)
    val capturedAt = sourceCapturedAtEpochMillis?.takeIf { it >= 0L }
        ?: return true // Legacy/unknown provenance must never cause premature image deletion.
    if (capturedAt > nowEpochMillis) return true
    val cutoff = if (nowEpochMillis < Long.MIN_VALUE + maxAgeMillis) Long.MIN_VALUE
        else nowEpochMillis - maxAgeMillis
    return capturedAt >= cutoff
}

internal fun withoutExpiredBackupAnalysisImages(
    profiles: List<SavedPlayerProfile>,
    nowEpochMillis: Long
): List<SavedPlayerProfile> = profiles.map { profile ->
    profile.copy(analyses = profile.analyses.map { analysis ->
        if (analysis.imageUriString.isNotBlank() &&
            !shouldIncludeBackupAnalysisImage(analysis.sourceCapturedAtEpochMillis, nowEpochMillis)
        ) analysis.copy(imageUriString = "") else analysis
    })
}

/** Exact numeric conversion: reject fractions, overflow and lossy floating-point coercion. */
internal fun parseBackupNonNegativeLong(raw: Any?): Long? = when (raw) {
    is Int -> raw.toLong().takeIf { it >= 0L }
    is Long -> raw.takeIf { it >= 0L }
    is Number -> runCatching {
        BigDecimal(raw.toString()).longValueExact().takeIf { it >= 0L }
    }.getOrNull()
    else -> null
}

/** Reject coercive JSON number/string conversions in the ZIP manifest header. */
internal fun validateBackupManifestHeader(manifest: JSONObject, imageCount: Int? = null) {
    require(manifest.opt("version")?.let(::parseBackupNonNegativeLong) == 1L) {
        "Version de sauvegarde non compatible ou mal typée."
    }
    if (imageCount != null) {
        require(imageCount >= 0 &&
            manifest.opt("image_count")?.let(::parseBackupNonNegativeLong) == imageCount.toLong()
        ) {
            "Le nombre d'images du manifeste est invalide ou mal typé."
        }
    }
}

/** Require canonical SHA-256 checksum values before comparing archive contents. */
internal fun validateBackupChecksumValues(checksums: JSONObject) {
    checksums.keys().forEach { name ->
        val value = checksums.opt(name)
        require(value is String && value.matches(Regex("[0-9a-fA-F]{64}"))) {
            "Empreinte SHA-256 absente ou mal formée pour $name."
        }
    }
}

/** Limits physical source bytes, including ZIP padding after the final entry. */
/** Copies an image with a bounded buffer, durable file flush and incremental SHA-256. */
internal fun copyImageStreamToFile(
    input: InputStream,
    destination: File,
    maxBytes: Long
): Pair<Long, String> {
    require(maxBytes >= 0L)
    try {
        val digest = MessageDigest.getInstance("SHA-256")
        var total = 0L
        input.use { stream ->
            FileOutputStream(destination).use { output ->
                val buffer = ByteArray(8192)
                while (true) {
                    val count = stream.read(buffer)
                    if (count < 0) break
                    if (count == 0) {
                        // Defend against custom streams that report no bulk-read progress.
                        val single = stream.read()
                        if (single < 0) break
                        require(total < maxBytes) { "Une capture dépasse la limite autorisée." }
                        val value = single.toByte()
                        digest.update(value)
                        output.write(single)
                        total++
                        continue
                    }
                    require(count.toLong() <= maxBytes - total) {
                        "Une capture dépasse la limite autorisée."
                    }
                    total += count
                    digest.update(buffer, 0, count)
                    output.write(buffer, 0, count)
                }
                output.fd.sync()
            }
        }
        val hash = digest.digest().joinToString("") { byte -> "%02x".format(byte) }
        return total to hash
    } catch (failure: Throwable) {
        destination.delete()
        throw failure
    }
}

internal fun interface BackupRestorePreferenceCommitter {
    fun commit(editor: android.content.SharedPreferences.Editor): Boolean
}

internal object DefaultBackupRestorePreferenceCommitter : BackupRestorePreferenceCommitter {
    override fun commit(editor: android.content.SharedPreferences.Editor): Boolean = editor.commit()
}

internal interface BackupRestoreFileOps {
    fun copyAndSync(source: File, destination: File)
    fun hashFile(file: File): String
    fun rename(source: File, destination: File): Boolean
}

internal object DefaultBackupRestoreFileOps : BackupRestoreFileOps {
    override fun copyAndSync(source: File, destination: File) {
        FileInputStream(source).use { input ->
            FileOutputStream(destination).use { output ->
                input.copyTo(output, 8192)
                output.fd.sync()
            }
        }
    }

    override fun hashFile(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { input ->
            val buffer = ByteArray(8192)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().joinToString("") { byte -> "%02x".format(byte) }
    }
    override fun rename(source: File, destination: File): Boolean = source.renameTo(destination)
}

internal fun publishRestoredBackupImage(
    staged: File, temporary: File, destination: File, expectedSha256: String,
    fileOps: BackupRestoreFileOps = DefaultBackupRestoreFileOps
) {
    try {
        fileOps.copyAndSync(staged, temporary)
        require(fileOps.hashFile(temporary) == expectedSha256) {
            "Vérification de la capture restaurée impossible."
        }
        if (!fileOps.rename(temporary, destination)) {
            error("Impossible d'enregistrer une capture restaurée.")
        }
    } catch (failure: Throwable) {
        temporary.delete()
        throw failure
    }
}

internal class MaxBytesInputStream(
    input: InputStream,
    private val maxBytes: Long
) : FilterInputStream(input) {
    private var bytesRead = 0L

    init {
        require(maxBytes >= 0L)
    }

    override fun read(): Int {
        if (bytesRead >= maxBytes) {
            val extra = `in`.read()
            if (extra == -1) return -1
            throw IOException("Archive source exceeds the physical size limit.")
        }
        val value = `in`.read()
        if (value != -1) bytesRead++
        return value
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (offset < 0 || length < 0 || length > buffer.size - offset) {
            throw IndexOutOfBoundsException()
        }
        if (length == 0) return 0
        if (bytesRead >= maxBytes) return read().let { if (it == -1) -1 else {
            buffer[offset] = it.toByte()
            1
        } }
        val allowed = minOf(length.toLong(), maxBytes - bytesRead).toInt()
        val count = `in`.read(buffer, offset, allowed)
        if (count == 0) {
            // Some custom streams can report no bulk-read progress. Force one-byte
            // progress so ZIP consumers cannot spin indefinitely on this bounded wrapper.
            val single = `in`.read()
            if (single == -1) return -1
            buffer[offset] = single.toByte()
            bytesRead++
            return 1
        }
        if (count > 0) bytesRead += count
        return count
    }

    // FilterInputStream delegates skip/mark/reset to the wrapped stream by default.
    // That would let callers bypass or desynchronize the physical-byte counter.
    override fun skip(count: Long): Long {
        if (count <= 0L) return 0L
        if (bytesRead >= maxBytes) {
            val extra = `in`.read()
            if (extra == -1) return 0L
            throw IOException("Archive source exceeds the physical size limit.")
        }
        val allowed = minOf(count, maxBytes - bytesRead)
        val skipped = `in`.skip(allowed)
        if (skipped > 0L) bytesRead += skipped
        return skipped
    }

    override fun markSupported(): Boolean = false

    override fun mark(readlimit: Int) = Unit

    override fun reset() {
        throw IOException("Mark/reset is not supported by the bounded archive stream.")
    }
}

/**
 * Delete only a newly-created SAF document. If the DocumentsContract route is unsupported
 * or denied, fall back to ContentResolver.delete; both operations remain best-effort.
 */
internal fun cleanupCreatedSafDocument(
    deleteDocument: () -> Boolean,
    fallbackDelete: () -> Int
) {
    val deleted = try {
        deleteDocument()
    } catch (_: Exception) {
        false
    }
    if (!deleted) {
        try {
            fallbackDelete()
        } catch (_: Exception) {
            // A provider may deny deletion; the caller preserves the original export failure.
        }
    }
}

/**
 * Runs publication to a document freshly created by ActivityResultContracts.CreateDocument.
 * If publication fails, remove only that newly-created document on a best-effort basis.
 * The original publication error is always rethrown, even when cleanup also fails.
 */
internal inline fun <T> publishCreatedSafDocument(
    publish: () -> T,
    cleanupCreatedDocument: () -> Unit
): T {
    return try {
        publish()
    } catch (failure: Throwable) {
        runCatching(cleanupCreatedDocument)
        throw failure
    }
}

/**
 * Offline transfer archive for the current multi-profile data model.
 *
 * Only player data is exported. Authentication, API keys and all unrelated local
 * preferences remain on the destination device.
 */
object PlayerProfileBackupArchive {
    private const val FORMAT = "landsofjail-player-profiles"
    private const val VERSION = 1
    private const val PREFS = "loj_assistant"
    private const val PROFILES_KEY = "player_profiles_v1"
    private const val ACTIVE_PROFILE_KEY = "active_profile_id"
    private const val GORILLA_KEY = "gorilla_damage_log_v1"
    private const val IMAGE_PREFIX = "images/"
    private const val ARCHIVE_URI_PREFIX = "lojbackup://"
    private const val IMAGE_DIR = "profile-backup-images"
    private const val MAX_ENTRY_BYTES = 32L * 1024L * 1024L
    // Metadata is decoded into memory; keep it much smaller than the aggregate image budget.
    private const val MAX_MANIFEST_BYTES = 1L * 1024L * 1024L
    private const val MAX_PROFILE_DATA_BYTES = 16L * 1024L * 1024L
    private const val MAX_ARCHIVE_BYTES = 160L * 1024L * 1024L
    // Match the exact maximum final ZIP size enforced by the exporter.
    private const val MAX_ARCHIVE_STREAM_BYTES = MAX_ARCHIVE_BYTES
    private const val MAX_IMAGES = 1000
    internal const val MAX_PROFILES = 100
    private const val MAX_ENTRIES = MAX_IMAGES + 2
    private val SUPPORTED_ROUTINE_IDS = setOf("g1", "g2", "tr", "aj", "vip", "sh")
    private val LOCAL_PROGRESS_PREFERENCE_KEYS = setOf(
        "goal_power", "goal_troops", "goal_resources"
    ) + (0..4).map { "svs_prep_check_$it" }
    private val PROGRESSION_PREFERENCE_KEY = Regex("progression_profile_([A-Za-z0-9_-]{8,80})")
    private val PROGRESSION_MIGRATION_KEY = Regex("progression_profile_migrated_([A-Za-z0-9_-]{8,80})")

    private fun isLocalProgressPreferenceKey(key: String): Boolean =
        key in LOCAL_PROGRESS_PREFERENCE_KEYS ||
            PROGRESSION_PREFERENCE_KEY.matches(key) ||
            PROGRESSION_MIGRATION_KEY.matches(key)

    private fun localProgressPreferenceKeys(existing: Set<String>): Set<String> =
        LOCAL_PROGRESS_PREFERENCE_KEYS + existing.filter {
            PROGRESSION_PREFERENCE_KEY.matches(it) || PROGRESSION_MIGRATION_KEY.matches(it)
        }

    internal fun readOptionalPreferenceString(snapshot: Map<String, *>, key: String): String? {
        if (!snapshot.containsKey(key)) return null
        val value = snapshot[key]
        require(value is String && value.isNotBlank()) {
            "La préférence de sauvegarde $key est mal typée ou vide ; export interrompu sans omission silencieuse."
        }
        return value
    }

    internal fun resolveActiveProfileId(values: Map<String, *>, profiles: List<SavedPlayerProfile>): String {
        val raw = if (values.containsKey(ACTIVE_PROFILE_KEY)) {
            values[ACTIVE_PROFILE_KEY].also {
                require(it is String) {
                    "L'identifiant du profil actif est mal typé ; export interrompu sans sélection arbitraire."
                }
            } as String
        } else {
            "profile-main"
        }
        require(raw.isNotBlank()) {
            "L'identifiant du profil actif est vide ; export interrompu."
        }
        require(profiles.any { it.id == raw }) {
            "Le profil actif est absent de la liste. Export annulé pour éviter une sauvegarde incohérente."
        }
        return raw
    }

    internal fun validateProfileCount(count: Int) {
        require(count in 1..MAX_PROFILES) {
            "La sauvegarde doit contenir entre 1 et $MAX_PROFILES profils."
        }
    }

    /**
     * Bound persisted profile JSON before parsing it. Counting UTF-8 bytes directly
     * avoids allocating a second, potentially unbounded byte array just to enforce
     * the archive metadata limit.
     */
    internal fun validateBackupProfileJsonSize(raw: String, maxBytes: Long = MAX_PROFILE_DATA_BYTES) {
        require(maxBytes >= 0L)
        var total = 0L
        var index = 0
        while (index < raw.length) {
            val current = raw[index]
            val width = when {
                current.code <= 0x7f -> 1L
                current.code <= 0x7ff -> 2L
                Character.isHighSurrogate(current) &&
                    index + 1 < raw.length && Character.isLowSurrogate(raw[index + 1]) -> {
                    index++
                    4L
                }
                Character.isSurrogate(current) -> 1L // UTF-8 encoder replacement for malformed UTF-16.
                else -> 3L
            }
            total += width
            require(total <= maxBytes) {
                "Les données des profils dépassent la limite de 16 Mio. Export annulé."
            }
            index++
        }
    }

    internal fun validateProfileIdentity(profiles: List<SavedPlayerProfile>) {
        validateProfileCount(profiles.size)
        require(profiles.all { it.id.matches(Regex("[A-Za-z0-9_-]{8,80}")) }) {
            "La sauvegarde contient un identifiant de profil invalide."
        }
        require(profiles.map { it.id }.distinct().size == profiles.size) {
            "La sauvegarde contient des identifiants de profil en double."
        }
        require(profiles.all { it.name.trim().length in 1..32 }) {
            "Chaque nom de profil doit contenir de 1 à 32 caractères."
        }
    }

    /**
     * Every archived image must be referenced by a profile, and every nonblank
     * archived image reference must resolve to an entry. Reject orphan payloads
     * before creating files in the destination image directory.
     */
    internal fun validateBackupImageReferences(
        profiles: List<SavedPlayerProfile>,
        imageEntryNames: Set<String>
    ) {
        val referencedEntries = linkedSetOf<String>()
        profiles.forEach { profile ->
            profile.analyses.forEach { analysis ->
                val uri = analysis.imageUriString
                if (uri.isNotBlank()) {
                    require(uri.startsWith(ARCHIVE_URI_PREFIX + IMAGE_PREFIX)) {
                        "Référence de capture externe interdite dans la sauvegarde."
                    }
                    referencedEntries += uri.removePrefix(ARCHIVE_URI_PREFIX)
                }
            }
        }
        require(referencedEntries == imageEntryNames) {
            "Les captures de la sauvegarde ne correspondent pas exactement aux références des profils."
        }
    }

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    @Serializable
    private data class BackupPayload(
        val profiles: List<SavedPlayerProfile>,
        val activeProfileId: String,
        val gorillaDamageLog: List<GorillaDamageRecord>,
        val legacyAccountPreferencesJson: String? = null,
        val legacyRoutinePreferencesJson: String? = null,
        val routineItemsJson: String? = null,
        val localProgressPreferencesJson: String? = null,
        val cloudAllianceId: String? = null,
        // Null identifies an older ZIP format; an empty list is a valid snapshot
        // for an archive whose profiles have no Coach data yet.
        val progressionProfiles: List<ProgressionPlayerProfile>? = null
    )

    data class Report internal constructor(
        val profiles: Int,
        val images: Int,
        val createdAt: String,
        /**
         * Export-only proof: SHA-256 of the exact archive bytes verified before publication or read back from SAF.
         * Imports leave this empty because they do not create a new archive.
         */
        val verifiedArchiveSha256: String = "",
        /**
         * Export-only fingerprints of the exact local profile snapshots represented
         * in the archive. Imports leave this empty.
         */
        val profileFingerprints: Map<String, String> = emptyMap()
    )

    internal fun parseLegacyCloudAllianceId(values: Map<String, *>): String? {
    if (!values.containsKey("cloud_alliance_id")) return null
    val raw = values["cloud_alliance_id"]
    require(raw is String) {
        "Identifiant d'alliance historique mal typé ; export interrompu sans omission silencieuse."
    }
    val normalized = raw.trim()
    if (normalized.isEmpty()) return null
    require(normalized.matches(Regex("(?i)^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$"))) {
        "Identifiant d'alliance historique invalide ; export interrompu sans omission silencieuse."
    }
    return normalized
}

internal fun rethrowFatalBackupFailure(error: Throwable) {
    if (error is VirtualMachineError || error is ThreadDeath || error is LinkageError) {
        throw error
    }
}

private data class ImageFile(val entryName: String, val file: File, val length: Long)

private data class StagedArchiveImage(
    val file: File,
    val length: Long,
    val sha256: String
)

private data class StagedArchiveEntries(
    val metadata: Map<String, ByteArray>,
    val profilesFile: File,
    val images: Map<String, StagedArchiveImage>
) {
    val keys: Set<String> get() = metadata.keys + "profiles.json" + images.keys

    operator fun get(name: String): ByteArray? = metadata[name]

    fun cleanup() {
        (images.values.map { it.file } + profilesFile).distinct().forEach { file ->
            if (file.exists()) file.delete()
        }
    }
}

    /**
     * Creates a complete archive in the app-private cache for cloud transport.
     * The returned file belongs to the caller and must be deleted after upload.
     */
    /**
     * Removes only abandoned cloud-export ZIPs after the caller has confirmed that no
     * resumable TUS upload is pending. A pending upload's source must never be swept.
     */
    internal fun cleanupAbandonedCloudBackupArchives(context: Context): Int =
        BackupStorageCoordinator.withExclusive {
            val directory = context.applicationContext.noBackupFilesDir.canonicalFile
            val staleBefore = System.currentTimeMillis() - 24L * 60L * 60L * 1000L
            var deleted = 0
            directory.listFiles()?.forEach { file ->
                val modifiedAt = file.lastModified()
                if (!file.isFile || !file.name.startsWith("loj-profile-backup-cloud-") ||
                    !file.name.endsWith(".zip") || modifiedAt <= 0L || modifiedAt >= staleBefore
                ) return@forEach
                val canonical = runCatching { file.canonicalFile }
                    .onFailure(::rethrowFatalBackupFailure)
                    .getOrNull() ?: return@forEach
                if (canonical.parentFile == directory && canonical.delete()) deleted++
            }
            deleted
        }

    fun exportToCacheFile(context: Context): Pair<File, Report> =
        BackupStorageCoordinator.withExclusive {
            val app = context.applicationContext
            // Create the source while holding the same lock as abandoned-archive cleanup.
            // Otherwise cleanup could delete this fresh ZIP between file creation and export.
            val archive = File.createTempFile(
                "loj-profile-backup-cloud-",
                ".zip",
                app.noBackupFilesDir
            )
            try {
                val report = exportToUri(app, Uri.fromFile(archive))
                require(archive.isFile && archive.length() in 1L..MAX_ARCHIVE_BYTES) {
                    "L'archive ZIP préparée est absente ou dépasse la limite autorisée."
                }
                archive to report
            } catch (failure: Throwable) {
                archive.delete()
                throw failure
            }
        }

    /** Imports a downloaded cloud archive through the same locked, validated ZIP path as SAF. */
    fun importFromFile(
        context: Context,
        source: File,
        beforeImport: () -> Unit = {}
    ): Report {
        require(source.isFile && source.length() in 1L..MAX_ARCHIVE_BYTES) {
            "Fichier de sauvegarde absent, vide ou supérieur à 160 Mio."
        }
        val app = context.applicationContext
        val canonicalSource = source.canonicalPath
        val privateRoots = listOf(app.cacheDir, app.noBackupFilesDir)
        require(privateRoots.any { root ->
            canonicalSource.startsWith(root.canonicalPath + File.separator)
        }) {
            "L'import cloud doit utiliser un fichier privé du cache ou du répertoire sans sauvegarde de l'application."
        }
        return BackupStorageCoordinator.withExclusive {
            BackupStorageCoordinator.invalidatePendingAutosaves()
            try {
                // Run the caller's final queue/capture guard while holding the same
                // exclusive lock as import, immediately before any archive data is read.
                beforeImport()
                importFromInputLocked(context.applicationContext, openSource = { FileInputStream(source) })
            } finally {
                BackupStorageCoordinator.invalidatePendingAutosaves()
            }
        }
    }

    /** Re-reads the user-selected SAF document and verifies the exact bytes approved at export. */
    fun verifyExportedArchive(context: Context, source: Uri, expectedSha256: String): Boolean {
        if (!expectedSha256.matches(Regex("[0-9a-f]{64}"))) return false
        return runCatching {
            val app = context.applicationContext
            val input = if (source.scheme == "file") {
                openPrivateArchiveFile(app, source)
            } else {
                app.contentResolver.openInputStream(source)
                    ?: return@runCatching false
            }
            digestStream(input).second == expectedSha256
        }.onFailure(::rethrowFatalBackupFailure).getOrDefault(false)
    }

    /** Canonical fingerprint shared by export and the later explicit adoption confirmation. */
    fun fingerprintProfile(profile: SavedPlayerProfile): String =
        ProfileOwnershipRegistry.fingerprint(json.encodeToString(profile))

    /**
     * Export to the new document returned by ActivityResultContracts.CreateDocument.
     * Do not use this for arbitrary/existing SAF URIs: cleanup is allowed only because
     * the caller owns a URI that the CreateDocument contract has just created.
     */
    fun exportToCreatedDocumentUri(context: Context, destination: Uri): Report =
        publishCreatedSafDocument(
            publish = { exportToUri(context, destination) },
            cleanupCreatedDocument = {
                val resolver = context.applicationContext.contentResolver
                cleanupCreatedSafDocument(
                    deleteDocument = {
                        DocumentsContract.deleteDocument(resolver, destination)
                    },
                    fallbackDelete = { resolver.delete(destination, null, null) }
                )
            }
        )

    /**
     * Export writes only to the chosen destination, except for the one-time Coach migration:
     * validated legacy per-profile Coach data is moved into the current preference store
     * under the storage lock so it can be included in the archive. No other player data
     * or unrelated local preferences are changed by export.
     */
    fun exportToUri(context: Context, destination: Uri): Report =
        BackupStorageCoordinator.withExclusive { exportToUriLocked(context, destination) }

    @OptIn(ExperimentalSerializationApi::class)
    private fun exportToUriLocked(context: Context, destination: Uri): Report {
        val app = context.applicationContext
        val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        // SharedPreferences.getAll() returns one synchronized snapshot of the complete map.
        // Profile keys are committed together by the autosave Editor, so reading this map
        // once prevents an export from combining values from two autosave generations.
        var preferenceSnapshot = prefs.all.toMap()
        val rawProfiles = readOptionalPreferenceString(preferenceSnapshot, PROFILES_KEY) ?: "[]"
        // Reject oversized persisted JSON before decoding it into a potentially large object graph.
        validateBackupProfileJsonSize(rawProfiles)
        val profiles = json.decodeFromString<List<SavedPlayerProfile>>(rawProfiles)
        validateProfileIdentity(profiles)

        // Migrate each profile's legacy DataStore, SharedPreferences and Forticlad
        // inventory while the archive coordinator lock is held. This is intentionally
        // completed before the single preference snapshot used by the ZIP payload.
        val progressionProfilesForBackup = profiles.map { profile ->
            runBlocking(Dispatchers.IO) {
                ProgressionProfileMigration.loadForBackup(app, profile.id)
            }
        }
        require(
            progressionProfilesForBackup.map { it.profileId }.toSet() == profiles.map { it.id }.toSet() &&
                progressionProfilesForBackup.map { it.profileId }.distinct().size == progressionProfilesForBackup.size
        ) {
            "Les profils Coach ne correspondent pas exactement aux profils joueurs exportés."
        }
        preferenceSnapshot = prefs.all.toMap()

        val activeProfileId = resolveActiveProfileId(preferenceSnapshot, profiles)
        val activeProfile = profiles.first { it.id == activeProfileId }
        // Per-profile history is authoritative; never merge a destination's old global key.
        val gorillaForBackup = activeProfile.gorillaRuns
        val imageBytes = linkedMapOf<String, ImageFile>()
        var totalImageBytes = 0L
        var stagedProfilesJson: File? = null

        try {
        val exportProfiles = withoutExpiredBackupAnalysisImages(profiles, System.currentTimeMillis())
        val archivedProfiles = exportProfiles.map { profile ->
            profile.copy(
                analyses = profile.analyses.map { analysis ->
                    val source = analysis.imageUriString.trim()
                    if (source.isEmpty()) {
                        analysis
                    } else {
                        val image = imageBytes[source] ?: readImage(app, source).let { loaded ->
                            // Different source URIs can resolve to identical image bytes.
                            // Keep only one staged file for each SHA-256 entry.
                            val existing = imageBytes.values.firstOrNull {
                                it.entryName == loaded.entryName
                            }
                            if (existing != null) {
                                loaded.file.delete()
                                existing.also { imageBytes[source] = it }
                            } else {
                                totalImageBytes += loaded.length
                                if (totalImageBytes > MAX_ARCHIVE_BYTES) {
                                    loaded.file.delete()
                                    error("Les images dépassent la limite de 160 Mio.")
                                }
                                if (imageBytes.values.map { it.entryName }.distinct().size >= MAX_IMAGES) {
                                    loaded.file.delete()
                                    error("La sauvegarde contient plus de 1 000 images.")
                                }
                                loaded.also { imageBytes[source] = it }
                            }
                        }
                        analysis.copy(imageUriString = ARCHIVE_URI_PREFIX + image.entryName)
                    }
                }
            )
        }

        val legacyAccountPrefs = app.getSharedPreferences("lands_of_jail_account_v1", Context.MODE_PRIVATE)
        val legacyRoutinePrefs = app.getSharedPreferences("offline_routine", Context.MODE_PRIVATE)
        val quarantinedKeys = (
            preferenceSnapshot.keys +
                legacyAccountPrefs.all.keys +
                legacyRoutinePrefs.all.keys
            ).filter { key ->
                key.contains("corrupt", ignoreCase = true) &&
                    key.contains("backup", ignoreCase = true)
            }.distinct()
        require(quarantinedKeys.isEmpty()) {
            "Export bloqué : des données historiques sont en quarantaine (${quarantinedKeys.size} élément(s)). Récupération nécessaire avant la sauvegarde."
        }
        val legacyAccountSnapshot = readOptionalPreferenceString(preferenceSnapshot, "legacy_account_preferences_v1")
            ?: encodeLegacyPreferences(legacyAccountPrefs, setOf("analyses", "pending_background_analyses"))
        val legacyRoutineSnapshot = readOptionalPreferenceString(preferenceSnapshot, "legacy_routine_preferences_v1")
            ?: encodeLegacyPreferences(legacyRoutinePrefs, emptySet())

        val storedRoutineItemsSnapshot = readOptionalPreferenceString(preferenceSnapshot, "routine_items_v1")

        // A new-format backup with no routine data means an empty schedule, not
        // "leave the destination tablet's old schedule untouched". Preserve null
        // only when legacy routine preferences exist and must be migrated on import.
        val routineItemsSnapshot = storedRoutineItemsSnapshot
            ?: if (legacyRoutineSnapshot == "{}") "[]" else null
        val localProgressSnapshot = encodeLegacyPreferences(
            preferenceSnapshot,
            preferenceSnapshot.keys.filterNot(::isLocalProgressPreferenceKey).toSet()
        )
        val cloudAllianceId = parseLegacyCloudAllianceId(legacyAccountPrefs.all)
        routineItemsSnapshot?.let(::validateRoutineItems)
        legacyAccountSnapshot.takeIf { it != "{}" }?.let(::validateLegacyPreferences)
        legacyRoutineSnapshot.takeIf { it != "{}" }?.let(::validateLegacyPreferences)
        localProgressSnapshot.takeIf { it != "{}" }?.let(::validateLocalProgressPreferences)

        val payload = BackupPayload(
            profiles = archivedProfiles,
            activeProfileId = activeProfileId,
            gorillaDamageLog = gorillaForBackup,
            // Empty snapshots are meaningful: clear stale legacy state on the
            // destination instead of silently retaining data from another device.
            legacyAccountPreferencesJson = legacyAccountSnapshot,
            legacyRoutinePreferencesJson = legacyRoutineSnapshot,
            routineItemsJson = routineItemsSnapshot,
            // Include an empty snapshot too: importing a source with no legacy SvS
            // values must clear stale destination-device values rather than retain them.
            localProgressPreferencesJson = localProgressSnapshot,
            cloudAllianceId = cloudAllianceId,
            progressionProfiles = progressionProfilesForBackup
        )
        // Bind each source-device profile snapshot to the verified archive report. The
        // fingerprint is captured before image URIs are rewritten to archive-local refs.
        val profileFingerprints = profiles.associate { profile ->
            profile.id to fingerprintProfile(profile)
        }
        // Encode directly to a bounded private file: never materialize the complete
        // profiles.json payload as a second in-memory ByteArray.
        val profilesFile = File.createTempFile("loj-export-profiles-", ".tmp", app.cacheDir)
        stagedProfilesJson = profilesFile
        FileOutputStream(profilesFile).use { fileOutput ->
            BackupArchiveBoundedOutputStream(fileOutput, MAX_PROFILE_DATA_BYTES).use { bounded ->
                json.encodeToStream(payload, bounded)
                bounded.flush()
                fileOutput.fd.sync()
            }
        }
        val checksums = JSONObject()
            .put("profiles.json", sha256(profilesFile))
        imageBytes.values.distinctBy { it.entryName }.forEach { image ->
            checksums.put(image.entryName, sha256(image.file))
        }
        val createdAt = Instant.now().toString()
        val manifestBytes = JSONObject()
            .put("format", FORMAT)
            .put("version", VERSION)
            .put("created_at", createdAt)
            .put("image_count", imageBytes.values.map { it.entryName }.distinct().size)
            .put("profile_fingerprints", JSONObject().apply {
                profileFingerprints.toSortedMap().forEach { (profileId, fingerprint) ->
                    put(profileId, fingerprint)
                }
            })
            .put("checksums_sha256", checksums)
            .toString().toByteArray(Charsets.UTF_8)
        require(manifestBytes.size.toLong() <= MAX_MANIFEST_BYTES) {
            "Le manifeste dépasse la limite de 1 Mio. Export annulé."
        }

        val totalArchiveBytes = profilesFile.length() +
            imageBytes.values.distinctBy { it.entryName }.sumOf { it.length } +
            manifestBytes.size.toLong()
        require(totalArchiveBytes <= MAX_ARCHIVE_BYTES) {
            "La sauvegarde dépasse la taille maximale autorisée de 160 Mio."
        }

        // Build and close the complete archive in private cache before touching the user-selected file.
        val stagedArchive = File.createTempFile("loj-profile-backup-", ".zip", app.cacheDir)
        var verifiedArchiveSha256: String? = null
        try {
            stagedArchive.outputStream().buffered().use { stream ->
                ZipOutputStream(stream).use { zip ->
                    putEntry(zip, "manifest.json", manifestBytes)
                    putEntry(zip, "profiles.json", profilesFile)
                    imageBytes.values.distinctBy { it.entryName }.forEach { image ->
                        putEntry(zip, image.entryName, image.file)
                    }
                }
            }
            require(stagedArchive.length() <= MAX_ARCHIVE_BYTES) {
                "L'archive ZIP finale dépasse la limite de 160 Mio."
            }

            val expectedArchive = digestStream(stagedArchive.inputStream())
            val isPrivateFile = destination.scheme == "file"
            if (isPrivateFile) {
                val target = File(requireNotNull(destination.path) { "Chemin de fichier privé absent." })
                val allowedRoots = listOf(app.cacheDir, app.noBackupFilesDir)
                    .map { it.canonicalPath + File.separator }
                require(allowedRoots.any(target.canonicalPath::startsWith)) {
                    "L'export fichier privé est limité au stockage interne de l'application."
                }
            }
            if (isPrivateFile) {
                val target = File(requireNotNull(destination.path))
                val published = publishBackupArchiveWithAtomicFile(stagedArchive, target)
                require(published == expectedArchive) {
                    "La sauvegarde publiée ne correspond pas à l'archive préparée."
                }
                verifiedArchiveSha256 = published.second
            } else {
                // SAF providers do not guarantee atomic replacement; keep their existing
                // write-and-readback verification path and do not claim rollback safety.
                val output = app.contentResolver.openOutputStream(destination, "wt")
                    ?: error("Impossible d'écrire le fichier de sauvegarde.")
                output.use { stream ->
                    stagedArchive.inputStream().buffered().use { input ->
                        input.copyTo(stream)
                        stream.flush()
                    }
                }
                val writtenStream = app.contentResolver.openInputStream(destination)
                    ?: error("Impossible de relire la sauvegarde après écriture.")
                val writtenArchive = digestStream(writtenStream)
                require(writtenArchive == expectedArchive) {
                    "La sauvegarde écrite ne correspond pas à l'archive préparée. Vérification annulée."
                }
                verifiedArchiveSha256 = writtenArchive.second
            }

        } finally {
            stagedArchive.delete()
        }
        return Report(
            profiles = profiles.size,
            images = imageBytes.values.map { it.entryName }.distinct().size,
            createdAt = createdAt,
            verifiedArchiveSha256 = requireNotNull(verifiedArchiveSha256) { "Archive non vérifiée." },
            profileFingerprints = profileFingerprints
        )
        } finally {
            stagedProfilesJson?.let { file -> if (file.exists()) file.delete() }
            imageBytes.values.map { it.file }.distinct().forEach { file ->
                if (file.exists()) file.delete()
            }
        }
    }

    /**
     * Fully validates the ZIP and restores image files before atomically replacing
     * the imported player-data preference snapshot: profiles, active profile, logs,
     * routines, Coach progress and supported legacy workspace data. Unrelated preferences
     * and local secrets on the destination device survive.
     */
    fun importFromUri(context: Context, source: Uri): Report =
        BackupStorageCoordinator.withExclusive {
            // Invalidate autosaves already queued before import, then invalidate again
            // before releasing the lock so writes queued while import was running
            // cannot overwrite the freshly restored profile snapshot.
            BackupStorageCoordinator.invalidatePendingAutosaves()
            try {
                importFromUriLocked(context, source)
            } finally {
                BackupStorageCoordinator.invalidatePendingAutosaves()
            }
        }

    private fun importFromUriLocked(context: Context, source: Uri): Report =
        importFromInputLocked(
            context.applicationContext,
            openSource = {
                val app = context.applicationContext
                if (source.scheme == "file") {
                    openPrivateCacheFile(app, source)
                } else {
                    app.contentResolver.openInputStream(source)
                        ?: error("Impossible de lire le fichier de sauvegarde.")
                }
            }
        )

    /** Verifies app-owned archives from either the temporary cache or durable no-backup directory. */
    private fun openPrivateArchiveFile(context: Context, source: Uri): InputStream {
        val path = requireNotNull(source.path) { "Chemin de fichier privé absent." }
        val file = File(path)
        val canonicalPath = file.canonicalPath
        val allowedRoots = listOf(context.cacheDir, context.noBackupFilesDir)
        require(allowedRoots.any { root ->
            canonicalPath.startsWith(root.canonicalPath + File.separator)
        }) {
            "La vérification d'une archive privée est limitée aux répertoires de l'application."
        }
        require(file.isFile) { "Fichier de sauvegarde privé absent." }
        return FileInputStream(file)
    }

    private fun openPrivateCacheFile(context: Context, source: Uri): InputStream {
        val path = requireNotNull(source.path) { "Chemin de fichier privé absent." }
        val file = File(path)
        require(file.canonicalPath.startsWith(context.cacheDir.canonicalPath + File.separator)) {
            "La lecture d'un fichier privé est limitée au cache de l'application."
        }
        require(file.isFile) { "Fichier de sauvegarde privé absent." }
        return FileInputStream(file)
    }

    @OptIn(ExperimentalSerializationApi::class)
    internal fun importFromInputLocked(
        context: Context,
        openSource: () -> InputStream,
        fileOps: BackupRestoreFileOps = DefaultBackupRestoreFileOps,
        preferenceCommitter: BackupRestorePreferenceCommitter = DefaultBackupRestorePreferenceCommitter
    ): Report {
        val app = context.applicationContext
        val entries = readArchive(app, openSource)
        try {
        val manifestBytes = entries["manifest.json"]
            ?: error("Manifeste absent : sauvegarde invalide.")
        val manifest = JSONObject(String(manifestBytes, Charsets.UTF_8))
        require(manifest.optString("format") == FORMAT) { "Format de sauvegarde non reconnu." }
        validateBackupManifestHeader(manifest) // image count is checked after ZIP entries are staged.

        val checksums = manifest.optJSONObject("checksums_sha256")
            ?: error("Contrôles d'intégrité absents.")
        validateBackupChecksumValues(checksums)
        require(checksums.has("profiles.json")) { "Données des profils absentes du manifeste." }
        require(entries.keys == checksums.keys().asSequence().toSet() + "manifest.json") {
            "L'archive contient des fichiers inattendus ou non vérifiés."
        }
        checksums.keys().forEach { name ->
            val actualHash = when (name) {
                "profiles.json" -> sha256(entries.profilesFile)
                else -> entries.metadata[name]?.let(::sha256)
                    ?: entries.images[name]?.sha256
                    ?: error("Fichier absent : $name")
            }
            require(actualHash.equals(checksums.getString(name), ignoreCase = true)) {
                "Fichier endommagé : $name"
            }
        }

        val imageEntries = entries.images.keys.toList()
        validateBackupManifestHeader(manifest, imageEntries.size)
        require(imageEntries.size <= MAX_IMAGES) { "Trop d'images dans la sauvegarde." }

        // Decode from the bounded staged file to avoid a full-size ByteArray and UTF-8 String.
        val payload = FileInputStream(entries.profilesFile).use { input ->
            json.decodeFromStream<BackupPayload>(input)
        }
        payload.legacyAccountPreferencesJson?.let(::validateLegacyPreferences)
        payload.legacyRoutinePreferencesJson?.let(::validateLegacyPreferences)
        payload.routineItemsJson?.let(::validateRoutineItems)
        validateProfileIdentity(payload.profiles)
        payload.progressionProfiles?.let { progressionProfiles ->
            val expectedIds = payload.profiles.map { it.id }.toSet()
            val actualIds = progressionProfiles.map { it.profileId }
            require(actualIds.size == actualIds.distinct().size && actualIds.toSet() == expectedIds) {
                "Les profils Coach de la sauvegarde sont absents, dupliqués ou associés à un autre profil."
            }
            progressionProfiles.forEach { progression ->
                require(
                    progression.updatedAtEpochMillis >= 0L &&
                        progression.objectives.all { it.createdAtEpochMillis >= 0L } &&
                        progression.levels.all { it.updatedAtEpochMillis >= 0L } &&
                        progression.resourceStocks.all { it.updatedAtEpochMillis >= 0L } &&
                        progression.calculatorObservations.all { it.updatedAtEpochMillis >= 0L } &&
                        ProgressionProfileCodec.decodeOrNull(
                            ProgressionProfileCodec.encode(progression), progression.profileId
                        ) != null
                ) {
                    "Un profil Coach de la sauvegarde est invalide."
                }
            }
        }
        require(payload.profiles.any { it.id == payload.activeProfileId }) {
            "Le profil actif indiqué est absent de la sauvegarde."
        }
        // Validate the archive's original references first, then apply current retention
        // before publishing any restored image. Old offline ZIPs must not resurrect
        // screenshots whose 48-hour image window has already elapsed.
        validateBackupImageReferences(payload.profiles, imageEntries.toSet())
        val retainedProfiles = withoutExpiredBackupAnalysisImages(payload.profiles, System.currentTimeMillis())
        val retainedImageEntries = retainedProfiles.flatMap { profile ->
            profile.analyses.mapNotNull { analysis ->
                analysis.imageUriString.takeIf(String::isNotBlank)
                    ?.removePrefix(ARCHIVE_URI_PREFIX)
            }
        }.toSet()

        val imageFolder = File(app.filesDir, IMAGE_DIR).apply {
            if (!exists() && !mkdirs()) error("Impossible de créer le dossier des captures restaurées.")
        }
        val createdFiles = mutableListOf<File>()
        var preserveCreatedFilesForRecovery = false
        try {
            val restoredImages = linkedMapOf<String, File>()
            retainedImageEntries.forEach { entryName ->
                val expectedName = entryName.removePrefix(IMAGE_PREFIX)
                require(expectedName.matches(Regex("[0-9a-f]{64}\\.bin"))) {
                    "Nom de capture non valide dans la sauvegarde."
                }
                val stagedImage = entries.images[entryName]
                    ?: error("Capture absente : $entryName")
                val digest = expectedName.removeSuffix(".bin")
                require(stagedImage.sha256 == digest && stagedImage.length <= MAX_ENTRY_BYTES) {
                    "Empreinte ou taille de capture incorrecte."
                }

                val destinationFile = File(imageFolder, "$digest.bin")
                if (!destinationFile.exists()) {
                    val temporary = File(imageFolder, "$digest.tmp")
                    createdFiles += temporary
                    // Flush and verify image bytes before publishing the final path.
                    publishRestoredBackupImage(
                        stagedImage.file, temporary, destinationFile, digest, fileOps
                    )
                    createdFiles.remove(temporary)
                    createdFiles += destinationFile
                } else {
                    require(destinationFile.isFile && destinationFile.length() <= MAX_ENTRY_BYTES) {
                        "Une capture locale existante dépasse la taille autorisée."
                    }
                    require(sha256(destinationFile) == digest) {
                        "Une capture locale existante est endommagée."
                    }
                }
                restoredImages[ARCHIVE_URI_PREFIX + entryName] = destinationFile
            }

            // Restore image URIs and the version-1 Gorilla-history fallback in one
            // profile pass. Avoid retaining a second full list of copied profiles.
            val restoredProfilesWithGorilla = retainedProfiles.map { profile ->
                val restored = profile.copy(
                    analyses = profile.analyses.map { analysis ->
                        val archivedUri = analysis.imageUriString
                        if (archivedUri.isBlank()) {
                            analysis
                        } else {
                            require(archivedUri.startsWith(ARCHIVE_URI_PREFIX + IMAGE_PREFIX)) {
                                "Référence de capture externe interdite dans la sauvegarde."
                            }
                            val file = restoredImages[archivedUri]
                                ?: error("Une capture référencée est absente. Import annulé.")
                            analysis.copy(imageUriString = Uri.fromFile(file).toString())
                        }
                    }
                )
                // Version-1 archives stored Gorilla history globally as well as in profiles.
                // Apply the global field only to the active profile when its own history is empty.
                if (restored.id == payload.activeProfileId && restored.gorillaRuns.isEmpty() &&
                    payload.gorillaDamageLog.isNotEmpty()
                ) restored.copy(gorillaRuns = payload.gorillaDamageLog) else restored
            }
            val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            // Capture the complete previous state once before attempting the atomic replacement.
            // This keeps rollback values from different SharedPreferences generations from mixing.
            val previousSnapshot = prefs.all.toMap()
            // Keep the original values with their exact SharedPreferences types.
            // A malformed pre-existing value is still destination data and must
            // survive a failed import rollback rather than being silently removed.
            val previousMigrationBlock = previousSnapshot["legacy_profile_migration_blocked_v1"]
            val previousCloudAllianceMigration = previousSnapshot["profile_cloud_alliance_migrated_v1"]
            val previousGorillaMigration = previousSnapshot["gorilla_history_profile_migrated_v1"]
            val previousProfileProgressMigration = previousSnapshot["profile_progress_migrated_v1"]
            val previousOwnershipRegistry = previousSnapshot[ProfileOwnershipStore.KEY]
            val editor = prefs.edit()
                .putBoolean("legacy_profile_migration_blocked_v1", true)
            clearProfileOwnershipForArchiveImport(editor)
                // A source archive without an alliance ID must not inherit the destination
                // tablet's legacy cloud_alliance_id during the next startup migration.
                // When the archive has an ID, leave migration enabled so restored_cloud_alliance_id
                // takes precedence over any destination value.
                .putBoolean("profile_cloud_alliance_migrated_v1", payload.cloudAllianceId == null)
                .putBoolean("gorilla_history_profile_migrated_v1", true)
                .putString(PROFILES_KEY, json.encodeToString(restoredProfilesWithGorilla))
                .putString(ACTIVE_PROFILE_KEY, payload.activeProfileId)
                .remove(GORILLA_KEY)
            payload.legacyAccountPreferencesJson?.let {
                editor.putString("legacy_account_preferences_v1", it)
            }
            payload.legacyRoutinePreferencesJson?.let {
                editor.putString("legacy_routine_preferences_v1", it)
            }
            if (payload.routineItemsJson != null) {
                editor.putString("routine_items_v1", payload.routineItemsJson)
            } else if (payload.legacyRoutinePreferencesJson != null) {
                // Older source-phone archive: force one-time conversion from its legacy timer snapshot.
                editor.remove("routine_items_v1")
            }
            if (payload.localProgressPreferencesJson != null) {
                applyLocalProgressPreferences(editor, payload.localProgressPreferencesJson, previousSnapshot.keys)
            } else {
                // Older ZIP versions have no local-progress snapshot. Never let their
                // destination device's stale SvS goals or Coach records leak into the
                // restored source profiles.
                clearLegacyProgressForArchiveWithoutSnapshot(editor, previousSnapshot.keys)
            }
            // Coach snapshots are typed and profile-scoped. Older ZIPs have no such
            // field: clear destination Coach keys rather than leaking another player's data.
            applyProgressionProfiles(editor, payload.progressionProfiles, previousSnapshot.keys)
            // Never let an identifier left by the destination tablet leak into an imported profile.
            editor.remove("restored_cloud_alliance_id")
            payload.cloudAllianceId?.let {
                require(it.matches(Regex("(?i)^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$"))) {
                    "Identifiant d’alliance invalide dans la sauvegarde."
                }
                editor.putString("restored_cloud_alliance_id", it)
            }

            if (!preferenceCommitter.commit(editor)) {
                val rollback = prefs.edit()
                restorePreferenceValue(rollback, PROFILES_KEY, previousSnapshot[PROFILES_KEY])
                restorePreferenceValue(rollback, ACTIVE_PROFILE_KEY, previousSnapshot[ACTIVE_PROFILE_KEY])
                restorePreferenceValue(rollback, GORILLA_KEY, previousSnapshot[GORILLA_KEY])
                restorePreferenceValue(rollback, "legacy_profile_migration_blocked_v1", previousMigrationBlock)
                restorePreferenceValue(rollback, "profile_cloud_alliance_migrated_v1", previousCloudAllianceMigration)
                restorePreferenceValue(rollback, "gorilla_history_profile_migrated_v1", previousGorillaMigration)
                restorePreferenceValue(rollback, "profile_progress_migrated_v1", previousProfileProgressMigration)
                restorePreferenceValue(rollback, ProfileOwnershipStore.KEY, previousOwnershipRegistry)
                if (payload.legacyAccountPreferencesJson != null) {
                    restorePreferenceValue(rollback, "legacy_account_preferences_v1", previousSnapshot["legacy_account_preferences_v1"])
                }
                if (payload.legacyRoutinePreferencesJson != null) {
                    restorePreferenceValue(rollback, "legacy_routine_preferences_v1", previousSnapshot["legacy_routine_preferences_v1"])
                }
                if (payload.routineItemsJson != null || payload.legacyRoutinePreferencesJson != null) {
                    restorePreferenceValue(rollback, "routine_items_v1", previousSnapshot["routine_items_v1"])
                }
                restoreLocalProgressPreferenceSnapshot(
                    rollback,
                    previousSnapshot,
                    prefs.all.keys
                )
                restorePreferenceValue(
                    rollback,
                    "restored_cloud_alliance_id",
                    previousSnapshot["restored_cloud_alliance_id"]
                )
                val rollbackSucceeded = preferenceCommitter.commit(rollback)
                if (!rollbackSucceeded) {
                    // The durable profile state is uncertain: keep newly restored images.
                    // Startup cleanup will retain any image referenced by the persisted profile set.
                    preserveCreatedFilesForRecovery = true
                    error(
                        "L'enregistrement et le retour arrière ont échoué. " +
                            "Les captures restaurées sont conservées par sécurité ; " +
                            "vérifie les profils avant toute nouvelle restauration."
                    )
                }
                error("Impossible d'enregistrer les profils restaurés. Le retour arrière a été confirmé.")
            }
            return Report(restoredProfilesWithGorilla.size, restoredImages.size, manifest.optString("created_at"))
        } catch (failure: Throwable) {
            if (!preserveCreatedFilesForRecovery) {
                createdFiles.forEach { file ->
                    runCatching { file.delete() }.onFailure(::rethrowFatalBackupFailure)
                }
            }
            throw failure
        }
        } finally {
            entries.cleanup()
        }
    }


    /** Validate routine snapshots before either exporting or replacing local data on import. */
    internal fun validateRoutineItems(raw: String) {
        val routines = org.json.JSONArray(raw)
        require(routines.length() <= SUPPORTED_ROUTINE_IDS.size) {
            "Trop de routines dans la sauvegarde."
        }
        val routineIds = mutableSetOf<String>()
        for (index in 0 until routines.length()) {
            val item = routines.getJSONObject(index)
            val id = item.optString("id")
            require(id in SUPPORTED_ROUTINE_IDS && routineIds.add(id)) {
                "Identifiant de routine inconnu ou dupliqué : import annulé."
            }
            val minutesValue = item.opt("minutes")
            val minutes = parseBackupNonNegativeLong(minutesValue)
            require(minutes != null && minutes in 1L..10080L) {
                "Durée de routine invalide."
            }
            require(item.opt("enabled") is Boolean) {
                "État d'activation d'une routine invalide."
            }
            fun optionalTimestamp(key: String): Long? {
                if (!item.has(key) || item.isNull(key)) return null
                val value = item.opt(key)
                val timestamp = parseBackupNonNegativeLong(value)
                require(timestamp != null) {
                    "Horodatage de routine invalide."
                }
                return timestamp
            }
            val endsAtMs = optionalTimestamp("endsAtMs")
            val pausedRemainingMs = optionalTimestamp("pausedRemainingMs")
            require(endsAtMs == null || pausedRemainingMs == null) {
                "Échéance et pause ne peuvent pas être actives simultanément."
            }
            // A paused timer can only retain part of its configured duration.
            // Bounding it here prevents a crafted archive from overflowing when
            // the UI resumes it with now + pausedRemainingMs.
            require(pausedRemainingMs == null || pausedRemainingMs <= minutes * 60_000L) {
                "Temps restant d'une routine supérieur à sa durée configurée."
            }
            if (item.has("durationInput")) {
                val durationInput = item.opt("durationInput") as? String
                    ?: error("Durée affichée d'une routine invalide.")
                require(durationInput.length <= 5 && durationInput.all(Char::isDigit)) {
                    "Saisie de durée d'une routine invalide."
                }
            }
        }
    }

    /**
     * Reject likely credentials regardless of separators or casing in the preference name.
     * This is intentionally conservative: backup archives must never carry authentication material.
     */
    /**
     * Restore a value from a SharedPreferences snapshot without coercing its type.
     * Rollback must preserve even malformed pre-existing markers byte-for-byte in
     * meaning; converting an unexpected String to absence would destroy evidence.
     */
    /**
     * Restore the exact local Coach/SvS preference snapshot after a failed archive import.
     * Clear keys introduced by the failed import as well as previous keys, then restore
     * the original SharedPreferences values without coercing malformed legacy types.
     */
    internal fun clearProfileOwnershipForArchiveImport(editor: android.content.SharedPreferences.Editor): android.content.SharedPreferences.Editor =
    editor.remove(ProfileOwnershipStore.KEY)

internal fun restoreLocalProgressPreferenceSnapshot(
        editor: android.content.SharedPreferences.Editor,
        previousSnapshot: Map<String, *>,
        currentKeys: Set<String>
    ) {
        val previousKeys = localProgressPreferenceKeys(previousSnapshot.keys)
        val keysToClear = localProgressPreferenceKeys(previousSnapshot.keys + currentKeys)
        keysToClear.forEach(editor::remove)
        previousKeys.forEach { key ->
            if (previousSnapshot.containsKey(key)) {
                restorePreferenceValue(editor, key, previousSnapshot[key])
            }
        }
    }

    internal fun restorePreferenceValue(
        editor: android.content.SharedPreferences.Editor,
        key: String,
        value: Any?
    ) {
        when (value) {
            null -> editor.remove(key)
            is String -> editor.putString(key, value)
            is Boolean -> editor.putBoolean(key, value)
            is Int -> editor.putInt(key, value)
            is Long -> editor.putLong(key, value)
            is Float -> editor.putFloat(key, value)
            is Set<*> -> {
                require(value.all { it is String }) { "Ensemble de préférences invalide pour $key." }
                editor.putStringSet(key, value.filterIsInstance<String>().toSet())
            }
            else -> error("Type SharedPreferences non restaurable pour $key.")
        }
    }

    private fun isSensitivePreferenceKey(key: String): Boolean {
        val normalized = key.lowercase().filter(Char::isLetterOrDigit)
        return listOf(
            "token", "password", "secret", "session", "auth",
            "apikey", "credential", "bearer", "cookie",
            "privatekey", "accesskey", "jwt"
        ).any { normalized.contains(it) }
    }

    /**
     * Preserve fields from the former app that have no direct equivalent in the
     * current model (alliance workspace, progression strings and offline routines).
     * Image-bearing analysis arrays are excluded because they are migrated into profiles.
     */
    private fun encodeLegacyPreferences(
        prefs: android.content.SharedPreferences,
        excludedKeys: Set<String>
    ): String = encodeLegacyPreferences(prefs.all.toMap(), excludedKeys)

    /** Encode an already captured preference snapshot without reading SharedPreferences again. */
    internal fun encodeLegacyPreferences(
        snapshot: Map<String, *>,
        excludedKeys: Set<String>
    ): String {
        val result = JSONObject()
        snapshot.toSortedMap().forEach { (key, value) ->
            if (key in excludedKeys || isSensitivePreferenceKey(key)) return@forEach
            val wrapper = when (value) {
                is String -> JSONObject().put("type", "string").put("value", value)
                is Int -> JSONObject().put("type", "int").put("value", value)
                is Long -> JSONObject().put("type", "long").put("value", value)
                is Boolean -> JSONObject().put("type", "boolean").put("value", value)
                is Float -> {
                    require(value.isFinite()) { "Valeur numérique historique non finie pour $key." }
                    JSONObject().put("type", "float").put("value", value.toDouble())
                }
                is Set<*> -> {
                    require(value.all { it is String }) {
                        "Ensemble de préférences historique mal typé pour $key ; export interrompu."
                    }
                    JSONObject().put("type", "string_set").put(
                        "value",
                        org.json.JSONArray().also { array ->
                            value.filterIsInstance<String>().sorted().forEach(array::put)
                        }
                    )
                }
                else -> error("Type de préférence historique non pris en charge pour $key ; export interrompu.")
            }
            result.put(key, wrapper)
        }
        return result.toString()
    }

    private fun validateLocalProgressPreferences(raw: String) {
        validateLegacyPreferences(raw)
        val snapshot = JSONObject(raw)
        snapshot.keys().forEach { key ->
            // The broad profile-key pattern also matches migration markers because
            // both share the "progression_profile_" prefix. Classify markers first:
            // otherwise the boolean marker is incorrectly decoded as Coach JSON.
            val migrationMatch = PROGRESSION_MIGRATION_KEY.matchEntire(key)
            val progressionMatch = PROGRESSION_PREFERENCE_KEY.matchEntire(key)
                ?.takeIf { migrationMatch == null }
            require(key in LOCAL_PROGRESS_PREFERENCE_KEYS || progressionMatch != null || migrationMatch != null) {
                "La sauvegarde contient une préférence de progression non autorisée."
            }
            val expectedType = if (key.startsWith("svs_prep_check_") || migrationMatch != null) "boolean" else "string"
            val wrapper = snapshot.getJSONObject(key)
            require(wrapper.optString("type") == expectedType) {
                "Type de préférence de progression invalide."
            }
            if (progressionMatch != null) {
                val profileId = progressionMatch.groupValues[1]
                require(ProgressionProfileCodec.decodeOrNull(wrapper.optString("value"), profileId) != null) {
                    "Données du Coach invalides dans la sauvegarde."
                }
            }
        }
    }

    internal fun clearLegacyProgressForArchiveWithoutSnapshot(
        editor: android.content.SharedPreferences.Editor,
        existingKeys: Set<String>
    ) {
        localProgressPreferenceKeys(existingKeys).forEach(editor::remove)
        editor.putBoolean("profile_progress_migrated_v1", true)
    }

    private fun applyProgressionProfiles(
        editor: android.content.SharedPreferences.Editor,
        profiles: List<ProgressionPlayerProfile>?,
        existingKeys: Set<String>
    ) {
        val existingCoachKeys = existingKeys.filter { key ->
            PROGRESSION_PREFERENCE_KEY.matches(key) || PROGRESSION_MIGRATION_KEY.matches(key)
        }
        existingCoachKeys.forEach(editor::remove)
        profiles.orEmpty().forEach { profile ->
            // Empty Coach snapshots still need a migration marker so an old per-profile
            // DataStore cannot resurrect stale destination data. Do not materialize an
            // empty JSON record: absence of Coach data is represented by the marker alone.
            val hasCoachData = profile.objectives.isNotEmpty() ||
                profile.levels.isNotEmpty() ||
                profile.resourceStocks.isNotEmpty() ||
                profile.calculatorObservations.isNotEmpty() ||
                profile.updatedAtEpochMillis > 0L ||
                profile.forticladBuildingId != "wardens_office" ||
                profile.forticladCurrentLevel != 0 ||
                profile.forticladTargetLevel != 1 ||
                profile.forticladCompletedStages != 0 ||
                profile.calculatorDataMode != CalculatorDataMode.MIXED
            if (hasCoachData) {
                editor.putString(
                    "progression_profile_${profile.profileId}",
                    ProgressionProfileCodec.encode(profile)
                )
            }
            editor.putBoolean("progression_profile_migrated_${profile.profileId}", true)
        }
    }

    private fun applyLocalProgressPreferences(
        editor: android.content.SharedPreferences.Editor,
        raw: String,
        existingKeys: Set<String>
    ) {
        validateLocalProgressPreferences(raw)
        localProgressPreferenceKeys(existingKeys).forEach(editor::remove)
        val snapshot = JSONObject(raw)
        snapshot.keys().forEach { key ->
            val wrapper = snapshot.getJSONObject(key)
            when (wrapper.getString("type")) {
                "string" -> editor.putString(key, wrapper.getString("value"))
                "boolean" -> editor.putBoolean(key, wrapper.getBoolean("value"))
            }
        }
    }

    internal fun validateLegacyPreferenceValue(type: String, value: Any?) {
    when (type) {
        "string" -> require(value is String) { "Valeur de préférence texte invalide." }
        "int" -> {
            require(value is Number) { "Valeur entière invalide." }
            val exact = try {
                java.math.BigDecimal(value.toString()).intValueExact()
            } catch (error: NumberFormatException) {
                throw IllegalArgumentException("Valeur entière invalide.", error)
            } catch (error: ArithmeticException) {
                throw IllegalArgumentException("Valeur entière hors plage ou fractionnaire.", error)
            }
            require(exact in Int.MIN_VALUE..Int.MAX_VALUE)
        }
        "long" -> {
            require(value is Number) { "Valeur longue invalide." }
            try {
                java.math.BigDecimal(value.toString()).longValueExact()
            } catch (error: NumberFormatException) {
                throw IllegalArgumentException("Valeur longue invalide.", error)
            } catch (error: ArithmeticException) {
                throw IllegalArgumentException("Valeur longue hors plage ou fractionnaire.", error)
            }
        }
        "float" -> {
            require(value is Number && value.toDouble().isFinite() && value.toFloat().isFinite()) {
                "Valeur décimale invalide ou hors plage."
            }
        }
        "boolean" -> require(value is Boolean) { "Valeur booléenne invalide." }
        "string_set" -> require(value is org.json.JSONArray &&
            (0 until value.length()).all { value.opt(it) is String }) {
            "Ensemble de textes invalide."
        }
        else -> error("Type de préférence historique non pris en charge.")
    }
}

private fun validateLegacyPreferences(raw: String) {
        val snapshot = JSONObject(raw)
        snapshot.keys().forEach { key ->
            require(
                key.isNotBlank() &&
                    !isSensitivePreferenceKey(key) &&
                    !key.startsWith("legacy_corrupt_") &&
                    key != "routine_items_corrupt_backup_v1"
            ) {
                "Une préférence sensible ou mise en quarantaine ne peut pas être exportée/importée."
            }
            val wrapper = snapshot.optJSONObject(key) ?: error("Préférence historique invalide.")
            validateLegacyPreferenceValue(wrapper.optString("type"), wrapper.opt("value"))
        }
    }


    /**
     * Returns null when a local file reference is malformed or cannot be canonicalized.
     * Non-file URIs are external/content references and are not owned by the restore folder.
     */
    internal fun collectRestoredImageReferencePaths(
        profiles: List<SavedPlayerProfile>
    ): Set<String>? {
        val referenced = linkedSetOf<String>()
        for (profile in profiles) {
            for (analysis in profile.analyses) {
                val uri = runCatching { Uri.parse(analysis.imageUriString) }
                    .onFailure(::rethrowFatalBackupFailure)
                    .getOrNull() ?: return null
                if (uri.scheme != "file") continue
                val path = uri.path?.takeIf { it.isNotBlank() } ?: return null
                val canonical = runCatching { File(path).canonicalPath }
                    .onFailure(::rethrowFatalBackupFailure)
                    .getOrNull() ?: return null
                referenced += canonical
            }
        }
        return referenced
    }

    /**
     * Removes only backup-restored images that are no longer referenced by any saved profile.
     * This is safe to run on startup after a process death during ZIP import: a profile
     * preference commit either exposes the new references or leaves the previous profile set.
     * If profile data cannot be decoded, cleanup is deliberately skipped.
     */
    fun cleanupOrphanedRestoredImages(context: Context): Int =
        BackupStorageCoordinator.withExclusive { cleanupOrphanedRestoredImagesLocked(context) }

    private fun cleanupOrphanedRestoredImagesLocked(context: Context): Int {
        val app = context.applicationContext
        var deleted = 0

        // Abrupt process death can leave staged export or import ZIPs in cache.
        // Match only the exact private prefixes used by this archive code.
        app.cacheDir.listFiles()?.forEach { file ->
            val isStagedArchive = file.isFile && file.name.endsWith(".zip") &&
                (file.name.startsWith("loj-profile-backup-") ||
                    file.name.startsWith("loj-import-check-"))
            val isStagedExportImage = file.isFile &&
                file.name.startsWith("loj-export-image-") && file.name.endsWith(".tmp")
            val isStagedExportProfiles = file.isFile &&
                file.name.startsWith("loj-export-profiles-") && file.name.endsWith(".tmp")
            val isStagedImportImage = file.isFile &&
                file.name.startsWith("loj-import-image-") && file.name.endsWith(".tmp")
            val isStagedImportProfiles = file.isFile &&
                file.name.startsWith("loj-import-profiles-") && file.name.endsWith(".tmp")
            if ((isStagedArchive || isStagedExportImage || isStagedExportProfiles ||
                    isStagedImportImage || isStagedImportProfiles) && file.delete()) {
                deleted += 1
            }
        }

        val folder = File(app.filesDir, IMAGE_DIR)
        if (!folder.exists() || !folder.isDirectory) return deleted

        val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        // Wrong preference types and invalid JSON must preserve all possibly referenced images.
        val rawProfiles = runCatching {
            prefs.getString(PROFILES_KEY, "[]") ?: "[]"
        }.onFailure(::rethrowFatalBackupFailure).getOrNull() ?: return deleted
        val profiles = runCatching {
            json.decodeFromString<List<SavedPlayerProfile>>(rawProfiles)
        }.onFailure(::rethrowFatalBackupFailure).getOrNull() ?: return deleted

        val canonicalFolder = runCatching { folder.canonicalFile }.onFailure(::rethrowFatalBackupFailure).getOrNull() ?: return deleted
        // A malformed local file URI may still refer to a restored image. Fail closed:
        // if even one local reference cannot be canonicalized, preserve every backup image.
        val referencedPaths = collectRestoredImageReferencePaths(profiles) ?: return deleted

        folder.listFiles()?.forEach { file ->
            val canonical = runCatching { file.canonicalFile }.onFailure(::rethrowFatalBackupFailure).getOrNull() ?: return@forEach
            if (canonical.parentFile != canonicalFolder) return@forEach
            // Delete only temp files created by the SHA-256 staging protocol; never
            // sweep arbitrary files merely because they share the private directory.
            val isTemporary = file.isFile && file.name.matches(Regex("[0-9a-f]{64}\\.tmp"))
            val isUnreferencedBackupImage = file.isFile &&
                file.name.matches(Regex("[0-9a-f]{64}\\.bin")) &&
                canonical.path !in referencedPaths
            if ((isTemporary || isUnreferencedBackupImage) && file.delete()) deleted += 1
        }
        return deleted
    }

    private fun readImage(context: Context, uriText: String): ImageFile {
        val uri = Uri.parse(uriText)
        val staged = File.createTempFile("loj-export-image-", ".tmp", context.cacheDir)
        return try {
            val input = context.contentResolver.openInputStream(uri)
                ?: error("Une capture enregistrée est inaccessible. Export annulé pour éviter une sauvegarde incomplète.")
            val (length, hash) = copyImageStreamToFile(input, staged, MAX_ENTRY_BYTES)
            ImageFile("$IMAGE_PREFIX$hash.bin", staged, length)
        } catch (failure: Throwable) {
            staged.delete()
            throw failure
        }
    }

    private fun readArchive(
        context: Context,
        openSource: () -> InputStream
    ): StagedArchiveEntries {
        val metadata = linkedMapOf<String, ByteArray>()
        val stagedImages = linkedMapOf<String, StagedArchiveImage>()
        val temporaryFiles = mutableListOf<File>()
        var stagedProfilesFile: File? = null
        var total = 0L
        var completed = false
        val stagedInput = File.createTempFile("loj-import-check-", ".zip", context.cacheDir)
        try {
            openSource().use { raw ->
                stagedInput.outputStream().buffered().use { output ->
                    MaxBytesInputStream(raw, MAX_ARCHIVE_STREAM_BYTES).copyTo(output)
                }
            }
            val centralDirectoryNames = ZipFile(stagedInput).use { archive ->
                val names = archive.entries().asSequence().map { it.name }.toList()
                require(names.size in 2..MAX_ENTRIES && names.distinct().size == names.size) {
                    "Archive ZIP incomplète ou contenant un nombre d'entrées invalide."
                }
                names.toSet()
            }
            stagedInput.inputStream().buffered().use { staged ->
                ZipInputStream(staged).use { zip ->
                    while (true) {
                        val entry = zip.nextEntry ?: break
                        val name = entry.name
                        require(!entry.isDirectory && !name.startsWith("/") &&
                            !name.contains("..") && !name.contains('\\')) {
                            "Chemin ZIP non autorisé."
                        }
                        val isImage = name.startsWith(IMAGE_PREFIX) &&
                            name.removePrefix(IMAGE_PREFIX).matches(Regex("[0-9a-f]{64}\\.bin"))
                        require(name == "manifest.json" || name == "profiles.json" || isImage) {
                            "Fichier inattendu dans la sauvegarde."
                        }
                        require(!metadata.containsKey(name) && !stagedImages.containsKey(name) &&
                            !(name == "profiles.json" && stagedProfilesFile != null)) {
                            "Entrée ZIP en double."
                        }
                        val stagedCount = metadata.size + stagedImages.size +
                            if (stagedProfilesFile == null) 0 else 1
                        require(stagedCount < MAX_ENTRIES) { "Trop de fichiers dans la sauvegarde." }

                        val entryLimit = when (name) {
                            "manifest.json" -> MAX_MANIFEST_BYTES
                            "profiles.json" -> MAX_PROFILE_DATA_BYTES
                            else -> MAX_ENTRY_BYTES
                        }
                        val imageFile = if (isImage) {
                            File.createTempFile("loj-import-image-", ".tmp", context.cacheDir)
                                .also { temporaryFiles.add(it) }
                        } else null
                        val profilesFile = if (name == "profiles.json") {
                            File.createTempFile("loj-import-profiles-", ".tmp", context.cacheDir)
                                .also {
                                    temporaryFiles.add(it)
                                    stagedProfilesFile = it
                                }
                        } else null
                        val digest = if (isImage) MessageDigest.getInstance("SHA-256") else null
                        val fileOutput = (imageFile ?: profilesFile)?.let(::FileOutputStream)
                        val output: java.io.OutputStream = when {
                            profilesFile != null -> BackupArchiveBoundedOutputStream(
                                requireNotNull(fileOutput), entryLimit
                            )
                            fileOutput != null -> fileOutput
                            else -> ByteArrayOutputStream()
                        }
                        var entrySize = 0L
                        try {
                            val buffer = ByteArray(8192)
                            while (true) {
                                val count = zip.read(buffer)
                                if (count < 0) break
                                entrySize += count
                                total += count
                                require(entrySize <= entryLimit) {
                                    "Fichier trop volumineux dans la sauvegarde."
                                }
                                require(total <= MAX_ARCHIVE_BYTES) {
                                    "La sauvegarde dépasse la limite de 160 Mio."
                                }
                                digest?.update(buffer, 0, count)
                                output.write(buffer, 0, count)
                            }
                            output.flush()
                            fileOutput?.fd?.sync()
                        } finally {
                            output.close()
                        }

                        when {
                            imageFile != null -> {
                                val hash = requireNotNull(digest).digest()
                                    .joinToString("") { byte -> "%02x".format(byte) }
                                stagedImages[name] = StagedArchiveImage(imageFile, entrySize, hash)
                            }
                            profilesFile != null -> require(profilesFile.length() == entrySize) {
                                "Taille du fichier profils temporaire incohérente."
                            }
                            else -> metadata[name] = (output as ByteArrayOutputStream).toByteArray()
                        }
                        zip.closeEntry()
                    }
                }
            }
            require(stagedProfilesFile?.isFile == true) { "Profils absents de la sauvegarde." }
            require(metadata.keys + stagedImages.keys + "profiles.json" == centralDirectoryNames) {
                "Les entrées locales et le répertoire central ZIP ne correspondent pas."
            }
            completed = true
            return StagedArchiveEntries(metadata, requireNotNull(stagedProfilesFile), stagedImages)
        } finally {
            stagedInput.delete()
            if (!completed) temporaryFiles.forEach { file -> if (file.exists()) file.delete() }
        }
    }

    private fun digestStream(input: InputStream): Pair<Long, String> {
        val digest = MessageDigest.getInstance("SHA-256")
        var total = 0L
        input.use { stream ->
            val buffer = ByteArray(8192)
            while (true) {
                val count = stream.read(buffer)
                if (count < 0) break
                total += count
                require(total <= MAX_ARCHIVE_BYTES) {
                    "La sauvegarde relue dépasse la limite de 160 Mio."
                }
                digest.update(buffer, 0, count)
            }
        }
        val hash = digest.digest().joinToString("") { byte -> "%02x".format(byte) }
        return total to hash
    }

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256")
            .digest(bytes)
            .joinToString("") { byte -> "%02x".format(byte) }

    /** Hash an already persisted image without allocating a second full-size byte array. */
    private fun sha256(file: File): String =
        digestStream(FileInputStream(file)).second

    private fun putEntry(zip: ZipOutputStream, name: String, bytes: ByteArray) {
        zip.putNextEntry(ZipEntry(name))
        zip.write(bytes)
        zip.closeEntry()
    }

    private fun putEntry(zip: ZipOutputStream, name: String, file: File) {
        zip.putNextEntry(ZipEntry(name))
        FileInputStream(file).use { input -> input.copyTo(zip, 8192) }
        zip.closeEntry()
    }
}

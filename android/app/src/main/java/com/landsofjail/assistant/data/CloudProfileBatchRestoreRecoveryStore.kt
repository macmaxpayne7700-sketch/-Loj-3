package com.landsofjail.assistant.data

import android.content.Context
import android.util.AtomicFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest

/**
 * Durable decision record for one multi-profile cloud restore.
 *
 * This store is deliberately separate from the single-profile image journal:
 * batch imports add profiles that may not have existed locally, and therefore
 * need per-target rollback data rather than a whole-list snapshot.
 *
 * The restore callback persists this journal before committing imported profiles.
 * The recovery coordinator then resolves the durable decision after that commit.
 */
internal class CloudProfileBatchRestoreRecoveryStore(
    context: Context,
    private val clock: () -> Long = System::currentTimeMillis
) {
    enum class State { PREPARED, COMMITTED, RESOLUTION_APPLIED }

    data class Entry(
        val profileId: String,
        val previousProfileJson: String?,
        val previousProgressionJson: String?,
        val previousOwnershipMarker: String?,
        val previousProgressionMigrationFlag: Boolean?,
        val previousScopedSyncStatusRaw: String?,
        val previousLegacySyncStatusRaw: String?,
        val cloudProfileJson: String,
        val cloudProgressionJson: String?,
        val cloudOwnerUserId: String,
        val cloudRevision: String
    )

    data class Snapshot(
        val operationId: String,
        val accountId: String,
        val savedAtMs: Long,
        val state: State,
        val entries: List<Entry>
    )

    private val directory = File(context.noBackupFilesDir, DIRECTORY_NAME).apply {
        if (!exists()) check(mkdirs() || isDirectory) {
            "Impossible de créer le dossier de récupération cloud groupée."
        }
    }

    private fun validateIdentity(operationId: String, accountId: String) {
        require(operationId.matches(OPERATION_ID)) { "Identifiant d'opération batch invalide." }
        require(isValidSupabaseUserId(accountId)) { "Identifiant de compte batch invalide." }
    }

    private fun atomic(operationId: String, accountId: String): AtomicFile {
        validateIdentity(operationId, accountId)
        return AtomicFile(File(directory, "$accountId-$operationId.batch.json"))
    }

    private fun digest(raw: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(raw.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    private fun validateProfileJson(raw: String?, profileId: String) {
        if (raw == null) return
        require(raw.toByteArray(Charsets.UTF_8).size <= MAX_COMPONENT_BYTES)
        require(JSONObject(raw).getString("id") == profileId) {
            "La copie locale capturée ne correspond pas au profil batch."
        }
    }

    private fun validateCloudProfileJson(raw: String, profileId: String) {
        require(raw.toByteArray(Charsets.UTF_8).size <= MAX_COMPONENT_BYTES)
        val profile = JSONObject(raw)
        require(profile.getString("id") == profileId) {
            "La copie cloud ne correspond pas au profil batch."
        }
        val rawAnalyses = profile.opt("analyses")
        if (rawAnalyses == null || rawAnalyses == JSONObject.NULL) return
        val analyses = rawAnalyses as? JSONArray
            ?: error("La liste d'analyses cloud du batch est invalide.")
        for (index in 0 until analyses.length()) {
            val analysis = analyses.getJSONObject(index)
            val image = analysis.opt("imageUriString")
            require(image == null || image == JSONObject.NULL || image == "") {
                "Une URI d'image non fiable est présente dans la copie cloud batch."
            }
        }
    }

    private fun validateEntry(entry: Entry, accountId: String) {
        require(entry.profileId.matches(PROFILE_ID))
        validateProfileJson(entry.previousProfileJson, entry.profileId)
        validateCloudProfileJson(entry.cloudProfileJson, entry.profileId)
        require(entry.previousProgressionJson == null ||
            entry.previousProgressionJson.toByteArray(Charsets.UTF_8).size <= MAX_COMPONENT_BYTES)
        require(entry.cloudProgressionJson == null ||
            entry.cloudProgressionJson.toByteArray(Charsets.UTF_8).size <= MAX_COMPONENT_BYTES)
        require(entry.previousOwnershipMarker == null ||
            entry.previousOwnershipMarker.length <= MAX_COMPONENT_BYTES)
        require(entry.previousScopedSyncStatusRaw == null ||
            entry.previousScopedSyncStatusRaw.toByteArray(Charsets.UTF_8).size <= MAX_COMPONENT_BYTES)
        require(entry.previousLegacySyncStatusRaw == null ||
            entry.previousLegacySyncStatusRaw.toByteArray(Charsets.UTF_8).size <= MAX_COMPONENT_BYTES)
        require(isValidSupabaseUserId(entry.cloudOwnerUserId) && entry.cloudOwnerUserId == accountId) {
            "La sauvegarde cloud batch appartient à un autre compte."
        }
        require(entry.cloudRevision.isNotBlank() && entry.cloudRevision.length <= MAX_REVISION_LENGTH)
    }

    private fun encodeEntry(entry: Entry): JSONObject = JSONObject()
        .put("profileId", entry.profileId)
        .put("previousProfileJson", entry.previousProfileJson)
        .put("previousProgressionJson", entry.previousProgressionJson)
        .put("previousOwnershipMarker", entry.previousOwnershipMarker)
        .put("previousProgressionMigrationFlag", entry.previousProgressionMigrationFlag)
        .put("previousScopedSyncStatusRaw", entry.previousScopedSyncStatusRaw)
        .put("previousLegacySyncStatusRaw", entry.previousLegacySyncStatusRaw)
        .put("cloudProfileJson", entry.cloudProfileJson)
        .put("cloudProgressionJson", entry.cloudProgressionJson)
        .put("cloudOwnerUserId", entry.cloudOwnerUserId)
        .put("cloudRevision", entry.cloudRevision)

    private fun encode(snapshot: Snapshot): String {
        val entries = JSONArray()
        snapshot.entries.forEach { entries.put(encodeEntry(it)) }
        val body = JSONObject()
            .put("version", FORMAT_VERSION)
            .put("operationId", snapshot.operationId)
            .put("accountId", snapshot.accountId)
            .put("savedAtMs", snapshot.savedAtMs)
            .put("state", snapshot.state.name)
            .put("entries", entries)
            .toString()
        return JSONObject().put("body", body).put("sha256", digest(body)).toString()
    }

    private fun decode(raw: String, expectedOperationId: String, expectedAccountId: String): Snapshot {
        require(raw.toByteArray(Charsets.UTF_8).size <= MAX_FILE_BYTES)
        val envelope = JSONObject(raw)
        val body = envelope.getString("body")
        require(envelope.getString("sha256") == digest(body)) {
            "L'empreinte du journal batch est invalide."
        }
        val json = JSONObject(body)
        require(json.getInt("version") == FORMAT_VERSION) {
            "Version du journal batch non prise en charge."
        }
        val operationId = json.getString("operationId")
        val accountId = json.getString("accountId")
        validateIdentity(operationId, accountId)
        require(operationId == expectedOperationId && accountId == expectedAccountId) {
            "Le journal batch appartient à une autre opération ou à un autre compte."
        }
        val savedAtMs = json.getLong("savedAtMs")
        require(savedAtMs >= 0L)
        val rawEntries = json.getJSONArray("entries")
        require(rawEntries.length() in 1..MAX_PROFILES)
        val entries = (0 until rawEntries.length()).map { index ->
            val item = rawEntries.getJSONObject(index)
            fun nullableString(key: String): String? {
                val value = item.opt(key)
                require(value == null || value == JSONObject.NULL || value is String)
                return (value as? String)
            }
            val migrationValue = item.opt("previousProgressionMigrationFlag")
            require(migrationValue == null || migrationValue == JSONObject.NULL || migrationValue is Boolean)
            Entry(
                profileId = item.getString("profileId"),
                previousProfileJson = nullableString("previousProfileJson"),
                previousProgressionJson = nullableString("previousProgressionJson"),
                previousOwnershipMarker = nullableString("previousOwnershipMarker"),
                previousProgressionMigrationFlag = migrationValue as? Boolean,
                previousScopedSyncStatusRaw = nullableString("previousScopedSyncStatusRaw"),
                previousLegacySyncStatusRaw = nullableString("previousLegacySyncStatusRaw"),
                cloudProfileJson = item.getString("cloudProfileJson"),
                cloudProgressionJson = nullableString("cloudProgressionJson"),
                cloudOwnerUserId = item.getString("cloudOwnerUserId"),
                cloudRevision = item.getString("cloudRevision")
            ).also { validateEntry(it, accountId) }
        }
        require(entries.map { it.profileId }.distinct().size == entries.size) {
            "Le journal batch contient des profils dupliqués."
        }
        return Snapshot(operationId, accountId, savedAtMs, State.valueOf(json.getString("state")), entries)
    }

    /** Persist the complete batch before the caller's single profile-preferences commit. */
    @Synchronized
    fun prepare(operationId: String, accountId: String, entries: List<Entry>): Snapshot? {
        validateIdentity(operationId, accountId)
        require(entries.size in 1..MAX_PROFILES)
        require(entries.map { it.profileId }.distinct().size == entries.size) {
            "Un profil ne peut apparaître qu'une fois dans un journal batch."
        }
        entries.forEach { validateEntry(it, accountId) }
        val snapshot = Snapshot(operationId, accountId, clock().coerceAtLeast(0L), State.PREPARED, entries.toList())
        val raw = encode(snapshot)
        require(raw.toByteArray(Charsets.UTF_8).size <= MAX_FILE_BYTES) {
            "Le journal de récupération batch dépasse la taille maximale."
        }
        val file = atomic(operationId, accountId)
        if (file.baseFile.exists() || File(file.baseFile.path + ".bak").exists()) return null
        if (!write(file, raw)) return null
        return read(operationId, accountId)?.takeIf { it == snapshot }
    }

    /** Marker must be committed atomically with the restored profiles, Coach and ownership. */
    fun operationMarkerValue(snapshot: Snapshot): String {
        validateIdentity(snapshot.operationId, snapshot.accountId)
        require(snapshot.entries.isNotEmpty())
        return JSONObject()
            .put("version", FORMAT_VERSION)
            .put("operationId", snapshot.operationId)
            .put("accountId", snapshot.accountId)
            .put("profileIds", JSONArray(snapshot.entries.map { it.profileId }.sorted()))
            .toString()
    }

    @Synchronized
    fun reconcileCommitted(operationId: String, accountId: String, durableMarker: String?): Snapshot? {
        val snapshot = read(operationId, accountId) ?: return null
        if (snapshot.state != State.PREPARED || durableMarker == null ||
            durableMarker != operationMarkerValue(snapshot)
        ) return null
        return markCommitted(operationId, accountId)
    }

    @Synchronized
    fun markCommitted(operationId: String, accountId: String): Snapshot? {
        val current = read(operationId, accountId) ?: return null
        if (current.state != State.PREPARED) return null
        val committed = current.copy(state = State.COMMITTED)
        val file = atomic(operationId, accountId)
        if (!write(file, encode(committed))) return null
        return read(operationId, accountId)?.takeIf { it == committed }
    }

    @Synchronized
    fun markResolutionApplied(operationId: String, accountId: String): Snapshot? {
        val current = read(operationId, accountId) ?: return null
        if (current.state != State.COMMITTED && current.state != State.RESOLUTION_APPLIED) return null
        val applied = current.copy(state = State.RESOLUTION_APPLIED)
        val file = atomic(operationId, accountId)
        if (!write(file, encode(applied))) return null
        return read(operationId, accountId)?.takeIf { it == applied }
    }

    /**
     * Abandons a PREPARED journal only when the caller, while holding the same
     * exclusive profile-storage lock used by the restore commit, has confirmed
     * that the operation marker is absent. A non-null marker must be reconciled
     * instead; committed journals can never use this path.
     */
    @Synchronized
    fun discardPreparedIfMarkerAbsent(
        operationId: String,
        accountId: String,
        durableMarker: String?
    ): Boolean {
        if (durableMarker != null) return false
        val current = read(operationId, accountId) ?: return false
        if (current.state != State.PREPARED) return false
        val file = atomic(operationId, accountId)
        return runCatching {
            file.delete()
            !file.baseFile.exists() && !File(file.baseFile.path + ".bak").exists()
        }.getOrDefault(false)
    }

    /** Delete only after the coordinator has verified every rollback/status write. */
    @Synchronized
    fun resolve(operationId: String, accountId: String): Boolean {
        val current = read(operationId, accountId) ?: return false
        if (current.state != State.RESOLUTION_APPLIED) return false
        val file = atomic(operationId, accountId)
        return runCatching {
            file.delete()
            !file.baseFile.exists() && !File(file.baseFile.path + ".bak").exists()
        }.getOrDefault(false)
    }

    @Synchronized
    fun read(operationId: String, accountId: String): Snapshot? {
        val file = atomic(operationId, accountId)
        return try {
            val raw = file.openRead().bufferedReader(Charsets.UTF_8).use { it.readText() }
            decode(raw, operationId, accountId)
        } catch (_: java.io.FileNotFoundException) {
            null
        } catch (error: Exception) {
            rethrowFatalOwnershipFailure(error)
            null
        }
    }

    /** Any unknown, corrupt, PREPARED or COMMITTED entry blocks startup. */
    @Synchronized
    fun hasAnyUnresolved(): Boolean = runCatching {
        readAll()
        val entries = directory.listFiles() ?: return@runCatching true
        entries.isNotEmpty()
    }.getOrElse { error ->
        rethrowFatalOwnershipFailure(error)
        true
    }

    @Synchronized
    fun readAll(): List<Snapshot> {
        val files = directory.listFiles() ?: error("Impossible de lire les journaux batch.")
        val names = files.map { file ->
            require(file.isFile) { "Fichier inconnu dans le dossier de récupération batch." }
            when {
                FILE_NAME.matches(file.name) -> file.name
                file.name.endsWith(".batch.json.bak") -> file.name.removeSuffix(".bak")
                    .also { require(FILE_NAME.matches(it)) { "Sauvegarde AtomicFile batch invalide." } }
                else -> error("Fichier inconnu dans le dossier de récupération batch.")
            }
        }.distinct().sorted()
        val snapshots = names.map { name ->
            val match = FILE_NAME.matchEntire(name)!!
            val accountId = match.groupValues[1]
            val operationId = match.groupValues[2]
            read(operationId, accountId)
                ?: error("Journal batch illisible ou corrompu : $name")
        }
        // RESOLUTION_APPLIED proves that the coordinator verified all rollback
        // writes. Finish interrupted cleanup before deciding whether startup is blocked.
        snapshots.filter { it.state == State.RESOLUTION_APPLIED }.forEach { snapshot ->
            check(resolve(snapshot.operationId, snapshot.accountId)) {
                "Impossible de terminer le nettoyage du journal batch résolu."
            }
        }
        return snapshots.filter { it.state != State.RESOLUTION_APPLIED }
    }

    private fun write(file: AtomicFile, raw: String): Boolean {
        var stream: java.io.FileOutputStream? = null
        return try {
            stream = file.startWrite()
            stream.write(raw.toByteArray(Charsets.UTF_8))
            stream.fd.sync()
            file.finishWrite(stream)
            true
        } catch (error: Exception) {
            rethrowFatalOwnershipFailure(error)
            stream?.let(file::failWrite)
            false
        }
    }

    private companion object {
        const val DIRECTORY_NAME = "cloud_profile_batch_restore_recovery_v1"
        const val FORMAT_VERSION = 1
        const val MAX_COMPONENT_BYTES = 800_000
        const val MAX_FILE_BYTES = 7_000_000
        const val MAX_PROFILES = 100
        const val MAX_REVISION_LENGTH = 80
        val PROFILE_ID = Regex("^[A-Za-z0-9_-]{8,80}$")
        val OPERATION_ID = Regex("^[A-Za-z0-9_-]{8,80}$")
        val FILE_NAME = Regex("([0-9a-fA-F-]{36})-([A-Za-z0-9_-]{8,80})\\.batch\\.json")
    }
}

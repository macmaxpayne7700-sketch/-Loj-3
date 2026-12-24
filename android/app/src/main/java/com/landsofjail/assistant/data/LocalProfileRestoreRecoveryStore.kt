package com.landsofjail.assistant.data

import android.content.Context
import android.content.SharedPreferences
import android.util.AtomicFile
import org.json.JSONObject
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.security.MessageDigest

/**
 * Durable rollback point for a single local profile before a cloud restore.
 *
 * This store is intentionally independent from CloudProfilePendingSnapshotStore:
 * it is a recovery journal, not an upload queue. A record is retained until an
 * explicit recovery/finalization decision is made by the caller.
 */
internal class LocalProfileRestoreRecoveryStore(
    context: Context,
    private val clock: () -> Long = System::currentTimeMillis
) {
    enum class State { PREPARED, COMMITTED, RESOLUTION_APPLIED }

    enum class PreferenceType { ABSENT, STRING, BOOLEAN }

    data class PreferenceValue(
        val type: PreferenceType,
        val stringValue: String? = null,
        val booleanValue: Boolean? = null
    ) {
        init {
            when (type) {
                PreferenceType.ABSENT -> require(stringValue == null && booleanValue == null)
                PreferenceType.STRING -> require(stringValue != null && booleanValue == null)
                PreferenceType.BOOLEAN -> require(stringValue == null && booleanValue != null)
            }
        }
        companion object {
            fun absent() = PreferenceValue(PreferenceType.ABSENT)
            fun string(value: String) = PreferenceValue(PreferenceType.STRING, stringValue = value)
            fun boolean(value: Boolean) = PreferenceValue(PreferenceType.BOOLEAN, booleanValue = value)
        }
    }

    data class Snapshot(
        val operationId: String,
        val profileId: String,
        val accountId: String,
        val savedAtMs: Long,
        val state: State,
        val profileJson: String?,
        val progressionJson: String?,
        val ownershipRegistryJson: String?,
        val additionalPreferences: Map<String, PreferenceValue>,
        val preferenceStateCaptured: Boolean,
        val imageManifestSha256: String?,
        val imageCount: Int,
        val imageTotalBytes: Long,
        val imageManifestCaptured: Boolean,
        val cloudProfileJson: String?,
        val cloudProgressionJson: String?,
        val cloudOwnerUserId: String?,
        val cloudUpdatedAt: String?,
        val cloudSnapshotCaptured: Boolean
    )

    private val imageStore = LocalProfileRestoreImageStore(context)
    private val directory = File(context.noBackupFilesDir, DIRECTORY_NAME).apply {
        if (!exists()) check(mkdirs() || isDirectory) { "Impossible de créer le dossier de récupération locale." }
    }

    private fun validateIdentity(profileId: String, accountId: String) {
        require(profileId.matches(PROFILE_ID)) { "Identifiant de profil invalide." }
        require(isValidSupabaseUserId(accountId)) { "Identifiant de compte invalide." }
    }

    private fun atomic(profileId: String, accountId: String): AtomicFile {
        validateIdentity(profileId, accountId)
        return AtomicFile(File(directory, "$accountId-$profileId.restore.json"))
    }

    private fun digest(raw: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(raw.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    private fun encode(snapshot: Snapshot): String {
        val body = JSONObject()
            .put("version", FORMAT_VERSION)
            .put("operationId", snapshot.operationId)
            .put("profileId", snapshot.profileId)
            .put("accountId", snapshot.accountId)
            .put("savedAtMs", snapshot.savedAtMs)
            .put("state", snapshot.state.name)
            .put("profileJson", snapshot.profileJson)
            .put("progressionJson", snapshot.progressionJson)
            .put("ownershipRegistryJson", snapshot.ownershipRegistryJson)
            .put("preferenceStateCaptured", snapshot.preferenceStateCaptured)
            .put("additionalPreferences", encodePreferences(snapshot.additionalPreferences, snapshot.profileId, snapshot.accountId))
            .put("imageManifestSha256", snapshot.imageManifestSha256)
            .put("imageCount", snapshot.imageCount)
            .put("imageTotalBytes", snapshot.imageTotalBytes)
            .put("imageManifestCaptured", snapshot.imageManifestCaptured)
            .put("cloudProfileJson", snapshot.cloudProfileJson)
            .put("cloudProgressionJson", snapshot.cloudProgressionJson)
            .put("cloudOwnerUserId", snapshot.cloudOwnerUserId)
            .put("cloudUpdatedAt", snapshot.cloudUpdatedAt)
            .put("cloudSnapshotCaptured", snapshot.cloudSnapshotCaptured)
        val canonicalBody = body.toString()
        return JSONObject()
            .put("body", canonicalBody)
            .put("sha256", digest(canonicalBody))
            .toString()
    }

    /**
     * Captures the exact profile preferences and both scoped/legacy cloud-sync
     * status keys that the cloud restore callback can mutate.
     * The caller must invoke this while holding the session lock and then the
     * BackupStorageCoordinator exclusive lock.
     */
    @Synchronized
    fun captureAdditionalPreferences(
        preferences: SharedPreferences,
        syncStatusPreferences: SharedPreferences,
        profileId: String,
        accountId: String
    ): Map<String, PreferenceValue> {
        validateIdentity(profileId, accountId)
        fun stringValue(key: String): PreferenceValue =
            if (!preferences.contains(key)) PreferenceValue.absent()
            else PreferenceValue.string(
                preferences.getString(key, null)
                    ?: error("Préférence STRING illisible : $key")
            )
        fun booleanValue(key: String): PreferenceValue =
            if (!preferences.contains(key)) PreferenceValue.absent()
            else PreferenceValue.boolean(preferences.getBoolean(key, false))

        return mapOf(
            "active_profile_id" to stringValue("active_profile_id"),
            "gorilla_history_profile_migrated_v1" to booleanValue("gorilla_history_profile_migrated_v1"),
            "gorilla_damage_log_v1" to stringValue("gorilla_damage_log_v1"),
            "progression_profile_migrated_$profileId" to booleanValue("progression_profile_migrated_$profileId"),
            "restore_operation_$profileId" to stringValue("restore_operation_$profileId"),
            cloudSyncScopedKey(profileId, accountId) to syncStringValue(syncStatusPreferences, scopedCloudSyncKey(profileId, accountId)),
            cloudSyncLegacyKey(profileId) to syncStringValue(syncStatusPreferences, legacyCloudSyncKey(profileId))
        )
    }

    private fun syncStringValue(preferences: SharedPreferences, key: String): PreferenceValue =
        if (!preferences.contains(key)) PreferenceValue.absent()
        else PreferenceValue.string(
            preferences.getString(key, null)
                ?: error("Préférence STRING illisible : $key")
        )

    private fun scopedCloudSyncKey(profileId: String, accountId: String) =
        "profile:$profileId:account:$accountId"

    private fun legacyCloudSyncKey(profileId: String) = "profile:$profileId"

    private fun cloudSyncScopedKey(profileId: String, accountId: String) =
        "${CloudProfileSyncStatusStore.PREFERENCES_NAME}:" + scopedCloudSyncKey(profileId, accountId)

    private fun cloudSyncLegacyKey(profileId: String) =
        "${CloudProfileSyncStatusStore.PREFERENCES_NAME}:" + legacyCloudSyncKey(profileId)

    private fun requiredProfilePreferenceKeys(profileId: String): Set<String> = setOf(
        "active_profile_id",
        "gorilla_history_profile_migrated_v1",
        "gorilla_damage_log_v1",
        "progression_profile_migrated_$profileId",
        "restore_operation_$profileId"
    )

    private fun requiredAdditionalPreferenceKeys(profileId: String, accountId: String): Set<String> =
        requiredProfilePreferenceKeys(profileId) + setOf(
            cloudSyncScopedKey(profileId, accountId),
            cloudSyncLegacyKey(profileId)
        )

    private fun encodePreferences(values: Map<String, PreferenceValue>, profileId: String, accountId: String): JSONObject {
        require(values.keys == requiredAdditionalPreferenceKeys(profileId, accountId))
        val json = JSONObject()
        values.toSortedMap().forEach { (key, value) ->
            val item = JSONObject().put("type", value.type.name)
            when (value.type) {
                PreferenceType.ABSENT -> Unit
                PreferenceType.STRING -> item.put("value", value.stringValue)
                PreferenceType.BOOLEAN -> item.put("value", value.booleanValue)
            }
            json.put(key, item)
        }
        return json
    }

    private fun decodePreferences(
        json: JSONObject,
        profileId: String,
        accountId: String,
        includeCloudSyncStatus: Boolean
    ): Map<String, PreferenceValue> {
        val keys = mutableSetOf<String>()
        val iterator = json.keys()
        while (iterator.hasNext()) keys += iterator.next()
        val required = if (includeCloudSyncStatus) {
            requiredAdditionalPreferenceKeys(profileId, accountId)
        } else {
            requiredProfilePreferenceKeys(profileId)
        }
        require(keys == required) { "Clés de préférences de récupération incomplètes." }
        return required.associateWith { key ->
            val item = json.getJSONObject(key)
            when (PreferenceType.valueOf(item.getString("type"))) {
                PreferenceType.ABSENT -> {
                    require(item.length() == 1)
                    PreferenceValue.absent()
                }
                PreferenceType.STRING -> {
                    require(item.length() == 2 && item.opt("value") is String)
                    PreferenceValue.string(item.getString("value"))
                }
                PreferenceType.BOOLEAN -> {
                    require(item.length() == 2 && item.opt("value") is Boolean)
                    PreferenceValue.boolean(item.getBoolean("value"))
                }
            }
        }
    }

    private fun validateCloudSnapshot(raw: String, profileId: String) {
        require(raw.toByteArray(Charsets.UTF_8).size <= MAX_COMPONENT_BYTES)
        val json = JSONObject(raw)
        require(json.getString("id") == profileId) { "La copie cloud ne correspond pas au profil du journal." }
        val rawAnalyses = json.opt("analyses")
        if (rawAnalyses == null || rawAnalyses == JSONObject.NULL) return
        val analyses = rawAnalyses as? org.json.JSONArray
            ?: error("La liste d'analyses de la copie cloud est invalide.")
        for (index in 0 until analyses.length()) {
            val analysis = analyses.getJSONObject(index)
            val imageUri = analysis.opt("imageUriString")
            require(imageUri == null || imageUri == JSONObject.NULL || imageUri == "") {
                "La copie cloud ne doit pas conserver d'URI d'image distante non fiable."
            }
        }
    }

    private fun decode(raw: String, profileId: String, accountId: String): Snapshot {
        require(raw.toByteArray(Charsets.UTF_8).size <= MAX_FILE_BYTES) { "Snapshot de récupération trop volumineux." }
        val envelope = JSONObject(raw)
        val body = envelope.getString("body")
        require(envelope.getString("sha256") == digest(body)) { "Empreinte du snapshot de récupération invalide." }
        val json = JSONObject(body)
        val version = json.getInt("version")
        require(version == LEGACY_FORMAT_VERSION || version == PREVIOUS_PREVIOUS_FORMAT_VERSION ||
            version == PREVIOUS_FORMAT_VERSION || version == FORMAT_VERSION
        ) {
            "Version du snapshot de récupération non prise en charge."
        }
        val savedProfileId = json.getString("profileId")
        val savedAccountId = json.getString("accountId")
        require(savedProfileId == profileId && savedAccountId == accountId) {
            "Le snapshot de récupération appartient à un autre compte ou profil."
        }
        val profile = json.opt("profileJson") as? String
        val progression = json.opt("progressionJson") as? String
        val ownership = json.opt("ownershipRegistryJson") as? String
        require(json.isNull("profileJson") || profile != null)
        require(json.isNull("progressionJson") || progression != null)
        require(json.isNull("ownershipRegistryJson") || ownership != null)
        require(listOfNotNull(profile, progression, ownership).all { it.toByteArray(Charsets.UTF_8).size <= MAX_COMPONENT_BYTES })
        val state = State.valueOf(json.getString("state"))
        val operationId = json.getString("operationId")
        require(operationId.matches(OPERATION_ID))
        val savedAt = json.getLong("savedAtMs")
        require(savedAt >= 0L)
        val additional = if (version >= PREVIOUS_PREVIOUS_FORMAT_VERSION) {
            decodePreferences(
                json.getJSONObject("additionalPreferences"),
                profileId,
                accountId,
                includeCloudSyncStatus = version >= PREVIOUS_FORMAT_VERSION
            )
        } else emptyMap()
        val preferenceStateCaptured = if (version >= PREVIOUS_PREVIOUS_FORMAT_VERSION) json.getBoolean("preferenceStateCaptured") else false
        require(version < FORMAT_VERSION || preferenceStateCaptured)
        val imageManifestSha256 = if (version >= PREVIOUS_FORMAT_VERSION) json.getString("imageManifestSha256") else null
        val imageCount = if (version >= PREVIOUS_FORMAT_VERSION) json.getInt("imageCount") else 0
        val imageTotalBytes = if (version >= PREVIOUS_FORMAT_VERSION) json.getLong("imageTotalBytes") else 0L
        val imageManifestCaptured = if (version >= PREVIOUS_FORMAT_VERSION) json.getBoolean("imageManifestCaptured") else false
        if (version >= PREVIOUS_FORMAT_VERSION) {
            require(requireNotNull(imageManifestSha256).matches(SHA256))
            require(imageCount in 0..MAX_IMAGE_REFERENCES)
            require(imageTotalBytes in 0L..MAX_IMAGE_TOTAL_BYTES)
            require(imageManifestCaptured)
        }
        val cloudProfileJson = if (version == FORMAT_VERSION) json.getString("cloudProfileJson") else null
        val cloudProgressionValue = if (version == FORMAT_VERSION) json.opt("cloudProgressionJson") else null
        val cloudProgressionJson = when {
            version != FORMAT_VERSION || cloudProgressionValue == null || cloudProgressionValue == JSONObject.NULL -> null
            cloudProgressionValue is String -> cloudProgressionValue
            else -> error("La progression cloud du journal est invalide.")
        }
        val cloudOwnerUserId = if (version == FORMAT_VERSION) json.getString("cloudOwnerUserId") else null
        val cloudUpdatedAt = if (version == FORMAT_VERSION) json.getString("cloudUpdatedAt") else null
        val cloudSnapshotCaptured = if (version == FORMAT_VERSION) json.getBoolean("cloudSnapshotCaptured") else false
        if (version == FORMAT_VERSION) {
            require(cloudSnapshotCaptured)
            requireNotNull(cloudProfileJson).also { validateCloudSnapshot(it, profileId) }
            require(isValidSupabaseUserId(requireNotNull(cloudOwnerUserId)))
            require(cloudOwnerUserId == accountId)
            require(cloudUpdatedAt != null && cloudUpdatedAt.isNotBlank() &&
                cloudUpdatedAt.length <= MAX_CLOUD_REVISION_LENGTH)
            require(cloudProgressionJson == null ||
                cloudProgressionJson.toByteArray(Charsets.UTF_8).size <= MAX_COMPONENT_BYTES)
        }
        require(additional.values.mapNotNull { it.stringValue }
            .all { it.toByteArray(Charsets.UTF_8).size <= MAX_COMPONENT_BYTES })
        return Snapshot(
            operationId, profileId, accountId, savedAt, state, profile, progression, ownership,
            additional, preferenceStateCaptured, imageManifestSha256, imageCount, imageTotalBytes,
            imageManifestCaptured, cloudProfileJson, cloudProgressionJson, cloudOwnerUserId,
            cloudUpdatedAt, cloudSnapshotCaptured
        )
    }

    /**
     * Writes and verifies a PREPARED rollback point. profileJson is the exact prior
     * player_profiles_v1 value; progressionJson is the target profile's prior Coach
     * value; ownershipRegistryJson is the exact prior registry preference. Cloud
     * fields are the sanitized incoming cloud copy and its owner/revision.
     * Existing unresolved data is never overwritten.
     */
    @Synchronized
    fun prepare(
        profileId: String,
        accountId: String,
        operationId: String,
        profileJson: String?,
        progressionJson: String?,
        ownershipRegistryJson: String?,
        additionalPreferences: Map<String, PreferenceValue>,
        imageManifest: LocalProfileRestoreImageStore.Manifest,
        cloudProfileJson: String,
        cloudProgressionJson: String?,
        cloudOwnerUserId: String,
        cloudUpdatedAt: String
    ): Snapshot? {
        validateIdentity(profileId, accountId)
        require(operationId.matches(OPERATION_ID)) { "Identifiant d'opération invalide." }
        require(additionalPreferences.keys == requiredAdditionalPreferenceKeys(profileId, accountId)) {
            "Toutes les anciennes préférences doivent être capturées."
        }
        encodePreferences(additionalPreferences, profileId, accountId)
        require(imageManifest.profileId == profileId && imageManifest.accountId == accountId &&
            imageManifest.operationId == operationId) { "Manifeste d'images rattaché à un autre profil ou opération." }
        require(imageManifest.manifestSha256.matches(SHA256))
        require(imageManifest.images.size <= MAX_IMAGE_REFERENCES)
        require(imageManifest.totalBytes in 0L..MAX_IMAGE_TOTAL_BYTES)
        validateCloudSnapshot(cloudProfileJson, profileId)
        require(isValidSupabaseUserId(cloudOwnerUserId) && cloudOwnerUserId == accountId)
        require(cloudUpdatedAt.isNotBlank() && cloudUpdatedAt.length <= MAX_CLOUD_REVISION_LENGTH)
        require(cloudProgressionJson == null ||
            cloudProgressionJson.toByteArray(Charsets.UTF_8).size <= MAX_COMPONENT_BYTES)
        require(imageStore.read(profileId, accountId, operationId) == imageManifest) {
            "Le manifeste durable ou ses images ne sont pas vérifiables."
        }
        require((listOfNotNull(profileJson, progressionJson, ownershipRegistryJson, cloudProfileJson, cloudProgressionJson) +
            additionalPreferences.values.mapNotNull { it.stringValue })
            .all { it.toByteArray(Charsets.UTF_8).size <= MAX_COMPONENT_BYTES }) {
            "Données de récupération trop volumineuses."
        }
        val file = atomic(profileId, accountId)
        if (file.baseFile.exists() || File(file.baseFile.path + ".bak").exists()) return null
        val snapshot = Snapshot(
            operationId, profileId, accountId, clock().coerceAtLeast(0L),
            State.PREPARED, profileJson, progressionJson, ownershipRegistryJson,
            additionalPreferences.toMap(), true,
            imageManifest.manifestSha256, imageManifest.images.size, imageManifest.totalBytes, true,
            cloudProfileJson, cloudProgressionJson, cloudOwnerUserId, cloudUpdatedAt, true
        )
        if (!write(file, snapshot)) return null
        return read(profileId, accountId)?.takeIf { it == snapshot }
    }

    /** Changes PREPARED to COMMITTED only for the exact operation that owns the journal. */
    @Synchronized
    fun markCommitted(profileId: String, accountId: String, operationId: String): Snapshot? {
        val current = read(profileId, accountId) ?: return null
        if (current.operationId != operationId || current.state != State.PREPARED ||
            !current.preferenceStateCaptured || !current.imageManifestCaptured || !current.cloudSnapshotCaptured
        ) return null
        val manifest = imageStore.read(profileId, accountId, operationId) ?: return null
        if (manifest.manifestSha256 != current.imageManifestSha256 ||
            manifest.images.size != current.imageCount || manifest.totalBytes != current.imageTotalBytes
        ) return null
        val committed = current.copy(state = State.COMMITTED)
        val file = atomic(profileId, accountId)
        if (!write(file, committed)) return null
        return read(profileId, accountId)?.takeIf { it == committed }
    }

    /**
     * Adds only the captured local-profile preference keys to a caller's existing
     * transaction editor. Cloud sync keys are deliberately excluded because they
     * belong to a different SharedPreferences file.
     */
    @Synchronized
    fun writeCapturedProfilePreferencesTo(
        editor: SharedPreferences.Editor,
        snapshot: Snapshot
    ): SharedPreferences.Editor {
        validateIdentity(snapshot.profileId, snapshot.accountId)
        require(snapshot.preferenceStateCaptured)
        val allowed = requiredProfilePreferenceKeys(snapshot.profileId)
        require(snapshot.additionalPreferences.keys.containsAll(allowed)) {
            "Les préférences locales capturées sont incomplètes."
        }
        require(snapshot.additionalPreferences.keys ==
            requiredAdditionalPreferenceKeys(snapshot.profileId, snapshot.accountId)) {
            "Clés de récupération inconnues ou non autorisées."
        }
        // The active profile is a live UI selection, not data owned by the
        // profile being rolled back. Preserve the user's current selection.
        (allowed - "active_profile_id").sorted().forEach { key ->
            val value = snapshot.additionalPreferences.getValue(key)
            when (value.type) {
                PreferenceType.ABSENT -> editor.remove(key)
                PreferenceType.STRING -> editor.putString(key, requireNotNull(value.stringValue))
                PreferenceType.BOOLEAN -> editor.putBoolean(key, requireNotNull(value.booleanValue))
            }
        }
        return editor
    }

    /** Verifies the exact local preference state after the caller commits its editor. */
    @Synchronized
    fun verifyCapturedProfilePreferences(
        preferences: SharedPreferences,
        snapshot: Snapshot
    ): Boolean {
        if (!snapshot.preferenceStateCaptured) return false
        val allowed = requiredProfilePreferenceKeys(snapshot.profileId)
        if (snapshot.additionalPreferences.keys !=
            requiredAdditionalPreferenceKeys(snapshot.profileId, snapshot.accountId)) return false
        return runCatching {
            (allowed - "active_profile_id").all { key ->
                val expected = snapshot.additionalPreferences.getValue(key)
                when (expected.type) {
                    PreferenceType.ABSENT -> !preferences.contains(key)
                    PreferenceType.STRING -> preferences.contains(key) &&
                        preferences.getString(key, null) == expected.stringValue
                    PreferenceType.BOOLEAN -> preferences.contains(key) &&
                        preferences.getBoolean(key, false) == expected.booleanValue
                }
            }
        }.getOrElse { error ->
            rethrowFatalOwnershipFailure(error)
            false
        }
    }

    /** Stable preference key for the operation marker committed with the cloud profile. */
    @Synchronized
    fun operationMarkerPreferenceKey(profileId: String): String {
        require(profileId.matches(PROFILE_ID)) { "Identifiant de profil invalide." }
        return "restore_operation_$profileId"
    }

    /**
     * Canonical marker value to write in the SAME SharedPreferences.Editor.commit()
     * as the cloud profile, Coach progression, and ownership registry.
     */
    @Synchronized
    fun operationMarkerValue(profileId: String, accountId: String, operationId: String): String {
        validateIdentity(profileId, accountId)
        require(operationId.matches(OPERATION_ID)) { "Identifiant d'opération invalide." }
        return JSONObject()
            .put("version", FORMAT_VERSION)
            .put("profileId", profileId)
            .put("accountId", accountId)
            .put("operationId", operationId)
            .toString()
    }

    /**
     * Reconciles a PREPARED journal only when the durable marker read from the
     * profile SharedPreferences exactly matches this journal's account, profile,
     * and operation. A missing, malformed, or stale marker leaves it PREPARED.
     */
    @Synchronized
    fun reconcileCommitted(
        profileId: String,
        accountId: String,
        operationId: String,
        durableMarkerValue: String?
    ): Snapshot? {
        validateIdentity(profileId, accountId)
        if (durableMarkerValue == null) return null
        val expected = runCatching {
            operationMarkerValue(profileId, accountId, operationId)
        }.getOrNull() ?: return null
        if (durableMarkerValue != expected) return null
        return markCommitted(profileId, accountId, operationId)
    }

    /**
     * Fail-closed startup gate. Every directory entry is unresolved, including
     * AtomicFile backups, malformed names, and corrupt journals. Unknown files
     * must never be silently ignored because that could permit autosave to
     * overwrite the only recoverable copy.
     */
    @Synchronized
    fun hasAnyUnresolved(): Boolean {
        return runCatching {
            // Validate every journal before allowing startup. A durable
            // RESOLUTION_APPLIED record is the only state that may be auto-cleaned.
            readAll()
            val entries = if (directory.exists()) directory.listFiles() ?: return@runCatching true
                else emptyArray()
            entries.isNotEmpty() || imageStore.hasAnyUnresolved()
        }.getOrElse { error ->
            rethrowFatalOwnershipFailure(error)
            true
        }
    }

    /**
     * Enumerates all readable recovery snapshots for an explicit recovery UI.
     * Unknown entries or corrupt journals fail the whole enumeration: callers
     * must not present a partial list as if it were complete.
     */
    @Synchronized
    fun readAll(): List<Snapshot> {
        if (!directory.exists()) {
            check(imageStore.matchesJournals(emptySet())) {
                "Dossiers d'images orphelins dans le stockage de récupération."
            }
            return emptyList()
        }
        check(directory.isDirectory) { "Le dossier de récupération locale est invalide." }
        val entries = directory.listFiles()
            ?: error("Impossible de lire le dossier de récupération locale.")
        val baseNames = entries.mapNotNull { entry ->
            val name = entry.name
            when {
                name.endsWith(".restore.json") -> name
                name.endsWith(".restore.json.bak") -> name.removeSuffix(".bak")
                else -> error("Fichier inconnu dans le dossier de récupération locale : $name")
            }
        }.distinct().sorted()
        val snapshots = baseNames.map { name ->
            val match = JOURNAL_FILE.matchEntire(name)
                ?: error("Nom de journal de récupération invalide : $name")
            val accountId = match.groupValues[1]
            val profileId = match.groupValues[2]
            read(profileId, accountId)
                ?: error("Journal de récupération illisible ou corrompu : $name")
        }
        // RESOLUTION_APPLIED is a durable proof that profile and sync-status writes
        // were already verified. Any remaining archive directory is only interrupted
        // cleanup, so finish deleting it before checking the journal/archive bijection.
        snapshots.filter { it.state == State.RESOLUTION_APPLIED }.forEach { snapshot ->
            check(resolve(snapshot.profileId, snapshot.accountId, snapshot.operationId)) {
                "Impossible de terminer la suppression d'un journal déjà résolu."
            }
        }
        val expectedImageOperations = snapshots
            .filter { it.imageManifestCaptured && it.state != State.RESOLUTION_APPLIED }
            .map { Triple(it.accountId, it.profileId, it.operationId) }
            .toSet()
        check(imageStore.matchesJournals(expectedImageOperations)) {
            "Dossiers d'images orphelins ou manquants dans le stockage de récupération."
        }
        return snapshots.filter { it.state != State.RESOLUTION_APPLIED }
    }

    /** Corrupt or mismatched files are retained for diagnosis; never auto-delete them. */
    @Synchronized
    fun read(profileId: String, accountId: String): Snapshot? {
        val file = atomic(profileId, accountId)
        return try {
            val bytes = file.openRead().use { input ->
                val output = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(8 * 1024)
                var total = 0
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    if (count > MAX_FILE_BYTES - total) return null
                    output.write(buffer, 0, count)
                    total += count
                }
                output.toByteArray()
            }
            val snapshot = decode(String(bytes, Charsets.UTF_8), profileId, accountId)
            if (snapshot.imageManifestCaptured && snapshot.state != State.RESOLUTION_APPLIED) {
                val manifest = imageStore.read(profileId, accountId, snapshot.operationId) ?: return null
                if (manifest.manifestSha256 != snapshot.imageManifestSha256 ||
                    manifest.images.size != snapshot.imageCount ||
                    manifest.totalBytes != snapshot.imageTotalBytes
                ) return null
            }
            snapshot
        } catch (_: FileNotFoundException) {
            null
        } catch (error: Exception) {
            rethrowFatalOwnershipFailure(error)
            null
        }
    }

    /**
     * Records a verified PREPARED operation as locally retained. This is only
     * valid after the coordinator has proved that no cloud commit marker exists
     * and every captured local value is unchanged. The durable terminal state
     * makes image/journal cleanup resumable after process death.
     */
    @Synchronized
    fun markPreparedLocalCopyRetained(
        profileId: String,
        accountId: String,
        operationId: String
    ): Snapshot? {
        val current = read(profileId, accountId) ?: return null
        if (current.operationId != operationId || current.state != State.PREPARED ||
            !current.preferenceStateCaptured || !current.imageManifestCaptured ||
            !current.cloudSnapshotCaptured
        ) return null
        val manifest = imageStore.read(profileId, accountId, operationId) ?: return null
        if (manifest.manifestSha256 != current.imageManifestSha256 ||
            manifest.images.size != current.imageCount ||
            manifest.totalBytes != current.imageTotalBytes
        ) return null
        val retained = current.copy(state = State.RESOLUTION_APPLIED)
        val file = atomic(profileId, accountId)
        if (!write(file, retained)) return null
        return read(profileId, accountId)?.takeIf { it == retained }
    }

    /**
     * Records that the caller has fully applied and verified its explicit recovery
     * choice (local rollback or cloud finalization), including the separate cloud
     * sync-status preferences file. This durable phase makes image cleanup resumable:
     * after this marker, a missing image archive is expected rather than orphaned.
     */
    @Synchronized
    fun markResolutionApplied(
        profileId: String,
        accountId: String,
        operationId: String
    ): Snapshot? {
        val current = read(profileId, accountId) ?: return null
        if (current.operationId != operationId) return null
        if (current.state == State.RESOLUTION_APPLIED) return current
        if (current.state != State.COMMITTED) return null
        val applied = current.copy(state = State.RESOLUTION_APPLIED)
        val file = atomic(profileId, accountId)
        if (!write(file, applied)) return null
        return read(profileId, accountId)?.takeIf { it == applied }
    }

    /**
     * Completes cleanup only after markResolutionApplied. If the process dies after
     * image deletion but before journal deletion, the RESOLUTION_APPLIED journal is
     * still readable and this method safely resumes the remaining cleanup.
     */
    @Synchronized
    fun resolve(profileId: String, accountId: String, operationId: String): Boolean {
        val current = read(profileId, accountId) ?: return false
        if (current.operationId != operationId ||
            (current.state != State.COMMITTED && current.state != State.RESOLUTION_APPLIED)
        ) return false
        val applied = markResolutionApplied(profileId, accountId, operationId) ?: return false
        if (applied.state != State.RESOLUTION_APPLIED) return false
        if (!imageStore.deleteAfterJournalResolved(profileId, accountId, operationId)) return false
        val file = atomic(profileId, accountId)
        val journalDeleted = runCatching {
            file.delete()
            !file.baseFile.exists() && !File(file.baseFile.path + ".bak").exists()
        }.getOrDefault(false)
        return journalDeleted
    }

    private fun write(file: AtomicFile, snapshot: Snapshot): Boolean {
        var stream: java.io.FileOutputStream? = null
        return try {
            val bytes = encode(snapshot).toByteArray(Charsets.UTF_8)
            require(bytes.size <= MAX_FILE_BYTES) { "Snapshot de récupération trop volumineux." }
            stream = file.startWrite()
            stream.write(bytes)
            stream.fd.sync()
            file.finishWrite(stream)
            true
        } catch (error: Exception) {
            rethrowFatalOwnershipFailure(error)
            stream?.let(file::failWrite)
            false
        }
    }

    companion object {
        private const val DIRECTORY_NAME = "local_profile_restore_recovery_v1"
        private const val LEGACY_FORMAT_VERSION = 1
        private const val PREVIOUS_PREVIOUS_FORMAT_VERSION = 2
        private const val PREVIOUS_FORMAT_VERSION = 3
        private const val FORMAT_VERSION = 4
        private const val MAX_COMPONENT_BYTES = 800_000
        private const val MAX_FILE_BYTES = 7_000_000
        private const val MAX_CLOUD_REVISION_LENGTH = 80
        private const val MAX_IMAGE_REFERENCES = 1000
        private const val MAX_IMAGE_TOTAL_BYTES = 256L * 1024L * 1024L
        private val SHA256 = Regex("[0-9a-f]{64}")
        private val PROFILE_ID = Regex("[A-Za-z0-9_-]{8,80}")
        private val OPERATION_ID = Regex("[A-Za-z0-9_-]{8,80}")
        private val JOURNAL_FILE = Regex("([0-9a-fA-F-]{36})-([A-Za-z0-9_-]{8,80})\\.restore\\.json")
    }
}

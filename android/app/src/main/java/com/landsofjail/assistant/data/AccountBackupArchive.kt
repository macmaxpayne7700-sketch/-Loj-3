package com.landsofjail.assistant.data

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest
import java.time.Instant
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Versioned, offline archive for moving a player's local data between Android devices.
 *
 * The archive deliberately excludes authentication preferences and credentials.
 * Call exportToUri/importFromUri from an IO dispatcher.
 */
object AccountBackupArchive {
    // Shared lock: background worker, UI consumer, export and import coordinate access
    // to pending_background_analyses so a queue update cannot be lost mid-snapshot.
    internal val pendingAnalysesLock = Any()

    private const val FORMAT = "landsofjail-account-backup"
    private const val VERSION = 1
    private const val ACCOUNT_PREFS = "lands_of_jail_account_v1"
    private const val ROUTINE_PREFS = "offline_routine"
    private const val RECOVERY_PREFS = "account_backup_recovery_v1"
    private const val RECOVERY_KEY = "interrupted_import"
    private const val IMAGE_DIR = "images/"
    private const val MAX_ARCHIVE_BYTES = 160L * 1024L * 1024L
    private const val MAX_ENTRY_BYTES = 32L * 1024L * 1024L
    private const val MAX_IMAGES = 1000
    private val imageKeys = setOf("analyses", "pending_background_analyses")
    private val excludedKeyFragments = listOf("token", "password", "secret", "session", "auth")

    data class Report(
        val restoredKeys: Int,
        val restoredImages: Int,
        val missingImages: Int,
        val createdAt: String
    )

    private data class ImagePayload(val entryName: String, val bytes: ByteArray)
    private class ImageTooLargeException : IllegalArgumentException("Image trop volumineuse pour la sauvegarde (limite : 32 Mio).")

    /**
     * JSON snapshot for the private Supabase game_account_profiles.state column.
     * Image bytes remain device-local; image references are blanked in this cloud copy.
     */
    fun exportCloudSnapshot(context: Context): String {
        val app = context.applicationContext
        val images = linkedMapOf<String, ImagePayload>()
        val accountPrefs = app.getSharedPreferences(ACCOUNT_PREFS, Context.MODE_PRIVATE)
        val routinePrefs = app.getSharedPreferences(ROUTINE_PREFS, Context.MODE_PRIVATE)
        val (accountSnapshot, routineSnapshot) = synchronized(pendingAnalysesLock) {
            snapshotPreferenceValues(accountPrefs) to snapshotPreferenceValues(routinePrefs)
        }
        val account = encodePreferences(
            accountPrefs, app, images, {}, includeImages = false, snapshot = accountSnapshot
        )
        val routines = encodePreferences(
            routinePrefs, app, images, {}, includeImages = false, snapshot = routineSnapshot
        )
        require(account.length() > 0) { "Aucune donnée de profil à synchroniser." }
        return JSONObject()
            .put("format", FORMAT)
            .put("version", VERSION)
            .put("created_at", Instant.now().toString())
            .put("account_preferences", account)
            .put("routine_preferences", routines)
            .toString()
    }

    /**
     * Restores a validated cloud snapshot. The caller must obtain explicit user consent
     * before invoking this method because it replaces local account and routine data.
     */
    fun importCloudSnapshot(context: Context, rawState: String): Report {
        val app = context.applicationContext
        return synchronized(pendingAnalysesLock) {
        val state = JSONObject(rawState)
        if (state.optString("format").isBlank()) {
            return importLegacyCloudSnapshot(app, state, rawState)
        }
        require(state.optString("format") == FORMAT) { "Format cloud non reconnu." }
        require(state.optInt("version", -1) == VERSION) { "Version cloud non compatible." }
        val account = state.optJSONObject("account_preferences")
            ?: error("Profil cloud absent.")
        val routines = state.optJSONObject("routine_preferences")
            ?: error("Routines cloud absentes.")
        require(account.length() > 0) { "Le profil cloud est vide." }

        val accountPrefs = app.getSharedPreferences(ACCOUNT_PREFS, Context.MODE_PRIVATE)
        val routinePrefs = app.getSharedPreferences(ROUTINE_PREFS, Context.MODE_PRIVATE)
        preserveLocalImageUris(account, accountPrefs)
        preserveLocalImageUris(routines, routinePrefs)
        replacePreferencesAtomically(app, accountPrefs, account, routinePrefs, routines)
        Report(
            restoredKeys = account.length() + routines.length(),
            restoredImages = 0,
            missingImages = 0,
            createdAt = state.optString("created_at")
        )
        }
    }

    /**
     * Compatibility path for the older unversioned cloud row. It imports recognized
     * arrays only when local values are empty, preserves all other local preferences,
     * and stores the original JSON for a future full migration.
     */
    private fun importLegacyCloudSnapshot(
        context: Context,
        legacy: JSONObject,
        rawState: String
    ): Report {
        val prefs = context.getSharedPreferences(ACCOUNT_PREFS, Context.MODE_PRIVATE)
        val editor = prefs.edit()
        var imported = 0

        listOf("analyses", "heroes", "resources").forEach { key ->
            val array = legacy.optJSONArray(key) ?: return@forEach
            val existing = prefs.getString(key, null)
            if ((existing.isNullOrBlank() || existing == "[]") && array.length() > 0) {
                editor.putString(key, array.toString())
                imported++
            }
        }

        if (legacy.has("currentPower") && legacy.opt("currentPower") != JSONObject.NULL) {
            val existing = prefs.getString("current_power", null)
            if (existing.isNullOrBlank() || existing == "null") {
                editor.putString("current_power", legacy.opt("currentPower").toString())
                imported++
            }
        }
        editor.putString("legacy_cloud_state", rawState)
        editor.commit().also { success ->
            if (!success) error("Impossible d'enregistrer l'ancienne sauvegarde cloud.")
        }
        return Report(
            restoredKeys = imported,
            restoredImages = 0,
            missingImages = 0,
            createdAt = ""
        )
    }

    /**
     * Writes a ZIP archive to a document URI selected by the user (SAF CreateDocument).
     * Existing application data is only read and is never modified.
     */
    fun exportToUri(context: Context, destination: Uri): Report {
        val app = context.applicationContext
        val account = app.getSharedPreferences(ACCOUNT_PREFS, Context.MODE_PRIVATE)
        val routines = app.getSharedPreferences(ROUTINE_PREFS, Context.MODE_PRIVATE)
        val images = linkedMapOf<String, ImagePayload>()
        var missingImages = 0
        val (accountSnapshot, routineSnapshot) = synchronized(pendingAnalysesLock) {
            snapshotPreferenceValues(account) to snapshotPreferenceValues(routines)
        }

        val accountJson = encodePreferences(
            account, app, images, { missingImages++ }, snapshot = accountSnapshot
        )
        val routineJson = encodePreferences(
            routines, app, images, { missingImages++ }, snapshot = routineSnapshot
        )
        require(accountJson.length() > 0) { "Aucune donnée de profil à sauvegarder." }

        val payloads = linkedMapOf<String, ByteArray>()
        payloads["account-preferences.json"] = accountJson.toString().toByteArray(Charsets.UTF_8)
        payloads["routine-preferences.json"] = routineJson.toString().toByteArray(Charsets.UTF_8)
        images.values.forEach { payloads[it.entryName] = it.bytes }
        require(images.size <= MAX_IMAGES) { "Trop d'images dans la sauvegarde." }
        val checksums = JSONObject()
        payloads.forEach { (name, bytes) -> checksums.put(name, sha256(bytes)) }
        val createdAt = Instant.now().toString()
        val manifest = JSONObject()
            .put("format", FORMAT)
            .put("version", VERSION)
            .put("created_at", createdAt)
            .put("checksums_sha256", checksums)
            .put("image_count", images.size)
        val manifestBytes = manifest.toString().toByteArray(Charsets.UTF_8)
        val uncompressedArchiveBytes = payloads.values.sumOf { it.size.toLong() } + manifestBytes.size
        require(uncompressedArchiveBytes <= MAX_ARCHIVE_BYTES) {
            "La sauvegarde dépasse la taille maximale autorisée, manifeste compris."
        }

        val output = app.contentResolver.openOutputStream(destination, "wt")
            ?: error("Impossible d'écrire le fichier de sauvegarde.")
        output.use { stream ->
            ZipOutputStream(stream).use { zip ->
                putEntry(zip, "manifest.json", manifestBytes)
                payloads.forEach { (name, bytes) -> putEntry(zip, name, bytes) }
            }
        }
        return Report(
            restoredKeys = accountJson.length() + routineJson.length(),
            restoredImages = images.size,
            missingImages = missingImages,
            createdAt = createdAt
        )
    }

    /**
     * Validates the complete archive before changing preferences. A snapshot of both
     * preference files is kept in memory and restored if either commit fails.
     */
    fun importFromUri(context: Context, source: Uri): Report {
        val app = context.applicationContext
        return synchronized(pendingAnalysesLock) {
        val entries = readArchive(app, source)
        val manifestBytes = entries["manifest.json"]
            ?: error("Manifeste absent : cette archive n'est pas valide.")
        val manifest = JSONObject(String(manifestBytes, Charsets.UTF_8))
        require(manifest.optString("format") == FORMAT) { "Format de sauvegarde non reconnu." }
        require(manifest.optInt("version", -1) == VERSION) { "Version de sauvegarde non compatible." }

        val checksums = manifest.optJSONObject("checksums_sha256")
            ?: error("Contrôles d'intégrité absents.")
        require(checksums.length() >= 2) { "Sauvegarde incomplète." }
        val checksumNames = checksums.keys().asSequence().toSet()
        require(entries.keys == checksumNames + "manifest.json") {
            "L'archive contient des fichiers inattendus ou non vérifiés."
        }
        checksums.keys().forEach { name ->
            val bytes = entries[name] ?: error("Fichier manquant dans la sauvegarde : $name")
            require(sha256(bytes).equals(checksums.getString(name), ignoreCase = true)) {
                "Fichier endommagé : $name"
            }
        }
        require(manifest.optInt("image_count", -1) == entries.keys.count { it.startsWith(IMAGE_DIR) }) {
            "Le nombre d'images ne correspond pas au manifeste."
        }

        val accountBytes = entries["account-preferences.json"]
            ?: error("Données du profil absentes.")
        val routineBytes = entries["routine-preferences.json"]
            ?: error("Données des routines absentes.")
        val accountValues = JSONObject(String(accountBytes, Charsets.UTF_8))
        val routineValues = JSONObject(String(routineBytes, Charsets.UTF_8))
        require(accountValues.length() > 0) { "Le profil de la sauvegarde est vide." }

        val imageFolder = File(app.filesDir, "background-captures").apply { mkdirs() }
        val importedImages = linkedMapOf<String, File>()
        val newlyCreatedFiles = mutableListOf<File>()
        var missingImages = 0
        try {
            entries.filterKeys { it.startsWith(IMAGE_DIR) }.forEach { (entryName, bytes) ->
                val safeName = entryName.removePrefix(IMAGE_DIR)
                require(safeName.matches(Regex("[0-9a-f]{64}\\.jpg"))) {
                    "Nom d'image non valide dans la sauvegarde."
                }
                val expectedDigest = safeName.removeSuffix(".jpg")
                require(sha256(bytes) == expectedDigest) {
                    "Le nom de l'image ne correspond pas à son empreinte SHA-256."
                }
                val destination = File(imageFolder, "restored-${UUID.randomUUID()}.jpg")
                // Track the path before writing: a partial write failure must also be
                // cleaned up by the import failure handler.
                newlyCreatedFiles += destination
                destination.writeBytes(bytes)
                importedImages["lojbackup://$entryName"] = destination
            }
            rewriteStoredImageUris(accountValues, importedImages)
            rewriteStoredImageUris(routineValues, importedImages)

            val accountPrefs = app.getSharedPreferences(ACCOUNT_PREFS, Context.MODE_PRIVATE)
            val routinePrefs = app.getSharedPreferences(ROUTINE_PREFS, Context.MODE_PRIVATE)
            replacePreferencesAtomically(app, accountPrefs, accountValues, routinePrefs, routineValues)
            return Report(
                restoredKeys = accountValues.length() + routineValues.length(),
                restoredImages = newlyCreatedFiles.size,
                missingImages = missingImages,
                createdAt = manifest.optString("created_at")
            )
        } catch (failure: Throwable) {
            newlyCreatedFiles.forEach { runCatching { it.delete() } }
            throw failure
        }
        }
    }

    private fun encodePreferences(
        prefs: SharedPreferences,
        context: Context,
        images: MutableMap<String, ImagePayload>,
        onMissingImage: () -> Unit,
        includeImages: Boolean = true,
        snapshot: Map<String, Any?> = snapshotPreferenceValues(prefs)
    ): JSONObject {
        val result = JSONObject()
        snapshot.toSortedMap().forEach { (key, value) ->
            if (excludedKeyFragments.any { key.contains(it, ignoreCase = true) }) return@forEach
            val encoded = when (value) {
                is String -> {
                    val safeValue = if (key in imageKeys) {
                        if (includeImages) rewriteAnalysisJson(value, context, images, onMissingImage)
                        else stripAnalysisImageUris(value)
                    } else value
                    JSONObject().put("type", "string").put("value", safeValue)
                }
                is Int -> JSONObject().put("type", "int").put("value", value)
                is Long -> JSONObject().put("type", "long").put("value", value)
                is Boolean -> JSONObject().put("type", "boolean").put("value", value)
                is Float -> JSONObject().put("type", "float").put("value", value.toDouble())
                is Set<*> -> {
                    val strings = JSONArray()
                    value.filterIsInstance<String>().sorted().forEach(strings::put)
                    JSONObject().put("type", "string_set").put("value", strings)
                }
                else -> null
            }
            if (encoded != null) result.put(key, encoded)
        }
        return result
    }

    /**
     * A cloud snapshot intentionally omits image bytes. Keep image references already
     * present on this device for matching analysis IDs instead of blanking them.
     */
    private fun preserveLocalImageUris(cloudValues: JSONObject, localPrefs: SharedPreferences) {
        imageKeys.forEach { key ->
            val wrapper = cloudValues.optJSONObject(key) ?: return@forEach
            if (wrapper.optString("type") != "string") return@forEach
            val localRaw = localPrefs.getString(key, null) ?: return@forEach
            val localImages = runCatching {
                val localArray = JSONArray(localRaw)
                buildMap<String, String> {
                    for (index in 0 until localArray.length()) {
                        val item = localArray.optJSONObject(index) ?: continue
                        val id = item.optString("id")
                        val uri = item.optString("imageUriString")
                        if (id.isNotBlank() && uri.isNotBlank()) put(id, uri)
                    }
                }
            }.getOrNull() ?: return@forEach
            val cloudArray = runCatching { JSONArray(wrapper.optString("value")) }.getOrNull()
                ?: return@forEach
            for (index in 0 until cloudArray.length()) {
                val item = cloudArray.optJSONObject(index) ?: continue
                if (item.optString("imageUriString").isNotBlank()) continue
                val localUri = localImages[item.optString("id")] ?: continue
                item.put("imageUriString", localUri)
            }
            wrapper.put("value", cloudArray.toString())
        }
    }

    private fun stripAnalysisImageUris(raw: String): String {
        // Never leak a device-private file:// path into the cloud snapshot if a
        // locally stored analyses value is malformed. Abort instead of returning raw.
        val array = JSONArray(raw)
        for (index in 0 until array.length()) {
            array.optJSONObject(index)?.put("imageUriString", "")
        }
        return array.toString()
    }

    private fun rewriteAnalysisJson(
        raw: String,
        context: Context,
        images: MutableMap<String, ImagePayload>,
        onMissingImage: () -> Unit
    ): String {
        // Invalid local analysis JSON must fail the backup, not silently preserve stale
        // image URIs that would point to the source device after import.
        val array = JSONArray(raw)
        for (index in 0 until array.length()) {
            val item = array.optJSONObject(index) ?: continue
            val uriText = item.optString("imageUriString").takeIf { it.isNotBlank() } ?: continue
            val archiveUri = archiveImage(uriText, context, images)
            if (archiveUri != null) {
                item.put("imageUriString", archiveUri)
            } else {
                item.put("imageUriString", "")
                onMissingImage()
            }
        }
        return array.toString()
    }

    private fun archiveImage(
        uriText: String,
        context: Context,
        images: MutableMap<String, ImagePayload>
    ): String? {
        val uri = Uri.parse(uriText)
        // Do not swallow the size-limit exception: an oversized image must abort
        // the export rather than silently produce an incomplete archive.
        val input = context.contentResolver.openInputStream(uri)
            ?: error("Une capture enregistrée est inaccessible. La sauvegarde est annulée pour éviter un transfert incomplet.")
        val bytes = input.use {
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            var total = 0
            while (true) {
                val read = it.read(buffer)
                if (read < 0) break
                total += read
                if (total > MAX_ENTRY_BYTES) throw ImageTooLargeException()
                output.write(buffer, 0, read)
            }
            output.toByteArray()
        }
        val digest = sha256(bytes)
        val entry = "$IMAGE_DIR$digest.jpg"
        if (!images.containsKey(digest)) {
            val currentTotal = images.values.sumOf { it.bytes.size.toLong() }
            require(currentTotal + bytes.size <= MAX_ARCHIVE_BYTES) {
                "Les images dépassent la taille maximale de la sauvegarde (160 Mio)."
            }
            images[digest] = ImagePayload(entry, bytes)
        }
        return "lojbackup://$entry"
    }

    private fun rewriteStoredImageUris(
        values: JSONObject,
        images: Map<String, File>
    ) {
        for (key in values.keys().asSequence().toList()) {
            val wrapper = values.optJSONObject(key) ?: continue
            if (wrapper.optString("type") != "string" || key !in imageKeys) continue
            val raw = wrapper.optString("value")
            // A corrupt analysis list invalidates the archive; never import unresolved
            // lojbackup:// references into the live profile.
            val array = JSONArray(raw)
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                val value = item.optString("imageUriString")
                if (value.isNotBlank()) {
                    // ZIP backups may contain only archive-local image references.
                    // Never let a crafted or stale file:// URI from another device
                    // survive import and appear as a valid local capture.
                    require(value.startsWith("lojbackup://images/")) {
                        "Référence d'image externe ou non autorisée dans la sauvegarde."
                    }
                    val file = images[value]
                    require(file != null && file.exists()) {
                        "Une capture référencée est absente de la sauvegarde. L'import est annulé pour éviter un transfert incomplet."
                    }
                    item.put("imageUriString", Uri.fromFile(file).toString())
                }
            }
            wrapper.put("value", array.toString())
        }
    }

    private fun readArchive(context: Context, source: Uri): Map<String, ByteArray> {
        val input = context.contentResolver.openInputStream(source)
            ?: error("Impossible de lire le fichier de sauvegarde.")
        val entries = linkedMapOf<String, ByteArray>()
        var total = 0L
        input.use { raw ->
            ZipInputStream(raw).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    val name = entry.name
                    require(!entry.isDirectory && !name.startsWith("/") &&
                        !name.contains("..") && !name.contains('\\')) { "Chemin ZIP non autorisé." }
                    require(name == "manifest.json" || name == "account-preferences.json" ||
                        name == "routine-preferences.json" || name.startsWith(IMAGE_DIR)) {
                        "Fichier inattendu dans l'archive."
                    }
                    val bytes = ByteArrayOutputStream()
                    val buffer = ByteArray(8192)
                    var entrySize = 0L
                    while (true) {
                        val read = zip.read(buffer)
                        if (read < 0) break
                        entrySize += read
                        total += read
                        require(entrySize <= MAX_ENTRY_BYTES && total <= MAX_ARCHIVE_BYTES) {
                            "Archive trop volumineuse ou suspecte."
                        }
                        bytes.write(buffer, 0, read)
                    }
                    require(entries.put(name, bytes.toByteArray()) == null) { "Entrée ZIP dupliquée." }
                    zip.closeEntry()
                }
            }
        }
        require(entries.size >= 3) { "Archive vide ou incomplète." }
        require(entries.keys.count { it.startsWith(IMAGE_DIR) } <= MAX_IMAGES) {
            "La sauvegarde contient trop d’images."
        }
        return entries
    }

    private fun replacePreferences(prefs: SharedPreferences, values: JSONObject): Boolean {
        val editor = prefs.edit().clear()
        values.keys().forEach { key ->
            val wrapper = values.optJSONObject(key) ?: error("Valeur de préférence invalide.")
            val value = wrapper.opt("value")
            when (wrapper.optString("type")) {
                "string" -> editor.putString(key, value as? String ?: "")
                "int" -> editor.putInt(key, (value as Number).toInt())
                "long" -> editor.putLong(key, (value as Number).toLong())
                "boolean" -> editor.putBoolean(key, value as Boolean)
                "float" -> editor.putFloat(key, (value as Number).toFloat())
                "string_set" -> {
                    val array = value as? JSONArray ?: JSONArray()
                    editor.putStringSet(key, (0 until array.length()).map { array.getString(it) }.toMutableSet())
                }
                else -> error("Type de préférence non pris en charge.")
            }
        }
        return editor.commit()
    }

    /**
     * Runs synchronously before account state is loaded by the UI. A journal left by a
     * process death means the two preference files may be from different generations;
     * restore both pre-import snapshots before the app reads either one.
     */
    fun recoverInterruptedImport(context: Context) {
        val app = context.applicationContext
        // WorkManager may resume a pending analysis worker as the process starts.
        // Use the same lock as the worker and import/export paths so recovery cannot
        // race with a queue update or a consumer removing pending results.
        synchronized(pendingAnalysesLock) {
            val journalPrefs = app.getSharedPreferences(RECOVERY_PREFS, Context.MODE_PRIVATE)
            val raw = journalPrefs.getString(RECOVERY_KEY, null) ?: return
            val journal = JSONObject(raw)
            val oldAccount = journal.optJSONObject("account")
                ?: error("Journal de récupération incomplet : profil absent.")
            val oldRoutines = journal.optJSONObject("routines")
                ?: error("Journal de récupération incomplet : routines absentes.")
            val accountPrefs = app.getSharedPreferences(ACCOUNT_PREFS, Context.MODE_PRIVATE)
            val routinePrefs = app.getSharedPreferences(ROUTINE_PREFS, Context.MODE_PRIVATE)
            check(restorePreferences(accountPrefs, oldAccount)) {
                "Récupération interrompue : impossible de restaurer le profil. Conserve les données de l'application."
            }
            check(restorePreferences(routinePrefs, oldRoutines)) {
                "Récupération interrompue : impossible de restaurer les routines. Conserve les données de l'application."
            }
            check(journalPrefs.edit().remove(RECOVERY_KEY).commit()) {
                "Les données ont été restaurées, mais le journal de récupération n'a pas pu être clôturé."
            }
        }
    }

    private fun replacePreferencesAtomically(
        context: Context,
        accountPrefs: SharedPreferences,
        accountValues: JSONObject,
        routinePrefs: SharedPreferences,
        routineValues: JSONObject
    ) {
        // These keys are intentionally excluded from backup files. Preserve their current
        // device-local values instead of accidentally deleting them when replacePreferences()
        // clears the complete preference files.
        preserveExcludedPreferences(accountPrefs, accountValues)
        preserveExcludedPreferences(routinePrefs, routineValues)
        val journalPrefs = context.getSharedPreferences(RECOVERY_PREFS, Context.MODE_PRIVATE)
        val journal = JSONObject()
            .put("account", encodeRawPreferences(snapshotPreferences(accountPrefs)))
            .put("routines", encodeRawPreferences(snapshotPreferences(routinePrefs)))
            .put("created_at", Instant.now().toString())
        check(journalPrefs.edit().putString(RECOVERY_KEY, journal.toString()).commit()) {
            "Impossible de préparer la protection contre une interruption. Aucune donnée n'a été remplacée."
        }
        try {
            check(replacePreferences(accountPrefs, accountValues)) {
                "Impossible d'enregistrer les préférences du profil."
            }
            check(replacePreferences(routinePrefs, routineValues)) {
                "Impossible d'enregistrer les préférences des routines."
            }
            check(journalPrefs.edit().remove(RECOVERY_KEY).commit()) {
                "Import enregistré, mais le journal de sécurité n'a pas pu être clôturé. Relance l'application pour vérifier la récupération."
            }
        } catch (failure: Throwable) {
            val oldAccount = journal.optJSONObject("account")!!
            val oldRoutines = journal.optJSONObject("routines")!!
            val accountRestored = runCatching { restorePreferences(accountPrefs, oldAccount) }.getOrDefault(false)
            val routinesRestored = runCatching { restorePreferences(routinePrefs, oldRoutines) }.getOrDefault(false)
            if (accountRestored && routinesRestored) {
                journalPrefs.edit().remove(RECOVERY_KEY).commit()
            } else {
                throw IllegalStateException(
                    "Échec du retour arrière. Le journal de récupération est conservé : relance l'application et conserve cette sauvegarde.",
                    failure
                )
            }
            throw failure
        }
    }

    private fun preserveExcludedPreferences(prefs: SharedPreferences, incoming: JSONObject) {
        incoming.keys().asSequence().toList().forEach { key ->
            if (excludedKeyFragments.any { key.contains(it, ignoreCase = true) }) {
                incoming.remove(key)
            }
        }
        prefs.all.forEach { (key, value) ->
            if (excludedKeyFragments.any { key.contains(it, ignoreCase = true) }) {
                incoming.put(key, encodeRawPreferences(mapOf(key to value)).getJSONObject(key))
            }
        }
    }

    private fun snapshotPreferences(prefs: SharedPreferences): Map<String, Any?> =
        prefs.all.mapValues { (_, value) -> if (value is Set<*>) value.toSet() else value }

    private fun snapshotPreferenceValues(prefs: SharedPreferences): Map<String, Any?> =
        prefs.all.mapValues { (_, value) -> if (value is Set<*>) value.toSet() else value }

    private fun encodeRawPreferences(snapshot: Map<String, Any?>): JSONObject {
        val result = JSONObject()
        snapshot.forEach { (key, value) ->
            val wrapper = when (value) {
                is String -> JSONObject().put("type", "string").put("value", value)
                is Int -> JSONObject().put("type", "int").put("value", value)
                is Long -> JSONObject().put("type", "long").put("value", value)
                is Boolean -> JSONObject().put("type", "boolean").put("value", value)
                is Float -> JSONObject().put("type", "float").put("value", value.toDouble())
                is Set<*> -> JSONObject().put("type", "string_set").put("value",
                    JSONArray().also { array -> value.filterIsInstance<String>().forEach(array::put) })
                else -> error("Type de préférence non pris en charge dans le journal.")
            }
            result.put(key, wrapper)
        }
        return result
    }

    private fun restorePreferences(prefs: SharedPreferences, snapshot: JSONObject): Boolean {
        val editor = prefs.edit().clear()
        snapshot.keys().forEach { key ->
            val wrapper = snapshot.optJSONObject(key) ?: error("Journal de récupération invalide.")
            val value = wrapper.opt("value")
            when (wrapper.optString("type")) {
                "string" -> editor.putString(key, value as? String ?: "")
                "int" -> editor.putInt(key, (value as Number).toInt())
                "long" -> editor.putLong(key, (value as Number).toLong())
                "boolean" -> editor.putBoolean(key, value as Boolean)
                "float" -> editor.putFloat(key, (value as Number).toFloat())
                "string_set" -> {
                    val array = value as? JSONArray ?: JSONArray()
                    editor.putStringSet(key, (0 until array.length()).map { array.getString(it) }.toMutableSet())
                }
                else -> error("Type de préférence du journal non pris en charge.")
            }
        }
        return editor.commit()
    }

    private fun putEntry(zip: ZipOutputStream, name: String, bytes: ByteArray) {
        zip.putNextEntry(ZipEntry(name))
        zip.write(bytes)
        zip.closeEntry()
    }

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
}

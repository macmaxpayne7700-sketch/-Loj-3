package com.landsofjail.assistant.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import com.landsofjail.assistant.model.PlayerResourceStock
import com.landsofjail.assistant.model.ProgressionPlayerProfile
import com.landsofjail.assistant.model.ProgressionProfileCodec
import com.landsofjail.assistant.model.mergeProgressionStocks
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import java.io.File

/**
 * Imports the previous per-profile DataStore and Forticlad SharedPreferences
 * into the current local-first Coach store.
 *
 * Source stores are intentionally retained: the target commit is the only
 * migration checkpoint, and a failed commit can safely be retried.
 */
/**
 * Parse historical SharedPreferences inventory without accepting Float.toLong()
 * saturation at Long.MAX_VALUE. The upper bound is exclusive because 2^63 is
 * representable as Float/Double while Long.MAX_VALUE is not.
 */
internal fun parseLegacyInventoryStockValue(raw: Any?): Long? = when (raw) {
    is Int -> raw.toLong().takeIf { it >= 0L }
    is Long -> raw.takeIf { it >= 0L }
    is Float -> raw.takeIf {
        // Above 2^24, Float cannot represent every integer. The original
        // quantity may already have been rounded before it reached storage.
        // Refuse the ambiguous value so the historical source can be repaired.
        it.isFinite() && it >= 0f && it % 1f == 0f && it <= 16_777_216f
    }?.toLong()
    else -> null
}

internal object ProgressionProfileMigration {
    private const val TARGET_PREFERENCES = "loj_assistant"
    private const val PROFILE_JSON = "profile_json"
    private val profileIdPattern = Regex("[A-Za-z0-9_-]{8,80}")
    private val profileJsonKey = stringPreferencesKey(PROFILE_JSON)
    private val stores = mutableMapOf<String, DataStore<Preferences>>()

    suspend fun load(context: Context, profileId: String): ProgressionPlayerProfile {
        val legacyDataStoreJson = readLegacyDataStoreIfNeeded(context, profileId)
        return BackupStorageCoordinator.withExclusive {
            loadLocked(context, profileId, legacyDataStoreJson, ensureBackupCheckpoint = false)
        }
    }

    /**
     * Called only by the ZIP exporter while it already owns BackupStorageCoordinator's lock.
     * It migrates legacy DataStore/SharedPreferences/inventory first, then records an empty
     * Coach snapshot too, so a destination device cannot resurrect stale local Coach data.
     */
    internal suspend fun loadForBackup(context: Context, profileId: String): ProgressionPlayerProfile {
        val legacyDataStoreJson = readLegacyDataStoreIfNeeded(context, profileId)
        return loadLocked(context, profileId, legacyDataStoreJson, ensureBackupCheckpoint = true)
    }

    private suspend fun readLegacyDataStoreIfNeeded(context: Context, profileId: String): String? {
        require(profileIdPattern.matches(profileId)) { "Identifiant de profil invalide." }
        val appContext = context.applicationContext
        val values = appContext.getSharedPreferences(TARGET_PREFERENCES, Context.MODE_PRIVATE).all
        val targetKey = "progression_profile_$profileId"
        val migratedKey = "progression_profile_migrated_$profileId"
        val migrationComplete = readBooleanMarker(values, migratedKey)
        val migrationBlocked = readBooleanMarker(values, "legacy_profile_migration_blocked_v1")
        if (values.containsKey(targetKey) || migrationComplete || migrationBlocked) return null
        return readLegacyDataStoreJson(appContext, profileId)
    }

    private fun loadLocked(
        context: Context,
        profileId: String,
        legacyDataStoreJson: String?,
        ensureBackupCheckpoint: Boolean
    ): ProgressionPlayerProfile {
        require(profileIdPattern.matches(profileId)) { "Identifiant de profil invalide." }
        val appContext = context.applicationContext
        val targetPrefs = appContext.getSharedPreferences(TARGET_PREFERENCES, Context.MODE_PRIVATE)
        val targetKey = "progression_profile_$profileId"
        val migratedKey = "progression_profile_migrated_$profileId"
        val legacyProfilePrefs = appContext.getSharedPreferences(targetKey, Context.MODE_PRIVATE)
        val legacyInventoryPrefs = appContext.getSharedPreferences(
            "forticlad_inventory_$profileId",
            Context.MODE_PRIVATE
        )

        val currentValues = targetPrefs.all
        val currentEncoded = currentValues[targetKey] as? String
        if (currentValues.containsKey(targetKey) && currentEncoded == null) {
            error("Les données actuelles du Coach ont un format invalide ; les sources historiques sont conservées.")
        }
        val migrationComplete = readBooleanMarker(currentValues, migratedKey)
        val migrationBlocked = readBooleanMarker(currentValues, "legacy_profile_migration_blocked_v1")
        val legacyProfileValues = legacyProfilePrefs.all
        val legacyProfileValue = legacyProfileValues["profile"]
        if (!migrationComplete && !migrationBlocked &&
            legacyProfileValues.containsKey("profile") && legacyProfileValue !is String
        ) {
            error("Anciennes données du Coach enregistrées avec un type inattendu ; migration interrompue sans suppression.")
        }

        val baseProfile = when {
            currentEncoded != null -> decodeRequired(currentEncoded, profileId, "profil actuel")
            migrationComplete || migrationBlocked -> ProgressionPlayerProfile(profileId = profileId)
            else -> {
                val dataStoreProfile = decodeOptional(
                    legacyDataStoreJson,
                    profileId,
                    "ancien DataStore"
                )
                val legacyEncoded = legacyProfileValue as? String
                val sharedPreferencesProfile = decodeOptional(
                    legacyEncoded,
                    profileId,
                    "anciennes SharedPreferences"
                )
                dataStoreProfile ?: sharedPreferencesProfile
                    ?: ProgressionPlayerProfile(profileId = profileId)
            }
        }

        val inventoryValues = legacyInventoryPrefs.all
        val importedInventory = if (migrationComplete || migrationBlocked) emptyList() else buildList {
            if (baseProfile.confirmedStock("forticlad cores") == null) {
                readLegacyInventoryStock(inventoryValues, "forticlad_cores")?.let {
                    add(PlayerResourceStock("forticlad cores", it, true, 0L))
                }
            }
            if (baseProfile.confirmedStock("advanced forticlad cores") == null) {
                readLegacyInventoryStock(inventoryValues, "advanced_cores")?.let {
                    add(PlayerResourceStock("advanced forticlad cores", it, true, 0L))
                }
            }
        }
        val mergedProfile = if (importedInventory.isEmpty()) {
            baseProfile
        } else {
            baseProfile.copy(
                resourceStocks = mergeProgressionStocks(baseProfile.resourceStocks, importedInventory)
            )
        }

        val hasLegacyProfile = !migrationComplete && !migrationBlocked &&
            (legacyDataStoreJson != null || legacyProfileValue is String)
        val hasLegacyInventory = importedInventory.isNotEmpty()
        if ((currentEncoded != null && (!migrationComplete || migrationBlocked)) ||
            hasLegacyProfile || hasLegacyInventory
        ) {
            check(
                targetPrefs.edit()
                    .putString(targetKey, ProgressionProfileCodec.encode(mergedProfile))
                    .putBoolean(migratedKey, true)
                    .commit()
            ) {
                "Impossible de valider la migration du Coach ; les données historiques sont conservées."
            }
        } else if (ensureBackupCheckpoint && !migrationComplete && !migrationBlocked) {
            // An empty source is still meaningful for transfer, but do not materialize
            // an empty profile record that older import behavior intentionally omitted.
            check(targetPrefs.edit().putBoolean(migratedKey, true).commit()) {
                "Impossible de sécuriser l'absence de données historiques du Coach."
            }
        }
        return mergedProfile
    }

    /**
     * Migration markers are control data, not hints. A present value with an
     * unexpected SharedPreferences type must stop migration rather than being
     * interpreted as false and allowing stale destination data to be merged.
     */
    private fun readBooleanMarker(values: Map<String, *>, key: String): Boolean {
        if (!values.containsKey(key)) return false
        val value = values[key]
        require(value is Boolean) {
            "Marqueur de migration invalide ($key) ; fusion historique interrompue sans modification des sources."
        }
        return value
    }

    /**
     * A present legacy inventory value must be a non-negative whole number.
     * Never coerce malformed strings, fractions or negative values to zero and
     * then mark the migration complete: abort so the source remains recoverable.
     */
    private fun readLegacyInventoryStock(values: Map<String, *>, key: String): Long? {
        if (!values.containsKey(key)) return null
        val parsed = parseLegacyInventoryStockValue(values[key])
        require(parsed != null) {
            "Ancien stock Forticlad invalide ($key). La valeur source est conservée et la migration est interrompue."
        }
        return parsed
    }

    private suspend fun readLegacyDataStoreJson(context: Context, profileId: String): String? {
        val file = context.preferencesDataStoreFile("progression_profile_$profileId")
        if (!file.isFile) return null
        return legacyDataStore(context, profileId).data.first()[profileJsonKey]
    }

    /** Shared instance also lets Robolectric create genuine legacy DataStore fixtures. */
    internal fun legacyDataStore(context: Context, profileId: String): DataStore<Preferences> {
        require(profileIdPattern.matches(profileId)) { "Identifiant de profil invalide." }
        val file: File = context.applicationContext.preferencesDataStoreFile(
            "progression_profile_$profileId"
        )
        return synchronized(stores) {
            stores.getOrPut(file.absolutePath) {
                PreferenceDataStoreFactory.create(
                    scope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
                    produceFile = { file }
                )
            }
        }
    }

    private fun decodeOptional(
        encoded: String?,
        profileId: String,
        source: String
    ): ProgressionPlayerProfile? {
        if (encoded == null) return null
        require(encoded.isNotBlank()) {
            "Données $source vides ; migration interrompue sans suppression des données historiques."
        }
        return decodeRequired(encoded, profileId, source)
    }

    private fun decodeRequired(
        encoded: String,
        profileId: String,
        source: String
    ): ProgressionPlayerProfile =
        ProgressionProfileCodec.decodeOrNull(encoded, profileId)
            ?: error("Données $source invalides ou associées à un autre profil ; migration interrompue sans suppression.")
}

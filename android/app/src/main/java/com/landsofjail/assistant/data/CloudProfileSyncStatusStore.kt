package com.landsofjail.assistant.data

import android.content.SharedPreferences
import org.json.JSONObject
import java.math.BigDecimal

/** Detect duplicate object keys before JSONObject can silently keep the last value. */
private fun isValidStatusJsonWithoutDuplicateKeys(raw: String): Boolean {
    var index = 0

    fun skipWhitespace() {
        while (index < raw.length && raw[index].isWhitespace()) index++
    }

    fun readString(): String? {
        if (index >= raw.length || raw[index] != '"') return null
        index++
        val result = StringBuilder()
        while (index < raw.length) {
            val character = raw[index++]
            when {
                character == '"' -> return result.toString()
                character == '\\' -> {
                    if (index >= raw.length) return null
                    when (val escaped = raw[index++]) {
                        '"', '\\', '/' -> result.append(escaped)
                        'b' -> result.append('\b')
                        'f' -> result.append('\u000c')
                        'n' -> result.append('\n')
                        'r' -> result.append('\r')
                        't' -> result.append('\t')
                        'u' -> {
                            if (index + 4 > raw.length) return null
                            val code = raw.substring(index, index + 4).toIntOrNull(16) ?: return null
                            result.append(code.toChar())
                            index += 4
                        }
                        else -> return null
                    }
                }
                character.code < 0x20 -> return null
                else -> result.append(character)
            }
        }
        return null
    }

    fun parseValue(depth: Int): Boolean {
        if (depth > 64 || index >= raw.length) return false
        skipWhitespace()
        if (index >= raw.length) return false
        return when (raw[index]) {
            '"' -> readString() != null
            '{' -> {
                index++
                skipWhitespace()
                val keys = mutableSetOf<String>()
                if (index < raw.length && raw[index] == '}') {
                    index++
                    true
                } else {
                    while (true) {
                        skipWhitespace()
                        val key = readString() ?: return false
                        if (!keys.add(key)) return false
                        skipWhitespace()
                        if (index >= raw.length || raw[index++] != ':') return false
                        if (!parseValue(depth + 1)) return false
                        skipWhitespace()
                        if (index >= raw.length) return false
                        when (raw[index++]) {
                            '}' -> return true
                            ',' -> Unit
                            else -> return false
                        }
                    }
                    false
                }
            }
            '[' -> {
                index++
                skipWhitespace()
                if (index < raw.length && raw[index] == ']') {
                    index++
                    true
                } else {
                    while (true) {
                        if (!parseValue(depth + 1)) return false
                        skipWhitespace()
                        if (index >= raw.length) return false
                        when (raw[index++]) {
                            ']' -> return true
                            ',' -> Unit
                            else -> return false
                        }
                    }
                    false
                }
            }
            else -> {
                val start = index
                while (index < raw.length && raw[index] !in charArrayOf(',', '}', ']', ' ', '\n', '\r', '\t')) index++
                index > start
            }
        }
    }

    return runCatching {
        skipWhitespace()
        val valid = parseValue(0)
        skipWhitespace()
        valid && index == raw.length
    }.getOrDefault(false)
}

/**
 * Durable, account-scoped UI state for a profile cloud sync.
 *
 * This store deliberately persists identifiers and status only: never access tokens,
 * refresh tokens, serialized profile payloads, or other credentials. A caller must
 * re-check the live Supabase session and profile ownership before doing network work.
 *
 * Status keys include both profile and account identity. This prevents two signed-in
 * accounts that happen to use the same local profile identifier from overwriting each
 * other's sync state.
 */
internal class CloudProfileSyncStatusStore(
    private val preferences: SharedPreferences,
    private val clock: () -> Long = System::currentTimeMillis
) {
    enum class State { QUEUED, SYNCING, SYNCED, CONFLICT, ERROR }

    data class Status(
        val profileId: String,
        val accountId: String,
        val state: State,
        val updatedAtMs: Long,
        val message: String = "",
        val remoteRevision: String? = null
    )

    private fun profileKey(profileId: String): String {
        require(profileId.matches(Regex("^[A-Za-z0-9_-]{8,80}$"))) {
            "Identifiant de profil invalide pour le statut cloud."
        }
        return KEY_PREFIX + profileId
    }

    private fun key(profileId: String, accountId: String): String {
        require(isValidSupabaseUserId(accountId)) { "Identifiant de compte invalide." }
        return profileKey(profileId) + ACCOUNT_SEPARATOR + accountId
    }

    private fun JSONObject.getExactString(name: String): String {
        val value = get(name)
        require(value is String) { "Champ texte invalide : $name" }
        return value
    }

    private fun JSONObject.getExactLong(name: String): Long {
        val value = get(name)
        require(value is Number) { "Champ numérique invalide : $name" }
        return BigDecimal(value.toString()).longValueExact()
    }

    private fun parse(raw: String, expectedProfileId: String): Status? = runCatching {
        require(isValidStatusJsonWithoutDuplicateKeys(raw)) { "Le statut cloud est mal formé ou contient des clés JSON dupliquées." }
        val json = JSONObject(raw)
        val storedProfileId = json.getExactString("profileId")
        require(storedProfileId == expectedProfileId) {
            "Le statut cloud ne correspond pas au profil demandé."
        }
        val accountId = json.getExactString("accountId")
        val state = State.valueOf(json.getExactString("state"))
        val updatedAt = json.getExactLong("updatedAtMs")
        // A missing message is valid for older status records; a present value must
        // be a JSON string. JSONObject.optString() coerces numbers/arrays/objects,
        // which could make a malformed persisted record look like a valid status.
        val message = if (json.has("message")) {
            json.get("message").also { require(it is String) } as String
        } else {
            ""
        }
        val remoteRevision = if (json.has("remoteRevision")) {
            json.get("remoteRevision").also {
                require(it is String && (it as String).length in 1..MAX_REMOTE_REVISION_LENGTH)
            } as String
        } else {
            null
        }
        require(isValidSupabaseUserId(accountId))
        require(updatedAt >= 0L && message.length <= MAX_MESSAGE_LENGTH)
        Status(expectedProfileId, accountId, state, updatedAt, message, remoteRevision)
    }.getOrNull()

    private fun encode(status: Status): String = JSONObject()
        .put("profileId", status.profileId)
        .put("accountId", status.accountId)
        .put("state", status.state.name)
        .put("updatedAtMs", status.updatedAtMs)
        .put("message", status.message)
        .apply { status.remoteRevision?.let { put("remoteRevision", it) } }
        .toString()

    fun read(profileId: String, expectedAccountId: String): Status? = synchronized(processLock) {
        require(isValidSupabaseUserId(expectedAccountId)) { "Identifiant de compte invalide." }
        val scopedKey = key(profileId, expectedAccountId)
        if (preferences.contains(scopedKey)) {
            // SharedPreferences.getString() throws ClassCastException when an older or
            // corrupted entry was stored with another primitive type. Fail closed and
            // leave the value untouched rather than crashing or falling back to legacy.
            val scopedRaw = try {
                preferences.getString(scopedKey, null)
            } catch (_: ClassCastException) {
                return null
            } ?: return null
            return parse(scopedRaw, profileId)?.takeIf { it.accountId == expectedAccountId }
        }

        // One-time compatibility path for statuses written by the previous profile-only
        // key. Migrate only when its embedded account matches the currently signed-in user.
        val legacyKey = profileKey(profileId)
        if (!preferences.contains(legacyKey)) return null
        val legacyRaw = try {
            preferences.getString(legacyKey, null)
        } catch (_: ClassCastException) {
            return null
        } ?: return null
        val legacy = parse(legacyRaw, profileId)?.takeIf { it.accountId == expectedAccountId }
            ?: return null
        val migrated = preferences.edit()
            .putString(scopedKey, encode(legacy))
            .remove(legacyKey)
            .commit()
        return legacy.takeIf { migrated }
    }

    /**
     * Recover an abandoned profile sync marker after process death.
     * The caller must verify the live account before re-enqueueing WorkManager; this
     * applies to active and secondary profiles because WorkManager owns both send paths.
     * Returns true only when a stale SYNCING marker was durably changed to QUEUED.
     */
    fun requeueStaleSyncing(
        profileId: String,
        accountId: String,
        staleBeforeMs: Long
    ): Boolean = synchronized(processLock) {
        require(isValidSupabaseUserId(accountId)) { "Identifiant de compte invalide." }
        require(staleBeforeMs >= 0L)
        val scopedKey = key(profileId, accountId)
        if (!preferences.contains(scopedKey)) return false
        val raw = try {
            preferences.getString(scopedKey, null)
        } catch (_: ClassCastException) {
            return false
        } ?: return false
        val current = parse(raw, profileId)?.takeIf { it.accountId == accountId } ?: return false
        if (current.state != State.SYNCING || current.updatedAtMs > staleBeforeMs) return false
        // Route recovery through the shared writer to keep timestamps monotonic.
        return write(
            profileId,
            accountId,
            State.QUEUED,
            "Synchronisation interrompue ; reprise planifiée."
        )
    }

    /**
     * Recover the crash window after QUEUED was durably written but before WorkManager
     * accepted the enqueue request. The timestamp acts as a throttle so a still-pending
     * network-constrained job is not appended on every UI poll.
     */
    fun requeueStaleQueued(
        profileId: String,
        accountId: String,
        staleBeforeMs: Long
    ): Boolean = synchronized(processLock) {
        require(isValidSupabaseUserId(accountId)) { "Identifiant de compte invalide." }
        require(staleBeforeMs >= 0L)
        val scopedKey = key(profileId, accountId)
        if (!preferences.contains(scopedKey)) return false
        val raw = try {
            preferences.getString(scopedKey, null)
        } catch (_: ClassCastException) {
            return false
        } ?: return false
        val current = parse(raw, profileId)?.takeIf { it.accountId == accountId } ?: return false
        if (current.state != State.QUEUED || current.updatedAtMs > staleBeforeMs) return false
        // Recovery is a durable state transition, not a raw timestamp rewrite.
        return write(
            profileId,
            accountId,
            State.QUEUED,
            "Reprise de la synchronisation planifiée."
        )
    }

    fun write(
        profileId: String,
        accountId: String,
        state: State,
        message: String = "",
        remoteRevision: String? = null
    ): Boolean = synchronized(processLock) {
        require(isValidSupabaseUserId(accountId)) { "Identifiant de compte invalide." }
        require(message.length <= MAX_MESSAGE_LENGTH) { "Message de statut trop long." }
        require(remoteRevision == null || remoteRevision.length in 1..MAX_REMOTE_REVISION_LENGTH) {
            "Révision cloud invalide."
        }
        // Monotonic within this process: a newer QUEUED write can never share the
        // claim timestamp held by an in-flight worker, even within the same millisecond.
        val previous = read(profileId, accountId)
        val previousUpdatedAt = previous?.updatedAtMs ?: -1L
        val nextUpdatedAt = maxOf(
            clock().coerceAtLeast(0L),
            if (previousUpdatedAt == Long.MAX_VALUE) Long.MAX_VALUE else previousUpdatedAt + 1L
        )
        // Non-success transitions retain the last acknowledged cloud revision.
        val retainedRevision = remoteRevision ?: previous?.remoteRevision
        val status = Status(profileId, accountId, state, nextUpdatedAt, message, retainedRevision)
        preferences.edit().putString(key(profileId, accountId), encode(status)).commit()
    }

    /**
     * Atomically claims the exact QUEUED (or first-sync absent) status observed while
     * the worker prepared its immutable profile snapshot. If a newer edit queued after
     * snapshot preparation, the timestamp/state mismatch leaves that newer marker intact.
     * Returns the durable SYNCING claim timestamp, or null when the snapshot is stale.
     */
    fun claimQueuedIfUnchanged(
        profileId: String,
        accountId: String,
        expectedUpdatedAtMs: Long?
    ): Long? = synchronized(processLock) {
        val current = read(profileId, accountId)
        if (current?.updatedAtMs != expectedUpdatedAtMs) return@synchronized null
        if (current != null && current.state != State.QUEUED) return@synchronized null
        if (!write(profileId, accountId, State.SYNCING)) return@synchronized null
        read(profileId, accountId)
            ?.takeIf { it.state == State.SYNCING }
            ?.updatedAtMs
    }

    /**
     * A worker may acknowledge an upload only if no newer local edit replaced its
     * SYNCING claim with QUEUED while the network request was in flight.
     */
    fun writeIfClaimUnchanged(
        profileId: String,
        accountId: String,
        claimedAtMs: Long,
        state: State,
        message: String = "",
        remoteRevision: String? = null
    ): Boolean = synchronized(processLock) {
        val current = read(profileId, accountId) ?: return@synchronized false
        if (current.state != State.SYNCING || current.updatedAtMs != claimedAtMs) {
            return@synchronized false
        }
        write(profileId, accountId, state, message, remoteRevision)
    }

    fun writeSyncedIfClaimUnchanged(
        profileId: String,
        accountId: String,
        claimedAtMs: Long,
        remoteRevision: String
    ): Boolean = writeIfClaimUnchanged(
        profileId, accountId, claimedAtMs, State.SYNCED,
        remoteRevision = remoteRevision
    )

    /** Reads only the account-scoped key and never migrates a legacy record. */
    fun readScopedWithoutMigration(profileId: String, expectedAccountId: String): Status? =
        synchronized(processLock) {
            require(isValidSupabaseUserId(expectedAccountId)) { "Identifiant de compte invalide." }
            val scopedKey = key(profileId, expectedAccountId)
            if (!preferences.contains(scopedKey)) return@synchronized null
            val raw = try {
                preferences.getString(scopedKey, null)
            } catch (_: ClassCastException) {
                return@synchronized null
            } ?: return@synchronized null
            parse(raw, profileId)?.takeIf { it.accountId == expectedAccountId }
        }

    /**
     * Writes a fully specified status without reading/migrating legacy state.
     * Restore transactions use this after journaling the exact prior values.
     */
    fun writeExact(status: Status): Boolean = synchronized(processLock) {
        require(status.profileId.matches(Regex("^[A-Za-z0-9_-]{8,80}$")))
        require(isValidSupabaseUserId(status.accountId))
        require(status.updatedAtMs >= 0L && status.message.length <= MAX_MESSAGE_LENGTH)
        require(status.remoteRevision == null || status.remoteRevision.length in 1..MAX_REMOTE_REVISION_LENGTH)
        val scopedKey = key(status.profileId, status.accountId)
        val legacyKey = profileKey(status.profileId)
        val raw = encode(status)
        val committed = preferences.edit()
            .putString(scopedKey, raw)
            .remove(legacyKey)
            .commit()
        if (!committed) return@synchronized false
        try {
            preferences.getString(scopedKey, null) == raw && !preferences.contains(legacyKey)
        } catch (_: ClassCastException) {
            false
        }
    }

    /**
     * Restores the exact scoped and legacy raw values captured before a transaction.
     * Both keys are changed in one commit in this SharedPreferences file; null means absent.
     */
    fun restoreCapturedRaw(
        profileId: String,
        accountId: String,
        scopedRaw: String?,
        legacyRaw: String?
    ): Boolean = synchronized(processLock) {
        val scopedKey = key(profileId, accountId)
        val legacyKey = profileKey(profileId)
        val editor = preferences.edit()
        if (scopedRaw == null) editor.remove(scopedKey) else editor.putString(scopedKey, scopedRaw)
        if (legacyRaw == null) editor.remove(legacyKey) else editor.putString(legacyKey, legacyRaw)
        if (!editor.commit()) return@synchronized false
        try {
            preferences.contains(scopedKey) == (scopedRaw != null) &&
                preferences.contains(legacyKey) == (legacyRaw != null) &&
                (scopedRaw == null || preferences.getString(scopedKey, null) == scopedRaw) &&
                (legacyRaw == null || preferences.getString(legacyKey, null) == legacyRaw)
        } catch (_: ClassCastException) {
            false
        }
    }

    fun clear(profileId: String, accountId: String): Boolean = synchronized(processLock) {
        preferences.edit().remove(key(profileId, accountId)).commit()
    }

    companion object {
        const val PREFERENCES_NAME = "cloud_profile_sync_status_v1"
        private const val KEY_PREFIX = "profile:"
        private const val ACCOUNT_SEPARATOR = ":account:"
        private const val MAX_MESSAGE_LENGTH = 240
        private const val MAX_REMOTE_REVISION_LENGTH = 80
        private val processLock = Any()
    }
}

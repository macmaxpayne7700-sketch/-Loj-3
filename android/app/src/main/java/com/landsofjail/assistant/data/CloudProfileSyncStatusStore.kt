package com.landsofjail.assistant.data

import android.content.SharedPreferences
import org.json.JSONObject

/**
 * Durable, account-scoped UI state for a profile cloud sync.
 *
 * This store deliberately persists identifiers and status only: never access tokens,
 * refresh tokens, serialized profile payloads, or other credentials. A caller must
 * re-check the live Supabase session and profile ownership before doing network work.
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
        val message: String = ""
    )

    private fun key(profileId: String): String {
        require(profileId.matches(Regex("^[A-Za-z0-9_-]{8,80}$"))) {
            "Identifiant de profil invalide pour le statut cloud."
        }
        return KEY_PREFIX + profileId
    }

    @Synchronized
    fun read(profileId: String, expectedAccountId: String): Status? {
        require(isValidSupabaseUserId(expectedAccountId)) { "Identifiant de compte invalide." }
        val raw = preferences.getString(key(profileId), null) ?: return null
        val parsed = runCatching {
            val json = JSONObject(raw)
            val storedProfileId = json.getString("profileId")
            require(storedProfileId == profileId) { "Le statut cloud ne correspond pas au profil demandé." }
            val accountId = json.getString("accountId")
            val state = State.valueOf(json.getString("state"))
            val updatedAt = json.getLong("updatedAtMs")
            val message = json.optString("message", "")
            require(isValidSupabaseUserId(accountId))
            require(updatedAt >= 0L && message.length <= MAX_MESSAGE_LENGTH)
            Status(profileId, accountId, state, updatedAt, message)
        }.getOrNull() ?: return null
        // A status from a previous login must never be shown as belonging to this account.
        return parsed.takeIf { it.accountId == expectedAccountId }
    }

    @Synchronized
    fun write(
        profileId: String,
        accountId: String,
        state: State,
        message: String = ""
    ): Boolean {
        require(isValidSupabaseUserId(accountId)) { "Identifiant de compte invalide." }
        require(message.length <= MAX_MESSAGE_LENGTH) { "Message de statut trop long." }
        val status = Status(profileId, accountId, state, clock().coerceAtLeast(0L), message)
        val json = JSONObject()
            .put("profileId", status.profileId)
            .put("accountId", status.accountId)
            .put("state", status.state.name)
            .put("updatedAtMs", status.updatedAtMs)
            .put("message", status.message)
            .toString()
        return preferences.edit().putString(key(profileId), json).commit()
    }

    @Synchronized
    fun clear(profileId: String): Boolean =
        preferences.edit().remove(key(profileId)).commit()

    companion object {
        const val PREFERENCES_NAME = "cloud_profile_sync_status_v1"
        private const val KEY_PREFIX = "profile:"
        private const val MAX_MESSAGE_LENGTH = 240
    }
}

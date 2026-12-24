package com.landsofjail.assistant.data

import android.content.SharedPreferences
import org.json.JSONObject

internal fun rethrowFatalOwnershipFailure(error: Throwable) {
    if (error is VirtualMachineError || error is ThreadDeath || error is LinkageError) throw error
}

/**
 * Durable local ownership markers. Missing markers are intentionally interpreted
 * as legacy/unclaimed when local profile data already exists.
 */
class ProfileOwnershipStore(private val preferences: SharedPreferences) {
    @Synchronized
    fun read(): ProfileOwnershipRegistry {
        if (!preferences.contains(KEY)) return ProfileOwnershipRegistry()
        return runCatching {
            val raw = preferences.getString(KEY, null)
                ?: error("Missing ownership registry.")
            val json = JSONObject(raw)
            require(json.length() <= MAX_PROFILES) { "Too many ownership markers." }
            val markers = linkedMapOf<String, String>()
            val keys = json.keys()
            while (keys.hasNext()) {
                val profileId = keys.next()
                val marker = json.opt(profileId) as? String
                    ?: error("Invalid ownership marker.")
                require(profileId.matches(PROFILE_ID))
                require(marker == ProfileOwnershipRegistry.GUEST_MARKER ||
                    marker.startsWith("account:"))
                markers[profileId] = marker
            }
            val registry = ProfileOwnershipRegistry(markers)
            require(markers.keys.all { profileId ->
                registry.ownerOf(profileId, hasLocalData = false) != PlayerProfileOwnership.Invalid
            }) { "Invalid ownership marker." }
            registry
        }.getOrElse { error ->
            rethrowFatalOwnershipFailure(error)
            ProfileOwnershipRegistry(corrupt = true)
        }
    }

    @Synchronized
    fun registerNewGuest(profileId: String): Boolean {
        val current = read()
        if (current.corrupt) return false
        val updated = runCatching { current.registerNewGuest(profileId) }.getOrElse { error ->
            rethrowFatalOwnershipFailure(error)
            null
        } ?: return false
        if (updated == current) return current.ownerOf(profileId) == PlayerProfileOwnership.Guest
        return persist(updated)
    }

    @Synchronized
    fun canSync(profileId: String, authenticatedUserId: String): Boolean =
        read().canSync(profileId, authenticatedUserId)

    @Synchronized
    fun writeTo(editor: SharedPreferences.Editor, registry: ProfileOwnershipRegistry): SharedPreferences.Editor {
        require(!registry.corrupt && registry.markers.size <= MAX_PROFILES) {
            "Invalid profile ownership registry."
        }
        require(registry.markers.all { (id, _) ->
            id.matches(PROFILE_ID) &&
                registry.ownerOf(id, hasLocalData = false) != PlayerProfileOwnership.Invalid
        }) { "Invalid profile ownership marker." }
        val json = JSONObject()
        registry.markers.toSortedMap().forEach { (profileId, marker) ->
            json.put(profileId, marker)
        }
        return editor.putString(KEY, json.toString())
    }

    /**
     * Adds a targeted ownership rollback to a larger SharedPreferences transaction.
     * It re-reads the current registry and changes only profileId, preserving every
     * unrelated marker that may have been added since the recovery snapshot.
     * marker=null removes only the target entry.
     */
    @Synchronized
    fun writeTargetMarkerTo(
        editor: SharedPreferences.Editor,
        profileId: String,
        marker: String?
    ): SharedPreferences.Editor {
        require(profileId.matches(PROFILE_ID)) { "Invalid local profile ID." }
        val current = read()
        require(!current.corrupt) { "Cannot restore ownership into a corrupt registry." }
        if (marker == null) {
            return writeTo(editor, current.copy(markers = current.markers - profileId))
        }
        val candidate = ProfileOwnershipRegistry(mapOf(profileId to marker))
        require(candidate.ownerOf(profileId, hasLocalData = false) != PlayerProfileOwnership.Invalid) {
            "Invalid ownership marker."
        }
        return writeTo(editor, current.copy(markers = current.markers + (profileId to marker)))
    }

    @Synchronized
    fun persist(registry: ProfileOwnershipRegistry): Boolean =
        runCatching { writeTo(preferences.edit(), registry).commit() }.getOrElse { error ->
            rethrowFatalOwnershipFailure(error)
            false
        }

    companion object {
        const val KEY = "player_profile_ownership_v1"
        private const val MAX_PROFILES = 100
        private val PROFILE_ID = Regex("[A-Za-z0-9_-]{8,80}")
    }
}

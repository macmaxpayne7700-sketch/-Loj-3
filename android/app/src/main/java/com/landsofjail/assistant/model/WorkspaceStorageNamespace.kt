package com.landsofjail.assistant.model

/**
 * Deterministic, owner-scoped names for player data stores.
 *
 * This policy deliberately does not read, move, or delete legacy preferences.
 * Callers must establish a verified owner before asking for a namespace.
 */
object WorkspaceStorageNamespace {
    private const val PREFIX = "loj_workspace_v2"

    private val playerKeys = setOf(
        "alliance_workspace",
        "analyses",
        "heroes",
        "resources",
        "current_power",
        "local_game_profiles_v1",
        "active_game_profile_v1"
    )

    enum class ProfileStore { OFFLINE_ROUTINE, DEVELOPMENT_TRACKER }

    fun preferencesFileName(owner: LocalProfileOwnership): String =
        "$PREFIX_${ownerToken(owner)}"

    fun playerKey(owner: LocalProfileOwnership, legacyKey: String): String {
        require(legacyKey in playerKeys) { "Unsupported player preference key." }
        return "${ownerToken(owner)}:$legacyKey"
    }

    fun profilePreferencesFileName(
        owner: LocalProfileOwnership,
        profileId: String,
        store: ProfileStore
    ): String {
        require(profileId.isNotBlank() && profileId == profileId.trim() && profileId.length <= 128) {
            "Invalid local profile ID."
        }
        val encodedId = profileId.toByteArray(Charsets.UTF_8)
            .joinToString("") { byte -> "%02x".format(byte.toInt() and 0xff) }
        val storeName = when (store) {
            ProfileStore.OFFLINE_ROUTINE -> "routine"
            ProfileStore.DEVELOPMENT_TRACKER -> "development"
        }
        return "${PREFIX}_${ownerToken(owner)}_${storeName}_$encodedId"
    }

    private fun ownerToken(owner: LocalProfileOwnership): String = when (owner) {
        LocalProfileOwnership.Guest -> "guest"
        is LocalProfileOwnership.Account -> {
            val marker = LocalProfileOwnershipPolicy.accountMarker(owner.userId)
                ?: throw IllegalArgumentException("Invalid account UUID.")
            marker.removePrefix("account:")
        }
        LocalProfileOwnership.UnclaimedLegacy,
        LocalProfileOwnership.Invalid -> throw IllegalArgumentException(
            "Unclaimed or invalid legacy data cannot receive an owner namespace."
        )
    }
}

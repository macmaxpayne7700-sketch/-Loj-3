package com.landsofjail.assistant.data

/**
 * Pins a multi-profile cloud operation to the account that initiated it.
 * A refreshed token may change, but a different account must stop the batch.
 */
internal data class CloudProfileBatchIdentity(val userId: String) {
    init {
        require(userId.isNotBlank() && userId == userId.trim() && userId.none(::isControlCharacter)) { "Aucun compte Supabase actif." }
    }

    fun requireSameAccount(activeUserId: String) {
        require(activeUserId.isNotBlank() && activeUserId == activeUserId.trim() && activeUserId.none(::isControlCharacter) && activeUserId == userId) {
            "Le compte Supabase a changé pendant la sauvegarde. Le reste de l'envoi est interrompu."
        }
    }
    private fun isControlCharacter(value: Char): Boolean =
        value <= 0x1F.toChar() || value == 0x7F.toChar()
}

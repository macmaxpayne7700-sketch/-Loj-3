package com.landsofjail.assistant.data

/**
 * Pins a multi-profile cloud operation to the account that initiated it.
 * A refreshed token may change, but a different account must stop the batch.
 */
internal data class CloudProfileBatchIdentity(val userId: String) {
    init {
        require(isValidSupabaseUserId(userId)) { "Aucun compte Supabase actif valide." }
    }

    fun requireSameAccount(activeUserId: String) {
        require(isValidSupabaseUserId(activeUserId) && activeUserId == userId) {
            "Le compte Supabase a changé pendant la sauvegarde. Le reste de l'envoi est interrompu."
        }
    }
}

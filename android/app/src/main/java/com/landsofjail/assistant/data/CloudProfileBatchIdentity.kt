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

/**
 * A sync may create a cloud row only when no prior revision was observed.
 * Existing rows must still match the last revision acknowledged locally.
 */
internal fun requireMatchingCloudRevision(expected: String?, actual: String?) {
    require(expected == actual) {
        "Conflit de sauvegarde : la version cloud a changé depuis la dernière synchronisation. Recharge-la avant de réessayer."
    }
}

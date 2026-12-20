package com.landsofjail.assistant.data

import com.landsofjail.assistant.model.SavedPlayerProfile
import com.landsofjail.assistant.model.ProgressionPlayerProfile

/**
 * Rejects structurally unreasonable cloud payloads before they enter Compose state.
 * The serialized byte limit is enforced by the caller; these caps also bound decoded
 * collection counts and nested analysis content.
 */
internal object CloudProfilePayloadValidator {
    fun validate(profile: SavedPlayerProfile): String? {
        if (profile.forticladLevel !in 0..10) return "Niveau Forticlad hors limites."
        if (profile.svsPreparationChecks.size != 5) return "Préparatifs SvS invalides."
        if (profile.analyses.size > 500) return "Trop d’analyses dans le profil cloud."
        if (profile.heroes.size > 100) return "Trop de héros dans le profil cloud."
        if (profile.robots.size > 100) return "Trop de robots dans le profil cloud."
        if (profile.resources.size > 100) return "Trop de ressources dans le profil cloud."
        if (profile.gorillaRuns.size > 2_000) return "Trop de rapports Gorilla dans le profil cloud."
        if (profile.eventRecords.size > 2_000) return "Trop d’événements dans le profil cloud."
        if (profile.forticladBuildings.size > 200 || profile.forticladLabProgress.size > 200) {
            return "Progression Forticlad trop volumineuse."
        }
        if (profile.analyses.any {
                it.ressources.size > 100 || it.heros.size > 100 ||
                    it.robots.size > 100 || it.champsIncertains.size > 100
            }
        ) return "Une analyse cloud contient trop d’éléments."
        return null
    }

    private const val MAX_IDENTIFIER_LENGTH = 160

    fun validateProgression(profile: ProgressionPlayerProfile): String? {
        if (profile.profileId.isBlank() || profile.profileId.length > 80) {
            return "Identifiant de progression invalide."
        }
        if (profile.updatedAtEpochMillis < 0L || profile.objectives.any { it.createdAtEpochMillis < 0L }) {
            return "Horodatage de progression invalide."
        }
        if (profile.forticladBuildingId.isBlank() || profile.forticladBuildingId.length > 100) {
            return "Bâtiment Forticlad invalide."
        }
        if (profile.forticladCurrentLevel < 0 || profile.forticladTargetLevel < 0 ||
            profile.forticladCompletedStages < 0
        ) return "Niveau ou étape Forticlad négatif."
        if (profile.forticladCurrentLevel !in 0..10 ||
            profile.forticladTargetLevel !in 0..10 ||
            profile.forticladCompletedStages !in 0..4
        ) return "Niveau ou étape Forticlad hors limites."
        if (profile.objectives.size > 500) return "Trop d’objectifs dans la progression cloud."
        if (profile.levels.size > 1_000) return "Trop de niveaux dans la progression cloud."
        if (profile.resourceStocks.size > 500) return "Trop de stocks dans la progression cloud."
        if (profile.calculatorObservations.size > 5_000) {
            return "Trop d’observations de calculateur dans la progression cloud."
        }
        if (profile.levels.any { it.updatedAtEpochMillis < 0L } ||
            profile.resourceStocks.any { it.updatedAtEpochMillis < 0L }
        ) return "Un horodatage de progression est négatif."
        if (profile.objectives.any { it.id.length > MAX_IDENTIFIER_LENGTH || it.targetId.length > MAX_IDENTIFIER_LENGTH } ||
            profile.levels.any { it.itemId.length > MAX_IDENTIFIER_LENGTH } ||
            profile.resourceStocks.any { it.resourceId.length > MAX_IDENTIFIER_LENGTH }
        ) return "Un identifiant de progression dépasse les limites autorisées."
        if (profile.calculatorObservations.any {
                it.fieldKey.length > 160 || it.value.length > 256 || it.updatedAtEpochMillis < 0L
            }
        ) return "Une observation du calculateur dépasse les limites autorisées."
        return null
    }
}

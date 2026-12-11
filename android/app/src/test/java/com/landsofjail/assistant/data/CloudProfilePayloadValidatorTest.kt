package com.landsofjail.assistant.data

import com.landsofjail.assistant.model.SavedPlayerProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CloudProfilePayloadValidatorTest {
    @Test
    fun acceptsDefaultProfilePayload() {
        assertNull(CloudProfilePayloadValidator.validate(SavedPlayerProfile(id = "profile_1234", name = "Main")))
    }

    @Test
    fun rejectsInvalidForticladLevel() {
        val profile = SavedPlayerProfile(id = "profile_1234", name = "Main", forticladLevel = 11)
        assertEquals("Niveau Forticlad hors limites.", CloudProfilePayloadValidator.validate(profile))
    }

    @Test
    fun rejectsUnexpectedSvsPreparationCount() {
        val profile = SavedPlayerProfile(
            id = "profile_1234",
            name = "Main",
            svsPreparationChecks = listOf(true, false)
        )
        assertEquals("Préparatifs SvS invalides.", CloudProfilePayloadValidator.validate(profile))
    }

    @Test
    fun rejectsExcessiveHeroCollection() {
        val profile = SavedPlayerProfile(
            id = "profile_1234",
            name = "Main",
            heroes = List(101) { index ->
                com.landsofjail.assistant.model.HeroRecord(
                    nom = "Hero $index",
                    niveauTexte = "1"
                )
            }
        )
        assertEquals("Trop de héros dans le profil cloud.", CloudProfilePayloadValidator.validate(profile))
    }
}

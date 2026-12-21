package com.landsofjail.assistant.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HeroRosterMergeTest {
    @Test
    fun uncertainCaptureCannotReplacePreviouslyReviewedHero() {
        val reviewed = HeroRecord(
            nom = "Élodie",
            niveau = 80,
            niveauTexte = "80",
            rarete = "Légendaire",
            etoiles = "5",
            puissanceHero = "1.2M",
            competences = listOf(HeroSkill("Tir précis", "5", incertain = false)),
            incertain = false
        )
        val uncertain = HeroRecord(
            nom = "Elodie",
            niveau = null,
            niveauTexte = "",
            competences = emptyList(),
            incertain = true,
            raisonIncertitude = "OCR incomplet"
        )

        val merged = mergeHeroRecords(listOf(reviewed), listOf(uncertain))

        assertEquals(1, merged.size)
        assertEquals(reviewed, merged.single())
    }

    @Test
    fun confirmedCaptureEnrichesHeroWithoutErasingOmittedFields() {
        val existing = HeroRecord(
            nom = "Hero A",
            niveau = 70,
            niveauTexte = "70",
            rarete = "Epic",
            competences = listOf(HeroSkill("Skill 1", "4"))
        )
        val captured = HeroRecord(
            nom = "hero-a",
            niveau = 75,
            niveauTexte = "75",
            competences = listOf(HeroSkill("Skill 2", "3")),
            incertain = false
        )

        val merged = mergeHeroRecords(listOf(existing), listOf(captured)).single()

        assertEquals(75, merged.niveau)
        assertEquals("Epic", merged.rarete)
        assertEquals(setOf("Skill 1", "Skill 2"), merged.competences.map { it.nom }.toSet())
        assertFalse(merged.incertain)
    }

    @Test
    fun heroAliasesWithAccentsAndPunctuationDoNotCreateDuplicates() {
        val merged = mergeHeroRecords(
            listOf(HeroRecord("Élodie!", niveauTexte = "50")),
            listOf(HeroRecord("elodie", niveauTexte = "51"))
        )
        assertEquals(1, merged.size)
        assertEquals("51", merged.single().niveauTexte)
        assertTrue(canonicalHeroIdentity("Élodie!") == canonicalHeroIdentity("elodie"))
    }
    @Test
    fun ryuichiAndRyuichiItoAreOneHeroAndKeepReviewedData() {
        val reviewed = HeroRecord(
            nom = "Ryuichi",
            niveau = 80,
            niveauTexte = "80",
            etoiles = "5",
            puissanceHero = "1.2M",
            incertain = false
        )
        val importedAlias = HeroRecord(
            nom = "Ryuichi Ito",
            niveau = null,
            niveauTexte = "",
            incertain = true,
            raisonIncertitude = "OCR incomplet"
        )

        val merged = mergeHeroRecords(listOf(reviewed), listOf(importedAlias))

        assertEquals(1, merged.size)
        assertEquals(reviewed, merged.single())
        assertEquals("ryuichi", canonicalHeroIdentity("Ryuichi Ito"))
        assertEquals(canonicalHeroIdentity("Ryuichi"), canonicalHeroIdentity("Ryuichi Ito"))
    }

}

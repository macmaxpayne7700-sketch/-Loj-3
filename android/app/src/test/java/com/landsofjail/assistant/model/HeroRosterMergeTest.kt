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
        assertEquals(reviewed.niveau, merged.single().niveau)
        assertEquals(reviewed.niveauTexte, merged.single().niveauTexte)
        assertEquals(reviewed.rarete, merged.single().rarete)
        assertEquals(reviewed.etoiles, merged.single().etoiles)
        assertEquals(reviewed.puissanceHero, merged.single().puissanceHero)
        assertEquals(FieldProvenance.LEGACY_TRUSTED, merged.single().niveauProvenance)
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
    fun uncertainCaptureCannotOverwriteExistingFieldsButCanFillMissingOnes() {
        val saved = HeroRecord(
            nom = "Ada",
            niveau = 80,
            niveauTexte = "80",
            puissanceHero = "1.2M",
            incertain = true,
            raisonIncertitude = "Rareté à vérifier"
        )
        val incoming = HeroRecord(
            nom = "Ada",
            niveau = 30,
            niveauTexte = "30",
            puissanceHero = "500K",
            rarete = "Legendary",
            incertain = true,
            raisonIncertitude = "OCR partiel"
        )

        val merged = mergeHeroRecords(listOf(saved), listOf(incoming)).single()

        assertEquals(80, merged.niveau)
        assertEquals("80", merged.niveauTexte)
        assertEquals("1.2M", merged.puissanceHero)
        assertEquals("Legendary", merged.rarete)
        assertTrue(merged.incertain)
    }

    @Test
    fun uncertainCaptureCanAddNewSkillWithoutReplacingReviewedSkill() {
        val saved = HeroRecord(
            nom = "Ada",
            niveau = 80,
            niveauTexte = "80",
            competences = listOf(HeroSkill("War", "10"))
        )
        val incoming = HeroRecord(
            nom = "Ada",
            niveau = null,
            niveauTexte = "",
            competences = listOf(
                HeroSkill("War", "3", incertain = true, raisonIncertitude = "OCR ambigu"),
                HeroSkill("Support", "2", incertain = true)
            ),
            incertain = true,
            raisonIncertitude = "OCR partiel"
        )

        val merged = mergeHeroRecords(listOf(saved), listOf(incoming)).single()

        assertEquals(80, merged.niveau)
        assertEquals("10", merged.competences.first { it.nom == "War" }.niveau)
        assertEquals("2", merged.competences.first { it.nom == "Support" }.niveau)
        assertTrue(merged.competences.first { it.nom == "Support" }.incertain)
        assertTrue(merged.incertain)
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
        assertEquals(reviewed.niveau, merged.single().niveau)
        assertEquals(reviewed.etoiles, merged.single().etoiles)
        assertEquals(reviewed.puissanceHero, merged.single().puissanceHero)
        assertEquals("ryuichi", canonicalHeroIdentity("Ryuichi Ito"))
        assertEquals(canonicalHeroIdentity("Ryuichi"), canonicalHeroIdentity("Ryuichi Ito"))
    }


    @Test
    fun heroFieldsMergeIndependentlyByProvenance() {
        val saved = HeroRecord(
            nom = "Ada",
            niveau = 80,
            niveauTexte = "80",
            niveauProvenance = FieldProvenance.MANUAL_CONFIRMED,
            etoiles = "4",
            etoilesProvenance = FieldProvenance.OCR_UNVERIFIED,
            incertain = true
        )
        val incoming = HeroRecord(
            nom = "Ada",
            niveau = 30,
            niveauTexte = "30",
            niveauProvenance = FieldProvenance.SERVER_UNVERIFIED,
            rarete = "Legendary",
            rareteProvenance = FieldProvenance.SERVER_UNVERIFIED,
            etoiles = "5",
            etoilesProvenance = FieldProvenance.OCR_UNVERIFIED,
            incertain = true
        )

        val merged = mergeHeroRecords(listOf(saved), listOf(incoming)).single()

        assertEquals(80, merged.niveau)
        assertEquals("80", merged.niveauTexte)
        assertEquals(FieldProvenance.MANUAL_CONFIRMED, merged.niveauProvenance)
        assertEquals("Legendary", merged.rarete)
        assertEquals(FieldProvenance.SERVER_UNVERIFIED, merged.rareteProvenance)
        assertEquals("4", merged.etoiles)
        assertEquals(FieldProvenance.OCR_UNVERIFIED, merged.etoilesProvenance)
    }

    @Test
    fun confirmedHeroSkillCannotBeReplacedByUnverifiedSkill() {
        val saved = HeroRecord(
            nom = "Ada",
            niveau = 80,
            niveauTexte = "80",
            niveauProvenance = FieldProvenance.MANUAL_CONFIRMED,
            competences = listOf(
                HeroSkill("War", "10", niveauProvenance = FieldProvenance.MANUAL_CONFIRMED)
            )
        )
        val incoming = HeroRecord(
            nom = "Ada",
            niveau = 80,
            niveauTexte = "80",
            niveauProvenance = FieldProvenance.SERVER_UNVERIFIED,
            competences = listOf(
                HeroSkill("War", "3", incertain = true, niveauProvenance = FieldProvenance.OCR_UNVERIFIED)
            ),
            incertain = true
        )

        val merged = mergeHeroRecords(listOf(saved), listOf(incoming)).single()
        val skill = merged.competences.single()

        assertEquals("10", skill.niveau)
        assertEquals(FieldProvenance.MANUAL_CONFIRMED, skill.niveauProvenance)
        assertFalse(skill.incertain)
    }

    @Test
    fun coachUsesConfirmedHeroLevelAndSkillsWithoutRequiringOptionalStats() {
        val hero = HeroRecord(
            nom = "Ada",
            niveau = 80,
            niveauTexte = "80",
            niveauProvenance = FieldProvenance.MANUAL_CONFIRMED,
            rarete = "Legendary",
            rareteProvenance = FieldProvenance.OCR_UNVERIFIED,
            competences = listOf(
                HeroSkill("War", "10", niveauProvenance = FieldProvenance.MANUAL_CONFIRMED)
            ),
            incertain = true
        )

        assertEquals(listOf(hero), trustedHeroesForTacticalAdvice(listOf(hero)))
    }

}

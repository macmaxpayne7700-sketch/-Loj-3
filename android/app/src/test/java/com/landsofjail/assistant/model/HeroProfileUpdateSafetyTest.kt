package com.landsofjail.assistant.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HeroProfileUpdateSafetyTest {
    @Test
    fun editingOneHeroDoesNotOverwriteAnotherHeroWithTheSameName() {
        val first = HeroRecord(nom = "Ada", niveau = 10, niveauTexte = "Niv. 10")
        val second = HeroRecord(nom = "Ada", niveau = 20, niveauTexte = "Niv. 20")
        val updated = first.copy(niveau = 11, niveauTexte = "Niv. 11")

        val result = updateHeroAtIndex(listOf(first, second), 0, first, updated)

        requireNotNull(result)
        assertEquals(updated, result[0])
        assertEquals(second, result[1])
    }

    @Test
    fun staleHeroSnapshotCannotOverwriteAChangedRosterRow() {
        val original = HeroRecord(nom = "Ada", niveauTexte = "Niv. 10")
        val changed = original.copy(niveau = 12, niveauTexte = "Niv. 12")
        val attempted = original.copy(niveau = 13, niveauTexte = "Niv. 13")

        assertNull(updateHeroAtIndex(listOf(changed), 0, original, attempted))
    }

    @Test
    fun partialManualEditPreservesHeroAndSkillUncertainty() {
        val skill = HeroSkill(
            nom = "War skill",
            niveau = "Unknown",
            incertain = true,
            raisonIncertitude = "OCR level not readable"
        )
        val original = HeroRecord(
            nom = "Ada",
            niveauTexte = "Niv. 10",
            incertain = true,
            raisonIncertitude = "Power and role need review",
            competences = listOf(skill)
        )
        val edited = original.copy(roleHero = "DPS")

        val result = applyManualHeroEdit(original, edited, confirmAllData = false)

        assertTrue(result.incertain)
        assertEquals(original.raisonIncertitude, result.raisonIncertitude)
        assertEquals(skill, result.competences.single())
        assertEquals("DPS", result.roleHero)
    }

    @Test
    fun explicitFullReviewClearsHeroAndSkillUncertainty() {
        val original = HeroRecord(
            nom = "Ada",
            niveau = 10,
            niveauTexte = "Niv. 10",
            incertain = true,
            raisonIncertitude = "Needs review",
            competences = listOf(HeroSkill("War skill", "10", incertain = true))
        )

        val result = applyManualHeroEdit(original, original.copy(roleHero = "DPS"), confirmAllData = true)

        assertFalse(result.incertain)
        assertNull(result.raisonIncertitude)
        assertFalse(result.competences.single().incertain)
        assertNull(result.competences.single().raisonIncertitude)
    }

    @Test
    fun fullReviewCannotClearHeroUncertaintyWhenLevelIsMissing() {
        val original = HeroRecord(
            nom = "Ada",
            niveau = null,
            niveauTexte = "Inconnu",
            incertain = true,
            competences = listOf(HeroSkill("War skill", "10", incertain = true))
        )

        val result = applyManualHeroEdit(original, original, confirmAllData = true)

        assertTrue(result.incertain)
        assertEquals("Niveau du héros non confirmé", result.raisonIncertitude)
        assertTrue(result.competences.single().incertain)
    }

    @Test
    fun fullReviewCannotClearUncertaintyWhenSkillLevelIsUnknown() {
        val original = HeroRecord(
            nom = "Ada",
            niveau = 10,
            niveauTexte = "Niv. 10",
            incertain = true,
            competences = listOf(HeroSkill("War skill", "Unknown", incertain = true))
        )

        val result = applyManualHeroEdit(original, original, confirmAllData = true)

        assertTrue(result.incertain)
        assertEquals("Compétence du héros à vérifier", result.raisonIncertitude)
        assertTrue(result.competences.single().incertain)
        assertEquals("Niveau de compétence non confirmé", result.competences.single().raisonIncertitude)
    }

    @Test
    fun newlyAddedHeroSkillRemainsUncertainUntilFullReview() {
        val previous = HeroRecord(nom = "Ada", niveauTexte = "Niv. 10")
        val edited = previous.copy(
            competences = listOf(HeroSkill("New skill", "1"))
        )

        val result = applyManualHeroEdit(previous, edited, confirmAllData = false)

        assertTrue(result.competences.single().incertain)
        assertEquals(
            "Compétence nouvelle ou modifiée sans revue complète",
            result.competences.single().raisonIncertitude
        )
    }

    @Test
    fun changedHeroSkillBecomesUncertainButUnchangedConfirmedSkillStaysConfirmed() {
        val previous = HeroRecord(
            nom = "Ada",
            niveauTexte = "Niv. 10",
            competences = listOf(
                HeroSkill("War skill", "10"),
                HeroSkill("Support skill", "5")
            )
        )
        val edited = previous.copy(
            competences = listOf(
                HeroSkill("War skill", "9"),
                HeroSkill("Support skill", "5")
            )
        )

        val result = applyManualHeroEdit(previous, edited, confirmAllData = false)

        assertTrue(result.competences.first().incertain)
        assertTrue(!result.competences.last().incertain)
    }

    @Test
    fun screenshotReviewDoesNotConfirmHeroWithMissingLevel() {
        val reviewed = preserveHeroReviewUncertainty(
            HeroRecord(nom = "Ada", niveau = null, niveauTexte = "Inconnu")
        )
        assertTrue(reviewed.incertain)
        assertEquals("Niveau du héros non confirmé", reviewed.raisonIncertitude)
    }

    @Test
    fun screenshotReviewKeepsHeroUncertainWhenSkillLevelIsMissing() {
        val reviewed = preserveHeroReviewUncertainty(
            HeroRecord(
                nom = "Ada",
                niveau = 80,
                niveauTexte = "80",
                competences = listOf(HeroSkill("War skill", "Unknown"))
            )
        )
        assertTrue(reviewed.incertain)
        assertTrue(reviewed.competences.single().incertain)
        assertEquals("Compétence du héros à vérifier", reviewed.raisonIncertitude)
    }

    @Test
    fun screenshotReviewPreservesSkillUncertaintyEvenWhenLevelIsPresent() {
        val reviewed = preserveHeroReviewUncertainty(
            HeroRecord(
                nom = "Ada",
                niveau = 80,
                niveauTexte = "80",
                competences = listOf(
                    HeroSkill("War skill", "10", incertain = true, raisonIncertitude = "OCR peu fiable")
                )
            )
        )
        assertTrue(reviewed.incertain)
        assertTrue(reviewed.competences.single().incertain)
        assertEquals("OCR peu fiable", reviewed.raisonIncertitude)
        assertEquals("OCR peu fiable", reviewed.competences.single().raisonIncertitude)
    }

    @Test
    fun screenshotReviewPreservesHeroUncertaintyWhenAllVisibleValuesArePresent() {
        val reviewed = preserveHeroReviewUncertainty(
            HeroRecord(
                nom = "Ada",
                niveau = 80,
                niveauTexte = "80",
                incertain = true,
                raisonIncertitude = "Puissance OCR à vérifier",
                competences = listOf(HeroSkill("War skill", "10"))
            )
        )
        assertTrue(reviewed.incertain)
        assertEquals("Puissance OCR à vérifier", reviewed.raisonIncertitude)
    }

    @Test
    fun screenshotReviewKeepsCompleteTrustedHeroConfirmed() {
        val reviewed = preserveHeroReviewUncertainty(
            HeroRecord(
                nom = "Ada",
                niveau = 80,
                niveauTexte = "80",
                competences = listOf(HeroSkill("War skill", "10"))
            )
        )
        assertFalse(reviewed.incertain)
        assertFalse(reviewed.competences.single().incertain)
        assertNull(reviewed.raisonIncertitude)
    }

    @Test
    fun invalidHeroIndexIsRejectedWithoutChangingTheRoster() {
        val hero = HeroRecord(nom = "Ada", niveauTexte = "Niv. 10")
        assertNull(updateHeroAtIndex(listOf(hero), 1, hero, hero.copy(niveau = 11)))
        assertNull(updateHeroAtIndex(listOf(hero), -1, hero, hero.copy(niveau = 11)))
        assertEquals(hero, listOf(hero).single())
    }

    @Test
    fun manualHeroEditorConfirmsOnlyCheckedFieldsAndSkills() {
        val previous = HeroRecord(
            nom = "Ada",
            niveau = 80,
            niveauTexte = "80",
            etoiles = "4",
            roleHero = "DPS",
            incertain = true,
            competences = listOf(HeroSkill("War skill", "10", incertain = true))
        )
        val updated = previous.copy(roleHero = "Support")
        val result = applyManualHeroEdit(
            previous = previous,
            updated = updated,
            confirmAllData = false,
            confirmedFields = setOf("level"),
            confirmedSkillNames = setOf(canonicalHeroIdentity("War skill"))
        )

        assertEquals(FieldProvenance.MANUAL_CONFIRMED, result.niveauProvenance)
        assertEquals(FieldProvenance.LEGACY_UNVERIFIED, result.etoilesProvenance)
        assertEquals(FieldProvenance.LEGACY_UNVERIFIED, result.roleProvenance)
        assertEquals(FieldProvenance.MANUAL_CONFIRMED, result.competences.single().niveauProvenance)
    }

    @Test
    fun manualHeroEditorCannotConfirmMissingValues() {
        val previous = HeroRecord(nom = "Ada", niveauTexte = "Inconnu", incertain = true)
        val result = applyManualHeroEdit(
            previous = previous,
            updated = previous,
            confirmAllData = false,
            confirmedFields = setOf("level", "stars", "power", "role")
        )

        assertEquals(FieldProvenance.UNKNOWN, result.niveauProvenance)
        assertEquals(FieldProvenance.UNKNOWN, result.etoilesProvenance)
        assertEquals(FieldProvenance.UNKNOWN, result.puissanceProvenance)
        assertEquals(FieldProvenance.UNKNOWN, result.roleProvenance)
    }

}

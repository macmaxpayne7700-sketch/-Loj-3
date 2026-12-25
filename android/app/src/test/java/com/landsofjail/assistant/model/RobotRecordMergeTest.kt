package com.landsofjail.assistant.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RobotRecordMergeTest {
    @Test
    fun robotSkillInputAcceptsAsciiAndFullWidthColons() {
        val skills = parseRobotSkillInputLines(
            "War: 10\n技能：3\nスキル",
            unknownLevel = "Unknown"
        )

        assertEquals(3, skills.size)
        assertEquals(RobotSkill("War", "10"), skills[0])
        assertEquals(RobotSkill("技能", "3"), skills[1])
        assertEquals(RobotSkill("スキル", "Unknown"), skills[2])
    }

    @Test
    fun newCaptureDoesNotOverwriteTrustedManualValues() {
        val saved = RobotRecord(
            nom = "Phantom Cat",
            niveau = "90",
            puissance = "125000",
            rarete = "Legendary",
            competences = listOf(RobotSkill("War", "10"))
        )
        val fresh = RobotRecord(
            nom = "Phantom Cat",
            niveau = "30",
            puissance = "80000",
            rarete = "Epic",
            competences = listOf(RobotSkill("War", "3"))
        )

        val merged = mergeRobotRecords(listOf(saved), listOf(fresh)).single()

        assertEquals("90", merged.niveau)
        assertEquals("125000", merged.puissance)
        assertEquals("Legendary", merged.rarete)
        assertEquals("10", merged.competences.single().niveau)
        assertFalse(merged.incertain)
    }

    @Test
    fun reliableCaptureFillsFieldsMissingFromExistingRecord() {
        val saved = RobotRecord(nom = "Ranger", niveau = "60")
        val fresh = RobotRecord(nom = "Ranger", niveau = "60", rarete = "Epic", puissance = "80000")

        val merged = mergeRobotRecords(listOf(saved), listOf(fresh)).single()

        assertEquals("60", merged.niveau)
        assertEquals("Epic", merged.rarete)
        assertEquals("80000", merged.puissance)
        assertFalse(merged.incertain)
    }

    @Test
    fun uncertainCaptureCannotReplaceExistingRobotFieldsButCanFillMissingFields() {
        val saved = RobotRecord(
            nom = "Ranger",
            niveau = "60",
            puissance = "80000",
            incertain = true,
            raisonIncertitude = "Rareté OCR à vérifier"
        )
        val fresh = RobotRecord(
            nom = "Ranger",
            niveau = "20",
            puissance = "30000",
            rarete = "Legendary",
            incertain = true,
            raisonIncertitude = "Capture partielle"
        )

        val merged = mergeRobotRecords(listOf(saved), listOf(fresh)).single()

        assertEquals("60", merged.niveau)
        assertEquals("80000", merged.puissance)
        assertEquals("Legendary", merged.rarete)
        assertTrue(merged.incertain)
    }

    @Test
    fun trustedCaptureCanReplacePreviouslyUncertainRobotValues() {
        val saved = RobotRecord(
            nom = "Ranger",
            niveau = "6O",
            puissance = "8O000",
            incertain = true,
            raisonIncertitude = "OCR ambigu"
        )
        val fresh = RobotRecord(
            nom = "Ranger",
            niveau = "60",
            puissance = "80000",
            rarete = "Epic"
        )

        val merged = mergeRobotRecords(listOf(saved), listOf(fresh)).single()

        assertEquals("60", merged.niveau)
        assertEquals("80000", merged.puissance)
        assertEquals("Epic", merged.rarete)
        assertFalse(merged.incertain)
    }

    @Test
    fun knownRobotAliasesDoNotCreateDuplicateRecords() {
        val saved = RobotRecord(nom = "Hercules α", niveau = "75", puissance = "150000")
        val fresh = RobotRecord(nom = "Hercules Alpha", rarete = "Legendary")

        val merged = mergeRobotRecords(listOf(saved), listOf(fresh))

        assertEquals(1, merged.size)
        assertEquals("Hercules α", merged.single().nom)
        assertEquals("75", merged.single().niveau)
        assertEquals("Legendary", merged.single().rarete)
    }

    @Test
    fun translatedRobotAliasDoesNotCreateDuplicateRecord() {
        val saved = RobotRecord(nom = "Phantom Cat", niveau = "90")
        val fresh = RobotRecord(nom = "Chat Fantôme", rarete = "Legendary")

        val merged = mergeRobotRecords(listOf(saved), listOf(fresh))

        assertEquals(1, merged.size)
        assertEquals("Phantom Cat", merged.single().nom)
        assertEquals("Legendary", merged.single().rarete)
    }

    @Test
    fun reliableSkillIsPreservedAndNewSkillIsAdded() {
        val saved = RobotRecord(
            nom = "Dauntless",
            competences = listOf(RobotSkill("War", "10"))
        )
        val fresh = RobotRecord(
            nom = "Dauntless",
            competences = listOf(RobotSkill("War", "3"), RobotSkill("Pilot", "8"))
        )

        val skills = mergeRobotRecords(listOf(saved), listOf(fresh)).single().competences

        assertEquals(2, skills.size)
        assertEquals("10", skills.first { it.nom == "War" }.niveau)
        assertEquals("8", skills.first { it.nom == "Pilot" }.niveau)
    }

    @Test
    fun reliableCaptureCanReplaceAnUncertainOcrValue() {
        val saved = RobotRecord(nom = "Yokozuna", niveau = "3O", incertain = true, raisonIncertitude = "OCR ambigu")
        val fresh = RobotRecord(nom = "Yokozuna", niveau = "30")

        val merged = mergeRobotRecords(listOf(saved), listOf(fresh)).single()

        assertEquals("30", merged.niveau)
        assertFalse(merged.incertain)
        assertTrue(merged.raisonIncertitude == null)
    }

    @Test
    fun blankNamesAreIgnoredAndInputListsAreNotMutated() {
        val saved = listOf(RobotRecord(nom = "Ranger", niveau = "60"))
        val fresh = listOf(RobotRecord(nom = "   "), RobotRecord(nom = "Pluto"))

        val merged = mergeRobotRecords(saved, fresh)

        assertEquals(listOf("Pluto", "Ranger"), merged.map { it.nom })
        assertEquals(1, saved.size)
        assertTrue(saved.single().niveau == "60")
    }

    @Test
    fun valiantAndScorpioRemainDistinctRobotIdentities() {
        val merged = mergeRobotRecords(
            existing = listOf(
                RobotRecord(nom = "Valiant", niveau = "60"),
                RobotRecord(nom = "Scorpio", niveau = "40")
            ),
            incoming = listOf(
                RobotRecord(nom = " VALIANT ", rarete = "Legendary"),
                RobotRecord(nom = "SCORPIO", rarete = "Epic")
            )
        )

        assertEquals(2, merged.size)
        assertEquals("60", merged.single { it.nom == "Valiant" }.niveau)
        assertEquals("Legendary", merged.single { it.nom == "Valiant" }.rarete)
        assertEquals("40", merged.single { it.nom == "Scorpio" }.niveau)
        assertEquals("Epic", merged.single { it.nom == "Scorpio" }.rarete)
    }

    @Test
    fun distinctUnknownRobotNamesAreNotCollapsedIntoOneIdentity() {
        val merged = mergeRobotRecords(
            existing = listOf(RobotRecord(nom = "Pluto", niveau = "30")),
            incoming = listOf(RobotRecord(nom = "Pluto Prime", niveau = "20"))
        )

        assertEquals(2, merged.size)
        assertEquals(setOf("Pluto", "Pluto Prime"), merged.map { it.nom }.toSet())
    }

    @Test
    fun canonicalIdentityNormalizesUnicodeAccentsCaseAndPunctuation() {
        assertEquals(
            canonicalRobotIdentity("Phantom Cat"),
            canonicalRobotIdentity("  PHANTOM-CAT  ")
        )
        assertEquals(
            canonicalRobotIdentity("Chat Fantôme"),
            canonicalRobotIdentity("CHAT FANTOME")
        )
    }

    @Test
    fun partialManualEditPreservesUncertaintyForUnreviewedRobotAndSkillData() {
        val previous = RobotRecord(
            nom = "Ranger",
            niveau = "6O",
            puissance = "80000",
            incertain = true,
            raisonIncertitude = "Niveau OCR ambigu",
            competences = listOf(
                RobotSkill(
                    nom = "War",
                    niveau = "1O",
                    incertain = true,
                    raisonIncertitude = "Niveau de compétence ambigu"
                )
            )
        )

        val edited = applyManualRobotEdit(
            previous = previous,
            name = "Ranger Prime",
            level = "6O",
            power = "80000",
            rarity = null,
            skills = listOf(RobotSkill(nom = "War", niveau = "1O")),
            confirmAllData = false
        )

        assertTrue(edited.incertain)
        assertEquals("Niveau OCR ambigu", edited.raisonIncertitude)
        assertTrue(edited.competences.single().incertain)
        assertEquals("Niveau de compétence ambigu", edited.competences.single().raisonIncertitude)
    }

    @Test
    fun explicitManualConfirmationClearsRobotAndSkillUncertainty() {
        val previous = RobotRecord(
            nom = "Ranger",
            niveau = "6O",
            incertain = true,
            raisonIncertitude = "OCR ambigu",
            competences = listOf(RobotSkill("War", "1O", incertain = true, raisonIncertitude = "OCR ambigu"))
        )

        val edited = applyManualRobotEdit(
            previous = previous,
            name = "Ranger",
            level = "60",
            power = "80000",
            rarity = "Epic",
            skills = listOf(RobotSkill(nom = "War", niveau = "10")),
            confirmAllData = true
        )

        assertFalse(edited.incertain)
        assertEquals(null, edited.raisonIncertitude)
        assertFalse(edited.competences.single().incertain)
        assertEquals(null, edited.competences.single().raisonIncertitude)
    }

    @Test
    fun screenshotReviewPreservesRobotAndSkillUncertaintyIndependently() {
        val robot = RobotRecord(
            nom = "Ranger",
            niveau = "60",
            puissance = "80000",
            rarete = "Epic",
            incertain = true,
            raisonIncertitude = "Rareté OCR ambiguë",
            competences = listOf(
                RobotSkill(
                    nom = "War",
                    niveau = "10",
                    incertain = true,
                    raisonIncertitude = "Niveau de compétence ambigu"
                )
            )
        )

        val reviewed = preserveRobotReviewUncertainty(robot)

        assertTrue(reviewed.incertain)
        assertEquals("Rareté OCR ambiguë", reviewed.raisonIncertitude)
        assertTrue(reviewed.competences.single().incertain)
        assertEquals("Niveau de compétence ambigu", reviewed.competences.single().raisonIncertitude)
    }

    @Test
    fun screenshotReviewMarksMissingLevelOrSkillAsUncertain() {
        val missingLevel = preserveRobotReviewUncertainty(RobotRecord(nom = "Ranger"))
        assertTrue(missingLevel.incertain)
        assertEquals("Niveau du robot non confirmé", missingLevel.raisonIncertitude)

        val missingSkill = preserveRobotReviewUncertainty(
            RobotRecord(nom = "Ranger", niveau = "60", competences = listOf(RobotSkill("War", "")))
        )
        assertTrue(missingSkill.incertain)
        assertEquals("Compétence du robot à vérifier", missingSkill.raisonIncertitude)
    }

    @Test
    fun screenshotReviewDoesNotInventUncertaintyForCompleteConfirmedRobot() {
        val reviewed = preserveRobotReviewUncertainty(
            RobotRecord(
                nom = "Ranger",
                niveau = "60",
                puissance = "80000",
                rarete = "Epic",
                competences = listOf(RobotSkill("War", "10"))
            )
        )
        assertFalse(reviewed.incertain)
        assertEquals(null, reviewed.raisonIncertitude)
    }

    @Test
    fun newlyAddedSkillRemainsUncertainUntilExplicitFullReview() {
        val edited = applyManualRobotEdit(
            previous = RobotRecord(nom = "Ranger", niveau = "60"),
            name = "Ranger",
            level = "60",
            power = null,
            rarity = null,
            skills = listOf(RobotSkill("New skill", "1")),
            confirmAllData = false
        )

        assertTrue(edited.incertain)
        assertTrue(edited.competences.single().incertain)
        assertEquals(
            "Compétence ajoutée sans vérification complète",
            edited.competences.single().raisonIncertitude
        )
    }

    @Test
    fun manuallyCreatedRobotStartsAsUserConfirmed() {
        val created = applyManualRobotEdit(
            previous = null,
            name = "New Robot",
            level = "20",
            power = null,
            rarity = null,
            skills = listOf(RobotSkill("War", "3")),
            confirmAllData = true
        )

        assertFalse(created.incertain)
        assertFalse(created.competences.single().incertain)
    }

    @Test
    fun explicitConfirmationCannotClearUncertaintyWhenRobotLevelIsMissing() {
        val edited = applyManualRobotEdit(
            previous = RobotRecord(nom = "Ranger", incertain = true, raisonIncertitude = "OCR ambigu"),
            name = "Ranger",
            level = " ",
            power = "80000",
            rarity = "Epic",
            skills = listOf(RobotSkill("War", "10")),
            confirmAllData = true
        )

        assertTrue(edited.incertain)
        assertEquals("Niveau du robot non confirmé", edited.raisonIncertitude)
        assertEquals(null, edited.niveau)
    }

    @Test
    fun explicitConfirmationCannotClearUncertaintyWhenSkillLevelIsUnknown() {
        val edited = applyManualRobotEdit(
            previous = RobotRecord(nom = "Ranger", niveau = "60", incertain = true),
            name = "Ranger",
            level = "60",
            power = null,
            rarity = null,
            skills = listOf(RobotSkill("War", "Unknown")),
            confirmAllData = true
        )

        assertTrue(edited.incertain)
        assertTrue(edited.competences.single().incertain)
        assertEquals("Niveau de compétence non confirmé", edited.competences.single().raisonIncertitude)
    }

    @Test
    fun partialEditOfTrustedRobotDoesNotDowngradeExistingConfirmedFields() {
        val previous = RobotRecord(
            nom = "Ranger",
            niveau = "60",
            puissance = "80000",
            rarete = "Epic",
            competences = listOf(RobotSkill("War", "10"))
        )

        val edited = applyManualRobotEdit(
            previous = previous,
            name = "Ranger",
            level = "61",
            power = "80000",
            rarity = "Epic",
            skills = listOf(RobotSkill("War", "10")),
            confirmAllData = false
        )

        assertFalse(edited.incertain)
        assertFalse(edited.competences.single().incertain)
        assertEquals("61", edited.niveau)
        assertEquals("10", edited.competences.single().niveau)
    }


    @Test
    fun robotFieldsMergeIndependentlyAndKeepTheirOwnProvenance() {
        val saved = RobotRecord(
            nom = "Ranger",
            niveau = "60",
            niveauProvenance = FieldProvenance.MANUAL_CONFIRMED,
            rarete = "Epic",
            rareteProvenance = FieldProvenance.OCR_UNVERIFIED,
            incertain = true
        )
        val incoming = RobotRecord(
            nom = "Ranger",
            niveau = "20",
            niveauProvenance = FieldProvenance.SERVER_UNVERIFIED,
            puissance = "80000",
            puissanceProvenance = FieldProvenance.SERVER_UNVERIFIED,
            rarete = "Legendary",
            rareteProvenance = FieldProvenance.SERVER_UNVERIFIED,
            incertain = true
        )

        val merged = mergeRobotRecords(listOf(saved), listOf(incoming)).single()

        assertEquals("60", merged.niveau)
        assertEquals(FieldProvenance.MANUAL_CONFIRMED, merged.niveauProvenance)
        assertEquals("80000", merged.puissance)
        assertEquals(FieldProvenance.SERVER_UNVERIFIED, merged.puissanceProvenance)
        assertEquals("Epic", merged.rarete)
        assertEquals(FieldProvenance.OCR_UNVERIFIED, merged.rareteProvenance)
    }

    @Test
    fun confirmedRobotSkillCannotBeReplacedByUnverifiedSkill() {
        val saved = RobotRecord(
            nom = "Ranger",
            niveau = "60",
            niveauProvenance = FieldProvenance.MANUAL_CONFIRMED,
            competences = listOf(
                RobotSkill("War", "10", niveauProvenance = FieldProvenance.MANUAL_CONFIRMED)
            )
        )
        val incoming = RobotRecord(
            nom = "Ranger",
            niveau = "60",
            niveauProvenance = FieldProvenance.SERVER_UNVERIFIED,
            competences = listOf(
                RobotSkill("War", "3", incertain = true, niveauProvenance = FieldProvenance.OCR_UNVERIFIED)
            ),
            incertain = true
        )

        val merged = mergeRobotRecords(listOf(saved), listOf(incoming)).single()
        val skill = merged.competences.single()

        assertEquals("10", skill.niveau)
        assertEquals(FieldProvenance.MANUAL_CONFIRMED, skill.niveauProvenance)
        assertFalse(skill.incertain)
    }

    @Test
    fun coachDoesNotRequireOptionalRobotPowerOrRarityToBeConfirmed() {
        val robot = RobotRecord(
            nom = "Ranger",
            niveau = "60",
            niveauProvenance = FieldProvenance.MANUAL_CONFIRMED,
            puissance = "80000",
            puissanceProvenance = FieldProvenance.OCR_UNVERIFIED,
            rarete = "Epic",
            rareteProvenance = FieldProvenance.SERVER_UNVERIFIED,
            competences = listOf(
                RobotSkill("War", "10", niveauProvenance = FieldProvenance.MANUAL_CONFIRMED)
            ),
            incertain = true
        )

        assertEquals(listOf(robot), trustedRobotsForTacticalAdvice(listOf(robot)))
    }


    @Test
    fun manualRobotEditorConfirmsOnlyCheckedFieldsAndSkills() {
        val previous = RobotRecord(
            nom = "Ranger",
            niveau = "60",
            puissance = "80000",
            rarete = "Epic",
            incertain = true,
            competences = listOf(RobotSkill("War", "10", incertain = true))
        )
        val result = applyManualRobotEdit(
            previous = previous,
            name = "Ranger",
            level = "60",
            power = "81000",
            rarity = "Epic",
            skills = listOf(RobotSkill("War", "10")),
            confirmAllData = false,
            confirmedFields = setOf("power"),
            confirmedSkillNames = setOf(canonicalRobotIdentity("War"))
        )

        assertEquals(FieldProvenance.LEGACY_UNVERIFIED, result.niveauProvenance)
        assertEquals(FieldProvenance.MANUAL_CONFIRMED, result.puissanceProvenance)
        assertEquals(FieldProvenance.LEGACY_UNVERIFIED, result.rareteProvenance)
        assertEquals(FieldProvenance.MANUAL_CONFIRMED, result.competences.single().niveauProvenance)
    }

    @Test
    fun manualRobotEditorCannotConfirmMissingLevelOrSkill() {
        val result = applyManualRobotEdit(
            previous = null,
            name = "Ranger",
            level = null,
            power = null,
            rarity = null,
            skills = listOf(RobotSkill("War", "Unknown")),
            confirmAllData = false,
            confirmedFields = setOf("level", "power", "rarity"),
            confirmedSkillNames = setOf(canonicalRobotIdentity("War"))
        )

        assertEquals(FieldProvenance.UNKNOWN, result.niveauProvenance)
        assertEquals(FieldProvenance.UNKNOWN, result.puissanceProvenance)
        assertEquals(FieldProvenance.UNKNOWN, result.rareteProvenance)
        assertEquals(FieldProvenance.UNKNOWN, result.competences.single().niveauProvenance)
    }

}

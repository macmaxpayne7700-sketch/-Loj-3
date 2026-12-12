package com.landsofjail.assistant.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RobotRecordMergeTest {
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

}

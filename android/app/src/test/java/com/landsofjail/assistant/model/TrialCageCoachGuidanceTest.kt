package com.landsofjail.assistant.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TrialCageCoachGuidanceTest {
    @Test
    fun everySupportedLanguageExplainsLeaderAndJoinerAsDifferentRoles() {
        AppLanguage.entries.forEach { language ->
            val guidance = AdviceMode.TRIAL_CAGE.briefFor(language).lowercase()
            assertTrue("Missing leader guidance for $language", guidance.contains("leader") || guidance.contains("chef") || guidance.contains("lider") || guidance.contains("队长") || guidance.contains("лидер") || guidance.contains("anführer"))
            assertTrue("Missing joiner guidance for $language", guidance.contains("joiner") || guidance.contains("participant") || guidance.contains("katılımcı") || guidance.contains("partecipante") || guidance.contains("участник") || guidance.contains("参与者") || guidance.contains("teilnehmer"))
            assertTrue("Missing first-skill / Rally Bonus check for $language", guidance.contains("rally bonus") || guidance.contains("集结加成"))
        }
    }

    @Test
    fun cageRatiosArePresentedAsCandidatesNotGuaranteedOptimum() {
        AppLanguage.entries.forEach { language ->
            val guidance = AdviceMode.TRIAL_CAGE.briefFor(language)
            val normalizedGuidance = guidance.lowercase()
            assertTrue("Missing mixed candidate ratio for $language", normalizedGuidance.contains("0/10/90"))
            assertTrue("Missing Ada candidate ratio for $language", normalizedGuidance.contains("1/9/90"))
            assertTrue("Missing all-shooter candidate ratio for $language", normalizedGuidance.contains("0/0/100"))
        }
    }

    @Test
    fun cageGuidanceNoLongerPrescribesUnverifiedFrontlineBacklineRule() {
        AppLanguage.entries.forEach { language ->
            val guidance = AdviceMode.TRIAL_CAGE.briefFor(language).lowercase()
            assertFalse("Outdated generic formation advice for $language", guidance.contains("frontline") || guidance.contains("backline"))
        }
    }
    @Test
    fun turmoilGuidanceSeparatesWaveTargetsAndMarksTroopRatioUnconfirmed() {
        AppLanguage.entries.forEach { language ->
            val guidance = AdviceMode.TURMOIL_SURGE.briefFor(language)
            val normalizedGuidance = guidance.lowercase()
            assertTrue("Missing player-target wave schedule for $language", guidance.contains("7/14/17"))
            assertTrue("Missing turret-target wave schedule for $language", guidance.contains("10/20"))
            assertTrue("Missing hero candidate for $language", normalizedGuidance.contains("minyeon"))
            assertTrue("Missing no-universal-ratio warning for $language", normalizedGuidance.contains("universel") || normalizedGuidance.contains("evrensel") || normalizedGuidance.contains("универсальн") || normalizedGuidance.contains("通用") || normalizedGuidance.contains("universal"))
        }
    }


    @Test
    fun cageGuidanceExplainsDamageScoringAndAdaEdwinRolesInEveryLanguage() {
        AppLanguage.entries.forEach { language ->
            val guidance = AdviceMode.TRIAL_CAGE.briefFor(language).lowercase()
            assertTrue("Missing damage-scoring distinction for $language",
                listOf("dégâts infligés", "verilen hasar", "нанесённый урон", "造成的伤害", "verursachter schaden", "danno inflitto", "damage dealt")
                    .any(guidance::contains))
            assertTrue("Missing ADA role for $language", guidance.contains("ada"))
            assertTrue("Missing EDWIN role for $language", guidance.contains("edwin"))
            assertTrue("Missing turn-three or tactical-damage context for $language",
                listOf("tour 3", "3. tur", "3-м ходу", "第3回合", "runde 3", "turno 3", "turn 3")
                    .any(guidance::contains))
        }
    }

}

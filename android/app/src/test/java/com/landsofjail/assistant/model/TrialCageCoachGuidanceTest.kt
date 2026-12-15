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
            assertTrue("Missing joiner guidance for $language", guidance.contains("joiner") || guidance.contains("participant") || guidance.contains("katılımcı") || guidance.contains("участник") || guidance.contains("参与者") || guidance.contains("teilnehmer"))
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

}

package com.landsofjail.assistant.ui

import java.math.BigInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.assertFalse
import com.landsofjail.assistant.model.AppLanguage

class AdviceDamageAverageTest {
    @Test
    fun emptyDamageHistoryHasNoAverage() {
        assertNull(averageGorillaDamage(emptyList()))
    }

    @Test
    fun averageDoesNotOverflowWhenDamageTotalsExceedLongRange() {
        val maximum = Long.MAX_VALUE
        assertEquals(
            BigInteger.valueOf(maximum),
            averageGorillaDamage(listOf(maximum, maximum))
        )
    }

    @Test
    fun fractionalAverageUsesIntegerFloor() {
        assertEquals(
            BigInteger.valueOf(10L),
            averageGorillaDamage(listOf(10L, 11L))
        )
    }

    @Test
    fun negativeDamageIsRejected() {
        assertFailsWith<IllegalArgumentException> {
            averageGorillaDamage(listOf(100L, -1L))
        }
    }
    @Test
    fun trialCageAcceptsOnlyLeaderAndJoinerPositions() {
        assertTrue(isTrialCagePositionSupported("leader"))
        assertTrue(isTrialCagePositionSupported("joiner"))
        assertFalse(isTrialCagePositionSupported("solo"))
        assertFalse(isTrialCagePositionSupported(""))
        assertFalse(isTrialCagePositionSupported("garrison"))
    }

    @Test
    fun adviceLabelsSelectAllSevenLanguagesIncludingItalian() {
        assertEquals("Rôle", adviceLocalizedText(AppLanguage.FR, "Rôle", "Role", "Rolle", "Rol", "Роль", "定位", "Ruolo"))
        assertEquals("Role", adviceLocalizedText(AppLanguage.EN, "Rôle", "Role", "Rolle", "Rol", "Роль", "定位", "Ruolo"))
        assertEquals("Rolle", adviceLocalizedText(AppLanguage.DE, "Rôle", "Role", "Rolle", "Rol", "Роль", "定位", "Ruolo"))
        assertEquals("Rol", adviceLocalizedText(AppLanguage.TR, "Rôle", "Role", "Rolle", "Rol", "Роль", "定位", "Ruolo"))
        assertEquals("Роль", adviceLocalizedText(AppLanguage.RU, "Rôle", "Role", "Rolle", "Rol", "Роль", "定位", "Ruolo"))
        assertEquals("定位", adviceLocalizedText(AppLanguage.ZH, "Rôle", "Role", "Rolle", "Rol", "Роль", "定位", "Ruolo"))
        assertEquals("Ruolo", adviceLocalizedText(AppLanguage.IT, "Rôle", "Role", "Rolle", "Rol", "Роль", "定位", "Ruolo"))
    }
}

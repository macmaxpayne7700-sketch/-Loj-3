package com.landsofjail.assistant.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class DashboardCoachTitleTest {
    @Test
    fun usesTheAllianceNameSelectedForTheActiveProfile() {
        assertEquals("YRo Coach", dashboardCoachTitle("YRo"))
        assertEquals("Wolf Coach", dashboardCoachTitle("Wolf"))
        assertEquals("ABC Coach", dashboardCoachTitle("ABC"))
    }

    @Test
    fun trimsAllianceNameBeforeBuildingTitle() {
        assertEquals("YRo Coach", dashboardCoachTitle("  YRo  "))
    }

    @Test
    fun collapsesRepeatedWhitespaceAndLineBreaks() {
        assertEquals("Wolf Pack Coach", dashboardCoachTitle("  Wolf   Pack  "))
        assertEquals("Wolf Pack Coach", dashboardCoachTitle("Wolf\nPack"))
        assertEquals("Wolf Pack Coach", dashboardCoachTitle("Wolf\tPack"))
    }

    @Test
    fun doesNotInventAnAllianceWhenNoneIsSelected() {
        assertEquals("Coach", dashboardCoachTitle(""))
        assertEquals("Coach", dashboardCoachTitle("   "))
        assertEquals("Coach", dashboardCoachTitle("\n\t "))
    }

    @Test
    fun usesLocalizedCoachLabelWhenNoAllianceIsSelected() {
        assertEquals("Coach", dashboardCoachTitle("", "Coach"))
        assertEquals("Koç", dashboardCoachTitle("", "Koç"))
        assertEquals("Помощник", dashboardCoachTitle("", "Помощник"))
        assertEquals("教练", dashboardCoachTitle("", "教练"))
        assertEquals("Coach", dashboardCoachTitle("", ""))
    }

    @Test
    fun usesLocalizedCoachLabelAlongsideAllianceName() {
        assertEquals("YRo Coach", dashboardCoachTitle("YRo", "Coach"))
        assertEquals("TRY Koç", dashboardCoachTitle("TRY", "Koç"))
        assertEquals("Alliance Помощник", dashboardCoachTitle("Alliance", "Помощник"))
        assertEquals("联盟 教练", dashboardCoachTitle("联盟", "教练"))
        assertEquals("Wolf Coach", dashboardCoachTitle("Wolf", ""))
    }

    @Test
    fun normalizesNonBreakingAndIdeographicSpacesInAllianceNames() {
        assertEquals("Wolf Pack Coach", dashboardCoachTitle("Wolf\u00A0Pack"))
        assertEquals("Wolf Pack Coach", dashboardCoachTitle("Wolf\u3000Pack"))
        assertEquals("Koç", dashboardCoachTitle("\u00A0", " Koç\u00A0"))
    }
}

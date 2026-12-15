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
}

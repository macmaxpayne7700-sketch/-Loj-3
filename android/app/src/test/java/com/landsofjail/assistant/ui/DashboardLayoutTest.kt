package com.landsofjail.assistant.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class DashboardLayoutTest {
    @Test
    fun phoneAndCompactWidthsUseTwoShortcutColumns() {
        assertEquals(2, dashboardShortcutColumnCount(360))
        assertEquals(2, dashboardShortcutColumnCount(600))
        assertEquals(2, dashboardShortcutColumnCount(719))
    }

    @Test
    fun tabletWidthsUseThreeShortcutColumns() {
        assertEquals(3, dashboardShortcutColumnCount(720))
        assertEquals(3, dashboardShortcutColumnCount(900))
        assertEquals(3, dashboardShortcutColumnCount(1200))
    }
    @Test
    fun dashboardStatsUseTwoColumnsOnPhonesAndFourOnTablets() {
        assertEquals(2, dashboardStatColumnCount(360))
        assertEquals(2, dashboardStatColumnCount(600))
        assertEquals(2, dashboardStatColumnCount(719))
        assertEquals(4, dashboardStatColumnCount(720))
        assertEquals(4, dashboardStatColumnCount(900))
        assertEquals(4, dashboardStatColumnCount(1200))
    }

    @Test
    fun nonTabletWidthsKeepCompactTwoColumnLayout() {
        assertEquals(2, dashboardShortcutColumnCount(0))
        assertEquals(2, dashboardShortcutColumnCount(320))
        assertEquals(2, dashboardStatColumnCount(0))
        assertEquals(2, dashboardStatColumnCount(320))
    }

    @Test
    fun tabletBreakpointIsConsistentForShortcutsAndStats() {
        assertEquals(2, dashboardShortcutColumnCount(719))
        assertEquals(3, dashboardShortcutColumnCount(720))
        assertEquals(2, dashboardStatColumnCount(719))
        assertEquals(4, dashboardStatColumnCount(720))
    }

    @Test
    fun pendingImportActionStacksOnlyOnNarrowScreens() {
        assertEquals(true, dashboardPendingImportsUseStackedLayout(320))
        assertEquals(true, dashboardPendingImportsUseStackedLayout(360))
        assertEquals(true, dashboardPendingImportsUseStackedLayout(419))
        assertEquals(false, dashboardPendingImportsUseStackedLayout(420))
        assertEquals(false, dashboardPendingImportsUseStackedLayout(600))
        assertEquals(false, dashboardPendingImportsUseStackedLayout(900))
    }

    @Test
    fun captureActionsStackOnlyOnNarrowScreens() {
        assertEquals(true, dashboardCaptureActionsUseStackedLayout(320))
        assertEquals(true, dashboardCaptureActionsUseStackedLayout(360))
        assertEquals(true, dashboardCaptureActionsUseStackedLayout(419))
        assertEquals(false, dashboardCaptureActionsUseStackedLayout(420))
        assertEquals(false, dashboardCaptureActionsUseStackedLayout(600))
        assertEquals(false, dashboardCaptureActionsUseStackedLayout(900))
    }

}

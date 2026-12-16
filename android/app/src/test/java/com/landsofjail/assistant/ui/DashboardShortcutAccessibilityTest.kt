package com.landsofjail.assistant.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class DashboardShortcutAccessibilityTest {
    @Test
    fun combinesTitleAndDescriptionIntoOneReadableLabel() {
        assertEquals(
            "Héros. Fiches et édition manuelle",
            dashboardShortcutAccessibilityLabel("Héros", "Fiches et édition manuelle")
        )
    }

    @Test
    fun trimsWhitespaceBeforeCombining() {
        assertEquals(
            "Alliance. Espace et roster",
            dashboardShortcutAccessibilityLabel("  Alliance ", " Espace et roster  ")
        )
    }

    @Test
    fun collapsesRepeatedWhitespaceAndLineBreaks() {
        assertEquals(
            "Accès rapide. Ouvre les outils du profil",
            dashboardShortcutAccessibilityLabel("Accès   rapide", "Ouvre les outils\n\tdu profil")
        )
    }

    @Test
    fun handlesMissingTitleOrDescriptionWithoutExtraPunctuation() {
        assertEquals("Historique", dashboardShortcutAccessibilityLabel("Historique", " "))
        assertEquals("Description", dashboardShortcutAccessibilityLabel(" ", "Description"))
        assertEquals("", dashboardShortcutAccessibilityLabel(" ", " "))
    }

    @Test
    fun statisticLabelCombinesLocalizedTitleAndValue() {
        assertEquals("Eroi: 12", dashboardStatAccessibilityLabel("Eroi", "12"))
    }

    @Test
    fun statisticLabelNormalizesWhitespaceForScreenReaders() {
        assertEquals(
            "Acquisizioni: 1 204",
            dashboardStatAccessibilityLabel("  Acquisizioni  ", "  1   204  ")
        )
    }

    @Test
    fun statisticLabelHandlesAnEmptyTitleOrValue() {
        assertEquals("7", dashboardStatAccessibilityLabel(" ", "7"))
        assertEquals("Robot", dashboardStatAccessibilityLabel("Robot", " "))
        assertEquals("", dashboardStatAccessibilityLabel(" ", " "))
    }
    @Test
    fun shortcutLabelNormalizesUnicodeWhitespace() {
        assertEquals(
            "快捷入口. 打开个人工具",
            dashboardShortcutAccessibilityLabel("快捷\u3000入口", "打开\u00A0个人\u2003工具")
        )
    }

    @Test
    fun statisticLabelNormalizesNonBreakingAndIdeographicSpaces() {
        assertEquals(
            "资源: 1 200",
            dashboardStatAccessibilityLabel("资\u3000源", "1\u00A0200")
        )
    }

}

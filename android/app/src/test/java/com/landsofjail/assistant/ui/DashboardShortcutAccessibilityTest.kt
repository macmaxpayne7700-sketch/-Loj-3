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
    fun handlesMissingTitleOrDescriptionWithoutExtraPunctuation() {
        assertEquals("Historique", dashboardShortcutAccessibilityLabel("Historique", " "))
        assertEquals("Description", dashboardShortcutAccessibilityLabel(" ", "Description"))
        assertEquals("", dashboardShortcutAccessibilityLabel(" ", " "))
    }
}

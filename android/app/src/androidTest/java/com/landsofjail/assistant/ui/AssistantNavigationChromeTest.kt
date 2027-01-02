package com.landsofjail.assistant.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.landsofjail.assistant.model.AppLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Exercises the exact header and destination bar composables used by the
 * authenticated Scaffold. This deliberately does not fabricate an auth session:
 * the test scope is the shared navigation chrome, not the full auth lifecycle.
 */
@RunWith(AndroidJUnit4::class)
class AssistantNavigationChromeTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun headerLanguageMenuAndAllNineDestinationsRemainInteractive() {
        var language by mutableStateOf(AppLanguage.FR)
        var selectedTab by mutableStateOf(AssistantTab.TABLEAU)
        var scanRequested = false
        var homeRequested = false

        composeRule.setContent {
            androidx.compose.material3.MaterialTheme {
                androidx.compose.foundation.layout.Column {
                    AssistantTopBar(
                        currentLang = language,
                        onLanguageChange = { language = it },
                        onAnalyzeScreen = { scanRequested = true },
                        onHome = { homeRequested = true }
                    )
                    AssistantDestinationBar(
                        currentTab = selectedTab,
                        currentLang = language,
                        onSelectDestination = { selectedTab = it }
                    )
                }
            }
        }

        composeRule.onNodeWithText("Lands of Jail").fetchSemanticsNode()
        composeRule.onNodeWithContentDescription("Accueil").performClick()
        assertTrue("Le bouton Accueil doit transmettre la navigation", homeRequested)
        composeRule.onNodeWithText("Analyser l’écran").fetchSemanticsNode()
        val frenchDestinations = listOf(
            "Tableau", "Héros", "Robots", "Ressources", "Événements",
            "Codes", "Idées", "Paramètres", "Alliance"
        )
        composeRule.onNodeWithTag("assistant-destination-menu-trigger").performClick()
        frenchDestinations.forEach { label ->
            // The currently selected destination is also visible on the trigger,
            // so its label legitimately appears twice while the menu is open.
            assertTrue(
                "La rubrique $label doit être visible dans le menu",
                composeRule.onAllNodesWithText(label).fetchSemanticsNodes().isNotEmpty()
            )
        }
        composeRule.onNodeWithText("Héros").performClick()
        composeRule.waitForIdle()
        assertEquals(AssistantTab.HEROS, selectedTab)

        composeRule.onNodeWithTag("assistant-language-selector").fetchSemanticsNode()
        composeRule.onNodeWithText("FR").performClick()
        composeRule.onNodeWithText("IT").performClick()
        composeRule.waitForIdle()
        assertEquals(AppLanguage.IT, language)
        // The selected destination is still HEROS; changing language must
        // translate that selected label rather than reset navigation to TABLEAU.
        composeRule.onNodeWithText("Eroi").fetchSemanticsNode()

        composeRule.onNodeWithTag("assistant-destination-menu-trigger").performClick()
        composeRule.onAllNodesWithText("Eroi")[1].performClick()
        composeRule.waitForIdle()
        assertEquals(AssistantTab.HEROS, selectedTab)

        composeRule.onNodeWithText("Analizza schermata").performClick()
        assertTrue("L'action d'analyse d'écran doit être transmise au shell", scanRequested)
    }
    @Test
    fun profileSelectorKeepsCurrentAccountAndForwardsSwitchAndAddActions() {
        var selectedProfileId: String? = null
        var addRequested = false

        composeRule.setContent {
            androidx.compose.material3.MaterialTheme {
                AssistantProfileSelectorRow(
                    activeProfileName = "Compte principal",
                    profiles = listOf(
                        "profile-main" to "Compte principal",
                        "profile-secondary" to "Compte secondaire"
                    ),
                    onSelectProfile = { selectedProfileId = it },
                    onAddProfile = { addRequested = true }
                )
            }
        }

        composeRule.onNodeWithText("Compte : Compte principal").fetchSemanticsNode()
        composeRule.onNodeWithText("Changer").performClick()
        composeRule.onNodeWithText("Compte secondaire").performClick()
        composeRule.waitForIdle()
        assertEquals("profile-secondary", selectedProfileId)

        composeRule.onNodeWithText("+ Profil").performClick()
        assertTrue("Le bouton + Profil doit transmettre la demande de création", addRequested)
    }

}

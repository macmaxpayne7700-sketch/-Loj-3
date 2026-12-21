package com.landsofjail.assistant.ui

import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.assertExists
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.landsofjail.assistant.model.AppLanguage
import com.landsofjail.assistant.model.PlayerRole
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DashboardPreviewRenderTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun renderDashboardWithIsolatedFixtureAndSaveRealComposeCapture() {
        composeRule.setContent {
            DashboardScreenExtracted(
                profileId = "preview",
                profileName = "Profil de démonstration",
                playerName = "Joueur Démo",
                server = "311",
                allianceName = "Alliance Démo",
                allianceRank = "R4",
                currentLang = AppLanguage.FR,
                onChangeLang = {},
                hasUsagePermission = true,
                isMonitoringRunning = false,
                isGameForeground = false,
                onOpenUsageSettings = {},
                onStartMonitoring = {},
                onStopMonitoring = {},
                onAnalyzeScreenNow = {},
                playerRole = PlayerRole.POLYVALENT_F2P,
                onSelectRole = {},
                currentPower = null,
                heroesCount = 12,
                robotsCount = 4,
                resourcesCount = 6,
                pendingImportsCount = 0,
                onAnalyzeImportedImages = {},
                onPickImage = {},
                onOpenHeroes = {},
                onOpenRobots = {},
                onOpenResources = {},
                onOpenCoachResources = {},
                onOpenEvents = {},
                onOpenCodes = {},
                onOpenIdeas = {},
                onOpenAlliance = {},
                onOpenSettings = {},
                coachObjectivesLoader = { _, _ -> emptyList() }
            )
        }

        composeRule.onNodeWithText("LAND OF JAIL").assertExists()
        composeRule.onNodeWithText("Joueur Démo").assertExists()
        composeRule.waitForIdle()

        // Vérifier que le rôle du joueur est bien présenté dans le même suivi que les objectifs du Coach.
        composeRule.onNodeWithText("Suivi du Coach").performScrollTo().assertExists()
        composeRule.onNodeWithText("Rôle du joueur").performScrollTo().assertExists()
        composeRule.onNodeWithText("Progression équilibrée et gestion stricte des ressources.").performScrollTo().assertExists()

        // Revenir au haut du tableau de bord avant de produire la capture destinée à validation visuelle.
        composeRule.onNodeWithText("LAND OF JAIL").performScrollTo()
        composeRule.waitForIdle()

        val bitmap = composeRule.onRoot().captureToImage().asAndroidBitmap()
        try {
            assertTrue("La capture Compose doit avoir une largeur exploitable", bitmap.width >= 320)
            assertTrue("La capture Compose doit avoir une hauteur exploitable", bitmap.height >= 480)
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            context.openFileOutput("dashboard-preview.png", android.content.Context.MODE_PRIVATE).use { output ->
                assertTrue("La capture PNG doit être écrite", bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, output))
            }
        } finally {
            bitmap.recycle()
        }
    }
}

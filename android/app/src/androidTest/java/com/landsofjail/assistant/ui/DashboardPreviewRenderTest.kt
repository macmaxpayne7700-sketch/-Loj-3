package com.landsofjail.assistant.ui

import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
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
        composeRule.onNodeWithText("ASSISTANT").assertExists()
        composeRule.onNodeWithText("Joueur Démo").assertExists()
        composeRule.waitForIdle()

        val context = InstrumentationRegistry.getInstrumentation().targetContext

        // Capturer l'en-tête dès le rendu initial, avant tout défilement :
        // la LazyColumn retire ensuite les éléments hors fenêtre de l'arbre.
        val headerBitmap = composeRule.onRoot().captureToImage().asAndroidBitmap()
        try {
            assertTrue("La capture d'en-tête doit avoir une largeur exploitable", headerBitmap.width >= 320)
            assertTrue("La capture d'en-tête doit avoir une hauteur exploitable", headerBitmap.height >= 480)
            context.openFileOutput("dashboard-preview.png", android.content.Context.MODE_PRIVATE).use { output ->
                assertTrue("La capture d'en-tête PNG doit être écrite", headerBitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, output))
            }
        } finally {
            headerBitmap.recycle()
        }

        // Vérifier toute la carte Coach avant de faire défiler la LazyColumn :
        // les éléments hors fenêtre sont retirés de l'arbre sémantique Compose.
        composeRule.onNodeWithText("Alliance Démo Coach").performScrollTo().assertExists()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText(
                "Suivi du Coach",
                useUnmergedTree = true
            ).fetchSemanticsNodes().isNotEmpty()
        }
        listOf(
            "Suivi du Coach",
            "Rôle du joueur",
            "Progression équilibrée et gestion stricte des ressources."
        ).forEach { label ->
            val matchingNodes = composeRule.onAllNodesWithText(
                label,
                substring = true,
                useUnmergedTree = true
            ).fetchSemanticsNodes()
            assertTrue("L'élément Coach $label doit être rendu", matchingNodes.isNotEmpty())
        }

        // Les raccourcis sont plus bas dans la LazyColumn : les atteindre par
        // gestes réels, puis vérifier leurs Text dans l'arbre non fusionné.
        repeat(5) {
            composeRule.onRoot().performTouchInput { swipeUp() }
            composeRule.waitForIdle()
        }

        // Les cartes fusionnent leurs descendants pour l'accessibilité.
        // L'arbre non fusionné permet de vérifier les libellés Text réels ;
        // on accepte plusieurs occurrences (ex. Héros apparaît aussi dans les statistiques).
        listOf(
            "Héros",
            "Robots",
            "Ressources",
            "Événements",
            "Codes",
            "Idées",
            "Alliance",
            "Paramètres"
        ).forEach { title ->
            val matchingNodes = composeRule.onAllNodesWithText(
                title,
                substring = true,
                useUnmergedTree = true
            ).fetchSemanticsNodes()
            assertTrue("Le raccourci $title doit être rendu", matchingNodes.isNotEmpty())
        }

        // Capturer immédiatement après la vérification des huit raccourcis :
        // ne pas refaire défiler la LazyColumn, ce qui pourrait photographier
        // le bas vide de l'écran plutôt que les cartes colorées.
        val shortcutsBitmap = composeRule.onRoot().captureToImage().asAndroidBitmap()
        try {
            assertTrue("La capture des raccourcis doit avoir une largeur exploitable", shortcutsBitmap.width >= 320)
            assertTrue("La capture des raccourcis doit avoir une hauteur exploitable", shortcutsBitmap.height >= 480)
            context.openFileOutput("dashboard-shortcuts-preview.png", android.content.Context.MODE_PRIVATE).use { output ->
                assertTrue("La capture des raccourcis PNG doit être écrite", shortcutsBitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, output))
            }
        } finally {
            shortcutsBitmap.recycle()
        }
        // L'Orchestrator désinstalle/nettoie le package cible après le scénario.
        // Copier les captures vers le stockage partagé AVANT cette phase permet
        // au workflow de les récupérer avec adb pull.
        exportCaptureForWorkflow(context, "dashboard-preview.png")
        exportCaptureForWorkflow(context, "dashboard-shortcuts-preview.png")
    }

    private fun exportCaptureForWorkflow(
        context: android.content.Context,
        fileName: String
    ) {
        // Garder le descripteur ouvert jusqu'à la fin réelle de la commande.
        // Le fermer immédiatement interrompait l'export avant la création du
        // fichier dans /sdcard, même si le scénario Compose était réussi.
        val command = "run-as ${context.packageName} cat files/$fileName > /sdcard/$fileName; " +
            "result=\$?; echo LOJ_EXPORT_STATUS=\$result; echo LOJ_EXPORT_DONE"
        val descriptor = InstrumentationRegistry.getInstrumentation().uiAutomation
            .executeShellCommand(command)
        val status = android.os.ParcelFileDescriptor.AutoCloseInputStream(descriptor)
            .bufferedReader()
            .use { reader ->
                var exportStatus: String? = null
                while (true) {
                    val line = reader.readLine() ?: break
                    if (line.startsWith("LOJ_EXPORT_STATUS=")) {
                        exportStatus = line.substringAfter("=")
                    }
                    if (line == "LOJ_EXPORT_DONE") break
                }
                exportStatus
            }
        assertTrue("L'export de $fileName doit se terminer avec le statut 0 (reçu: $status)", status == "0")
    }
}

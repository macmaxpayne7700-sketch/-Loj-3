package com.landsofjail.assistant.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.landsofjail.assistant.MainActivity
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.landsofjail.assistant.model.AppLanguage
import com.landsofjail.assistant.model.PlayerRole
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DashboardPreviewRenderTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun renderDashboardWithIsolatedFixtureAndSaveRealComposeCapture() {
        composeRule.activity.runOnUiThread {
            composeRule.activity.setContentView(
            androidx.compose.ui.platform.ComposeView(composeRule.activity).apply {
                setContent {
            var language by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(AppLanguage.FR) }
            var selectedDestination by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(AssistantTab.TABLEAU) }
            androidx.compose.material3.MaterialTheme(colorScheme = androidx.compose.material3.darkColorScheme()) {
                androidx.compose.material3.Scaffold(
                    topBar = {
                        AssistantTopBar(
                            currentLang = language,
                            onLanguageChange = { language = it },
                            onAnalyzeScreen = {},
                            onHome = { selectedDestination = AssistantTab.TABLEAU }
                        )
                    }
                ) { scaffoldPadding ->
                    androidx.compose.foundation.layout.Column(
                        modifier = androidx.compose.ui.Modifier
                            .fillMaxSize()
                            .padding(scaffoldPadding)
                            .padding(horizontal = 16.dp)
                    ) {
                        AssistantProfileSelectorRow(
                            activeProfileName = "Profil de démonstration",
                            profiles = listOf("preview" to "Profil de démonstration"),
                            onSelectProfile = {},
                            onAddProfile = {}
                        )
                        AssistantDestinationBar(
                            currentTab = selectedDestination,
                            currentLang = language,
                            onSelectDestination = { selectedDestination = it }
                        )
                        androidx.compose.foundation.layout.Box(
                            modifier = androidx.compose.ui.Modifier.weight(1f)
                        ) {
                            DashboardScreenExtracted(
                profileId = "preview",
                profileName = "Profil de démonstration",
                playerName = "Joueur Démo",
                server = "311",
                allianceName = "Alliance Démo",
                allianceRank = "R4",
                currentLang = AppLanguage.FR,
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
                resourceRecords = emptyList(),
                pendingImportsCount = 0,
                onAnalyzeImportedImages = {},
                onPickImage = {},
                onOpenHeroes = {},
                onOpenRobots = {},
                onOpenResources = {},
                onOpenCoachResources = {},
                onOpenEvents = {},
                onOpenEventMode = {},
                onOpenCodes = {},
                onOpenIdeas = {},
                onOpenAlliance = {},
                onOpenSettings = {},
                coachObjectivesLoader = { _, _ -> emptyList() }
                            )
                        }
                    }
                }
                }
            }
            }
            )
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Lands of Jail").assertExists()
        composeRule.onNodeWithText("FR").assertExists()
        composeRule.onNodeWithTag("assistant-profile-selector").assertExists()
        composeRule.onNodeWithTag("assistant-destination-menu-trigger").assertExists()
        composeRule.onNodeWithText("LAND OF JAIL").assertExists()
        composeRule.onNodeWithText("ASSISTANT").assertExists()
        composeRule.onNodeWithText("Alliance Démo • R4").assertExists()
        composeRule.onNodeWithText("Joueur Démo").assertExists()
        composeRule.waitForIdle()

        val context = InstrumentationRegistry.getInstrumentation().targetContext

        // Capturer l'en-tête dès le rendu initial, avant tout défilement :
        // la LazyColumn retire ensuite les éléments hors fenêtre de l'arbre.
        val headerBitmap = composeRule.onRoot().captureToImage().asAndroidBitmap()
        val initialFrame = headerBitmap.copy(android.graphics.Bitmap.Config.ARGB_8888, false)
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
        // Le chargement Coach dépend du cycle de vie RESUMED et des données de profil ;
        // il sera validé dans un scénario dédié avec un profil persistant.

        // Faire défiler explicitement la LazyColumn qui porte le contenu du dashboard.
        // Un swipe sur la racine du Scaffold peut être intercepté par les barres
        // supérieures ; l'action sémantique cible directement la liste scrollable.
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Accès rapide"))
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Accès rapide", useUnmergedTree = true).assertExists()
        listOf("Héros", "Robots", "Ressources", "Événements", "Codes", "Idées", "Alliance", "Paramètres").forEach { label ->
            assertTrue(
                "Le raccourci $label doit être rendu sur l'accueil",
                composeRule.onAllNodesWithText(label, substring = true, useUnmergedTree = true)
                    .fetchSemanticsNodes().isNotEmpty()
            )
        }

        // Faire défiler réellement la LazyColumn : performScrollTo() ci-dessus
        // ne déplaçait pas la liste car le titre Coach était déjà visible.
        composeRule.onRoot().performTouchInput { swipeUp() }
        composeRule.waitForIdle()

        // Le nom de fichier est conservé pour ne pas casser le workflow existant.
        // Cette seconde image est la vue basse du tableau de bord, pas une capture
        // des onglets Scaffold (qui ne sont pas composés dans ce test isolé).
        val lowerDashboardBitmap = composeRule.onRoot().captureToImage().asAndroidBitmap()
        try {
            assertTrue("La capture basse doit avoir une largeur exploitable", lowerDashboardBitmap.width >= 320)
            assertTrue("La capture basse doit avoir une hauteur exploitable", lowerDashboardBitmap.height >= 480)
            assertFalse(
                "La capture après défilement doit différer de la capture initiale",
                lowerDashboardBitmap.sameAs(initialFrame)
            )
            context.openFileOutput("dashboard-shortcuts-preview.png", android.content.Context.MODE_PRIVATE).use { output ->
                assertTrue("La capture basse PNG doit être écrite", lowerDashboardBitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, output))
            }
        } finally {
            lowerDashboardBitmap.recycle()
            initialFrame.recycle()
        }
        // L'Orchestrator désinstalle/nettoie le package cible après le scénario.
        // Copier les captures vers le stockage partagé AVANT cette phase permet
        // au workflow de les récupérer avec adb pull.
        // Capture ciblée du bloc adaptatif : elle doit inclure Ressources et
        // Événements, contrairement à la capture d'en-tête limitée au haut de page.
        composeRule.onNode(hasScrollAction()).performScrollToNode(
            hasText("Événements", substring = true)
        )
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Ressources", substring = true, useUnmergedTree = true).assertExists()
        composeRule.onNodeWithText("Événements", substring = true, useUnmergedTree = true).assertExists()
        val resourceEventsBitmap = composeRule.onRoot().captureToImage().asAndroidBitmap()
        try {
            context.openFileOutput("dashboard-resources-events-preview.png", android.content.Context.MODE_PRIVATE).use { output ->
                assertTrue("La capture Ressources/Événements doit être écrite", resourceEventsBitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, output))
            }
        } finally {
            resourceEventsBitmap.recycle()
        }

        // Passer l'émulateur en paysage pour vérifier le seuil tablette réel
        // (>= 600 dp) sur le même écran et le même jeu de données isolé.
        composeRule.activity.requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        composeRule.waitUntil(15_000) {
            composeRule.activity.resources.configuration.screenWidthDp >= 600
        }
        composeRule.waitForIdle()
        composeRule.onNode(hasScrollAction()).performScrollToNode(
            hasText("Cage")
        )
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Événements et préparation Coach", useUnmergedTree = true).assertExists()
        val wideResourceEventsBitmap = composeRule.onRoot().captureToImage().asAndroidBitmap()
        try {
            assertTrue("La capture paysage doit avoir une largeur tablette", wideResourceEventsBitmap.width >= 600)
            context.openFileOutput("dashboard-tablet-resources-events-preview.png", android.content.Context.MODE_PRIVATE).use { output ->
                assertTrue("La capture tablette Ressources/Événements doit être écrite", wideResourceEventsBitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, output))
            }
        } finally {
            wideResourceEventsBitmap.recycle()
        }

        exportCaptureForWorkflow(context, "dashboard-preview.png")
        exportCaptureForWorkflow(context, "dashboard-shortcuts-preview.png")
        exportCaptureForWorkflow(context, "dashboard-resources-events-preview.png")
        exportCaptureForWorkflow(context, "dashboard-tablet-resources-events-preview.png")
    }

    private fun exportCaptureForWorkflow(
        context: android.content.Context,
        fileName: String
    ) {
        // MediaStore publie le PNG dans Downloads sans accès shell ni permission
        // générale de stockage. Le fichier survit au nettoyage des données de test
        // effectué par Android Test Orchestrator et reste récupérable par adb pull.
        val source = java.io.File(context.filesDir, fileName)
        assertTrue("La capture interne $fileName doit exister", source.isFile && source.length() > 0L)

        val values = android.content.ContentValues().apply {
            put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, fileName)
            put(android.provider.MediaStore.MediaColumns.MIME_TYPE, "image/png")
            put(android.provider.MediaStore.MediaColumns.RELATIVE_PATH, "Download/LandOfJailAssistant")
            put(android.provider.MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(
            android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI,
            values
        ) ?: throw AssertionError("MediaStore n'a pas créé l'entrée pour $fileName")

        try {
            resolver.openOutputStream(uri, "w")?.use { output ->
                source.inputStream().use { input -> input.copyTo(output) }
            } ?: throw AssertionError("Impossible d'ouvrir la destination MediaStore pour $fileName")

            val published = resolver.update(
                uri,
                android.content.ContentValues().apply {
                    put(android.provider.MediaStore.MediaColumns.IS_PENDING, 0)
                },
                null,
                null
            )
            assertTrue("La publication MediaStore de $fileName doit réussir", published == 1)

            resolver.openInputStream(uri)?.use { input ->
                val signature = ByteArray(8)
                assertTrue("Le PNG $fileName doit contenir sa signature", input.read(signature) == 8)
                assertTrue(
                    "La signature PNG de $fileName doit être valide",
                    signature.contentEquals(byteArrayOf(137.toByte(), 80, 78, 71, 13, 10, 26, 10))
                )
            } ?: throw AssertionError("Impossible de relire la capture publiée $fileName")
        } catch (failure: Throwable) {
            resolver.delete(uri, null, null)
            throw failure
        }
    }
}

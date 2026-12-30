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
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.performScrollToNode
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
        installPreviewContent()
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
        // Le profil AVD tablette démarre en paysage : imposer explicitement le
        // portrait avant la première capture pour obtenir deux vrais rendus distincts.
        composeRule.activity.requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        composeRule.waitUntil(15_000) {
            composeRule.activity.resources.configuration.screenHeightDp >
                composeRule.activity.resources.configuration.screenWidthDp
        }
        composeRule.waitForIdle()
        // Orientation changes recreate MainActivity; restore the isolated fixture,
        // never capture the real authentication gate as if it were the dashboard.
        installPreviewContent()
        composeRule.onNodeWithText("Joueur Démo").assertExists()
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

        // Capturer le dashboard tel qu'il apparaît à l'ouverture, sans dépendre
        // d'une recherche de nœud dans l'arbre de défilement Compose.
        composeRule.activity.requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        composeRule.waitUntil(15_000) {
            composeRule.activity.resources.configuration.screenWidthDp >= 600 &&
                composeRule.activity.resources.configuration.screenWidthDp >
                composeRule.activity.resources.configuration.screenHeightDp
        }
        composeRule.waitForIdle()
        installPreviewContent()
        composeRule.onNodeWithText("Joueur Démo").assertExists()
        val tabletFrame = composeRule.onRoot().captureToImage().asAndroidBitmap()
        try {
            assertTrue("La capture paysage doit avoir une largeur tablette", tabletFrame.width >= 600)
            assertTrue("La capture paysage doit être plus large que haute", tabletFrame.width > tabletFrame.height)
            context.openFileOutput("dashboard-tablet-resources-events-preview.png", android.content.Context.MODE_PRIVATE).use { output ->
                assertTrue("La capture paysage doit être écrite", tabletFrame.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, output))
            }
        } finally {
            tabletFrame.recycle()
        }

        exportCaptureForWorkflow(context, "dashboard-preview.png")
        exportCaptureForWorkflow(context, "dashboard-tablet-resources-events-preview.png")
    }

    private fun installPreviewContent() {
        composeRule.activity.runOnUiThread {
        activity.setContentView(
            activity.setContentView(
                androidx.compose.ui.platform.ComposeView(activity).apply {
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
    }

    private fun exportCaptureForWorkflow(context: android.content.Context, fileName: String) {
        val source = java.io.File(context.filesDir, fileName)
        assertTrue("La capture interne $fileName doit exister", source.isFile && source.length() > 0L)
        val values = android.content.ContentValues().apply {
            put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, fileName)
            put(android.provider.MediaStore.MediaColumns.MIME_TYPE, "image/png")
            put(android.provider.MediaStore.MediaColumns.RELATIVE_PATH, "Download/LandOfJailAssistant")
            put(android.provider.MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: throw AssertionError("MediaStore n'a pas créé l'entrée pour $fileName")
        try {
            resolver.openOutputStream(uri, "w")?.use { output -> source.inputStream().use { input -> input.copyTo(output) } }
                ?: throw AssertionError("Impossible d'ouvrir la destination MediaStore pour $fileName")
            val published = resolver.update(uri, android.content.ContentValues().apply {
                put(android.provider.MediaStore.MediaColumns.IS_PENDING, 0)
            }, null, null)
            assertTrue("La publication MediaStore de $fileName doit réussir", published == 1)
            resolver.openInputStream(uri)?.use { input ->
                val signature = ByteArray(8)
                assertTrue("Le PNG $fileName doit contenir sa signature", input.read(signature) == 8)
                assertTrue("La signature PNG de $fileName doit être valide", signature.contentEquals(byteArrayOf(137.toByte(), 80, 78, 71, 13, 10, 26, 10)))
            } ?: throw AssertionError("Impossible de relire la capture publiée $fileName")
        } catch (failure: Throwable) {
            resolver.delete(uri, null, null)
            throw failure
        }
    }
}

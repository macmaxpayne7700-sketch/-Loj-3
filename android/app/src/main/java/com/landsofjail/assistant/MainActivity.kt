package com.landsofjail.assistant

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import com.landsofjail.assistant.capture.ScreenCaptureConsentActivity
import com.landsofjail.assistant.data.GeminiAssistantRepository
import com.landsofjail.assistant.data.PlayerProfileBackupArchive
import com.landsofjail.assistant.service.FcmPushManager
import com.landsofjail.assistant.ui.LandsOfJailAssistantApp

class MainActivity : ComponentActivity() {

    private var pendingSharedUris by mutableStateOf<List<Uri>>(emptyList())

    private val notifPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* L'utilisateur choisit d'autoriser ou non les notifications */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        SeasonalLauncherIcon.refresh(this)
        // Recover storage left behind by a process death during a previous ZIP import.
        // Run file scanning and cleanup off the main thread to keep startup responsive.
        lifecycleScope.launch(Dispatchers.IO) {
            PlayerProfileBackupArchive.cleanupOrphanedRestoredImages(this@MainActivity)
        }
        enableEdgeToEdge()
        handleShareIntent(intent)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        val repository = GeminiAssistantRepository(
            backendBaseUrl = "https://ais-pre-5yvyv3v3pqwxalk2bhijpo-717617057104.europe-west2.run.app"
        )

        setContent {
            val capturedScreen by ScreenCaptureConsentActivity.pendingCapture.collectAsState()
            LandsOfJailAssistantApp(
                repository = repository,
                sharedScreenshotUris = pendingSharedUris,
                onConsumeSharedUris = { pendingSharedUris = emptyList() },
                capturedScreenPayload = capturedScreen,
                onConsumeCapturedScreen = { ScreenCaptureConsentActivity.consumeCapture() }
            )
        }
    }

    override fun onResume() {
        super.onResume()
        SeasonalLauncherIcon.refresh(this)
        // Register or refresh this installation after notification permission/account changes.
        FcmPushManager.syncToken(this)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleShareIntent(intent)
    }

    private fun handleShareIntent(intent: Intent?) {
        if (intent?.type?.startsWith("image/") != true) return
        val incoming = when (intent.action) {
            Intent.ACTION_SEND -> {
                val uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_STREAM)
                }
                listOfNotNull(uri)
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java).orEmpty()
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM).orEmpty()
                }
            }
            else -> emptyList()
        }
        if (incoming.isNotEmpty()) {
            pendingSharedUris = (pendingSharedUris + incoming).distinct()
        }
    }
}

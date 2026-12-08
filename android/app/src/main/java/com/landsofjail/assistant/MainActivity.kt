package com.landsofjail.assistant

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import com.landsofjail.assistant.capture.ScreenCaptureConsentActivity
import com.landsofjail.assistant.data.GeminiAssistantRepository
import com.landsofjail.assistant.ui.LandsOfJailAssistantApp
import com.landsofjail.assistant.update.AppUpdateDownload
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {

    companion object {
        /** True only while the assistant activity is visible to the user. */
        val isAppInForeground = MutableStateFlow(false)
    }

    private var pendingSharedUri by mutableStateOf<Uri?>(null)
    private var openAllianceNotifications by mutableStateOf(false)
    private var updateReceiverRegistered = false

    private val updateDownloadReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action != AppUpdateDownload.ACTION_DOWNLOAD_COMPLETE) return
            val completedId = intent.getLongExtra(AppUpdateDownload.EXTRA_DOWNLOAD_ID, -1L)
            if (completedId != AppUpdateDownload.pendingDownloadId(this@MainActivity)) return

            val openedInstaller = runCatching {
                AppUpdateDownload.installDownloadedApk(this@MainActivity, completedId)
            }.getOrDefault(false)
            if (!openedInstaller) {
                Toast.makeText(
                    this@MainActivity,
                    "Téléchargement de la mise à jour impossible. Tu peux réessayer depuis la prochaine proposition.",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        SeasonalLauncherIcon.refresh(this)
        ContextCompat.registerReceiver(
            this,
            updateDownloadReceiver,
            IntentFilter(AppUpdateDownload.ACTION_DOWNLOAD_COMPLETE),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        updateReceiverRegistered = true
        enableEdgeToEdge()
        handleShareIntent(intent)
        ScreenCaptureConsentActivity.restorePendingCapture(applicationContext)

        val repository = GeminiAssistantRepository(
            backendBaseUrl = "https://land-of-jail-assistant-api.onrender.com" // API officielle Render ; les fonctions OCR et données locales restent prioritaires
        )

        setContent {
            val capturedScreen by ScreenCaptureConsentActivity.pendingCapture.collectAsState()
            LandsOfJailAssistantApp(
                repository = repository,
                sharedScreenshotUri = pendingSharedUri,
                onConsumeSharedUri = { pendingSharedUri = null },
                capturedScreenPayload = capturedScreen,
                openAllianceNotifications = openAllianceNotifications,
                onConsumeCapturedScreen = { ScreenCaptureConsentActivity.consumeCapture(applicationContext) }
            )
        }
    }

    override fun onDestroy() {
        if (updateReceiverRegistered) {
            unregisterReceiver(updateDownloadReceiver)
            updateReceiverRegistered = false
        }
        super.onDestroy()
    }

    override fun onResume() {
        super.onResume()
        SeasonalLauncherIcon.refresh(this)
        val pendingDownloadId = AppUpdateDownload.pendingDownloadId(this)
        if (pendingDownloadId > 0L) {
            runCatching {
                AppUpdateDownload.installDownloadedApk(this, pendingDownloadId)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        isAppInForeground.value = true
    }

    override fun onStop() {
        isAppInForeground.value = false
        super.onStop()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleShareIntent(intent)
    }

    private fun handleShareIntent(intent: Intent?) {
        if (intent?.getBooleanExtra("open_alliance_notifications", false) == true) {
            openAllianceNotifications = true
        }
        if (intent?.action == Intent.ACTION_SEND && intent.type?.startsWith("image/") == true) {
            val uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(Intent.EXTRA_STREAM)
            }
            if (uri != null) {
                pendingSharedUri = uri
            }
        }
    }
}

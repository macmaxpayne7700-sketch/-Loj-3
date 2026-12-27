package com.landsofjail.assistant

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import com.landsofjail.assistant.capture.CaptureInboxQuarantine
import com.landsofjail.assistant.capture.AnalysisImageRetentionWorker
import com.landsofjail.assistant.capture.ScreenCaptureConsentActivity
import com.landsofjail.assistant.data.BackupStorageCoordinator
import com.landsofjail.assistant.data.CloudProfileAutoSyncWorker
import com.landsofjail.assistant.data.GeminiAssistantRepository
import com.landsofjail.assistant.service.FcmPushManager
import com.landsofjail.assistant.ui.LandsOfJailAssistantApp

/** Fatal runtime, process and linkage failures must not be treated as an optional URI-grant failure. */
internal fun rethrowFatalShareIntentFailure(error: Throwable) {
    if (error is VirtualMachineError || error is ThreadDeath || error is LinkageError) throw error
}

internal fun isAllianceNotificationIntent(openAllianceNotifications: Boolean, messageId: String?): Boolean =
    openAllianceNotifications && !messageId.isNullOrBlank()

/** Only URIs whose provider grant was successfully persisted may survive process death in the inbox. */
internal fun persistableSharedScreenshotUris(
    incoming: List<Uri>,
    persistableGranted: Set<String>
): List<Uri> = incoming.filter { it.toString() in persistableGranted }.distinct()

/** Keep transient shares available in this process without writing their temporary URI to disk. */
internal fun pendingSharedScreenshotUris(
    currentPending: List<Uri>,
    incoming: List<Uri>
): List<Uri> = (currentPending + incoming).distinct()

/** Keep inbox entries that were not part of the batch confirmed durable by the analysis queue. */
internal fun remainingSharedScreenshotUris(
    currentInbox: List<String>,
    consumedUris: List<String>
): List<String> {
    val consumed = consumedUris.toSet()
    return currentInbox.filterNot { it in consumed }
}

class MainActivity : ComponentActivity() {

    private var pendingSharedUris by mutableStateOf<List<Uri>>(emptyList())
    private var allianceNotificationRequestCount by mutableStateOf(0)

    private val notifPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        getSharedPreferences("loj_notification_permission_v1", MODE_PRIVATE)
            .edit().putBoolean("requested", true).apply()
        // The initial authenticated callback may have attempted token sync before
        // POST_NOTIFICATIONS was granted. Retry only after an affirmative result;
        // FcmPushManager performs its own current-session checks.
        if (granted) FcmPushManager.syncToken(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        SeasonalLauncherIcon.refresh(this)
        AnalysisImageRetentionWorker.schedule(this)
        enableEdgeToEdge()
        // Restore shares that were received before a process restart but not yet
        // copied into the durable analysis queue.
        // Loading can quarantine malformed persisted inbox data and therefore writes
        // SharedPreferences. Keep that recovery write under the same lock as backup I/O.
        pendingSharedUris = BackupStorageCoordinator.withExclusive { loadPendingSharedUris() }
        handleShareIntent(intent)
        handleAllianceNotificationIntent(intent)

        val repository = GeminiAssistantRepository(
            backendBaseUrl = "https://land-of-jail-assistant-api.onrender.com"
        )

        setContent {
            val capturedScreen by ScreenCaptureConsentActivity.pendingCapture.collectAsState()
            LandsOfJailAssistantApp(
                repository = repository,
                sharedScreenshotUris = pendingSharedUris,
                onConsumeSharedUris = { consumedUris ->
                    // Remove only the batch confirmed durable by LandsOfJailApp.
                    // A newer share may have arrived while that batch was staging.
                    BackupStorageCoordinator.withExclusive {
                        val prefs = getSharedPreferences(SHARE_INBOX_PREFS, MODE_PRIVATE)
                        val consumed = consumedUris.map(Uri::toString)
                        val latestDurable = loadPendingSharedUris().map(Uri::toString)
                        val remainingDurable = remainingSharedScreenshotUris(latestDurable, consumed)
                        // Include transient in-memory shares too, so a newer share received
                        // during staging is not dropped when the older batch is consumed.
                        val remainingPending = remainingSharedScreenshotUris(
                            pendingSharedUris.map(Uri::toString),
                            consumed
                        )
                        val editor = prefs.edit()
                        if (remainingDurable.isEmpty()) editor.remove(SHARE_INBOX_KEY)
                        else editor.putString(SHARE_INBOX_KEY, org.json.JSONArray(remainingDurable).toString())
                        if (editor.commit()) {
                            pendingSharedUris = remainingPending.map(Uri::parse)
                        } else {
                            Toast.makeText(
                                this,
                                "Impossible de mettre à jour la boîte de réception des captures. Les éléments restent à récupérer.",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                },
                capturedScreenPayload = capturedScreen,
                onConsumeCapturedScreen = { ScreenCaptureConsentActivity.consumeCapture() },
                allianceNotificationRequestCount = allianceNotificationRequestCount,
                onAuthenticatedAccessGranted = { userId ->
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
                        PackageManager.PERMISSION_GRANTED
                    ) {
                        val permissionPrefs = getSharedPreferences("loj_notification_permission_v1", MODE_PRIVATE)
                        if (!permissionPrefs.getBoolean("requested", false)) {
                            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                    CloudProfileAutoSyncWorker.enqueue(this, userId)
                    FcmPushManager.syncToken(this)
                }
            )
        }
    }

    override fun onResume() {
        super.onResume()
        SeasonalLauncherIcon.refresh(this)
        // Authenticated cloud and push work is scheduled by the root gate only after
        // the Supabase session has been refreshed or its JWT expiry locally validated.
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleShareIntent(intent)
        handleAllianceNotificationIntent(intent)
    }

    private fun handleAllianceNotificationIntent(intent: Intent?) {
        val open = intent?.getBooleanExtra("open_alliance_notifications", false) == true
        val messageId = intent?.getStringExtra("alliance_message_id")
        if (isAllianceNotificationIntent(open, messageId)) {
            allianceNotificationRequestCount += 1
        }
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
            // A temporary content grant is valid only for this live delivery. Keep it
            // in memory for immediate staging, but never serialize its URI into preferences.
            val persistableGranted = linkedSetOf<String>()
            if (intent.flags and Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION != 0) {
                incoming.forEach { uri ->
                    try {
                        contentResolver.takePersistableUriPermission(
                            uri,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION
                        )
                        persistableGranted += uri.toString()
                    } catch (failure: Throwable) {
                        rethrowFatalShareIntentFailure(failure)
                        // Providers may advertise a persistable grant but refuse it.
                        // Such a URI remains a transient, in-memory-only share.
                    }
                }
            }
            val durableIncoming = persistableSharedScreenshotUris(incoming, persistableGranted)
            // Only confirmed persistable grants enter the durable inbox. Temporary shares
            // remain process-local and are staged immediately by the Compose import flow.
            BackupStorageCoordinator.withExclusive {
                val prefs = getSharedPreferences(SHARE_INBOX_PREFS, MODE_PRIVATE)
                val latest = loadPendingSharedUris()
                val nextDurable = (latest + durableIncoming).distinct()
                val committed = if (durableIncoming.isEmpty() && latest.isEmpty()) {
                    true
                } else {
                    prefs.edit()
                        .putString(SHARE_INBOX_KEY, org.json.JSONArray(nextDurable.map(Uri::toString)).toString())
                        .commit()
                }
                if (committed) {
                    pendingSharedUris = pendingSharedScreenshotUris(pendingSharedUris, incoming)
                } else {
                    // Do not lose the live delivery, but do not claim it is durable.
                    // The inbox commit failed, so none of this delivery is durable,
                    // even if the provider granted a persistable read permission.
                    pendingSharedUris = pendingSharedScreenshotUris(pendingSharedUris, incoming)
                    Toast.makeText(
                        this,
                        "Impossible d'enregistrer durablement certaines captures. Les captures temporaires doivent être traitées maintenant ou partagées à nouveau.",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }

    private fun loadPendingSharedUris(): List<Uri> {
        val prefs = getSharedPreferences(SHARE_INBOX_PREFS, MODE_PRIVATE)
        val stored = prefs.all[SHARE_INBOX_KEY] ?: return emptyList()
        val raw = stored as? String
        if (raw == null) {
            check(
                CaptureInboxQuarantine.preserveAndRemove(
                    prefs, SHARE_INBOX_KEY, SHARE_INBOX_CORRUPT_KEY, stored
                )
            ) {
                "Impossible de préserver l'ancienne boîte de réception des captures ; la valeur source est conservée."
            }
            return emptyList()
        }

        return try {
            val json = org.json.JSONArray(raw)
            val uris = ArrayList<Uri>(json.length())
            for (index in 0 until json.length()) {
                val value = json.get(index)
                require(value is String && value.isNotBlank()) {
                    "Entrée invalide dans la boîte de réception des captures."
                }
                uris += Uri.parse(value)
            }
            uris.distinct()
        } catch (failure: Exception) {
            // Append every corrupt value before removing it; if the bounded journal
            // cannot be extended, leave the original inbox untouched for manual recovery.
            check(
                CaptureInboxQuarantine.preserveAndRemove(
                    prefs, SHARE_INBOX_KEY, SHARE_INBOX_CORRUPT_KEY, raw
                )
            ) {
                "Impossible de préserver la boîte de réception endommagée ; la valeur source est conservée."
            }
            emptyList()
        }
    }

    companion object {
        private const val SHARE_INBOX_PREFS = "pending_shared_screenshot_inbox_v1"
        private const val SHARE_INBOX_KEY = "pending_uris"
        private const val SHARE_INBOX_CORRUPT_KEY = "pending_uris_corrupt_backup_v1"
    }
}

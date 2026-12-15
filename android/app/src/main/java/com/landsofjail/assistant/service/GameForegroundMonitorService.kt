package com.landsofjail.assistant.service

import android.annotation.SuppressLint
import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.landsofjail.assistant.MainActivity
import com.landsofjail.assistant.data.BackupStorageCoordinator
import com.landsofjail.assistant.capture.CapturedScreenPayload
import com.landsofjail.assistant.capture.CaptureInboxQuarantine
import com.landsofjail.assistant.capture.CaptureInboxValueParser
import com.landsofjail.assistant.capture.CaptureTempFileCleanup
import com.landsofjail.assistant.capture.ScreenCaptureConsentActivity
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs

/**
 * Copies one ImageReader frame and always releases the temporary padded bitmap,
 * including when the pixel buffer is incomplete or cropping fails.
 */
/** Returns the padded bitmap width only when the ImageReader row layout is safe. */
internal fun boundedCaptureBufferWidth(
    width: Int,
    height: Int,
    pixelStride: Int,
    rowStride: Int,
    maxPixels: Long = 12_000_000L
): Int? {
    if (width <= 0 || height <= 0 || pixelStride <= 0 || rowStride <= 0 || maxPixels <= 0L) {
        return null
    }
    val rowPadding = rowStride.toLong() - pixelStride.toLong() * width
    if (rowPadding < 0L) return null
    val paddedWidth = width.toLong() + rowPadding / pixelStride
    if (paddedWidth !in 1L..Int.MAX_VALUE.toLong()) return null
    val pixels = try {
        Math.multiplyExact(paddedWidth, height.toLong())
    } catch (_: ArithmeticException) {
        return null
    }
    return paddedWidth.toInt().takeIf { pixels <= maxPixels }
}

/** Reject unreasonable display dimensions before ImageReader allocates native buffers. */
internal fun isCaptureResolutionWithinLimit(
    width: Int,
    height: Int,
    maxPixels: Long = 12_000_000L
): Boolean {
    if (width <= 0 || height <= 0 || maxPixels <= 0L) return false
    val pixels = try {
        Math.multiplyExact(width.toLong(), height.toLong())
    } catch (_: ArithmeticException) {
        return false
    }
    return pixels <= maxPixels
}

internal fun copyAndCropCaptureBitmap(
    fullBitmap: Bitmap,
    buffer: java.nio.Buffer,
    width: Int,
    height: Int
): Bitmap {
    try {
        fullBitmap.copyPixelsFromBuffer(buffer)
        val cropped = Bitmap.createBitmap(fullBitmap, 0, 0, width, height)
        // Android may return the source instance when the requested crop covers the
        // entire bitmap. The finally block recycles the padded source, so make an
        // independent output copy in that case.
        return if (cropped === fullBitmap) {
            cropped.copy(fullBitmap.config ?: Bitmap.Config.ARGB_8888, false)
                ?: error("Impossible de copier l'image capturée.")
        } else {
            cropped
        }
    } finally {
        if (!fullBitmap.isRecycled) fullBitmap.recycle()
    }
}

/** Fatal runtime/process/linkage failures must not be hidden as recoverable capture/UI errors. */
internal fun rethrowFatalCaptureServiceFailure(error: Throwable) {
    if (error is VirtualMachineError || error is ThreadDeath || error is LinkageError) throw error
}

/** A one-shot capture must carry its originating profile; never guess a default profile. */
internal fun resolveCaptureProfileId(value: String?): String? =
    value?.takeIf { it.isNotBlank() && it == it.trim() }

class GameForegroundMonitorService : Service() {

    companion object {
        const val ACTION_START = "com.landsofjail.assistant.action.START_MONITORING"
        const val ACTION_STOP = "com.landsofjail.assistant.action.STOP_MONITORING"
        const val ACTION_CAPTURE_WITH_PROJECTION = "com.landsofjail.assistant.action.CAPTURE_WITH_PROJECTION"

        const val EXTRA_PACKAGE_FILTER = "extra_package_filter"
        const val EXTRA_ALWAYS_SHOW_FLOATING = "extra_always_show_floating"
        const val EXTRA_RESULT_CODE = "extra_result_code"
        const val EXTRA_RESULT_DATA = "extra_result_data"
        const val EXTRA_CAPTURE_PROFILE_ID = "extra_capture_profile_id"

        private const val CHANNEL_MONITOR_ID = "loj_monitor_channel"
        private const val CHANNEL_PROMPT_ID = "loj_prompt_channel"
        private const val NOTIF_MONITOR_ID = 1001
        private const val NOTIF_ANALYZE_PROMPT_ID = 1002

        private val _isRunning = MutableStateFlow(false)
        val isRunning = _isRunning.asStateFlow()

        private val _detectedGameForeground = MutableStateFlow(false)
        val detectedGameForeground = _detectedGameForeground.asStateFlow()

        fun start(
            context: Context,
            packageFilter: String,
            alwaysShowFloating: Boolean = true
        ) {
            val intent = Intent(context, GameForegroundMonitorService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_PACKAGE_FILTER, packageFilter)
                putExtra(EXTRA_ALWAYS_SHOW_FLOATING, alwaysShowFloating)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, GameForegroundMonitorService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }

        fun runSingleCapture(
            context: Context,
            resultCode: Int,
            resultData: Intent,
            profileId: String
        ) {
            val intent = Intent(context, GameForegroundMonitorService::class.java).apply {
                action = ACTION_CAPTURE_WITH_PROJECTION
                putExtra(EXTRA_RESULT_CODE, resultCode)
                putExtra(EXTRA_RESULT_DATA, resultData)
                putExtra(EXTRA_CAPTURE_PROFILE_ID, profileId)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var monitorJob: Job? = null
    private var targetFilter: String = UsageStatsDetector.DEFAULT_GAME_PACKAGE_KEYWORD
    private var alwaysShowFloating: Boolean = true
    private var isCapturingNow: Boolean = false
    private var isStopping: Boolean = false

    private var floatingContainer: LinearLayout? = null
    private var windowManager: WindowManager? = null

    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannels()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopMonitoringAndSelf()
                return START_NOT_STICKY
            }
            ACTION_CAPTURE_WITH_PROJECTION -> {
                // A second consent result can arrive while the first projection is
                // still being consumed. The service owns one projection/display/reader
                // at a time; replacing these fields would leak the first capture and
                // could publish competing frames for the same user action.
                if (isCapturingNow) {
                    return if (_isRunning.value) START_STICKY else START_NOT_STICKY
                }
                val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
                val resultData = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(EXTRA_RESULT_DATA)
                }
                if (resultCode == Activity.RESULT_OK && resultData != null) {
                    val profileId = resolveCaptureProfileId(
                        intent.getStringExtra(EXTRA_CAPTURE_PROFILE_ID)
                    )
                    if (profileId == null) {
                        Toast.makeText(
                            this,
                            "Capture refusée : profil d’origine introuvable. Relancez la capture depuis le profil souhaité.",
                            Toast.LENGTH_LONG
                        ).show()
                        // Do not stop a monitor that was already active. A newly
                        // created one-shot service must stop before the FGS deadline.
                        if (!_isRunning.value) stopSelf(startId)
                        return if (_isRunning.value) START_STICKY else START_NOT_STICKY
                    }
                    promoteAndCaptureSingleFrame(resultCode, resultData, profileId)
                } else if (!_isRunning.value) {
                    // startForegroundService() was used for this one-shot request.
                    // A canceled or malformed consent result must not leave a newly
                    // created service alive without calling startForeground(), or
                    // Android can terminate the app with ForegroundServiceDidNotStartInTimeException.
                    isCapturingNow = false
                    stopSelf(startId)
                }
                return if (_isRunning.value) START_STICKY else START_NOT_STICKY
            }
            ACTION_START, null -> {
                // UsageStats access is a special user-granted permission. Starting a
                // foreground service without it leaves a permanent notification while
                // the detector can never identify the game; also re-check after process
                // recreation or when the user revokes access in Android Settings.
                if (!UsageStatsDetector.hasUsageStatsPermission(this)) {
                    UsageStatsDetector.resetForegroundState()
                    monitorJob?.cancel()
                    monitorJob = null
                    _isRunning.value = false
                    _detectedGameForeground.value = false
                    removeFloatingAnalyzeBar()
                    (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
                        .cancel(NOTIF_ANALYZE_PROMPT_ID)
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    Toast.makeText(
                        this,
                        "Activez « Accès aux données d'utilisation » pour utiliser la détection du jeu.",
                        Toast.LENGTH_LONG
                    ).show()
                    stopSelf(startId)
                    return START_NOT_STICKY
                }

                targetFilter = intent?.getStringExtra(EXTRA_PACKAGE_FILTER)
                    ?: UsageStatsDetector.DEFAULT_GAME_PACKAGE_KEYWORD
                alwaysShowFloating = intent?.getBooleanExtra(EXTRA_ALWAYS_SHOW_FLOATING, true) ?: true

                startAsMonitoringForeground()
                startPollingUsageStats()
                return START_STICKY
            }
        }
        return START_NOT_STICKY
    }

    private fun startAsMonitoringForeground() {
        val fgType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }
        ServiceCompat.startForeground(
            this,
            NOTIF_MONITOR_ID,
            buildPersistentMonitoringNotification(),
            fgType
        )
    }

    private fun promoteAndCaptureSingleFrame(
        resultCode: Int,
        resultData: Intent,
        captureProfileId: String
    ) {
        val wasMonitoring = _isRunning.value
        isCapturingNow = true
        // Masquer la barre flottante pendant la capture pour obtenir un écran propre
        removeFloatingAnalyzeBar()

        // Obligatoire sur Android 14+ (API 34+) avant getMediaProjection()
        val projectionFgType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
        } else {
            0
        }
        ServiceCompat.startForeground(
            this,
            NOTIF_MONITOR_ID,
            buildPersistentMonitoringNotification(),
            projectionFgType
        )

        val projectionManager =
            getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        val projection = try {
            projectionManager.getMediaProjection(resultCode, resultData)
        } catch (error: Throwable) {
            rethrowFatalCaptureServiceFailure(error)
            null
        }

        if (projection == null) {
            isCapturingNow = false
            if (!wasMonitoring) stopSelf() else startAsMonitoringForeground()
            return
        }

        mediaProjection = projection
        val mainHandler = Handler(Looper.getMainLooper())
        var handled = false
        val timeoutRunnable = Runnable {
            if (!handled) {
                handled = true
                isCapturingNow = false
                releaseProjection()
                finishCaptureFlow(wasMonitoring)
            }
        }
        projection.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() {
                // The system can revoke projection independently (for example from
                // the privacy chip). Finish immediately instead of waiting for timeout.
                if (!handled && !isStopping) {
                    handled = true
                    mainHandler.removeCallbacks(timeoutRunnable)
                    isCapturingNow = false
                    releaseProjection()
                    finishCaptureFlow(wasMonitoring)
                }
            }
        }, mainHandler)

        val metrics = resources.displayMetrics
        val width = metrics.widthPixels.coerceAtLeast(1)
        val height = metrics.heightPixels.coerceAtLeast(1)
        val density = metrics.densityDpi

        if (!isCaptureResolutionWithinLimit(width, height)) {
            handled = true
            mainHandler.removeCallbacks(timeoutRunnable)
            isCapturingNow = false
            releaseProjection()
            Toast.makeText(
                this,
                "La résolution de l’écran est trop élevée pour une capture sûre sur cet appareil.",
                Toast.LENGTH_LONG
            ).show()
            finishCaptureFlow(wasMonitoring)
            return
        }

        mainHandler.postDelayed(timeoutRunnable, 3500L)

        // Attendre ~380ms que la fenêtre système d'autorisation se ferme complètement avant de capturer
        mainHandler.postDelayed({
            if (handled) return@postDelayed
            val activeProjection = mediaProjection ?: return@postDelayed

            val reader = try {
                ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 3)
            } catch (_: Exception) {
                handled = true
                mainHandler.removeCallbacks(timeoutRunnable)
                isCapturingNow = false
                releaseProjection()
                Toast.makeText(
                    this@GameForegroundMonitorService,
                    "Impossible de préparer la capture d’écran. Réessayez.",
                    Toast.LENGTH_LONG
                ).show()
                finishCaptureFlow(wasMonitoring)
                return@postDelayed
            }
            imageReader = reader

            virtualDisplay = try {
                activeProjection.createVirtualDisplay(
                    "LandsOfJailSingleCapture",
                    width,
                    height,
                    density,
                    DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                    reader.surface,
                    null,
                    mainHandler
                )
            } catch (_: Exception) {
                handled = true
                mainHandler.removeCallbacks(timeoutRunnable)
                isCapturingNow = false
                releaseProjection()
                Toast.makeText(
                    this@GameForegroundMonitorService,
                    "Android n’a pas pu démarrer la capture d’écran. Réessayez.",
                    Toast.LENGTH_LONG
                ).show()
                finishCaptureFlow(wasMonitoring)
                return@postDelayed
            }

            var attempts = 0
            reader.setOnImageAvailableListener({ r ->
                if (handled) return@setOnImageAvailableListener
                val image = r.acquireLatestImage() ?: return@setOnImageAvailableListener
                attempts++
                var savedCaptureUri: String? = null
                var inboxCommitted = false
                try {
                    val plane = image.planes[0]
                    val buffer = plane.buffer
                    val pixelStride = plane.pixelStride
                    val rowStride = plane.rowStride
                    val paddedWidth = boundedCaptureBufferWidth(
                        width, height, pixelStride, rowStride
                    ) ?: throw IllegalArgumentException("Disposition du tampon de capture invalide ou trop volumineuse.")

                    val fullBitmap = Bitmap.createBitmap(
                        paddedWidth,
                        height,
                        Bitmap.Config.ARGB_8888
                    )
                    val cropped = copyAndCropCaptureBitmap(fullBitmap, buffer, width, height)
                    var published = false
                    try {
                        // Si le tout premier frame est entièrement noir et qu'on a encore le temps, attendre le suivant
                        if (attempts == 1 && isBitmapMostlyBlank(cropped)) {
                            cropped.recycle()
                            return@setOnImageAvailableListener
                        }

                        handled = true
                        mainHandler.removeCallbacks(timeoutRunnable)

                        val stream = ByteArrayOutputStream()
                        check(cropped.compress(Bitmap.CompressFormat.JPEG, 88, stream)) {
                            "Impossible d'encoder la capture en JPEG."
                        }
                        val jpegBytes = stream.toByteArray()
                        require(jpegBytes.isNotEmpty()) { "La capture JPEG est vide." }
                        // Une capture sans fichier privé vérifié ne doit pas être publiée :
                        // elle serait impossible à restaurer après fermeture du processus.
                        // Serialize file creation and inbox publication as one backup-visible
                        // operation. An export cannot pass its inbox guard between these steps.
                        val activeProfileId = captureProfileId
                        val savedUri = BackupStorageCoordinator.withExclusive {
                            val uri = saveCaptureToInternalFile(jpegBytes)
                            require(uri.isNotBlank()) { "La capture n'a pas pu être enregistrée localement." }
                            savedCaptureUri = uri
                            val queuePreferences = getSharedPreferences("capture_analysis_queue_v1", Context.MODE_PRIVATE)
                            val pendingKey = "pending_screen_captures_$activeProfileId"
                            val legacyKey = "pending_screen_capture_$activeProfileId"
                            val quarantineKey = "pending_screen_captures_corrupt_backup_$activeProfileId"

                            val storedPending = queuePreferences.all[pendingKey]
                            val parsedPending = CaptureInboxValueParser.parse(storedPending)
                            if (parsedPending.isCorrupt && storedPending != null) {
                                check(
                                    CaptureInboxQuarantine.preserveAndRemove(
                                        queuePreferences,
                                        pendingKey,
                                        quarantineKey,
                                        storedPending,
                                        org.json.JSONArray(parsedPending.uris).toString()
                                    )
                                ) { "Impossible de préserver la file corrompue ; sa valeur source est conservée." }
                            }
                            val storedLegacy = queuePreferences.all[legacyKey]
                            val parsedLegacy = CaptureInboxValueParser.parse(storedLegacy)
                            val legacyPendingUri = when {
                                storedLegacy == null -> null
                                parsedLegacy.isCorrupt || parsedLegacy.uris.size != 1 -> {
                                    check(
                                        CaptureInboxQuarantine.preserveAndRemove(
                                            queuePreferences, legacyKey, quarantineKey, storedLegacy
                                        )
                                    ) { "Impossible de préserver l'ancienne capture ; sa valeur source est conservée." }
                                    null
                                }
                                else -> parsedLegacy.uris.singleOrNull()
                            }
                            val mergedPendingUris = (parsedPending.uris + listOfNotNull(legacyPendingUri, uri)).distinct()
                            check(
                                queuePreferences.edit()
                                    .putString(pendingKey, org.json.JSONArray(mergedPendingUris).toString())
                                    .remove(legacyKey)
                                    .commit()
                            ) { "Impossible d'enregistrer la capture pour sa reprise après fermeture." }
                            inboxCommitted = true
                            uri
                        }

                        // The durable JPEG is the source of truth; do not retain a second
                        // full-resolution bitmap or Base64 copy in the UI state.
                        if (!cropped.isRecycled) cropped.recycle()
                        ScreenCaptureConsentActivity.publishCapture(
                            CapturedScreenPayload(imageFileUri = savedUri, profileId = activeProfileId)
                        )
                        published = true
                    } finally {
                        if (!published && !cropped.isRecycled) cropped.recycle()
                    }
                } catch (_: Exception) {
                    // Before the inbox commit, the JPEG has no durable owner and is
                    // safe to remove. After commit, retain it for startup recovery.
                    if (!inboxCommitted) {
                        savedCaptureUri?.let {
                            ScreenCaptureConsentActivity.deleteStagedCaptureSource(applicationContext, it)
                        }
                    }
                    // A frame can fail during bitmap conversion, JPEG encoding,
                    // private-file persistence or durable queue commit. End this
                    // one-shot attempt cleanly instead of crashing the main thread.
                    handled = true
                    mainHandler.removeCallbacks(timeoutRunnable)
                    Toast.makeText(
                        this@GameForegroundMonitorService,
                        "La capture n’a pas pu être enregistrée. Réessayez.",
                        Toast.LENGTH_LONG
                    ).show()
                } finally {
                    image.close()
                    if (handled) {
                        isCapturingNow = false
                        releaseProjection()
                        finishCaptureFlow(wasMonitoring)
                    }
                }
            }, mainHandler)
        }, 380L)
    }

    private fun finishCaptureFlow(wasMonitoring: Boolean) {
        if (wasMonitoring) {
            startAsMonitoringForeground()
        } else {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
        openAssistantDashboard()
    }

    private fun isBitmapMostlyBlank(bitmap: Bitmap): Boolean {
        val samplePts = listOf(
            bitmap.width / 4 to bitmap.height / 4,
            bitmap.width / 2 to bitmap.height / 2,
            (bitmap.width * 3) / 4 to (bitmap.height * 3) / 4
        )
        var nonBlack = 0
        for ((px, py) in samplePts) {
            val c = bitmap.getPixel(px.coerceIn(0, bitmap.width - 1), py.coerceIn(0, bitmap.height - 1))
            val r = (c shr 16) and 0xFF
            val g = (c shr 8) and 0xFF
            val b = c and 0xFF
            if (r + g + b > 24) nonBlack++
        }
        return nonBlack == 0
    }

    private fun saveCaptureToInternalFile(jpegBytes: ByteArray): String {
        require(jpegBytes.isNotEmpty()) { "La capture JPEG est vide." }
        val dir = File(filesDir, "captures").apply {
            check(isDirectory || mkdirs()) { "Impossible de créer le dossier des captures." }
        }
        CaptureTempFileCleanup.deleteAbandoned(dir)
        // Écrire d'abord dans un fichier temporaire pour ne jamais exposer un JPEG partiel.
        val temporaryFile = File.createTempFile("capture_", ".tmp", dir)
        val outFile = File(
            dir,
            "capture_${System.currentTimeMillis()}_${System.nanoTime()}.jpg"
        )
        try {
            FileOutputStream(temporaryFile).use { fos ->
                fos.write(jpegBytes)
                fos.fd.sync()
            }
            check(temporaryFile.length() == jpegBytes.size.toLong()) {
                "La capture JPEG n'a pas été écrite intégralement."
            }
            check(temporaryFile.renameTo(outFile)) {
                "Impossible de finaliser le fichier de capture."
            }
            // Ne pas supprimer automatiquement les anciennes captures :
            // sans file durable, elles peuvent encore être en attente d'analyse
            // ou de reprise après la mort du processus.
            return Uri.fromFile(outFile).toString()
        } catch (failure: Throwable) {
            outFile.delete()
            throw failure
        } finally {
            if (temporaryFile.exists()) temporaryFile.delete()
        }
    }

    private fun openAssistantDashboard() {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
            )
        }
        startActivity(intent)
    }

    private fun releaseProjection() {
        try {
            virtualDisplay?.release()
        } catch (error: Throwable) {
            rethrowFatalCaptureServiceFailure(error)
        }
        try {
            imageReader?.close()
        } catch (error: Throwable) {
            rethrowFatalCaptureServiceFailure(error)
        }
        try {
            mediaProjection?.stop()
        } catch (error: Throwable) {
            rethrowFatalCaptureServiceFailure(error)
        }
        virtualDisplay = null
        imageReader = null
        mediaProjection = null
    }

    private fun startPollingUsageStats() {
        _isRunning.value = true
        monitorJob?.cancel()
        monitorJob = serviceScope.launch {
            var wasGameInForeground = false
            while (isActive) {
                // Android lets the user revoke Usage Access while this service is
                // already running. Do not leave a foreground detector polling forever
                // with no ability to observe the game.
                if (!UsageStatsDetector.hasUsageStatsPermission(applicationContext)) {
                    Toast.makeText(
                        this@GameForegroundMonitorService,
                        "Accès aux données d'utilisation révoqué : détection arrêtée.",
                        Toast.LENGTH_LONG
                    ).show()
                    stopMonitoringAndSelf()
                    break
                }
                val fgPkg = try {
                    withContext(Dispatchers.IO) {
                        UsageStatsDetector.getRecentForegroundPackage(applicationContext)
                    }
                } catch (_: SecurityException) {
                    // Usage Access can be revoked after the permission pre-check but
                    // before UsageStatsManager.queryEvents(). Treat this as a revoked
                    // capability, not as an empty event list or a background transition.
                    Toast.makeText(
                        this@GameForegroundMonitorService,
                        "Accès aux données d'utilisation révoqué : détection arrêtée.",
                        Toast.LENGTH_LONG
                    ).show()
                    stopMonitoringAndSelf()
                    break
                }
                // Ne jamais réutiliser un ancien package si UsageStats ne confirme
                // plus le premier plan : cela pourrait laisser le jeu détecté en arrière-plan.
                val effectivePkg = fgPkg
                val isSelfForeground = effectivePkg == applicationContext.packageName
                val isGameNow = UsageStatsDetector.isLandsOfJailPackage(effectivePkg, targetFilter)
                _detectedGameForeground.value = isGameNow

                if (isGameNow && !wasGameInForeground) {
                    showAnalyzePromptNotification()
                }

                // Ne jamais masquer le TopAppBar de notre propre appli avec la barre flottante,
                // mais toujours la garder visible au-dessus du jeu / des autres apps.
                if (isCapturingNow || isSelfForeground) {
                    removeFloatingAnalyzeBar()
                } else if (isGameNow || alwaysShowFloating) {
                    showFloatingAnalyzeBarIfAllowed()
                } else {
                    removeFloatingAnalyzeBar()
                }

                wasGameInForeground = isGameNow
                delay(1800L)
            }
        }
    }

    private fun showAnalyzePromptNotification() {
        val analyzeIntent = Intent(this, ScreenCaptureConsentActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val analyzePendingIntent = PendingIntent.getActivity(
            this,
            201,
            analyzeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, CHANNEL_PROMPT_ID)
            .setSmallIcon(android.R.drawable.ic_menu_camera)
            .setContentTitle("Lands of Jail détecté au premier plan")
            .setContentText("Appuyez sur « Analyser l’écran » pour lancer une capture ponctuelle autorisée.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .addAction(0, "Analyser l’écran", analyzePendingIntent)
            .addAction(0, "Arrêter la détection", buildStopPendingIntent())
            .build()

        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIF_ANALYZE_PROMPT_ID, notification)
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun showFloatingAnalyzeBarIfAllowed() {
        if (!Settings.canDrawOverlays(this) || floatingContainer != null) return
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 24
            y = 180
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(0xEE121826.toInt())
            setPadding(12, 10, 12, 10)
        }

        val analyzeBtn = Button(this).apply {
            text = "Analyser l’écran"
            textSize = 12f
            isAllCaps = false
            setBackgroundColor(0xFFF59E0B.toInt())
            setTextColor(0xFF0B0F17.toInt())
            setPadding(24, 10, 24, 10)
        }

        val stopBtn = Button(this).apply {
            text = "✕"
            textSize = 12f
            setBackgroundColor(0xFF1E293B.toInt())
            setTextColor(0xFFF8FAFC.toInt())
            setPadding(18, 10, 18, 10)
            setOnClickListener {
                stopMonitoringAndSelf()
            }
        }

        val dragListener = object : View.OnTouchListener {
            private var startX = 0
            private var startY = 0
            private var touchStartX = 0f
            private var touchStartY = 0f
            private var moved = false

            override fun onTouch(v: View, event: MotionEvent): Boolean {
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        startX = params.x
                        startY = params.y
                        touchStartX = event.rawX
                        touchStartY = event.rawY
                        moved = false
                        return true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = (event.rawX - touchStartX).toInt()
                        val dy = (event.rawY - touchStartY).toInt()
                        if (abs(dx) > 10 || abs(dy) > 10) {
                            moved = true
                            params.x = startX + dx
                            params.y = startY + dy
                            try {
                                windowManager?.updateViewLayout(container, params)
                            } catch (error: Throwable) {
                                rethrowFatalCaptureServiceFailure(error)
                            }
                        }
                        return true
                    }
                    MotionEvent.ACTION_UP -> {
                        if (!moved && v === analyzeBtn) {
                            val captureIntent = Intent(
                                this@GameForegroundMonitorService,
                                ScreenCaptureConsentActivity::class.java
                            ).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            startActivity(captureIntent)
                        }
                        return true
                    }
                }
                return false
            }
        }

        analyzeBtn.setOnTouchListener(dragListener)
        container.setOnTouchListener(dragListener)

        container.addView(analyzeBtn)
        container.addView(stopBtn)

        try {
            windowManager?.addView(container, params)
            floatingContainer = container
        } catch (error: Throwable) {
            rethrowFatalCaptureServiceFailure(error)
            floatingContainer = null
        }
    }

    private fun removeFloatingAnalyzeBar() {
        floatingContainer?.let { view ->
            try {
                windowManager?.removeView(view)
            } catch (error: Throwable) {
                rethrowFatalCaptureServiceFailure(error)
            }
            floatingContainer = null
        }
    }

    private fun buildPersistentMonitoringNotification(): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            101,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val analyzeIntent = PendingIntent.getActivity(
            this,
            103,
            Intent(this, ScreenCaptureConsentActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_MONITOR_ID)
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .setContentTitle("Lands of Jail Assistant actif")
            .setContentText("Bouton prêt. Aucune capture sans votre accord.")
            .setOngoing(true)
            .setContentIntent(openAppIntent)
            .addAction(0, "Analyser l’écran", analyzeIntent)
            .addAction(0, "Arrêter la détection", buildStopPendingIntent())
            .build()
    }

    private fun buildStopPendingIntent(): PendingIntent {
        val stopIntent = Intent(this, GameForegroundMonitorService::class.java).apply {
            action = ACTION_STOP
        }
        return PendingIntent.getService(
            this,
            102,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun stopMonitoringAndSelf() {
        UsageStatsDetector.resetForegroundState()
        isStopping = true
        isCapturingNow = false
        monitorJob?.cancel()
        releaseProjection()
        removeFloatingAnalyzeBar()
        _isRunning.value = false
        _detectedGameForeground.value = false
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancel(NOTIF_ANALYZE_PROMPT_ID)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        UsageStatsDetector.resetForegroundState()
        isStopping = true
        isCapturingNow = false
        monitorJob?.cancel()
        releaseProjection()
        removeFloatingAnalyzeBar()
        _isRunning.value = false
        // The prompt notification is independent of the foreground-service
        // notification and must not survive a normal service teardown.
        (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
            .cancel(NOTIF_ANALYZE_PROMPT_ID)
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_MONITOR_ID,
                    "Détection du jeu",
                    NotificationManager.IMPORTANCE_LOW
                )
            )
            nm.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_PROMPT_ID,
                    "Bouton Analyser l’écran",
                    NotificationManager.IMPORTANCE_HIGH
                )
            )
        }
    }
}

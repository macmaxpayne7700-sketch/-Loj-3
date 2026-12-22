package com.landsofjail.assistant.capture

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.landsofjail.assistant.data.BackupStorageCoordinator
import com.landsofjail.assistant.ui.OrphanedAnalysisCaptureCleanup
import com.landsofjail.assistant.ui.OrphanedCaptureSourceCleanup
import java.io.File
import java.util.concurrent.TimeUnit

/** Periodic local-only retention pass; it continues while the app process is closed. */
class AnalysisImageRetentionWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result = try {
        BackupStorageCoordinator.withExclusive {
            val profiles = applicationContext.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
            val queues = applicationContext.getSharedPreferences("capture_analysis_queue_v1", Context.MODE_PRIVATE)
            val pendingCaptureInbox = applicationContext.getSharedPreferences(
                "pending_shared_screenshot_inbox_v1", Context.MODE_PRIVATE
            )
            OrphanedAnalysisCaptureCleanup.purgeExpiredAnalysisImages(
                applicationContext, queues, profiles
            )
            OrphanedAnalysisCaptureCleanup.deleteAbandoned(
                applicationContext, queues, profiles,
                maxAgeMillis = 48L * 60L * 60L * 1000L
            )
            CaptureTempFileCleanup.deleteAbandoned(
                File(applicationContext.filesDir, "captures"),
                maxAgeMillis = 48L * 60L * 60L * 1000L
            )
            OrphanedCaptureSourceCleanup.deleteAbandoned(
                applicationContext, pendingCaptureInbox,
                maxAgeMillis = 48L * 60L * 60L * 1000L
            )
        }
        Result.success()
    } catch (error: Exception) {
        if (error is kotlinx.coroutines.CancellationException) throw error
        Result.retry()
    }

    companion object {
        private const val UNIQUE_NAME = "analysis-image-retention-48h"

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<AnalysisImageRetentionWorker>(
                12, TimeUnit.HOURS
            ).build()
            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                UNIQUE_NAME, ExistingPeriodicWorkPolicy.UPDATE, request
            )
        }
    }
}

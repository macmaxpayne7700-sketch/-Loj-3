package com.landsofjail.assistant.update

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment

/**
 * Downloads an update only after the user has accepted the in-app prompt.
 * Android's package installer remains responsible for the final install consent.
 */
object AppUpdateDownload {
    const val ACTION_DOWNLOAD_COMPLETE = DownloadManager.ACTION_DOWNLOAD_COMPLETE
    const val EXTRA_DOWNLOAD_ID = DownloadManager.EXTRA_DOWNLOAD_ID
    private const val MIME_APK = "application/vnd.android.package-archive"
    private const val PREFS = "app_update_check_v1"
    private const val PENDING_DOWNLOAD_ID = "pending_download_id"

    fun enqueue(context: Context, update: AppUpdateInfo): Long {
        require(update.apkUrl.startsWith("https://github.com/Macfly125/Land-of-jail-assistante-/releases/download/")) {
            "URL de mise à jour non autorisée"
        }
        val request = DownloadManager.Request(Uri.parse(update.apkUrl))
            .setTitle("Lands of Jail Assistant ${update.versionName}")
            .setDescription("Téléchargement de la mise à jour")
            .setMimeType(MIME_APK)
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setAllowedOverMetered(true)
            .setAllowedOverRoaming(false)
            .setDestinationInExternalFilesDir(
                context,
                Environment.DIRECTORY_DOWNLOADS,
                "lands-of-jail-assistant-${update.versionCode}.apk"
            )
        val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val id = manager.enqueue(request)
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putLong(PENDING_DOWNLOAD_ID, id)
            .apply()
        return id
    }

    fun pendingDownloadId(context: Context): Long =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getLong(PENDING_DOWNLOAD_ID, -1L)

    fun installDownloadedApk(context: Context, downloadId: Long): Boolean {
        if (downloadId <= 0L || pendingDownloadId(context) != downloadId) return false
        val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val cursor = manager.query(DownloadManager.Query().setFilterById(downloadId))
        if (cursor == null) {
            clearPendingDownload(context)
            return false
        }
        val status = cursor.use {
            if (it.moveToFirst()) {
                it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
            } else {
                null
            }
        }
        if (status == null || status == DownloadManager.STATUS_FAILED) {
            clearPendingDownload(context)
            return false
        }
        if (status != DownloadManager.STATUS_SUCCESSFUL) return false
        val apkUri = manager.getUriForDownloadedFile(downloadId) ?: run {
            clearPendingDownload(context)
            return false
        }
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, MIME_APK)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(installIntent)
        clearPendingDownload(context)
        return true
    }

    private fun clearPendingDownload(context: Context) {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .remove(PENDING_DOWNLOAD_ID)
            .apply()
    }
}

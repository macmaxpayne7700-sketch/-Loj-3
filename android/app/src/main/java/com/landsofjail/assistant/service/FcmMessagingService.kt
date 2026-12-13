package com.landsofjail.assistant.service

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.landsofjail.assistant.MainActivity
import com.landsofjail.assistant.data.SupabaseAuthRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.UUID

/** Fatal runtime, process and linkage failures must never be downgraded to an unavailable push service. */
internal fun rethrowFatalFcmFailure(error: Throwable) {
    if (error is VirtualMachineError || error is ThreadDeath || error is LinkageError) throw error
}

object FcmPushManager {
    private const val PREFS = "loj_fcm_installation"
    private const val DEVICE_ID = "device_id"
    private const val CHANNEL_ID = "alliance_announcements"

    fun isConfigured(context: Context): Boolean =
        runCatching { FirebaseApp.getApps(context).isNotEmpty() }
            .onFailure(::rethrowFatalFcmFailure)
            .getOrDefault(false)

    fun hasNotificationPermission(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED

    fun syncToken(context: Context) {
        if (!isConfigured(context) || !hasNotificationPermission(context)) return
        if (SupabaseAuthRepository(context.applicationContext).currentSession() == null) return
        runCatching { FirebaseMessaging.getInstance().token }
            .onSuccess { task ->
                task.addOnSuccessListener { token -> registerToken(context.applicationContext, token) }
                    .addOnFailureListener { error ->
                        Log.w("FcmPush", "Unable to retrieve FCM token", error)
                    }
            }
            .onFailure { error ->
                rethrowFatalFcmFailure(error)
                Log.w("FcmPush", "Firebase Messaging is not available", error)
            }
    }

    fun registerToken(context: Context, token: String) {
        if (token.isBlank() || !hasNotificationPermission(context)) return
        if (SupabaseAuthRepository(context.applicationContext).currentSession() == null) return
        val preferences = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val deviceId = preferences.getString(DEVICE_ID, null) ?: runCatching {
            UUID.randomUUID().toString().also {
                check(preferences.edit().putString(DEVICE_ID, it).commit())
            }
        }.getOrElse { error ->
            rethrowFatalFcmFailure(error)
            Log.w("FcmPush", "Unable to persist this installation ID", error)
            return
        }
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            SupabaseAuthRepository(context.applicationContext)
                .registerFcmToken(token, deviceId)
                .onFailure { error ->
                    rethrowFatalFcmFailure(error)
                    Log.w("FcmPush", "Unable to register FCM token", error)
                }
        }
    }

    internal const val NOTIFICATION_CHANNEL_ID = CHANNEL_ID
}

class FcmMessagingService : FirebaseMessagingService() {
    override fun onNewToken(token: String) {
        super.onNewToken(token)
        FcmPushManager.registerToken(applicationContext, token)
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val body = message.notification?.body
            ?: message.data["body"]
        if (!shouldDisplayAlliancePush(
                hasNotificationPermission = FcmPushManager.hasNotificationPermission(this),
                hasActiveSession = SupabaseAuthRepository(applicationContext).currentSession() != null,
                hasMessageBody = !body.isNullOrBlank()
            )
        ) return

        val title = message.notification?.title
            ?: message.data["title"]
            ?: "Nouvelle annonce de l'alliance"

        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(
                    FcmPushManager.NOTIFICATION_CHANNEL_ID,
                    "Annonces de l'alliance",
                    NotificationManager.IMPORTANCE_DEFAULT
                )
            )
        }

        val openApp = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra("open_alliance_notifications", true)
            putExtra("alliance_message_id", message.data["message_id"].orEmpty())
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            message.data["message_id"]?.hashCode() ?: title.hashCode(),
            openApp,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(
            this,
            FcmPushManager.NOTIFICATION_CHANNEL_ID
        )
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        manager.notify(message.data["message_id"]?.hashCode() ?: title.hashCode(), notification)
    }
}

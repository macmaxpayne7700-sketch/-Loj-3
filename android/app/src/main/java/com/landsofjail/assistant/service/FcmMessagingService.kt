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
import com.landsofjail.assistant.data.isValidSupabaseUserId
import com.landsofjail.assistant.data.isSupabaseAccessTokenValid
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.UUID

/** Fatal runtime, process and linkage failures must never be downgraded to an unavailable push service. */
internal fun rethrowFatalFcmFailure(error: Throwable) {
    if (error is VirtualMachineError || error is ThreadDeath || error is LinkageError) throw error
}


internal data class FcmFallbackLabels(val title: String, val channel: String, val body: String)

private const val MAX_FCM_PROFILE_PREFERENCES_CHARS = 1_048_576

/** Reads the active profile language without running migrations or writing preferences. */
internal fun resolveFcmFallbackLabels(rawProfiles: String?, activeProfileId: String?): FcmFallbackLabels {
    val language = if (!rawProfiles.isNullOrBlank() &&
        rawProfiles.length <= MAX_FCM_PROFILE_PREFERENCES_CHARS &&
        !activeProfileId.isNullOrBlank()
    ) {
        runCatching {
            val profiles = org.json.JSONArray(rawProfiles)
            (0 until profiles.length()).asSequence()
                .mapNotNull { profiles.optJSONObject(it) }
                .firstOrNull { it.optString("id") == activeProfileId }
                ?.optString("languageCode")
                ?.lowercase(java.util.Locale.ROOT)
        }.getOrNull()
    } else null

    return when (language) {
        "tr" -> FcmFallbackLabels("Yeni ittifak duyurusu", "İttifak duyuruları", "Duyuruyu görüntülemek için uygulamayı aç.")
        "ru" -> FcmFallbackLabels("Новое объявление альянса", "Объявления альянса", "Откройте приложение, чтобы посмотреть объявление.")
        "zh-cn", "zh" -> FcmFallbackLabels("新的联盟公告", "联盟公告", "打开应用查看公告。")
        "de" -> FcmFallbackLabels("Neue Allianzankündigung", "Allianzankündigungen", "Öffne die App, um die Ankündigung zu sehen.")
        "en" -> FcmFallbackLabels("New alliance announcement", "Alliance announcements", "Open the app to view the announcement.")
        "it" -> FcmFallbackLabels("Nuovo annuncio dell'alleanza", "Annunci dell'alleanza", "Apri l'app per visualizzare l'annuncio.")
        "ja" -> FcmFallbackLabels("同盟の新しいお知らせ", "同盟のお知らせ", "アプリを開いてお知らせを確認してください。")
        "ko" -> FcmFallbackLabels("새 연맹 공지", "연맹 공지", "앱을 열어 공지를 확인하세요.")
        else -> FcmFallbackLabels("Nouvelle annonce de l'alliance", "Annonces de l'alliance", "Ouvre l’application pour consulter l’annonce.")
    }
}

internal fun isFcmAccountSessionValid(userId: String?, accessTokenValid: Boolean): Boolean =
    userId?.let(::isValidSupabaseUserId) == true && accessTokenValid

internal fun hasActiveFcmAccountSession(context: Context): Boolean {
    val session = SupabaseAuthRepository(context.applicationContext).currentSession()
    return isFcmAccountSessionValid(
        session?.user_id,
        session?.let { isSupabaseAccessTokenValid(it.access_token, System.currentTimeMillis()) } == true
    )
}

private fun readFcmFallbackLabels(context: Context): FcmFallbackLabels {
    val preferences = context.getSharedPreferences("loj_assistant", Context.MODE_PRIVATE)
    val rawProfiles = runCatching { preferences.getString("player_profiles_v1", null) }
        .onFailure(::rethrowFatalFcmFailure).getOrNull()
    val activeProfileId = runCatching { preferences.getString("active_profile_id", "profile-main") }
        .onFailure(::rethrowFatalFcmFailure).getOrNull()
    return resolveFcmFallbackLabels(rawProfiles, activeProfileId)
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
        if (!hasActiveFcmAccountSession(context)) return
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
        if (!hasActiveFcmAccountSession(context)) return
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
        // Push payloads are intentionally content-free. A member can leave after the
        // server membership check but before FCM delivery; only the RLS-protected inbox
        // may reveal the announcement text.
        val messageId = message.data["message_id"].orEmpty()
        val activeUserId = SupabaseAuthRepository(applicationContext).currentSession()
            ?.takeIf {
                isFcmAccountSessionValid(
                    it.user_id,
                    isSupabaseAccessTokenValid(it.access_token, System.currentTimeMillis())
                )
            }?.user_id
        val recipientUserId = message.data["recipient_user_id"]
        if (!shouldDisplayAlliancePush(
                hasNotificationPermission = FcmPushManager.hasNotificationPermission(this),
                activeUserId = activeUserId,
                recipientUserId = recipientUserId,
                hasMessageId = messageId.isNotBlank()
            )
        ) return

        val fallbackLabels = readFcmFallbackLabels(applicationContext)
        val title = fallbackLabels.title
        val body = fallbackLabels.body

        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(
                    FcmPushManager.NOTIFICATION_CHANNEL_ID,
                    fallbackLabels.channel,
                    NotificationManager.IMPORTANCE_DEFAULT
                )
            )
        }

        val openApp = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra("open_alliance_notifications", true)
            putExtra("alliance_message_id", messageId)
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            messageId.hashCode(),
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

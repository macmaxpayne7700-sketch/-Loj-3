package com.landsofjail.assistant.ui

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import com.landsofjail.assistant.model.AppLanguage

internal data class GuestAccessWindow(
    val remainingMillis: Long,
    val expired: Boolean
)

internal fun guestAccessLabel(language: AppLanguage, remainingSeconds: Long): String {
    val time = "${remainingSeconds / 60}:${(remainingSeconds % 60).toString().padStart(2, '0')}"
    return when (language) {
        AppLanguage.FR -> "Mode découverte · $time restantes"
        AppLanguage.EN -> "Discovery mode · $time remaining"
        AppLanguage.DE -> "Entdeckungsmodus · $time verbleibend"
        AppLanguage.TR -> "Keşif modu · $time kaldı"
        AppLanguage.RU -> "Режим ознакомления · осталось $time"
        AppLanguage.ZH -> "体验模式 · 还剩 $time"
        AppLanguage.IT -> "Modalità scoperta · restano $time"
    }
}

internal fun authGateTitle(language: AppLanguage): String = when (language) {
    AppLanguage.FR -> "Connexion obligatoire"
    AppLanguage.EN -> "Sign-in required"
    AppLanguage.DE -> "Anmeldung erforderlich"
    AppLanguage.TR -> "Giriş gerekli"
    AppLanguage.RU -> "Требуется вход"
    AppLanguage.ZH -> "需要登录"
    AppLanguage.IT -> "Accesso richiesto"
}

internal fun authGateMessage(language: AppLanguage): String = when (language) {
    AppLanguage.FR -> "La période de découverte de deux minutes est terminée. Connecte-toi ou crée un compte pour continuer."
    AppLanguage.EN -> "Your two-minute discovery period has ended. Sign in or create an account to continue."
    AppLanguage.DE -> "Deine zweiminütige Testphase ist beendet. Melde dich an oder erstelle ein Konto, um fortzufahren."
    AppLanguage.TR -> "İki dakikalık keşif süren sona erdi. Devam etmek için giriş yap veya hesap oluştur."
    AppLanguage.RU -> "Двухминутный ознакомительный период завершён. Войдите или создайте аккаунт, чтобы продолжить."
    AppLanguage.ZH -> "两分钟体验时间已结束。请登录或创建账户以继续使用。"
    AppLanguage.IT -> "Il periodo di prova di due minuti è terminato. Accedi o crea un account per continuare."
}

internal fun guestAccessRemainingMillis(
    storedRemainingMillis: Long,
    elapsedSinceBaselineMillis: Long,
    wallSinceLastCheckMillis: Long,
    rebootDetected: Boolean
): Long {
    if (storedRemainingMillis <= 0L || wallSinceLastCheckMillis < 0L) return 0L
    val elapsed = if (rebootDetected) wallSinceLastCheckMillis else elapsedSinceBaselineMillis
    if (elapsed < 0L) return 0L
    return (storedRemainingMillis - elapsed).coerceAtLeast(0L)
}

/**
 * One two-minute discovery window per installation data set.
 *
 * Monotonic time is authoritative during one boot. After a reboot, wall time
 * bridges the interval; moving the device clock backwards expires the window
 * rather than granting extra access. Clearing app data or reinstalling resets
 * Android app storage and cannot be prevented by a local-only gate.
 */
internal object GuestAccessGate {
    const val DURATION_MILLIS = 2 * 60 * 1000L
    private const val PREFS = "loj_first_launch_access_v1"
    private const val KEY_INITIALIZED = "initialized"
    private const val KEY_REMAINING = "remaining_ms"
    private const val KEY_BASELINE_ELAPSED = "baseline_elapsed_ms"
    private const val KEY_LAST_WALL = "last_wall_ms"
    private const val KEY_EXPIRED = "expired"
    private const val KEY_BOOT_COUNT = "boot_count"

    @Synchronized
    fun expire(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        check(
            prefs.edit()
                .putBoolean(KEY_INITIALIZED, true)
                .putLong(KEY_REMAINING, 0L)
                .putBoolean(KEY_EXPIRED, true)
                .commit()
        ) { "Impossible de verrouiller définitivement l'accès découverte." }
    }

    @Synchronized
    fun evaluate(context: Context): GuestAccessWindow {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val wallNow = System.currentTimeMillis()
        val elapsedNow = SystemClock.elapsedRealtime()
        val bootCount = runCatching { Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT) }.getOrDefault(-1)
        if (!prefs.getBoolean(KEY_INITIALIZED, false)) {
            val saved = prefs.edit()
                .putBoolean(KEY_INITIALIZED, true)
                .putLong(KEY_REMAINING, DURATION_MILLIS)
                .putLong(KEY_BASELINE_ELAPSED, elapsedNow)
                .putLong(KEY_LAST_WALL, wallNow)
                .putInt(KEY_BOOT_COUNT, bootCount)
                .putBoolean(KEY_EXPIRED, false)
                .commit()
            check(saved) { "Impossible d'enregistrer le démarrage initial de l'accès découverte." }
            return GuestAccessWindow(DURATION_MILLIS, false)
        }
        if (prefs.getBoolean(KEY_EXPIRED, false)) return GuestAccessWindow(0L, true)

        val baselineElapsed = prefs.getLong(KEY_BASELINE_ELAPSED, -1L)
        val lastWall = prefs.getLong(KEY_LAST_WALL, -1L)
        val storedRemaining = prefs.getLong(KEY_REMAINING, 0L)
        val previousBootCount = prefs.getInt(KEY_BOOT_COUNT, -1)
        val rebootDetected = (bootCount >= 0 && previousBootCount >= 0 && bootCount != previousBootCount) ||
            baselineElapsed < 0L || elapsedNow < baselineElapsed
        val wallDelta = wallNow - lastWall
        val elapsedDelta = elapsedNow - baselineElapsed
        val remaining = guestAccessRemainingMillis(
            storedRemainingMillis = storedRemaining,
            elapsedSinceBaselineMillis = elapsedDelta,
            wallSinceLastCheckMillis = wallDelta,
            rebootDetected = rebootDetected
        )
        val expired = remaining <= 0L
        val editor = prefs.edit()
            .putLong(KEY_REMAINING, remaining)
            .putLong(KEY_LAST_WALL, maxOf(lastWall, wallNow))
            .putInt(KEY_BOOT_COUNT, bootCount)
            .putBoolean(KEY_EXPIRED, expired)
        editor.putLong(KEY_BASELINE_ELAPSED, elapsedNow)
        check(editor.commit()) { "Impossible d'enregistrer l'état de l'accès découverte." }
        return GuestAccessWindow(remaining, expired)
    }
}

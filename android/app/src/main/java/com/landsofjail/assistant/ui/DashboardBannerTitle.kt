package com.landsofjail.assistant.ui

import com.landsofjail.assistant.model.AppLanguage

/** Localized title displayed over the dashboard prison banner. */
internal fun dashboardBannerTitle(language: AppLanguage): String = when (language) {
    AppLanguage.FR -> "ASSISTANT LAND OF JAIL"
    AppLanguage.EN -> "LAND OF JAIL ASSISTANT"
    AppLanguage.DE -> "LAND-OF-JAIL-ASSISTENT"
    AppLanguage.TR -> "LAND OF JAIL ASİSTANI"
    AppLanguage.RU -> "ПОМОЩНИК LAND OF JAIL"
    AppLanguage.ZH -> "LAND OF JAIL 助手"
    AppLanguage.IT -> "ASSISTENTE LAND OF JAIL"
}

/** Responsive prison-banner height in dp, based on the available content width. */
internal fun dashboardBannerHeightDp(maxWidthDp: Int): Int =
    if (maxWidthDp >= 720) 144 else 112

/** Localized action label for starting or stopping foreground-game detection. */
internal fun dashboardMonitoringActionLabel(language: AppLanguage, isRunning: Boolean): String =
    if (isRunning) {
        when (language) {
            AppLanguage.FR -> "Arrêter la détection"
            AppLanguage.EN -> "Stop detection"
            AppLanguage.DE -> "Stoppen"
            AppLanguage.TR -> "Algılamayı Durdur"
            AppLanguage.RU -> "Остановить"
            AppLanguage.ZH -> "停止检测"
            AppLanguage.IT -> "Interrompi rilevamento"
        }
    } else {
        when (language) {
            AppLanguage.FR -> "Démarrer sur le jeu"
            AppLanguage.EN -> "Start on Game"
            AppLanguage.DE -> "Im Spiel starten"
            AppLanguage.TR -> "Oyunda Başlat"
            AppLanguage.RU -> "Запуск в игре"
            AppLanguage.ZH -> "游戏内启动"
            AppLanguage.IT -> "Avvia nel gioco"
        }
    }

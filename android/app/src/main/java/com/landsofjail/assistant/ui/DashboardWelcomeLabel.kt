package com.landsofjail.assistant.ui

import com.landsofjail.assistant.model.AppLanguage

/** Builds a clean, localized dashboard greeting without exposing an empty profile name. */
internal fun dashboardWelcomeLabel(language: AppLanguage, profileName: String): String {
    val cleanName = profileName.trim().replace(Regex("\\s+"), " ")
    if (cleanName.isEmpty()) {
        return when (language) {
            AppLanguage.FR -> "Bienvenue !"
            AppLanguage.EN -> "Welcome!"
            AppLanguage.DE -> "Willkommen!"
            AppLanguage.TR -> "Hoş geldin!"
            AppLanguage.RU -> "Добро пожаловать!"
            AppLanguage.ZH -> "欢迎！"
            AppLanguage.IT -> "Benvenuto!"
        }
    }

    return when (language) {
        AppLanguage.FR -> "Bienvenue, $cleanName"
        AppLanguage.EN -> "Welcome, $cleanName"
        AppLanguage.DE -> "Willkommen, $cleanName"
        AppLanguage.TR -> "Hoş geldin, $cleanName"
        AppLanguage.RU -> "Добро пожаловать, $cleanName"
        AppLanguage.ZH -> "欢迎，$cleanName"
        AppLanguage.IT -> "Benvenuto, $cleanName"
    }
}

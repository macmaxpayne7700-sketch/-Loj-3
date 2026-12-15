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

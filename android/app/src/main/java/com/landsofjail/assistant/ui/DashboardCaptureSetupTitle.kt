package com.landsofjail.assistant.ui

import com.landsofjail.assistant.model.AppLanguage

/** Localized heading for the dashboard capture-permission panel. */
internal fun dashboardCaptureSetupTitle(language: AppLanguage, permissionsGranted: Boolean): String =
    if (permissionsGranted) {
        when (language) {
            AppLanguage.FR -> "Capture & Détection prêtes"
            AppLanguage.EN -> "Capture & Detection Ready"
            AppLanguage.DE -> "Erfassung & Erkennung bereit"
            AppLanguage.TR -> "Yakalama ve Algılama Hazır"
            AppLanguage.RU -> "Захват и поиск готовы"
            AppLanguage.ZH -> "截图与检测已就绪"
            AppLanguage.IT -> "Cattura e rilevamento pronti"
        }
    } else {
        when (language) {
            AppLanguage.FR -> "Configuration requise (1 fois)"
            AppLanguage.EN -> "Required Setup (once)"
            AppLanguage.DE -> "Einmalige Einrichtung"
            AppLanguage.TR -> "İlk Kurulum Gerekli"
            AppLanguage.RU -> "Требуется настройка"
            AppLanguage.ZH -> "需要初始授权"
            AppLanguage.IT -> "Configurazione iniziale richiesta"
        }
    }

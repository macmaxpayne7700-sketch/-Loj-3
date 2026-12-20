package com.landsofjail.assistant.ui

import com.landsofjail.assistant.model.AppLanguage

/** Human-readable pending-import count, with singular/plural wording in every supported language. */
internal fun dashboardPendingImportsLabel(language: AppLanguage, count: Int): String {
    val safeCount = count.coerceAtLeast(0)
    val singular = safeCount == 1
    return when (language) {
        AppLanguage.FR -> if (singular) "$safeCount image importée en attente" else "$safeCount images importées en attente"
        AppLanguage.EN -> if (singular) "$safeCount imported image waiting" else "$safeCount imported images waiting"
        AppLanguage.DE -> if (singular) "$safeCount importiertes Bild wartet" else "$safeCount importierte Bilder warten"
        AppLanguage.TR -> "$safeCount içe aktarılan görsel bekliyor"
        AppLanguage.RU -> if (singular) "$safeCount импортированное изображение ожидает обработки" else "$safeCount импортированных изображений ожидают обработки"
        AppLanguage.ZH -> "$safeCount 张已导入图片等待处理"
        AppLanguage.IT -> if (singular) "$safeCount immagine importata in attesa" else "$safeCount immagini importate in attesa"
    }
}

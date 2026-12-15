package com.landsofjail.assistant.ui

import com.landsofjail.assistant.model.AppLanguage

/** Localized label for starting an immediate screen capture analysis. */
internal fun dashboardAnalyzeScreenLabel(language: AppLanguage): String = when (language) {
    AppLanguage.FR -> "Analyser l’écran"
    AppLanguage.EN -> "Scan screen"
    AppLanguage.DE -> "Bildschirm scannen"
    AppLanguage.TR -> "Ekranı Tara"
    AppLanguage.RU -> "Сканировать"
    AppLanguage.ZH -> "扫描屏幕"
    AppLanguage.IT -> "Analizza schermata"
}

/** Localized label for importing a screenshot from the device. */
internal fun dashboardImportImageLabel(language: AppLanguage): String = when (language) {
    AppLanguage.FR -> "Importer image"
    AppLanguage.EN -> "Import image"
    AppLanguage.DE -> "Bild wählen"
    AppLanguage.TR -> "Resim Seç"
    AppLanguage.RU -> "Загрузить фото"
    AppLanguage.ZH -> "导入图片"
    AppLanguage.IT -> "Importa immagine"
}

package com.landsofjail.assistant.ui

internal fun authGateTitle(language: com.landsofjail.assistant.model.AppLanguage): String = when (language) {
    com.landsofjail.assistant.model.AppLanguage.FR -> "Connexion obligatoire"
    com.landsofjail.assistant.model.AppLanguage.EN -> "Sign-in required"
    com.landsofjail.assistant.model.AppLanguage.DE -> "Anmeldung erforderlich"
    com.landsofjail.assistant.model.AppLanguage.TR -> "Giriş gerekli"
    com.landsofjail.assistant.model.AppLanguage.RU -> "Требуется вход"
    com.landsofjail.assistant.model.AppLanguage.ZH -> "需要登录"
    com.landsofjail.assistant.model.AppLanguage.IT -> "Accesso richiesto"
}

internal fun authGateMessage(language: com.landsofjail.assistant.model.AppLanguage): String = when (language) {
    com.landsofjail.assistant.model.AppLanguage.FR -> "Connecte-toi ou crée un compte pour accéder à toutes les fonctions de l’application."
    com.landsofjail.assistant.model.AppLanguage.EN -> "Sign in or create an account to access the app and all its features."
    com.landsofjail.assistant.model.AppLanguage.DE -> "Melde dich an oder erstelle ein Konto, um auf die App und alle Funktionen zuzugreifen."
    com.landsofjail.assistant.model.AppLanguage.TR -> "Uygulamaya ve tüm özelliklerine erişmek için giriş yap veya hesap oluştur."
    com.landsofjail.assistant.model.AppLanguage.RU -> "Войдите или создайте аккаунт, чтобы получить доступ к приложению и всем его функциям."
    com.landsofjail.assistant.model.AppLanguage.ZH -> "请登录或创建账户，以访问应用及其全部功能。"
    com.landsofjail.assistant.model.AppLanguage.IT -> "Accedi o crea un account per accedere all’app e a tutte le sue funzioni."
}

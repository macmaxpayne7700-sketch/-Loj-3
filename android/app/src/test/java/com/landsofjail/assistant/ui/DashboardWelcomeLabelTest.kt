package com.landsofjail.assistant.ui

import com.landsofjail.assistant.model.AppLanguage
import org.junit.Assert.assertEquals
import org.junit.Test

class DashboardWelcomeLabelTest {
    @Test
    fun keepsProfileNameInAllSevenLanguages() {
        assertEquals("Bienvenue, Eugène", dashboardWelcomeLabel(AppLanguage.FR, "Eugène"))
        assertEquals("Welcome, Eugène", dashboardWelcomeLabel(AppLanguage.EN, "Eugène"))
        assertEquals("Willkommen, Eugène", dashboardWelcomeLabel(AppLanguage.DE, "Eugène"))
        assertEquals("Hoş geldin, Eugène", dashboardWelcomeLabel(AppLanguage.TR, "Eugène"))
        assertEquals("Добро пожаловать, Eugène", dashboardWelcomeLabel(AppLanguage.RU, "Eugène"))
        assertEquals("欢迎，Eugène", dashboardWelcomeLabel(AppLanguage.ZH, "Eugène"))
        assertEquals("Benvenuto, Eugène", dashboardWelcomeLabel(AppLanguage.IT, "Eugène"))
    }

    @Test
    fun trimsAndCollapsesProfileNameWhitespace() {
        assertEquals("Bienvenue, Wolf Pack", dashboardWelcomeLabel(AppLanguage.FR, "  Wolf\n  Pack  "))
    }

    @Test
    fun usesLocalizedGreetingWhenProfileNameIsBlank() {
        assertEquals("Bienvenue !", dashboardWelcomeLabel(AppLanguage.FR, "  "))
        assertEquals("Welcome!", dashboardWelcomeLabel(AppLanguage.EN, ""))
        assertEquals("Benvenuto!", dashboardWelcomeLabel(AppLanguage.IT, "\n\t"))
    }
    @Test
    fun normalizesNonBreakingAndIdeographicSpacesInProfileNames() {
        assertEquals("Bienvenue, Wolf Pack", dashboardWelcomeLabel(AppLanguage.FR, "Wolf\\u00A0Pack"))
        assertEquals("欢迎，Wolf Pack", dashboardWelcomeLabel(AppLanguage.ZH, "Wolf\\u3000Pack"))
        assertEquals("Benvenuto!", dashboardWelcomeLabel(AppLanguage.IT, "\\u00A0\\u3000"))
    }
}

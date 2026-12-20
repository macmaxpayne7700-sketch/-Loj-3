package com.landsofjail.assistant.ui

import com.landsofjail.assistant.model.AppLanguage
import org.junit.Assert.assertEquals
import org.junit.Test

class DashboardPendingImportsLabelTest {
    @Test
    fun singularPendingImportIsLocalizedInAllSevenLanguages() {
        assertEquals("1 image importée en attente", dashboardPendingImportsLabel(AppLanguage.FR, 1))
        assertEquals("1 imported image waiting", dashboardPendingImportsLabel(AppLanguage.EN, 1))
        assertEquals("1 importiertes Bild wartet", dashboardPendingImportsLabel(AppLanguage.DE, 1))
        assertEquals("1 içe aktarılan görsel bekliyor", dashboardPendingImportsLabel(AppLanguage.TR, 1))
        assertEquals("1 импортированное изображение ожидает обработки", dashboardPendingImportsLabel(AppLanguage.RU, 1))
        assertEquals("1 张已导入图片等待处理", dashboardPendingImportsLabel(AppLanguage.ZH, 1))
        assertEquals("1 immagine importata in attesa", dashboardPendingImportsLabel(AppLanguage.IT, 1))
    }

    @Test
    fun pluralPendingImportsAreLocalizedInAllSevenLanguages() {
        assertEquals("3 images importées en attente", dashboardPendingImportsLabel(AppLanguage.FR, 3))
        assertEquals("3 imported images waiting", dashboardPendingImportsLabel(AppLanguage.EN, 3))
        assertEquals("3 importierte Bilder warten", dashboardPendingImportsLabel(AppLanguage.DE, 3))
        assertEquals("3 içe aktarılan görsel bekliyor", dashboardPendingImportsLabel(AppLanguage.TR, 3))
        assertEquals("3 импортированных изображений ожидают обработки", dashboardPendingImportsLabel(AppLanguage.RU, 3))
        assertEquals("3 张已导入图片等待处理", dashboardPendingImportsLabel(AppLanguage.ZH, 3))
        assertEquals("3 immagini importate in attesa", dashboardPendingImportsLabel(AppLanguage.IT, 3))
    }

    @Test
    fun negativeCountsAreSafelyNormalizedToZero() {
        assertEquals("0 images importées en attente", dashboardPendingImportsLabel(AppLanguage.FR, -4))
        assertEquals("0 immagini importate in attesa", dashboardPendingImportsLabel(AppLanguage.IT, -4))
    }
}

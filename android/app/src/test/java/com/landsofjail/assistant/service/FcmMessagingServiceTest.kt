package com.landsofjail.assistant.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class FcmMessagingServiceTest {

    @Test
    fun fatalRuntimeFailuresAreNeverDowngradedToPushUnavailable() {
        val outOfMemory = OutOfMemoryError("test")
        val threadDeath = ThreadDeath()
        val linkage = LinkageError("test")

        assertSame(outOfMemory, captureFailure { rethrowFatalFcmFailure(outOfMemory) })
        assertSame(threadDeath, captureFailure { rethrowFatalFcmFailure(threadDeath) })
        assertSame(linkage, captureFailure { rethrowFatalFcmFailure(linkage) })
    }

    @Test
    fun ordinaryPushFailureRemainsRecoverable() {
        val failure = IllegalStateException("Firebase temporarily unavailable")
        rethrowFatalFcmFailure(failure)
        assertEquals("Firebase temporarily unavailable", failure.message)
    }

    private fun captureFailure(block: () -> Unit): Throwable {
        try {
            block()
        } catch (failure: Throwable) {
            return failure
        }
        throw AssertionError("Expected fatal failure to be rethrown")
    }

    @Test
    fun fallbackLabelsFollowActiveProfileLanguage() {
        val profiles = """[{"id":"profile-main","languageCode":"fr"},{"id":"profile-2","languageCode":"de"}]"""
        assertEquals(
            FcmFallbackLabels("Nouvelle annonce de l'alliance", "Annonces de l'alliance", "Ouvre l’application pour consulter l’annonce."),
            resolveFcmFallbackLabels(profiles, "profile-main")
        )
        assertEquals(
            FcmFallbackLabels("Neue Allianzankündigung", "Allianzankündigungen", "Öffne die App, um die Ankündigung zu sehen."),
            resolveFcmFallbackLabels(profiles, "profile-2")
        )
    }

    @Test
    fun fallbackLabelsSupportAllSixLanguages() {
        val expected = mapOf(
            "fr" to FcmFallbackLabels("Nouvelle annonce de l'alliance", "Annonces de l'alliance", "Ouvre l’application pour consulter l’annonce."),
            "tr" to FcmFallbackLabels("Yeni ittifak duyurusu", "İttifak duyuruları", "Duyuruyu görüntülemek için uygulamayı aç."),
            "ru" to FcmFallbackLabels("Новое объявление альянса", "Объявления альянса", "Откройте приложение, чтобы посмотреть объявление."),
            "zh-CN" to FcmFallbackLabels("新的联盟公告", "联盟公告", "打开应用查看公告。"),
            "de" to FcmFallbackLabels("Neue Allianzankündigung", "Allianzankündigungen", "Öffne die App, um die Ankündigung zu sehen."),
            "en" to FcmFallbackLabels("New alliance announcement", "Alliance announcements", "Open the app to view the announcement.")
        )
        expected.forEach { (language, labels) ->
            val profiles = """[{"id":"active","languageCode":"$language"}]"""
            assertEquals(labels, resolveFcmFallbackLabels(profiles, "active"))
        }
    }

    @Test
    fun fallbackLabelsUseFrenchForMissingOrInvalidActiveProfile() {
        val french = FcmFallbackLabels("Nouvelle annonce de l'alliance", "Annonces de l'alliance", "Ouvre l’application pour consulter l’annonce.")
        assertEquals(french, resolveFcmFallbackLabels(null, "active"))
        assertEquals(french, resolveFcmFallbackLabels("not-json", "active"))
        assertEquals(french, resolveFcmFallbackLabels("""[{"id":"other","languageCode":"de"}]""", "active"))
        assertEquals(french, resolveFcmFallbackLabels("""[{"id":"active","languageCode":"it"}]""", "active"))
        assertEquals(french, resolveFcmFallbackLabels("x".repeat(1_048_577), "active"))
    }


}

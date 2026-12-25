package com.landsofjail.assistant.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class GitHubReleaseUpdateTest {
    @Test
    fun comparesNumericVersionsWithoutLexicographicErrors() {
        assertTrue(isNewerAppVersion("1.10.0", "1.9.9"))
        assertTrue(isNewerAppVersion("v1.2.1", "1.2.0"))
        assertFalse(isNewerAppVersion("1.2.0", "1.2"))
        assertFalse(isNewerAppVersion("1.1.9", "1.2.0"))
        assertFalse(isNewerAppVersion("not-a-version", "1.2.0"))
        assertTrue(isNewerAppVersion("1.2.200", "1.2.dev.134"))
        assertFalse(isNewerAppVersion("1.2.100", "1.2.dev.134"))
    }

    @Test
    fun parsesOfficialReleaseAndApkMetadata() {
        val json = """
            {
              "tag_name":"v1.3.0",
              "draft":false,
              "prerelease":false,
              "html_url":"https://github.com/macmaxpayne7700-sketch/-Loj-3/releases/tag/v1.3.0",
              "published_at":"2026-12-21T12:00:00Z",
              "body":"Corrections et améliorations.",
              "assets":[{
                "name":"LandsOfJailAssistant.apk",
                "size":12582912,
                "browser_download_url":"https://github.com/macmaxpayne7700-sketch/-Loj-3/releases/download/v1.3.0/LandsOfJailAssistant.apk"
              }]
            }
        """.trimIndent()

        val release = parseLatestAppRelease(json)

        assertEquals("1.3.0", release?.version)
        assertEquals(12_582_912L, release?.apkSizeBytes)
        assertEquals("https://github.com/macmaxpayne7700-sketch/-Loj-3/releases/download/v1.3.0/LandsOfJailAssistant.apk", release?.apkDownloadUrl)
        assertEquals("Corrections et améliorations.", release?.releaseNotes)
        assertTrue(release?.releasePageUrl?.startsWith("https://github.com/") == true)
    }

    @Test
    fun refusesDraftPrereleaseAndNonOfficialReleaseLinks() {
        val base = """
            {
              "tag_name":"v2.0.0",
              "draft":false,
              "prerelease":false,
              "html_url":"https://github.com/macmaxpayne7700-sketch/-Loj-3/releases/tag/v2.0.0",
              "assets":[{
                "name":"app.apk",
                "size":1000,
                "browser_download_url":"https://github.com/macmaxpayne7700-sketch/-Loj-3/releases/download/v2.0.0/app.apk"
              }]
            }
        """.trimIndent()
        assertNull(parseLatestAppRelease(base.replace("\"draft\":false", "\"draft\":true")))
        assertNull(parseLatestAppRelease(base.replace("\"prerelease\":false", "\"prerelease\":true")))
        assertNull(parseLatestAppRelease(base.replace("https://github.com/macmaxpayne7700-sketch/-Loj-3/releases/tag/v2.0.0", "https://example.com/release")))
    }

    @Test
    fun refusesReleaseWithoutApkAssetOrWithUntrustedAssetUrl() {
        val noApk = """
            {"tag_name":"v2.0.0","draft":false,"prerelease":false,
             "html_url":"https://github.com/macmaxpayne7700-sketch/-Loj-3/releases/tag/v2.0.0",
             "assets":[{"name":"notes.txt","size":20,"browser_download_url":"https://github.com/file"}]}
        """.trimIndent()
        val untrusted = noApk.replace("notes.txt", "app.apk")
            .replace("https://github.com/file", "https://example.com/app.apk")
        assertNull(parseLatestAppRelease(noApk))
        assertNull(parseLatestAppRelease(untrusted))
    }
}

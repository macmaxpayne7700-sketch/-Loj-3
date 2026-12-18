package com.landsofjail.assistant.capture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CaptureInboxValueParserTest {
    @Test
    fun sharedFileUriValidatorRejectsAmbiguousAndDecoratedPaths() {
        val valid = java.io.File("/tmp/capture.jpg").toURI().toString()
        assertTrue(CaptureInboxValueParser.isValidFileUri(valid))
        listOf(
            "file://remote-host/tmp/capture.jpg",
            "file:///tmp/capture.jpg?download=1",
            "file:///tmp/capture.jpg#preview",
            "file:relative.jpg",
            "file:///tmp/capture\\u0001.jpg"
        ).forEach { uri ->
            assertFalse(CaptureInboxValueParser.isValidFileUri(uri))
        }
    }

    @Test
    fun acceptsFileUriSchemeRegardlessOfAsciiCase() {
        listOf("file:///data/capture.jpg", "FILE:///data/capture.jpg", "FiLe:///data/capture.jpg")
            .forEach { candidate ->
                assertTrue("$candidate should be accepted", CaptureInboxValueParser.isValidFileUri(candidate))
            }
    }

    @Test
    fun acceptsLegacySingleFileUri() {
        val result = CaptureInboxValueParser.parse("file:///data/user/0/app/files/captures/a.jpg")

        assertEquals(listOf("file:///data/user/0/app/files/captures/a.jpg"), result.uris)
        assertFalse(result.isCorrupt)
    }

    @Test
    fun keepsValidRowsAndFlagsInvalidRowsInJsonInbox() {
        val result = CaptureInboxValueParser.parse(
            """["file:///data/user/0/app/files/captures/a.jpg",7,"content://picker/b.jpg","file:///data/user/0/app/files/captures/a.jpg"]"""
        )

        assertEquals(listOf("file:///data/user/0/app/files/captures/a.jpg"), result.uris)
        assertTrue(result.isCorrupt)
    }

    @Test
    fun rejectsMalformedJsonAndUnexpectedPreferenceTypes() {
        assertTrue(CaptureInboxValueParser.parse("[broken").isCorrupt)
        assertTrue(CaptureInboxValueParser.parse(42).isCorrupt)
        assertTrue(CaptureInboxValueParser.parse("content://picker/a.jpg").isCorrupt)
        assertTrue(CaptureInboxValueParser.parse("file:relative.jpg").isCorrupt)
        assertTrue(CaptureInboxValueParser.parse("file:").isCorrupt)
    }

    @Test
    fun acceptsEmptyInbox() {
        val result = CaptureInboxValueParser.parse(null)

        assertTrue(result.uris.isEmpty())
        assertFalse(result.isCorrupt)
    }

    @Test
    fun rejectsRelativeRemoteAndDecoratedFileUris() {
        listOf(
            "file:relative.jpg",
            "file://remote-host/data/capture.jpg",
            "file:///data/capture.jpg?download=1",
            "file:///data/capture.jpg#fragment"
        ).forEach { candidate ->
            assertTrue("$candidate must be rejected", CaptureInboxValueParser.parse(candidate).isCorrupt)
        }
    }

    @Test
    fun rejectsOversizedPersistedInboxBeforeParsing() {
        val oversized = "[" + "\"x\"".repeat(300_000) + "]"
        val result = CaptureInboxValueParser.parse(oversized)

        assertTrue(result.isCorrupt)
        assertTrue(result.uris.isEmpty())
    }

    @Test
    fun enforcesUtf8ByteLimitEvenWhenCharacterCountIsBelowLimit() {
        val validUri = "\"file:///data/user/0/app/files/captures/keep.jpg\""
        val oversizedMultibyteRow = "\"界\"".repeat(340_000)
        val inbox = "[$validUri,$oversizedMultibyteRow]"

        assertTrue(inbox.length < 1024 * 1024)
        val result = CaptureInboxValueParser.parse(inbox)

        assertTrue(result.isCorrupt)
        assertTrue("An oversized UTF-8 inbox must be rejected before retaining partial rows", result.uris.isEmpty())
    }
}

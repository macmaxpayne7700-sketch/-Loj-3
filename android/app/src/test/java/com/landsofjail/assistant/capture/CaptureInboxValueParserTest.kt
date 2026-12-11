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
}

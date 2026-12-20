package com.landsofjail.assistant.capture

import android.content.Context
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.util.Collections
import java.util.concurrent.CountDownLatch

@RunWith(RobolectricTestRunner::class)
class CaptureInboxQuarantineTest {
    private fun preferences() =
        RuntimeEnvironment.getApplication()
            .getSharedPreferences("capture-quarantine-test", Context.MODE_PRIVATE)
            .also { it.edit().clear().commit() }

    @Test
    fun appendsMultipleCorruptValuesWithoutLosingEarlierOnes() {
        val prefs = preferences()
        prefs.edit().putString("inbox", "first-corrupt-value").commit()

        assertTrue(CaptureInboxQuarantine.preserveAndRemove(prefs, "inbox", "quarantine", "first-corrupt-value"))
        prefs.edit().putString("inbox", "second-corrupt-value").commit()
        assertTrue(CaptureInboxQuarantine.preserveAndRemove(prefs, "inbox", "quarantine", "second-corrupt-value"))

        val journal = JSONObject(prefs.getString("quarantine", null)!!)
        val entries = journal.getJSONArray("entries")
        assertEquals(1, journal.getInt("version"))
        assertEquals(2, entries.length())
        assertEquals("first-corrupt-value", entries.getJSONObject(0).getString("original_value"))
        assertEquals("second-corrupt-value", entries.getJSONObject(1).getString("original_value"))
        assertFalse(prefs.contains("inbox"))
    }

    @Test
    fun migratesLegacySingleObjectQuarantineAndAppendsNewValue() {
        val prefs = preferences()
        val legacy = JSONObject()
            .put("original_type", "java.lang.String")
            .put("original_value", "legacy-value")
            .toString()
        prefs.edit().putString("quarantine", legacy).putString("inbox", "new-value").commit()

        assertTrue(CaptureInboxQuarantine.preserveAndRemove(prefs, "inbox", "quarantine", "new-value"))

        val entries = JSONObject(prefs.getString("quarantine", null)!!).getJSONArray("entries")
        assertEquals(2, entries.length())
        assertEquals("legacy-value", entries.getJSONObject(0).getString("original_value"))
        assertEquals("new-value", entries.getJSONObject(1).getString("original_value"))
    }

    @Test
    fun refusesSameSourceAndQuarantineKeyWithoutOverwritingRecoveryValue() {
        val prefs = preferences()
        prefs.edit().putString("shared-key", "original-inbox").commit()

        assertFalse(
            CaptureInboxQuarantine.preserveAndRemove(
                prefs,
                "shared-key",
                "shared-key",
                "original-inbox"
            )
        )
        assertEquals("original-inbox", prefs.getString("shared-key", null))
    }

    @Test
    fun refusesBlankSourceOrQuarantineKeys() {
        val prefs = preferences()
        prefs.edit().putString("inbox", "must-remain").commit()

        assertFalse(CaptureInboxQuarantine.preserveAndRemove(prefs, "", "quarantine", "must-remain"))
        assertFalse(CaptureInboxQuarantine.preserveAndRemove(prefs, "inbox", " ", "must-remain"))
        assertEquals("must-remain", prefs.getString("inbox", null))
        assertFalse(prefs.contains("quarantine"))
    }

    @Test
    fun refusesOversizedJournalAndKeepsOriginalInboxValue() {
        val prefs = preferences()
        val oversizedPreviousJournal = "x".repeat(256 * 1024)
        prefs.edit()
            .putString("quarantine", oversizedPreviousJournal)
            .putString("inbox", "must-remain")
            .commit()

        assertFalse(CaptureInboxQuarantine.preserveAndRemove(prefs, "inbox", "quarantine", "next-value"))
        assertEquals("must-remain", prefs.getString("inbox", null))
        assertEquals(oversizedPreviousJournal, prefs.getString("quarantine", null))
    }
    @Test
    fun rejectsMultibyteOversizedExistingJournalWithoutReplacingSourceOrJournal() {
        val prefs = preferences()
        // 90,000 UTF-16 characters but 270,000 UTF-8 bytes.
        val oversizedPreviousJournal = "界".repeat(90_000)
        prefs.edit()
            .putString("quarantine", oversizedPreviousJournal)
            .putString("inbox", "must-remain")
            .commit()

        assertFalse(CaptureInboxQuarantine.preserveAndRemove(prefs, "inbox", "quarantine", "next-value"))
        assertEquals("must-remain", prefs.getString("inbox", null))
        assertEquals(oversizedPreviousJournal, prefs.getString("quarantine", null))
    }

    @Test
    fun refusesJournalEntryLimitAndKeepsOriginalInboxValue() {
        val prefs = preferences()
        val entries = org.json.JSONArray()
        repeat(512) { index ->
            entries.put(
                JSONObject()
                    .put("key", "old-$index")
                    .put("original_type", "java.lang.String")
                    .put("original_value", "value-$index")
            )
        }
        val journal = JSONObject()
            .put("version", 1)
            .put("entries", entries)
            .toString()
        prefs.edit()
            .putString("quarantine", journal)
            .putString("inbox", "must-remain")
            .commit()

        assertFalse(CaptureInboxQuarantine.preserveAndRemove(prefs, "inbox", "quarantine", "next-value"))
        assertEquals("must-remain", prefs.getString("inbox", null))
        assertEquals(512, JSONObject(prefs.getString("quarantine", null)!!).getJSONArray("entries").length())
    }

    @Test
    fun concurrentQuarantinesDoNotOverwriteEachOther() {
        val prefs = preferences()
        val ready = CountDownLatch(2)
        val start = CountDownLatch(1)
        val results = Collections.synchronizedList(mutableListOf<Boolean>())
        val workers = listOf("first", "second").map { value ->
            Thread {
                ready.countDown()
                start.await()
                results.add(
                    CaptureInboxQuarantine.preserveAndRemove(
                        prefs,
                        "inbox-$value",
                        "quarantine",
                        "$value-corrupt-value"
                    )
                )
            }.apply { start() }
        }

        ready.await()
        start.countDown()
        workers.forEach { it.join() }

        assertEquals(listOf(true, true), results.sortedBy { it.toString() })
        val entries = JSONObject(prefs.getString("quarantine", null)!!).getJSONArray("entries")
        assertEquals(2, entries.length())
        assertEquals(
            setOf("first-corrupt-value", "second-corrupt-value"),
            (0 until entries.length()).map { entries.getJSONObject(it).getString("original_value") }.toSet()
        )
    }

    @Test
    fun refusesOversizedEscapedValueBeforeBuildingJournalAndKeepsSource() {
        val prefs = preferences()
        val oversizedEscapedValue = "\u0001".repeat(50_000)
        val emptyJournal = """{"version":1,"entries":[]}"""
        prefs.edit()
            .putString("inbox", oversizedEscapedValue)
            .putString("quarantine", emptyJournal)
            .commit()

        assertFalse(
            CaptureInboxQuarantine.preserveAndRemove(
                prefs,
                "inbox",
                "quarantine",
                oversizedEscapedValue
            )
        )
        assertEquals(oversizedEscapedValue, prefs.getString("inbox", null))
        assertEquals(emptyJournal, prefs.getString("quarantine", null))
    }


    @Test
    fun refusesUnsupportedSharedPreferenceTypesWithoutStringifyingOrRemovingSource() {
        val prefs = preferences()
        val unsupported = setOf("large-value".repeat(10_000))
        prefs.edit().putString("quarantine", """{"version":1,"entries":[]}""")
            .putStringSet("inbox", unsupported).commit()

        assertFalse(CaptureInboxQuarantine.preserveAndRemove(prefs, "inbox", "quarantine", unsupported))
        assertEquals(unsupported, prefs.getStringSet("inbox", null))
        assertEquals("""{"version":1,"entries":[]}""", prefs.getString("quarantine", null))
    }
}

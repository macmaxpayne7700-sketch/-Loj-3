package com.landsofjail.assistant.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EventJournalDateTest {
    @Test
    fun acceptsValidIsoCalendarDates() {
        assertTrue(isValidEventJournalDate("2026-12-15"))
        assertTrue(isValidEventJournalDate(" 2024-02-29 "))
    }

    @Test
    fun rejectsImpossibleCalendarDates() {
        assertFalse(isValidEventJournalDate("2025-02-29"))
        assertFalse(isValidEventJournalDate("2026-04-31"))
        assertFalse(isValidEventJournalDate("2026-13-01"))
    }

    @Test
    fun rejectsAmbiguousOrNonCanonicalFormats() {
        assertFalse(isValidEventJournalDate(""))
        assertFalse(isValidEventJournalDate("15/12/2026"))
        assertFalse(isValidEventJournalDate("2026-2-5"))
        assertFalse(isValidEventJournalDate("2026-12-15T10:00:00Z"))
        assertFalse(isValidEventJournalDate("yesterday"))
    }
}

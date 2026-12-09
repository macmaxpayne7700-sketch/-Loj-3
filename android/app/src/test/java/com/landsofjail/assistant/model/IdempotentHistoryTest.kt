package com.landsofjail.assistant.model

import org.junit.Assert.assertEquals
import org.junit.Test

class IdempotentHistoryTest {
    private data class Entry(val id: String, val value: String)

    @Test
    fun replayedEntryReplacesInsteadOfDuplicating() {
        val existing = listOf(Entry("capture-1", "old"), Entry("capture-2", "other"))
        val result = prependOrReplaceById(existing, Entry("capture-1", "new"), Entry::id, 50)
        assertEquals(listOf(Entry("capture-1", "new"), Entry("capture-2", "other")), result)
    }

    @Test
    fun newEntryIsPrepended() {
        val existing = listOf(Entry("capture-1", "one"))
        val result = prependOrReplaceById(existing, Entry("capture-2", "two"), Entry::id, 50)
        assertEquals(listOf(Entry("capture-2", "two"), Entry("capture-1", "one")), result)
    }

    @Test
    fun repeatedExistingIdentifiersAreCollapsed() {
        val existing = listOf(Entry("capture-1", "first"), Entry("capture-1", "duplicate"))
        val result = prependOrReplaceById(existing, Entry("capture-1", "replayed"), Entry::id, 50)
        assertEquals(listOf(Entry("capture-1", "replayed")), result)
    }

    @Test
    fun historyLimitIsAppliedAfterReplacement() {
        val existing = (1..3).map { Entry("capture-$it", "$it") }
        val result = prependOrReplaceById(existing, Entry("capture-4", "4"), Entry::id, 3)
        assertEquals(listOf("capture-4", "capture-1", "capture-2"), result.map(Entry::id))
    }

    @Test(expected = IllegalArgumentException::class)
    fun blankIdentifierIsRejected() {
        prependOrReplaceById(emptyList(), Entry("", "invalid"), Entry::id, 10)
    }

    @Test(expected = IllegalArgumentException::class)
    fun nonPositiveLimitIsRejected() {
        prependOrReplaceById(emptyList(), Entry("capture-1", "one"), Entry::id, 0)
    }
}

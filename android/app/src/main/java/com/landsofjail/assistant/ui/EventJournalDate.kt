package com.landsofjail.assistant.ui

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle

private val EVENT_JOURNAL_DATE_FORMATTER: DateTimeFormatter =
    DateTimeFormatter.ofPattern("uuuu-MM-dd").withResolverStyle(ResolverStyle.STRICT)

/** Event journal dates are stored as canonical ISO calendar dates. */
internal fun isValidEventJournalDate(value: String): Boolean {
    val normalized = value.trim()
    if (!Regex("\\d{4}-\\d{2}-\\d{2}").matches(normalized)) return false
    return runCatching { LocalDate.parse(normalized, EVENT_JOURNAL_DATE_FORMATTER) }.isSuccess
}

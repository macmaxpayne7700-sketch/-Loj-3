package com.landsofjail.assistant.ui

import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

private fun rethrowFatalAllianceTimestampFailure(error: Throwable) {
    if (error is VirtualMachineError || error is ThreadDeath || error is LinkageError) throw error
}

internal fun formatAllianceVerificationTimestamp(
    value: String,
    locale: Locale = Locale.getDefault(),
    zoneId: ZoneId = ZoneId.systemDefault()
): String {
    val instant = runCatching { Instant.parse(value) }
        .onFailure(::rethrowFatalAllianceTimestampFailure)
        .recoverCatching { OffsetDateTime.parse(value).toInstant() }
        .onFailure(::rethrowFatalAllianceTimestampFailure)
        .getOrNull()
        ?: return value

    return DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM)
        .withLocale(locale)
        .withZone(zoneId)
        .format(instant)
}

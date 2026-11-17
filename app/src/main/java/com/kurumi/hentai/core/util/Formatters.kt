package com.kurumi.hentai.core.util

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale
import kotlin.math.roundToLong

/** 3_120_000 -> "52:00", 45_000 -> "0:45", 3_723_000 -> "1:02:03". */
fun formatDuration(durationMs: Long): String {
    if (durationMs <= 0) return "0:00"
    val totalSeconds = durationMs / 1000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%d:%02d", minutes, seconds)
    }
}

/** 1_450_000 -> "1.4M", 12_300 -> "12.3K". */
fun formatViewCount(count: Long): String = when {
    count >= 1_000_000_000 -> oneDecimal(count / 1_000_000_000.0) + "B"
    count >= 1_000_000 -> oneDecimal(count / 1_000_000.0) + "M"
    count >= 1_000 -> oneDecimal(count / 1_000.0) + "K"
    else -> count.toString()
}

private fun oneDecimal(value: Double): String {
    val rounded = (value * 10).roundToLong() / 10.0
    return if (rounded % 1.0 == 0.0) rounded.toLong().toString() else String.format(Locale.US, "%.1f", rounded)
}

/** ISO-8601 date -> "Mar 12, 2024" (falls back to the raw value). */
fun formatReleaseDate(isoDate: String): String = try {
    LocalDate.parse(isoDate).format(DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US))
} catch (_: DateTimeParseException) {
    isoDate
}

/** Formats a progress ratio as a whole percent. */
fun progressPercent(positionMs: Long, durationMs: Long): Int {
    if (durationMs <= 0L) return 0
    return ((positionMs.toDouble() / durationMs) * 100).roundToLong().toInt().coerceIn(0, 100)
}

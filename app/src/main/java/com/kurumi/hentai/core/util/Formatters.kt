package com.kurumi.hentai.core.util

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale
import kotlin.math.roundToLong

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

fun formatReleaseDate(isoDate: String): String = try {
    LocalDate.parse(isoDate).format(DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US))
} catch (_: DateTimeParseException) {
    isoDate
}

fun progressPercent(positionMs: Long, durationMs: Long): Int {
    if (durationMs <= 0L) return 0
    return ((positionMs.toDouble() / durationMs) * 100).roundToLong().toInt().coerceIn(0, 100)
}

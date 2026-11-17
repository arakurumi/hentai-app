package com.kurumi.hentai.core.util

import java.time.Duration

/** "19:26" -> 1_166_000, "1:02:03" -> 3_723_000. Returns 0 when unparseable. */
fun parseClockDuration(raw: String?): Long {
    val parts = raw?.trim()?.takeIf { it.isNotEmpty() }?.split(':') ?: return 0L
    if (parts.size !in 2..3) return 0L
    val numbers = parts.map { it.toLongOrNull() ?: return 0L }
    return when (numbers.size) {
        2 -> (numbers[0] * 60L + numbers[1]) * 1000L
        else -> (numbers[0] * 3600L + numbers[1] * 60L + numbers[2]) * 1000L
    }
}

/** ISO-8601 duration ("PT19M26S") to milliseconds; 0 when absent or invalid. */
fun parseIsoDuration(raw: String?): Long =
    raw?.let { value -> runCatching { Duration.parse(value).toMillis() }.getOrNull() } ?: 0L

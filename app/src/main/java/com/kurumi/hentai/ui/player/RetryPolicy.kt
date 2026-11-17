package com.kurumi.hentai.ui.player

import kotlin.math.min

/**
 * Small exponential backoff used when the player fails to load a stream.
 * Three attempts with 1s / 2s / 4s delays, then the user gets a manual retry.
 */
object RetryPolicy {
    const val MAX_ATTEMPTS = 3

    fun shouldRetry(attempt: Int): Boolean = attempt < MAX_ATTEMPTS

    fun delayMillis(attempt: Int): Long = min(8_000L, 1_000L shl attempt.coerceIn(0, 3))
}

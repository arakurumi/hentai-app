package com.kurumi.hentai.ui.player

import kotlin.math.min

object RetryPolicy {
    const val MAX_ATTEMPTS = 3

    fun shouldRetry(attempt: Int): Boolean = attempt < MAX_ATTEMPTS

    fun delayMillis(attempt: Int): Long = min(8_000L, 1_000L shl attempt.coerceIn(0, 3))
}

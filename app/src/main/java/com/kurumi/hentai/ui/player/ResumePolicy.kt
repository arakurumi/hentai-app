package com.kurumi.hentai.ui.player

object ResumePolicy {
    const val MIN_RESUME_MS = 3_000L
    const val END_SLACK_MS = 8_000L

    fun startPosition(savedMs: Long?, durationMs: Long): Long {
        if (savedMs == null || savedMs <= 0L) return 0L
        if (savedMs < MIN_RESUME_MS) return 0L
        if (durationMs > 0L && savedMs >= durationMs - END_SLACK_MS) return 0L
        return savedMs
    }
}

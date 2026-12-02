package com.kurumi.hentai.domain.model

data class HistoryItem(
    val videoId: String,
    val title: String,
    val thumbnailUrl: String,
    val positionMs: Long,
    val durationMs: Long,
    val watchedAt: Long,
) {
    val progressFraction: Float
        get() = if (durationMs <= 0L) 0f else (positionMs.toFloat() / durationMs).coerceIn(0f, 1f)
}

fun HistoryItem.toVideoStub(): Video = Video(
    id = videoId,
    title = title,
    description = "",
    thumbnailUrl = thumbnailUrl,
    streamingUrl = "",
    streamingType = StreamingType.PROGRESSIVE,
    durationMs = durationMs,
    category = "",
    releaseDate = "",
    viewCount = 0L,
)

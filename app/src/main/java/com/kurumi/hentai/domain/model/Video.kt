package com.kurumi.hentai.domain.model

/** A single catalogue entry. */
data class Video(
    val id: String,
    val title: String,
    val description: String,
    val thumbnailUrl: String,
    val streamingUrl: String,
    val streamingType: StreamingType,
    val durationMs: Long,
    val category: String,
    val releaseDate: String,
    val viewCount: Long,
    val availableQualities: List<String> = emptyList(),
    val variants: List<VideoVariant> = emptyList(),
) {
    /** Highest advertised rendition, for the small quality badge on cards. */
    val bestQualityLabel: String?
        get() = availableQualities.maxByOrNull { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
}

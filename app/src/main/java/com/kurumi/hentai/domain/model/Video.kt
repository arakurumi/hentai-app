package com.kurumi.hentai.domain.model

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
    val bestQualityLabel: String?
        get() = availableQualities.maxByOrNull { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
}

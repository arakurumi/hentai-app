package com.kurumi.hentai.domain.model

/** One selectable rendition. Switching quality loads a new media item. */
data class VideoVariant(
    val label: String,
    val url: String,
    val streamingType: StreamingType,
)

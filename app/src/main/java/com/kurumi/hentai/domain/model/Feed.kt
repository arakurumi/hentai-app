package com.kurumi.hentai.domain.model

/** Home feeds; each maps to its own endpoint on the active source. */
enum class Feed(val title: String) {
    LATEST("Latest"),
    POPULAR("Popular"),
    TRENDING("Trending"),
}

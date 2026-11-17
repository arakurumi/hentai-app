package com.kurumi.hentai.domain.model

/** One page of a feed. */
data class Page<T>(
    val items: List<T>,
    val page: Int,
    val hasMore: Boolean,
) {
    companion object {
        fun <T> empty(page: Int = 1): Page<T> = Page(emptyList(), page, hasMore = false)
    }
}

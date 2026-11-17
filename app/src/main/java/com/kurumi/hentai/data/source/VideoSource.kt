package com.kurumi.hentai.data.source

import com.kurumi.hentai.domain.model.Category
import com.kurumi.hentai.domain.model.Feed
import com.kurumi.hentai.domain.model.Page
import com.kurumi.hentai.domain.model.Video

/**
 * Everything the app needs from a catalogue backend.
 *
 * Repositories and UI depend only on this contract, so any backend can be swapped in at
 * runtime without touching presentation code.
 */
interface VideoSource {

    /** One page of a home feed, optionally filtered by [category]. */
    suspend fun feed(feed: Feed, category: String?, page: Int, pageSize: Int): Page<Video>

    /** Title search with optional category filter. */
    suspend fun search(query: String, category: String?, page: Int, pageSize: Int): Page<Video>

    /** Full details for one entry, including its playable streams. */
    suspend fun video(id: String): Video

    /** Genres offered by this source, for the browse filters. */
    suspend fun categories(): List<Category>
}

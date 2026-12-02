package com.kurumi.hentai.data.source

import com.kurumi.hentai.domain.model.Category
import com.kurumi.hentai.domain.model.Feed
import com.kurumi.hentai.domain.model.Page
import com.kurumi.hentai.domain.model.Video

interface VideoSource {

    suspend fun feed(feed: Feed, category: String?, page: Int, pageSize: Int): Page<Video>

    suspend fun search(query: String, category: String?, page: Int, pageSize: Int): Page<Video>

    suspend fun video(id: String): Video

    suspend fun categories(): List<Category>
}

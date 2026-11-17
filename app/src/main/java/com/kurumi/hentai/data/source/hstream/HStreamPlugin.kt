package com.kurumi.hentai.data.source.hstream

import com.kurumi.hentai.data.source.SourceIds
import com.kurumi.hentai.data.source.SourceOptions
import com.kurumi.hentai.data.source.SourcePlugin
import com.kurumi.hentai.data.source.VideoSource
import okhttp3.OkHttpClient

/** hstream.moe, served from its own API with native ExoPlayer playback. */
class HStreamPlugin(private val client: OkHttpClient) : SourcePlugin {

    override val id: String = SourceIds.HSTREAM

    override val displayName: String = "HStream"

    override fun create(options: SourceOptions): VideoSource = HStreamSource(client)
}

package com.kurumi.hentai.data.source.hentaitv

import com.kurumi.hentai.data.source.SourceIds
import com.kurumi.hentai.data.source.SourceOptions
import com.kurumi.hentai.data.source.SourcePlugin
import com.kurumi.hentai.data.source.VideoSource
import okhttp3.OkHttpClient

/** The site this app was originally built for, served from its public JSON API. */
class HentaiTvPlugin(private val client: OkHttpClient) : SourcePlugin {

    override val id: String = SourceIds.HENTAI_TV

    override val displayName: String = "Hentai TV"

    override fun create(options: SourceOptions): VideoSource = HentaiTvSource(client)
}

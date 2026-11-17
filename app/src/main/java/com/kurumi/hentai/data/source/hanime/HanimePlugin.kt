package com.kurumi.hentai.data.source.hanime

import com.kurumi.hentai.data.source.SourceIds
import com.kurumi.hentai.data.source.SourceOptions
import com.kurumi.hentai.data.source.SourcePlugin
import com.kurumi.hentai.data.source.VideoSource
import okhttp3.OkHttpClient

/** hanime.tv, catalogued from its public search dump and played in the site's own player. */
class HanimePlugin(private val client: OkHttpClient) : SourcePlugin {

    override val id: String = SourceIds.HANIME

    override val displayName: String = "Hanime"

    override fun create(options: SourceOptions): VideoSource = HanimeSource(client)
}

package com.kurumi.hentai.data.source

import com.kurumi.hentai.data.source.hanime.HanimePlugin
import com.kurumi.hentai.data.source.hentaitv.HentaiTvPlugin
import com.kurumi.hentai.data.source.hstream.HStreamPlugin
import okhttp3.OkHttpClient

fun installedSourcePlugins(client: OkHttpClient): List<SourcePlugin> = listOf(
    HanimePlugin(client),
    HentaiTvPlugin(client),
    HStreamPlugin(client),
)

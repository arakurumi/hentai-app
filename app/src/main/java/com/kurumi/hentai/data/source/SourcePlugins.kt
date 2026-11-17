package com.kurumi.hentai.data.source

import com.kurumi.hentai.data.source.hanime.HanimePlugin
import com.kurumi.hentai.data.source.hentaitv.HentaiTvPlugin
import com.kurumi.hentai.data.source.hstream.HStreamPlugin
import okhttp3.OkHttpClient

/**
 * The plugins bundled in this build, in alphabetical order for Settings.
 *
 * This list is the only registration point. Add a plugin here and it immediately appears in
 * Settings and becomes selectable by the repository.
 */
fun installedSourcePlugins(client: OkHttpClient): List<SourcePlugin> = listOf(
    HanimePlugin(client),
    HentaiTvPlugin(client),
    HStreamPlugin(client),
)

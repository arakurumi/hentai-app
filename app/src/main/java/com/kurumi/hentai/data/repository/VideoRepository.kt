package com.kurumi.hentai.data.repository

import com.kurumi.hentai.core.preferences.CatalogConfigProvider
import com.kurumi.hentai.data.source.ContentUnavailableException
import com.kurumi.hentai.data.source.SourceOptions
import com.kurumi.hentai.data.source.SourceRegistry
import com.kurumi.hentai.data.source.VideoSource
import com.kurumi.hentai.domain.model.Category
import com.kurumi.hentai.domain.model.Feed
import com.kurumi.hentai.domain.model.Page
import com.kurumi.hentai.domain.model.Video
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Single entry point for catalogue access.
 *
 * Resolves the persisted source id through [SourceRegistry], caches the built source per
 * configuration, and wraps failures in [Result] so ViewModels never see network types.
 */
class VideoRepository(
    private val configProvider: CatalogConfigProvider,
    private val sources: SourceRegistry,
) {

    private val mutex = Mutex()
    private var cached: CachedSource? = null

    private data class CachedSource(val key: String, val source: VideoSource)

    suspend fun activeSource(): VideoSource = mutex.withLock {
        val config = configProvider.current()
        val plugin = sources.resolve(config.sourceId)
        val baseUrl = config.baseUrl.trim()

        if (plugin.requiresBaseUrl && baseUrl.isEmpty()) {
            throw ContentUnavailableException(
                "${plugin.displayName} needs a base URL. Add one in Settings.",
            )
        }

        val key = if (plugin.requiresBaseUrl) "${plugin.id}|$baseUrl" else plugin.id
        cached?.takeIf { it.key == key }?.let { return it.source }

        val source = plugin.create(SourceOptions(baseUrl = baseUrl))
        cached = CachedSource(key = key, source = source)
        source
    }

    suspend fun feed(feed: Feed, category: String?, page: Int, pageSize: Int): Result<Page<Video>> =
        runCatchingSource { it.feed(feed, category, page, pageSize) }

    suspend fun search(query: String, category: String?, page: Int, pageSize: Int): Result<Page<Video>> =
        runCatchingSource { it.search(query, category, page, pageSize) }

    suspend fun video(id: String): Result<Video> = runCatchingSource { it.video(id) }

    suspend fun categories(): Result<List<Category>> = runCatchingSource { it.categories() }

    private suspend fun <T> runCatchingSource(block: suspend (VideoSource) -> T): Result<T> = try {
        Result.success(block(activeSource()))
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Throwable) {
        Result.failure(error)
    }
}

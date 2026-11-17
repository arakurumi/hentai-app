package com.kurumi.hentai.data.repository

import com.kurumi.hentai.core.preferences.CatalogConfig
import com.kurumi.hentai.core.preferences.CatalogConfigProvider
import com.kurumi.hentai.data.source.SourcePlugin
import com.kurumi.hentai.data.source.SourceOptions
import com.kurumi.hentai.data.source.SourceIds
import com.kurumi.hentai.data.source.SourceRegistry
import com.kurumi.hentai.data.source.VideoSource
import com.kurumi.hentai.domain.model.Category
import com.kurumi.hentai.domain.model.Feed
import com.kurumi.hentai.domain.model.Page
import com.kurumi.hentai.domain.model.StreamingType
import com.kurumi.hentai.domain.model.Video
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class VideoRepositoryTest {

    private class MutableConfigProvider(var config: CatalogConfig) : CatalogConfigProvider {
        override suspend fun current(): CatalogConfig = config
    }

    private class StubSource(private val error: Throwable? = null) : VideoSource {
        var lastCategory: String? = null

        override suspend fun feed(feed: Feed, category: String?, page: Int, pageSize: Int): Page<Video> {
            error?.let { throw it }
            lastCategory = category
            return Page(items = listOf(sampleVideo("remote-1")), page = page, hasMore = false)
        }

        override suspend fun search(query: String, category: String?, page: Int, pageSize: Int): Page<Video> =
            Page.empty(page)

        override suspend fun video(id: String): Video = error?.let { throw it } ?: sampleVideo(id)

        override suspend fun categories(): List<Category> = emptyList()
    }

    private class StubPlugin(
        override val id: String,
        override val requiresBaseUrl: Boolean = false,
        private val source: VideoSource = StubSource(),
    ) : SourcePlugin {
        override val displayName: String = id

        var creates: Int = 0
        var lastOptions: SourceOptions? = null

        override fun create(options: SourceOptions): VideoSource {
            creates++
            lastOptions = options
            return source
        }
    }

    private fun repository(
        config: MutableConfigProvider,
        site: StubPlugin,
        api: StubPlugin,
    ) = VideoRepository(configProvider = config, sources = SourceRegistry(listOf(site, api)))

    @Test
    fun `site config uses the native site source`() = runTest {
        val site = StubPlugin(SourceIds.HENTAI_TV)
        val repository = repository(
            config = MutableConfigProvider(CatalogConfig(SourceIds.HENTAI_TV)),
            site = site,
            api = StubPlugin(REMOTE_ID, requiresBaseUrl = true),
        )

        val page = repository.feed(Feed.LATEST, null, page = 1, pageSize = 6).getOrThrow()

        assertEquals("remote-1", page.items.single().id)
        assertEquals(1, site.creates)
    }

    @Test
    fun `remote config passes the base url to the provider`() = runTest {
        val source = StubSource()
        val api = StubPlugin(REMOTE_ID, requiresBaseUrl = true, source = source)
        val repository = repository(
            config = MutableConfigProvider(
                CatalogConfig(REMOTE_ID, "https://api.example.com"),
            ),
            site = StubPlugin(SourceIds.HENTAI_TV),
            api = api,
        )

        val page = repository.feed(Feed.POPULAR, "Animation", page = 2, pageSize = 10).getOrThrow()

        assertEquals("https://api.example.com", api.lastOptions?.baseUrl)
        assertEquals("Animation", source.lastCategory)
        assertEquals(2, page.page)
    }

    @Test
    fun `blank base url for a remote plugin fails with a readable message`() = runTest {
        val repository = repository(
            config = MutableConfigProvider(CatalogConfig(REMOTE_ID, "   ")),
            site = StubPlugin(SourceIds.HENTAI_TV),
            api = StubPlugin(REMOTE_ID, requiresBaseUrl = true),
        )

        val result = repository.feed(Feed.LATEST, null, page = 1, pageSize = 10)

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message.orEmpty().contains("base URL"))
    }

    @Test
    fun `unknown source falls back to the default`() = runTest {
        val site = StubPlugin(SourceIds.HENTAI_TV)
        val repository = repository(
            config = MutableConfigProvider(CatalogConfig("removed-provider")),
            site = site,
            api = StubPlugin(REMOTE_ID, requiresBaseUrl = true),
        )

        repository.feed(Feed.LATEST, null, page = 1, pageSize = 4).getOrThrow()

        assertEquals(1, site.creates)
    }

    @Test
    fun `failures are returned as Result failure`() = runTest {
        val repository = repository(
            config = MutableConfigProvider(
                CatalogConfig(REMOTE_ID, "https://api.example.com"),
            ),
            site = StubPlugin(SourceIds.HENTAI_TV),
            api = StubPlugin(
                REMOTE_ID,
                requiresBaseUrl = true,
                source = StubSource(error = IOException("offline")),
            ),
        )

        val result = repository.feed(Feed.LATEST, null, page = 1, pageSize = 10)

        assertTrue(result.isFailure)
        assertNotNull(result.exceptionOrNull())
    }

    @Test
    fun `repeated calls reuse the cached source`() = runTest {
        val api = StubPlugin(REMOTE_ID, requiresBaseUrl = true)
        val repository = repository(
            config = MutableConfigProvider(
                CatalogConfig(REMOTE_ID, "https://api.example.com"),
            ),
            site = StubPlugin(SourceIds.HENTAI_TV),
            api = api,
        )

        repository.feed(Feed.LATEST, null, page = 1, pageSize = 4).getOrThrow()
        repository.feed(Feed.LATEST, null, page = 1, pageSize = 4).getOrThrow()

        assertEquals(1, api.creates)
    }

    @Test
    fun `switching provider rebuilds the source`() = runTest {
        val config = MutableConfigProvider(CatalogConfig(SourceIds.HENTAI_TV))
        val site = StubPlugin(SourceIds.HENTAI_TV)
        val api = StubPlugin(REMOTE_ID, requiresBaseUrl = true)
        val repository = repository(config = config, site = site, api = api)

        repository.feed(Feed.LATEST, null, page = 1, pageSize = 4).getOrThrow()
        config.config = CatalogConfig(REMOTE_ID, "https://api.example.com")
        repository.feed(Feed.LATEST, null, page = 1, pageSize = 4).getOrThrow()

        assertEquals(1, site.creates)
        assertEquals(1, api.creates)
    }
}

/** A base-URL-fed plugin id, used only to exercise the generic plugin path. */
private const val REMOTE_ID = "remote-api"

private fun sampleVideo(id: String) = Video(
    id = id,
    title = "Sample $id",
    description = "",
    thumbnailUrl = "https://example.com/thumb.jpg",
    streamingUrl = "https://example.com/stream.m3u8",
    streamingType = StreamingType.HLS,
    durationMs = 60_000L,
    category = "Animation",
    releaseDate = "2025-01-01",
    viewCount = 10L,
)

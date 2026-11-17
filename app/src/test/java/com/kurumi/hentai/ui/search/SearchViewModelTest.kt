package com.kurumi.hentai.ui.search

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
import com.kurumi.hentai.data.repository.VideoRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private class FakeSource : VideoSource {
        private val catalog = listOf(
            video("b1", "Bunny hop", "Cinematic"),
            video("b2", "Bunny tears", "Animation"),
            video("t1", "Tears of steel", "Cinematic"),
        )

        override suspend fun feed(feed: Feed, category: String?, page: Int, pageSize: Int): Page<Video> =
            Page(catalog, page, hasMore = false)

        override suspend fun search(query: String, category: String?, page: Int, pageSize: Int): Page<Video> =
            Page(catalog.filter { it.title.contains(query, ignoreCase = true) }, page, hasMore = false)

        override suspend fun video(id: String): Video = catalog.first { it.id == id }

        override suspend fun categories(): List<Category> = emptyList()
    }

    private fun repository() = VideoRepository(
        configProvider = object : CatalogConfigProvider {
            override suspend fun current() = CatalogConfig(SourceIds.HENTAI_TV)
        },
        sources = SourceRegistry(
            listOf(
                object : SourcePlugin {
                    override val id: String = SourceIds.HENTAI_TV
                    override val displayName: String = "Test"

                    override fun create(options: SourceOptions): VideoSource = FakeSource()
                },
            ),
        ),
    )

    @Test
    fun `typing runs a debounced search`() = runTest(dispatcher) {
        val viewModel = SearchViewModel(repository())
        advanceUntilIdle()

        viewModel.onQueryChange("bunny")
        advanceTimeBy(400)
        advanceUntilIdle()

        val state = viewModel.state.value
        assertFalse(state.isLoading)
        assertTrue(state.hasSearched)
        assertEquals(2, state.results.size)
        assertTrue(state.results.all { it.title.contains("bunny", ignoreCase = true) })
    }

    @Test
    fun `search does not apply a category filter`() = runTest(dispatcher) {
        val viewModel = SearchViewModel(repository())
        advanceUntilIdle()

        viewModel.onQueryChange("tears")
        advanceTimeBy(400)
        advanceUntilIdle()

        val results = viewModel.state.value.results
        assertEquals(2, results.size)
        assertTrue(results.any { it.category == "Cinematic" })
        assertTrue(results.any { it.category == "Animation" })
    }

    @Test
    fun `clearing the query resets results`() = runTest(dispatcher) {
        val viewModel = SearchViewModel(repository())
        advanceUntilIdle()

        viewModel.onQueryChange("bunny")
        advanceTimeBy(400)
        advanceUntilIdle()
        assertTrue(viewModel.state.value.results.isNotEmpty())

        viewModel.onQueryChange("")
        advanceTimeBy(400)
        advanceUntilIdle()

        val state = viewModel.state.value
        assertTrue(state.results.isEmpty())
        assertFalse(state.hasSearched)
    }
}

private fun video(id: String, title: String, category: String) = Video(
    id = id,
    title = title,
    description = "",
    thumbnailUrl = "https://example.com/thumb.jpg",
    streamingUrl = "https://example.com/stream.m3u8",
    streamingType = StreamingType.HLS,
    durationMs = 60_000L,
    category = category,
    releaseDate = "2025-01-01",
    viewCount = 10L,
)

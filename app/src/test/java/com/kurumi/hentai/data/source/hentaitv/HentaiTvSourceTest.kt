package com.kurumi.hentai.data.source.hentaitv

import com.kurumi.hentai.domain.model.Feed
import com.kurumi.hentai.domain.model.StreamingType
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HentaiTvSourceTest {

    private val genresRsc =
        """2:{"genres":[{"name":"Ahegao","count":424},{"name":"loli","count":3},{"name":"Romance","count":10}]}"""

    private val browseJson = """
        {
          "videos": [
            {
              "slug": "abc-episode-1",
              "title": "Abc",
              "ep": 1,
              "views": 4200,
              "duration": "19:26",
              "tags": ["Ahegao", "Romance"],
              "cover": "/uploads/abc.jpg",
              "embedUrl": "https://nhplayer.com/v/abc/",
              "releasedAt": "2026-11-08T23:27:56.155Z"
            }
          ],
          "total": 112,
          "pages": 4
        }
    """.trimIndent()

    private val watchHtml = """
        <html><head><script type="application/ld+json">
        [{"@type":"VideoObject","name":"Abc Episode 1 - Watch on Site",
          "thumbnailUrl":["https://hentai.tv/uploads/abc.jpg"],
          "duration":"PT19M26S","uploadDate":"2026-11-08T00:00:00Z",
          "embedUrl":"https://nhplayer.com/v/abc/","genre":["Ahegao"],
          "interactionStatistic":{"userInteractionCount":4200}}]
        </script></head><body></body></html>
    """.trimIndent()

    private fun fakeClient(
        requests: MutableList<Request>,
        genresPayload: String = genresRsc,
        browsePayload: String = browseJson,
    ): OkHttpClient = OkHttpClient.Builder()
        .addInterceptor { chain ->
            val request = chain.request()
            requests += request
            val body = when {
                request.header("RSC") == "1" -> genresPayload
                request.url.encodedPath == "/api/browse" -> browsePayload
                request.url.encodedPath == "/api/search" -> browsePayload
                request.url.encodedPath.startsWith("/hentai/") -> watchHtml
                else -> "{}"
            }
            Response.Builder()
                .request(request)
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .body(body.toResponseBody("application/json".toMediaType()))
                .build()
        }
        .build()

    @Test
    fun `feed calls the site api with sort pagination and genre`() = runTest {
        val requests = mutableListOf<Request>()
        val source = HentaiTvSource(fakeClient(requests), "https://hentai.tv")

        val page = source.feed(Feed.POPULAR, "Ahegao", page = 2, pageSize = 28)

        assertEquals(1, page.items.size)
        assertTrue(page.hasMore)
        assertEquals(StreamingType.EMBED, page.items.single().streamingType)
        assertEquals("Abc · EP 1", page.items.single().title)
        assertEquals("https://hentai.tv/uploads/abc.jpg", page.items.single().thumbnailUrl)

        val browse = requests.first { it.url.encodedPath == "/api/browse" }
        assertEquals("Most Viewed", browse.url.queryParameter("sort"))
        assertEquals("2", browse.url.queryParameter("page"))
        assertEquals("Ahegao", browse.url.queryParameter("genres"))
    }

    @Test
    fun `search sends the query and maps results`() = runTest {
        val requests = mutableListOf<Request>()
        val source = HentaiTvSource(fakeClient(requests), "https://hentai.tv")

        val page = source.search("big boobs", category = null, page = 1, pageSize = 40)

        assertEquals(1, page.items.size)
        assertFalse(page.hasMore)
        val search = requests.first { it.url.encodedPath == "/api/search" }
        assertEquals("big boobs", search.url.queryParameter("q"))
        assertEquals("40", search.url.queryParameter("limit"))
    }

    @Test
    fun `watch page json ld resolves a single video`() = runTest {
        val requests = mutableListOf<Request>()
        val source = HentaiTvSource(fakeClient(requests), "https://hentai.tv")

        val video = source.video("abc-episode-1")

        assertEquals("abc-episode-1", video.id)
        assertEquals("Abc Episode 1", video.title)
        assertEquals(StreamingType.EMBED, video.streamingType)
        assertEquals(1_166_000L, video.durationMs)
        assertTrue(requests.any { it.url.encodedPath == "/hentai/abc-episode-1" })
    }

    @Test
    fun `categories follow the site genre counts`() = runTest {
        val source = HentaiTvSource(fakeClient(mutableListOf()), "https://hentai.tv")

        val categories = source.categories()

        assertEquals(listOf("Ahegao", "Romance", "loli"), categories.map { it.name })
    }
}

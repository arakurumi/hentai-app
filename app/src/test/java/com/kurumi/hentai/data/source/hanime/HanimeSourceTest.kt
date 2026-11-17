package com.kurumi.hentai.data.source.hanime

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

class HanimeSourceTest {

    private val catalogueJson = """
        {
          "data": [
            {
              "id": 3512,
              "slug": "shikkaku-ishi-2",
              "name": "Shikkaku Ishi 2",
              "search_titles": "Shikkaku Ishi 2 失格医師",
              "description": "<p>Second part of the story.</p>",
              "views": 500,
              "likes": 30,
              "cover_url": "https://hanime-cdn.com/covers/shikkaku-ishi-2.png",
              "poster_url": "https://hanime-cdn.com/posters/shikkaku-ishi-2.jpg",
              "tags": ["Big Boobs", "Plot"],
              "created_at_unix": 3000,
              "released_at_unix": 2000,
              "released_at": "2026-10-02T00:00:00.000Z"
            },
            {
              "id": 7,
              "slug": "alpha",
              "name": "Alpha",
              "search_titles": "",
              "description": "",
              "views": 900,
              "likes": 10,
              "cover_url": "https://hanime-cdn.com/covers/alpha.png",
              "tags": ["Plot"],
              "created_at_unix": 1000,
              "released_at_unix": 4000,
              "released_at": "2026-11-09T00:00:00.000Z"
            }
          ],
          "ads": []
        }
    """.trimIndent()

    private fun fakeClient(requests: MutableList<Request>): OkHttpClient = OkHttpClient.Builder()
        .addInterceptor { chain ->
            val request = chain.request()
            requests += request
            Response.Builder()
                .request(request)
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .body(catalogueJson.toResponseBody("application/json".toMediaType()))
                .build()
        }
        .build()

    @Test
    fun `popular feed sorts by views and paginates`() = runTest {
        val source = HanimeSource(fakeClient(mutableListOf()))

        val first = source.feed(Feed.POPULAR, null, page = 1, pageSize = 1)

        assertEquals(listOf("alpha"), first.items.map { it.id })
        assertTrue(first.hasMore)
        assertEquals(StreamingType.EMBED, first.items.single().streamingType)
        assertEquals(
            "https://hanime.tv/videos/hentai/alpha",
            first.items.single().streamingUrl,
        )

        val second = source.feed(Feed.POPULAR, null, page = 2, pageSize = 1)
        assertEquals(listOf("shikkaku-ishi-2"), second.items.map { it.id })
        assertFalse(second.hasMore)
    }

    @Test
    fun `latest feed uses the upload date`() = runTest {
        val source = HanimeSource(fakeClient(mutableListOf()))

        val page = source.feed(Feed.LATEST, null, page = 1, pageSize = 10)

        assertEquals(listOf("shikkaku-ishi-2", "alpha"), page.items.map { it.id })
    }

    @Test
    fun `category filter matches a tag`() = runTest {
        val source = HanimeSource(fakeClient(mutableListOf()))

        val page = source.feed(Feed.POPULAR, "big boobs", page = 1, pageSize = 10)

        assertEquals(listOf("shikkaku-ishi-2"), page.items.map { it.id })
        assertEquals("Big Boobs", page.items.single().category)
    }

    @Test
    fun `search matches titles and the alternate title list`() = runTest {
        val source = HanimeSource(fakeClient(mutableListOf()))

        assertEquals(
            listOf("shikkaku-ishi-2"),
            source.search("shikkaku", null, page = 1, pageSize = 10).items.map { it.id },
        )
        assertEquals(
            listOf("shikkaku-ishi-2"),
            source.search("失格", null, page = 1, pageSize = 10).items.map { it.id },
        )
    }

    @Test
    fun `video maps description and embed url`() = runTest {
        val source = HanimeSource(fakeClient(mutableListOf()))

        val video = source.video("shikkaku-ishi-2")

        assertEquals("Shikkaku Ishi 2", video.title)
        assertEquals("Second part of the story.", video.description)
        assertEquals("2026-10-02", video.releaseDate)
        assertEquals(500L, video.viewCount)
        assertEquals(0L, video.durationMs)
        assertEquals(StreamingType.EMBED, video.streamingType)
    }

    @Test
    fun `categories count tags`() = runTest {
        val source = HanimeSource(fakeClient(mutableListOf()))

        val categories = source.categories()

        assertEquals(listOf("Plot", "Big Boobs"), categories.map { it.name })
        assertEquals(listOf(2, 1), categories.map { it.count })
        assertEquals(listOf("plot", "big boobs"), categories.map { it.id })
    }

    @Test
    fun `catalogue is downloaded once per source`() = runTest {
        val requests = mutableListOf<Request>()
        val source = HanimeSource(fakeClient(requests))

        source.feed(Feed.LATEST, null, page = 1, pageSize = 10)
        source.feed(Feed.POPULAR, null, page = 1, pageSize = 10)
        source.categories()

        assertEquals(1, requests.size)
    }
}

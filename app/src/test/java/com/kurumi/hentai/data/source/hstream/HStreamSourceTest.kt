package com.kurumi.hentai.data.source.hstream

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

class HStreamSourceTest {

    private val catalogueJson = """
        [
          {
            "title": "Muramata-san no Aijou",
            "title_jpn": "\u6751\u53c8\u3055\u3093\u306e\u611b\u60c5",
            "slug": "muramata-san-no-aijou",
            "episodes": [
              {"episode": 1, "slug": "muramata-san-no-aijou-1"},
              {"episode": 2, "slug": "muramata-san-no-aijou-2"}
            ]
          }
        ]
    """.trimIndent()

    private val detailHtml = """
        <html><head>
        <script type="application/ld+json">
        {"@context":"https://schema.org","@type":"VideoObject",
         "name":"Muramata-san no Aijou Episode 1",
         "description":"A boss and her subordinate.",
         "thumbnailUrl":"https://hstream.moe/images/hentai/muramata-san-no-aijou/gallery-ep-1-0.webp",
         "genre":["Hand Job","4K"],
         "uploadDate":"2026-10-25T15:24:19+00:00",
         "interactionStatistic":{"@type":"InteractionCounter","userInteractionCount":56758}}
        </script>
        </head><body>
        <input type="hidden" name="_token" value="token123">
        <input id="e_id" type="hidden" value="2046" />
        </body></html>
    """.trimIndent()

    private val playerJson = """
        {"title":"Muramata-san no Aijou - 1",
         "poster":"/images/hentai/muramata-san-no-aijou/gallery-ep-1-0.webp",
         "interpolated":1,"interpolated_uhd":0,
         "stream_url":"2026/Muramatasan.no.Aijou/E01",
         "stream_domains":["https://imoto-str.ane-h.xyz","https://chibi-str.imoto-h.xyz"],
         "asia_stream_domains":["https://komako-b-str.musume-h.xyz"],
         "extra_subtitles":{}}
    """.trimIndent()

    private val manifestXml = """
        <MPD mediaPresentationDuration="PT19M17.2S"></MPD>
    """.trimIndent()

    private val searchHtml = """
        <html><body>
        <input wire:model="tags" type="checkbox" id="tags-anal" name="tags[]" value="anal" class="peer hidden">
        <label for="tags-anal">Anal</label>
        <input wire:model="tags" type="checkbox" id="tags-loli" name="tags[]" value="loli" class="peer hidden">
        <label for="tags-loli">Loli</label>
        <a href="https://hstream.moe/hentai/muramata-san-no-aijou-1">x</a>
        <a href="https://hstream.moe/hentai/muramata-san-no-aijou">series</a>
        <a href="https://hstream.moe/hentai/muramata-san-no-aijou-1">dup</a>
        </body></html>
    """.trimIndent()

    private fun client(requests: MutableList<Request> = mutableListOf()): OkHttpClient =
        OkHttpClient.Builder()
            .addInterceptor { chain ->
                val request = chain.request()
                requests += request
                val path = request.url.encodedPath
                val body = when {
                    path == "/v1/hentai-list" -> catalogueJson
                    path == "/player/api" -> playerJson
                    path.endsWith("/manifest.mpd") -> manifestXml
                    path.startsWith("/hentai/") -> detailHtml
                    path == "/search" -> searchHtml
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
    fun `latest feed comes from the api list in order`() = runTest {
        val source = HStreamSource(client(), "https://hstream.moe")

        val first = source.feed(Feed.LATEST, category = null, page = 1, pageSize = 1)
        val second = source.feed(Feed.LATEST, category = null, page = 2, pageSize = 1)

        assertEquals("Muramata-san no Aijou - 1", first.items.single().title)
        assertTrue(first.hasMore)
        assertEquals("Muramata-san no Aijou - 2", second.items.single().title)
        assertFalse(second.hasMore)
        assertEquals(
            "https://hstream.moe/images/hentai/muramata-san-no-aijou/cover-ep-1.webp",
            first.items.single().thumbnailUrl,
        )
    }

    @Test
    fun `search matches the cached catalogue`() = runTest {
        val source = HStreamSource(client(), "https://hstream.moe")

        val page = source.search("muramata", category = null, page = 1, pageSize = 40)

        assertEquals(2, page.items.size)
        assertFalse(page.hasMore)
        assertEquals("muramata-san-no-aijou-2", page.items[1].id)
    }

    @Test
    fun `episode resolves the player api into a native mp4`() = runTest {
        val requests = mutableListOf<Request>()
        val source = HStreamSource(client(requests), "https://hstream.moe")

        val video = source.video("muramata-san-no-aijou-1")

        assertEquals(
            "https://imoto-str.ane-h.xyz/2026/Muramatasan.no.Aijou/E01/x264.720p.mp4",
            video.streamingUrl,
        )
        assertEquals(StreamingType.PROGRESSIVE, video.streamingType)
        assertEquals("Muramata-san no Aijou Episode 1", video.title)
        assertEquals("Hand Job", video.category)
        assertEquals("2026-10-25", video.releaseDate)
        assertEquals(56_758L, video.viewCount)
        assertEquals(1_157_200L, video.durationMs)
        assertEquals(listOf("720p"), video.variants.map { it.label })

        val playerRequest = requests.first { it.url.encodedPath == "/player/api" }
        assertEquals("token123", playerRequest.header("X-CSRF-TOKEN"))
    }

    @Test
    fun `tag browsing turns the display name into a slug`() = runTest {
        val requests = mutableListOf<Request>()
        val source = HStreamSource(client(requests), "https://hstream.moe")

        source.feed(Feed.POPULAR, category = "Big Boobs", page = 1, pageSize = 2)

        val search = requests.first { it.url.encodedPath == "/search" }
        assertEquals("big-boobs", search.url.queryParameter("tags[0]"))
        assertEquals("view-count", search.url.queryParameter("order"))
    }

    @Test
    fun `av1 devices get the 4k dash variants`() = runTest {
        val source = HStreamSource(client(), "https://hstream.moe", av1Supported = { true })

        val video = source.video("muramata-san-no-aijou-1")

        assertEquals(
            listOf("2160p", "1080p48", "1080p", "720p"),
            video.variants.map { it.label },
        )
        assertEquals(
            "https://imoto-str.ane-h.xyz/2026/Muramatasan.no.Aijou/E01/2160/manifest.mpd",
            video.streamingUrl,
        )
        assertEquals(StreamingType.DASH, video.streamingType)
        assertEquals("2160p", video.bestQualityLabel)
    }

    @Test
    fun `categories map the site tags`() = runTest {
        val source = HStreamSource(client(), "https://hstream.moe")

        val categories = source.categories()

        assertEquals(listOf("anal", "loli"), categories.map { it.id })
        assertEquals(listOf("Anal", "Loli"), categories.map { it.name })
    }

    @Test
    fun `listing parser keeps only episode links and dedupes`() {
        val slugs = parseHStreamEpisodeSlugs(searchHtml)

        assertEquals(listOf("muramata-san-no-aijou-1"), slugs)
    }
}

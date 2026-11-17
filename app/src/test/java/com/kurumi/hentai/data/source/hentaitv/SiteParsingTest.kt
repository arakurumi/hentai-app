package com.kurumi.hentai.data.source.hentaitv

import com.kurumi.hentai.core.util.parseClockDuration
import com.kurumi.hentai.domain.model.StreamingType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SiteParsingTest {

    private val rowJson = """
        {
          "id": "cmw8gqbju07uvvsokc46bo5v6",
          "slug": "muramata-san-no-aijou-episode-2",
          "title": "Muramata-san no Aijou",
          "ep": 2,
          "views": 544065,
          "rating": 7.8,
          "censored": true,
          "brand": "Queen Bee",
          "quality": "1080p",
          "duration": "19:26",
          "tags": ["Ahegao", "Romance"],
          "cover": "/uploads/aih/episodes/mw8gn1wc-2da660d9.jpg",
          "embedUrl": "https://nhplayer.com/v/F3w6jnf5VYygHXM/",
          "description": "Episode description.",
          "releasedAt": "2026-11-08T23:27:56.155Z"
        }
    """.trimIndent()

    @Test
    fun `catalogue row maps to an embed video`() {
        val dto = HentaiTvJson.decodeFromString<HentaiTvVideoDto>(rowJson)

        val video = requireNotNull(dto.toDomain(setOf("Ahegao")))

        assertEquals("muramata-san-no-aijou-episode-2", video.id)
        assertEquals("Muramata-san no Aijou · EP 2", video.title)
        assertEquals(StreamingType.EMBED, video.streamingType)
        assertEquals("https://nhplayer.com/v/F3w6jnf5VYygHXM/", video.streamingUrl)
        assertEquals("https://hentai.tv/uploads/aih/episodes/mw8gn1wc-2da660d9.jpg", video.thumbnailUrl)
        assertEquals(1_166_000L, video.durationMs)
        assertEquals("Ahegao", video.category)
        assertEquals("2026-11-08", video.releaseDate)
        assertEquals(544_065L, video.viewCount)
        assertEquals(listOf("1080p"), video.availableQualities)
    }

    @Test
    fun `rows without an embed url are skipped`() {
        val dto = HentaiTvJson.decodeFromString<HentaiTvVideoDto>(rowJson).copy(embedUrl = null)
        assertNull(dto.toDomain())
    }

    @Test
    fun `clock durations are parsed`() {
        assertEquals(1_166_000L, parseClockDuration("19:26"))
        assertEquals(3_723_000L, parseClockDuration("1:02:03"))
        assertEquals(0L, parseClockDuration("nope"))
        assertEquals(0L, parseClockDuration(null))
    }

    @Test
    fun `genres are extracted from the flight payload`() {
        val payload = """2:{"initialVideos":[],"genres":[{"name":"Ahegao","count":424},""" +
            """{"name":"Romance","count":10}]}\n3:["$","div"]"""

        val genres = parseHentaiTvGenres(payload)

        assertEquals(listOf("Ahegao", "Romance"), genres.map { it.name })
        assertEquals(424, genres.first().count)
    }

    @Test
    fun `json ld watch page is mapped`() {
        val html = """
            <html><head><script type="application/ld+json">
            [{"@context":"https://schema.org","@type":"VideoObject",
              "name":"Test Episode 2 - Watch on AnimeIDHentai",
              "description":"A description.",
              "thumbnailUrl":["https://hentai.tv/uploads/test.jpg"],
              "duration":"PT19M26S",
              "uploadDate":"2026-11-08T23:27:56.155Z",
              "embedUrl":"https://nhplayer.com/v/abc123/",
              "genre":["Ahegao","Romance"],
              "interactionStatistic":{"userInteractionCount":12345}}]
            </script></head><body></body></html>
        """.trimIndent()

        val video = requireNotNull(parseJsonLdVideo(html, "test-slug", setOf("Romance")))

        assertEquals("test-slug", video.id)
        assertEquals("Test Episode 2", video.title)
        assertEquals(StreamingType.EMBED, video.streamingType)
        assertEquals("https://nhplayer.com/v/abc123/", video.streamingUrl)
        assertEquals(1_166_000L, video.durationMs)
        assertEquals("Romance", video.category)
        assertEquals(12_345L, video.viewCount)
        assertEquals("https://hentai.tv/uploads/test.jpg", video.thumbnailUrl)
    }
}

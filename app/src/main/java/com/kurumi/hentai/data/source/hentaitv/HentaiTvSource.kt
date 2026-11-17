package com.kurumi.hentai.data.source.hentaitv

import com.kurumi.hentai.core.network.UserAgents
import com.kurumi.hentai.data.source.ContentUnavailableException
import com.kurumi.hentai.data.source.VideoSource
import com.kurumi.hentai.data.source.isBlockedContent
import com.kurumi.hentai.domain.model.Category
import com.kurumi.hentai.domain.model.Feed
import com.kurumi.hentai.domain.model.Page
import com.kurumi.hentai.domain.model.Video
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

/**
 * Native catalogue backed by the hentai.tv web API.
 *
 * Uses the same JSON endpoints the site itself calls (`/api/browse`, `/api/search`) and the
 * schema.org payload of the watch page for single-video lookups. Playback stays with the
 * site's own nhplayer embed ([com.kurumi.hentai.domain.model.StreamingType.EMBED]).
 */
class HentaiTvSource(
    private val client: OkHttpClient,
    private val siteBaseUrl: String = HENTAI_TV_BASE_URL,
) : VideoSource {

    private val videoCache = LinkedHashMap<String, Video>(64, 0.75f, true)

    @Volatile
    private var genresCache: List<HentaiTvGenreDto> = emptyList()

    @Volatile
    private var genresFetchedAtMs: Long = 0L

    override suspend fun feed(
        feed: Feed,
        category: String?,
        page: Int,
        pageSize: Int,
    ): Page<Video> = withContext(Dispatchers.IO) {
        val safePage = page.coerceAtLeast(1)
        val sort = when (feed) {
            Feed.LATEST -> "Most Recent"
            Feed.POPULAR -> "Most Viewed"
            Feed.TRENDING -> "Trending"
        }
        val payload = getJson(
            apiUrl("api/browse")
                .addQueryParameter("sort", sort)
                .addQueryParameter("page", safePage.toString())
                .apply { category?.takeIf { it.isNotBlank() }?.let { addQueryParameter("genres", it) } }
                .build(),
        )
        val response = HentaiTvJson.decodeFromString<HentaiTvBrowseResponse>(payload)
        val videos = mapVideos(response.videos)
        Page(items = videos, page = safePage, hasMore = safePage < response.pages)
    }

    override suspend fun search(
        query: String,
        category: String?,
        page: Int,
        pageSize: Int,
    ): Page<Video> = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.isEmpty()) return@withContext Page.empty(page.coerceAtLeast(1))

        val payload = getJson(
            apiUrl("api/search")
                .addQueryParameter("q", clean)
                .addQueryParameter("limit", SEARCH_LIMIT.toString())
                .build(),
        )
        val response = HentaiTvJson.decodeFromString<HentaiTvSearchResponse>(payload)
        val videos = mapVideos(response.videos)
            .filter { category == null || it.category.equals(category, ignoreCase = true) }
        Page(items = videos, page = 1, hasMore = false)
    }

    override suspend fun video(id: String): Video = withContext(Dispatchers.IO) {
        val slug = id.trim()
        if (slug.isEmpty()) throw ContentUnavailableException("Missing video id")

        cachedVideo(slug)?.let { return@withContext it }

        val html = getText(
            apiUrl("hentai").addPathSegment(slug).build(),
            accept = "text/html,application/xhtml+xml",
            referer = "$siteBaseUrl/",
        )
        val genreNames = runCatching { loadGenres().map { it.name }.toSet() }.getOrDefault(emptySet())
        val video = parseJsonLdVideo(html, slug, genreNames)
            ?: throw ContentUnavailableException("This video is not available")
        cacheVideo(video)
        video
    }

    override suspend fun categories(): List<Category> = withContext(Dispatchers.IO) {
        loadGenres()
            .filterNot { isBlockedContent(listOf(it.name)) }
            .sortedByDescending { it.count }
            .take(CATEGORY_LIMIT)
            .map { Category(id = it.name, name = it.name, count = it.count) }
    }

    private fun mapVideos(rows: List<HentaiTvVideoDto>): List<Video> {
        val genreNames = runCatching { loadGenres().map { it.name }.toSet() }.getOrDefault(emptySet())
        return rows.mapNotNull { row ->
            row.toDomain(genreNames)?.also(::cacheVideo)
        }
    }

    @Synchronized
    private fun loadGenres(): List<HentaiTvGenreDto> {
        val now = System.currentTimeMillis()
        if (genresCache.isNotEmpty() && now - genresFetchedAtMs < GENRES_TTL_MS) {
            return genresCache
        }

        val rsc = runCatching {
            getText(
                apiUrl("browse").build(),
                accept = "text/x-component",
                referer = "$siteBaseUrl/browse",
                extraHeader = "RSC" to "1",
            )
        }.getOrNull() ?: return genresCache

        val parsed = parseHentaiTvGenres(rsc)
        if (parsed.isNotEmpty()) {
            genresCache = parsed
            genresFetchedAtMs = now
        }
        return parsed.ifEmpty { genresCache }
    }

    private fun cachedVideo(id: String): Video? = synchronized(videoCache) { videoCache[id] }

    private fun cacheVideo(video: Video) = synchronized(videoCache) {
        videoCache[video.id] = video
        if (videoCache.size > VIDEO_CACHE_SIZE) {
            videoCache.keys.firstOrNull()?.let(videoCache::remove)
        }
    }

    private fun apiUrl(path: String): HttpUrl.Builder =
        siteBaseUrl.toHttpUrl().newBuilder().addPathSegments(path)

    private fun getJson(url: HttpUrl): String = getText(
        url = url,
        accept = "application/json, text/plain, */*",
        referer = "$siteBaseUrl/",
    )

    private fun getText(
        url: HttpUrl,
        accept: String,
        referer: String,
        extraHeader: Pair<String, String>? = null,
    ): String {
        val request = Request.Builder()
            .url(url)
            .header("Accept", accept)
            .header("Accept-Language", "en-US,en;q=0.9")
            .header("Referer", referer)
            .header("User-Agent", UserAgents.DESKTOP)
            .apply { extraHeader?.let { (name, value) -> header(name, value) } }
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                if (response.code == 404) throw ContentUnavailableException("Not found")
                throw IOException("HTTP ${response.code} for ${url.encodedPath}")
            }
            return response.body.string().ifBlank {
                throw IOException("Empty response for ${url.encodedPath}")
            }
        }
    }

    private companion object {
        const val GENRES_TTL_MS = 15 * 60 * 1000L
        const val CATEGORY_LIMIT = 18
        const val SEARCH_LIMIT = 40
        const val VIDEO_CACHE_SIZE = 256
    }
}

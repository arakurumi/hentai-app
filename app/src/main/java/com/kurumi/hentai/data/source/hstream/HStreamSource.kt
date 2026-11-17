package com.kurumi.hentai.data.source.hstream

import android.media.MediaCodecList
import com.kurumi.hentai.core.network.UserAgents
import com.kurumi.hentai.core.util.parseIsoDuration
import com.kurumi.hentai.data.source.ContentUnavailableException
import com.kurumi.hentai.data.source.isBlockedContent
import com.kurumi.hentai.data.source.VideoSource
import com.kurumi.hentai.domain.model.Category
import com.kurumi.hentai.domain.model.Feed
import com.kurumi.hentai.domain.model.Page
import com.kurumi.hentai.domain.model.StreamingType
import com.kurumi.hentai.domain.model.Video
import com.kurumi.hentai.domain.model.VideoVariant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.Locale

/**
 * Catalogue backed by hstream.moe's own JSON API.
 *
 * Everything structural comes from the API: `/v1/hentai-list` for series and episodes and
 * `POST /player/api` for the stream itself. Because that endpoint returns the storage path of
 * the episode, playback uses the progressive MP4 directly with ExoPlayer instead of embedding
 * the site's web player. Only metadata the API omits (description, genres, views, episode id)
 * is read from the episode page, and the page's genre chips supply the browse filters.
 */
private fun deviceSupportsAv1(): Boolean = runCatching {
    MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.any { info ->
        !info.isEncoder && info.supportedTypes.any { type ->
            type.equals("video/av01", ignoreCase = true)
        }
    }
}.getOrDefault(false)

private val mediaPresentationRegex = Regex("mediaPresentationDuration=\"([^\"]+)\"")

class HStreamSource(
    client: OkHttpClient,
    private val baseUrl: String = HSTREAM_BASE_URL,
    private val av1Supported: () -> Boolean = ::deviceSupportsAv1,
) : VideoSource {

    private val client = client.newBuilder()
        .cookieJar(MemoryCookieJar())
        .build()

    private val lock = Any()
    private val videoCache = LinkedHashMap<String, Video>(64, 0.75f, true)

    private var catalogueCache: CachedCatalogue? = null
    private var genresCache: List<HStreamGenre> = emptyList()
    private var genresFetchedAtMs: Long = 0L
    private val slugPageCache = HashMap<String, CachedSlugs>()

    override suspend fun feed(
        feed: Feed,
        category: String?,
        page: Int,
        pageSize: Int,
    ): Page<Video> = withContext(Dispatchers.IO) {
        val safePage = page.coerceAtLeast(1)
        val size = pageSize.coerceAtLeast(1)

        if (!category.isNullOrBlank()) {
            return@withContext pagedFromSearch(
                order = feedOrder(feed),
                tag = category.trim(),
                page = safePage,
                pageSize = size,
            )
        }

        if (feed == Feed.LATEST) {
            return@withContext latestPage(safePage, size)
        }

        pagedFromSearch(
            order = feedOrder(feed),
            tag = null,
            page = safePage,
            pageSize = size,
        )
    }

    override suspend fun search(
        query: String,
        category: String?,
        page: Int,
        pageSize: Int,
    ): Page<Video> = withContext(Dispatchers.IO) {
        val clean = query.trim()
        val safePage = page.coerceAtLeast(1)
        val size = pageSize.coerceAtLeast(1)
        if (clean.isEmpty()) return@withContext Page.empty(safePage)

        val matches = catalogue().series
            .filter { series ->
                series.title.contains(clean, ignoreCase = true) ||
                    series.titleJpn?.contains(clean, ignoreCase = true) == true
            }
            .flatMap { series -> series.episodes.mapNotNull { episode -> episodeRef(series, episode) } }

        val pageRefs = matches.slicePage(safePage, size)
        Page(items = pageRefs.items.map(::videoOf), page = pageRefs.page, hasMore = pageRefs.hasMore)
    }

    override suspend fun video(id: String): Video = withContext(Dispatchers.IO) {
        val slug = id.trim()
        if (slug.isEmpty()) throw ContentUnavailableException("Missing video id")

        cachedVideo(slug)?.let { return@withContext it }
        fetchVideo(slug, depth = 0)
    }

    override suspend fun categories(): List<Category> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val cached = synchronized(lock) {
            genresCache.takeIf { it.isNotEmpty() && now - genresFetchedAtMs < GENRES_TTL_MS }
        }
        val genres = cached ?: run {
            val html = getText(
                url = baseUrl.toHttpUrl().newBuilder().addPathSegment("search").build(),
                accept = "text/html,application/xhtml+xml",
                referer = "$baseUrl/search",
            )
            parseHStreamGenres(html)
                .filterNot { isBlockedContent(listOf(it.name)) }
                .also { parsed ->
                    if (parsed.isNotEmpty()) {
                        synchronized(lock) {
                            genresCache = parsed
                            genresFetchedAtMs = System.currentTimeMillis()
                        }
                    }
                }
        }

        genres
            .map { Category(id = it.slug, name = it.name) }
            .sortedBy { it.name.lowercase(Locale.ROOT) }
    }

    private fun catalogue(): Catalogue {
        synchronized(lock) {
            catalogueCache
                ?.takeIf { System.currentTimeMillis() - it.fetchedAtMs < CATALOGUE_TTL_MS }
                ?.let { return it.catalogue }
        }

        val payload = getText(
            url = baseUrl.toHttpUrl().newBuilder().addPathSegments("v1/hentai-list").build(),
            accept = "application/json, text/plain, */*",
            referer = "$baseUrl/",
        )
        val series = HStreamJson.decodeFromString<List<HStreamSeriesDto>>(payload)
        val episodes = series.flatMap { row ->
            row.episodes.mapNotNull { episode -> episodeRef(row, episode) }
        }
        val catalogue = Catalogue(series = series, episodes = episodes)
        synchronized(lock) {
            catalogueCache = CachedCatalogue(catalogue, System.currentTimeMillis())
        }
        return catalogue
    }

    private fun episodeRef(series: HStreamSeriesDto, episode: HStreamEpisodeDto): EpisodeRef? {
        val slug = episode.slug.trim()
        val seriesSlug = series.slug.trim()
        if (slug.isEmpty() || seriesSlug.isEmpty()) return null
        return EpisodeRef(
            slug = slug,
            seriesSlug = seriesSlug,
            seriesTitle = series.title.trim().ifBlank { slug },
            episode = episode.episode,
        )
    }

    private fun videoOf(ref: EpisodeRef): Video = Video(
        id = ref.slug,
        title = "${ref.seriesTitle} - ${ref.episode}",
        description = "",
        thumbnailUrl = coverUrl(ref.seriesSlug, ref.episode),
        streamingUrl = "",
        streamingType = StreamingType.PROGRESSIVE,
        durationMs = 0L,
        category = "Hentai",
        releaseDate = "",
        viewCount = 0L,
    )

    private fun videoFromSlug(slug: String): Video? {
        val ref = catalogue().episodesBySlug[slug]
        if (ref != null) return videoOf(ref)

        // Newer than the cached catalogue: derive the parts from the slug itself.
        val episode = slug.substringAfterLast('-').toIntOrNull() ?: return null
        val seriesSlug = slug.removeSuffix("-$episode").trim('-').ifBlank { return null }
        val title = seriesSlug.split('-', '_')
            .filter { it.isNotBlank() }
            .joinToString(" ") { word -> word.replaceFirstChar(Char::uppercaseChar) }
        return Video(
            id = slug,
            title = "$title - $episode",
            description = "",
            thumbnailUrl = coverUrl(seriesSlug, episode),
            streamingUrl = "",
            streamingType = StreamingType.PROGRESSIVE,
            durationMs = 0L,
            category = "Hentai",
            releaseDate = "",
            viewCount = 0L,
        )
    }

    private fun latestPage(page: Int, pageSize: Int): Page<Video> {
        val episodes = catalogue().episodes
        val start = ((page - 1) * pageSize).coerceIn(0, episodes.size)
        val end = (start + pageSize).coerceIn(start, episodes.size)
        return Page(
            items = episodes.subList(start, end).map(::videoOf),
            page = page,
            hasMore = end < episodes.size,
        )
    }

    private fun pagedFromSearch(
        order: String,
        tag: String?,
        page: Int,
        pageSize: Int,
    ): Page<Video> {
        val offset = (page - 1) * pageSize
        var sitePage = offset / SITE_PAGE_SIZE + 1
        val skip = offset % SITE_PAGE_SIZE
        val collected = LinkedHashSet<String>()
        var lastPageSize = 0

        while (collected.size < skip + pageSize) {
            val slugs = fetchSearchSlugs(order, tag, sitePage)
            lastPageSize = slugs.size
            if (slugs.isEmpty()) break
            collected += slugs
            if (slugs.size < SITE_PAGE_SIZE) break
            sitePage += 1
        }

        val available = collected.toList()
        val slice = available.drop(skip).take(pageSize)
        val videos = slice.mapNotNull(::videoFromSlug)
        return Page(
            items = videos,
            page = page,
            hasMore = lastPageSize >= SITE_PAGE_SIZE || available.size > skip + videos.size,
        )
    }

    private fun fetchSearchSlugs(order: String, tag: String?, sitePage: Int): List<String> {
        val key = "$order|${tag.orEmpty()}|$sitePage"
        val now = System.currentTimeMillis()
        synchronized(lock) {
            slugPageCache[key]
                ?.takeIf { now - it.fetchedAtMs < SLUG_PAGE_TTL_MS }
                ?.let { return it.slugs }
        }

        val url = baseUrl.toHttpUrl().newBuilder()
            .addPathSegment("search")
            .addQueryParameter("view", "poster")
            .addQueryParameter("order", order)
            .addQueryParameter("page", sitePage.toString())
            .apply { tag?.let { addQueryParameter("tags[0]", tagSlug(it)) } }
            .build()
        val slugs = parseHStreamEpisodeSlugs(
            getText(url = url, accept = "text/html,application/xhtml+xml", referer = "$baseUrl/search"),
        )

        synchronized(lock) {
            if (slugPageCache.size > SLUG_PAGE_CACHE_SIZE) slugPageCache.clear()
            slugPageCache[key] = CachedSlugs(slugs, System.currentTimeMillis())
        }
        return slugs
    }

    private fun fetchVideo(slug: String, depth: Int): Video {
        val html = getText(
            url = detailUrl(slug),
            accept = "text/html,application/xhtml+xml",
            referer = "$baseUrl/",
        )
        val detail = parseHStreamDetail(html)
            ?: throw ContentUnavailableException("This video is not available")

        val episodeId = detail.episodeId
        if (episodeId.isNullOrBlank()) {
            // A series URL: play its first episode.
            if (depth == 0) {
                val first = parseHStreamEpisodeSlugs(html).firstOrNull()
                if (first != null && first != slug) return fetchVideo(first, depth + 1)
            }
            throw ContentUnavailableException("This video is not available")
        }
        if (isBlockedContent(detail.genres)) {
            throw ContentUnavailableException("This video is not available")
        }

        var player = postPlayer(episodeId, detail.csrfToken)
        if (player == null) {
            val freshToken = runCatching {
                parseHStreamDetail(getText(detailUrl(slug), accept = "text/html", referer = "$baseUrl/"))
                    ?.csrfToken
            }.getOrNull()
            player = postPlayer(episodeId, freshToken)
        }
        if (player == null) throw IOException("The player API rejected the request")

        val target = streamTargetOf(player)
            ?: throw ContentUnavailableException("This video is not available")
        val variants = qualityVariants(target, player)
        val default = variants.first()
        val durationMs = fetchDurationMs(target.url("720/manifest.mpd"))

        val video = Video(
            id = slug,
            title = detail.title.ifBlank { player.title }.ifBlank { slug },
            description = detail.description,
            thumbnailUrl = detail.thumbnailUrl.ifBlank { absoluteUrl(player.poster) },
            streamingUrl = default.url,
            streamingType = default.streamingType,
            durationMs = durationMs,
            category = detail.genres.firstOrNull() ?: "Hentai",
            releaseDate = detail.uploadDate.take(10),
            viewCount = detail.viewCount,
            availableQualities = variants.map { it.label },
            variants = variants,
        )
        cacheVideo(video)
        return video
    }

    /** Returns null when the CSRF check fails, so the caller can refresh the token. */
    private fun postPlayer(episodeId: String, token: String?): HStreamPlayerDto? {
        val request = Request.Builder()
            .url(baseUrl.toHttpUrl().newBuilder().addPathSegment("player").addPathSegment("api").build())
            .header("Accept", "application/json")
            .header("Accept-Language", "en-US,en;q=0.9")
            .header("X-Requested-With", "XMLHttpRequest")
            .header("Referer", "$baseUrl/")
            .header("User-Agent", UserAgents.MOBILE)
            .apply { token?.takeIf { it.isNotBlank() }?.let { header("X-CSRF-TOKEN", it) } }
            .post(FormBody.Builder().add("episode_id", episodeId).build())
            .build()

        client.newCall(request).execute().use { response ->
            if (response.code == 419) return null
            if (!response.isSuccessful) throw IOException("HTTP ${response.code} for /player/api")
            val body = response.body.string()
            return runCatching { HStreamJson.decodeFromString<HStreamPlayerDto>(body) }.getOrNull()
                ?: throw IOException("Malformed player response")
        }
    }

    private data class StreamTarget(val server: String, val path: String) {
        fun url(relative: String): String = "$server/$path/$relative"
    }

    private fun streamTargetOf(player: HStreamPlayerDto): StreamTarget? {
        val path = player.streamUrl.trim().trim('/')
        if (path.isEmpty() || path.contains("dmca", ignoreCase = true)) return null
        val server = (player.streamDomains + player.asiaStreamDomains)
            .firstOrNull { it.startsWith("https://") }
            ?.trimEnd('/')
            ?: return null
        return StreamTarget(server = server, path = path)
    }

    /**
     * The site's 1080p/2160p renditions are separate AV1 DASH manifests. Only offer them
     * when the device actually has an AV1 decoder; the 720p rendition is always H.264 MP4.
     */
    private fun qualityVariants(target: StreamTarget, player: HStreamPlayerDto): List<VideoVariant> = buildList {
        if (av1Supported()) {
            if (player.interpolatedUhd == 1) {
                add(VideoVariant("2160p48", target.url("2160i/manifest.mpd"), StreamingType.DASH))
            }
            add(VideoVariant("2160p", target.url("2160/manifest.mpd"), StreamingType.DASH))
            if (player.interpolated == 1) {
                add(VideoVariant("1080p48", target.url("1080i/manifest.mpd"), StreamingType.DASH))
            }
            add(VideoVariant("1080p", target.url("1080/manifest.mpd"), StreamingType.DASH))
        }
        add(VideoVariant("720p", target.url("x264.720p.mp4"), StreamingType.PROGRESSIVE))
    }

    /** DASH manifest is a couple of KB and the only place the API exposes the runtime. */
    private fun fetchDurationMs(manifestUrl: String): Long = runCatching {
        val xml = getText(
            url = manifestUrl.toHttpUrl(),
            accept = "application/dash+xml, application/xml, */*",
            referer = "$baseUrl/",
        )
        mediaPresentationRegex.find(xml)?.groupValues?.get(1)?.let(::parseIsoDuration) ?: 0L
    }.getOrDefault(0L)

    private fun feedOrder(feed: Feed): String = when (feed) {
        Feed.LATEST -> "recently-uploaded"
        Feed.POPULAR -> "view-count"
        // The API has no trending window; the site's newest releases are the closest feed.
        Feed.TRENDING -> "recently-released"
    }

    private fun coverUrl(seriesSlug: String, episode: Int): String =
        "$baseUrl/images/hentai/$seriesSlug/cover-ep-$episode.webp"

    /**
     * The Home genre tab carries the display label; the search filter expects the slug the
     * site derives from it (`Big Boobs` -> `big-boobs`).
     */
    private fun tagSlug(label: String): String = label
        .trim()
        .lowercase(Locale.ROOT)
        .replace(Regex("[^a-z0-9]+"), "-")
        .trim('-')
        .ifEmpty { label.trim() }

    private fun detailUrl(slug: String): HttpUrl = baseUrl.toHttpUrl().newBuilder()
        .addPathSegment("hentai")
        .addPathSegment(slug)
        .build()

    private fun absoluteUrl(path: String?): String {
        val value = path?.trim().orEmpty()
        return when {
            value.startsWith("https://") -> value
            value.startsWith("//") -> "https:$value"
            value.startsWith("/") -> baseUrl + value
            else -> value
        }
    }

    private fun getText(url: HttpUrl, accept: String, referer: String): String {
        val request = Request.Builder()
            .url(url)
            .header("Accept", accept)
            .header("Accept-Language", "en-US,en;q=0.9")
            .header("Referer", referer)
            .header("User-Agent", UserAgents.MOBILE)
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

    private fun cachedVideo(id: String): Video? = synchronized(videoCache) { videoCache[id] }

    private fun cacheVideo(video: Video) = synchronized(videoCache) {
        videoCache[video.id] = video
        if (videoCache.size > VIDEO_CACHE_SIZE) {
            videoCache.keys.firstOrNull()?.let(videoCache::remove)
        }
    }

    private fun <T> List<T>.slicePage(page: Int, pageSize: Int): Page<T> {
        val start = ((page - 1) * pageSize).coerceIn(0, size)
        val end = (start + pageSize).coerceIn(start, size)
        return Page(items = subList(start, end), page = page, hasMore = end < size)
    }

    private data class EpisodeRef(
        val slug: String,
        val seriesSlug: String,
        val seriesTitle: String,
        val episode: Int,
    )

    private class Catalogue(val series: List<HStreamSeriesDto>, val episodes: List<EpisodeRef>) {
        val episodesBySlug: Map<String, EpisodeRef> = episodes.associateBy { it.slug }
    }

    private data class CachedCatalogue(val catalogue: Catalogue, val fetchedAtMs: Long)

    private data class CachedSlugs(val slugs: List<String>, val fetchedAtMs: Long)

    /** Keeps the Laravel session cookie that the CSRF token belongs to. */
    private class MemoryCookieJar : CookieJar {
        private val cookies = LinkedHashMap<String, Cookie>()

        override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
            synchronized(this) {
                for (cookie in cookies) {
                    this.cookies["${cookie.name}|${cookie.domain}|${cookie.path}"] = cookie
                }
            }
        }

        override fun loadForRequest(url: HttpUrl): List<Cookie> {
            val now = System.currentTimeMillis()
            synchronized(this) {
                return cookies.values.filter { it.matches(url) && it.expiresAt > now }
            }
        }
    }

    private companion object {
        const val CATALOGUE_TTL_MS = 10 * 60 * 1000L
        const val GENRES_TTL_MS = 24 * 60 * 60 * 1000L
        const val SLUG_PAGE_TTL_MS = 5 * 60 * 1000L
        const val SLUG_PAGE_CACHE_SIZE = 64
        const val SITE_PAGE_SIZE = 25
        const val VIDEO_CACHE_SIZE = 256
    }
}

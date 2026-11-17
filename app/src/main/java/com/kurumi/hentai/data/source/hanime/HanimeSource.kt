package com.kurumi.hentai.data.source.hanime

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
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.Locale

/**
 * Catalogue backed by the public dump hanime.tv's own search runs on.
 *
 * That dump already holds every title with its tags, views, likes and dates, so feeds, search
 * and the genre chips are all served from one cached download. Playback stays with the site: its
 * stream endpoint needs a signed handshake, so the watch page is opened in the embed player.
 */
class HanimeSource(
    private val client: OkHttpClient,
    private val catalogueUrl: String = HANIME_CATALOGUE_URL,
) : VideoSource {

    private val lock = Any()
    private var catalogueCache: CachedCatalogue? = null

    override suspend fun feed(
        feed: Feed,
        category: String?,
        page: Int,
        pageSize: Int,
    ): Page<Video> = withContext(Dispatchers.IO) {
        val safePage = page.coerceAtLeast(1)
        val tag = category?.trim()?.takeIf { it.isNotEmpty() }
        val rows = catalogue().filter { tag == null || it.hasTag(tag) }

        val sorted = when (feed) {
            Feed.LATEST -> rows.sortedByDescending { it.sortCreatedAt() }
            Feed.POPULAR -> rows.sortedByDescending { it.views }
            Feed.TRENDING -> rows.sortedByDescending { it.likes }
        }
        // Convert only the requested slice: stripping the HTML descriptions of the whole
        // catalogue for a single page is the most expensive work this source can do.
        sorted.slicePage(safePage, pageSize).mapItems { it.toDomain() }
    }

    override suspend fun search(
        query: String,
        category: String?,
        page: Int,
        pageSize: Int,
    ): Page<Video> = withContext(Dispatchers.IO) {
        val clean = query.trim()
        val safePage = page.coerceAtLeast(1)
        if (clean.isEmpty()) return@withContext Page.empty(safePage)

        val needle = clean.lowercase(Locale.ROOT)
        val tag = category?.trim()?.takeIf { it.isNotEmpty() }
        val matches = catalogue()
            .filter { tag == null || it.hasTag(tag) }
            .filter { it.matches(needle) }
            .sortedWith(
                compareByDescending<HanimeVideoDto> { it.name.lowercase(Locale.ROOT).contains(needle) }
                    .thenByDescending { it.views },
            )

        matches.slicePage(safePage, pageSize).mapItems { it.toDomain() }
    }

    override suspend fun video(id: String): Video = withContext(Dispatchers.IO) {
        val slug = id.trim()
        if (slug.isEmpty()) throw ContentUnavailableException("Missing video id")

        catalogue()
            .firstOrNull { it.slug.equals(slug, ignoreCase = true) }
            ?.toDomain()
            ?.let { return@withContext it }

        throw ContentUnavailableException("This video is not available")
    }

    override suspend fun categories(): List<Category> = withContext(Dispatchers.IO) {
        val counts = HashMap<String, Int>()
        for (row in catalogue()) {
            for (tag in row.cleanTags().distinct()) {
                counts[tag] = (counts[tag] ?: 0) + 1
            }
        }

        counts.entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .take(CATEGORY_LIMIT)
            .map { Category(id = it.key, name = prettyTag(it.key), count = it.value) }
    }

    private fun catalogue(): List<HanimeVideoDto> {
        synchronized(lock) {
            catalogueCache
                ?.takeIf { System.currentTimeMillis() - it.fetchedAtMs < CATALOGUE_TTL_MS }
                ?.let { return it.rows }
        }

        val request = Request.Builder()
            .url(catalogueUrl)
            .header("Accept", "application/json, text/plain, */*")
            .header("Accept-Language", "en-US,en;q=0.9")
            .header("Referer", "$HANIME_BASE_URL/")
            .header("User-Agent", UserAgents.DESKTOP)
            .build()

        val rows = client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code} for the catalogue")
            val body = response.body.string().ifBlank { throw IOException("Empty catalogue response") }
            val decoded = HanimeJson.decodeFromString<HanimeCatalogueDto>(body).data
            val visible = decoded.filter { it.isVisible() }
            // Cache the filtered list as long as the response itself had rows, so repeated
            // pages never re-normalise tags for rows that are already known to be hidden.
            if (decoded.isNotEmpty()) {
                synchronized(lock) {
                    catalogueCache = CachedCatalogue(visible, System.currentTimeMillis())
                }
            }
            visible
        }

        return rows
    }

    private fun HanimeVideoDto.isVisible(): Boolean =
        slug.isNotBlank() && name.isNotBlank() && !isBlockedContent(cleanTags())

    private fun HanimeVideoDto.matches(needle: String): Boolean =
        name.lowercase(Locale.ROOT).contains(needle) ||
            searchTitles.lowercase(Locale.ROOT).contains(needle)

    private fun <T> List<T>.slicePage(page: Int, pageSize: Int): Page<T> {
        val size = pageSize.coerceAtLeast(1)
        val start = ((page - 1) * size).coerceIn(0, this.size)
        val end = (start + size).coerceIn(start, this.size)
        return Page(items = subList(start, end), page = page, hasMore = end < this.size)
    }

    private fun Page<HanimeVideoDto>.mapItems(transform: (HanimeVideoDto) -> Video?): Page<Video> =
        Page(items = items.mapNotNull(transform), page = page, hasMore = hasMore)

    private data class CachedCatalogue(val rows: List<HanimeVideoDto>, val fetchedAtMs: Long)

    private companion object {
        const val CATALOGUE_TTL_MS = 10 * 60 * 1000L
        const val CATEGORY_LIMIT = 18
    }
}

package com.kurumi.hentai.data.source.hentaitv

import com.kurumi.hentai.core.util.parseClockDuration
import com.kurumi.hentai.core.util.parseIsoDuration
import com.kurumi.hentai.data.source.isBlockedContent
import com.kurumi.hentai.domain.model.StreamingType
import com.kurumi.hentai.domain.model.Video
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

internal const val HENTAI_TV_BASE_URL = "https://hentai.tv"

internal val HentaiTvJson: Json = Json {
    ignoreUnknownKeys = true
    isLenient = true
    coerceInputValues = true
}

internal fun absoluteHentaiTvUrl(path: String?): String? {
    val value = path?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    return when {
        value.startsWith("https://") -> value
        value.startsWith("http://") -> value.replaceFirst("http://", "https://")
        value.startsWith("//") -> "https:$value"
        value.startsWith("/") -> HENTAI_TV_BASE_URL + value
        else -> "$HENTAI_TV_BASE_URL/$value"
    }
}

/** Maps one catalogue row; returns null for blocked or unusable entries. */
internal fun HentaiTvVideoDto.toDomain(genreNames: Set<String> = emptySet()): Video? {
    val siteSlug = slug.ifBlank { id }.trim()
    if (siteSlug.isEmpty()) return null

    val embed = embedUrl?.trim()?.takeIf { it.startsWith("https://") } ?: return null

    val allTags = tags.map { it.trim() }.filter { it.isNotEmpty() }
    if (isBlockedContent(allTags)) return null

    val category = allTags.firstOrNull { it in genreNames } ?: allTags.firstOrNull() ?: "Hentai"
    val displayTitle = title.ifBlank { "Untitled" }.let { base ->
        // The site groups an episode under its series title but labels the card "Title · EP n".
        val number = ep?.takeIf { it > 0 }
        if (number == null || base.contains("Episode $number", ignoreCase = true)) {
            base
        } else {
            "$base · EP $number"
        }
    }

    return Video(
        id = siteSlug,
        title = displayTitle,
        description = description.orEmpty(),
        thumbnailUrl = absoluteHentaiTvUrl(cover ?: thumb ?: featureImage ?: backdrop).orEmpty(),
        streamingUrl = embed,
        streamingType = StreamingType.EMBED,
        durationMs = parseClockDuration(duration),
        category = category,
        releaseDate = releasedAt?.take(10).orEmpty(),
        viewCount = views.coerceAtLeast(0L),
        availableQualities = listOfNotNull(quality?.takeIf { it.isNotBlank() }),
    )
}

/** Extracts the SSR genre list from the browse flight payload. */
internal fun parseHentaiTvGenres(rscPayload: String): List<HentaiTvGenreDto> {
    // The payload also contains `initialFilters.genres: []`; try every occurrence until a
    // populated array parses successfully.
    var searchFrom = 0
    while (true) {
        val keyIndex = rscPayload.indexOf("\"genres\":", searchFrom)
        if (keyIndex < 0) return emptyList()
        searchFrom = keyIndex + 1

        val start = rscPayload.indexOf('[', keyIndex)
        if (start < 0) continue
        val end = endOfJsonContainer(rscPayload, start, '[', ']') ?: continue
        val parsed = runCatching {
            HentaiTvJson.decodeFromString<List<HentaiTvGenreDto>>(rscPayload.substring(start, end))
        }.getOrDefault(emptyList())
        if (parsed.isNotEmpty()) return parsed
    }
}

private val ldJsonRegex = Regex(
    "<script[^>]*type=\"application/ld\\+json\"[^>]*>(.*?)</script>",
    RegexOption.DOT_MATCHES_ALL,
)

/** Reads schema.org VideoObject data from a watch page. */
internal fun parseJsonLdVideo(
    html: String,
    slug: String,
    genreNames: Set<String> = emptySet(),
): Video? {
    for (match in ldJsonRegex.findAll(html)) {
        val element = runCatching { HentaiTvJson.parseToJsonElement(match.groupValues[1].trim()) }.getOrNull()
            ?: continue
        val obj = findVideoObject(element) ?: continue

        val embed = obj.string("embedUrl")?.takeIf { it.startsWith("https://") } ?: continue
        val genres = obj.stringList("genre")
        if (isBlockedContent(genres)) continue

        val title = obj.string("name")
            ?.substringBefore(" - Watch on")
            ?.trim()
            .orEmpty()
        val thumbnails = obj.stringList("thumbnailUrl")
        val views = obj["interactionStatistic"]
            ?.let { runCatching { it.jsonObject }.getOrNull() }
            ?.get("userInteractionCount")
            ?.let { runCatching { it.jsonPrimitive.longOrNull }.getOrNull() }
            ?: 0L

        val durationMs = parseIsoDuration(obj.string("duration"))

        return Video(
            id = slug,
            title = title.ifBlank { "Untitled" },
            description = obj.string("description").orEmpty(),
            thumbnailUrl = absoluteHentaiTvUrl(thumbnails.firstOrNull()).orEmpty(),
            streamingUrl = embed,
            streamingType = StreamingType.EMBED,
            durationMs = durationMs,
            category = genres.firstOrNull { it in genreNames } ?: genres.firstOrNull() ?: "Hentai",
            releaseDate = obj.string("uploadDate")?.take(10).orEmpty(),
            viewCount = views,
        )
    }
    return null
}

private fun findVideoObject(element: JsonElement): JsonObject? = when (element) {
    is JsonArray -> element.firstNotNullOfOrNull { findVideoObject(it) }
    is JsonObject -> when {
        element.string("@type") == "VideoObject" -> element
        else -> element.values.firstNotNullOfOrNull { findVideoObject(it) }
    }
    else -> null
}

private fun JsonObject.string(key: String): String? =
    (this[key] as? JsonPrimitive)?.contentOrNull

private fun JsonObject.stringList(key: String): List<String> = when (val value = this[key]) {
    is JsonArray -> value.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
    is JsonPrimitive -> listOfNotNull(value.contentOrNull)
    else -> emptyList()
}

/** String-aware bracket matcher used to cut JSON out of a flight payload. */
private fun endOfJsonContainer(text: String, start: Int, open: Char, close: Char): Int? {
    var depth = 0
    var inString = false
    var escaped = false
    for (index in start until text.length) {
        val ch = text[index]
        if (inString) {
            when {
                escaped -> escaped = false
                ch == '\\' -> escaped = true
                ch == '"' -> inString = false
            }
            continue
        }
        when (ch) {
            '"' -> inString = true
            open -> depth++
            close -> {
                depth--
                if (depth == 0) return index + 1
            }
        }
    }
    return null
}

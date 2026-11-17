package com.kurumi.hentai.data.source.hstream

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

private val ldJsonRegex = Regex(
    "<script[^>]*type=\"application/ld\\+json\"[^>]*>(.*?)</script>",
    RegexOption.DOT_MATCHES_ALL,
)
private val csrfTokenRegex = Regex("name=\"_token\"\\s+value=\"([^\"]+)\"")
private val episodeIdRegex = Regex("id=\"e_id\"[^>]*value=\"([^\"]+)\"")
private val detailHrefRegex = Regex("href=\"(?:https?://[^\"/]+)?/hentai/([^\"#?]+)\"")
private val genreInputRegex = Regex(
    "<input[^>]*wire:model=\"tags\"[^>]*value=\"([^\"]+)\"[^>]*>\\s*<label[^>]*>\\s*([^<]+?)\\s*</label>",
)
private val pageTitleRegex = Regex("<title>(.*?)</title>", RegexOption.DOT_MATCHES_ALL)

/** Episode slugs (only links ending in an episode number) from any listing page. */
internal fun parseHStreamEpisodeSlugs(html: String): List<String> =
    detailHrefRegex.findAll(html)
        .map { it.groupValues[1].trim().trim('/') }
        .filter { it.isNotEmpty() && it.substringAfterLast('-').toIntOrNull() != null }
        .distinct()
        .toList()

/** Genre chips from the search filter modal, in page order. */
internal fun parseHStreamGenres(html: String): List<HStreamGenre> =
    genreInputRegex.findAll(html)
        .mapNotNull { match ->
            val slug = match.groupValues[1].trim()
            val name = decodeHtml(match.groupValues[2]).trim()
            if (slug.isEmpty() || name.isEmpty()) null else HStreamGenre(slug, name)
        }
        .distinctBy { it.slug }
        .toList()

/** Reads schema.org metadata and the player form fields from an episode page. */
internal fun parseHStreamDetail(html: String): HStreamDetail? {
    val video = ldJsonRegex.findAll(html)
        .mapNotNull { match ->
            runCatching { HStreamJson.parseToJsonElement(match.groupValues[1].trim()) }.getOrNull()
        }
        .firstNotNullOfOrNull(::findVideoObject)

    val episodeId = episodeIdRegex.find(html)?.groupValues?.get(1)?.trim()
    if (video == null && episodeId.isNullOrEmpty()) return null

    val views = video?.get("interactionStatistic")
        ?.let { runCatching { it.jsonObject }.getOrNull() }
        ?.get("userInteractionCount")
        ?.let { runCatching { it.jsonPrimitive.longOrNull }.getOrNull() }
        ?: 0L

    return HStreamDetail(
        episodeId = episodeId?.takeIf { it.isNotEmpty() },
        csrfToken = csrfTokenRegex.find(html)?.groupValues?.get(1)?.trim(),
        title = decodeHtml(video?.string("name").orEmpty()).ifBlank { metaTitle(html) },
        description = decodeHtml(video?.string("description").orEmpty()),
        thumbnailUrl = video?.stringList("thumbnailUrl")?.firstOrNull().orEmpty(),
        genres = video?.stringList("genre").orEmpty().map(::decodeHtml).filter { it.isNotBlank() },
        uploadDate = video?.string("uploadDate").orEmpty(),
        viewCount = views.coerceAtLeast(0L),
    )
}

private fun findVideoObject(element: JsonElement): JsonObject? = when (element) {
    is JsonArray -> element.firstNotNullOfOrNull(::findVideoObject)
    is JsonObject -> when {
        element.string("@type") == "VideoObject" -> element
        else -> element.values.firstNotNullOfOrNull(::findVideoObject)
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

private fun metaTitle(html: String): String =
    decodeHtml(pageTitleRegex.find(html)?.groupValues?.get(1).orEmpty())
        .substringBefore(" - ")
        .substringBefore(" | ")
        .trim()

private fun decodeHtml(raw: String): String = raw
    .replace("&amp;", "&")
    .replace("&quot;", "\"")
    .replace("&#039;", "'")
    .replace("&#39;", "'")
    .replace("&lt;", "<")
    .replace("&gt;", ">")
    .replace("&nbsp;", " ")
    .trim()

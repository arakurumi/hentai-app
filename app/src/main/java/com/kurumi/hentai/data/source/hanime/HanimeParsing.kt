package com.kurumi.hentai.data.source.hanime

import com.kurumi.hentai.data.source.isBlockedContent
import com.kurumi.hentai.domain.model.StreamingType
import com.kurumi.hentai.domain.model.Video
import java.util.Locale

internal fun HanimeVideoDto.cleanTags(): List<String> =
    tags.map { it.trim().lowercase(Locale.ROOT) }.filter { it.isNotEmpty() }

internal fun HanimeVideoDto.hasTag(tag: String): Boolean =
    cleanTags().any { it.equals(tag.trim(), ignoreCase = true) }

internal fun HanimeVideoDto.sortCreatedAt(): Long = createdAtUnix.takeIf { it > 0L } ?: releasedAtUnix

internal fun HanimeVideoDto.toDomain(): Video? {
    val siteSlug = slug.trim()
    val title = name.trim()
    if (siteSlug.isEmpty() || title.isEmpty()) return null

    val rowTags = cleanTags()
    if (isBlockedContent(rowTags)) return null

    return Video(
        id = siteSlug,
        title = title,
        description = plainText(description),
        thumbnailUrl = coverUrl.trim().ifBlank { posterUrl.trim() },
        streamingUrl = "$HANIME_BASE_URL/$HANIME_WATCH_PATH/$siteSlug",
        streamingType = StreamingType.EMBED,
        durationMs = 0L,
        category = rowTags.firstOrNull()?.let(::prettyTag) ?: "Hentai",
        releaseDate = releasedAt.take(10),
        viewCount = views.coerceAtLeast(0L),
    )
}

internal fun prettyTag(tag: String): String = tag
    .split(' ', '-', '_')
    .filter { it.isNotBlank() }
    .joinToString(" ") { word -> word.replaceFirstChar(Char::uppercaseChar) }

internal fun plainText(html: String): String {
    if (html.isBlank()) return ""
    return decodeEntities(html.replace(htmlTagRegex, " "))
        .replace(whitespaceRegex, " ")
        .trim()
}

private val htmlTagRegex = Regex("<[^>]+>")
private val whitespaceRegex = Regex("\\s+")

private fun decodeEntities(raw: String): String = raw
    .replace("&nbsp;", " ")
    .replace("&amp;", "&")
    .replace("&quot;", "\"")
    .replace("&#0?39;", "'")
    .replace("&apos;", "'")
    .replace("&lt;", "<")
    .replace("&gt;", ">")

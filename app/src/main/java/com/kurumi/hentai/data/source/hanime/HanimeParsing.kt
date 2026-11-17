package com.kurumi.hentai.data.source.hanime

import com.kurumi.hentai.data.source.isBlockedContent
import com.kurumi.hentai.domain.model.StreamingType
import com.kurumi.hentai.domain.model.Video
import java.util.Locale

/** Normalised tags of one row, lower-cased because the dump stores them that way. */
internal fun HanimeVideoDto.cleanTags(): List<String> =
    tags.map { it.trim().lowercase(Locale.ROOT) }.filter { it.isNotEmpty() }

/** True when the row carries [tag], a category id from [HanimeSource.categories]. */
internal fun HanimeVideoDto.hasTag(tag: String): Boolean =
    cleanTags().any { it.equals(tag.trim(), ignoreCase = true) }

/** Row date used for Latest: upload time, falling back to the release date. */
internal fun HanimeVideoDto.sortCreatedAt(): Long = createdAtUnix.takeIf { it > 0L } ?: releasedAtUnix

/** Maps one row; returns null for unusable or blocked entries. */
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
        // The dump carries no runtime and the embed cannot report one.
        durationMs = 0L,
        category = rowTags.firstOrNull()?.let(::prettyTag) ?: "Hentai",
        releaseDate = releasedAt.take(10),
        viewCount = views.coerceAtLeast(0L),
    )
}

/** Tags ship lower-cased ("big boobs"); cards and genre chips show title case. */
internal fun prettyTag(tag: String): String = tag
    .split(' ', '-', '_')
    .filter { it.isNotBlank() }
    .joinToString(" ") { word -> word.replaceFirstChar(Char::uppercaseChar) }

/** Descriptions arrive as HTML; the detail screen shows plain text only. */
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

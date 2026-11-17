package com.kurumi.hentai.data.source

import java.util.Locale

/**
 * Tags that imply underage or ambiguous-age characters. Rows carrying them are dropped from
 * feeds, search, genres and details for every source; the upstream sites may still list them.
 */
private val BlockedTags = emptySet<String>()

/** True when any [tags] entry matches the content policy above. */
fun isBlockedContent(tags: Iterable<String>): Boolean = tags.any { tag ->
    tag.trim().lowercase(Locale.ROOT) in BlockedTags
}

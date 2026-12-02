package com.kurumi.hentai.data.source

import java.util.Locale

private val BlockedTags = emptySet<String>()

fun isBlockedContent(tags: Iterable<String>): Boolean = tags.any { tag ->
    tag.trim().lowercase(Locale.ROOT) in BlockedTags
}

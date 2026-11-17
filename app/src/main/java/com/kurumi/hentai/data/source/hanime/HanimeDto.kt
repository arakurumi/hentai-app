package com.kurumi.hentai.data.source.hanime

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

internal const val HANIME_BASE_URL = "https://hanime.tv"

/** Watch page of one title; the embed player loads it. */
internal const val HANIME_WATCH_PATH = "videos/hentai"

/**
 * The catalogue dump the site's own search runs on. It is the only video endpoint the guest
 * host serves without a signed request.
 */
internal const val HANIME_CATALOGUE_URL =
    "https://guest.freeanimehentai.net/api/v11/search_hvs"

internal val HanimeJson: Json = Json {
    ignoreUnknownKeys = true
    isLenient = true
    coerceInputValues = true
}

@Serializable
internal data class HanimeCatalogueDto(
    val data: List<HanimeVideoDto> = emptyList(),
)

/** One row of the catalogue dump. Numeric dates are the ones used for ordering. */
@Serializable
internal data class HanimeVideoDto(
    val id: Long = 0L,
    val slug: String = "",
    val name: String = "",
    @SerialName("search_titles") val searchTitles: String = "",
    val description: String = "",
    val views: Long = 0L,
    val likes: Long = 0L,
    @SerialName("cover_url") val coverUrl: String = "",
    @SerialName("poster_url") val posterUrl: String = "",
    val brand: String = "",
    val tags: List<String> = emptyList(),
    @SerialName("created_at_unix") val createdAtUnix: Long = 0L,
    @SerialName("released_at_unix") val releasedAtUnix: Long = 0L,
    @SerialName("released_at") val releasedAt: String = "",
)

package com.kurumi.hentai.data.source.hstream

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

internal const val HSTREAM_BASE_URL = "https://hstream.moe"

internal val HStreamJson: Json = Json {
    ignoreUnknownKeys = true
    isLenient = true
    coerceInputValues = true
}

/** One series in the `/v1/hentai-list` payload, with its episodes. */
@Serializable
internal data class HStreamSeriesDto(
    val title: String = "",
    @SerialName("title_jpn") val titleJpn: String? = null,
    val slug: String = "",
    val episodes: List<HStreamEpisodeDto> = emptyList(),
)

@Serializable
internal data class HStreamEpisodeDto(
    val episode: Int = 1,
    val slug: String = "",
)

/** Response of `POST /player/api`. */
@Serializable
internal data class HStreamPlayerDto(
    val title: String = "",
    val poster: String = "",
    val interpolated: Int = 0,
    @SerialName("interpolated_uhd") val interpolatedUhd: Int = 0,
    @SerialName("stream_url") val streamUrl: String = "",
    @SerialName("stream_domains") val streamDomains: List<String> = emptyList(),
    @SerialName("asia_stream_domains") val asiaStreamDomains: List<String> = emptyList(),
)

/** Metadata read from the episode page; the public API does not expose these fields. */
internal data class HStreamDetail(
    val episodeId: String?,
    val csrfToken: String?,
    val title: String,
    val description: String,
    val thumbnailUrl: String,
    val genres: List<String>,
    val uploadDate: String,
    val viewCount: Long,
)

internal data class HStreamGenre(val slug: String, val name: String)

package com.kurumi.hentai.data.source.hentaitv

import kotlinx.serialization.Serializable

/** Subset of the hentai.tv catalogue payload the app actually uses. */
@Serializable
data class HentaiTvVideoDto(
    val id: String = "",
    val slug: String = "",
    val title: String = "",
    val titleSlug: String? = null,
    val ep: Int? = null,
    val views: Long = 0L,
    val rating: Double? = null,
    val censored: Boolean = false,
    val brand: String? = null,
    val quality: String? = null,
    val year: Int? = null,
    val language: String? = null,
    val duration: String? = null,
    val tags: List<String> = emptyList(),
    val cover: String? = null,
    val thumb: String? = null,
    val backdrop: String? = null,
    val featureImage: String? = null,
    val embedUrl: String? = null,
    val description: String? = null,
    val releasedAt: String? = null,
)

@Serializable
data class HentaiTvBrowseResponse(
    val videos: List<HentaiTvVideoDto> = emptyList(),
    val total: Int = 0,
    val pages: Int = 1,
)

@Serializable
data class HentaiTvSearchResponse(
    val videos: List<HentaiTvVideoDto> = emptyList(),
)

@Serializable
data class HentaiTvGenreDto(
    val name: String = "",
    val count: Int = 0,
)

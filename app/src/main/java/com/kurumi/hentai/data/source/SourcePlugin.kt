package com.kurumi.hentai.data.source

object SourceIds {
    const val HENTAI_TV = "hentai.tv"
    const val HANIME = "hanime.tv"
    const val HSTREAM = "hstream.moe"
}

data class SourceOptions(val baseUrl: String = "")

interface SourcePlugin {

    val id: String

    val displayName: String

    val requiresBaseUrl: Boolean get() = false

    fun create(options: SourceOptions): VideoSource
}

data class SourceInfo(
    val id: String,
    val displayName: String,
    val requiresBaseUrl: Boolean,
)

fun SourcePlugin.toInfo(): SourceInfo = SourceInfo(
    id = id,
    displayName = displayName,
    requiresBaseUrl = requiresBaseUrl,
)

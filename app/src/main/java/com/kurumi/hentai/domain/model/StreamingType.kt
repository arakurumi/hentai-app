package com.kurumi.hentai.domain.model

enum class StreamingType {
    HLS,
    DASH,
    PROGRESSIVE,

    EMBED,
    ;

    companion object {
        fun from(raw: String?): StreamingType {
            val value = raw?.lowercase()?.trim().orEmpty()
            return when {
                value == "hls" || value == "m3u8" || value == "application/x-mpegurl" -> HLS
                value == "dash" || value == "mpd" || value == "application/dash+xml" -> DASH
                value.contains(".m3u8") -> HLS
                value.contains(".mpd") -> DASH
                else -> PROGRESSIVE
            }
        }
    }
}

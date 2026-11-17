package com.kurumi.hentai.domain.model

/** How a video is delivered over the network. */
enum class StreamingType {
    HLS,
    DASH,
    PROGRESSIVE,

    /** Third-party embed played in a WebView; no direct stream URL exists. */
    EMBED,
    ;

    companion object {
        /** Infers the type from an explicit label, a MIME type or the URL suffix. */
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

package com.kurumi.hentai.ui.player

/** Pure helpers for turning Media3 track formats into stable UI labels. */
data class TrackInfo(
    val label: String,
    val height: Int,
    val bitrate: Int,
)

fun qualityLabelFor(height: Int, bitrate: Int): String = when {
    height >= 2160 -> "2160p"
    height >= 1440 -> "1440p"
    height >= 1080 -> "1080p"
    height >= 720 -> "720p"
    height >= 480 -> "480p"
    height >= 360 -> "360p"
    height >= 240 -> "240p"
    height > 0 -> "${height}p"
    bitrate > 0 -> "${bitrate / 1000} kbps"
    else -> "Auto"
}

/**
 * Removes duplicate labels, keeping the highest bitrate rendition of each,
 * then orders from the best quality downwards.
 */
fun collapseTracks(tracks: List<TrackInfo>): List<TrackInfo> =
    tracks.groupBy { it.label }
        .map { (_, group) -> group.maxByOrNull { it.bitrate }!! }
        .sortedWith(compareByDescending<TrackInfo> { it.height }.thenByDescending { it.bitrate })

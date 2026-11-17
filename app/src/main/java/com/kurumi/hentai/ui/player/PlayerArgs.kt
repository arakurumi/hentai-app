package com.kurumi.hentai.ui.player

import android.content.Intent
import com.kurumi.hentai.domain.model.StreamingType
import com.kurumi.hentai.domain.model.Video
import com.kurumi.hentai.domain.model.VideoVariant

/** Everything the player needs, passed through the Intent (no re-fetch on open). */
data class PlayerArgs(
    val videoId: String,
    val title: String,
    val streamingUrl: String,
    val streamingType: StreamingType,
    val thumbnailUrl: String,
    val durationMs: Long,
    val category: String,
    val startPositionMs: Long = 0L,
    val variants: List<VideoVariant> = emptyList(),
) {
    fun toVideo(): Video = Video(
        id = videoId,
        title = title,
        description = "",
        thumbnailUrl = thumbnailUrl,
        streamingUrl = streamingUrl,
        streamingType = streamingType,
        durationMs = durationMs,
        category = category,
        releaseDate = "",
        viewCount = 0L,
        variants = variants,
    )

    companion object {
        private const val EXTRA_ID = "player.video_id"
        private const val EXTRA_TITLE = "player.title"
        private const val EXTRA_URL = "player.streaming_url"
        private const val EXTRA_TYPE = "player.streaming_type"
        private const val EXTRA_THUMB = "player.thumbnail"
        private const val EXTRA_DURATION = "player.duration"
        private const val EXTRA_CATEGORY = "player.category"
        private const val EXTRA_START = "player.start"
        private const val EXTRA_VARIANT_LABELS = "player.variant_labels"
        private const val EXTRA_VARIANT_URLS = "player.variant_urls"
        private const val EXTRA_VARIANT_TYPES = "player.variant_types"

        fun from(video: Video, startPositionMs: Long = 0L): PlayerArgs = PlayerArgs(
            videoId = video.id,
            title = video.title,
            streamingUrl = video.streamingUrl,
            streamingType = video.streamingType,
            thumbnailUrl = video.thumbnailUrl,
            durationMs = video.durationMs,
            category = video.category,
            startPositionMs = startPositionMs,
            variants = video.variants,
        )

        fun writeTo(intent: Intent, args: PlayerArgs): Intent = intent.apply {
            putExtra(EXTRA_ID, args.videoId)
            putExtra(EXTRA_TITLE, args.title)
            putExtra(EXTRA_URL, args.streamingUrl)
            putExtra(EXTRA_TYPE, args.streamingType.name)
            putExtra(EXTRA_THUMB, args.thumbnailUrl)
            putExtra(EXTRA_DURATION, args.durationMs)
            putExtra(EXTRA_CATEGORY, args.category)
            putExtra(EXTRA_START, args.startPositionMs)
            putStringArrayListExtra(EXTRA_VARIANT_LABELS, ArrayList(args.variants.map { it.label }))
            putStringArrayListExtra(EXTRA_VARIANT_URLS, ArrayList(args.variants.map { it.url }))
            putStringArrayListExtra(EXTRA_VARIANT_TYPES, ArrayList(args.variants.map { it.streamingType.name }))
        }

        fun readFrom(intent: Intent): PlayerArgs = PlayerArgs(
            videoId = intent.getStringExtra(EXTRA_ID).orEmpty(),
            title = intent.getStringExtra(EXTRA_TITLE).orEmpty(),
            streamingUrl = intent.getStringExtra(EXTRA_URL).orEmpty(),
            streamingType = runCatching {
                StreamingType.valueOf(intent.getStringExtra(EXTRA_TYPE).orEmpty())
            }.getOrDefault(StreamingType.PROGRESSIVE),
            thumbnailUrl = intent.getStringExtra(EXTRA_THUMB).orEmpty(),
            durationMs = intent.getLongExtra(EXTRA_DURATION, 0L),
            category = intent.getStringExtra(EXTRA_CATEGORY).orEmpty(),
            startPositionMs = intent.getLongExtra(EXTRA_START, 0L),
            variants = readVariants(intent),
        )

        private fun readVariants(intent: Intent): List<VideoVariant> {
            val labels = intent.getStringArrayListExtra(EXTRA_VARIANT_LABELS).orEmpty()
            val urls = intent.getStringArrayListExtra(EXTRA_VARIANT_URLS).orEmpty()
            val types = intent.getStringArrayListExtra(EXTRA_VARIANT_TYPES).orEmpty()
            return labels.indices.mapNotNull { index ->
                val url = urls.getOrNull(index)?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                VideoVariant(
                    label = labels[index],
                    url = url,
                    streamingType = runCatching {
                        StreamingType.valueOf(types.getOrNull(index).orEmpty())
                    }.getOrDefault(StreamingType.PROGRESSIVE),
                )
            }
        }
    }
}

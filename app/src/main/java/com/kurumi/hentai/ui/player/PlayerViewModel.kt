package com.kurumi.hentai.ui.player

import android.app.Application
import androidx.annotation.OptIn
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackGroup
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.kurumi.hentai.core.di.ServiceLocator
import com.kurumi.hentai.domain.model.StreamingType
import com.kurumi.hentai.domain.model.VideoVariant
import com.kurumi.hentai.data.repository.HistoryRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale

/** One selectable video rendition exposed by the current stream. */
data class QualityOption(
    val label: String,
    val group: TrackGroup,
    val trackIndex: Int,
    val height: Int,
    val bitrate: Int,
)

data class SubtitleOption(
    val label: String,
    val group: TrackGroup,
    val trackIndex: Int,
)

data class PlayerUiState(
    val title: String = "",
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = true,
    val isPrepared: Boolean = false,
    val hasEnded: Boolean = false,
    val durationMs: Long = 0L,
    val speed: Float = 1f,
    val isAutoQuality: Boolean = true,
    val qualities: List<QualityOption> = emptyList(),
    val selectedQualityLabel: String? = null,
    /** Source-provided renditions, each with its own stream URL. */
    val streamQualityLabels: List<String> = emptyList(),
    val selectedStreamLabel: String? = null,
    val subtitles: List<SubtitleOption> = emptyList(),
    val selectedSubtitleLabel: String? = null,
    val error: String? = null,
)

/**
 * Owns the ExoPlayer instance for a single video.
 *
 * Kept in a ViewModel so a configuration change (which the player Activity
 * handles without recreation anyway) never tears down the decoder pipeline.
 * Everything is released in [onCleared].
 */
@OptIn(UnstableApi::class)
class PlayerViewModel(
    application: Application,
    private val args: PlayerArgs,
    private val historyRepository: HistoryRepository,
    private val writeScope: CoroutineScope,
) : AndroidViewModel(application) {

    private val _state = MutableStateFlow(
        PlayerUiState(
            title = args.title,
            durationMs = args.durationMs,
            streamQualityLabels = args.variants.map { it.label },
        ),
    )
    val state: StateFlow<PlayerUiState> = _state.asStateFlow()

    private val _positionMs = MutableStateFlow(0L)
    val positionMs: StateFlow<Long> = _positionMs.asStateFlow()

    private val _bufferedMs = MutableStateFlow(0L)
    val bufferedMs: StateFlow<Long> = _bufferedMs.asStateFlow()

    private val player: ExoPlayer = ExoPlayer.Builder(application)
        .setMediaSourceFactory(
            DefaultMediaSourceFactory(OkHttpDataSource.Factory(ServiceLocator.okHttpClient)),
        )
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                .build(),
            /* handleAudioFocus = */ true,
        )
        .setHandleAudioBecomingNoisy(true)
        .setSeekBackIncrementMs(SEEK_INCREMENT_MS)
        .setSeekForwardIncrementMs(SEEK_INCREMENT_MS)
        .build()

    val exoPlayer: ExoPlayer get() = player

    private var retryAttempt = 0
    private var lastSavedPosition = -1L
    private var tickerJob: Job? = null

    private val listener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            _state.update {
                it.copy(
                    isBuffering = playbackState == Player.STATE_BUFFERING,
                    isPrepared = playbackState != Player.STATE_IDLE,
                    hasEnded = playbackState == Player.STATE_ENDED,
                    durationMs = player.duration.takeIf { duration -> duration > 0L } ?: it.durationMs,
                )
            }
            when (playbackState) {
                Player.STATE_READY -> {
                    retryAttempt = 0
                    _state.update { it.copy(error = null) }
                    updateTracks()
                }

                Player.STATE_ENDED -> saveNow()
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _state.update { it.copy(isPlaying = isPlaying) }
            // Poll only while frames are actually moving; a paused player has nothing to track.
            if (isPlaying) startTicker() else stopTicker()
        }

        override fun onTracksChanged(tracks: Tracks) {
            updateTracks(tracks)
        }

        override fun onPlayerError(error: PlaybackException) {
            handlePlaybackError(error)
        }
    }

    init {
        player.addListener(listener)
        startPlayback()
    }

    private fun startPlayback() {
        viewModelScope.launch {
            if (args.streamingUrl.isBlank()) {
                _state.update {
                    it.copy(error = "This video has no playable source.", isBuffering = false)
                }
                return@launch
            }

            val saved = runCatching { historyRepository.positionFor(args.videoId) }.getOrNull()
            val startAt = ResumePolicy.startPosition(
                savedMs = saved ?: args.startPositionMs.takeIf { it > 0L },
                durationMs = args.durationMs,
            )

            player.setMediaItem(buildMediaItem(), startAt)
            // The detail screen's Play button opens this screen, so playback starts right away.
            player.playWhenReady = true
            player.prepare()
        }
    }

    private fun buildMediaItem(variant: VideoVariant? = null): MediaItem {
        val builder = MediaItem.Builder()
            .setUri(variant?.url ?: args.streamingUrl)
            .setMediaMetadata(
                androidx.media3.common.MediaMetadata.Builder()
                    .setTitle(args.title)
                    .build(),
            )
        when (variant?.streamingType ?: args.streamingType) {
            StreamingType.HLS -> builder.setMimeType(MimeTypes.APPLICATION_M3U8)
            StreamingType.DASH -> builder.setMimeType(MimeTypes.APPLICATION_MPD)
            StreamingType.PROGRESSIVE -> Unit
            // Embeds are rendered by EmbedPlayerController, never by ExoPlayer.
            StreamingType.EMBED -> Unit
        }
        return builder.build()
    }

    private fun startTicker() {
        if (tickerJob != null) return
        tickerJob = viewModelScope.launch {
            while (isActive) {
                val position = player.currentPosition
                _positionMs.value = position
                _bufferedMs.value = player.bufferedPosition
                if (position - lastSavedPosition >= SAVE_INTERVAL_MS) {
                    lastSavedPosition = position
                    persist(position, currentDuration())
                }
                delay(TICK_MS)
            }
        }
    }

    private fun stopTicker() {
        tickerJob?.cancel()
        tickerJob = null
    }

    fun togglePlayPause() {
        when {
            player.isPlaying -> player.pause()
            player.playbackState == Player.STATE_ENDED -> {
                player.seekTo(0L)
                _positionMs.value = 0L
                player.play()
            }

            else -> player.play()
        }
    }

    fun seekTo(positionMs: Long) {
        val duration = currentDuration()
        val target = if (duration > 0L) positionMs.coerceIn(0L, duration) else positionMs.coerceAtLeast(0L)
        player.seekTo(target)
        _positionMs.value = target
        _bufferedMs.value = player.bufferedPosition
    }

    fun seekBy(deltaMs: Long) = seekTo(player.currentPosition + deltaMs)

    fun setSpeed(speed: Float) {
        val safe = speed.coerceIn(0.25f, 2f)
        player.setPlaybackSpeed(safe)
        _state.update { it.copy(speed = safe) }
    }

    /** Switches between source-provided stream URLs, keeping the playback position. */
    fun selectStream(label: String?) {
        if (label == _state.value.selectedStreamLabel) return
        val variant = if (label == null) {
            args.variants.firstOrNull { it.url == args.streamingUrl } ?: args.variants.firstOrNull()
        } else {
            args.variants.firstOrNull { it.label == label }
        } ?: return

        val position = player.currentPosition
        val wasPlaying = player.playWhenReady
        player.setMediaItem(buildMediaItem(variant), position)
        player.playWhenReady = wasPlaying
        player.prepare()
        _state.update {
            it.copy(
                selectedStreamLabel = label,
                isBuffering = true,
                error = null,
            )
        }
    }

    /** `null` restores adaptive bitrate selection. */
    fun selectQuality(option: QualityOption?) {
        val builder = player.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, false)
            .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
        player.trackSelectionParameters = if (option == null) {
            builder.build()
        } else {
            builder.addOverride(TrackSelectionOverride(option.group, option.trackIndex)).build()
        }
        _state.update { it.copy(isAutoQuality = option == null, selectedQualityLabel = option?.label) }
    }

    /** `null` turns subtitles off. */
    fun selectSubtitle(option: SubtitleOption?) {
        val builder = player.trackSelectionParameters.buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_TEXT)
        player.trackSelectionParameters = if (option == null) {
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true).build()
        } else {
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                .addOverride(TrackSelectionOverride(option.group, option.trackIndex))
                .build()
        }
        _state.update { it.copy(selectedSubtitleLabel = option?.label) }
    }

    fun retry() {
        if (args.streamingUrl.isBlank()) return
        retryAttempt = 0
        _state.update { it.copy(error = null, isBuffering = true) }
        player.prepare()
    }

    /** Called when the host Activity stops: pause and flush progress. */
    fun onHostStop() {
        player.pause()
        saveNow()
    }

    fun saveNow() {
        persist(player.currentPosition, currentDuration())
    }

    override fun onCleared() {
        saveNow()
        tickerJob?.cancel()
        player.removeListener(listener)
        player.release()
        super.onCleared()
    }

    private fun currentDuration(): Long =
        player.duration.takeIf { it > 0L } ?: args.durationMs

    private fun persist(positionMs: Long, durationMs: Long) {
        if (positionMs <= 0L) return
        writeScope.launch {
            runCatching { historyRepository.record(args.toVideo(), positionMs, durationMs) }
        }
    }

    private fun updateTracks(tracks: Tracks = player.currentTracks) {
        val qualities = mutableListOf<QualityOption>()
        val subtitles = mutableListOf<SubtitleOption>()

        for (group in tracks.groups) {
            for (index in 0 until group.length) {
                if (!group.isTrackSupported(index)) continue
                val format = group.getTrackFormat(index)
                when (group.type) {
                    C.TRACK_TYPE_VIDEO -> qualities += QualityOption(
                        label = qualityLabelFor(format.height, format.bitrate),
                        group = group.mediaTrackGroup,
                        trackIndex = index,
                        height = format.height,
                        bitrate = format.bitrate,
                    )

                    C.TRACK_TYPE_TEXT -> subtitles += SubtitleOption(
                        label = subtitleLabel(format.label, format.language, subtitles.size),
                        group = group.mediaTrackGroup,
                        trackIndex = index,
                    )
                }
            }
        }

        val collapsedQualities = qualities
            .groupBy { it.label }
            .map { (_, options) -> options.maxByOrNull { it.bitrate }!! }
            .sortedWith(compareByDescending<QualityOption> { it.height }.thenByDescending { it.bitrate })

        val uniqueSubtitles = subtitles.distinctBy { it.label }

        _state.update { it.copy(qualities = collapsedQualities, subtitles = uniqueSubtitles) }
    }

    private fun subtitleLabel(label: String?, language: String?, index: Int): String =
        label?.takeIf { it.isNotBlank() }
            ?: language?.uppercase(Locale.ROOT)?.takeIf { it.isNotBlank() }
            ?: "Track ${index + 1}"

    private fun handlePlaybackError(error: PlaybackException) {
        val attempt = retryAttempt
        if (RetryPolicy.shouldRetry(attempt)) {
            retryAttempt = attempt + 1
            _state.update { it.copy(isBuffering = true, error = null) }
            viewModelScope.launch {
                delay(RetryPolicy.delayMillis(attempt))
                player.prepare()
            }
        } else {
            _state.update { it.copy(isBuffering = false, error = error.toPlayerMessage()) }
        }
    }

    private fun PlaybackException.toPlayerMessage(): String = when (errorCode) {
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
        PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
        -> "Network unavailable. Check your connection and try again."

        PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS -> "This stream could not be reached."
        PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND -> "The video source was not found."
        PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
        PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED,
        -> "This stream format is not supported."

        PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
        PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
        -> "This video format is not supported on this device."

        else -> "Playback failed. Please try again."
    }

    companion object {
        private const val SEEK_INCREMENT_MS = 10_000L
        private const val SAVE_INTERVAL_MS = 5_000L
        private const val TICK_MS = 250L

        fun factory(args: PlayerArgs): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val application = checkNotNull(
                    this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY],
                )
                PlayerViewModel(
                    application = application,
                    args = args,
                    historyRepository = ServiceLocator.historyRepository,
                    writeScope = ServiceLocator.appScope,
                )
            }
        }
    }
}

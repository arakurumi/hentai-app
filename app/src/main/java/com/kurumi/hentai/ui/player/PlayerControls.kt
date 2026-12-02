package com.kurumi.hentai.ui.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kurumi.hentai.R
import com.kurumi.hentai.core.util.formatDuration
import com.kurumi.hentai.ui.icons.HentaiIcons

@Composable
internal fun PlayerTopBar(
    title: String,
    onBack: () -> Unit,
    onLock: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 6.dp, vertical = 2.dp)
            .pointerInput(Unit) { detectTapGestures { } },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CompactIconButton(
            icon = HentaiIcons.Back,
            contentDescription = stringResource(R.string.action_back),
            onClick = onBack,
            containerSize = 34.dp,
            iconSize = 21.dp,
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 4.dp),
        )
        CompactIconButton(
            icon = HentaiIcons.Lock,
            contentDescription = stringResource(R.string.player_lock_screen),
            onClick = onLock,
            containerSize = 34.dp,
            iconSize = 20.dp,
        )
    }
}

@Composable
internal fun CenterControls(
    isPlaying: Boolean,
    hasEnded: Boolean,
    onPlayPause: () -> Unit,
    onRewind: () -> Unit,
    onForward: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(34.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SeekStepButton(
            icon = HentaiIcons.Rewind,
            contentDescription = stringResource(R.string.player_rewind_10),
            onClick = onRewind,
        )
        PlayPauseButton(
            isPlaying = isPlaying,
            hasEnded = hasEnded,
            onClick = onPlayPause,
        )
        SeekStepButton(
            icon = HentaiIcons.Forward,
            contentDescription = stringResource(R.string.player_forward_10),
            onClick = onForward,
        )
    }
}

/** Circular-arrow seek control with the step size printed in its centre. */
@Composable
private fun SeekStepButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(46.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier.size(44.dp),
        )
        Text(
            text = "10",
            color = Color.White,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            lineHeight = 10.sp,
        )
    }
}

/** Borderless play/pause: a heavy white glyph directly on the video. */
@Composable
private fun PlayPauseButton(
    isPlaying: Boolean,
    hasEnded: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(56.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = when {
                hasEnded -> HentaiIcons.Retry
                isPlaying -> HentaiIcons.PauseBold
                else -> HentaiIcons.PlayBold
            },
            contentDescription = stringResource(
                when {
                    hasEnded -> R.string.player_replay
                    isPlaying -> R.string.player_pause
                    else -> R.string.action_play
                },
            ),
            tint = Color.White,
            modifier = Modifier.size(40.dp),
        )
    }
}

/** Fading size hint shown on the side a double-tap seek moved towards. */
@Composable
internal fun SeekHintOverlay(
    side: Int,
    visible: Boolean,
    label: String,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(90)),
        exit = fadeOut(tween(240)),
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 32.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                if (side < 0) SeekHintPill(icon = HentaiIcons.Rewind, label = label)
            }
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                if (side > 0) SeekHintPill(icon = HentaiIcons.Forward, label = label)
            }
        }
    }
}

@Composable
private fun SeekHintPill(icon: ImageVector, label: String) {
    Surface(
        shape = RoundedCornerShape(percent = 50),
        color = Color.Black.copy(alpha = 0.62f),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = Color.White,
            )
        }
    }
}

@Composable
internal fun PlayerBottomControls(
    state: PlayerUiState,
    positionMs: Long,
    bufferedMs: Long,
    isLandscape: Boolean,
    onSeek: (Long) -> Unit,
    onToggleOrientation: () -> Unit,
    onQuality: (QualityOption?) -> Unit,
    onStream: (String?) -> Unit,
    onSubtitle: (SubtitleOption?) -> Unit,
    onSpeed: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    var scrubbingFraction by remember { mutableStateOf<Float?>(null) }
    val duration = state.durationMs
    val displayPosition = scrubbingFraction?.let { (it * duration).toLong().coerceAtLeast(0L) } ?: positionMs

    Column(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(vertical = 6.dp)
            .pointerInput(Unit) { detectTapGestures { } },
    ) {
        SeekBar(
            positionMs = positionMs,
            bufferedMs = bufferedMs,
            durationMs = duration,
            scrubFraction = scrubbingFraction,
            onScrub = { scrubbingFraction = it },
            onSeek = {
                scrubbingFraction = null
                onSeek(it)
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(
                    R.string.player_time_progress,
                    formatDuration(displayPosition),
                    formatDuration(duration),
                ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(Modifier.weight(1f))
            CompactIconButton(
                icon = if (isLandscape) HentaiIcons.FullscreenExit else HentaiIcons.Fullscreen,
                contentDescription = stringResource(R.string.player_toggle_fullscreen),
                onClick = onToggleOrientation,
                containerSize = 32.dp,
                iconSize = 18.dp,
            )
            SettingsMenu(
                state = state,
                onQuality = onQuality,
                onStream = onStream,
                onSubtitle = onSubtitle,
                onSpeed = onSpeed,
            )
        }
    }
}

@Composable
internal fun CompactIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    containerSize: Dp,
    iconSize: Dp,
    tint: Color = MaterialTheme.colorScheme.onBackground,
) {
    Box(
        modifier = Modifier
            .size(containerSize)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(iconSize),
        )
    }
}

@Composable
private fun SeekBar(
    positionMs: Long,
    bufferedMs: Long,
    durationMs: Long,
    scrubFraction: Float?,
    onScrub: (Float?) -> Unit,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val playedFraction = if (durationMs > 0L) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
    val bufferedFraction = if (durationMs > 0L) (bufferedMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
    val displayFraction = scrubFraction ?: playedFraction
    val accent = MaterialTheme.colorScheme.primary

    Box(
        modifier = modifier
            .height(28.dp)
            .pointerInput(durationMs) {
                detectTapGestures { offset ->
                    if (durationMs > 0L && size.width > 0) {
                        val fraction = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                        onSeek((fraction * durationMs).toLong())
                    }
                }
            }
            .pointerInput(durationMs) {
                var lastFraction = 0f
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        if (size.width > 0) {
                            lastFraction = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                            onScrub(lastFraction)
                        }
                    },
                    onHorizontalDrag = { change, _ ->
                        if (size.width > 0) {
                            lastFraction = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                            onScrub(lastFraction)
                            change.consume()
                        }
                    },
                    onDragEnd = {
                        if (durationMs > 0L) onSeek((lastFraction * durationMs).toLong())
                        onScrub(null)
                    },
                    onDragCancel = { onScrub(null) },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxWidth().height(28.dp)) {
            val centerY = size.height / 2f
            val trackHeight = 3.dp.toPx()
            val radius = CornerRadius(trackHeight / 2f, trackHeight / 2f)

            drawRoundRect(
                color = Color.White.copy(alpha = 0.20f),
                topLeft = Offset(0f, centerY - trackHeight / 2f),
                size = Size(size.width, trackHeight),
                cornerRadius = radius,
            )
            drawRoundRect(
                color = Color.White.copy(alpha = 0.34f),
                topLeft = Offset(0f, centerY - trackHeight / 2f),
                size = Size(size.width * bufferedFraction, trackHeight),
                cornerRadius = radius,
            )
            drawRoundRect(
                color = accent,
                topLeft = Offset(0f, centerY - trackHeight / 2f),
                size = Size(size.width * displayFraction, trackHeight),
                cornerRadius = radius,
            )
            drawCircle(
                color = accent,
                radius = 4.dp.toPx(),
                center = Offset(size.width * displayFraction, centerY),
            )
        }
    }
}

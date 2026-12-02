package com.kurumi.hentai.ui.player

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.kurumi.hentai.R
import com.kurumi.hentai.ui.icons.HentaiIcons
import kotlinx.coroutines.delay

@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(viewModel: PlayerViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    val view = LocalView.current
    val context = LocalContext.current
    val activity = context.findActivity()
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    var controlsVisible by remember { mutableStateOf(true) }
    var interactionTick by remember { mutableIntStateOf(0) }
    var controlsLocked by remember { mutableStateOf(false) }
    var lockHintVisible by remember { mutableStateOf(false) }
    var seekHintSide by remember { mutableIntStateOf(0) }
    var seekHintVisible by remember { mutableStateOf(false) }
    var seekHintTick by remember { mutableIntStateOf(0) }

    BackHandler(onBack = onBack)

    DisposableEffect(Unit) {
        val controller = activity?.window?.let { WindowCompat.getInsetsController(it, view) }
        controller?.apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose { controller?.show(WindowInsetsCompat.Type.systemBars()) }
    }

    // Screen stays awake only while actually playing.
    DisposableEffect(state.isPlaying) {
        view.keepScreenOn = state.isPlaying
        onDispose { view.keepScreenOn = false }
    }

    LaunchedEffect(controlsVisible, state.isPlaying, interactionTick) {
        if (controlsVisible && state.isPlaying) {
            delay(3200)
            controlsVisible = false
        }
    }
    LaunchedEffect(state.error) {
        if (state.error != null) controlsVisible = true
    }
    LaunchedEffect(state.hasEnded) {
        if (state.hasEnded) controlsVisible = true
    }
    LaunchedEffect(controlsLocked, lockHintVisible) {
        if (controlsLocked && lockHintVisible) {
            delay(3000)
            lockHintVisible = false
        }
    }
    LaunchedEffect(seekHintTick) {
        if (seekHintTick > 0) {
            delay(SEEK_HINT_MS)
            seekHintVisible = false
        }
    }

    // Keep this Box transparent: an opaque Compose layer over PlayerView's SurfaceView can
    // turn video black on some devices. The window theme supplies the black backdrop.
    Box(Modifier.fillMaxSize()) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = viewModel.exoPlayer
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    setShutterBackgroundColor(android.graphics.Color.BLACK)
                    setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                }
            },
            update = { it.player = viewModel.exoPlayer },
            modifier = Modifier.fillMaxSize(),
        )

        // Tap toggles the controls; a double tap on either side seeks, like a video player.
        Box(
            Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = {
                            if (controlsLocked) {
                                lockHintVisible = !lockHintVisible
                            } else {
                                controlsVisible = !controlsVisible
                                interactionTick++
                            }
                        },
                        onDoubleTap = { offset ->
                            if (!controlsLocked) {
                                val side = when {
                                    offset.x < size.width * SEEK_SIDE_FRACTION -> -1
                                    offset.x > size.width * (1f - SEEK_SIDE_FRACTION) -> 1
                                    else -> 0
                                }
                                if (side != 0) {
                                    viewModel.seekBy(side * SEEK_STEP_MS)
                                    seekHintSide = side
                                    seekHintVisible = true
                                    seekHintTick++
                                    interactionTick++
                                }
                            }
                        },
                    )
                },
        )

        SeekHintOverlay(
            side = seekHintSide,
            visible = seekHintVisible,
            label = stringResource(R.string.player_seek_hint, SEEK_STEP_MS / 1000),
            modifier = Modifier.fillMaxSize(),
        )

        if (state.isBuffering && state.error == null) {
            CircularProgressIndicator(
                modifier = Modifier.align(Alignment.Center).size(26.dp),
                strokeWidth = 2.dp,
                color = Color.White.copy(alpha = 0.85f),
            )
        }

        state.error?.let { message ->
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.74f))) {
                Column(
                    modifier = Modifier.align(Alignment.Center).padding(horizontal = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = viewModel::retry,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = Color.White,
                            ),
                        ) { Text(stringResource(R.string.action_retry)) }
                        TextButton(onClick = onBack) {
                            Text(stringResource(R.string.action_back), color = MaterialTheme.colorScheme.onBackground)
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = controlsVisible && state.error == null && !controlsLocked,
            enter = fadeIn(tween(120)),
            exit = fadeOut(tween(220)),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.65f),
                            0.28f to Color.Transparent,
                            0.62f to Color.Transparent,
                            1f to Color.Black.copy(alpha = 0.85f),
                        ),
                    ),
            ) {
                PlayerTopBar(
                    title = state.title,
                    onBack = onBack,
                    onLock = {
                        controlsLocked = true
                        lockHintVisible = true
                        controlsVisible = false
                    },
                    modifier = Modifier.align(Alignment.TopCenter),
                )

                CenterControls(
                    isPlaying = state.isPlaying,
                    hasEnded = state.hasEnded,
                    onPlayPause = {
                        viewModel.togglePlayPause()
                        interactionTick++
                    },
                    onRewind = {
                        viewModel.seekBy(-10_000L)
                        interactionTick++
                    },
                    onForward = {
                        viewModel.seekBy(10_000L)
                        interactionTick++
                    },
                    modifier = Modifier.align(Alignment.Center),
                )

                PlayerTimeline(
                    viewModel = viewModel,
                    state = state,
                    isLandscape = isLandscape,
                    onSeek = {
                        viewModel.seekTo(it)
                        interactionTick++
                    },
                    onToggleOrientation = {
                        activity?.requestedOrientation = if (isLandscape) {
                            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                        } else {
                            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                        }
                    },
                    onQuality = viewModel::selectQuality,
                    onStream = viewModel::selectStream,
                    onSubtitle = viewModel::selectSubtitle,
                    onSpeed = viewModel::setSpeed,
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
        }

        AnimatedVisibility(
            visible = controlsLocked && lockHintVisible,
            enter = fadeIn(tween(120)),
            exit = fadeOut(tween(200)),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding()
                    .padding(16.dp),
                contentAlignment = Alignment.BottomStart,
            ) {
                Surface(
                    onClick = {
                        controlsLocked = false
                        lockHintVisible = false
                        controlsVisible = true
                        interactionTick++
                    },
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.6f),
                    modifier = Modifier.size(48.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = HentaiIcons.Lock,
                            contentDescription = stringResource(R.string.player_unlock),
                            tint = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Wraps the bottom controls so the 4 Hz position flows are read here, not at the screen
 * root: playback progress then recomposes only the timeline, never the full-screen overlay.
 */
@Composable
private fun PlayerTimeline(
    viewModel: PlayerViewModel,
    state: PlayerUiState,
    isLandscape: Boolean,
    onSeek: (Long) -> Unit,
    onToggleOrientation: () -> Unit,
    onQuality: (QualityOption?) -> Unit,
    onStream: (String?) -> Unit,
    onSubtitle: (SubtitleOption?) -> Unit,
    onSpeed: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val position by viewModel.positionMs.collectAsStateWithLifecycle()
    val buffered by viewModel.bufferedMs.collectAsStateWithLifecycle()

    PlayerBottomControls(
        state = state,
        positionMs = position,
        bufferedMs = buffered,
        isLandscape = isLandscape,
        onSeek = onSeek,
        onToggleOrientation = onToggleOrientation,
        onQuality = onQuality,
        onStream = onStream,
        onSubtitle = onSubtitle,
        onSpeed = onSpeed,
        modifier = modifier,
    )
}

private const val SEEK_STEP_MS = 10_000L
private const val SEEK_HINT_MS = 650L

/** Fraction of the player width on each side that counts as a seek gesture. */
private const val SEEK_SIDE_FRACTION = 0.35f

private fun Context.findActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return current as? Activity
}

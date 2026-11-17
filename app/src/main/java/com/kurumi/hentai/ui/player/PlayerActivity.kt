package com.kurumi.hentai.ui.player

import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.kurumi.hentai.core.preferences.ThemeMode
import com.kurumi.hentai.core.di.ServiceLocator
import com.kurumi.hentai.domain.model.StreamingType
import com.kurumi.hentai.domain.model.Video
import com.kurumi.hentai.ui.lock.AppLockGuard
import com.kurumi.hentai.ui.theme.HentaiTheme
import kotlinx.coroutines.launch

/** Dedicated full-screen playback surface. */
class PlayerActivity : ComponentActivity() {

    private val args: PlayerArgs by lazy { PlayerArgs.readFrom(intent) }

    private val viewModel: PlayerViewModel by viewModels { PlayerViewModel.factory(args) }

    private var embedController: EmbedPlayerController? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)

        // Video opens straight into locked landscape; the in-player button can release it.
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE

        val isEmbed = args.streamingType == StreamingType.EMBED
        if (isEmbed) {
            // Embeds cannot report playback position; record the visit so it shows in history.
            ServiceLocator.appScope.launch {
                ServiceLocator.historyRepository.markWatched(args.toVideo())
            }
            showEmbedPlayer()
        } else {
            setContent {
                // Video is always shown on a dark canvas, whatever the app theme is.
                HentaiTheme(themeMode = ThemeMode.DARK) {
                    PlayerScreen(viewModel = viewModel, onBack = { finish() })
                }
            }
        }
    }

    /**
     * Embed playback deliberately bypasses Compose: the WebView is a direct child of the
     * Activity, which avoids SurfaceView compositing cases where audio plays but video is black.
     */
    private fun showEmbedPlayer() {
        val controller = EmbedPlayerController(this, args.streamingUrl) { finish() }
        embedController = controller
        setContentView(controller.root)

        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }

        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    if (embedController?.handleBack() == true) return
                    finish()
                }
            },
        )
    }

    override fun onResume() {
        super.onResume()
        embedController?.onResume()
    }

    override fun onPause() {
        embedController?.onPause()
        super.onPause()
    }

    override fun onStart() {
        super.onStart()
        AppLockGuard.activityStarted()
    }

    override fun onStop() {
        super.onStop()
        // Pause and flush progress for the native player; embeds keep their own state.
        if (args.streamingType != StreamingType.EMBED) viewModel.onHostStop()

        AppLockGuard.activityStopped()
        // The gate lives in MainActivity: close the player when the app was locked behind it.
        if (!isChangingConfigurations && AppLockGuard.locked.value) finish()
    }

    override fun onDestroy() {
        embedController?.destroy()
        embedController = null
        super.onDestroy()
    }

    companion object {
        fun intent(context: Context, video: Video, startPositionMs: Long = 0L): Intent =
            PlayerArgs.writeTo(
                Intent(context, PlayerActivity::class.java),
                PlayerArgs.from(video, startPositionMs),
            )
    }
}

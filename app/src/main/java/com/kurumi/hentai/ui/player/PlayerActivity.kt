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

class PlayerActivity : ComponentActivity() {

    private val args: PlayerArgs by lazy { PlayerArgs.readFrom(intent) }

    private val viewModel: PlayerViewModel by viewModels { PlayerViewModel.factory(args) }

    private var embedController: EmbedPlayerController? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)

        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE

        val isEmbed = args.streamingType == StreamingType.EMBED
        if (isEmbed) {
            ServiceLocator.appScope.launch {
                ServiceLocator.historyRepository.markWatched(args.toVideo())
            }
            showEmbedPlayer()
        } else {
            setContent {
                HentaiTheme(themeMode = ThemeMode.DARK) {
                    PlayerScreen(viewModel = viewModel, onBack = { finish() })
                }
            }
        }
    }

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
        if (args.streamingType != StreamingType.EMBED) viewModel.onHostStop()

        AppLockGuard.activityStopped()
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

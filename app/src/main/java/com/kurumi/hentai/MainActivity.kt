package com.kurumi.hentai

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kurumi.hentai.core.preferences.ThemeMode
import com.kurumi.hentai.core.di.ServiceLocator
import com.kurumi.hentai.ui.HentaiApp
import com.kurumi.hentai.ui.agegate.AgeGateScreen
import com.kurumi.hentai.ui.lock.AppLockGate
import com.kurumi.hentai.ui.lock.AppLockGuard
import com.kurumi.hentai.ui.theme.HentaiTheme
import com.kurumi.hentai.ui.theme.isDark
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )

        setContent {
            val preferences = ServiceLocator.preferences
            val settings by preferences.settings.collectAsStateWithLifecycle(initialValue = null)

            // Dark is the brand default while DataStore answers, so there is no light flash.
            val themeMode = settings?.themeMode ?: ThemeMode.DARK
            val darkTheme = themeMode.isDark()

            LaunchedEffect(settings?.appLock) {
                val credential = settings?.appLock ?: return@LaunchedEffect
                AppLockGuard.enabled = credential.isEnabled
                if (!credential.isEnabled) AppLockGuard.unlock()
            }

            LaunchedEffect(darkTheme) {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !darkTheme
                    isAppearanceLightNavigationBars = !darkTheme
                }
            }

            HentaiTheme(themeMode = themeMode) {
                val verified by preferences.ageVerified.collectAsStateWithLifecycle(initialValue = null)
                val scope = rememberCoroutineScope()

                when (verified) {
                    // Preferences have not answered yet: show the canvas, never content.
                    null -> Splash()

                    false -> AgeGateScreen(
                        onConfirm = { scope.launch { preferences.setAgeVerified() } },
                        onExit = { finish() },
                    )

                    true -> {
                        val locked by AppLockGuard.locked.collectAsStateWithLifecycle()
                        val appLock = settings?.appLock
                        when {
                            // Wait for the stored credential before deciding, so content
                            // never appears for a frame ahead of the gate.
                            appLock == null -> Splash()
                            appLock.isEnabled && locked -> AppLockGate(
                                credential = appLock,
                                onUnlocked = { AppLockGuard.unlock() },
                            )

                            else -> HentaiApp()
                        }
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        AppLockGuard.activityStarted()
    }

    override fun onStop() {
        super.onStop()
        AppLockGuard.activityStopped()
    }
}

@Composable
private fun Splash() {
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
}

package com.kurumi.hentai.ui.player

import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.ConsoleMessage
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.Toast
import androidx.activity.ComponentActivity
import com.kurumi.hentai.R
import java.util.Locale

/**
 * Embed playback built with plain Android views.
 *
 * The WebView is a direct child of the Activity content view (no Compose/AndroidView layer in
 * between), which avoids SurfaceView-compositing cases where Chrome plays but an embedded
 * WebView shows audio with a black picture.
 */
@SuppressLint("SetJavaScriptEnabled")
class EmbedPlayerController(
    private val activity: ComponentActivity,
    private val url: String,
    private val onClose: () -> Unit,
) {

    val root: FrameLayout = FrameLayout(activity).apply {
        setBackgroundColor(Color.BLACK)
        keepScreenOn = true
    }

    private val webView: WebView = WebView(activity)

    private val allowedHosts: Set<String> = buildSet {
        addAll(KnownPlayerHosts)
        Uri.parse(url).host?.lowercase(Locale.ROOT)?.let(::add)
    }

    /** Source-specific cleanup script; bare players get the nhplayer one. */
    private val playerScript: String =
        if (Uri.parse(url).host?.lowercase(Locale.ROOT)?.endsWith("hanime.tv") == true) {
            HANIME_PLAYER_JS
        } else {
            CLEAN_PLAYER_JS
        }
    private val topBar: FrameLayout = FrameLayout(activity)
    private val loading: ProgressBar = ProgressBar(activity).apply {
        indeterminateTintList = ColorStateList.valueOf(Color.WHITE)
    }

    private var fullscreenView: View? = null
    private var fullscreenCallback: WebChromeClient.CustomViewCallback? = null

    private val handler = Handler(Looper.getMainLooper())
    private var isPlaying = false
    private val hideControls = Runnable {
        if (isPlaying && fullscreenView == null) {
            topBar.animate()
                .alpha(0f)
                .setDuration(220)
                .withEndAction { topBar.visibility = View.GONE }
                .start()
        }
    }

    init {
        configureWebView()

        root.addView(
            webView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            ),
        )
        root.addView(
            loading,
            FrameLayout.LayoutParams(dp(40), dp(40), Gravity.CENTER),
        )
        root.addView(
            topBar,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP,
            ),
        )
        addControls()

        webView.loadUrl(url)
    }

    private fun configureWebView() {
        webView.setBackgroundColor(Color.TRANSPARENT)
        webView.setLayerType(View.LAYER_TYPE_HARDWARE, null)
        webView.keepScreenOn = true

        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            mediaPlaybackRequiresUserGesture = false
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            allowFileAccess = false
            allowContentAccess = false
            setSupportMultipleWindows(false)
            setSupportZoom(false)
            builtInZoomControls = false
            displayZoomControls = false
            javaScriptCanOpenWindowsAutomatically = false

            // nhplayer's video endpoint rejects WebView-marked agents with HTTP 403.
            val defaultAgent = userAgentString
            userAgentString = defaultAgent
                .replace("; wv", "")
                .replace(Regex("Version/\\d+(\\.\\d+)*\\s*"), "")
        }

        CookieManager.getInstance().apply {
            setAcceptCookie(true)
            setAcceptThirdPartyCookies(webView, true)
        }

        webView.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(
                view: WebView?,
                request: WebResourceRequest?,
            ): WebResourceResponse? {
                val requestUrl = request?.url?.toString().orEmpty()
                if (AdBlocker.shouldBlock(requestUrl)) return AdBlocker.emptyResponse()
                return null
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                loading.visibility = View.VISIBLE
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                loading.visibility = View.GONE
                view?.evaluateJavascript(playerScript, null)
            }

            override fun onReceivedError(
                view: WebView?,
                request: WebResourceRequest?,
                error: WebResourceError?,
            ) {
                if (request?.isForMainFrame == true) {
                    loading.visibility = View.GONE
                    Toast.makeText(activity, activity.getString(R.string.player_failed_to_load), Toast.LENGTH_SHORT).show()
                }
            }

            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?,
            ): Boolean = !isAllowedPlayerUrl(request?.url.toString(), allowedHosts)
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onConsoleMessage(message: ConsoleMessage): Boolean {
                // The injected script reports only state changes, so this never resets timers.
                when {
                    message.message().startsWith("KURUMI_PLAYING") -> {
                        isPlaying = message.message().trim().endsWith("1")
                        if (isPlaying) scheduleHide() else showControls()
                    }

                    message.message().startsWith("KURUMI_TAP") -> toggleControls()
                }
                return true
            }

            override fun onShowCustomView(view: View, callback: CustomViewCallback) {
                if (fullscreenView != null) {
                    callback.onCustomViewHidden()
                    return
                }
                handler.removeCallbacks(hideControls)
                fullscreenView = view
                fullscreenCallback = callback
                view.setBackgroundColor(Color.BLACK)
                root.addView(
                    view,
                    FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT,
                    ),
                )
                topBar.visibility = View.GONE
            }

            override fun onHideCustomView() {
                hideFullscreen()
            }

            override fun onCreateWindow(
                view: WebView?,
                isDialog: Boolean,
                isUserGesture: Boolean,
                resultMsg: android.os.Message?,
            ): Boolean = false
        }
    }

    private fun addControls() {
        val back = iconButton(R.drawable.ic_player_back, "Back") { onClose() }
        topBar.addView(
            back,
            FrameLayout.LayoutParams(dp(40), dp(40), Gravity.TOP or Gravity.START).apply {
                setMargins(dp(12), dp(12), 0, 0)
            },
        )

        val right = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
        right.addView(
            iconButton(R.drawable.ic_player_browser, "Open in browser") { openInBrowser() },
            LinearLayout.LayoutParams(dp(40), dp(40)).apply { marginEnd = dp(8) },
        )
        right.addView(
            iconButton(R.drawable.ic_player_fullscreen, "Toggle fullscreen") { toggleOrientation() },
            LinearLayout.LayoutParams(dp(40), dp(40)),
        )
        topBar.addView(
            right,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                dp(40),
                Gravity.TOP or Gravity.END,
            ).apply { setMargins(0, dp(12), dp(12), 0) },
        )
    }

    private fun iconButton(iconRes: Int, description: String, onClick: () -> Unit): ImageButton =
        ImageButton(activity).apply {
            setImageResource(iconRes)
            contentDescription = description
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            setPadding(dp(9), dp(9), dp(9), dp(9))
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(0x73000000)
            }
            setOnClickListener { onClick() }
        }

    private fun showControls() {
        handler.removeCallbacks(hideControls)
        if (topBar.visibility != View.VISIBLE) {
            topBar.alpha = 0f
            topBar.visibility = View.VISIBLE
            topBar.animate().alpha(1f).setDuration(180).start()
        } else {
            topBar.alpha = 1f
        }
        scheduleHide()
    }

    /** Hide the overlay a few seconds after playback starts, like a normal video player. */
    private fun scheduleHide() {
        handler.removeCallbacks(hideControls)
        if (isPlaying && fullscreenView == null) {
            handler.postDelayed(hideControls, 2_800L)
        }
    }

    private fun toggleControls() {
        if (topBar.visibility == View.VISIBLE) {
            handler.removeCallbacks(hideControls)
            topBar.animate()
                .alpha(0f)
                .setDuration(180)
                .withEndAction { topBar.visibility = View.GONE }
                .start()
        } else {
            showControls()
        }
    }

    private fun openInBrowser() {
        runCatching {
            activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }
    }

    private fun toggleOrientation() {
        val landscape =
            activity.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        activity.requestedOrientation = if (landscape) {
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        } else {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }
    }

    fun handleBack(): Boolean {
        if (fullscreenView != null) {
            hideFullscreen()
            return true
        }
        return false
    }

    private fun hideFullscreen() {
        val current = fullscreenView ?: return
        root.removeView(current)
        fullscreenView = null
        fullscreenCallback?.onCustomViewHidden()
        fullscreenCallback = null
        topBar.visibility = View.VISIBLE
        showControls()
    }

    fun onResume() {
        webView.onResume()
    }

    fun onPause() {
        webView.evaluateJavascript(
            "document.querySelectorAll('video').forEach(function(v){v.pause()})",
            null,
        )
        webView.onPause()
    }

    fun destroy() {
        handler.removeCallbacks(hideControls)
        hideFullscreen()
        webView.stopLoading()
        webView.loadUrl("about:blank")
        (webView.parent as? ViewGroup)?.removeView(webView)
        webView.destroy()
    }

    private fun dp(value: Int): Int =
        (value * activity.resources.displayMetrics.density).toInt()
}

private fun isAllowedPlayerUrl(raw: String?, allowedHosts: Set<String>): Boolean {
    val value = raw.orEmpty()
    if (value.startsWith("about:") || value.startsWith("data:") || value.startsWith("blob:") || value.isBlank()) {
        return true
    }
    val host = runCatching { Uri.parse(value).host?.lowercase(Locale.ROOT) }.getOrNull() ?: return false
    return allowedHosts.any { allowed -> host == allowed || host.endsWith(".$allowed") }
}

/** Player and CDN hosts an embed may navigate to; the embed's own host is added per session. */
private val KnownPlayerHosts = setOf(
    "nhplayer.com",
    "1hanime.com",
    "htstreaming.com",
    "jwpcdn.com",
    "jwplayer.com",
)

private const val CLEAN_PLAYER_JS = """
(function() {
  try {
    var css = '.frame .header{display:none!important}'
      + '.frame .backdrop{display:none!important}'
      + 'html,body{overflow:hidden!important;background:#000!important}';
    var style = document.createElement('style');
    style.type = 'text/css';
    style.appendChild(document.createTextNode(css));
    document.head.appendChild(style);

    var play = document.querySelector('.frame .play');
    if (play && !play.dataset.appAuto) {
      play.dataset.appAuto = '1';
      setTimeout(function() { play.click(); }, 350);
    }

    // Trigger JW Player's own control; never call video.play() directly (that starts
    // audio while leaving the player poster/skin covering the picture).
    var tries = 0;
    var started = false;
    var timer = setInterval(function() {
      try {
        var frame = document.querySelector('.frame iframe');
        var doc = frame && frame.contentDocument;
        var win = frame && frame.contentWindow;
        if (doc && !started) {
          var video = doc.querySelector('video');
          if (video && !video.paused) started = true;
        }
        if (doc && !started) {
          try {
            if (win && typeof win.jwplayer === 'function') {
              var player = win.jwplayer();
              if (player && typeof player.play === 'function') {
                player.play();
                started = true;
              }
            }
          } catch (ignored) {}
          if (!started) {
            var button = doc.querySelector('.jw-display-icon-container .jw-icon-display')
              || doc.querySelector('.jw-icon-display');
            if (button) {
              button.click();
              started = true;
            }
          }
        }
      } catch (ignored) {}
      if (started || ++tries > 40) clearInterval(timer);
    }, 500);

    // Report playback state and player taps so the native overlay can auto-hide.
    setInterval(function() {
      try {
        var frame = document.querySelector('.frame iframe');
        var doc = frame && frame.contentDocument;
        if (!doc) return;
        var video = doc.querySelector('video');
        if (video) {
          if (!video.dataset.hentaiHooked) {
            video.dataset.hentaiHooked = '1';
            video.addEventListener('play', function() { console.log('KURUMI_PLAYING 1'); });
            video.addEventListener('pause', function() { console.log('KURUMI_PLAYING 0'); });
          }
          var state = video.paused ? '0' : '1';
          if (video.dataset.hentaiPlaying !== state) {
            video.dataset.hentaiPlaying = state;
            console.log('KURUMI_PLAYING ' + state);
          }
        }
        if (!doc.__hentaiTapHooked) {
          doc.__hentaiTapHooked = true;
          doc.addEventListener('click', function() { console.log('KURUMI_TAP'); }, true);
        }
      } catch (ignored) {}
    }, 1500);
  } catch (ignored) {}
})();
"""

/**
 * hanime.tv serves a whole page rather than a bare player: the watch page is pinned full screen
 * and the site chrome, banner ads and pre-roll overlay removed, then its poster button pressed.
 */
private const val HANIME_PLAYER_JS = """
(function() {
  try {
    var css = [
      'html,body{margin:0!important;padding:0!important;overflow:hidden!important;background:#000!important}',
      'html,body{scrollbar-width:none!important}',
      '::-webkit-scrollbar{display:none!important}',
      'header,footer,#AppHeaderNavBar,aside.banner-ad,.banner-ad,dialog{display:none!important}',
      '#HTVPlayerContainer{position:fixed!important;inset:0!important;width:auto!important;',
      'height:auto!important;max-height:none!important;aspect-ratio:auto!important;',
      'border-radius:0!important;z-index:2147483000!important}',
      '#PrerollAd,#PrerollAdClickTracking,iframe[title="Advertisement"]{display:none!important}'
    ].join('');
    var style = document.createElement('style');
    style.type = 'text/css';
    style.appendChild(document.createTextNode(css));
    (document.head || document.documentElement).appendChild(style);
    window.scrollTo(0, 0);

    // The poster button appears once the page hydrates; press it like a viewer would.
    var tries = 0;
    var poster = setInterval(function() {
      var button = document.querySelector('[aria-label="Play video"]');
      if (!button) {
        if (++tries > 40) clearInterval(poster);
        return;
      }
      clearInterval(poster);
      if (!button.dataset.appAuto) {
        button.dataset.appAuto = '1';
        button.click();
      }
      // Kick the media element in case the site waits for a second press.
      var kicks = 0;
      var kick = setInterval(function() {
        var video = document.querySelector('video');
        if ((video && !video.paused) || ++kicks > 12) {
          clearInterval(kick);
          return;
        }
        if (video) {
          var started = video.play && video.play();
          if (started && started.catch) started.catch(function() {});
        }
      }, 1500);
    }, 500);

    setInterval(function() {
      var video = document.querySelector('video');
      if (!video) return;
      if (!video.dataset.hentaiHooked) {
        video.dataset.hentaiHooked = '1';
        video.addEventListener('play', function() { console.log('KURUMI_PLAYING 1'); });
        video.addEventListener('pause', function() { console.log('KURUMI_PLAYING 0'); });
      }
      var state = video.paused ? '0' : '1';
      if (video.dataset.hentaiPlaying !== state) {
        video.dataset.hentaiPlaying = state;
        console.log('KURUMI_PLAYING ' + state);
      }
    }, 1500);

    document.addEventListener('click', function() { console.log('KURUMI_TAP'); }, true);
  } catch (ignored) {}
})();
"""

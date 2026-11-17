package com.kurumi.hentai.ui.player

import android.net.Uri
import android.webkit.WebResourceResponse
import java.io.ByteArrayInputStream
import java.util.Locale

/**
 * Network-level ad blocking for the embed player.
 *
 * Embed players commonly configure a VAST pre-roll from an ad network such as `a.adtng.com`.
 * Answering the tag with a valid VAST document that contains no ads makes the player skip the
 * break and start the main video, the same result an ad-blocking browser gets. hanime.tv loads
 * Google IMA for its pre-roll; without that SDK its player reports an ad error and starts the
 * content video instead.
 */
internal object AdBlocker {

    /** Minimal VAST 3 response: valid XML, no `<Ad>` element. */
    private const val EMPTY_VAST =
        "<?xml version=\"1.0\" encoding=\"UTF-8\"?><VAST version=\"3.0\"></VAST>"

    /** Known ad/tracker hosts (subdomains included). Player and media hosts are untouched. */
    private val blockedHosts = setOf(
        "adtng.com",
        "trafficjunky.com",
        "trafficjunky.net",
        "exoclick.com",
        "exosrv.com",
        "exdynsrv.com",
        "realsrv.com",
        "juicyads.com",
        "juicyads.net",
        "popads.net",
        "popcash.net",
        "propellerads.com",
        "adsterra.com",
        "adsterra.net",
        "adcash.com",
        "clickadu.com",
        "hilltopads.net",
        "adnium.com",
        "doubleclick.net",
        "googlesyndication.com",
        "googleadservices.com",
        // hanime.tv: Google IMA pre-roll, its measurement pings and display banners.
        "imasdk.googleapis.com",
        "2mdn.net",
        "adtrafficquality.google",
        "velvetloom.net",
        "swipey.ai",
    )

    fun shouldBlock(rawUrl: String): Boolean {
        val host = runCatching { Uri.parse(rawUrl).host?.lowercase(Locale.ROOT) }.getOrNull()
            ?: return false
        return blockedHosts.any { blocked -> host == blocked || host.endsWith(".$blocked") }
    }

    /**
     * Empty VAST with permissive CORS so JW Player's cross-origin request succeeds and
     * resolves to "no ads" instead of retrying or showing an error.
     */
    fun emptyResponse(): WebResourceResponse = WebResourceResponse(
        "text/xml",
        "utf-8",
        200,
        "OK",
        mapOf(
            "Access-Control-Allow-Origin" to "*",
            "Cache-Control" to "no-store",
        ),
        ByteArrayInputStream(EMPTY_VAST.toByteArray(Charsets.UTF_8)),
    )
}

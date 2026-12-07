package com.kurumi.hentai.ui.player

import android.webkit.WebResourceResponse
import androidx.core.net.toUri
import java.io.ByteArrayInputStream
import java.util.Locale

internal object AdBlocker {

    private const val EMPTY_VAST =
        "<?xml version=\"1.0\" encoding=\"UTF-8\"?><VAST version=\"3.0\"></VAST>"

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
        "imasdk.googleapis.com",
        "2mdn.net",
        "adtrafficquality.google",
        "velvetloom.net",
        "swipey.ai",
    )

    fun shouldBlock(rawUrl: String): Boolean {
        val host = runCatching { rawUrl.toUri().host?.lowercase(Locale.ROOT) }.getOrNull()
            ?: return false
        return blockedHosts.any { blocked -> host == blocked || host.endsWith(".$blocked") }
    }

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

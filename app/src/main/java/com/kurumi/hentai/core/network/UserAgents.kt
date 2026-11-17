package com.kurumi.hentai.core.network

/**
 * Browser user agents shared by the catalogue sources. The upstream endpoints serve their
 * normal HTML/JSON to a browser and may reject the default client agent, so requests identify
 * as Chrome.
 */
object UserAgents {

    const val DESKTOP: String =
        "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) " +
            "Chrome/120 Safari/537.36"

    const val MOBILE: String =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) " +
            "Chrome/131.0.0.0 Mobile Safari/537.36"
}

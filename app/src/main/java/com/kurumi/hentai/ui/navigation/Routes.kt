package com.kurumi.hentai.ui.navigation

import android.net.Uri

object Routes {
    const val HOME = "home"
    const val SEARCH = "search"
    const val FAVORITES = "favorites"
    const val HISTORY = "history"
    const val SETTINGS = "settings"

    const val VIDEO_ID_ARG = "videoId"
    const val DETAIL = "video/{$VIDEO_ID_ARG}"

    fun detail(videoId: String): String = "video/${Uri.encode(videoId)}"
}

package com.kurumi.hentai.core.di

import android.content.Context
import com.kurumi.hentai.core.network.NetworkModule
import com.kurumi.hentai.core.preferences.UserPreferences
import com.kurumi.hentai.data.local.AppDatabase
import com.kurumi.hentai.data.repository.FavoritesRepository
import com.kurumi.hentai.data.repository.HistoryRepository
import com.kurumi.hentai.data.repository.VideoRepository
import com.kurumi.hentai.data.source.SourceIds
import com.kurumi.hentai.data.source.SourceRegistry
import com.kurumi.hentai.data.source.installedSourcePlugins
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import okhttp3.OkHttpClient

/**
 * Process-wide dependency container.
 *
 * Everything is created lazily and shared; the graph is small enough that a DI framework
 * would add more ceremony than it removes.
 */
object ServiceLocator {

    private lateinit var appContext: Context

    /** Outlives ViewModels; used for final history writes. */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    val okHttpClient: OkHttpClient by lazy { NetworkModule.okHttpClient() }

    val preferences: UserPreferences by lazy { UserPreferences(appContext) }

    private val database: AppDatabase by lazy { AppDatabase.build(appContext) }

    /** Everything the user can switch between in Settings. */
    val sourceRegistry: SourceRegistry by lazy {
        SourceRegistry(installedSourcePlugins(okHttpClient), defaultId = SourceIds.HENTAI_TV)
    }

    val videoRepository: VideoRepository by lazy {
        VideoRepository(configProvider = preferences, sources = sourceRegistry)
    }

    val favoritesRepository: FavoritesRepository by lazy {
        FavoritesRepository(database.favoriteDao())
    }

    val historyRepository: HistoryRepository by lazy {
        HistoryRepository(
            dao = database.historyDao(),
            isIncognito = { preferences.isIncognito() },
        )
    }
}

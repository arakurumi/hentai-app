package com.kurumi.hentai

import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.crossfade
import com.kurumi.hentai.core.di.ServiceLocator
import okio.Path.Companion.toOkioPath

class HentaiApplication : Application(), SingletonImageLoader.Factory {

    override fun onCreate() {
        super.onCreate()
        ServiceLocator.init(this)
    }

    /** One image pipeline: shared OkHttp pool, modest memory cache, 64 MB disk cache. */
    override fun newImageLoader(context: PlatformContext): ImageLoader = ImageLoader.Builder(context)
        .components {
            add(OkHttpNetworkFetcherFactory(callFactory = { ServiceLocator.okHttpClient }))
        }
        .memoryCache {
            MemoryCache.Builder()
                .maxSizePercent(context, 0.15)
                .build()
        }
        .diskCache {
            DiskCache.Builder()
                .directory(context.cacheDir.resolve("image_cache").toOkioPath())
                .maxSizeBytes(64L * 1024 * 1024)
                .build()
        }
        .crossfade(false)
        .build()
}

package com.codershubinc.aaxion_music

import android.app.Application
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.disk.directory
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import com.codershubinc.aaxion_music.utils.TokenManager
import okhttp3.OkHttpClient
import java.io.File
import java.util.concurrent.TimeUnit

class AaxionMusicApplication : Application(), SingletonImageLoader.Factory {

    companion object {
        @UnstableApi
        lateinit var mediaCache: SimpleCache
            private set
    }

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()
        val cacheDir = File(cacheDir, "media_cache")
        if (!cacheDir.exists()) cacheDir.mkdirs()
        val databaseProvider = StandaloneDatabaseProvider(this)
        mediaCache = SimpleCache(
            cacheDir,
            LeastRecentlyUsedCacheEvictor(500L * 1024L * 1024L),
            databaseProvider
        )
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader {
        val okHttp = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val req = chain.request()
                val token = runCatching { TokenManager.getInstance(this).getToken() }.getOrNull()
                val host = req.url.host.lowercase()
                val isExternal = host.contains("tmdb") || host.contains("ytimg") || host.contains("ggpht")
                val updated = if (!isExternal && !token.isNullOrBlank() && req.header("Authorization") == null) {
                    val bearer = if (token.startsWith("Bearer ", ignoreCase = true)) token else "Bearer $token"
                    req.newBuilder().header("Authorization", bearer).build()
                } else {
                    req
                }
                chain.proceed(updated)
            }
            .build()

        return ImageLoader.Builder(context)
            .memoryCache {
                MemoryCache.Builder()
                    .maxSizePercent(context, 0.22)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(context.cacheDir.resolve("image_cache"))
                    .maxSizePercent(0.05)
                    .build()
            }
            .components {
                add(OkHttpNetworkFetcherFactory(callFactory = { okHttp }))
            }
            .build()
    }
}

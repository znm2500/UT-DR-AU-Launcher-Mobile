package com.au.launcher

import android.app.Application
import coil.Coil
import coil.ImageLoader
import coil.disk.DiskCache
import coil.memory.MemoryCache
import coil.request.ImageRequest
import com.au.launcher.api.GameModel
import com.au.launcher.utils.Constants
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class AULauncherApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        initCoilImageLoader()
    }

    private fun initCoilImageLoader() {
        val okHttpClient = OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(5, TimeUnit.SECONDS)
            .writeTimeout(5, TimeUnit.SECONDS)
            .build()

        val imageLoader = ImageLoader.Builder(this)
            .okHttpClient(okHttpClient)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.25)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizeBytes(250L * 1024L * 1024L)
                    .build()
            }
            .crossfade(true)
            .respectCacheHeaders(false)
            .build()

        Coil.setImageLoader(imageLoader)
    }

    fun prefetchGameCoilImages(games: List<GameModel>) {
        val imageLoader = Coil.imageLoader(this)
        games.forEach { game ->
            val urls = mutableListOf<String>()
            if (!game.localCoverUri.isNullOrEmpty()) {
                urls.add(game.localCoverUri)
            }
            if (Constants.isChinaRegion) {
                val token = BuildConfig.GITCODE_TOKEN
                urls.add("${Constants.IMAGE_BASE_URL_CN_API}${game.id}.webp?ref=data&access_token=$token")
                urls.add("${Constants.IMAGE_BASE_URL_CN}${game.id}.webp")
            } else {
                urls.add("${Constants.IMAGE_BASE_URL_GLOBAL}${game.id}.webp")
            }
            
            val primaryUrl = urls.firstOrNull() ?: return@forEach
            val cacheKey = primaryUrl.substringBefore("?")
            val request = ImageRequest.Builder(this)
                .data(primaryUrl)
                .diskCacheKey(cacheKey)
                .memoryCacheKey(cacheKey)
                .build()
            imageLoader.enqueue(request)
        }
    }
}

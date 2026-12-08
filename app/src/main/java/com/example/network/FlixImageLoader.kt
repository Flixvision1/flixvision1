package com.example.network

import android.content.ComponentCallbacks2
import android.content.Context
import coil.ImageLoader
import coil.annotation.ExperimentalCoilApi
import coil.disk.DiskCache
import coil.memory.MemoryCache
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.size.Precision
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

object FlixImageLoader {
    const val MEMORY_CACHE_HEAP_PERCENT = 0.10
    const val DISK_CACHE_MAX_BYTES = 12L * 1024L * 1024L

    @Volatile
    private var instance: ImageLoader? = null

    fun get(context: Context): ImageLoader {
        return instance ?: synchronized(this) {
            instance ?: buildLoader(context.applicationContext).also { instance = it }
        }
    }

    private fun buildLoader(appContext: Context): ImageLoader {
        val imageDispatcher = Dispatcher().apply {
            maxRequests = 16
            maxRequestsPerHost = 6
        }
        val imageHttpClient = OkHttpClient.Builder()
            .dispatcher(imageDispatcher)
            .cache(null)
            .connectionPool(ConnectionPool(6, 2, TimeUnit.MINUTES))
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(14, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()

        return ImageLoader.Builder(appContext)
            .okHttpClient(imageHttpClient)
            .memoryCache {
                MemoryCache.Builder(appContext)
                    .maxSizePercent(MEMORY_CACHE_HEAP_PERCENT)
                    .strongReferencesEnabled(true)
                    .weakReferencesEnabled(true)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(appContext.cacheDir.resolve(CacheManager.IMAGE_DISK_CACHE_DIR))
                    .maxSizeBytes(DISK_CACHE_MAX_BYTES)
                    .build()
            }
            .memoryCachePolicy(CachePolicy.ENABLED)
            .diskCachePolicy(CachePolicy.ENABLED)
            .networkCachePolicy(CachePolicy.ENABLED)
            .allowHardware(true)
            .allowRgb565(true)
            .respectCacheHeaders(false)
            .crossfade(100)
            .build()
    }

    @Suppress("DEPRECATION")
    fun trimMemory(level: Int) {
        val memCache = instance?.memoryCache ?: return
        if (level >= ComponentCallbacks2.TRIM_MEMORY_COMPLETE) {
            memCache.clear()
        } else {
            memCache.trimMemory(level)
        }
    }

    fun clearMemoryCache() {
        instance?.memoryCache?.clear()
    }

    @OptIn(ExperimentalCoilApi::class)
    fun clearDiskCacheIfInitialized(context: Context) {
        val loader = instance
        if (loader != null) {
            runCatching { loader.diskCache?.clear() }
        } else {
            runCatching {
                context.applicationContext.cacheDir
                    .resolve(CacheManager.IMAGE_DISK_CACHE_DIR)
                    .deleteRecursively()
            }
        }
    }

    fun buildSizedRequest(
        context: Context,
        url: String?,
        widthPx: Int,
        heightPx: Int,
        crossfadeMs: Int = 100,
        allowRgb565: Boolean = true,
        maxDimensionPx: Int = 780,
        diskCachePolicy: CachePolicy = CachePolicy.ENABLED
    ): ImageRequest {
        val safeW = widthPx.coerceIn(64, maxDimensionPx)
        val safeH = heightPx.coerceIn(64, (maxDimensionPx * 1.5f).toInt())
        val bucketW = ((safeW + 63) / 64) * 64
        val bucketH = ((safeH + 63) / 64) * 64
        val formatTag = if (allowRgb565) "565" else "8888"
        val memKey = url?.let { "${it}_${bucketW}x${bucketH}_$formatTag" }

        return ImageRequest.Builder(context)
            .data(url)
            .size(safeW, safeH)
            .precision(Precision.INEXACT)
            .allowRgb565(allowRgb565)
            .crossfade(crossfadeMs)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .diskCachePolicy(diskCachePolicy)
            .memoryCacheKey(memKey)
            .apply {
                if (diskCachePolicy.writeEnabled || diskCachePolicy.readEnabled) {
                    diskCacheKey(url)
                }
            }
            .build()
    }
}

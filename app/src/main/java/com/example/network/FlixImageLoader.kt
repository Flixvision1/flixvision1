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

/**
 * Single global Coil 2.x [ImageLoader] configured strictly for a lightweight streaming client:
 * - Dedicated OkHttpClient with `.cache(null)` so images are NEVER double-cached on disk.
 * - `MemoryCache` capped at **10% of max heap**.
 * - `DiskCache` strictly capped at **12 MB** (`12L * 1024 * 1024`) inside `cacheDir/image_cache`.
 * - Hardware bitmap decoding + `RGB_565` enabled for opaque posters/backdrops (50% RAM savings).
 * - Supports per-request `diskCachePolicy` so full-screen high-res backdrops use
 *   [CachePolicy.DISABLED] on disk while remaining smooth in RAM.
 */
object FlixImageLoader {
    const val MEMORY_CACHE_HEAP_PERCENT = 0.10
    const val DISK_CACHE_MAX_BYTES = 12L * 1024L * 1024L // Strict 12 MB disk cap

    @Volatile
    private var instance: ImageLoader? = null

    fun get(context: Context): ImageLoader {
        return instance ?: synchronized(this) {
            instance ?: buildLoader(context.applicationContext).also { instance = it }
        }
    }

    private fun buildLoader(appContext: Context): ImageLoader {
        val imageDispatcher = Dispatcher().apply {
            maxRequests = 28
            maxRequestsPerHost = 8
        }
        val imageHttpClient = OkHttpClient.Builder()
            .dispatcher(imageDispatcher)
            .cache(null) // Rely exclusively on Coil's strict 12 MB DiskCache (zero double-caching)
            .connectionPool(ConnectionPool(6, 2, TimeUnit.MINUTES))
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(16, TimeUnit.SECONDS)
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
            .crossfade(160)
            .build()
    }

    /**
     * Trims decoded in-memory bitmaps in response to OS memory/background signals
     * without disturbing currently displayed images or active playback.
     */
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

    /**
     * Emergency clean reset of Coil's disk cache (only invoked by [CacheManager] if
     * protected journals still push total cache beyond the 16 MB watchdog threshold).
     */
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

    /**
     * Builds a pre-sized [ImageRequest] matching target container pixel dimensions so Coil
     * downsamples at decode time. Pass `diskCachePolicy = CachePolicy.DISABLED` for large
     * full-screen backdrops so they stay in RAM without consuming the 12 MB disk budget.
     */
    fun buildSizedRequest(
        context: Context,
        url: String?,
        widthPx: Int,
        heightPx: Int,
        crossfadeMs: Int = 160,
        allowRgb565: Boolean = true,
        maxDimensionPx: Int = 780,
        diskCachePolicy: CachePolicy = CachePolicy.ENABLED
    ): ImageRequest {
        val safeW = widthPx.coerceIn(64, maxDimensionPx)
        val safeH = heightPx.coerceIn(64, (maxDimensionPx * 1.5f).toInt())
        // Quantize to 64px buckets so similar grid & carousel cards share the same RAM bitmap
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

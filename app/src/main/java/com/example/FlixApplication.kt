package com.example

import android.app.Activity
import android.app.Application
import android.content.ComponentCallbacks2
import android.os.Bundle
import coil.ImageLoader
import coil.ImageLoaderFactory
import com.example.network.CacheManager
import com.example.network.FlixImageLoader
import com.example.network.NetworkModule
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Custom Application enforcing a strict lightweight streaming-first footprint:
 * - Provides the single global Coil [ImageLoader] via Coil 2's [ImageLoaderFactory]
 *   (strict 12 MB disk cap in `cacheDir/image_cache` and 10% max heap RAM cache).
 * - Initializes [NetworkModule] with a strict 3 MB OkHttp disk cache in `cacheDir/http_cache`.
 * - Runs [CacheManager] on startup (`onCreate`), app background (`onStop` when the last
 *   activity stops without a config change), `onTrimMemory`, and `onLowMemory` so total
 *   cache never exceeds 20 MB (auto-prunes oldest files > 16 MB down to <= 12 MB).
 */
class FlixApplication : Application(), ImageLoaderFactory {

    private val cacheScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var startedActivityCount = 0

    override fun onCreate() {
        super.onCreate()
        NetworkModule.init(this)

        // Startup cache watchdog (also cleans any legacy oversized directories)
        cacheScope.launch {
            CacheManager.pruneOnStartup(this@FlixApplication)
        }

        // App-level onStop() trigger: fires whenever the entire app transitions to background
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityStarted(activity: Activity) {
                startedActivityCount++
            }

            override fun onActivityStopped(activity: Activity) {
                startedActivityCount = (startedActivityCount - 1).coerceAtLeast(0)
                if (startedActivityCount == 0 && !activity.isChangingConfigurations) {
                    cacheScope.launch {
                        CacheManager.pruneOnBackground(this@FlixApplication)
                    }
                }
            }

            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
            override fun onActivityResumed(activity: Activity) = Unit
            override fun onActivityPaused(activity: Activity) = Unit
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
            override fun onActivityDestroyed(activity: Activity) = Unit
        })
    }

    override fun newImageLoader(): ImageLoader = FlixImageLoader.get(this)

    @Suppress("DEPRECATION")
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        FlixImageLoader.trimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN ||
            level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW
        ) {
            cacheScope.launch {
                CacheManager.enforceCacheBudget(this@FlixApplication, force = false)
            }
        }
    }

    override fun onLowMemory() {
        super.onLowMemory()
        FlixImageLoader.clearMemoryCache()
        cacheScope.launch {
            CacheManager.enforceCacheBudget(this@FlixApplication, force = true)
        }
    }
}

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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class FlixApplication : Application(), ImageLoaderFactory {

    private val cacheScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var startedActivityCount = 0

    override fun onCreate() {
        super.onCreate()
        NetworkModule.init(this)

        cacheScope.launch {
            delay(400L)
            CacheManager.pruneOnStartup(this@FlixApplication)
        }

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

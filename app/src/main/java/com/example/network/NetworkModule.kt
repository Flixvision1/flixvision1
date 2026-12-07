package com.example.network

import android.content.Context
import com.example.BuildConfig
import com.example.model.FlixError
import com.squareup.moshi.Moshi
import okhttp3.Cache
import okhttp3.CacheControl
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.io.File
import java.util.concurrent.TimeUnit

object TmdbConfig {
    const val BASE_URL = "https://api.themoviedb.org/3/"

    // Strictly downsized TMDB image tiers (never `original`) matched to actual Compose containers
    const val IMAGE_BASE_POSTER = "https://image.tmdb.org/t/p/w342"        // Grid & carousel cards (~110-136dp)
    const val IMAGE_BASE_POSTER_HIGH = "https://image.tmdb.org/t/p/w500"   // Detail hero poster (196dp)
    const val IMAGE_BASE_BACKDROP = "https://image.tmdb.org/t/p/w780"      // Detail dimmed backdrop & fallback
    const val IMAGE_BASE_HERO = "https://image.tmdb.org/t/p/w780"          // Home hero banner (memory-only cached)
    const val IMAGE_BASE_PROFILE_SMALL = "https://image.tmdb.org/t/p/w185" // Cast circular avatars (96dp)
    const val IMAGE_BASE_PROFILE = "https://image.tmdb.org/t/p/w342"       // Person detail portrait (118dp)
    const val IMAGE_BASE_STILL = "https://image.tmdb.org/t/p/w300"         // Episode thumbnails (134dp 16:9)

    // TMDB Streaming Network IDs matching Home screen rows
    const val NETWORK_NETFLIX = "213"
    const val NETWORK_AMAZON = "1024"
    const val NETWORK_DISNEY_PLUS = "2739"
    const val NETWORK_HULU = "453"
    const val NETWORK_APPLE_TV = "2552"
    const val NETWORK_HBO = "49"

    private const val PLACEHOLDER_KEY = "MY_TMDB_API_KEY"

    val apiKey: String
        get() = BuildConfig.TMDB_API_KEY.trim()

    val isApiKeyConfigured: Boolean
        get() = apiKey.isNotEmpty() && !apiKey.equals(PLACEHOLDER_KEY, ignoreCase = true)

    fun isBearerToken(key: String): Boolean = key.startsWith("eyJ") && key.contains('.')
}

class MissingTmdbApiKeyException : IllegalStateException("TMDB_API_KEY is not configured.")

object NetworkModule {

    /** Strict 3 MB HTTP disk cache cap for lightweight TMDB JSON responses (LRU-evicted). */
    const val HTTP_CACHE_SIZE_BYTES = 3L * 1024L * 1024L

    /** Short 5-minute TTL so API responses stay fresh without retaining stale entries. */
    private const val API_RESPONSE_CACHE_TTL_SECONDS = 5 * 60

    /** Skip disk-caching unusually large JSON payloads (> 256 KB) to protect the 3 MB budget. */
    private const val MAX_CACHEABLE_PAYLOAD_BYTES = 256L * 1024L

    @Volatile
    private var cacheDir: File? = null

    @Volatile
    private var httpCache: Cache? = null

    fun init(context: Context) {
        if (cacheDir == null) {
            cacheDir = context.applicationContext.cacheDir
                .resolve(CacheManager.HTTP_DISK_CACHE_DIR)
        }
    }

    /**
     * Pre-initializes OkHttpClient, Moshi, and Retrofit on a background thread so
     * the very first user tap incurs zero TLS/initialization lag.
     */
    fun warmUp(context: Context) {
        init(context)
        tmdbApiService
    }

    fun flushHttpCache() {
        runCatching { httpCache?.flush() }
    }

    fun evictHttpCache() {
        val activeCache = httpCache
        if (activeCache != null) {
            runCatching { activeCache.evictAll() }
        } else {
            runCatching { cacheDir?.deleteRecursively() }
        }
    }

    private val authInterceptor = Interceptor { chain ->
        val original = chain.request()
        val key = TmdbConfig.apiKey
        val requestBuilder = original.newBuilder()
            .header("Accept", "application/json")

        val finalRequest = if (TmdbConfig.isBearerToken(key)) {
            requestBuilder
                .header("Authorization", "Bearer $key")
                .build()
        } else {
            val newUrl = original.url.newBuilder()
                .addQueryParameter("api_key", key)
                .build()
            requestBuilder.url(newUrl).build()
        }
        chain.proceed(finalRequest)
    }

    /**
     * Bounds TMDB GET response freshness to 5 minutes and skips disk-caching
     * oversized JSON payloads (> 256 KB) so the 3 MB HTTP cache never bloats.
     */
    private val cacheHeaderNetworkInterceptor = Interceptor { chain ->
        val request = chain.request()
        val response = chain.proceed(request)
        if (!request.method.equals("GET", ignoreCase = true) || !response.isSuccessful) {
            return@Interceptor response
        }

        val contentLength = response.body?.contentLength() ?: -1L
        val cacheControl = if (contentLength > MAX_CACHEABLE_PAYLOAD_BYTES) {
            CacheControl.Builder().noStore().build()
        } else {
            CacheControl.Builder()
                .maxAge(API_RESPONSE_CACHE_TTL_SECONDS, TimeUnit.SECONDS)
                .build()
        }

        response.newBuilder()
            .removeHeader("Pragma")
            .header("Cache-Control", cacheControl.toString())
            .build()
    }

    private val sharedDispatcher: Dispatcher by lazy {
        Dispatcher().apply {
            maxRequests = 32
            maxRequestsPerHost = 8
        }
    }

    private val sharedConnectionPool: ConnectionPool by lazy {
        ConnectionPool(6, 2, TimeUnit.MINUTES)
    }

    private fun getOrCreateHttpCache(): Cache? {
        httpCache?.let { return it }
        val dir = cacheDir ?: return null
        return synchronized(this) {
            httpCache ?: Cache(dir, HTTP_CACHE_SIZE_BYTES).also { httpCache = it }
        }
    }

    private val archiveHeadersInterceptor = Interceptor { chain ->
        val request = chain.request().newBuilder()
            .header("Accept", "application/json")
            .header("User-Agent", "FlixVisionAndroid/1.0 (Media3 Streaming Client)")
            .build()
        chain.proceed(request)
    }

    val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .dispatcher(sharedDispatcher)
            .connectionPool(sharedConnectionPool)
            .apply { getOrCreateHttpCache()?.let(::cache) }
            .addInterceptor(authInterceptor)
            .addNetworkInterceptor(cacheHeaderNetworkInterceptor)
            .connectTimeout(14, TimeUnit.SECONDS)
            .readTimeout(18, TimeUnit.SECONDS)
            .writeTimeout(14, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }

    /**
     * Separate OkHttpClient for Internet Archive sharing the exact same 3 MB [httpCache],
     * dispatcher, and connection pool while omitting [authInterceptor] so the TMDB API key /
     * Bearer token is never transmitted to third-party hosts.
     */
    val archiveOkHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .dispatcher(sharedDispatcher)
            .connectionPool(sharedConnectionPool)
            .apply { getOrCreateHttpCache()?.let(::cache) }
            .addInterceptor(archiveHeadersInterceptor)
            .addNetworkInterceptor(cacheHeaderNetworkInterceptor)
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(16, TimeUnit.SECONDS)
            .writeTimeout(12, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }

    val moshi: Moshi by lazy {
        Moshi.Builder()
            .add(com.example.model.ArchiveDocDto::class.java, com.example.model.ArchiveDocDtoAdapter)
            .add(com.example.model.ArchiveItemMetadataDto::class.java, com.example.model.ArchiveItemMetadataDtoAdapter)
            .add(com.example.model.ArchiveFileDto::class.java, com.example.model.ArchiveFileDtoAdapter)
            .build()
    }

    val tmdbApiService: TmdbApiService by lazy {
        Retrofit.Builder()
            .baseUrl(TmdbConfig.BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(TmdbApiService::class.java)
    }

    val internetArchiveApiService: InternetArchiveApiService by lazy {
        Retrofit.Builder()
            .baseUrl(InternetArchiveConfig.BASE_URL)
            .client(archiveOkHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(InternetArchiveApiService::class.java)
    }

    val streamResolver: StreamResolver by lazy {
        StreamResolver(archiveApiProvider = { internetArchiveApiService })
    }

    fun mapThrowable(throwable: Throwable): FlixError = when (throwable) {
        is MissingTmdbApiKeyException -> FlixError.MissingApiKey
        is HttpException -> if (throwable.code() == 401 || throwable.code() == 403) {
            FlixError.Unauthorized
        } else {
            FlixError.Network("HTTP ${throwable.code()}: ${throwable.message()}")
        }
        else -> FlixError.Network(throwable.localizedMessage)
    }
}

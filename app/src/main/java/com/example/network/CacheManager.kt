package com.example.network

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Automatic storage cache watchdog enforcing a strict hard ceiling of **15–20 MB max**
 * across the entire app (12 MB Coil `image_cache` + 3 MB OkHttp `http_cache` = 15 MB nominal).
 *
 * Behavior:
 * - Called on `Application.onCreate()`, app background `onStop()`, `onTrimMemory()`, and `onLowMemory()`.
 * - Cleans legacy/orphaned cache directories (including older `flix_image_cache`, `flix_http_cache`,
 *   WebView caches, or stray ExoPlayer folders) and stale temporary files.
 * - Measures combined bytes across `context.cacheDir` and `context.externalCacheDir`.
 * - Whenever total cache exceeds [HARD_MAX_CACHE_BYTES] (**16 MB**), deletes the oldest files
 *   first (LRU by `File.lastModified()`) until total cache size drops under
 *   [TARGET_AFTER_PRUNE_BYTES] (**12 MB**), keeping safe headroom below Android's 20 MB mark
 *   for OS `code_cache` metadata.
 * - Never touches Room databases (`flix_vision_local.db`), DataStore preferences
 *   (`flix_vision_prefs`), or active `DiskLruCache` journal files during normal LRU pruning.
 */
object CacheManager {

    const val IMAGE_DISK_CACHE_DIR = "image_cache"
    const val HTTP_DISK_CACHE_DIR = "http_cache"

    /** Trigger LRU eviction whenever combined cacheDir + externalCacheDir exceeds 16 MB. */
    const val HARD_MAX_CACHE_BYTES = 16L * 1024L * 1024L

    /** Target cache size after LRU eviction completes (12 MB). */
    const val TARGET_AFTER_PRUNE_BYTES = 12L * 1024L * 1024L

    /** Tighter target when device usable storage falls below 200 MB. */
    private const val LOW_STORAGE_THRESHOLD_BYTES = 200L * 1024L * 1024L
    private const val LOW_STORAGE_TARGET_BYTES = 6L * 1024L * 1024L

    private const val STALE_TEMP_AGE_MS = 2L * 60L * 60L * 1000L // 2 hours
    private const val MIN_TRIM_INTERVAL_MS = 60L * 1000L         // 1 minute debounce for repeated onTrimMemory

    private val protectedJournalNames = setOf(
        "journal",
        "journal.tmp",
        "journal.bkp"
    )

    private val managedCacheDirs = setOf(
        IMAGE_DISK_CACHE_DIR,
        HTTP_DISK_CACHE_DIR,
        "code_cache"
    )

    private val legacyUnusedCacheDirs = setOf(
        "flix_image_cache",           // Previous Coil folder name before standardization
        "flix_http_cache",            // Previous OkHttp folder name before standardization
        "coil_disk_cache",
        "exoplayer",
        "media_cache",
        "WebView",
        "org.chromium.android_webview"
    )

    private val pruneMutex = Mutex()

    @Volatile
    private var lastPruneAtMs: Long = 0L

    data class StorageSnapshot(
        val imageCacheBytes: Long,
        val httpCacheBytes: Long,
        val otherInternalCacheBytes: Long,
        val externalCacheBytes: Long,
        val filesDirBytes: Long,
        val databasesBytes: Long
    ) {
        val totalCacheBytes: Long
            get() = imageCacheBytes + httpCacheBytes + otherInternalCacheBytes + externalCacheBytes

        val totalUserDataBytes: Long
            get() = filesDirBytes + databasesBytes
    }

    /**
     * Runs immediately on app startup (`Application.onCreate`) off the main thread.
     */
    suspend fun pruneOnStartup(context: Context) {
        enforceCacheBudget(context.applicationContext, force = true)
    }

    /**
     * Runs when the last foreground activity enters `onStop()` (app moves to background).
     */
    suspend fun pruneOnBackground(context: Context) {
        enforceCacheBudget(context.applicationContext, force = true)
    }

    /**
     * Runs on `onTrimMemory()` / `onLowMemory()` with a short debounce unless [force] is true.
     */
    suspend fun enforceCacheBudget(context: Context, force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!force && now - lastPruneAtMs < MIN_TRIM_INTERVAL_MS) return
        if (!pruneMutex.tryLock()) return
        try {
            withContext(Dispatchers.IO) {
                val appContext = context.applicationContext
                val runTimestamp = System.currentTimeMillis()
                if (!force && runTimestamp - lastPruneAtMs < MIN_TRIM_INTERVAL_MS) return@withContext
                lastPruneAtMs = runTimestamp

                val internalCache = appContext.cacheDir
                val externalCache = appContext.externalCacheDir

                // 1. Delete legacy / orphaned cache folders (e.g., older renamed dirs, WebView, media caches)
                legacyUnusedCacheDirs.forEach { dirName ->
                    deleteRecursivelyQuietly(File(internalCache, dirName))
                    if (externalCache != null) {
                        deleteRecursivelyQuietly(File(externalCache, dirName))
                    }
                }

                // 2. Remove stale temporary/partial files across internal & external cache roots
                pruneStaleTempFiles(internalCache, runTimestamp)
                if (externalCache != null) {
                    pruneStaleTempFiles(externalCache, runTimestamp)
                }

                // 3. Flush active OkHttp cache so on-disk sizes reflect recent writes accurately
                NetworkModule.flushHttpCache()

                // 4. Determine effective trigger & target ceilings
                val isLowStorage = runCatching {
                    internalCache.usableSpace in 1L until LOW_STORAGE_THRESHOLD_BYTES
                }.getOrDefault(false)

                val triggerBytes = if (isLowStorage) LOW_STORAGE_TARGET_BYTES else HARD_MAX_CACHE_BYTES
                val targetBytes = if (isLowStorage) LOW_STORAGE_TARGET_BYTES else TARGET_AFTER_PRUNE_BYTES

                // 5. Measure total cache size across cacheDir and externalCacheDir
                val currentTotal = directorySizeBytes(internalCache) +
                    (externalCache?.let(::directorySizeBytes) ?: 0L)

                if (currentTotal > triggerBytes) {
                    val remaining = pruneOldestFilesLru(
                        roots = listOfNotNull(internalCache, externalCache),
                        startingBytes = currentTotal,
                        targetBytes = targetBytes
                    )

                    // Safety net: if protected journals or locked artifacts still push total > 16 MB,
                    // perform a clean reset through Coil & OkHttp APIs so total stays strictly capped.
                    if (remaining > HARD_MAX_CACHE_BYTES) {
                        NetworkModule.evictHttpCache()
                        val afterHttpClear = directorySizeBytes(internalCache) +
                            (externalCache?.let(::directorySizeBytes) ?: 0L)
                        if (afterHttpClear > HARD_MAX_CACHE_BYTES) {
                            FlixImageLoader.clearDiskCacheIfInitialized(appContext)
                        }
                    }
                }

                // 6. Clean up empty unowned subdirectories left behind after pruning
                removeEmptyUnownedDirs(internalCache, skipManaged = true)
                if (externalCache != null) {
                    removeEmptyUnownedDirs(externalCache, skipManaged = false)
                }
            }
        } finally {
            pruneMutex.unlock()
        }
    }

    /**
     * Returns a breakdown of both Cache (`cacheDir` + `externalCacheDir`) and
     * User Data (`filesDir` + `databases/`) for storage diagnostics and verification.
     */
    fun measureStorage(context: Context): StorageSnapshot {
        val appContext = context.applicationContext
        val internal = appContext.cacheDir
        val imageBytes = directorySizeBytes(File(internal, IMAGE_DISK_CACHE_DIR))
        val httpBytes = directorySizeBytes(File(internal, HTTP_DISK_CACHE_DIR))
        val totalInternal = directorySizeBytes(internal)
        val otherInternal = (totalInternal - imageBytes - httpBytes).coerceAtLeast(0L)
        val externalBytes = appContext.externalCacheDir?.let(::directorySizeBytes) ?: 0L
        val filesBytes = directorySizeBytes(appContext.filesDir)
        val dbDir = appContext.getDatabasePath("flix_vision_local.db").parentFile
        val databasesBytes = dbDir?.let(::directorySizeBytes) ?: 0L

        return StorageSnapshot(
            imageCacheBytes = imageBytes,
            httpCacheBytes = httpBytes,
            otherInternalCacheBytes = otherInternal,
            externalCacheBytes = externalBytes,
            filesDirBytes = filesBytes,
            databasesBytes = databasesBytes
        )
    }

    /**
     * Deletes the oldest files across [roots] ordered ascending by `lastModified()` until
     * total cache size is `<= targetBytes`.
     *
     * Unowned/external files and managed `DiskLruCache` entry files are pruned cleanly while
     * skipping active `journal*` files and `code_cache` to prevent runtime corruption.
     * When deleting a Coil/OkHttp `.0` or `.1` entry file, its paired sibling file is also
     * removed so half-entries never linger.
     */
    private fun pruneOldestFilesLru(
        roots: List<File>,
        startingBytes: Long,
        targetBytes: Long
    ): Long {
        val candidates = ArrayList<File>(128)
        for (root in roots) {
            if (!root.exists()) continue
            runCatching {
                root.walkTopDown()
                    .onEnter { dir -> dir.name != "code_cache" }
                    .onFail { _, _ -> }
                    .forEach { file ->
                        if (file.isFile && file.name !in protectedJournalNames) {
                            candidates.add(file)
                        }
                    }
            }
        }

        // Oldest files first (strict LRU by lastModified timestamp)
        candidates.sortBy { it.lastModified() }

        var remainingBytes = startingBytes
        for (file in candidates) {
            if (remainingBytes <= targetBytes) break
            if (!file.exists()) continue
            val len = file.length()
            if (runCatching { file.delete() }.getOrDefault(false)) {
                remainingBytes = (remainingBytes - len).coerceAtLeast(0L)

                // Delete paired DiskLruCache sibling (.0 metadata <-> .1 payload) to avoid orphans
                val sibling = findDiskLruSibling(file)
                if (sibling != null && sibling.exists()) {
                    val siblingLen = sibling.length()
                    if (runCatching { sibling.delete() }.getOrDefault(false)) {
                        remainingBytes = (remainingBytes - siblingLen).coerceAtLeast(0L)
                    }
                }
            }
        }
        return remainingBytes
    }

    private fun findDiskLruSibling(file: File): File? {
        val parent = file.parentFile ?: return null
        if (parent.name != IMAGE_DISK_CACHE_DIR && parent.name != HTTP_DISK_CACHE_DIR) return null
        val name = file.name
        return when {
            name.endsWith(".0") -> File(parent, name.dropLast(2) + ".1")
            name.endsWith(".1") -> File(parent, name.dropLast(2) + ".0")
            else -> null
        }
    }

    private fun pruneStaleTempFiles(root: File, nowMs: Long) {
        if (!root.exists()) return
        runCatching {
            root.walkTopDown()
                .onEnter { dir -> dir.name != "code_cache" }
                .onFail { _, _ -> }
                .forEach { file ->
                    if (file.isFile && file.name !in protectedJournalNames) {
                        val isTemp = file.name.endsWith(".tmp", ignoreCase = true) ||
                            file.name.endsWith(".temp", ignoreCase = true) ||
                            file.name.endsWith(".part", ignoreCase = true)
                        if (isTemp && nowMs - file.lastModified() > STALE_TEMP_AGE_MS) {
                            runCatching { file.delete() }
                        }
                    }
                }
        }
    }

    private fun removeEmptyUnownedDirs(root: File, skipManaged: Boolean) {
        val children = root.listFiles() ?: return
        for (child in children) {
            if (!child.isDirectory) continue
            if (skipManaged && child.name in managedCacheDirs) continue
            removeEmptyUnownedDirs(child, skipManaged = false)
            if (child.listFiles().isNullOrEmpty()) {
                runCatching { child.delete() }
            }
        }
    }

    private fun directorySizeBytes(dir: File): Long {
        if (!dir.exists()) return 0L
        if (dir.isFile) return dir.length()
        var total = 0L
        runCatching {
            dir.walkTopDown()
                .onFail { _, _ -> }
                .forEach { file ->
                    if (file.isFile) total += file.length()
                }
        }
        return total
    }

    private fun deleteRecursivelyQuietly(target: File) {
        if (!target.exists()) return
        runCatching { target.deleteRecursively() }
    }
}

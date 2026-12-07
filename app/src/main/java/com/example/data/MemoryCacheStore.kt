package com.example.data

import android.util.LruCache
import com.example.model.GenreItem
import com.example.model.MediaDetail
import com.example.model.PersonDetail
import com.example.model.SeasonDetail

/**
 * Bounded, thread-safe in-memory TTL cache supporting scalable discovery & detail browsing
 * without unbounded heap growth. Explicit feed/catalog refreshes bypass this cache.
 */
internal class MemoryCacheStore {

    private data class CacheEntry<T>(
        val value: T,
        val expiresAtMs: Long
    )

    private val detailCache = LruCache<String, CacheEntry<MediaDetail>>(32)
    private val seasonCache = LruCache<String, CacheEntry<SeasonDetail>>(48)
    private val personCache = LruCache<String, CacheEntry<PersonDetail>>(24)

    @Volatile
    private var cachedGenres: CacheEntry<List<GenreItem>>? = null

    fun getDetail(key: String): MediaDetail? = detailCache.getValid(key)

    fun putDetail(key: String, detail: MediaDetail) {
        detailCache.put(key, CacheEntry(detail, System.currentTimeMillis() + DETAIL_TTL_MS))
    }

    fun getSeason(key: String): SeasonDetail? = seasonCache.getValid(key)

    fun putSeason(key: String, season: SeasonDetail) {
        seasonCache.put(key, CacheEntry(season, System.currentTimeMillis() + SEASON_TTL_MS))
    }

    fun getPerson(key: String): PersonDetail? = personCache.getValid(key)

    fun putPerson(key: String, person: PersonDetail) {
        personCache.put(key, CacheEntry(person, System.currentTimeMillis() + PERSON_TTL_MS))
    }

    fun getGenres(): List<GenreItem>? {
        val entry = cachedGenres ?: return null
        return if (System.currentTimeMillis() <= entry.expiresAtMs) entry.value else null
    }

    fun putGenres(genres: List<GenreItem>) {
        cachedGenres = CacheEntry(genres, System.currentTimeMillis() + GENRE_TTL_MS)
    }

    fun clearAll() {
        detailCache.evictAll()
        seasonCache.evictAll()
        personCache.evictAll()
        cachedGenres = null
    }

    private fun <T> LruCache<String, CacheEntry<T>>.getValid(key: String): T? {
        val entry = get(key) ?: return null
        if (System.currentTimeMillis() > entry.expiresAtMs) {
            remove(key)
            return null
        }
        return entry.value
    }

    private companion object {
        const val DETAIL_TTL_MS = 5L * 60_000L
        const val SEASON_TTL_MS = 10L * 60_000L
        const val PERSON_TTL_MS = 10L * 60_000L
        const val GENRE_TTL_MS = 30L * 60_000L
    }
}

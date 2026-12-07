package com.example.data

import com.example.model.AppLanguage
import com.example.model.AppThemeOption
import com.example.model.ArchiveMovieItem
import com.example.model.FavoriteSortOption
import com.example.model.GenreCatalog
import com.example.model.GenreItem
import com.example.model.HomeFeedData
import com.example.model.HomeRowCategory
import com.example.model.MediaDetail
import com.example.model.MediaItem
import com.example.model.MediaRow
import com.example.model.MediaType
import com.example.model.MovieCatalogFilter
import com.example.model.PersonDetail
import com.example.model.PlayerLaunchArgs
import com.example.model.ProfileColorOption
import com.example.model.SearchTypeFilter
import com.example.model.SeasonDetail
import com.example.model.ServerResolutionKind
import com.example.model.StreamResolutionState
import com.example.model.StreamServer
import com.example.model.TvCatalogFilter
import com.example.model.UserPreferences
import com.example.model.UserProfile
import com.example.network.MissingTmdbApiKeyException
import com.example.network.NetworkModule
import com.example.network.StreamResolver
import com.example.network.TmdbApiService
import com.example.network.TmdbConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

data class PagedMediaResult(
    val items: List<MediaItem>,
    val page: Int,
    val totalPages: Int
)

class MovieRepository(
    private val apiProvider: () -> TmdbApiService,
    private val favoriteDao: FavoriteDao,
    private val watchProgressDao: WatchProgressDao,
    private val preferencesStore: PreferencesStore,
    private val streamResolverProvider: () -> StreamResolver = { NetworkModule.streamResolver }
) {
    private val api: TmdbApiService
        get() = apiProvider()

    private val streamResolver: StreamResolver
        get() = streamResolverProvider()

    private val cache = MemoryCacheStore()

    val preferencesFlow: Flow<UserPreferences> = preferencesStore.preferencesFlow

    val favoriteEntitiesFlow: Flow<List<FavoriteEntity>> = favoriteDao.observeAllFavorites()

    val favoriteKeysFlow: Flow<Set<String>> = favoriteDao.observeAllFavorites()
        .map { list -> list.mapTo(HashSet(list.size)) { it.uniqueKey } }
        .flowOn(Dispatchers.Default)
        .distinctUntilChanged()

    val recentlyWatchedFlow: Flow<List<MediaItem>> = watchProgressDao.observeAllProgress()
        .map { entries ->
            // Show most recent playback entry per unique movie/series
            entries.distinctBy { it.mediaKey }
                .take(20)
                .map { it.toMediaItem() }
        }
        .flowOn(Dispatchers.Default)
        .distinctUntilChanged()

    fun observeIsFavorite(mediaId: Int, mediaType: MediaType): Flow<Boolean> =
        favoriteDao.observeIsFavorite("${mediaType.apiValue}_$mediaId")

    fun observeProgressForMedia(mediaId: Int, mediaType: MediaType): Flow<List<WatchProgressEntity>> =
        watchProgressDao.observeProgressForMedia(WatchProgressEntity.mediaKeyFor(mediaId, mediaType))

    suspend fun getSavedProgress(
        mediaId: Int,
        mediaType: MediaType,
        seasonNumber: Int? = null,
        episodeNumber: Int? = null
    ): WatchProgressEntity? {
        val key = WatchProgressEntity.keyFor(mediaId, mediaType, seasonNumber, episodeNumber)
        return watchProgressDao.getProgress(key)
    }

    suspend fun toggleFavorite(item: MediaItem): Boolean {
        val exists = favoriteDao.isFavorite(item.uniqueKey)
        return if (exists) {
            favoriteDao.deleteByKey(item.uniqueKey)
            false
        } else {
            val nextOrder = favoriteDao.getNextSortOrder()
            favoriteDao.upsertFavorite(
                FavoriteEntity(
                    uniqueKey = item.uniqueKey,
                    mediaId = item.id,
                    mediaType = item.mediaType.apiValue,
                    title = item.title,
                    posterUrl = item.posterUrl,
                    backdropUrl = item.backdropUrl,
                    releaseYear = item.releaseYear,
                    rating = item.rating,
                    addedAt = System.currentTimeMillis(),
                    sortOrder = nextOrder
                )
            )
            true
        }
    }

    suspend fun reorderFavorites(orderedUniqueKeys: List<String>) {
        favoriteDao.updateSortOrders(orderedUniqueKeys)
    }

    suspend fun saveWatchProgress(
        mediaId: Int,
        mediaType: MediaType,
        title: String,
        posterUrl: String?,
        backdropUrl: String?,
        releaseYear: String,
        rating: Double,
        positionMs: Long,
        durationMs: Long,
        serverId: String,
        seasonNumber: Int? = null,
        episodeNumber: Int? = null,
        episodeTitle: String? = null
    ) {
        val entity = WatchProgressEntity(
            progressKey = WatchProgressEntity.keyFor(mediaId, mediaType, seasonNumber, episodeNumber),
            mediaKey = WatchProgressEntity.mediaKeyFor(mediaId, mediaType),
            mediaId = mediaId,
            mediaType = mediaType.apiValue,
            title = title,
            posterUrl = posterUrl,
            backdropUrl = backdropUrl,
            releaseYear = releaseYear,
            rating = rating,
            seasonNumber = seasonNumber,
            episodeNumber = episodeNumber,
            episodeTitle = episodeTitle,
            positionMs = positionMs.coerceAtLeast(0L),
            durationMs = durationMs.coerceAtLeast(0L),
            serverId = serverId,
            updatedAt = System.currentTimeMillis()
        )
        watchProgressDao.upsertProgress(entity)
    }

    suspend fun clearWatchHistory() = watchProgressDao.clearAll()

    suspend fun clearFavorites() = favoriteDao.clearAll()

    suspend fun setLanguage(language: AppLanguage) = preferencesStore.setLanguage(language)
    suspend fun setAppTheme(theme: AppThemeOption) = preferencesStore.setAppTheme(theme)
    suspend fun setImmersiveMode(enabled: Boolean) = preferencesStore.setImmersiveMode(enabled)
    suspend fun setProfileName(name: String) = preferencesStore.setProfileName(name)
    suspend fun setProfileColor(color: ProfileColorOption) = preferencesStore.setProfileColor(color)
    suspend fun updateProfile(profileId: String, name: String, color: ProfileColorOption) =
        preferencesStore.updateProfile(profileId, name, color)
    suspend fun addProfile(name: String, color: ProfileColorOption): UserProfile =
        preferencesStore.addProfile(name, color)
    suspend fun switchProfile(profileId: String) = preferencesStore.switchProfile(profileId)
    suspend fun deleteProfile(profileId: String): Boolean = preferencesStore.deleteProfile(profileId)
    suspend fun setDefaultServerId(serverId: String) = preferencesStore.setDefaultServerId(serverId)
    suspend fun setAutoPlayNextEpisode(enabled: Boolean) = preferencesStore.setAutoPlayNextEpisode(enabled)
    suspend fun setGlobalSearchEnabled(enabled: Boolean) = preferencesStore.setGlobalSearchEnabled(enabled)
    suspend fun setFavoriteSortOption(option: FavoriteSortOption) = preferencesStore.setFavoriteSortOption(option)

    suspend fun exportBackupJson(): Pair<String, BackupSummary> = withContext(Dispatchers.IO) {
        val prefs = preferencesStore.preferencesFlow.first()
        val favorites = favoriteDao.getAllFavoritesOnce()
        val progress = watchProgressDao.getAllProgressOnce()
        val json = BackupSerializer.encode(prefs, favorites, progress)
        json to BackupSummary(
            favoritesCount = favorites.size,
            historyCount = progress.size,
            profilesCount = prefs.profiles.size
        )
    }

    suspend fun restoreBackupJson(json: String): BackupSummary = withContext(Dispatchers.IO) {
        val payload = BackupSerializer.decode(json)
        val restoredPrefs = BackupSerializer.toDomainPreferences(payload.preferences)
        val restoredFavs = payload.favorites.map(BackupSerializer::toFavoriteEntity)
        val restoredProgress = payload.watchProgress.map(BackupSerializer::toWatchProgressEntity)

        preferencesStore.restoreAll(restoredPrefs)
        if (restoredFavs.isNotEmpty()) {
            favoriteDao.upsertFavorites(restoredFavs)
        }
        if (restoredProgress.isNotEmpty()) {
            watchProgressDao.upsertProgressList(restoredProgress)
        }
        BackupSummary(
            favoritesCount = restoredFavs.size,
            historyCount = restoredProgress.size,
            profilesCount = restoredPrefs.profiles.size.coerceAtLeast(1)
        )
    }

    private fun requireApiKey() {
        if (!TmdbConfig.isApiKeyConfigured) {
            throw MissingTmdbApiKeyException()
        }
    }

    /**
     * Fetches the full Home screen feed matching every carousel from the reference screenshots.
     * Primary rows propagate auth/network failures; secondary network carousels degrade gracefully.
     */
    suspend fun fetchHomeFeed(language: AppLanguage): HomeFeedData = withContext(Dispatchers.IO) {
        coroutineScope {
            requireApiKey()
            // TMDB has sparse Kurdish (ku-IQ) metadata, so use en-US for catalog discovery
            val apiLang = "en-US"

        val trendingDeferred = async { api.getTrendingAll(language = apiLang, page = 1) }
        val popularMoviesDeferred = async { api.getPopularMovies(language = apiLang, page = 1) }
        val popularTvDeferred = async { api.getPopularTvShows(language = apiLang, page = 1) }
        val nowPlayingDeferred = async { runCatching { api.getNowPlayingMovies(language = apiLang, page = 1) }.getOrNull() }
        val topRatedMoviesDeferred = async { runCatching { api.getTopRatedMovies(language = apiLang, page = 1) }.getOrNull() }
        val animeDeferred = async {
            runCatching {
                api.discoverTvShows(
                    language = apiLang,
                    withGenres = "16",
                    withOriginalLanguage = "ja"
                )
            }.getOrNull()
        }
        val netflixDeferred = async {
            runCatching { api.discoverTvShows(language = apiLang, withNetworks = TmdbConfig.NETWORK_NETFLIX) }.getOrNull()
        }
        val amazonDeferred = async {
            runCatching { api.discoverTvShows(language = apiLang, withNetworks = TmdbConfig.NETWORK_AMAZON) }.getOrNull()
        }
        val disneyDeferred = async {
            runCatching { api.discoverTvShows(language = apiLang, withNetworks = TmdbConfig.NETWORK_DISNEY_PLUS) }.getOrNull()
        }
        val huluDeferred = async {
            runCatching { api.discoverTvShows(language = apiLang, withNetworks = TmdbConfig.NETWORK_HULU) }.getOrNull()
        }
        val appleDeferred = async {
            runCatching { api.discoverTvShows(language = apiLang, withNetworks = TmdbConfig.NETWORK_APPLE_TV) }.getOrNull()
        }
        val hboDeferred = async {
            runCatching { api.discoverTvShows(language = apiLang, withNetworks = TmdbConfig.NETWORK_HBO) }.getOrNull()
        }

        val trending = trendingDeferred.await().results.mapNotNull { TmdbMapper.mapMediaDto(it) }
        val popularMovies = popularMoviesDeferred.await().results.mapNotNull { TmdbMapper.mapMediaDto(it, MediaType.MOVIE) }
        val popularTv = popularTvDeferred.await().results.mapNotNull { TmdbMapper.mapMediaDto(it, MediaType.TV) }

        val heroCandidates = (trending.filter { it.backdropUrl != null } + popularMovies.filter { it.backdropUrl != null })
            .distinctBy { it.uniqueKey }
            .take(5)
            .ifEmpty { trending.take(5) }

        val rows = buildList {
            if (trending.isNotEmpty()) add(MediaRow(HomeRowCategory.TRENDING, trending))
            if (popularMovies.isNotEmpty()) add(MediaRow(HomeRowCategory.POPULAR_MOVIES, popularMovies))
            if (popularTv.isNotEmpty()) add(MediaRow(HomeRowCategory.POPULAR_TV, popularTv))

            nowPlayingDeferred.await()?.results?.mapNotNull { TmdbMapper.mapMediaDto(it, MediaType.MOVIE) }
                ?.takeIf { it.isNotEmpty() }
                ?.let { add(MediaRow(HomeRowCategory.NOW_PLAYING, it)) }

            topRatedMoviesDeferred.await()?.results?.mapNotNull { TmdbMapper.mapMediaDto(it, MediaType.MOVIE) }
                ?.takeIf { it.isNotEmpty() }
                ?.let { add(MediaRow(HomeRowCategory.TOP_RATED_MOVIES, it)) }

            animeDeferred.await()?.results?.mapNotNull { TmdbMapper.mapMediaDto(it, MediaType.TV) }
                ?.takeIf { it.isNotEmpty() }
                ?.let { add(MediaRow(HomeRowCategory.POPULAR_ANIME, it)) }

            netflixDeferred.await()?.results?.mapNotNull { TmdbMapper.mapMediaDto(it, MediaType.TV) }
                ?.takeIf { it.isNotEmpty() }
                ?.let { add(MediaRow(HomeRowCategory.NETFLIX, it)) }

            amazonDeferred.await()?.results?.mapNotNull { TmdbMapper.mapMediaDto(it, MediaType.TV) }
                ?.takeIf { it.isNotEmpty() }
                ?.let { add(MediaRow(HomeRowCategory.AMAZON, it)) }

            disneyDeferred.await()?.results?.mapNotNull { TmdbMapper.mapMediaDto(it, MediaType.TV) }
                ?.takeIf { it.isNotEmpty() }
                ?.let { add(MediaRow(HomeRowCategory.DISNEY_PLUS, it)) }

            huluDeferred.await()?.results?.mapNotNull { TmdbMapper.mapMediaDto(it, MediaType.TV) }
                ?.takeIf { it.isNotEmpty() }
                ?.let { add(MediaRow(HomeRowCategory.HULU, it)) }

            appleDeferred.await()?.results?.mapNotNull { TmdbMapper.mapMediaDto(it, MediaType.TV) }
                ?.takeIf { it.isNotEmpty() }
                ?.let { add(MediaRow(HomeRowCategory.APPLE_TV, it)) }

            hboDeferred.await()?.results?.mapNotNull { TmdbMapper.mapMediaDto(it, MediaType.TV) }
                ?.takeIf { it.isNotEmpty() }
                ?.let { add(MediaRow(HomeRowCategory.HBO, it)) }
        }

            HomeFeedData(heroItems = heroCandidates, rows = rows)
        }
    }

    suspend fun fetchMoviesCatalog(filter: MovieCatalogFilter, page: Int): PagedMediaResult =
        withContext(Dispatchers.IO) {
            requireApiKey()
            val response = when (filter) {
                MovieCatalogFilter.POPULAR -> api.getPopularMovies(page = page)
                MovieCatalogFilter.NOW_PLAYING -> api.getNowPlayingMovies(page = page)
                MovieCatalogFilter.TOP_RATED -> api.getTopRatedMovies(page = page)
                MovieCatalogFilter.UPCOMING -> api.getUpcomingMovies(page = page)
            }
            PagedMediaResult(
                items = response.results.mapNotNull { TmdbMapper.mapMediaDto(it, MediaType.MOVIE) },
                page = response.page,
                totalPages = response.totalPages
            )
        }

    suspend fun fetchTvCatalog(filter: TvCatalogFilter, page: Int): PagedMediaResult =
        withContext(Dispatchers.IO) {
            requireApiKey()
            val response = when (filter) {
                TvCatalogFilter.POPULAR -> api.getPopularTvShows(page = page)
                TvCatalogFilter.TOP_RATED -> api.getTopRatedTvShows(page = page)
                TvCatalogFilter.ON_THE_AIR -> api.getOnTheAirTvShows(page = page)
            }
            PagedMediaResult(
                items = response.results.mapNotNull { TmdbMapper.mapMediaDto(it, MediaType.TV) },
                page = response.page,
                totalPages = response.totalPages
            )
        }

    suspend fun fetchGenres(forceRefresh: Boolean = false): List<GenreItem> =
        withContext(Dispatchers.IO) {
            if (!TmdbConfig.isApiKeyConfigured) return@withContext GenreCatalog.canonicalGenres
            if (!forceRefresh) {
                cache.getGenres()?.let { return@withContext it }
            }
            coroutineScope {
                val movieDeferred = async {
                    runCatching { api.getMovieGenres("en-US").genres }.getOrDefault(emptyList())
                }
                val tvDeferred = async {
                    runCatching { api.getTvGenres("en-US").genres }.getOrDefault(emptyList())
                }
                TmdbMapper.mergeGenreLists(movieDeferred.await(), tvDeferred.await()).also { merged ->
                    if (merged.isNotEmpty()) cache.putGenres(merged)
                }
            }
        }

    suspend fun searchMedia(
        query: String,
        typeFilter: SearchTypeFilter,
        globalSearch: Boolean,
        page: Int
    ): PagedMediaResult = withContext(Dispatchers.IO) {
        requireApiKey()
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@withContext PagedMediaResult(emptyList(), 1, 1)

        val lang = if (globalSearch) "en" else "en-US"
        val response = when (typeFilter) {
            SearchTypeFilter.ALL -> api.searchMulti(query = trimmed, language = lang, page = page)
            SearchTypeFilter.MOVIE -> api.searchMovies(query = trimmed, language = lang, page = page)
            SearchTypeFilter.TV -> api.searchTvShows(query = trimmed, language = lang, page = page)
        }
        val forced = when (typeFilter) {
            SearchTypeFilter.MOVIE -> MediaType.MOVIE
            SearchTypeFilter.TV -> MediaType.TV
            SearchTypeFilter.ALL -> null
        }
        PagedMediaResult(
            items = response.results.mapNotNull { TmdbMapper.mapMediaDto(it, forced) },
            page = response.page,
            totalPages = response.totalPages
        )
    }

    suspend fun discoverByGenre(
        genre: GenreItem,
        typeFilter: SearchTypeFilter,
        page: Int
    ): PagedMediaResult = withContext(Dispatchers.IO) {
        coroutineScope {
            requireApiKey()
            val fetchMovie = genre.movieGenreId != null &&
                (typeFilter == SearchTypeFilter.ALL || typeFilter == SearchTypeFilter.MOVIE)
            val fetchTv = genre.tvGenreId != null &&
                (typeFilter == SearchTypeFilter.ALL || typeFilter == SearchTypeFilter.TV)

            val movieDef = if (fetchMovie) {
                async {
                    api.discoverMovies(
                        page = page,
                        withGenres = genre.movieGenreId.toString()
                    )
                }
            } else null

            val tvDef = if (fetchTv) {
                async {
                    api.discoverTvShows(
                        page = page,
                        withGenres = genre.tvGenreId.toString()
                    )
                }
            } else null

            val movieResp = movieDef?.await()
            val tvResp = tvDef?.await()

            val movies = movieResp?.results?.mapNotNull { TmdbMapper.mapMediaDto(it, MediaType.MOVIE) }.orEmpty()
            val tvShows = tvResp?.results?.mapNotNull { TmdbMapper.mapMediaDto(it, MediaType.TV) }.orEmpty()

            // Interleave movies and TV shows smoothly when showing both
            val merged = buildList(movies.size + tvShows.size) {
                val maxSize = maxOf(movies.size, tvShows.size)
                for (i in 0 until maxSize) {
                    if (i < movies.size) add(movies[i])
                    if (i < tvShows.size) add(tvShows[i])
                }
            }.distinctBy { it.uniqueKey }

            val maxPages = maxOf(movieResp?.totalPages ?: 1, tvResp?.totalPages ?: 1)
            PagedMediaResult(items = merged, page = page, totalPages = maxPages)
        }
    }

    suspend fun fetchMediaDetail(
        mediaId: Int,
        mediaType: MediaType,
        language: AppLanguage,
        forceRefresh: Boolean = false
    ): MediaDetail = withContext(Dispatchers.IO) {
        val cacheKey = "${mediaType.apiValue}_${mediaId}_${language.tmdbLanguage}"
        if (!forceRefresh) {
            cache.getDetail(cacheKey)?.let { return@withContext it }
        }
        coroutineScope {
            requireApiKey()
            val detail = if (mediaType == MediaType.MOVIE) {
                if (language == AppLanguage.KURDISH_SORANI) {
                    val kuDef = async {
                        runCatching { api.getMovieDetail(mediaId, language = language.tmdbLanguage) }.getOrNull()
                    }
                    val enDef = async { api.getMovieDetail(mediaId, language = "en-US") }
                    val en = enDef.await()
                    val ku = kuDef.await()
                    if (ku != null) TmdbMapper.mapMovieDetail(ku, fallbackEnglish = en)
                    else TmdbMapper.mapMovieDetail(en)
                } else {
                    TmdbMapper.mapMovieDetail(api.getMovieDetail(mediaId, language = "en-US"))
                }
            } else {
                if (language == AppLanguage.KURDISH_SORANI) {
                    val kuDef = async {
                        runCatching { api.getTvDetail(mediaId, language = language.tmdbLanguage) }.getOrNull()
                    }
                    val enDef = async { api.getTvDetail(mediaId, language = "en-US") }
                    val en = enDef.await()
                    val ku = kuDef.await()
                    if (ku != null) TmdbMapper.mapTvDetail(ku, fallbackEnglish = en)
                    else TmdbMapper.mapTvDetail(en)
                } else {
                    TmdbMapper.mapTvDetail(api.getTvDetail(mediaId, language = "en-US"))
                }
            }
            cache.putDetail(cacheKey, detail)
            detail
        }
    }

    suspend fun fetchSeasonDetail(
        tvId: Int,
        seasonNumber: Int,
        language: AppLanguage,
        forceRefresh: Boolean = false
    ): SeasonDetail = withContext(Dispatchers.IO) {
        val cacheKey = "${tvId}_s${seasonNumber}_${language.tmdbLanguage}"
        if (!forceRefresh) {
            cache.getSeason(cacheKey)?.let { return@withContext it }
        }
        coroutineScope {
            requireApiKey()
            val season = if (language == AppLanguage.KURDISH_SORANI) {
                val kuDef = async {
                    runCatching { api.getTvSeasonDetail(tvId, seasonNumber, language.tmdbLanguage) }.getOrNull()
                }
                val enDef = async { api.getTvSeasonDetail(tvId, seasonNumber, "en-US") }
                val en = enDef.await()
                val ku = kuDef.await()
                if (ku != null) TmdbMapper.mapSeasonDetail(ku, fallbackEnglish = en)
                else TmdbMapper.mapSeasonDetail(en)
            } else {
                TmdbMapper.mapSeasonDetail(api.getTvSeasonDetail(tvId, seasonNumber, "en-US"))
            }
            cache.putSeason(cacheKey, season)
            season
        }
    }

    suspend fun fetchPersonDetail(
        personId: Int,
        language: AppLanguage,
        forceRefresh: Boolean = false
    ): PersonDetail = withContext(Dispatchers.IO) {
        val cacheKey = "${personId}_${language.tmdbLanguage}"
        if (!forceRefresh) {
            cache.getPerson(cacheKey)?.let { return@withContext it }
        }
        coroutineScope {
            requireApiKey()
            val person = if (language == AppLanguage.KURDISH_SORANI) {
                val kuDef = async {
                    runCatching { api.getPersonDetail(personId, language.tmdbLanguage) }.getOrNull()
                }
                val enDef = async { api.getPersonDetail(personId, "en-US") }
                val en = enDef.await()
                val ku = kuDef.await()
                if (ku != null) TmdbMapper.mapPersonDetail(ku, fallbackEnglish = en)
                else TmdbMapper.mapPersonDetail(en)
            } else {
                TmdbMapper.mapPersonDetail(api.getPersonDetail(personId, "en-US"))
            }
            cache.putPerson(cacheKey, person)
            person
        }
    }

    /**
     * Fetches free public-domain feature films from Internet Archive (`collection:feature_films`).
     */
    suspend fun fetchFreeArchiveMovies(
        page: Int = 1,
        rows: Int = 10
    ): List<ArchiveMovieItem> = streamResolver.getFreeMovies(page = page, rows = rows)

    /**
     * Looks up a direct playable `.mp4` URL for a specific Internet Archive item identifier.
     */
    suspend fun fetchArchiveDirectMp4Url(
        identifier: String,
        preferLowBandwidth: Boolean = false
    ): String? = streamResolver.getMovieStreamUrl(identifier, preferLowBandwidth)

    /**
     * Resolves a real, title-specific playback source for [args] on [server], combining:
     * 1. Cached or live TMDB detail (`videos` + `watch/providers`) for official trailers & legal sources.
     * 2. Internet Archive public-domain MP4 search & `/metadata/{identifier}` lookup.
     *
     * Runs strictly on [Dispatchers.IO] and never substitutes unrelated hardcoded demo videos.
     */
    suspend fun resolvePlaybackStream(
        args: PlayerLaunchArgs,
        server: StreamServer,
        language: AppLanguage,
        forceRefresh: Boolean = false
    ): StreamResolutionState = withContext(Dispatchers.IO) {
        coroutineScope {
            val detailCacheKey = "${args.mediaType.apiValue}_${args.mediaId}_${language.tmdbLanguage}"
            val cachedDetail = if (!forceRefresh) cache.getDetail(detailCacheKey) else null

            if (cachedDetail != null) {
                val enrichedArgs = if (args.originalTitle.isBlank() && cachedDetail.originalTitle.isNotBlank()) {
                    args.copy(originalTitle = cachedDetail.originalTitle)
                } else args
                return@coroutineScope streamResolver.resolveStream(
                    args = enrichedArgs,
                    server = server,
                    trailer = cachedDetail.primaryTrailer,
                    watchProviders = cachedDetail.watchProviders,
                    forceRefresh = forceRefresh
                )
            }

            // Launch TMDB detail fetch (`videos,watch/providers`) when API key is configured
            val detailDeferred = async {
                if (!TmdbConfig.isApiKeyConfigured || args.mediaId <= 0) return@async null
                try {
                    fetchMediaDetail(
                        mediaId = args.mediaId,
                        mediaType = args.mediaType,
                        language = language,
                        forceRefresh = forceRefresh
                    )
                } catch (ce: CancellationException) {
                    throw ce
                } catch (_: Throwable) {
                    null
                }
            }

            if (server.resolutionKind == ServerResolutionKind.TMDB_OFFICIAL_SOURCES) {
                val detail = detailDeferred.await()
                return@coroutineScope streamResolver.resolveStream(
                    args = args,
                    server = server,
                    trailer = detail?.primaryTrailer,
                    watchProviders = detail?.watchProviders,
                    forceRefresh = forceRefresh
                )
            }

            // Resolve Internet Archive in parallel with TMDB metadata to minimize startup latency
            val archiveDeferred = async {
                streamResolver.resolveStream(
                    args = args,
                    server = server,
                    trailer = null,
                    watchProviders = null,
                    forceRefresh = forceRefresh
                )
            }

            val detail = detailDeferred.await()
            val primaryResult = archiveDeferred.await()
            val trailer = detail?.primaryTrailer
            val providers = detail?.watchProviders

            // If primary lookup missed and TMDB gave a distinct originalTitle (e.g. non-English title),
            // retry once with the enriched original title.
            val finalResult = if (
                primaryResult is StreamResolutionState.Unavailable &&
                detail != null &&
                detail.originalTitle.isNotBlank() &&
                !detail.originalTitle.equals(args.title, ignoreCase = true) &&
                !detail.originalTitle.equals(args.originalTitle, ignoreCase = true)
            ) {
                streamResolver.resolveStream(
                    args = args.copy(originalTitle = detail.originalTitle),
                    server = server,
                    trailer = trailer,
                    watchProviders = providers,
                    forceRefresh = forceRefresh
                )
            } else {
                primaryResult
            }

            when (finalResult) {
                is StreamResolutionState.Ready -> finalResult.copy(
                    stream = finalResult.stream.copy(
                        trailer = finalResult.stream.trailer ?: trailer,
                        watchProviders = finalResult.stream.watchProviders ?: providers
                    )
                )
                is StreamResolutionState.Unavailable -> finalResult.copy(
                    trailer = finalResult.trailer ?: trailer,
                    watchProviders = finalResult.watchProviders ?: providers
                )
                StreamResolutionState.Resolving -> finalResult
            }
        }
    }
}

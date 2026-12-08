package com.example.viewmodel

import android.content.Context
import android.os.SystemClock
import androidx.compose.runtime.Stable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.BackupSummary
import com.example.data.FavoriteEntity
import com.example.data.FlixDatabase
import com.example.data.MovieRepository
import com.example.data.PreferencesStore
import com.example.model.AppLanguage
import com.example.model.AppThemeOption
import com.example.model.CatalogUiState
import com.example.model.DefaultStreamServers
import com.example.model.DetailUiState
import com.example.model.FavoriteSortOption
import com.example.model.GenreItem
import com.example.model.HomeUiState
import com.example.model.MediaItem
import com.example.model.MediaType
import com.example.model.MovieCatalogFilter
import com.example.model.PersonUiState
import com.example.model.PlayerLaunchArgs
import com.example.model.PlayerUiState
import com.example.model.ProfileColorOption
import com.example.model.SearchTypeFilter
import com.example.model.SearchUiState
import com.example.model.SeasonDetail
import com.example.model.StreamResolutionState
import com.example.model.StreamServer
import com.example.model.TvCatalogFilter
import com.example.model.UiState
import com.example.model.UserPreferences
import com.example.model.WatchlistUiState
import com.example.network.NetworkModule
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val MIN_TAB_REFRESH_OVERLAY_MS = 550L

private suspend fun ensureMinOverlayDuration(
    startedAtMs: Long,
    minDurationMs: Long = MIN_TAB_REFRESH_OVERLAY_MS
) {
    val elapsed = SystemClock.elapsedRealtime() - startedAtMs
    val remaining = minDurationMs - elapsed
    if (remaining > 0L) {
        delay(remaining)
    }
}

@Stable
class FlixAppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val database by lazy { FlixDatabase.getInstance(appContext) }
    private val preferencesStore by lazy { PreferencesStore(appContext) }
    val repository: MovieRepository by lazy {
        NetworkModule.init(appContext)
        MovieRepository(
            apiProvider = { NetworkModule.tmdbApiService },
            favoriteDao = database.favoriteDao(),
            watchProgressDao = database.watchProgressDao(),
            preferencesStore = preferencesStore,
            streamResolverProvider = { NetworkModule.streamResolver }
        )
    }
}

inline fun <reified VM : ViewModel> viewModelFactory(crossinline creator: () -> VM): ViewModelProvider.Factory =
    object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = creator() as T
    }

class AppSettingsViewModel(private val repository: MovieRepository) : ViewModel() {
    val preferences: StateFlow<UserPreferences> = repository.preferencesFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = UserPreferences()
    )

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch { repository.setLanguage(language) }
    }

    fun setAppTheme(theme: AppThemeOption) {
        viewModelScope.launch { repository.setAppTheme(theme) }
    }

    fun setImmersiveMode(enabled: Boolean) {
        viewModelScope.launch { repository.setImmersiveMode(enabled) }
    }

    fun setProfileName(name: String) {
        viewModelScope.launch { repository.setProfileName(name) }
    }

    fun setProfileColor(color: ProfileColorOption) {
        viewModelScope.launch { repository.setProfileColor(color) }
    }

    fun updateProfile(profileId: String, name: String, color: ProfileColorOption) {
        viewModelScope.launch { repository.updateProfile(profileId, name, color) }
    }

    fun addProfile(name: String, color: ProfileColorOption) {
        viewModelScope.launch { repository.addProfile(name, color) }
    }

    fun switchProfile(profileId: String) {
        viewModelScope.launch { repository.switchProfile(profileId) }
    }

    fun deleteProfile(profileId: String) {
        viewModelScope.launch { repository.deleteProfile(profileId) }
    }

    suspend fun exportBackupJson(): Pair<String, BackupSummary> =
        repository.exportBackupJson()

    suspend fun restoreBackupJson(json: String): BackupSummary =
        repository.restoreBackupJson(json)

    fun setDefaultServer(server: StreamServer) {
        viewModelScope.launch { repository.setDefaultServerId(server.id) }
    }

    fun setAutoPlayNext(enabled: Boolean) {
        viewModelScope.launch { repository.setAutoPlayNextEpisode(enabled) }
    }

    fun clearWatchHistory() {
        viewModelScope.launch { repository.clearWatchHistory() }
    }

    fun clearFavorites() {
        viewModelScope.launch { repository.clearFavorites() }
    }
}

class HomeViewModel(private val repository: MovieRepository) : ViewModel() {
    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    @Volatile
    private var cachedLanguage: AppLanguage = AppLanguage.ENGLISH
    private var feedJob: Job? = null
    private var lastHandledRefreshSignal: Int = 0

    init {
        viewModelScope.launch {
            repository.preferencesFlow
                .map { it.language }
                .distinctUntilChanged()
                .collect { lang ->
                    cachedLanguage = lang
                }
        }
        observeLocalLists()
        loadFeed(isRefresh = false, showCenteredRing = true)
    }

    private data class HomeLocalLists(
        val recent: List<MediaItem>,
        val favMovies: List<MediaItem>,
        val favTv: List<MediaItem>,
        val favKeys: Set<String>
    )

    private fun observeLocalLists() {
        viewModelScope.launch {
            combine(
                repository.recentlyWatchedFlow,
                repository.favoriteEntitiesFlow
            ) { recent, favorites ->
                val favMovies = ArrayList<MediaItem>()
                val favTv = ArrayList<MediaItem>()
                val favKeys = HashSet<String>(favorites.size)
                favorites.forEach { entity ->
                    favKeys.add(entity.uniqueKey)
                    if (entity.mediaType == MediaType.MOVIE.apiValue) {
                        favMovies.add(entity.toMediaItem())
                    } else {
                        favTv.add(entity.toMediaItem())
                    }
                }
                HomeLocalLists(recent, favMovies, favTv, favKeys)
            }
                .flowOn(Dispatchers.Default)
                .distinctUntilChanged()
                .collect { local ->
                    _uiState.update {
                        it.copy(
                            recentlyWatched = local.recent,
                            favoriteMovies = local.favMovies,
                            favoriteTvShows = local.favTv,
                            favoriteKeys = local.favKeys
                        )
                    }
                }
        }
    }

    fun consumeRefreshSignal(signal: Int): Boolean {
        if (signal <= 0 || signal == lastHandledRefreshSignal) return false
        lastHandledRefreshSignal = signal
        return true
    }

    fun loadFeed(isRefresh: Boolean = false, showCenteredRing: Boolean = false) {
        feedJob?.cancel()
        val hadSuccess = _uiState.value.feedState is UiState.Success
        val useBlackLoadingState = showCenteredRing || !hadSuccess
        val startedAtMs = SystemClock.elapsedRealtime()

        _uiState.update { state ->
            if (useBlackLoadingState) {
                state.copy(
                    feedState = UiState.Loading,
                    isRefreshing = false,
                    showRefreshRing = true
                )
            } else if (isRefresh && state.feedState is UiState.Success) {
                state.copy(
                    isRefreshing = true,
                    showRefreshRing = false
                )
            } else {
                state.copy(
                    feedState = UiState.Loading,
                    isRefreshing = false,
                    showRefreshRing = false
                )
            }
        }

        feedJob = viewModelScope.launch {
            try {
                val data = withContext(Dispatchers.IO) {
                    repository.fetchHomeFeed(cachedLanguage)
                }
                if (useBlackLoadingState) {
                    ensureMinOverlayDuration(startedAtMs)
                }
                _uiState.update {
                    it.copy(
                        feedState = UiState.Success(data),
                        isRefreshing = false,
                        showRefreshRing = false
                    )
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                if (useBlackLoadingState) {
                    ensureMinOverlayDuration(startedAtMs)
                }
                _uiState.update { state ->
                    if (isRefresh && state.feedState is UiState.Success) {
                        state.copy(isRefreshing = false, showRefreshRing = false)
                    } else {
                        state.copy(
                            feedState = UiState.Error(NetworkModule.mapThrowable(t)),
                            isRefreshing = false,
                            showRefreshRing = false
                        )
                    }
                }
            }
        }
    }
}

class CatalogViewModel(
    private val mediaType: MediaType,
    private val repository: MovieRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(CatalogUiState())
    val uiState: StateFlow<CatalogUiState> = _uiState.asStateFlow()

    private var fetchJob: Job? = null
    private var lastHandledRefreshSignal: Int = 0

    fun consumeRefreshSignal(signal: Int): Boolean {
        if (signal <= 0 || signal == lastHandledRefreshSignal) return false
        lastHandledRefreshSignal = signal
        return true
    }

    init {
        viewModelScope.launch {
            repository.favoriteKeysFlow.distinctUntilChanged().collect { keys ->
                _uiState.update { it.copy(favoriteKeys = keys) }
            }
        }
    }

    fun ensureLoaded() {
        val current = _uiState.value
        if (current.items.isEmpty() && !current.isRefreshing && !current.isLoadingInitial && fetchJob?.isActive != true) {
            refreshWithIndicator()
        }
    }

    fun selectMovieFilter(filter: MovieCatalogFilter) {
        if (_uiState.value.movieFilter == filter && _uiState.value.items.isNotEmpty()) return
        _uiState.update { it.copy(movieFilter = filter) }
        loadInitial()
    }

    fun selectTvFilter(filter: TvCatalogFilter) {
        if (_uiState.value.tvFilter == filter && _uiState.value.items.isNotEmpty()) return
        _uiState.update { it.copy(tvFilter = filter) }
        loadInitial()
    }

    fun loadInitial() {
        fetchJob?.cancel()
        val startedAtMs = SystemClock.elapsedRealtime()
        val activeMovieFilter = _uiState.value.movieFilter
        val activeTvFilter = _uiState.value.tvFilter
        _uiState.update {
            it.copy(
                items = emptyList(),
                isLoadingInitial = true,
                isRefreshing = true,
                isLoadingMore = false,
                currentPage = 0,
                totalPages = 1,
                error = null
            )
        }
        fetchJob = viewModelScope.launch {
            try {
                val pageResult = withContext(Dispatchers.IO) {
                    fetchPageForFilter(1, activeMovieFilter, activeTvFilter)
                }
                ensureMinOverlayDuration(startedAtMs)
                _uiState.update {
                    it.copy(
                        items = pageResult.items,
                        isLoadingInitial = false,
                        isRefreshing = false,
                        currentPage = pageResult.page,
                        totalPages = pageResult.totalPages,
                        error = null
                    )
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                ensureMinOverlayDuration(startedAtMs)
                _uiState.update {
                    it.copy(
                        isLoadingInitial = false,
                        isRefreshing = false,
                        error = NetworkModule.mapThrowable(t)
                    )
                }
            }
        }
    }

    fun refreshWithIndicator() {
        fetchJob?.cancel()
        val startedAtMs = SystemClock.elapsedRealtime()
        val activeMovieFilter = _uiState.value.movieFilter
        val activeTvFilter = _uiState.value.tvFilter
        _uiState.update {
            it.copy(
                isLoadingInitial = true,
                isRefreshing = true,
                isLoadingMore = false,
                error = null
            )
        }
        fetchJob = viewModelScope.launch {
            try {
                val pageResult = withContext(Dispatchers.IO) {
                    fetchPageForFilter(1, activeMovieFilter, activeTvFilter)
                }
                ensureMinOverlayDuration(startedAtMs)
                _uiState.update {
                    it.copy(
                        items = pageResult.items,
                        isLoadingInitial = false,
                        isRefreshing = false,
                        currentPage = pageResult.page,
                        totalPages = pageResult.totalPages,
                        error = null
                    )
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                ensureMinOverlayDuration(startedAtMs)
                _uiState.update { state ->
                    if (state.items.isNotEmpty()) {
                        state.copy(isLoadingInitial = false, isRefreshing = false)
                    } else {
                        state.copy(
                            isLoadingInitial = false,
                            isRefreshing = false,
                            error = NetworkModule.mapThrowable(t)
                        )
                    }
                }
            }
        }
    }

    fun loadNextPage() {
        val current = _uiState.value
        if (current.isLoadingInitial || current.isRefreshing || current.isLoadingMore || current.currentPage >= current.totalPages) return
        val nextPage = current.currentPage + 1
        val activeMovieFilter = current.movieFilter
        val activeTvFilter = current.tvFilter
        fetchJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingMore = true) }
            try {
                val pageResult = withContext(Dispatchers.IO) {
                    fetchPageForFilter(nextPage, activeMovieFilter, activeTvFilter)
                }
                val existing = _uiState.value.items
                val combined = withContext(Dispatchers.Default) {
                    (existing + pageResult.items).distinctBy { it.uniqueKey }
                }
                _uiState.update { state ->
                    state.copy(
                        items = combined,
                        isLoadingMore = false,
                        currentPage = pageResult.page,
                        totalPages = pageResult.totalPages
                    )
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                _uiState.update { it.copy(isLoadingMore = false) }
            }
        }
    }

    private suspend fun fetchPageForFilter(
        page: Int,
        movieFilter: MovieCatalogFilter,
        tvFilter: TvCatalogFilter
    ) = when (mediaType) {
        MediaType.MOVIE -> repository.fetchMoviesCatalog(movieFilter, page)
        MediaType.TV -> repository.fetchTvCatalog(tvFilter, page)
    }
}

class SearchViewModel(private val repository: MovieRepository) : ViewModel() {
    private val _uiState = MutableStateFlow(SearchUiState())
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    private var searchJob: Job? = null
    private var pageJob: Job? = null
    private var genresLoadedFromApi: Boolean = false
    private var lastHandledResetSignal: Int = 0

    init {
        viewModelScope.launch {
            repository.favoriteKeysFlow.distinctUntilChanged().collect { keys ->
                _uiState.update { it.copy(favoriteKeys = keys) }
            }
        }
        viewModelScope.launch {
            val prefs = repository.preferencesFlow.first()
            _uiState.update { it.copy(globalSearch = prefs.globalSearchEnabled) }
        }
    }

    fun consumeResetSignal(signal: Int): Boolean {
        if (signal <= 0 || signal == lastHandledResetSignal) return false
        lastHandledResetSignal = signal
        return true
    }

    fun resetForFreshEntry() {
        searchJob?.cancel()
        pageJob?.cancel()
        _uiState.update {
            it.copy(
                query = "",
                selectedGenre = null,
                typeFilter = SearchTypeFilter.ALL,
                results = emptyList(),
                isLoading = false,
                isLoadingMore = false,
                currentPage = 0,
                totalPages = 1,
                error = null
            )
        }
        if (!genresLoadedFromApi) {
            loadGenres()
        }
    }

    private fun loadGenres() {
        viewModelScope.launch {
            val genres = runCatching {
                withContext(Dispatchers.IO) { repository.fetchGenres() }
            }.getOrNull()
            if (!genres.isNullOrEmpty()) {
                genresLoadedFromApi = true
                _uiState.update { it.copy(genres = genres) }
            }
        }
    }

    fun onQueryChange(newQuery: String) {
        _uiState.update {
            it.copy(
                query = newQuery,
                selectedGenre = if (newQuery.isNotBlank()) null else it.selectedGenre,
                error = null
            )
        }
        if (newQuery.isBlank() && _uiState.value.selectedGenre == null) {
            searchJob?.cancel()
            pageJob?.cancel()
            _uiState.update {
                it.copy(
                    results = emptyList(),
                    isLoading = false,
                    isLoadingMore = false,
                    currentPage = 0,
                    totalPages = 1
                )
            }
            return
        }
        triggerSearch(debounceMs = 320L)
    }

    fun clearQuery() {
        searchJob?.cancel()
        pageJob?.cancel()
        _uiState.update {
            it.copy(
                query = "",
                selectedGenre = null,
                typeFilter = SearchTypeFilter.ALL,
                results = emptyList(),
                isLoading = false,
                isLoadingMore = false,
                currentPage = 0,
                totalPages = 1,
                error = null
            )
        }
    }

    fun onGlobalSearchToggle(enabled: Boolean) {
        _uiState.update { it.copy(globalSearch = enabled) }
        viewModelScope.launch { repository.setGlobalSearchEnabled(enabled) }
        if (_uiState.value.query.isNotBlank()) {
            triggerSearch(debounceMs = 0L)
        }
    }

    fun onTypeFilterChange(filter: SearchTypeFilter) {
        if (_uiState.value.typeFilter == filter) return
        _uiState.update { it.copy(typeFilter = filter) }
        if (_uiState.value.isShowingResults) {
            triggerSearch(debounceMs = 0L)
        }
    }

    fun selectGenre(genre: GenreItem) {
        _uiState.update {
            it.copy(
                selectedGenre = genre,
                query = "",
                typeFilter = when {
                    genre.supportsMovie && !genre.supportsTv -> SearchTypeFilter.MOVIE
                    !genre.supportsMovie && genre.supportsTv -> SearchTypeFilter.TV
                    else -> SearchTypeFilter.ALL
                },
                error = null
            )
        }
        triggerSearch(debounceMs = 0L)
    }

    fun retry() {
        if (_uiState.value.isShowingResults) {
            triggerSearch(debounceMs = 0L)
        }
    }

    private fun triggerSearch(debounceMs: Long) {
        searchJob?.cancel()
        pageJob?.cancel()
        if (debounceMs == 0L) {
            _uiState.update {
                it.copy(isLoading = true, isLoadingMore = false, results = emptyList(), currentPage = 0, error = null)
            }
        }
        searchJob = viewModelScope.launch {
            if (debounceMs > 0L) delay(debounceMs)
            val snapshot = _uiState.value
            if (debounceMs > 0L) {
                _uiState.update {
                    it.copy(isLoading = true, isLoadingMore = false, results = emptyList(), currentPage = 0, error = null)
                }
            }
            try {
                val response = withContext(Dispatchers.IO) {
                    if (snapshot.query.isNotBlank()) {
                        repository.searchMedia(
                            query = snapshot.query,
                            typeFilter = snapshot.typeFilter,
                            globalSearch = snapshot.globalSearch,
                            page = 1
                        )
                    } else if (snapshot.selectedGenre != null) {
                        repository.discoverByGenre(
                            genre = snapshot.selectedGenre,
                            typeFilter = snapshot.typeFilter,
                            page = 1
                        )
                    } else {
                        null
                    }
                } ?: return@launch
                _uiState.update {
                    it.copy(
                        results = response.items,
                        isLoading = false,
                        currentPage = response.page,
                        totalPages = response.totalPages,
                        error = null
                    )
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                _uiState.update {
                    it.copy(isLoading = false, error = NetworkModule.mapThrowable(t))
                }
            }
        }
    }

    fun loadNextPage() {
        val snapshot = _uiState.value
        if (!snapshot.isShowingResults || snapshot.isLoading || snapshot.isLoadingMore || snapshot.currentPage >= snapshot.totalPages) {
            return
        }
        val nextPage = snapshot.currentPage + 1
        pageJob?.cancel()
        pageJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingMore = true) }
            try {
                val response = withContext(Dispatchers.IO) {
                    if (snapshot.query.isNotBlank()) {
                        repository.searchMedia(snapshot.query, snapshot.typeFilter, snapshot.globalSearch, nextPage)
                    } else if (snapshot.selectedGenre != null) {
                        repository.discoverByGenre(snapshot.selectedGenre, snapshot.typeFilter, nextPage)
                    } else null
                } ?: return@launch

                val existing = _uiState.value.results
                val merged = withContext(Dispatchers.Default) {
                    (existing + response.items).distinctBy { it.uniqueKey }
                }
                _uiState.update { state ->
                    state.copy(
                        results = merged,
                        isLoadingMore = false,
                        currentPage = response.page,
                        totalPages = response.totalPages
                    )
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                _uiState.update { it.copy(isLoadingMore = false) }
            }
        }
    }
}

class WatchlistViewModel(private val repository: MovieRepository) : ViewModel() {
    private val _uiState = MutableStateFlow(WatchlistUiState())
    val uiState: StateFlow<WatchlistUiState> = _uiState.asStateFlow()

    private var rawFavorites: List<FavoriteEntity> = emptyList()
    private var lastHandledPulseSignal: Int = 0

    fun consumePulseSignal(signal: Int): Boolean {
        if (signal <= 0 || signal == lastHandledPulseSignal) return false
        lastHandledPulseSignal = signal
        return true
    }

    init {
        viewModelScope.launch {
            combine(
                repository.favoriteEntitiesFlow,
                repository.preferencesFlow
            ) { entities, prefs ->
                val sortOption = prefs.favoriteSortOption
                val sorted = sortEntities(entities, sortOption)
                val favMovies = ArrayList<MediaItem>()
                val favTv = ArrayList<MediaItem>()
                sorted.forEach { entity ->
                    if (entity.mediaType == MediaType.MOVIE.apiValue) {
                        favMovies.add(entity.toMediaItem())
                    } else {
                        favTv.add(entity.toMediaItem())
                    }
                }
                Triple(entities, sortOption, favMovies to favTv)
            }
                .flowOn(Dispatchers.Default)
                .distinctUntilChanged()
                .collect { (entities, sortOption, split) ->
                    rawFavorites = entities
                    _uiState.update { state ->
                        state.copy(
                            favoriteMovies = split.first,
                            favoriteTvShows = split.second,
                            sortOption = sortOption,
                            isReorderMode = if (sortOption != FavoriteSortOption.MANUAL) false else state.isReorderMode
                        )
                    }
                }
        }
    }

    private fun sortEntities(list: List<FavoriteEntity>, option: FavoriteSortOption): List<FavoriteEntity> =
        when (option) {
            FavoriteSortOption.MANUAL -> list.sortedWith(compareBy<FavoriteEntity> { it.sortOrder }.thenByDescending { it.addedAt })
            FavoriteSortOption.RECENTLY_ADDED -> list.sortedByDescending { it.addedAt }
            FavoriteSortOption.TITLE_ASC -> list.sortedBy { it.title.lowercase() }
            FavoriteSortOption.TITLE_DESC -> list.sortedByDescending { it.title.lowercase() }
        }

    fun openSortDialog() = _uiState.update { it.copy(showSortDialog = true) }
    fun dismissSortDialog() = _uiState.update { it.copy(showSortDialog = false) }

    fun selectSortOption(option: FavoriteSortOption) {
        _uiState.update { it.copy(showSortDialog = false) }
        viewModelScope.launch { repository.setFavoriteSortOption(option) }
    }

    fun toggleReorderMode() {
        val next = !_uiState.value.isReorderMode
        _uiState.update { it.copy(isReorderMode = next) }
        if (next && _uiState.value.sortOption != FavoriteSortOption.MANUAL) {
            viewModelScope.launch { repository.setFavoriteSortOption(FavoriteSortOption.MANUAL) }
        }
    }

    fun moveFavorite(mediaType: MediaType, fromIndex: Int, delta: Int) {
        val snapshot = rawFavorites
        viewModelScope.launch {
            val fullKeys = withContext(Dispatchers.Default) {
                val manualSorted = sortEntities(snapshot, FavoriteSortOption.MANUAL)
                val sameType = manualSorted.filter { it.mediaType == mediaType.apiValue }.toMutableList()
                val toIndex = fromIndex + delta
                if (fromIndex !in sameType.indices || toIndex !in sameType.indices) return@withContext null

                val moved = sameType.removeAt(fromIndex)
                sameType.add(toIndex, moved)
                val otherType = manualSorted.filter { it.mediaType != mediaType.apiValue }
                (sameType + otherType).map { it.uniqueKey }
            } ?: return@launch

            repository.setFavoriteSortOption(FavoriteSortOption.MANUAL)
            repository.reorderFavorites(fullKeys)
        }
    }
}

class DetailViewModel(
    private val mediaId: Int,
    private val mediaType: MediaType,
    private val repository: MovieRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(DetailUiState())
    val uiState: StateFlow<DetailUiState> = _uiState.asStateFlow()

    private val seasonCache = mutableMapOf<Int, SeasonDetail>()
    private var detailJob: Job? = null
    private var seasonFetchJob: Job? = null

    init {
        viewModelScope.launch {
            val prefs = repository.preferencesFlow.first()
            _uiState.update { it.copy(selectedServer = DefaultStreamServers.byId(prefs.defaultServerId)) }
        }
        viewModelScope.launch {
            repository.observeIsFavorite(mediaId, mediaType).distinctUntilChanged().collect { fav ->
                _uiState.update { it.copy(isFavorite = fav) }
            }
        }
        viewModelScope.launch {
            repository.favoriteKeysFlow.distinctUntilChanged().collect { keys ->
                _uiState.update { it.copy(favoriteKeys = keys) }
            }
        }
        viewModelScope.launch {
            repository.observeProgressForMedia(mediaId, mediaType)
                .map { entries ->
                    val latest = entries.firstOrNull()
                    val episodeProgress = HashMap<String, Float>(entries.size)
                    val episodePositions = HashMap<String, Long>(entries.size)
                    for (entry in entries) {
                        if (entry.seasonNumber != null && entry.episodeNumber != null) {
                            val key = "s${entry.seasonNumber}_e${entry.episodeNumber}"
                            episodeProgress[key] = entry.progressFraction
                            episodePositions[key] = entry.positionMs
                        }
                    }
                    ProgressSnapshot(
                        positionMs = latest?.positionMs ?: 0L,
                        durationMs = latest?.durationMs ?: 0L,
                        lastSeason = latest?.seasonNumber,
                        lastEpisode = latest?.episodeNumber,
                        lastEpisodeTitle = latest?.episodeTitle,
                        episodeProgressMap = episodeProgress,
                        episodePositionMsMap = episodePositions
                    )
                }
                .flowOn(Dispatchers.Default)
                .distinctUntilChanged()
                .collect { snap ->
                    _uiState.update {
                        it.copy(
                            savedPositionMs = snap.positionMs,
                            savedDurationMs = snap.durationMs,
                            lastWatchedSeason = snap.lastSeason,
                            lastWatchedEpisode = snap.lastEpisode,
                            lastWatchedEpisodeTitle = snap.lastEpisodeTitle,
                            episodeProgressMap = snap.episodeProgressMap,
                            episodePositionMsMap = snap.episodePositionMsMap
                        )
                    }
                }
        }
        loadDetail()
    }

    private data class ProgressSnapshot(
        val positionMs: Long,
        val durationMs: Long,
        val lastSeason: Int?,
        val lastEpisode: Int?,
        val lastEpisodeTitle: String?,
        val episodeProgressMap: Map<String, Float>,
        val episodePositionMsMap: Map<String, Long>
    )

    fun loadDetail(forceRefresh: Boolean = false) {
        detailJob?.cancel()
        _uiState.update { it.copy(detailState = UiState.Loading) }
        detailJob = viewModelScope.launch {
            try {
                val lang = repository.preferencesFlow.first().language
                val detail = withContext(Dispatchers.IO) {
                    repository.fetchMediaDetail(mediaId, mediaType, lang, forceRefresh = forceRefresh)
                }
                val savedSeason = _uiState.value.lastWatchedSeason
                val initialSeason = savedSeason
                    ?.takeIf { s -> detail.seasons.any { it.seasonNumber == s } }
                    ?: detail.seasons.firstOrNull { it.seasonNumber == 1 }?.seasonNumber
                    ?: detail.seasons.firstOrNull()?.seasonNumber
                    ?: 1
                _uiState.update {
                    it.copy(
                        detailState = UiState.Success(detail),
                        selectedSeasonNumber = initialSeason
                    )
                }
                if (mediaType == MediaType.TV && detail.seasons.isNotEmpty()) {
                    loadSeason(initialSeason)
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                _uiState.update {
                    it.copy(detailState = UiState.Error(NetworkModule.mapThrowable(t)))
                }
            }
        }
    }

    fun loadSeason(seasonNumber: Int, forceRefresh: Boolean = false) {
        val current = _uiState.value
        val cached = if (!forceRefresh) seasonCache[seasonNumber] else null
        if (cached != null) {
            seasonFetchJob?.cancel()
            _uiState.update {
                it.copy(
                    selectedSeasonNumber = seasonNumber,
                    seasonDetail = cached,
                    isLoadingSeason = false,
                    seasonError = null
                )
            }
            return
        }
        if (current.selectedSeasonNumber == seasonNumber && current.isLoadingSeason && !forceRefresh) {
            return
        }

        seasonFetchJob?.cancel()
        seasonFetchJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    selectedSeasonNumber = seasonNumber,
                    isLoadingSeason = true,
                    seasonError = null
                )
            }
            try {
                val lang = repository.preferencesFlow.first().language
                val season = withContext(Dispatchers.IO) {
                    repository.fetchSeasonDetail(
                        tvId = mediaId,
                        seasonNumber = seasonNumber,
                        language = lang,
                        forceRefresh = forceRefresh
                    )
                }
                seasonCache[seasonNumber] = season
                _uiState.update { state ->
                    if (state.selectedSeasonNumber == seasonNumber) {
                        state.copy(
                            seasonDetail = season,
                            isLoadingSeason = false,
                            seasonError = null
                        )
                    } else state
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                _uiState.update { state ->
                    if (state.selectedSeasonNumber == seasonNumber) {
                        state.copy(
                            isLoadingSeason = false,
                            seasonError = NetworkModule.mapThrowable(t)
                        )
                    } else state
                }
            }
        }
    }

    fun toggleFavorite(onResult: (Boolean) -> Unit = {}) {
        val currentDetail = (_uiState.value.detailState as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            val nowFav = repository.toggleFavorite(currentDetail.toMediaItem())
            onResult(nowFav)
        }
    }

    fun selectServer(server: StreamServer) {
        _uiState.update { it.copy(selectedServer = server) }
        viewModelScope.launch { repository.setDefaultServerId(server.id) }
    }
}

class PersonViewModel(
    private val personId: Int,
    private val repository: MovieRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(PersonUiState())
    val uiState: StateFlow<PersonUiState> = _uiState.asStateFlow()
    private var personJob: Job? = null

    init {
        viewModelScope.launch {
            repository.favoriteKeysFlow.distinctUntilChanged().collect { keys ->
                _uiState.update { it.copy(favoriteKeys = keys) }
            }
        }
        loadPerson()
    }

    fun loadPerson(forceRefresh: Boolean = false) {
        personJob?.cancel()
        personJob = viewModelScope.launch {
            _uiState.update { it.copy(personState = UiState.Loading) }
            try {
                val lang = repository.preferencesFlow.first().language
                val person = withContext(Dispatchers.IO) {
                    repository.fetchPersonDetail(personId, lang, forceRefresh = forceRefresh)
                }
                _uiState.update { it.copy(personState = UiState.Success(person)) }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                _uiState.update {
                    it.copy(personState = UiState.Error(NetworkModule.mapThrowable(t)))
                }
            }
        }
    }

    fun toggleBiographyExpanded() {
        _uiState.update { it.copy(isBiographyExpanded = !it.isBiographyExpanded) }
    }
}

class PlayerViewModel(
    private val args: PlayerLaunchArgs,
    private val repository: MovieRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        PlayerUiState(
            activeServer = DefaultStreamServers.byId(args.initialServerId),
            resolutionState = StreamResolutionState.Resolving,
            savedResumeMs = (args.startAtSeconds.coerceAtLeast(0L) * 1000L)
        )
    )
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    private var resolveJob: Job? = null

    init {
        loadSavedResumeAndResolve()
        if (args.mediaType == MediaType.TV && args.seasonNumber != null && args.episodeNumber != null) {
            loadNextEpisode(args.seasonNumber, args.episodeNumber)
        }
    }

    private fun loadSavedResumeAndResolve() {
        val explicitServer = args.initialServerId.isNotBlank()
        if (explicitServer) {
            resolveForServer(_uiState.value.activeServer, forceRefresh = false)
        }

        viewModelScope.launch {
            val saved = withContext(Dispatchers.IO) {
                repository.getSavedProgress(
                    mediaId = args.mediaId,
                    mediaType = args.mediaType,
                    seasonNumber = args.seasonNumber,
                    episodeNumber = args.episodeNumber
                )
            }
            val argResumeMs = (args.startAtSeconds.coerceAtLeast(0L) * 1000L)
            val dbResumeMs = if (saved != null && saved.positionMs > 5_000L &&
                (saved.durationMs <= 0L || saved.positionMs < saved.durationMs - 15_000L)
            ) {
                saved.positionMs
            } else 0L
            val resumePos = if (dbResumeMs > 0L) dbResumeMs else argResumeMs

            val chosenServer = if (!explicitServer && !saved?.serverId.isNullOrBlank()) {
                DefaultStreamServers.byId(saved?.serverId)
            } else {
                _uiState.value.activeServer
            }

            _uiState.update {
                it.copy(
                    savedResumeMs = resumePos,
                    resumeLoaded = true,
                    activeServer = chosenServer
                )
            }

            if (!explicitServer) {
                resolveForServer(chosenServer, forceRefresh = false)
            }
        }
    }

    private fun resolveForServer(server: StreamServer, forceRefresh: Boolean) {
        resolveJob?.cancel()
        _uiState.update { it.copy(resolutionState = StreamResolutionState.Resolving) }
        resolveJob = viewModelScope.launch {
            val lang = runCatching { repository.preferencesFlow.first().language }
                .getOrDefault(AppLanguage.ENGLISH)
            val result = withContext(Dispatchers.IO) {
                repository.resolvePlaybackStream(
                    args = args,
                    server = server,
                    language = lang,
                    forceRefresh = forceRefresh
                )
            }
            _uiState.update { state ->
                if (state.activeServer.id == server.id) {
                    state.copy(resolutionState = result)
                } else state
            }
        }
    }

    fun retryResolution() {
        resolveForServer(_uiState.value.activeServer, forceRefresh = true)
    }

    private fun loadNextEpisode(season: Int, currentEpisode: Int) {
        viewModelScope.launch {
            runCatching {
                val lang = repository.preferencesFlow.first().language
                withContext(Dispatchers.IO) {
                    val seasonDetail = repository.fetchSeasonDetail(args.mediaId, season, lang)
                    seasonDetail.episodes.firstOrNull { it.episodeNumber == currentEpisode + 1 }
                }
            }.getOrNull()?.let { next ->
                _uiState.update { it.copy(nextEpisode = next) }
            }
        }
    }

    fun selectServer(server: StreamServer) {
        val changed = _uiState.value.activeServer.id != server.id
        _uiState.update { it.copy(activeServer = server, showServerSheet = false) }
        if (changed) {
            viewModelScope.launch { repository.setDefaultServerId(server.id) }
            resolveForServer(server, forceRefresh = false)
        }
    }

    fun toggleServerSheet(visible: Boolean) {
        _uiState.update { it.copy(showServerSheet = visible) }
    }

    fun cyclePlaybackSpeed() {
        val currentIdx = PLAYBACK_SPEEDS.indexOfFirst { it == _uiState.value.playbackSpeed }.coerceAtLeast(0)
        val next = PLAYBACK_SPEEDS[(currentIdx + 1) % PLAYBACK_SPEEDS.size]
        _uiState.update { it.copy(playbackSpeed = next) }
    }

    private companion object {
        val PLAYBACK_SPEEDS = floatArrayOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
    }

    fun persistProgress(positionMs: Long, durationMs: Long) {
        if (durationMs <= 0L) return
        viewModelScope.launch {
            repository.saveWatchProgress(
                mediaId = args.mediaId,
                mediaType = args.mediaType,
                title = args.title,
                posterUrl = args.posterUrl,
                backdropUrl = args.backdropUrl,
                releaseYear = args.releaseYear,
                rating = args.rating,
                positionMs = positionMs,
                durationMs = durationMs,
                serverId = _uiState.value.activeServer.id,
                seasonNumber = args.seasonNumber,
                episodeNumber = args.episodeNumber,
                episodeTitle = args.episodeTitle
            )
        }
    }
}

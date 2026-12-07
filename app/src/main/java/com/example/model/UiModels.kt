package com.example.model

import androidx.compose.runtime.Immutable

sealed interface FlixError {
    data object MissingApiKey : FlixError
    data object Unauthorized : FlixError
    data class Network(val message: String?) : FlixError
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val error: FlixError) : UiState<Nothing>
}

@Immutable
data class UserPreferences(
    val language: AppLanguage = AppLanguage.ENGLISH,
    val appTheme: AppThemeOption = AppThemeOption.DEFAULT,
    val immersiveMode: Boolean = false,
    val activeProfileId: String = "default_profile",
    val profiles: List<UserProfile> = listOf(
        UserProfile(
            id = "default_profile",
            name = "Flix Vision",
            colorKey = ProfileColorOption.GREEN.key
        )
    ),
    val profileName: String = "Flix Vision",
    val profileColor: ProfileColorOption = ProfileColorOption.GREEN,
    val defaultServerId: String = DefaultStreamServers.servers.first().id,
    val autoPlayNextEpisode: Boolean = true,
    val globalSearchEnabled: Boolean = false,
    val favoriteSortOption: FavoriteSortOption = FavoriteSortOption.MANUAL
) {
    val activeProfile: UserProfile
        get() = profiles.firstOrNull { it.id == activeProfileId }
            ?: profiles.firstOrNull()
            ?: UserProfile(id = "default_profile", name = profileName, colorKey = profileColor.key)
}

@Immutable
data class HomeFeedData(
    val heroItems: List<MediaItem> = emptyList(),
    val rows: List<MediaRow> = emptyList()
)

@Immutable
data class HomeUiState(
    val feedState: UiState<HomeFeedData> = UiState.Loading,
    val recentlyWatched: List<MediaItem> = emptyList(),
    val favoriteMovies: List<MediaItem> = emptyList(),
    val favoriteTvShows: List<MediaItem> = emptyList(),
    val favoriteKeys: Set<String> = emptySet(),
    val isRefreshing: Boolean = false,
    val showRefreshRing: Boolean = false
)

@Immutable
data class CatalogUiState(
    val items: List<MediaItem> = emptyList(),
    val isLoadingInitial: Boolean = true,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val currentPage: Int = 0,
    val totalPages: Int = 1,
    val error: FlixError? = null,
    val movieFilter: MovieCatalogFilter = MovieCatalogFilter.POPULAR,
    val tvFilter: TvCatalogFilter = TvCatalogFilter.POPULAR,
    val favoriteKeys: Set<String> = emptySet()
)

@Immutable
data class SearchUiState(
    val query: String = "",
    val globalSearch: Boolean = false,
    val typeFilter: SearchTypeFilter = SearchTypeFilter.ALL,
    val genres: List<GenreItem> = GenreCatalog.canonicalGenres,
    val selectedGenre: GenreItem? = null,
    val results: List<MediaItem> = emptyList(),
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val currentPage: Int = 0,
    val totalPages: Int = 1,
    val error: FlixError? = null,
    val favoriteKeys: Set<String> = emptySet()
) {
    val isShowingResults: Boolean get() = query.isNotBlank() || selectedGenre != null
}

@Immutable
data class WatchlistUiState(
    val favoriteMovies: List<MediaItem> = emptyList(),
    val favoriteTvShows: List<MediaItem> = emptyList(),
    val sortOption: FavoriteSortOption = FavoriteSortOption.MANUAL,
    val isReorderMode: Boolean = false,
    val showSortDialog: Boolean = false
) {
    val isEmpty: Boolean get() = favoriteMovies.isEmpty() && favoriteTvShows.isEmpty()
}

@Immutable
data class DetailUiState(
    val detailState: UiState<MediaDetail> = UiState.Loading,
    val isFavorite: Boolean = false,
    val favoriteKeys: Set<String> = emptySet(),
    val selectedServer: StreamServer = DefaultStreamServers.servers.first(),
    val selectedSeasonNumber: Int = 1,
    val seasonDetail: SeasonDetail? = null,
    val isLoadingSeason: Boolean = false,
    val seasonError: FlixError? = null,
    val savedPositionMs: Long = 0L,
    val savedDurationMs: Long = 0L,
    val lastWatchedSeason: Int? = null,
    val lastWatchedEpisode: Int? = null,
    val lastWatchedEpisodeTitle: String? = null,
    val episodeProgressMap: Map<String, Float> = emptyMap(),
    val episodePositionMsMap: Map<String, Long> = emptyMap()
) {
    val hasResumeProgress: Boolean
        get() = savedPositionMs > 10_000L && (savedDurationMs <= 0L || savedPositionMs < savedDurationMs - 15_000L)

    val resumeStartAtSeconds: Long
        get() = if (hasResumeProgress) (savedPositionMs / 1000L).coerceAtLeast(0L) else 0L

    fun episodeStartAtSeconds(seasonNumber: Int, episodeNumber: Int): Long {
        val key = "s${seasonNumber}_e${episodeNumber}"
        val fraction = episodeProgressMap[key] ?: 0f
        if (fraction >= 0.96f) return 0L
        val posMs = episodePositionMsMap[key] ?: 0L
        return if (posMs > 10_000L) posMs / 1000L else 0L
    }
}

@Immutable
data class PersonUiState(
    val personState: UiState<PersonDetail> = UiState.Loading,
    val favoriteKeys: Set<String> = emptySet(),
    val isBiographyExpanded: Boolean = false
)

@Immutable
data class PlayerLaunchArgs(
    val mediaId: Int,
    val mediaType: MediaType,
    val title: String,
    val originalTitle: String = "",
    val posterUrl: String?,
    val backdropUrl: String?,
    val releaseYear: String,
    val rating: Double,
    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null,
    val episodeTitle: String? = null,
    val startAtSeconds: Long = 0L,
    val initialServerId: String = DefaultStreamServers.servers.first().id
) {
    /** Exact TMDB ID (`movie` or `tv`). */
    val tmdbId: Int get() = mediaId

    /** Normalized route season: `0` for movies, `>= 1` for TV shows. */
    val routeSeason: Int
        get() = if (mediaType == MediaType.TV) (seasonNumber ?: 1).coerceAtLeast(1) else 0

    /** Normalized route episode: `0` for movies, `>= 1` for TV shows. */
    val routeEpisode: Int
        get() = if (mediaType == MediaType.TV) (episodeNumber ?: 1).coerceAtLeast(1) else 0
}

@Immutable
data class PlayerUiState(
    val activeServer: StreamServer = DefaultStreamServers.servers.first(),
    val availableServers: List<StreamServer> = DefaultStreamServers.servers,
    val resolutionState: StreamResolutionState = StreamResolutionState.Resolving,
    val savedResumeMs: Long = 0L,
    val resumeLoaded: Boolean = false,
    val nextEpisode: EpisodeItem? = null,
    val showServerSheet: Boolean = false,
    val playbackSpeed: Float = 1.0f
)

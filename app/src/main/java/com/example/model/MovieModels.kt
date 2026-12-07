package com.example.model

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.example.ui.theme.GenreAction
import com.example.ui.theme.GenreActionAdventure
import com.example.ui.theme.GenreAdventure
import com.example.ui.theme.GenreAnimation
import com.example.ui.theme.GenreComedy
import com.example.ui.theme.GenreCrime
import com.example.ui.theme.GenreDocumentary
import com.example.ui.theme.GenreDrama
import com.example.ui.theme.GenreFamily
import com.example.ui.theme.GenreFantasy
import com.example.ui.theme.GenreHistory
import com.example.ui.theme.GenreHorror
import com.example.ui.theme.GenreKids
import com.example.ui.theme.GenreMusic
import com.example.ui.theme.GenreMystery
import com.example.ui.theme.GenreNews
import com.example.ui.theme.GenreReality
import com.example.ui.theme.GenreRomance
import com.example.ui.theme.GenreSciFiFantasy
import com.example.ui.theme.GenreScienceFiction
import com.example.ui.theme.GenreSoap
import com.example.ui.theme.GenreTalk
import com.example.ui.theme.GenreThriller
import com.example.ui.theme.GenreTvMovie
import com.example.ui.theme.GenreWar
import com.example.ui.theme.GenreWarPolitics
import com.example.ui.theme.GenreWestern
import com.example.ui.theme.ProfileAmber
import com.example.ui.theme.ProfileBlue
import com.example.ui.theme.ProfileCrimson
import com.example.ui.theme.ProfileGreen
import com.example.ui.theme.ProfileTeal
import com.example.ui.theme.ProfileViolet

enum class MediaType(val apiValue: String) {
    MOVIE("movie"),
    TV("tv");

    companion object {
        fun fromApi(value: String?): MediaType =
            if (value.equals("tv", ignoreCase = true)) TV else MOVIE
    }
}

enum class AppLanguage(val code: String, val tmdbLanguage: String, val isRtl: Boolean) {
    ENGLISH("en", "en-US", false),
    KURDISH_SORANI("ckb", "ku-IQ", true);

    companion object {
        fun fromCode(code: String?): AppLanguage =
            if (code == KURDISH_SORANI.code) KURDISH_SORANI else ENGLISH
    }
}

enum class FavoriteSortOption(val key: String) {
    MANUAL("manual"),
    RECENTLY_ADDED("recent"),
    TITLE_ASC("title_asc"),
    TITLE_DESC("title_desc");

    companion object {
        fun fromKey(key: String?): FavoriteSortOption =
            entries.firstOrNull { it.key == key } ?: MANUAL
    }
}

enum class ProfileColorOption(val key: String, val color: Color) {
    GREEN("green", ProfileGreen),
    TEAL("teal", ProfileTeal),
    BLUE("blue", ProfileBlue),
    VIOLET("violet", ProfileViolet),
    AMBER("amber", ProfileAmber),
    CRIMSON("crimson", ProfileCrimson);

    companion object {
        fun fromKey(key: String?): ProfileColorOption =
            entries.firstOrNull { it.key == key } ?: GREEN
    }
}

enum class AppThemeOption(val key: String, val displayName: String) {
    DEFAULT("default", "Default"),
    NERO_AMOLED("nero_amoled", "Nero Amoled/Oled"),
    SUNSET_CINEMA("sunset_cinema", "Sunset Cinema"),
    STEEL_BLUE("steel_blue", "Steel Blue"),
    FOREST_NIGHT("forest_night", "Forest Night"),
    CRIMSON_NOIR("crimson_noir", "Crimson Noir"),
    MIDNIGHT_VIOLET("midnight_violet", "Midnight Violet"),
    NORD_FROST("nord_frost", "Nord Frost"),
    EMERALD_LUXE("emerald_luxe", "Emerald Luxe"),
    RETRO_NEON("retro_neon", "Retro Neon");

    companion object {
        fun fromKey(key: String?): AppThemeOption =
            entries.firstOrNull { it.key == key } ?: DEFAULT
    }
}

@Immutable
data class UserProfile(
    val id: String,
    val name: String,
    val colorKey: String = ProfileColorOption.GREEN.key,
    val createdAt: Long = 0L
) {
    val colorOption: ProfileColorOption
        get() = ProfileColorOption.fromKey(colorKey)

    val initial: String
        get() = name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "F"
}

enum class HomeRowCategory {
    TRENDING,
    POPULAR_MOVIES,
    POPULAR_TV,
    NOW_PLAYING,
    TOP_RATED_MOVIES,
    POPULAR_ANIME,
    NETFLIX,
    AMAZON,
    DISNEY_PLUS,
    HULU,
    APPLE_TV,
    HBO
}

enum class MovieCatalogFilter {
    POPULAR,
    NOW_PLAYING,
    TOP_RATED,
    UPCOMING
}

enum class TvCatalogFilter {
    POPULAR,
    TOP_RATED,
    ON_THE_AIR
}

enum class SearchTypeFilter {
    ALL,
    MOVIE,
    TV
}

@Immutable
data class MediaItem(
    val id: Int,
    val mediaType: MediaType,
    val title: String,
    val originalTitle: String = "",
    val overview: String = "",
    val posterUrl: String? = null,
    val backdropUrl: String? = null,
    val heroBackdropUrl: String? = null,
    val releaseYear: String = "",
    val releaseDate: String = "",
    val rating: Double = 0.0,
    val genreIds: List<Int> = emptyList(),
    val progressFraction: Float = 0f,
    val lastPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val lastSeasonNumber: Int? = null,
    val lastEpisodeNumber: Int? = null
) {
    val uniqueKey: String get() = "${mediaType.apiValue}_$id"
}

@Immutable
data class MediaRow(
    val category: HomeRowCategory,
    val items: List<MediaItem>
)

@Immutable
data class GenreItem(
    val id: Int,
    val name: String,
    val color: Color,
    val movieGenreId: Int? = null,
    val tvGenreId: Int? = null
) {
    val supportsMovie: Boolean get() = movieGenreId != null
    val supportsTv: Boolean get() = tvGenreId != null
}

@Immutable
data class CastMember(
    val id: Int,
    val name: String,
    val character: String,
    val profileUrl: String?
)

@Immutable
data class SeasonSummary(
    val id: Int,
    val seasonNumber: Int,
    val name: String,
    val episodeCount: Int,
    val airDate: String,
    val posterUrl: String?,
    val overview: String
)

@Immutable
data class EpisodeItem(
    val id: Int,
    val seasonNumber: Int,
    val episodeNumber: Int,
    val name: String,
    val overview: String,
    val airDate: String,
    val runtimeMinutes: Int?,
    val stillUrl: String?,
    val rating: Double
)

@Immutable
data class SeasonDetail(
    val seasonNumber: Int,
    val name: String,
    val episodes: List<EpisodeItem>
)

@Immutable
data class VideoTrailer(
    val id: String,
    val name: String,
    val youtubeKey: String,
    val type: String,
    val isOfficial: Boolean
) {
    val youtubeUrl: String get() = "https://www.youtube.com/watch?v=$youtubeKey"
}

@Immutable
data class WatchProviderInfo(
    val id: Int,
    val name: String,
    val logoUrl: String? = null
)

@Immutable
data class WatchProviderSummary(
    val regionCode: String,
    val tmdbWatchLink: String?,
    val stream: List<WatchProviderInfo> = emptyList(),
    val free: List<WatchProviderInfo> = emptyList(),
    val ads: List<WatchProviderInfo> = emptyList(),
    val rent: List<WatchProviderInfo> = emptyList(),
    val buy: List<WatchProviderInfo> = emptyList()
) {
    val allUniqueProviders: List<WatchProviderInfo>
        get() = (free + ads + stream + rent + buy).distinctBy { it.id }

    val hasAny: Boolean
        get() = allUniqueProviders.isNotEmpty() || !tmdbWatchLink.isNullOrBlank()
}

@Immutable
data class ArchiveMovieItem(
    val identifier: String,
    val title: String,
    val year: String,
    val thumbnailUrl: String,
    val embedUrl: String
)

@Immutable
data class MediaDetail(
    val id: Int,
    val mediaType: MediaType,
    val title: String,
    val originalTitle: String,
    val tagline: String,
    val overview: String,
    val posterUrl: String?,
    val backdropUrl: String?,
    val releaseDate: String,
    val releaseYear: String,
    val rating: Double,
    val voteCount: Int,
    val runtimeMinutes: Int?,
    val numberOfSeasons: Int?,
    val numberOfEpisodes: Int?,
    val status: String,
    val genres: List<GenreItem>,
    val cast: List<CastMember>,
    val recommendations: List<MediaItem>,
    val seasons: List<SeasonSummary>,
    val trailers: List<VideoTrailer>,
    val watchProviders: WatchProviderSummary? = null
) {
    val primaryTrailer: VideoTrailer?
        get() = trailers.firstOrNull { it.type.equals("Trailer", ignoreCase = true) && it.isOfficial }
            ?: trailers.firstOrNull { it.type.equals("Trailer", ignoreCase = true) }
            ?: trailers.firstOrNull()

    fun toMediaItem(): MediaItem = MediaItem(
        id = id,
        mediaType = mediaType,
        title = title,
        originalTitle = originalTitle,
        overview = overview,
        posterUrl = posterUrl,
        backdropUrl = backdropUrl,
        releaseYear = releaseYear,
        releaseDate = releaseDate,
        rating = rating,
        genreIds = genres.map { it.id }
    )
}

@Immutable
data class PersonDetail(
    val id: Int,
    val name: String,
    val birthday: String?,
    val placeOfBirth: String?,
    val biography: String,
    val profileUrl: String?,
    val knownForDepartment: String,
    val credits: List<MediaItem>
)

enum class ServerResolutionKind {
    /** Strict public-domain `collection:feature_films` match, highest-quality direct MP4. */
    ARCHIVE_FEATURE_HD,
    /** Strict public-domain `collection:feature_films` match, compact low-bandwidth MP4. */
    ARCHIVE_FEATURE_LITE,
    /** Broader `mediatype:movies` match across Archive collections & alternate mirrors. */
    ARCHIVE_MULTI_COLLECTION,
    /** Live TMDB official YouTube trailers & regional legal watch providers (no direct MP4). */
    TMDB_OFFICIAL_SOURCES
}

@Immutable
data class StreamServer(
    val id: String,
    val name: String,
    val qualityLabel: String,
    val protocolLabel: String,
    val regionLabel: String,
    val resolutionKind: ServerResolutionKind
) {
    val resolvesDirectVideo: Boolean
        get() = resolutionKind != ServerResolutionKind.TMDB_OFFICIAL_SOURCES
}

@Immutable
data class ResolvedStream(
    val serverId: String,
    val streamUrl: String,
    val sourceTitle: String,
    val fileName: String,
    val qualityBadge: String,
    val archiveIdentifier: String,
    val archiveEmbedUrl: String,
    val isHls: Boolean = false,
    val trailer: VideoTrailer? = null,
    val watchProviders: WatchProviderSummary? = null
)

enum class StreamUnavailableReason {
    NO_ARCHIVE_MATCH,
    NO_MP4_FILE_EMBED_AVAILABLE,
    OFFICIAL_SOURCES_ONLY,
    ACCESS_RESTRICTED,
    NETWORK_ERROR
}

@Immutable
sealed interface StreamResolutionState {
    data object Resolving : StreamResolutionState

    @Immutable
    data class Ready(val stream: ResolvedStream) : StreamResolutionState

    @Immutable
    data class Unavailable(
        val reason: StreamUnavailableReason,
        val serverName: String,
        val detailMessage: String? = null,
        val matchedArchiveTitle: String? = null,
        val archiveEmbedUrl: String? = null,
        val trailer: VideoTrailer? = null,
        val watchProviders: WatchProviderSummary? = null
    ) : StreamResolutionState
}

/**
 * Real per-title playback source resolvers backed by Internet Archive public-domain MP4
 * lookups and TMDB official videos / watch-provider metadata. Never falls back to unrelated
 * hardcoded demo clips.
 */
object DefaultStreamServers {
    const val ID_ARCHIVE_HD = "archive_hd"
    const val ID_ARCHIVE_LITE = "archive_lite"
    const val ID_ARCHIVE_BROAD = "archive_broad"
    const val ID_TMDB_OFFICIAL = "tmdb_official"

    val servers: List<StreamServer> = listOf(
        StreamServer(
            id = ID_ARCHIVE_HD,
            name = "Archive HD",
            qualityLabel = "HD MP4",
            protocolLabel = "Internet Archive",
            regionLabel = "Feature Films",
            resolutionKind = ServerResolutionKind.ARCHIVE_FEATURE_HD
        ),
        StreamServer(
            id = ID_ARCHIVE_LITE,
            name = "Archive Lite",
            qualityLabel = "SD MP4",
            protocolLabel = "Internet Archive",
            regionLabel = "Low Bandwidth",
            resolutionKind = ServerResolutionKind.ARCHIVE_FEATURE_LITE
        ),
        StreamServer(
            id = ID_ARCHIVE_BROAD,
            name = "Archive Mirror",
            qualityLabel = "AUTO MP4",
            protocolLabel = "Internet Archive",
            regionLabel = "All Collections",
            resolutionKind = ServerResolutionKind.ARCHIVE_MULTI_COLLECTION
        ),
        StreamServer(
            id = ID_TMDB_OFFICIAL,
            name = "TMDB Official",
            qualityLabel = "OFFICIAL",
            protocolLabel = "YouTube & Legal",
            regionLabel = "Trailer / Providers",
            resolutionKind = ServerResolutionKind.TMDB_OFFICIAL_SOURCES
        )
    )

    fun byId(id: String?): StreamServer {
        val normalized = when (id) {
            // Migrate legacy saved server IDs from older DataStore preferences / backups
            "server_1080", "server_4k" -> ID_ARCHIVE_HD
            "server_backup_1" -> ID_ARCHIVE_BROAD
            "server_backup_2" -> ID_ARCHIVE_LITE
            else -> id
        }
        return servers.firstOrNull { it.id == normalized } ?: servers.first()
    }
}

/**
 * Canonical 27 TMDB combined movie + TV genres matching the exact order and flat tile colors
 * visible in the Search screen screenshots. Also used as fallback when enriching live
 * `/genre/movie/list` and `/genre/tv/list` responses with tile colors.
 */
object GenreCatalog {
    val canonicalGenres: List<GenreItem> = listOf(
        GenreItem(28, "Action", GenreAction, movieGenreId = 28, tvGenreId = 10759),
        GenreItem(10759, "Action & Adventure", GenreActionAdventure, movieGenreId = 28, tvGenreId = 10759),
        GenreItem(12, "Adventure", GenreAdventure, movieGenreId = 12, tvGenreId = 10759),
        GenreItem(16, "Animation", GenreAnimation, movieGenreId = 16, tvGenreId = 16),
        GenreItem(35, "Comedy", GenreComedy, movieGenreId = 35, tvGenreId = 35),
        GenreItem(80, "Crime", GenreCrime, movieGenreId = 80, tvGenreId = 80),
        GenreItem(99, "Documentary", GenreDocumentary, movieGenreId = 99, tvGenreId = 99),
        GenreItem(18, "Drama", GenreDrama, movieGenreId = 18, tvGenreId = 18),
        GenreItem(10751, "Family", GenreFamily, movieGenreId = 10751, tvGenreId = 10751),
        GenreItem(14, "Fantasy", GenreFantasy, movieGenreId = 14, tvGenreId = 10765),
        GenreItem(36, "History", GenreHistory, movieGenreId = 36, tvGenreId = null),
        GenreItem(27, "Horror", GenreHorror, movieGenreId = 27, tvGenreId = null),
        GenreItem(10762, "Kids", GenreKids, movieGenreId = null, tvGenreId = 10762),
        GenreItem(10402, "Music", GenreMusic, movieGenreId = 10402, tvGenreId = null),
        GenreItem(9648, "Mystery", GenreMystery, movieGenreId = 9648, tvGenreId = 9648),
        GenreItem(10763, "News", GenreNews, movieGenreId = null, tvGenreId = 10763),
        GenreItem(10764, "Reality", GenreReality, movieGenreId = null, tvGenreId = 10764),
        GenreItem(10749, "Romance", GenreRomance, movieGenreId = 10749, tvGenreId = null),
        GenreItem(10765, "Sci-Fi & Fantasy", GenreSciFiFantasy, movieGenreId = 878, tvGenreId = 10765),
        GenreItem(878, "Science Fiction", GenreScienceFiction, movieGenreId = 878, tvGenreId = 10765),
        GenreItem(10766, "Soap", GenreSoap, movieGenreId = null, tvGenreId = 10766),
        GenreItem(10770, "TV Movie", GenreTvMovie, movieGenreId = 10770, tvGenreId = null),
        GenreItem(10767, "Talk", GenreTalk, movieGenreId = null, tvGenreId = 10767),
        GenreItem(53, "Thriller", GenreThriller, movieGenreId = 53, tvGenreId = null),
        GenreItem(10752, "War", GenreWar, movieGenreId = 10752, tvGenreId = 10768),
        GenreItem(10768, "War & Politics", GenreWarPolitics, movieGenreId = null, tvGenreId = 10768),
        GenreItem(37, "Western", GenreWestern, movieGenreId = 37, tvGenreId = 37)
    )

    fun colorForGenre(id: Int, name: String): Color =
        canonicalGenres.firstOrNull { it.id == id || it.name.equals(name, ignoreCase = true) }?.color
            ?: canonicalGenres[kotlin.math.abs(id) % canonicalGenres.size].color
}

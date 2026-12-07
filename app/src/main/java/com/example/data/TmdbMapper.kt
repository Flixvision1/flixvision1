package com.example.data

import com.example.model.CastMember
import com.example.model.EpisodeItem
import com.example.model.GenreCatalog
import com.example.model.GenreItem
import com.example.model.MediaDetail
import com.example.model.MediaItem
import com.example.model.MediaType
import com.example.model.PersonDetail
import com.example.model.SeasonDetail
import com.example.model.SeasonSummary
import com.example.model.TmdbCastDto
import com.example.model.TmdbEpisodeDto
import com.example.model.TmdbGenreDto
import com.example.model.TmdbMediaDto
import com.example.model.TmdbMovieDetailDto
import com.example.model.TmdbPersonDetailDto
import com.example.model.TmdbSeasonDetailDto
import com.example.model.TmdbSeasonSummaryDto
import com.example.model.TmdbTvDetailDto
import com.example.model.TmdbCountryWatchProvidersDto
import com.example.model.TmdbVideoDto
import com.example.model.TmdbWatchProviderItemDto
import com.example.model.TmdbWatchProvidersResponseDto
import com.example.model.VideoTrailer
import com.example.model.WatchProviderInfo
import com.example.model.WatchProviderSummary
import com.example.network.TmdbConfig
import java.text.SimpleDateFormat
import java.util.Locale

object TmdbMapper {

    fun posterUrl(path: String?): String? =
        path?.takeIf { it.isNotBlank() }?.let { "${TmdbConfig.IMAGE_BASE_POSTER}$it" }

    fun posterHighUrl(path: String?): String? =
        path?.takeIf { it.isNotBlank() }?.let { "${TmdbConfig.IMAGE_BASE_POSTER_HIGH}$it" }

    fun backdropUrl(path: String?): String? =
        path?.takeIf { it.isNotBlank() }?.let { "${TmdbConfig.IMAGE_BASE_BACKDROP}$it" }

    fun heroBackdropUrl(path: String?): String? =
        path?.takeIf { it.isNotBlank() }?.let { "${TmdbConfig.IMAGE_BASE_HERO}$it" }

    fun castProfileUrl(path: String?): String? =
        path?.takeIf { it.isNotBlank() }?.let { "${TmdbConfig.IMAGE_BASE_PROFILE_SMALL}$it" }

    fun profileUrl(path: String?): String? =
        path?.takeIf { it.isNotBlank() }?.let { "${TmdbConfig.IMAGE_BASE_PROFILE}$it" }

    fun stillUrl(path: String?): String? =
        path?.takeIf { it.isNotBlank() }?.let { "${TmdbConfig.IMAGE_BASE_STILL}$it" }

    fun extractYear(date: String?): String =
        date?.trim()?.take(4)?.takeIf { it.length == 4 && it.all(Char::isDigit) }.orEmpty()

    private val isoDateParser = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue(): SimpleDateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    }

    private val readableDateFormatter = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue(): SimpleDateFormat = SimpleDateFormat("MMMM d, yyyy", Locale.US)
    }

    fun formatReadableDate(isoDate: String?): String? {
        if (isoDate.isNullOrBlank()) return null
        return try {
            val parser = isoDateParser.get() ?: return isoDate
            val formatter = readableDateFormatter.get() ?: return isoDate
            parser.parse(isoDate)?.let { formatter.format(it) } ?: isoDate
        } catch (_: Exception) {
            isoDate
        }
    }

    fun mapMediaDto(dto: TmdbMediaDto, forcedType: MediaType? = null): MediaItem? {
        if (dto.id <= 0) return null
        if (forcedType == null && dto.mediaType.equals("person", ignoreCase = true)) return null

        val resolvedType = forcedType ?: when {
            dto.mediaType.equals("tv", ignoreCase = true) -> MediaType.TV
            dto.mediaType.equals("movie", ignoreCase = true) -> MediaType.MOVIE
            !dto.title.isNullOrBlank() || !dto.releaseDate.isNullOrBlank() -> MediaType.MOVIE
            else -> MediaType.TV
        }

        val resolvedTitle = when (resolvedType) {
            MediaType.MOVIE -> dto.title ?: dto.originalTitle ?: dto.name ?: dto.originalName
            MediaType.TV -> dto.name ?: dto.originalName ?: dto.title ?: dto.originalTitle
        }?.trim().orEmpty()

        if (resolvedTitle.isEmpty()) return null

        val rawDate = when (resolvedType) {
            MediaType.MOVIE -> dto.releaseDate ?: dto.firstAirDate
            MediaType.TV -> dto.firstAirDate ?: dto.releaseDate
        }.orEmpty()

        return MediaItem(
            id = dto.id,
            mediaType = resolvedType,
            title = resolvedTitle,
            originalTitle = (dto.originalTitle ?: dto.originalName ?: resolvedTitle).trim(),
            overview = dto.overview?.trim().orEmpty(),
            posterUrl = posterUrl(dto.posterPath),
            backdropUrl = backdropUrl(dto.backdropPath),
            heroBackdropUrl = heroBackdropUrl(dto.backdropPath) ?: posterHighUrl(dto.posterPath),
            releaseDate = rawDate,
            releaseYear = extractYear(rawDate),
            rating = dto.voteAverage ?: 0.0,
            genreIds = dto.genreIds.orEmpty()
        )
    }

    fun mapMovieDetail(dto: TmdbMovieDetailDto, fallbackEnglish: TmdbMovieDetailDto? = null): MediaDetail {
        val rawDate = dto.releaseDate ?: fallbackEnglish?.releaseDate.orEmpty()
        val combinedRecs = (dto.recommendations?.results.orEmpty() + dto.similar?.results.orEmpty())
            .ifEmpty {
                fallbackEnglish?.recommendations?.results.orEmpty() +
                    fallbackEnglish?.similar?.results.orEmpty()
            }
            .mapNotNull { mapMediaDto(it, MediaType.MOVIE) }
            .distinctBy { it.uniqueKey }
            .filter { it.id != dto.id }
            .take(18)

        val videos = (dto.videos?.results.orEmpty() + fallbackEnglish?.videos?.results.orEmpty())
            .distinctBy { it.key }
            .mapNotNull(::mapVideo)

        val castList = (dto.credits?.cast.orEmpty().ifEmpty { fallbackEnglish?.credits?.cast.orEmpty() })
            .sortedBy { it.order ?: Int.MAX_VALUE }
            .mapNotNull(::mapCast)
            .take(20)

        return MediaDetail(
            id = dto.id,
            mediaType = MediaType.MOVIE,
            title = dto.title?.takeIf { it.isNotBlank() }
                ?: fallbackEnglish?.title
                ?: dto.originalTitle.orEmpty(),
            originalTitle = dto.originalTitle ?: fallbackEnglish?.originalTitle.orEmpty(),
            tagline = dto.tagline?.takeIf { it.isNotBlank() } ?: fallbackEnglish?.tagline.orEmpty(),
            overview = dto.overview?.takeIf { it.isNotBlank() } ?: fallbackEnglish?.overview.orEmpty(),
            posterUrl = posterHighUrl(dto.posterPath ?: fallbackEnglish?.posterPath),
            backdropUrl = backdropUrl(dto.backdropPath ?: fallbackEnglish?.backdropPath),
            releaseDate = rawDate,
            releaseYear = extractYear(rawDate),
            rating = dto.voteAverage ?: fallbackEnglish?.voteAverage ?: 0.0,
            voteCount = dto.voteCount ?: fallbackEnglish?.voteCount ?: 0,
            runtimeMinutes = dto.runtime ?: fallbackEnglish?.runtime,
            numberOfSeasons = null,
            numberOfEpisodes = null,
            status = dto.status ?: fallbackEnglish?.status.orEmpty(),
            genres = (dto.genres.ifEmpty { fallbackEnglish?.genres.orEmpty() }).map { mapGenre(it, isMovie = true) },
            cast = castList,
            recommendations = combinedRecs,
            seasons = emptyList(),
            trailers = videos,
            watchProviders = mapWatchProviders(dto.watchProviders ?: fallbackEnglish?.watchProviders)
        )
    }

    fun mapTvDetail(dto: TmdbTvDetailDto, fallbackEnglish: TmdbTvDetailDto? = null): MediaDetail {
        val rawDate = dto.firstAirDate ?: fallbackEnglish?.firstAirDate.orEmpty()
        val combinedRecs = (dto.recommendations?.results.orEmpty() + dto.similar?.results.orEmpty())
            .ifEmpty {
                fallbackEnglish?.recommendations?.results.orEmpty() +
                    fallbackEnglish?.similar?.results.orEmpty()
            }
            .mapNotNull { mapMediaDto(it, MediaType.TV) }
            .distinctBy { it.uniqueKey }
            .filter { it.id != dto.id }
            .take(18)

        val videos = (dto.videos?.results.orEmpty() + fallbackEnglish?.videos?.results.orEmpty())
            .distinctBy { it.key }
            .mapNotNull(::mapVideo)

        val castList = (dto.credits?.cast.orEmpty().ifEmpty { fallbackEnglish?.credits?.cast.orEmpty() })
            .sortedBy { it.order ?: Int.MAX_VALUE }
            .mapNotNull(::mapCast)
            .take(20)

        val seasonsList = (dto.seasons.ifEmpty { fallbackEnglish?.seasons.orEmpty() })
            .filter { it.seasonNumber > 0 || (dto.seasons.size == 1) }
            .sortedBy { it.seasonNumber }
            .map(::mapSeasonSummary)

        return MediaDetail(
            id = dto.id,
            mediaType = MediaType.TV,
            title = dto.name?.takeIf { it.isNotBlank() }
                ?: fallbackEnglish?.name
                ?: dto.originalName.orEmpty(),
            originalTitle = dto.originalName ?: fallbackEnglish?.originalName.orEmpty(),
            tagline = dto.tagline?.takeIf { it.isNotBlank() } ?: fallbackEnglish?.tagline.orEmpty(),
            overview = dto.overview?.takeIf { it.isNotBlank() } ?: fallbackEnglish?.overview.orEmpty(),
            posterUrl = posterHighUrl(dto.posterPath ?: fallbackEnglish?.posterPath),
            backdropUrl = backdropUrl(dto.backdropPath ?: fallbackEnglish?.backdropPath),
            releaseDate = rawDate,
            releaseYear = extractYear(rawDate),
            rating = dto.voteAverage ?: fallbackEnglish?.voteAverage ?: 0.0,
            voteCount = dto.voteCount ?: fallbackEnglish?.voteCount ?: 0,
            runtimeMinutes = dto.episodeRunTime?.firstOrNull() ?: fallbackEnglish?.episodeRunTime?.firstOrNull(),
            numberOfSeasons = dto.numberOfSeasons ?: fallbackEnglish?.numberOfSeasons,
            numberOfEpisodes = dto.numberOfEpisodes ?: fallbackEnglish?.numberOfEpisodes,
            status = dto.status ?: fallbackEnglish?.status.orEmpty(),
            genres = (dto.genres.ifEmpty { fallbackEnglish?.genres.orEmpty() }).map { mapGenre(it, isMovie = false) },
            cast = castList,
            recommendations = combinedRecs,
            seasons = seasonsList,
            trailers = videos,
            watchProviders = mapWatchProviders(dto.watchProviders ?: fallbackEnglish?.watchProviders)
        )
    }

    fun mapSeasonSummary(dto: TmdbSeasonSummaryDto): SeasonSummary = SeasonSummary(
        id = dto.id,
        seasonNumber = dto.seasonNumber,
        name = dto.name?.takeIf { it.isNotBlank() } ?: "Season ${dto.seasonNumber}",
        episodeCount = dto.episodeCount ?: 0,
        airDate = dto.airDate.orEmpty(),
        posterUrl = posterUrl(dto.posterPath),
        overview = dto.overview?.trim().orEmpty()
    )

    fun mapSeasonDetail(dto: TmdbSeasonDetailDto, fallbackEnglish: TmdbSeasonDetailDto? = null): SeasonDetail {
        val fallbackByNumber = fallbackEnglish?.episodes.orEmpty().associateBy { it.episodeNumber }
        val mappedEpisodes = dto.episodes
            .sortedBy { it.episodeNumber }
            .map { ep -> mapEpisode(ep, fallbackByNumber[ep.episodeNumber]) }
            .ifEmpty { fallbackEnglish?.episodes.orEmpty().sortedBy { it.episodeNumber }.map { mapEpisode(it, null) } }

        return SeasonDetail(
            seasonNumber = dto.seasonNumber,
            name = dto.name?.takeIf { it.isNotBlank() } ?: fallbackEnglish?.name ?: "Season ${dto.seasonNumber}",
            episodes = mappedEpisodes
        )
    }

    private fun mapEpisode(dto: TmdbEpisodeDto, fallback: TmdbEpisodeDto?): EpisodeItem = EpisodeItem(
        id = dto.id,
        seasonNumber = dto.seasonNumber,
        episodeNumber = dto.episodeNumber,
        name = dto.name?.takeIf { it.isNotBlank() } ?: fallback?.name ?: "Episode ${dto.episodeNumber}",
        overview = dto.overview?.takeIf { it.isNotBlank() } ?: fallback?.overview.orEmpty(),
        airDate = dto.airDate ?: fallback?.airDate.orEmpty(),
        runtimeMinutes = dto.runtime ?: fallback?.runtime,
        stillUrl = stillUrl(dto.stillPath ?: fallback?.stillPath),
        rating = dto.voteAverage ?: fallback?.voteAverage ?: 0.0
    )

    fun mapPersonDetail(dto: TmdbPersonDetailDto, fallbackEnglish: TmdbPersonDetailDto? = null): PersonDetail {
        val rawCredits = (dto.combinedCredits?.cast.orEmpty()
            .ifEmpty { fallbackEnglish?.combinedCredits?.cast.orEmpty() })
            .mapNotNull { mapMediaDto(it) }
            .distinctBy { it.uniqueKey }
            .sortedWith(
                compareByDescending<MediaItem> { it.releaseYear.toIntOrNull() ?: 0 }
                    .thenByDescending { it.rating }
            )

        return PersonDetail(
            id = dto.id,
            name = dto.name?.takeIf { it.isNotBlank() } ?: fallbackEnglish?.name.orEmpty(),
            birthday = formatReadableDate(dto.birthday ?: fallbackEnglish?.birthday),
            placeOfBirth = dto.placeOfBirth?.takeIf { it.isNotBlank() } ?: fallbackEnglish?.placeOfBirth,
            biography = dto.biography?.takeIf { it.isNotBlank() } ?: fallbackEnglish?.biography.orEmpty(),
            profileUrl = profileUrl(dto.profilePath ?: fallbackEnglish?.profilePath),
            knownForDepartment = dto.knownForDepartment ?: fallbackEnglish?.knownForDepartment.orEmpty(),
            credits = rawCredits
        )
    }

    fun mergeGenreLists(
        movieGenres: List<TmdbGenreDto>,
        tvGenres: List<TmdbGenreDto>
    ): List<GenreItem> {
        if (movieGenres.isEmpty() && tvGenres.isEmpty()) return GenreCatalog.canonicalGenres

        val movieByName = movieGenres.associateBy { it.name.trim().lowercase() }
        val tvByName = tvGenres.associateBy { it.name.trim().lowercase() }
        val allNames = (movieGenres.map { it.name.trim() } + tvGenres.map { it.name.trim() })
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase() }
            .sortedBy { it.lowercase() }

        return allNames.map { displayName ->
            val key = displayName.lowercase()
            val m = movieByName[key]
            val t = tvByName[key]
            val canonical = GenreCatalog.canonicalGenres.firstOrNull {
                it.name.equals(displayName, ignoreCase = true) ||
                    (m != null && it.id == m.id) ||
                    (t != null && it.id == t.id)
            }
            val id = canonical?.id ?: m?.id ?: t?.id ?: key.hashCode()
            GenreItem(
                id = id,
                name = displayName,
                color = GenreCatalog.colorForGenre(id, displayName),
                movieGenreId = m?.id ?: canonical?.movieGenreId,
                tvGenreId = t?.id ?: canonical?.tvGenreId
            )
        }
    }

    private fun mapGenre(dto: TmdbGenreDto, isMovie: Boolean): GenreItem = GenreItem(
        id = dto.id,
        name = dto.name,
        color = GenreCatalog.colorForGenre(dto.id, dto.name),
        movieGenreId = if (isMovie) dto.id else null,
        tvGenreId = if (!isMovie) dto.id else null
    )

    private fun mapCast(dto: TmdbCastDto): CastMember? {
        val name = dto.name?.trim().orEmpty()
        if (dto.id <= 0 || name.isEmpty()) return null
        return CastMember(
            id = dto.id,
            name = name,
            character = dto.character?.trim().orEmpty(),
            profileUrl = castProfileUrl(dto.profilePath)
        )
    }

    private fun mapVideo(dto: TmdbVideoDto): VideoTrailer? {
        val key = dto.key?.trim().orEmpty()
        if (key.isEmpty() || !dto.site.equals("YouTube", ignoreCase = true)) return null
        return VideoTrailer(
            id = dto.id,
            name = dto.name?.trim().orEmpty(),
            youtubeKey = key,
            type = dto.type?.trim().orEmpty(),
            isOfficial = dto.official == true
        )
    }

    private fun mapWatchProviders(
        response: TmdbWatchProvidersResponseDto?,
        preferredRegion: String = Locale.getDefault().country.uppercase(Locale.US)
    ): WatchProviderSummary? {
        val results = response?.results?.takeIf { it.isNotEmpty() } ?: return null
        val candidateKeys = buildList {
            if (preferredRegion.length == 2) add(preferredRegion)
            add("US")
            add("GB")
            addAll(results.keys)
        }.distinct()

        val chosen = candidateKeys.firstNotNullOfOrNull { code ->
            val countryDto = results[code] ?: return@firstNotNullOfOrNull null
            val mapped = mapCountryWatchProviders(code, countryDto)
            mapped.takeIf { it.hasAny }
        }
        return chosen
    }

    private fun mapCountryWatchProviders(
        regionCode: String,
        dto: TmdbCountryWatchProvidersDto
    ): WatchProviderSummary = WatchProviderSummary(
        regionCode = regionCode,
        tmdbWatchLink = dto.link?.trim()?.takeIf { it.startsWith("https://", ignoreCase = true) },
        stream = mapProviderList(dto.flatrate),
        free = mapProviderList(dto.free),
        ads = mapProviderList(dto.ads),
        rent = mapProviderList(dto.rent),
        buy = mapProviderList(dto.buy)
    )

    private fun mapProviderList(items: List<TmdbWatchProviderItemDto>): List<WatchProviderInfo> =
        items.sortedBy { it.displayPriority ?: Int.MAX_VALUE }
            .mapNotNull { item ->
                val name = item.providerName?.trim().orEmpty()
                if (item.providerId <= 0 || name.isEmpty()) return@mapNotNull null
                WatchProviderInfo(
                    id = item.providerId,
                    name = name,
                    logoUrl = castProfileUrl(item.logoPath)
                )
            }
            .distinctBy { it.id }
            .take(8)
}

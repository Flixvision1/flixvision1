package com.example.model

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class TmdbPagedResponseDto(
    @Json(name = "page") val page: Int = 1,
    @Json(name = "results") val results: List<TmdbMediaDto> = emptyList(),
    @Json(name = "total_pages") val totalPages: Int = 1,
    @Json(name = "total_results") val totalResults: Int = 0
)

@JsonClass(generateAdapter = true)
data class TmdbMediaDto(
    @Json(name = "id") val id: Int = 0,
    @Json(name = "media_type") val mediaType: String? = null,
    @Json(name = "title") val title: String? = null,
    @Json(name = "original_title") val originalTitle: String? = null,
    @Json(name = "name") val name: String? = null,
    @Json(name = "original_name") val originalName: String? = null,
    @Json(name = "overview") val overview: String? = null,
    @Json(name = "poster_path") val posterPath: String? = null,
    @Json(name = "backdrop_path") val backdropPath: String? = null,
    @Json(name = "release_date") val releaseDate: String? = null,
    @Json(name = "first_air_date") val firstAirDate: String? = null,
    @Json(name = "vote_average") val voteAverage: Double? = null,
    @Json(name = "vote_count") val voteCount: Int? = null,
    @Json(name = "popularity") val popularity: Double? = null,
    @Json(name = "genre_ids") val genreIds: List<Int>? = null
)

@JsonClass(generateAdapter = true)
data class TmdbGenreListResponseDto(
    @Json(name = "genres") val genres: List<TmdbGenreDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class TmdbGenreDto(
    @Json(name = "id") val id: Int = 0,
    @Json(name = "name") val name: String = ""
)

@JsonClass(generateAdapter = true)
data class TmdbCreditsDto(
    @Json(name = "cast") val cast: List<TmdbCastDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class TmdbCastDto(
    @Json(name = "id") val id: Int = 0,
    @Json(name = "name") val name: String? = null,
    @Json(name = "character") val character: String? = null,
    @Json(name = "profile_path") val profilePath: String? = null,
    @Json(name = "order") val order: Int? = null
)

@JsonClass(generateAdapter = true)
data class TmdbVideosResponseDto(
    @Json(name = "results") val results: List<TmdbVideoDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class TmdbVideoDto(
    @Json(name = "id") val id: String = "",
    @Json(name = "key") val key: String? = null,
    @Json(name = "name") val name: String? = null,
    @Json(name = "site") val site: String? = null,
    @Json(name = "type") val type: String? = null,
    @Json(name = "official") val official: Boolean? = null
)

@JsonClass(generateAdapter = true)
data class TmdbWatchProvidersResponseDto(
    @Json(name = "results") val results: Map<String, TmdbCountryWatchProvidersDto> = emptyMap()
)

@JsonClass(generateAdapter = true)
data class TmdbCountryWatchProvidersDto(
    @Json(name = "link") val link: String? = null,
    @Json(name = "flatrate") val flatrate: List<TmdbWatchProviderItemDto> = emptyList(),
    @Json(name = "free") val free: List<TmdbWatchProviderItemDto> = emptyList(),
    @Json(name = "ads") val ads: List<TmdbWatchProviderItemDto> = emptyList(),
    @Json(name = "rent") val rent: List<TmdbWatchProviderItemDto> = emptyList(),
    @Json(name = "buy") val buy: List<TmdbWatchProviderItemDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class TmdbWatchProviderItemDto(
    @Json(name = "provider_id") val providerId: Int = 0,
    @Json(name = "provider_name") val providerName: String? = null,
    @Json(name = "logo_path") val logoPath: String? = null,
    @Json(name = "display_priority") val displayPriority: Int? = null
)

@JsonClass(generateAdapter = true)
data class TmdbMovieDetailDto(
    @Json(name = "id") val id: Int = 0,
    @Json(name = "title") val title: String? = null,
    @Json(name = "original_title") val originalTitle: String? = null,
    @Json(name = "tagline") val tagline: String? = null,
    @Json(name = "overview") val overview: String? = null,
    @Json(name = "poster_path") val posterPath: String? = null,
    @Json(name = "backdrop_path") val backdropPath: String? = null,
    @Json(name = "release_date") val releaseDate: String? = null,
    @Json(name = "vote_average") val voteAverage: Double? = null,
    @Json(name = "vote_count") val voteCount: Int? = null,
    @Json(name = "runtime") val runtime: Int? = null,
    @Json(name = "status") val status: String? = null,
    @Json(name = "genres") val genres: List<TmdbGenreDto> = emptyList(),
    @Json(name = "credits") val credits: TmdbCreditsDto? = null,
    @Json(name = "recommendations") val recommendations: TmdbPagedResponseDto? = null,
    @Json(name = "similar") val similar: TmdbPagedResponseDto? = null,
    @Json(name = "videos") val videos: TmdbVideosResponseDto? = null,
    @Json(name = "watch/providers") val watchProviders: TmdbWatchProvidersResponseDto? = null
)

@JsonClass(generateAdapter = true)
data class TmdbTvDetailDto(
    @Json(name = "id") val id: Int = 0,
    @Json(name = "name") val name: String? = null,
    @Json(name = "original_name") val originalName: String? = null,
    @Json(name = "tagline") val tagline: String? = null,
    @Json(name = "overview") val overview: String? = null,
    @Json(name = "poster_path") val posterPath: String? = null,
    @Json(name = "backdrop_path") val backdropPath: String? = null,
    @Json(name = "first_air_date") val firstAirDate: String? = null,
    @Json(name = "vote_average") val voteAverage: Double? = null,
    @Json(name = "vote_count") val voteCount: Int? = null,
    @Json(name = "episode_run_time") val episodeRunTime: List<Int>? = null,
    @Json(name = "number_of_seasons") val numberOfSeasons: Int? = null,
    @Json(name = "number_of_episodes") val numberOfEpisodes: Int? = null,
    @Json(name = "status") val status: String? = null,
    @Json(name = "genres") val genres: List<TmdbGenreDto> = emptyList(),
    @Json(name = "seasons") val seasons: List<TmdbSeasonSummaryDto> = emptyList(),
    @Json(name = "credits") val credits: TmdbCreditsDto? = null,
    @Json(name = "recommendations") val recommendations: TmdbPagedResponseDto? = null,
    @Json(name = "similar") val similar: TmdbPagedResponseDto? = null,
    @Json(name = "videos") val videos: TmdbVideosResponseDto? = null,
    @Json(name = "watch/providers") val watchProviders: TmdbWatchProvidersResponseDto? = null
)

@JsonClass(generateAdapter = true)
data class TmdbSeasonSummaryDto(
    @Json(name = "id") val id: Int = 0,
    @Json(name = "season_number") val seasonNumber: Int = 0,
    @Json(name = "name") val name: String? = null,
    @Json(name = "episode_count") val episodeCount: Int? = null,
    @Json(name = "air_date") val airDate: String? = null,
    @Json(name = "poster_path") val posterPath: String? = null,
    @Json(name = "overview") val overview: String? = null
)

@JsonClass(generateAdapter = true)
data class TmdbSeasonDetailDto(
    @Json(name = "id") val id: Int = 0,
    @Json(name = "season_number") val seasonNumber: Int = 1,
    @Json(name = "name") val name: String? = null,
    @Json(name = "episodes") val episodes: List<TmdbEpisodeDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class TmdbEpisodeDto(
    @Json(name = "id") val id: Int = 0,
    @Json(name = "season_number") val seasonNumber: Int = 1,
    @Json(name = "episode_number") val episodeNumber: Int = 1,
    @Json(name = "name") val name: String? = null,
    @Json(name = "overview") val overview: String? = null,
    @Json(name = "air_date") val airDate: String? = null,
    @Json(name = "runtime") val runtime: Int? = null,
    @Json(name = "still_path") val stillPath: String? = null,
    @Json(name = "vote_average") val voteAverage: Double? = null
)

@JsonClass(generateAdapter = true)
data class TmdbPersonDetailDto(
    @Json(name = "id") val id: Int = 0,
    @Json(name = "name") val name: String? = null,
    @Json(name = "birthday") val birthday: String? = null,
    @Json(name = "place_of_birth") val placeOfBirth: String? = null,
    @Json(name = "biography") val biography: String? = null,
    @Json(name = "profile_path") val profilePath: String? = null,
    @Json(name = "known_for_department") val knownForDepartment: String? = null,
    @Json(name = "combined_credits") val combinedCredits: TmdbPersonCombinedCreditsDto? = null
)

@JsonClass(generateAdapter = true)
data class TmdbPersonCombinedCreditsDto(
    @Json(name = "cast") val cast: List<TmdbMediaDto> = emptyList()
)

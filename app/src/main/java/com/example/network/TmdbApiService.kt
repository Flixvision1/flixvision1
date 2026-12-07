package com.example.network

import com.example.model.TmdbGenreListResponseDto
import com.example.model.TmdbMovieDetailDto
import com.example.model.TmdbPagedResponseDto
import com.example.model.TmdbPersonDetailDto
import com.example.model.TmdbSeasonDetailDto
import com.example.model.TmdbTvDetailDto
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

interface TmdbApiService {

    @GET("trending/all/week")
    suspend fun getTrendingAll(
        @Query("language") language: String = "en-US",
        @Query("page") page: Int = 1
    ): TmdbPagedResponseDto

    @GET("movie/popular")
    suspend fun getPopularMovies(
        @Query("language") language: String = "en-US",
        @Query("page") page: Int = 1
    ): TmdbPagedResponseDto

    @GET("movie/now_playing")
    suspend fun getNowPlayingMovies(
        @Query("language") language: String = "en-US",
        @Query("page") page: Int = 1
    ): TmdbPagedResponseDto

    @GET("movie/top_rated")
    suspend fun getTopRatedMovies(
        @Query("language") language: String = "en-US",
        @Query("page") page: Int = 1
    ): TmdbPagedResponseDto

    @GET("movie/upcoming")
    suspend fun getUpcomingMovies(
        @Query("language") language: String = "en-US",
        @Query("page") page: Int = 1
    ): TmdbPagedResponseDto

    @GET("tv/popular")
    suspend fun getPopularTvShows(
        @Query("language") language: String = "en-US",
        @Query("page") page: Int = 1
    ): TmdbPagedResponseDto

    @GET("tv/top_rated")
    suspend fun getTopRatedTvShows(
        @Query("language") language: String = "en-US",
        @Query("page") page: Int = 1
    ): TmdbPagedResponseDto

    @GET("tv/on_the_air")
    suspend fun getOnTheAirTvShows(
        @Query("language") language: String = "en-US",
        @Query("page") page: Int = 1
    ): TmdbPagedResponseDto

    @GET("discover/movie")
    suspend fun discoverMovies(
        @Query("language") language: String = "en-US",
        @Query("page") page: Int = 1,
        @Query("sort_by") sortBy: String = "popularity.desc",
        @Query("with_genres") withGenres: String? = null,
        @Query("include_adult") includeAdult: Boolean = false
    ): TmdbPagedResponseDto

    @GET("discover/tv")
    suspend fun discoverTvShows(
        @Query("language") language: String = "en-US",
        @Query("page") page: Int = 1,
        @Query("sort_by") sortBy: String = "popularity.desc",
        @Query("with_genres") withGenres: String? = null,
        @Query("with_networks") withNetworks: String? = null,
        @Query("with_original_language") withOriginalLanguage: String? = null,
        @Query("include_adult") includeAdult: Boolean = false
    ): TmdbPagedResponseDto

    @GET("movie/{movie_id}")
    suspend fun getMovieDetail(
        @Path("movie_id") movieId: Int,
        @Query("language") language: String = "en-US",
        @Query("append_to_response") appendToResponse: String = "credits,recommendations,similar,videos,watch/providers"
    ): TmdbMovieDetailDto

    @GET("tv/{tv_id}")
    suspend fun getTvDetail(
        @Path("tv_id") tvId: Int,
        @Query("language") language: String = "en-US",
        @Query("append_to_response") appendToResponse: String = "credits,recommendations,similar,videos,watch/providers"
    ): TmdbTvDetailDto

    @GET("tv/{tv_id}/season/{season_number}")
    suspend fun getTvSeasonDetail(
        @Path("tv_id") tvId: Int,
        @Path("season_number") seasonNumber: Int,
        @Query("language") language: String = "en-US"
    ): TmdbSeasonDetailDto

    @GET("person/{person_id}")
    suspend fun getPersonDetail(
        @Path("person_id") personId: Int,
        @Query("language") language: String = "en-US",
        @Query("append_to_response") appendToResponse: String = "combined_credits"
    ): TmdbPersonDetailDto

    @GET("search/multi")
    suspend fun searchMulti(
        @Query("query") query: String,
        @Query("language") language: String = "en-US",
        @Query("page") page: Int = 1,
        @Query("include_adult") includeAdult: Boolean = false
    ): TmdbPagedResponseDto

    @GET("search/movie")
    suspend fun searchMovies(
        @Query("query") query: String,
        @Query("language") language: String = "en-US",
        @Query("page") page: Int = 1,
        @Query("include_adult") includeAdult: Boolean = false
    ): TmdbPagedResponseDto

    @GET("search/tv")
    suspend fun searchTvShows(
        @Query("query") query: String,
        @Query("language") language: String = "en-US",
        @Query("page") page: Int = 1,
        @Query("include_adult") includeAdult: Boolean = false
    ): TmdbPagedResponseDto

    @GET("genre/movie/list")
    suspend fun getMovieGenres(
        @Query("language") language: String = "en-US"
    ): TmdbGenreListResponseDto

    @GET("genre/tv/list")
    suspend fun getTvGenres(
        @Query("language") language: String = "en-US"
    ): TmdbGenreListResponseDto
}

package com.example.network

import com.example.model.ArchiveMetadataResponseDto
import com.example.model.ArchiveSearchResponseDto
import okhttp3.HttpUrl
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

object InternetArchiveConfig {
    const val BASE_URL = "https://archive.org/"
    const val DEFAULT_FREE_MOVIES_QUERY = "collection:feature_films AND mediatype:movies"

    val SEARCH_FIELDS: List<String> = listOf(
        "identifier",
        "title",
        "year",
        "date",
        "downloads",
        "mediatype"
    )

    fun thumbnailUrl(identifier: String): String =
        HttpUrl.Builder()
            .scheme("https")
            .host("archive.org")
            .addPathSegment("services")
            .addPathSegment("img")
            .addPathSegment(identifier)
            .build()
            .toString()

    fun embedUrl(identifier: String): String =
        HttpUrl.Builder()
            .scheme("https")
            .host("archive.org")
            .addPathSegment("embed")
            .addPathSegment(identifier)
            .build()
            .toString()

    fun detailsUrl(identifier: String): String =
        HttpUrl.Builder()
            .scheme("https")
            .host("archive.org")
            .addPathSegment("details")
            .addPathSegment(identifier)
            .build()
            .toString()

    /**
     * Safely encodes every path segment of the Internet Archive file path so filenames
     * with spaces, apostrophes, parentheses, or subdirectories stream reliably in ExoPlayer.
     */
    fun directDownloadUrl(identifier: String, fileName: String): String {
        val builder = HttpUrl.Builder()
            .scheme("https")
            .host("archive.org")
            .addPathSegment("download")
            .addPathSegment(identifier)
        fileName.trimStart('/').split('/').forEach { segment ->
            if (segment.isNotEmpty()) {
                builder.addPathSegment(segment)
            }
        }
        return builder.build().toString()
    }
}

/**
 * Retrofit contract wrapping Internet Archive's public Advanced Search & Metadata endpoints
 * (Kotlin equivalent of `advancedsearch.php` and `/metadata/{identifier}` lookups).
 */
interface InternetArchiveApiService {

    @GET("advancedsearch.php")
    suspend fun searchMovies(
        @Query("q") query: String = InternetArchiveConfig.DEFAULT_FREE_MOVIES_QUERY,
        @Query("fl[]") fields: List<String> = InternetArchiveConfig.SEARCH_FIELDS,
        @Query("sort[]") sort: List<String> = listOf("downloads desc"),
        @Query("rows") rows: Int = 10,
        @Query("page") page: Int = 1,
        @Query("output") output: String = "json"
    ): ArchiveSearchResponseDto

    @GET("metadata/{identifier}")
    suspend fun getItemMetadata(
        @Path("identifier") identifier: String
    ): ArchiveMetadataResponseDto
}

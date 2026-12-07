package com.example.data

import com.example.model.AppLanguage
import com.example.model.AppThemeOption
import com.example.model.DefaultStreamServers
import com.example.model.FavoriteSortOption
import com.example.model.ProfileColorOption
import com.example.model.UserPreferences
import com.example.network.NetworkModule
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@JsonClass(generateAdapter = true)
data class FlixBackupPayload(
    @Json(name = "schemaVersion") val schemaVersion: Int = 1,
    @Json(name = "exportedAt") val exportedAt: Long = System.currentTimeMillis(),
    @Json(name = "appName") val appName: String = "Flix Vision",
    @Json(name = "preferences") val preferences: BackupPreferencesDto = BackupPreferencesDto(),
    @Json(name = "favorites") val favorites: List<BackupFavoriteDto> = emptyList(),
    @Json(name = "watchProgress") val watchProgress: List<BackupWatchProgressDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class BackupPreferencesDto(
    @Json(name = "languageCode") val languageCode: String = AppLanguage.ENGLISH.code,
    @Json(name = "appTheme") val appTheme: String = AppThemeOption.DEFAULT.key,
    @Json(name = "immersiveMode") val immersiveMode: Boolean = false,
    @Json(name = "activeProfileId") val activeProfileId: String = "default_profile",
    @Json(name = "profiles") val profiles: List<StoredProfileDto> = emptyList(),
    @Json(name = "defaultServerId") val defaultServerId: String = DefaultStreamServers.servers.first().id,
    @Json(name = "autoPlayNextEpisode") val autoPlayNextEpisode: Boolean = true,
    @Json(name = "globalSearchEnabled") val globalSearchEnabled: Boolean = false,
    @Json(name = "favoriteSortOption") val favoriteSortOption: String = FavoriteSortOption.MANUAL.key
)

@JsonClass(generateAdapter = true)
data class BackupFavoriteDto(
    @Json(name = "uniqueKey") val uniqueKey: String,
    @Json(name = "mediaId") val mediaId: Int,
    @Json(name = "mediaType") val mediaType: String,
    @Json(name = "title") val title: String,
    @Json(name = "posterUrl") val posterUrl: String? = null,
    @Json(name = "backdropUrl") val backdropUrl: String? = null,
    @Json(name = "releaseYear") val releaseYear: String = "",
    @Json(name = "rating") val rating: Double = 0.0,
    @Json(name = "addedAt") val addedAt: Long = 0L,
    @Json(name = "sortOrder") val sortOrder: Int = 0
)

@JsonClass(generateAdapter = true)
data class BackupWatchProgressDto(
    @Json(name = "progressKey") val progressKey: String,
    @Json(name = "mediaKey") val mediaKey: String,
    @Json(name = "mediaId") val mediaId: Int,
    @Json(name = "mediaType") val mediaType: String,
    @Json(name = "title") val title: String,
    @Json(name = "posterUrl") val posterUrl: String? = null,
    @Json(name = "backdropUrl") val backdropUrl: String? = null,
    @Json(name = "releaseYear") val releaseYear: String = "",
    @Json(name = "rating") val rating: Double = 0.0,
    @Json(name = "seasonNumber") val seasonNumber: Int? = null,
    @Json(name = "episodeNumber") val episodeNumber: Int? = null,
    @Json(name = "episodeTitle") val episodeTitle: String? = null,
    @Json(name = "positionMs") val positionMs: Long = 0L,
    @Json(name = "durationMs") val durationMs: Long = 0L,
    @Json(name = "serverId") val serverId: String = DefaultStreamServers.servers.first().id,
    @Json(name = "updatedAt") val updatedAt: Long = 0L
)

data class BackupSummary(
    val favoritesCount: Int,
    val historyCount: Int,
    val profilesCount: Int
)

/**
 * Off-main-thread JSON serializer/deserializer for local user data Backup & Restore.
 */
object BackupSerializer {
    private val adapter by lazy {
        NetworkModule.moshi.adapter(FlixBackupPayload::class.java).indent("  ")
    }

    suspend fun encode(
        preferences: UserPreferences,
        favorites: List<FavoriteEntity>,
        progress: List<WatchProgressEntity>
    ): String = withContext(Dispatchers.Default) {
        val payload = FlixBackupPayload(
            schemaVersion = 1,
            exportedAt = System.currentTimeMillis(),
            preferences = BackupPreferencesDto(
                languageCode = preferences.language.code,
                appTheme = preferences.appTheme.key,
                immersiveMode = preferences.immersiveMode,
                activeProfileId = preferences.activeProfileId,
                profiles = preferences.profiles.map {
                    StoredProfileDto(it.id, it.name, it.colorKey, it.createdAt)
                },
                defaultServerId = preferences.defaultServerId,
                autoPlayNextEpisode = preferences.autoPlayNextEpisode,
                globalSearchEnabled = preferences.globalSearchEnabled,
                favoriteSortOption = preferences.favoriteSortOption.key
            ),
            favorites = favorites.map {
                BackupFavoriteDto(
                    uniqueKey = it.uniqueKey,
                    mediaId = it.mediaId,
                    mediaType = it.mediaType,
                    title = it.title,
                    posterUrl = it.posterUrl,
                    backdropUrl = it.backdropUrl,
                    releaseYear = it.releaseYear,
                    rating = it.rating,
                    addedAt = it.addedAt,
                    sortOrder = it.sortOrder
                )
            },
            watchProgress = progress.map {
                BackupWatchProgressDto(
                    progressKey = it.progressKey,
                    mediaKey = it.mediaKey,
                    mediaId = it.mediaId,
                    mediaType = it.mediaType,
                    title = it.title,
                    posterUrl = it.posterUrl,
                    backdropUrl = it.backdropUrl,
                    releaseYear = it.releaseYear,
                    rating = it.rating,
                    seasonNumber = it.seasonNumber,
                    episodeNumber = it.episodeNumber,
                    episodeTitle = it.episodeTitle,
                    positionMs = it.positionMs,
                    durationMs = it.durationMs,
                    serverId = it.serverId,
                    updatedAt = it.updatedAt
                )
            }
        )
        adapter.toJson(payload)
    }

    suspend fun decode(json: String): FlixBackupPayload = withContext(Dispatchers.Default) {
        require(json.isNotBlank()) { "Backup file is empty." }
        adapter.fromJson(json) ?: throw IllegalArgumentException("Invalid backup file format.")
    }

    fun toDomainPreferences(dto: BackupPreferencesDto): UserPreferences {
        val profiles = dto.profiles
            .filter { it.id.isNotBlank() && it.name.isNotBlank() }
            .map { it.toDomain() }
        val active = profiles.firstOrNull { it.id == dto.activeProfileId } ?: profiles.firstOrNull()
        return UserPreferences(
            language = AppLanguage.fromCode(dto.languageCode),
            appTheme = AppThemeOption.fromKey(dto.appTheme),
            immersiveMode = dto.immersiveMode,
            activeProfileId = active?.id ?: "default_profile",
            profiles = profiles,
            profileName = active?.name ?: "Flix Vision",
            profileColor = active?.colorOption ?: ProfileColorOption.GREEN,
            defaultServerId = dto.defaultServerId,
            autoPlayNextEpisode = dto.autoPlayNextEpisode,
            globalSearchEnabled = dto.globalSearchEnabled,
            favoriteSortOption = FavoriteSortOption.fromKey(dto.favoriteSortOption)
        )
    }

    fun toFavoriteEntity(dto: BackupFavoriteDto): FavoriteEntity = FavoriteEntity(
        uniqueKey = dto.uniqueKey,
        mediaId = dto.mediaId,
        mediaType = dto.mediaType,
        title = dto.title,
        posterUrl = dto.posterUrl,
        backdropUrl = dto.backdropUrl,
        releaseYear = dto.releaseYear,
        rating = dto.rating,
        addedAt = dto.addedAt,
        sortOrder = dto.sortOrder
    )

    fun toWatchProgressEntity(dto: BackupWatchProgressDto): WatchProgressEntity = WatchProgressEntity(
        progressKey = dto.progressKey,
        mediaKey = dto.mediaKey,
        mediaId = dto.mediaId,
        mediaType = dto.mediaType,
        title = dto.title,
        posterUrl = dto.posterUrl,
        backdropUrl = dto.backdropUrl,
        releaseYear = dto.releaseYear,
        rating = dto.rating,
        seasonNumber = dto.seasonNumber,
        episodeNumber = dto.episodeNumber,
        episodeTitle = dto.episodeTitle,
        positionMs = dto.positionMs,
        durationMs = dto.durationMs,
        serverId = dto.serverId,
        updatedAt = dto.updatedAt
    )
}

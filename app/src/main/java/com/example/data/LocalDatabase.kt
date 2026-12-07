package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import com.example.model.MediaItem
import com.example.model.MediaType
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "favorites")
data class FavoriteEntity(
    @PrimaryKey val uniqueKey: String,
    val mediaId: Int,
    val mediaType: String,
    val title: String,
    val posterUrl: String?,
    val backdropUrl: String?,
    val releaseYear: String,
    val rating: Double,
    val addedAt: Long,
    val sortOrder: Int
) {
    fun toMediaItem(): MediaItem = MediaItem(
        id = mediaId,
        mediaType = MediaType.fromApi(mediaType),
        title = title,
        posterUrl = posterUrl,
        backdropUrl = backdropUrl,
        releaseYear = releaseYear,
        rating = rating
    )
}

@Entity(tableName = "watch_progress")
data class WatchProgressEntity(
    @PrimaryKey val progressKey: String,
    val mediaKey: String,
    val mediaId: Int,
    val mediaType: String,
    val title: String,
    val posterUrl: String?,
    val backdropUrl: String?,
    val releaseYear: String,
    val rating: Double,
    val seasonNumber: Int?,
    val episodeNumber: Int?,
    val episodeTitle: String?,
    val positionMs: Long,
    val durationMs: Long,
    val serverId: String,
    val updatedAt: Long
) {
    val progressFraction: Float
        get() = if (durationMs > 0L) {
            (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
        } else 0f

    fun toMediaItem(): MediaItem = MediaItem(
        id = mediaId,
        mediaType = MediaType.fromApi(mediaType),
        title = title,
        posterUrl = posterUrl,
        backdropUrl = backdropUrl,
        releaseYear = releaseYear,
        rating = rating,
        progressFraction = progressFraction,
        lastPositionMs = positionMs,
        durationMs = durationMs,
        lastSeasonNumber = seasonNumber,
        lastEpisodeNumber = episodeNumber
    )

    companion object {
        fun keyFor(mediaId: Int, mediaType: MediaType, season: Int? = null, episode: Int? = null): String =
            if (mediaType == MediaType.TV && season != null && episode != null) {
                "tv_${mediaId}_s${season}_e${episode}"
            } else {
                "${mediaType.apiValue}_$mediaId"
            }

        fun mediaKeyFor(mediaId: Int, mediaType: MediaType): String = "${mediaType.apiValue}_$mediaId"
    }
}

@Dao
interface FavoriteDao {
    @Query("SELECT * FROM favorites ORDER BY sortOrder ASC, addedAt DESC")
    fun observeAllFavorites(): Flow<List<FavoriteEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM favorites WHERE uniqueKey = :uniqueKey)")
    fun observeIsFavorite(uniqueKey: String): Flow<Boolean>

    @Query("SELECT EXISTS(SELECT 1 FROM favorites WHERE uniqueKey = :uniqueKey)")
    suspend fun isFavorite(uniqueKey: String): Boolean

    @Query("SELECT COALESCE(MAX(sortOrder), -1) + 1 FROM favorites")
    suspend fun getNextSortOrder(): Int

    @Query("SELECT * FROM favorites ORDER BY sortOrder ASC, addedAt DESC")
    suspend fun getAllFavoritesOnce(): List<FavoriteEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFavorite(entity: FavoriteEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFavorites(entities: List<FavoriteEntity>)

    @Query("UPDATE favorites SET sortOrder = :sortOrder WHERE uniqueKey = :uniqueKey")
    suspend fun updateSortOrder(uniqueKey: String, sortOrder: Int)

    @Transaction
    suspend fun updateSortOrders(orderedUniqueKeys: List<String>) {
        orderedUniqueKeys.forEachIndexed { index, key ->
            updateSortOrder(key, index)
        }
    }

    @Query("DELETE FROM favorites WHERE uniqueKey = :uniqueKey")
    suspend fun deleteByKey(uniqueKey: String)

    @Query("DELETE FROM favorites")
    suspend fun clearAll()
}

@Dao
interface WatchProgressDao {
    @Query("SELECT * FROM watch_progress ORDER BY updatedAt DESC")
    fun observeAllProgress(): Flow<List<WatchProgressEntity>>

    @Query("SELECT * FROM watch_progress WHERE mediaKey = :mediaKey ORDER BY updatedAt DESC")
    fun observeProgressForMedia(mediaKey: String): Flow<List<WatchProgressEntity>>

    @Query("SELECT * FROM watch_progress WHERE progressKey = :progressKey LIMIT 1")
    suspend fun getProgress(progressKey: String): WatchProgressEntity?

    @Query("SELECT * FROM watch_progress ORDER BY updatedAt DESC")
    suspend fun getAllProgressOnce(): List<WatchProgressEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProgress(entity: WatchProgressEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProgressList(entities: List<WatchProgressEntity>)

    @Query("DELETE FROM watch_progress WHERE mediaKey = :mediaKey")
    suspend fun deleteForMedia(mediaKey: String)

    @Query("DELETE FROM watch_progress")
    suspend fun clearAll()
}

@Database(
    entities = [FavoriteEntity::class, WatchProgressEntity::class],
    version = 1,
    exportSchema = false
)
abstract class FlixDatabase : RoomDatabase() {
    abstract fun favoriteDao(): FavoriteDao
    abstract fun watchProgressDao(): WatchProgressDao

    companion object {
        @Volatile
        private var INSTANCE: FlixDatabase? = null

        fun getInstance(context: Context): FlixDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    FlixDatabase::class.java,
                    "flix_vision_local.db"
                ).fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

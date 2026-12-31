package com.cliuwu.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface LibraryDao {
    @Query("SELECT * FROM favorite_media ORDER BY createdAt DESC")
    fun observeFavorites(): Flow<List<FavoriteEntity>>

    @Query("SELECT * FROM watch_progress WHERE positionMs > 0 ORDER BY updatedAt DESC")
    fun observeProgress(): Flow<List<WatchProgressEntity>>

    @Query("SELECT * FROM watch_history ORDER BY watchedAt DESC LIMIT 100")
    fun observeHistory(): Flow<List<WatchHistoryEntity>>

    @Query(
        "SELECT EXISTS(SELECT 1 FROM favorite_media WHERE mediaId = :mediaId AND mediaType = :mediaType)",
    )
    suspend fun isFavorite(mediaId: String, mediaType: String): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFavorite(entity: FavoriteEntity)

    @Query("DELETE FROM favorite_media WHERE mediaId = :mediaId AND mediaType = :mediaType")
    suspend fun deleteFavorite(mediaId: String, mediaType: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProgress(entity: WatchProgressEntity)

    @Query("DELETE FROM watch_progress WHERE videoId = :videoId")
    suspend fun deleteProgress(videoId: String)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertHistoryIfAbsent(entity: WatchHistoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHistory(entity: WatchHistoryEntity)

    @Query(
        "DELETE FROM watch_progress WHERE mediaId = :mediaId AND mediaType = :mediaType AND videoId != :keepVideoId",
    )
    suspend fun deleteProgressForMedia(mediaId: String, mediaType: String, keepVideoId: String)

    @Query("DELETE FROM watch_progress")
    suspend fun clearProgress()

    @Query("DELETE FROM watch_history")
    suspend fun clearHistory()
}

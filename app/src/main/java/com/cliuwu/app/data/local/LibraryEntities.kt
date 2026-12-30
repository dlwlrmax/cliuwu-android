package com.cliuwu.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "favorite_media", primaryKeys = ["mediaId", "mediaType"])
data class FavoriteEntity(
    val mediaId: String,
    val mediaType: String,
    val title: String,
    val year: Int,
    val meta: String,
    val artStyle: String,
    val posterUrl: String?,
    val backdropUrl: String?,
    val createdAt: Long,
)

@Entity(tableName = "watch_progress")
data class WatchProgressEntity(
    @PrimaryKey val videoId: String,
    val mediaId: String,
    val mediaType: String,
    val title: String,
    val episodeLabel: String,
    val artStyle: String,
    val posterUrl: String?,
    val backdropUrl: String?,
    val positionMs: Long,
    val durationMs: Long,
    val updatedAt: Long,
)

@Entity(tableName = "watch_history")
data class WatchHistoryEntity(
    @PrimaryKey val videoId: String,
    val mediaId: String,
    val mediaType: String,
    val title: String,
    val episodeLabel: String,
    val artStyle: String,
    val posterUrl: String?,
    val backdropUrl: String?,
    val positionMs: Long,
    val durationMs: Long,
    val completed: Boolean,
    val watchedAt: Long,
)

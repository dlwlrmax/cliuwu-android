package com.cliuwu.app.data.repository

import com.cliuwu.app.data.ArtStyle
import com.cliuwu.app.data.account.StremioLibraryItem
import com.cliuwu.app.data.MediaItem
import com.cliuwu.app.data.formatTime
import com.cliuwu.app.data.local.FavoriteEntity
import com.cliuwu.app.data.local.LibraryDao
import com.cliuwu.app.data.local.WatchHistoryEntity
import com.cliuwu.app.data.local.WatchProgressEntity
import com.cliuwu.app.player.PlaybackResume
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

interface PlaybackLibrary {
    fun recordStarted(selection: PlaybackSelection, durationMs: Long)
    fun recordProgress(selection: PlaybackSelection, positionMs: Long, durationMs: Long)
    fun recordCompleted(selection: PlaybackSelection, durationMs: Long)
    fun clearProgress(selection: PlaybackSelection)

    companion object {
        val NoOp = object : PlaybackLibrary {
            override fun recordStarted(selection: PlaybackSelection, durationMs: Long) = Unit
            override fun recordProgress(
                selection: PlaybackSelection,
                positionMs: Long,
                durationMs: Long,
            ) = Unit
            override fun recordCompleted(selection: PlaybackSelection, durationMs: Long) = Unit
            override fun clearProgress(selection: PlaybackSelection) = Unit
        }
    }
}

data class LibraryFavorite(
    val mediaId: String,
    val mediaType: String,
    val title: String,
    val year: Int,
    val meta: String,
    val artStyle: ArtStyle,
    val posterUrl: String?,
    val backdropUrl: String?,
    val createdAt: Long,
) {
    fun toMediaItem(): MediaItem = MediaItem(
        id = mediaId,
        title = title,
        year = year,
        rating = 0.0,
        meta = meta,
        synopsis = "",
        style = artStyle,
        type = mediaType,
        posterUrl = posterUrl,
        backdropUrl = backdropUrl,
    )
}

data class ContinueWatchingItem(
    val videoId: String,
    val mediaId: String,
    val mediaType: String,
    val title: String,
    val episodeLabel: String,
    val artStyle: ArtStyle,
    val posterUrl: String?,
    val backdropUrl: String?,
    val positionMs: Long,
    val durationMs: Long,
    val updatedAt: Long,
) {
    val progress: Float
        get() = if (durationMs <= 0L) {
            0f
        } else {
            (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
        }

    fun toMediaItem(): MediaItem = MediaItem(
        id = mediaId,
        title = title,
        year = 0,
        rating = 0.0,
        meta = "Tiếp tục xem",
        synopsis = "",
        style = artStyle,
        progress = progress,
        progressLabel = "$episodeLabel · còn ${
            formatTime((durationMs - positionMs).coerceAtLeast(0L).div(1000).toInt())
        }",
        type = mediaType,
        posterUrl = posterUrl,
        backdropUrl = backdropUrl,
    )
}

data class HistoryItem(
    val videoId: String,
    val mediaId: String,
    val mediaType: String,
    val title: String,
    val episodeLabel: String,
    val artStyle: ArtStyle,
    val posterUrl: String?,
    val backdropUrl: String?,
    val positionMs: Long,
    val durationMs: Long,
    val completed: Boolean,
    val watchedAt: Long,
) {
    fun toMediaItem(): MediaItem = MediaItem(
        id = mediaId,
        title = title,
        year = 0,
        rating = 0.0,
        meta = if (completed) "Đã xem" else "Lịch sử xem",
        synopsis = "",
        style = artStyle,
        progress = if (completed || durationMs <= 0L) null else {
            (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
        },
        progressLabel = if (completed) "Đã xem" else episodeLabel,
        type = mediaType,
        posterUrl = posterUrl,
        backdropUrl = backdropUrl,
    )
}

class LibraryRepository(
    private val dao: LibraryDao,
    scope: CoroutineScope,
    private val now: () -> Long = { System.currentTimeMillis() },
) : PlaybackLibrary {
    private val queue = Channel<suspend () -> Unit>(Channel.UNLIMITED)
    private val favoriteMutex = Mutex()

    init {
        scope.launch {
            for (work in queue) {
                runCatching { work() }
            }
        }
    }

    fun observeFavorites(): Flow<List<LibraryFavorite>> =
        dao.observeFavorites().map { entities -> entities.map(::toFavorite) }

    fun observeContinueWatching(): Flow<List<ContinueWatchingItem>> =
        dao.observeProgress().map { entities ->
            entities
                .filter { it.durationMs > 0L && PlaybackResume.shouldSave(it.positionMs, it.durationMs) }
                .map(::toContinueWatching)
        }

    fun observeHistory(): Flow<List<HistoryItem>> =
        dao.observeHistory().map { entities -> entities.map(::toHistory) }

    fun observeIsFavorite(mediaId: String, mediaType: String): Flow<Boolean> =
        observeFavorites()
            .map { favorites -> favorites.any { it.mediaId == mediaId && it.mediaType == mediaType } }
            .distinctUntilChanged()

    suspend fun isFavorite(mediaId: String, mediaType: String): Boolean =
        dao.isFavorite(mediaId, mediaType)

    suspend fun setFavorite(media: MediaItem, favorite: Boolean) {
        favoriteMutex.withLock {
            if (favorite) {
                dao.upsertFavorite(toFavoriteEntity(media))
            } else {
                dao.deleteFavorite(media.id, media.type)
            }
        }
    }

    suspend fun toggleFavorite(media: MediaItem): Boolean {
        return favoriteMutex.withLock {
            val target = !dao.isFavorite(media.id, media.type)
            if (target) {
                dao.upsertFavorite(toFavoriteEntity(media))
            } else {
                dao.deleteFavorite(media.id, media.type)
            }
            target
        }
    }

    fun toggleFavoriteAsync(media: MediaItem) {
        queue.trySend { toggleFavorite(media) }
    }

    override fun recordStarted(selection: PlaybackSelection, durationMs: Long) {
        val timestamp = now()
        queue.trySend {
            dao.deleteProgressForMedia(selection.mediaId, selection.mediaType, selection.videoId)
            dao.insertHistoryIfAbsent(
                toHistoryEntity(selection, 0L, durationMs, completed = false, timestamp),
            )
        }
    }

    override fun recordProgress(selection: PlaybackSelection, positionMs: Long, durationMs: Long) {
        if (durationMs <= 0L || !PlaybackResume.shouldSave(positionMs, durationMs)) return
        val timestamp = now()
        queue.trySend {
            dao.deleteProgressForMedia(selection.mediaId, selection.mediaType, selection.videoId)
            dao.upsertProgress(toProgressEntity(selection, positionMs, durationMs, timestamp))
            dao.upsertHistory(toHistoryEntity(selection, positionMs, durationMs, completed = false, timestamp))
        }
    }

    override fun recordCompleted(selection: PlaybackSelection, durationMs: Long) {
        val timestamp = now()
        queue.trySend {
            dao.deleteProgress(selection.videoId)
            dao.upsertHistory(
                toHistoryEntity(selection, durationMs.coerceAtLeast(0L), durationMs, completed = true, timestamp),
            )
        }
    }

    override fun clearProgress(selection: PlaybackSelection) {
        queue.trySend {
            dao.deleteProgressForMedia(selection.mediaId, selection.mediaType, selection.videoId)
        }
    }

    private suspend fun runQueued(work: suspend () -> Unit) {
        val done = CompletableDeferred<Unit>()
        queue.trySend {
            try {
                work()
                done.complete(Unit)
            } catch (error: Exception) {
                done.completeExceptionally(error)
            }
        }
        done.await()
    }

    suspend fun clearWatchData() {
        runQueued {
            dao.clearProgress()
            dao.clearHistory()
        }
    }

    suspend fun importRemoteFavorite(item: StremioLibraryItem) {
        runQueued {
            favoriteMutex.withLock {
                if (dao.isFavorite(item.id, item.type)) return@withLock
                dao.upsertFavorite(
                    FavoriteEntity(
                        mediaId = item.id,
                        mediaType = item.type,
                        title = item.name,
                        year = 0,
                        meta = "Stremio",
                        artStyle = ArtStyle.AmberNight.name,
                        posterUrl = item.posterUrl,
                        backdropUrl = null,
                        createdAt = item.lastModifiedMs ?: now(),
                    ),
                )
            }
        }
    }

    suspend fun importRemoteProgress(item: StremioLibraryItem) {
        val videoId = item.videoId ?: return
        runQueued {
            val timestamp = item.lastModifiedMs ?: now()
            val durationMs = item.durationMs
            val positionMs = item.positionMs
            val existingProgress = dao.observeProgress().first().firstOrNull { it.videoId == videoId }
            val existingHistory = dao.observeHistory().first().firstOrNull { it.videoId == videoId }
            if (existingProgress != null && existingProgress.updatedAt > timestamp) return@runQueued
            val nearEnd = durationMs > 0L && PlaybackResume.shouldClear(positionMs, durationMs)
            val completed = item.flaggedWatched || nearEnd
            if (!completed && PlaybackResume.shouldSave(positionMs, durationMs)) {
                if (existingHistory != null && existingHistory.watchedAt > timestamp) return@runQueued
                val title = existingProgress?.title ?: item.name
                val episodeLabel = existingProgress?.episodeLabel ?: "Tập đang xem"
                val artStyle = existingProgress?.artStyle ?: ArtStyle.AmberNight.name
                val poster = existingProgress?.posterUrl ?: item.posterUrl
                val backdrop = existingProgress?.backdropUrl
                dao.deleteProgressForMedia(item.id, item.type, videoId)
                dao.upsertProgress(
                    WatchProgressEntity(
                        videoId = videoId,
                        mediaId = item.id,
                        mediaType = item.type,
                        title = title,
                        episodeLabel = episodeLabel,
                        artStyle = artStyle,
                        posterUrl = poster,
                        backdropUrl = backdrop,
                        positionMs = positionMs,
                        durationMs = durationMs,
                        updatedAt = timestamp,
                    ),
                )
                dao.upsertHistory(
                    WatchHistoryEntity(
                        videoId = videoId,
                        mediaId = item.id,
                        mediaType = item.type,
                        title = title,
                        episodeLabel = episodeLabel,
                        artStyle = artStyle,
                        posterUrl = poster,
                        backdropUrl = backdrop,
                        positionMs = positionMs,
                        durationMs = durationMs,
                        completed = false,
                        watchedAt = timestamp,
                    ),
                )
            } else if (completed) {
                if (existingHistory != null && existingHistory.watchedAt > timestamp) return@runQueued
                val title = existingHistory?.title ?: item.name
                val episodeLabel = existingHistory?.episodeLabel ?: "Đã xem"
                val artStyle = existingHistory?.artStyle ?: ArtStyle.AmberNight.name
                val poster = existingHistory?.posterUrl ?: item.posterUrl
                val backdrop = existingHistory?.backdropUrl
                dao.deleteProgress(videoId)
                dao.upsertHistory(
                    WatchHistoryEntity(
                        videoId = videoId,
                        mediaId = item.id,
                        mediaType = item.type,
                        title = title,
                        episodeLabel = episodeLabel,
                        artStyle = artStyle,
                        posterUrl = poster,
                        backdropUrl = backdrop,
                        positionMs = durationMs,
                        durationMs = durationMs,
                        completed = true,
                        watchedAt = timestamp,
                    ),
                )
            }
        }
    }

    private fun toFavoriteEntity(media: MediaItem): FavoriteEntity = FavoriteEntity(
        mediaId = media.id,
        mediaType = media.type,
        title = media.title,
        year = media.year,
        meta = media.meta,
        artStyle = media.style.name,
        posterUrl = media.posterUrl,
        backdropUrl = media.backdropUrl,
        createdAt = now(),
    )

    private fun toProgressEntity(
        selection: PlaybackSelection,
        positionMs: Long,
        durationMs: Long,
        timestamp: Long,
    ): WatchProgressEntity = WatchProgressEntity(
        videoId = selection.videoId,
        mediaId = selection.mediaId,
        mediaType = selection.mediaType,
        title = selection.mediaTitle,
        episodeLabel = selection.episodeLabel,
        artStyle = selection.artStyle.name,
        posterUrl = selection.posterUrl,
        backdropUrl = selection.backdropUrl,
        positionMs = positionMs,
        durationMs = durationMs,
        updatedAt = timestamp,
    )

    private fun toHistoryEntity(
        selection: PlaybackSelection,
        positionMs: Long,
        durationMs: Long,
        completed: Boolean,
        timestamp: Long,
    ): WatchHistoryEntity = WatchHistoryEntity(
        videoId = selection.videoId,
        mediaId = selection.mediaId,
        mediaType = selection.mediaType,
        title = selection.mediaTitle,
        episodeLabel = selection.episodeLabel,
        artStyle = selection.artStyle.name,
        posterUrl = selection.posterUrl,
        backdropUrl = selection.backdropUrl,
        positionMs = positionMs,
        durationMs = durationMs,
        completed = completed,
        watchedAt = timestamp,
    )

    private fun toFavorite(entity: FavoriteEntity): LibraryFavorite = LibraryFavorite(
        mediaId = entity.mediaId,
        mediaType = entity.mediaType,
        title = entity.title,
        year = entity.year,
        meta = entity.meta,
        artStyle = parseArtStyle(entity.artStyle),
        posterUrl = entity.posterUrl,
        backdropUrl = entity.backdropUrl,
        createdAt = entity.createdAt,
    )

    private fun toContinueWatching(entity: WatchProgressEntity): ContinueWatchingItem =
        ContinueWatchingItem(
            videoId = entity.videoId,
            mediaId = entity.mediaId,
            mediaType = entity.mediaType,
            title = entity.title,
            episodeLabel = entity.episodeLabel,
            artStyle = parseArtStyle(entity.artStyle),
            posterUrl = entity.posterUrl,
            backdropUrl = entity.backdropUrl,
            positionMs = entity.positionMs,
            durationMs = entity.durationMs,
            updatedAt = entity.updatedAt,
        )

    private fun toHistory(entity: WatchHistoryEntity): HistoryItem = HistoryItem(
        videoId = entity.videoId,
        mediaId = entity.mediaId,
        mediaType = entity.mediaType,
        title = entity.title,
        episodeLabel = entity.episodeLabel,
        artStyle = parseArtStyle(entity.artStyle),
        posterUrl = entity.posterUrl,
        backdropUrl = entity.backdropUrl,
        positionMs = entity.positionMs,
        durationMs = entity.durationMs,
        completed = entity.completed,
        watchedAt = entity.watchedAt,
    )

    private fun parseArtStyle(value: String): ArtStyle =
        ArtStyle.entries.firstOrNull { it.name == value } ?: ArtStyle.AmberNight
}

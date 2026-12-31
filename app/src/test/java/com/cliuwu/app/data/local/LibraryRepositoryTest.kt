package com.cliuwu.app.data.local

import com.cliuwu.app.data.ArtStyle
import com.cliuwu.app.data.MediaItem
import com.cliuwu.app.data.repository.LibraryRepository
import com.cliuwu.app.data.repository.PlaybackEpisode
import com.cliuwu.app.data.repository.PlaybackSelection
import com.cliuwu.app.data.repository.StreamOptionSupport.streamOption
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LibraryRepositoryTest {

    @Test
    fun favoritesPersistThroughDaoAndToggleOnAndOff() = runTest {
        val dao = FakeLibraryDao()
        val clock = 1_000L
        val repository = LibraryRepository(dao, backgroundScope, now = { clock })
        val media = favoriteMedia()

        assertFalse(repository.isFavorite(media.id, media.type))

        assertTrue(repository.toggleFavorite(media))
        assertTrue(repository.isFavorite(media.id, media.type))
        val favorites = repository.observeFavorites().first()
        assertEquals(1, favorites.size)
        assertEquals("Title", favorites.single().title)
        assertEquals(ArtStyle.AmberNight, favorites.single().artStyle)

        val recreated = LibraryRepository(dao, backgroundScope, now = { clock + 1 })
        assertEquals(1, recreated.observeFavorites().first().size)

        assertFalse(recreated.toggleFavorite(media))
        assertFalse(recreated.isFavorite(media.id, media.type))
        assertTrue(recreated.observeFavorites().first().isEmpty())
    }

    @Test
    fun playbackProgressCreatesContinueWatchingAndHistory() = runTest {
        val dao = FakeLibraryDao()
        val repository = LibraryRepository(dao, backgroundScope, now = { 5_000L })
        val selection = selection(videoId = "tt1:1:1", label = "S01E01")

        repository.recordStarted(selection, durationMs = 600_000L)
        repository.recordProgress(selection, positionMs = 60_000L, durationMs = 600_000L)
        runCurrent()

        val continueWatching = repository.observeContinueWatching().first()
        assertEquals(1, continueWatching.size)
        assertEquals("tt1:1:1", continueWatching.single().videoId)
        assertEquals("https://poster.test/tt1.jpg", continueWatching.single().posterUrl)
        assertEquals(0.1f, continueWatching.single().progress, 0.0001f)
        assertEquals("S01E01", continueWatching.single().toMediaItem().progressLabel?.substringBefore(" ·"))

        val history = repository.observeHistory().first()
        assertEquals(1, history.size)
        assertFalse(history.single().completed)
        assertEquals(60_000L, history.single().positionMs)
    }

    @Test
    fun completedPlaybackRemovesContinueWatchingButKeepsHistory() = runTest {
        val dao = FakeLibraryDao()
        val repository = LibraryRepository(dao, backgroundScope, now = { 9_000L })
        val selection = selection(videoId = "tt1:1:1", label = "S01E01")

        repository.recordStarted(selection, durationMs = 600_000L)
        repository.recordProgress(selection, positionMs = 60_000L, durationMs = 600_000L)
        repository.recordCompleted(selection, durationMs = 600_000L)
        runCurrent()

        assertTrue(repository.observeContinueWatching().first().isEmpty())
        val history = repository.observeHistory().first()
        assertEquals(1, history.size)
        assertTrue(history.single().completed)
        assertEquals("S01E01", history.single().episodeLabel)
    }

    @Test
    fun switchingEpisodesReplacesStaleContinueWatchingProgress() = runTest {
        val dao = FakeLibraryDao()
        val repository = LibraryRepository(dao, backgroundScope, now = { 5_000L })
        val episode1 = selection(videoId = "tt1:1:1", label = "S01E01")
        val episode2 = selection(videoId = "tt1:1:2", label = "S01E02")

        repository.recordStarted(episode1, durationMs = 600_000L)
        repository.recordProgress(episode1, positionMs = 60_000L, durationMs = 600_000L)
        repository.recordStarted(episode2, durationMs = 600_000L)
        repository.recordProgress(episode2, positionMs = 30_000L, durationMs = 600_000L)
        runCurrent()

        val continueWatching = repository.observeContinueWatching().first()
        assertEquals(1, continueWatching.size)
        assertEquals("tt1:1:2", continueWatching.single().videoId)
        assertEquals(2, repository.observeHistory().first().size)
    }

    @Test
    fun startingAgainDoesNotResetExistingHistoryProgress() = runTest {
        val dao = FakeLibraryDao()
        val repository = LibraryRepository(dao, backgroundScope, now = { 5_000L })
        val selection = selection(videoId = "tt1:1:1", label = "S01E01")

        repository.recordStarted(selection, durationMs = 600_000L)
        repository.recordProgress(selection, positionMs = 60_000L, durationMs = 600_000L)
        repository.recordStarted(selection, durationMs = 600_000L)
        runCurrent()

        val history = repository.observeHistory().first().single()
        assertEquals(60_000L, history.positionMs)
        assertFalse(history.completed)
    }

    @Test
    fun storedRowsDoNotContainStreamUrlOrHeaders() = runTest {
        val dao = FakeLibraryDao()
        val repository = LibraryRepository(dao, backgroundScope, now = { 5_000L })
        val selection = PlaybackSelection(
            mediaId = "tt1",
            mediaType = "series",
            mediaTitle = "Test Show",
            episodeLabel = "S01E01",
            artStyle = ArtStyle.AmberNight,
            backdropUrl = null,
            videoId = "tt1:1:1",
            stream = streamOption("https://stream.test/video.mkv?token=secret-stream-token"),
            subtitles = emptyList(),
        )

        repository.recordStarted(selection, durationMs = 600_000L)
        repository.recordProgress(selection, positionMs = 60_000L, durationMs = 600_000L)
        repository.recordCompleted(selection, durationMs = 600_000L)
        runCurrent()

        val stored = listOf(
            dao.progress.value.toString(),
            dao.history.value.toString(),
            dao.favorites.value.toString(),
        ).joinToString("\n")
        assertFalse(stored.contains("stream.test"))
        assertFalse(stored.contains("secret-stream-token"))
        assertFalse(stored.contains("Authorization"))
    }

    @Test
    fun zeroDurationProgressIsIgnored() = runTest {
        val dao = FakeLibraryDao()
        val repository = LibraryRepository(dao, backgroundScope, now = { 5_000L })

        repository.recordProgress(
            selection("tt1:1:1", "S01E01"),
            positionMs = 60_000L,
            durationMs = 0L,
        )
        runCurrent()

        assertNull(dao.progress.value.firstOrNull())
        assertTrue(repository.observeContinueWatching().first().isEmpty())
    }

    @Test
    fun asyncTogglesAreSerialized() = runTest {
        val dao = FakeLibraryDao()
        val repository = LibraryRepository(dao, backgroundScope, now = { 1_000L })
        val media = favoriteMedia()

        repository.toggleFavoriteAsync(media)
        repository.toggleFavoriteAsync(media)
        runCurrent()

        assertFalse(repository.isFavorite(media.id, media.type))
    }

    @Test
    fun nearEndProgressIsNotShownAsContinueWatching() = runTest {
        val dao = FakeLibraryDao()
        val repository = LibraryRepository(dao, backgroundScope, now = { 9_000L })

        repository.recordProgress(
            selection("tt1:1:1", "S01E01"),
            positionMs = 590_000L,
            durationMs = 600_000L,
        )
        runCurrent()

        assertTrue(repository.observeContinueWatching().first().isEmpty())
        assertNull(dao.progress.value.firstOrNull())
    }

    @Test
    fun clearWatchDataRemovesProgressAndHistory() = runTest {
        val dao = FakeLibraryDao()
        val repository = LibraryRepository(dao, backgroundScope, now = { 5_000L })
        val selection = selection("tt1:1:1", "S01E01")
        repository.recordStarted(selection, durationMs = 600_000L)
        repository.recordProgress(selection, positionMs = 60_000L, durationMs = 600_000L)
        runCurrent()

        repository.clearWatchData()

        assertTrue(dao.progress.value.isEmpty())
        assertTrue(dao.history.value.isEmpty())
    }

    @Test
    fun importRemoteProgressAndCompletionUsesStremioState() = runTest {
        val dao = FakeLibraryDao()
        val repository = LibraryRepository(dao, backgroundScope, now = { 5_000L })
        val item = com.cliuwu.app.data.account.StremioLibraryItem(
            id = "tt1",
            name = "Remote Show",
            type = "series",
            posterUrl = "https://poster.test/remote.jpg",
            videoId = "tt1:1:1",
            positionMs = 120_000L,
            durationMs = 600_000L,
            timesWatched = 0,
            flaggedWatched = false,
            lastModifiedMs = 123_000L,
            removed = false,
        )

        repository.importRemoteFavorite(item)
        repository.importRemoteProgress(item)

        assertEquals(1, dao.favorites.value.size)
        assertEquals("Remote Show", repository.observeContinueWatching().first().single().title)
        assertEquals(120_000L, dao.progress.value.single().positionMs)
        assertEquals(123_000L, dao.history.value.single().watchedAt)

        repository.importRemoteProgress(item.copy(flaggedWatched = true))
        assertTrue(dao.progress.value.isEmpty())
        assertTrue(dao.history.value.single().completed)
    }

    @Test
    fun remoteShortProgressBelowFiveSecondsIsNotMarkedCompleted() = runTest {
        val dao = FakeLibraryDao()
        val repository = LibraryRepository(dao, backgroundScope, now = { 5_000L })
        val item = com.cliuwu.app.data.account.StremioLibraryItem(
            id = "tt1",
            name = "Remote Show",
            type = "series",
            posterUrl = null,
            videoId = "tt1:1:1",
            positionMs = 1_000L,
            durationMs = 600_000L,
            timesWatched = 0,
            flaggedWatched = false,
            lastModifiedMs = null,
            removed = false,
        )

        repository.importRemoteProgress(item)

        assertTrue(dao.progress.value.isEmpty())
        assertTrue(dao.history.value.none { it.completed })
    }

    @Test
    fun remoteImportPreservesExistingFavoriteAndNewerLocalProgress() = runTest {
        val dao = FakeLibraryDao()
        val repository = LibraryRepository(dao, backgroundScope, now = { 5_000L })
        val selection = selection(videoId = "tt1:1:1", label = "S01E01")
        repository.setFavorite(favoriteMedia().copy(meta = "Local Meta", style = ArtStyle.OceanDusk), true)
        repository.recordStarted(selection, durationMs = 600_000L)
        repository.recordProgress(selection, positionMs = 300_000L, durationMs = 600_000L)
        runCurrent()
        val item = com.cliuwu.app.data.account.StremioLibraryItem(
            id = "tt1",
            name = "Remote Show",
            type = "series",
            posterUrl = null,
            videoId = "tt1:1:1",
            positionMs = 60_000L,
            durationMs = 600_000L,
            timesWatched = 0,
            flaggedWatched = false,
            lastModifiedMs = 1_000L,
            removed = false,
        )

        repository.importRemoteFavorite(item)
        repository.importRemoteProgress(item)

        assertEquals("Local Meta", dao.favorites.value.single().meta)
        assertEquals(300_000L, dao.progress.value.single().positionMs)
    }

    private fun favoriteMedia() = MediaItem(
        id = "tt1",
        title = "Title",
        year = 2026,
        rating = 8.4,
        meta = "2026 · Sci-Fi",
        synopsis = "Synopsis",
        style = ArtStyle.AmberNight,
        type = "series",
        posterUrl = "https://poster.test/tt1.jpg",
        backdropUrl = "https://back.test/tt1.jpg",
    )

    private fun selection(videoId: String, label: String) = PlaybackSelection(
        mediaId = "tt1",
        mediaType = "series",
        mediaTitle = "Test Show",
        episodeLabel = label,
        artStyle = ArtStyle.AmberNight,
        backdropUrl = "https://back.test/tt1.jpg",
        posterUrl = "https://poster.test/tt1.jpg",
        videoId = videoId,
        stream = streamOption("https://stream.test/video.mkv"),
        subtitles = emptyList(),
        nextEpisodes = listOf(PlaybackEpisode("tt1:1:2", "S01E02")),
    )
}

private class FakeLibraryDao : LibraryDao {
    val favorites = MutableStateFlow<List<FavoriteEntity>>(emptyList())
    val progress = MutableStateFlow<List<WatchProgressEntity>>(emptyList())
    val history = MutableStateFlow<List<WatchHistoryEntity>>(emptyList())

    override fun observeFavorites(): Flow<List<FavoriteEntity>> = favorites
    override fun observeProgress(): Flow<List<WatchProgressEntity>> = progress
    override fun observeHistory(): Flow<List<WatchHistoryEntity>> = history

    override suspend fun isFavorite(mediaId: String, mediaType: String): Boolean =
        favorites.value.any { it.mediaId == mediaId && it.mediaType == mediaType }

    override suspend fun upsertFavorite(entity: FavoriteEntity) {
        favorites.value = favorites.value.filterNot {
            it.mediaId == entity.mediaId && it.mediaType == entity.mediaType
        } + entity
    }

    override suspend fun deleteFavorite(mediaId: String, mediaType: String) {
        favorites.value = favorites.value.filterNot {
            it.mediaId == mediaId && it.mediaType == mediaType
        }
    }

    override suspend fun upsertProgress(entity: WatchProgressEntity) {
        progress.value = progress.value.filterNot { it.videoId == entity.videoId } + entity
    }

    override suspend fun deleteProgress(videoId: String) {
        progress.value = progress.value.filterNot { it.videoId == videoId }
    }

    override suspend fun insertHistoryIfAbsent(entity: WatchHistoryEntity) {
        if (history.value.none { it.videoId == entity.videoId }) {
            history.value = history.value + entity
        }
    }

    override suspend fun upsertHistory(entity: WatchHistoryEntity) {
        history.value = history.value.filterNot { it.videoId == entity.videoId } + entity
    }

    override suspend fun deleteProgressForMedia(
        mediaId: String,
        mediaType: String,
        keepVideoId: String,
    ) {
        progress.value = progress.value.filterNot {
            it.mediaId == mediaId && it.mediaType == mediaType && it.videoId != keepVideoId
        }
    }

    override suspend fun clearProgress() {
        progress.value = emptyList()
    }

    override suspend fun clearHistory() {
        history.value = emptyList()
    }
}

package com.cliuwu.app.data.local

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.util.UUID
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CliuwuDatabaseInstrumentedTest {
    private lateinit var context: Context
    private val databaseName = "instrumented-${UUID.randomUUID()}.db"
    private var database: CliuwuDatabase? = null

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase(databaseName)
    }

    @After
    fun tearDown() {
        database?.close()
        database = null
        context.deleteDatabase(databaseName)
    }

    @Test
    fun migrationFromV1PreservesAddonsAndCreatesLibraryTables() = runBlocking {
        val dbFile = context.getDatabasePath(databaseName)
        dbFile.parentFile?.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(dbFile, null).use { db ->
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `addons` (
                    `baseUrl` TEXT NOT NULL,
                    `manifestId` TEXT NOT NULL,
                    `name` TEXT NOT NULL,
                    `description` TEXT NOT NULL,
                    `version` TEXT NOT NULL,
                    `manifestJson` TEXT NOT NULL,
                    `enabled` INTEGER NOT NULL,
                    `position` INTEGER NOT NULL,
                    PRIMARY KEY(`baseUrl`)
                )
                """.trimIndent(),
            )
            db.execSQL(
                "INSERT INTO addons VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                arrayOf<Any>(
                    "https://addon.test/manifest.json",
                    "manifest-id",
                    "Test Addon",
                    "description",
                    "1.0.0",
                    "{}",
                    1,
                    0,
                ),
            )
            db.version = 1
        }

        val migrated = Room.databaseBuilder(context, CliuwuDatabase::class.java, databaseName)
            .addMigrations(CliuwuDatabase.MIGRATION_1_2)
            .build()
        database = migrated

        val addons = migrated.addonDao().getAll()
        assertEquals(1, addons.size)
        assertEquals("https://addon.test/manifest.json", addons.single().baseUrl)
        assertEquals("Test Addon", addons.single().name)

        val dao = migrated.libraryDao()
        val favorite = FavoriteEntity(
            mediaId = "tt123",
            mediaType = "series",
            title = "Test Show",
            year = 2026,
            meta = "meta",
            artStyle = "CINEMATIC",
            posterUrl = null,
            backdropUrl = null,
            createdAt = 10L,
        )
        dao.upsertFavorite(favorite)
        assertEquals(listOf(favorite), dao.observeFavorites().first())
        assertTrue(dao.isFavorite("tt123", "series"))

        val progress = WatchProgressEntity(
            videoId = "tt123:1:1",
            mediaId = "tt123",
            mediaType = "series",
            title = "Test Show",
            episodeLabel = "Tập 1",
            artStyle = "CINEMATIC",
            posterUrl = null,
            backdropUrl = null,
            positionMs = 60_000L,
            durationMs = 600_000L,
            updatedAt = 20L,
        )
        dao.upsertProgress(progress)
        assertEquals(listOf(progress), dao.observeProgress().first())

        val history = WatchHistoryEntity(
            videoId = "tt123:1:1",
            mediaId = "tt123",
            mediaType = "series",
            title = "Test Show",
            episodeLabel = "Tập 1",
            artStyle = "CINEMATIC",
            posterUrl = null,
            backdropUrl = null,
            positionMs = 60_000L,
            durationMs = 600_000L,
            completed = false,
            watchedAt = 20L,
        )
        dao.upsertHistory(history)
        dao.insertHistoryIfAbsent(history.copy(positionMs = 0L, watchedAt = 30L))
        val storedHistory = dao.observeHistory().first().single()
        assertEquals(60_000L, storedHistory.positionMs)
        assertEquals(20L, storedHistory.watchedAt)
    }

    @Test
    fun libraryDaoDeletesProgressFromOtherEpisodesOfSameMedia() = runBlocking {
        database = Room.inMemoryDatabaseBuilder(context, CliuwuDatabase::class.java).build()
        val dao = database!!.libraryDao()

        fun progress(videoId: String, positionMs: Long) = WatchProgressEntity(
            videoId = videoId,
            mediaId = "tt999",
            mediaType = "series",
            title = "Test Show",
            episodeLabel = videoId.substringAfterLast(':'),
            artStyle = "CINEMATIC",
            posterUrl = null,
            backdropUrl = null,
            positionMs = positionMs,
            durationMs = 600_000L,
            updatedAt = positionMs,
        )

        val favorite = FavoriteEntity(
            mediaId = "tt999",
            mediaType = "series",
            title = "Test Show",
            year = 2026,
            meta = "meta",
            artStyle = "CINEMATIC",
            posterUrl = null,
            backdropUrl = null,
            createdAt = 10L,
        )
        dao.upsertFavorite(favorite)
        dao.upsertProgress(progress("tt999:1:1", 30_000L))
        dao.upsertProgress(progress("tt999:1:2", 40_000L))
        dao.deleteProgressForMedia("tt999", "series", keepVideoId = "tt999:1:2")

        val remaining = dao.observeProgress().first()
        assertEquals(listOf("tt999:1:2"), remaining.map { it.videoId })
        assertTrue(dao.isFavorite("tt999", "series"))
    }
}

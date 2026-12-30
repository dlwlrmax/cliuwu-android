package com.cliuwu.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        AddonEntity::class,
        FavoriteEntity::class,
        WatchProgressEntity::class,
        WatchHistoryEntity::class,
    ],
    version = 2,
    exportSchema = false,
)
abstract class CliuwuDatabase : RoomDatabase() {
    abstract fun addonDao(): AddonDao
    abstract fun libraryDao(): LibraryDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `favorite_media` (
                        `mediaId` TEXT NOT NULL,
                        `mediaType` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `year` INTEGER NOT NULL,
                        `meta` TEXT NOT NULL,
                        `artStyle` TEXT NOT NULL,
                        `posterUrl` TEXT,
                        `backdropUrl` TEXT,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`mediaId`, `mediaType`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `watch_progress` (
                        `videoId` TEXT NOT NULL,
                        `mediaId` TEXT NOT NULL,
                        `mediaType` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `episodeLabel` TEXT NOT NULL,
                        `artStyle` TEXT NOT NULL,
                        `posterUrl` TEXT,
                        `backdropUrl` TEXT,
                        `positionMs` INTEGER NOT NULL,
                        `durationMs` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`videoId`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `watch_history` (
                        `videoId` TEXT NOT NULL,
                        `mediaId` TEXT NOT NULL,
                        `mediaType` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `episodeLabel` TEXT NOT NULL,
                        `artStyle` TEXT NOT NULL,
                        `posterUrl` TEXT,
                        `backdropUrl` TEXT,
                        `positionMs` INTEGER NOT NULL,
                        `durationMs` INTEGER NOT NULL,
                        `completed` INTEGER NOT NULL,
                        `watchedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`videoId`)
                    )
                    """.trimIndent(),
                )
            }
        }
    }
}

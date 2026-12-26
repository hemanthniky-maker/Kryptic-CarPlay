package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [BookmarkEntity::class, HistoryEntity::class, LocalVideoProgressEntity::class],
    version = 2,
    exportSchema = false
)
abstract class ParkPlayDatabase : RoomDatabase() {
    abstract fun bookmarkDao(): BookmarkDao
    abstract fun historyDao(): HistoryDao
    abstract fun localVideoProgressDao(): LocalVideoProgressDao

    companion object {
        @Volatile
        private var INSTANCE: ParkPlayDatabase? = null

        val defaultBookmarks: List<BookmarkEntity> = listOf(
            BookmarkEntity(
                title = "YouTube",
                url = "https://m.youtube.com",
                category = BookmarkCategory.VIDEO.name,
                isPinned = true
            ),
            BookmarkEntity(
                title = "YouTube Music",
                url = "https://music.youtube.com",
                category = BookmarkCategory.MUSIC.name,
                isPinned = true
            ),
            BookmarkEntity(
                title = "Vimeo",
                url = "https://vimeo.com/watch",
                category = BookmarkCategory.VIDEO.name,
                isPinned = true
            ),
            BookmarkEntity(
                title = "Dailymotion",
                url = "https://www.dailymotion.com",
                category = BookmarkCategory.VIDEO.name,
                isPinned = true
            ),
            BookmarkEntity(
                title = "Twitch",
                url = "https://m.twitch.tv",
                category = BookmarkCategory.LIVE.name,
                isPinned = true
            ),
            BookmarkEntity(
                title = "TED Talks",
                url = "https://www.ted.com/talks",
                category = BookmarkCategory.EDUCATION.name,
                isPinned = true
            ),
            BookmarkEntity(
                title = "Internet Archive",
                url = "https://archive.org/details/movies",
                category = BookmarkCategory.VIDEO.name,
                isPinned = true
            ),
            BookmarkEntity(
                title = "Google",
                url = "https://www.google.com",
                category = BookmarkCategory.WEB.name,
                isPinned = true
            )
        )

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `local_video_progress` (
                        `uri` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `positionMs` INTEGER NOT NULL,
                        `durationMs` INTEGER NOT NULL,
                        `lastPlayedAt` INTEGER NOT NULL,
                        `externalSubtitleUri` TEXT,
                        PRIMARY KEY(`uri`)
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): ParkPlayDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    ParkPlayDatabase::class.java,
                    "parkplay_database"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}

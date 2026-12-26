package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [BookmarkEntity::class, HistoryEntity::class, LocalVideoProgressEntity::class],
    version = 3,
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
                title = "Netflix",
                url = "https://www.netflix.com",
                category = BookmarkCategory.VIDEO.name,
                isPinned = true
            ),
            BookmarkEntity(
                title = "JioHotstar",
                url = "https://www.hotstar.com/in",
                category = BookmarkCategory.VIDEO.name,
                isPinned = true
            ),
            BookmarkEntity(
                title = "Apple TV+",
                url = "https://tv.apple.com",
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
                title = "Prime Video",
                url = "https://www.primevideo.com",
                category = BookmarkCategory.VIDEO.name,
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

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val legacyUrls = listOf(
                    "https://vimeo.com/watch",
                    "https://www.dailymotion.com",
                    "https://m.twitch.tv",
                    "https://www.ted.com/talks",
                    "https://archive.org/details/movies",
                    "https://www.google.com"
                )
                legacyUrls.forEach { oldUrl ->
                    db.execSQL(
                        "DELETE FROM `bookmarks` WHERE LOWER(RTRIM(`url`, '/')) = LOWER(?)",
                        arrayOf(oldUrl)
                    )
                }
                val now = System.currentTimeMillis()
                defaultBookmarks.forEachIndexed { idx, bm ->
                    db.execSQL(
                        """
                        INSERT INTO `bookmarks` (`title`, `url`, `category`, `isPinned`, `createdAt`)
                        SELECT ?, ?, ?, 1, ?
                        WHERE NOT EXISTS (
                            SELECT 1 FROM `bookmarks` WHERE LOWER(RTRIM(`url`, '/')) = LOWER(?)
                        )
                        """.trimIndent(),
                        arrayOf<Any>(bm.title, bm.url, bm.category, now + idx, bm.url)
                    )
                }
            }
        }

        fun getInstance(context: Context): ParkPlayDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    ParkPlayDatabase::class.java,
                    "parkplay_database"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}

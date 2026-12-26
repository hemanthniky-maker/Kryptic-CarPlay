package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [BookmarkEntity::class, HistoryEntity::class],
    version = 1,
    exportSchema = false
)
abstract class ParkPlayDatabase : RoomDatabase() {
    abstract fun bookmarkDao(): BookmarkDao
    abstract fun historyDao(): HistoryDao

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

        fun getInstance(context: Context): ParkPlayDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    ParkPlayDatabase::class.java,
                    "parkplay_database"
                ).build()
                INSTANCE = instance
                instance
            }
        }
    }
}

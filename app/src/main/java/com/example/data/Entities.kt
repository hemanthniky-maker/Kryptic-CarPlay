package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class BookmarkCategory(val label: String) {
    VIDEO("Video"),
    MUSIC("Music"),
    LIVE("Live"),
    EDUCATION("Learn"),
    WEB("Web")
}

enum class SearchEngine(val label: String, val searchPrefix: String) {
    YOUTUBE("YouTube", "https://m.youtube.com/results?search_query="),
    GOOGLE("Google", "https://www.google.com/search?q="),
    DUCKDUCKGO("DuckDuckGo", "https://duckduckgo.com/?q=")
}

@Entity(tableName = "bookmarks")
data class BookmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val url: String,
    val category: String = BookmarkCategory.VIDEO.name,
    val isPinned: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "history")
data class HistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val url: String,
    val visitedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "local_video_progress")
data class LocalVideoProgressEntity(
    @PrimaryKey val uri: String,
    val title: String,
    val positionMs: Long,
    val durationMs: Long,
    val lastPlayedAt: Long = System.currentTimeMillis(),
    val externalSubtitleUri: String? = null
)

data class AppSettings(
    val keepScreenOn: Boolean = true,
    val autoLandscapeFullscreen: Boolean = true,
    val desktopModeDefault: Boolean = false,
    val blockExternalRedirects: Boolean = true,
    val autoHideToolbar: Boolean = true,
    val adBlockerEnabled: Boolean = true,
    val searchEngine: SearchEngine = SearchEngine.YOUTUBE,
    val safetyAcknowledged: Boolean = false,
    val lastUrl: String = ""
)

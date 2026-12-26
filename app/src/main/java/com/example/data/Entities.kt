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
    GOOGLE("Google", "https://www.google.com/search?q="),
    YOUTUBE("YouTube", "https://m.youtube.com/results?search_query="),
    DUCKDUCKGO("DuckDuckGo", "https://duckduckgo.com/?q=")
}

enum class VideoDecoderMode(val badge: String, val label: String, val description: String) {
    HW("HW", "Hardware", "Battery saver · device decoders only"),
    HW_PLUS("HW+", "Hardware+", "Recommended · hardware + FFmpeg fallback"),
    SW("SW", "Software", "FFmpeg preferred · best format compatibility")
}

enum class SubtitleTextColor(val label: String, val argb: Int) {
    WHITE("White", 0xFFFFFFFF.toInt()),
    AMBER("Amber", 0xFFFFD54F.toInt()),
    TEAL("Teal", 0xFF4FD8D8.toInt()),
    GREEN("Green", 0xFFA5D6A7.toInt())
}

enum class SubtitleBackgroundStyle(val label: String) {
    BOX("Box"),
    OUTLINE("Outline"),
    SHADOW("Shadow")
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
    val searchEngine: SearchEngine = SearchEngine.GOOGLE,
    val safetyAcknowledged: Boolean = false,
    val lastUrl: String = "",
    val desktopHosts: Set<String> = emptySet(),
    val mobileHosts: Set<String> = emptySet(),
    val decoderMode: VideoDecoderMode = VideoDecoderMode.HW_PLUS,
    val subtitleFontSizeSp: Float = 20f,
    val subtitleTextColor: SubtitleTextColor = SubtitleTextColor.WHITE,
    val subtitleBackgroundStyle: SubtitleBackgroundStyle = SubtitleBackgroundStyle.BOX
)

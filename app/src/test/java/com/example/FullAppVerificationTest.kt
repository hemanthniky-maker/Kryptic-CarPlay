package com.example

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.ServiceInfo
import android.os.Build
import android.view.WindowManager
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppSettings
import com.example.data.BookmarkCategory
import com.example.data.BookmarkEntity
import com.example.data.LocalVideoProgressEntity
import com.example.data.ParkPlayDatabase
import com.example.data.ParkPlayRepository
import com.example.data.SearchEngine
import com.example.data.SettingsRepository
import com.example.data.SubtitleBackgroundStyle
import com.example.data.SubtitleTextColor
import com.example.data.VideoDecoderMode
import com.example.service.MediaPlaybackService
import com.example.ui.state.AppDestination
import com.example.ui.state.LocalMediaUiState
import com.example.ui.state.ParkPlayViewModel
import com.example.ui.state.VideoPlayerState
import com.example.util.AdBlocker
import com.example.util.LocalVideoItem
import com.example.util.PlaybackHandoffCoordinator
import com.example.util.UrlUtils
import com.example.util.VideoAspectMode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FullAppVerificationTest {

    private lateinit var context: Context
    private lateinit var db: ParkPlayDatabase
    private lateinit var repository: ParkPlayRepository
    private lateinit var settingsRepository: SettingsRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, ParkPlayDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = ParkPlayRepository(
            bookmarkDao = db.bookmarkDao(),
            historyDao = db.historyDao(),
            localVideoProgressDao = db.localVideoProgressDao()
        )
        settingsRepository = SettingsRepository(context)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `branding resources and launcher drawables are Kryptic CarPlay`() {
        assertEquals("Kryptic CarPlay", context.getString(R.string.app_name))
        assertTrue(context.getString(R.string.safety_body).contains("Kryptic CarPlay"))
        assertTrue(context.getString(R.string.empty_history_body).contains("Kryptic CarPlay"))
        assertTrue(context.getString(R.string.setting_block_redirects).contains("Kryptic CarPlay"))
        assertTrue(context.getString(R.string.guide_note).contains("Kryptic CarPlay"))
        assertFalse(context.getString(R.string.safety_body).contains("KrypticPlay"))

        // Verify custom launcher and monochrome/transport notification drawables resolve cleanly
        assertNotNull(context.getDrawable(R.mipmap.ic_launcher))
        assertNotNull(context.getDrawable(R.mipmap.ic_launcher_round))
        assertNotNull(context.getDrawable(R.drawable.ic_stat_kryptic))
        assertNotNull(context.getDrawable(R.drawable.ic_media_prev_bold))
        assertNotNull(context.getDrawable(R.drawable.ic_media_next_bold))
        assertNotNull(context.getDrawable(R.drawable.ic_media_play_bold))
        assertNotNull(context.getDrawable(R.drawable.ic_media_pause_bold))
    }

    @Test
    fun `manifest enables CAR_LAUNCHER game category and removes showWhenLocked`() {
        val pm = context.packageManager
        val appInfo = pm.getApplicationInfo(context.packageName, 0)
        assertEquals(ApplicationInfo.CATEGORY_GAME, appInfo.category)

        val mainComponent = ComponentName(context, MainActivity::class.java)
        val activityInfo = pm.getActivityInfo(mainComponent, 0)
        assertTrue("MainActivity must be exported", activityInfo.exported)
        assertEquals(
            "showWhenLocked flag must NOT be set on MainActivity",
            0,
            activityInfo.flags and WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
        )

        val carLauncherIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory("android.intent.category.CAR_LAUNCHER")
            setPackage(context.packageName)
        }
        val resolvedCar = pm.queryIntentActivities(carLauncherIntent, 0)
        assertTrue("App must declare CAR_LAUNCHER category", resolvedCar.isNotEmpty())

        val serviceInfo = pm.getServiceInfo(ComponentName(context, MediaPlaybackService::class.java), 0)
        assertFalse("MediaPlaybackService must not be exported", serviceInfo.exported)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            assertEquals(
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
                serviceInfo.foregroundServiceType
            )
        }
    }

    @Test
    fun `room repository seeds six streaming apps manages bookmarks history and video progress`() = runTest {
        repository.seedDefaultsIfEmpty()
        val seeded = repository.bookmarks.first()
        assertEquals(6, seeded.size)
        assertEquals(
            listOf("YouTube", "Netflix", "JioHotstar", "Apple TV+", "YouTube Music", "Prime Video"),
            seeded.map { it.title }
        )

        // Calling seed again does not duplicate
        repository.seedDefaultsIfEmpty()
        assertEquals(6, repository.bookmarks.first().size)

        // Add & update & delete bookmark
        repository.saveBookmark(
            BookmarkEntity(title = "Custom Stream", url = "https://example.org", category = BookmarkCategory.WEB.name)
        )
        val afterAdd = repository.bookmarks.first()
        assertEquals(7, afterAdd.size)
        val added = afterAdd.first { it.title == "Custom Stream" }
        repository.saveBookmark(added.copy(title = "Renamed Stream"))
        assertTrue(repository.bookmarks.first().any { it.title == "Renamed Stream" })
        repository.deleteBookmarkById(added.id)
        assertEquals(6, repository.bookmarks.first().size)

        // History ignores blank and about:blank and deduplicates identical URLs
        repository.recordHistory("Blank", "about:blank")
        repository.recordHistory("Empty", "")
        assertTrue(repository.history.first().isEmpty())

        repository.recordHistory("Example 1", "https://example.com")
        repository.recordHistory("Example 2", "https://example.com")
        val hist = repository.history.first()
        assertEquals(1, hist.size)
        assertEquals("Example 2", hist[0].title)
        repository.clearHistory()
        assertTrue(repository.history.first().isEmpty())

        // Local video progress upsert & delete
        val progress = LocalVideoProgressEntity(
            uri = "content://media/video/99",
            title = "Roadtrip 4K",
            positionMs = 123_456L,
            durationMs = 600_000L,
            externalSubtitleUri = "content://subs/roadtrip.srt"
        )
        repository.saveLocalVideoProgress(progress)
        val loaded = repository.getLocalVideoProgress("content://media/video/99")
        assertNotNull(loaded)
        assertEquals(123_456L, loaded!!.positionMs)
        assertEquals("content://subs/roadtrip.srt", loaded.externalSubtitleUri)
        repository.deleteLocalVideoProgress("content://media/video/99")
        assertNull(repository.getLocalVideoProgress("content://media/video/99"))
    }

    @Test
    fun `settings repository persists decoder subtitles search engine and per-site desktop overrides`() = runTest {
        val defaults = AppSettings()
        assertEquals(VideoDecoderMode.HW_PLUS, defaults.decoderMode)
        assertEquals(20f, defaults.subtitleFontSizeSp, 0.01f)
        assertEquals(SubtitleTextColor.WHITE, defaults.subtitleTextColor)
        assertEquals(SubtitleBackgroundStyle.BOX, defaults.subtitleBackgroundStyle)
        assertEquals(SearchEngine.GOOGLE, defaults.searchEngine)
        assertFalse(defaults.desktopModeDefault)
        assertTrue(defaults.adBlockerEnabled)

        settingsRepository.setDecoderMode(VideoDecoderMode.SW)
        settingsRepository.setSubtitleFontSizeSp(99f) // clamped to 36f
        settingsRepository.setSubtitleTextColor(SubtitleTextColor.AMBER)
        settingsRepository.setSubtitleBackgroundStyle(SubtitleBackgroundStyle.OUTLINE)
        settingsRepository.setSearchEngine(SearchEngine.DUCKDUCKGO)
        settingsRepository.setSiteDesktopMode("netflix.com", false)
        settingsRepository.setSiteDesktopMode("example.com", true)
        settingsRepository.setLastUrl("about:blank") // must be ignored
        settingsRepository.setLastUrl("https://music.youtube.com")

        val updated = settingsRepository.settings.first()
        assertEquals(VideoDecoderMode.SW, updated.decoderMode)
        assertEquals(36f, updated.subtitleFontSizeSp, 0.01f)
        assertEquals(SubtitleTextColor.AMBER, updated.subtitleTextColor)
        assertEquals(SubtitleBackgroundStyle.OUTLINE, updated.subtitleBackgroundStyle)
        assertEquals(SearchEngine.DUCKDUCKGO, updated.searchEngine)
        assertTrue(updated.mobileHosts.contains("netflix.com"))
        assertTrue(updated.desktopHosts.contains("example.com"))
        assertEquals("https://music.youtube.com", updated.lastUrl)

        // Switching site back flips sets cleanly
        settingsRepository.setSiteDesktopMode("netflix.com", true)
        val flipped = settingsRepository.settings.first()
        assertTrue(flipped.desktopHosts.contains("netflix.com"))
        assertFalse(flipped.mobileHosts.contains("netflix.com"))

        // Subtitle font size lower clamp
        settingsRepository.setSubtitleFontSizeSp(5f)
        assertEquals(14f, settingsRepository.settings.first().subtitleFontSizeSp, 0.01f)
    }

    @Test
    fun `viewmodel covers clean-slate Home handoff seek desktop unlock and video controls`() = runTest {
        val vm = ParkPlayViewModel(repository, settingsRepository) { false }

        // Handoff seek sets pending seek and navigates to Browser
        vm.openHandoffUrl("https://music.youtube.com/watch?v=abc", seekSec = 72.5, autoPlay = true)
        assertEquals(AppDestination.BROWSER, vm.currentDestination.value)
        assertEquals(72.5 to true, vm.pendingHandoffSeek.value)
        assertTrue(vm.browserState.value.hasStartedSession)
        vm.consumePendingHandoffSeek()
        assertNull(vm.pendingHandoffSeek.value)

        // Unlocked Desktop toggle flips freely on DRM site
        vm.openUrlInBrowser("https://www.netflix.com")
        assertTrue(vm.browserState.value.isDesktopMode)
        vm.toggleDesktopMode()
        assertFalse(vm.browserState.value.isDesktopMode)
        vm.toggleDesktopMode()
        assertTrue(vm.browserState.value.isDesktopMode)

        // Video player controls & clamping
        vm.onVideoPlayerStateUpdated(
            VideoPlayerState(
                isPlaying = false,
                currentTimeSec = 10.0,
                durationSec = 100.0,
                isMuted = false,
                playbackRate = 1.0f,
                hasActiveVideo = true
            )
        )
        vm.playPauseVideo()
        assertTrue(vm.browserState.value.videoPlayerState.isPlaying)
        vm.seekVideoTo(250.0)
        assertEquals(100.0, vm.browserState.value.videoPlayerState.currentTimeSec, 0.01)
        vm.seekVideoTo(-5.0)
        assertEquals(0.0, vm.browserState.value.videoPlayerState.currentTimeSec, 0.01)
        vm.skipVideoBy(15.0)
        assertEquals(15.0, vm.browserState.value.videoPlayerState.currentTimeSec, 0.01)
        vm.skipVideoBy(-30.0)
        assertEquals(0.0, vm.browserState.value.videoPlayerState.currentTimeSec, 0.01)
        vm.toggleVideoMute()
        assertTrue(vm.browserState.value.videoPlayerState.isMuted)

        vm.cycleVideoPlaybackRate()
        assertEquals(1.25f, vm.browserState.value.videoPlayerState.playbackRate, 0.01f)
        vm.cycleVideoPlaybackRate()
        assertEquals(1.5f, vm.browserState.value.videoPlayerState.playbackRate, 0.01f)
        vm.cycleVideoPlaybackRate()
        assertEquals(2.0f, vm.browserState.value.videoPlayerState.playbackRate, 0.01f)
        vm.cycleVideoPlaybackRate()
        assertEquals(1.0f, vm.browserState.value.videoPlayerState.playbackRate, 0.01f)

        // Aspect mode cycle preserves setting across clean-slate Home reset
        assertEquals(VideoAspectMode.FIT, vm.browserState.value.videoAspectMode)
        vm.toggleVideoFillMode()
        assertEquals(VideoAspectMode.FILL, vm.browserState.value.videoAspectMode)
        vm.toggleVideoFillMode()
        assertEquals(VideoAspectMode.ZOOM, vm.browserState.value.videoAspectMode)
        vm.toggleVideoFillMode()
        assertEquals(VideoAspectMode.MAX, vm.browserState.value.videoAspectMode)
        vm.toggleVideoFillMode()
        assertEquals(VideoAspectMode.FIT, vm.browserState.value.videoAspectMode)
        vm.setVideoAspectMode(VideoAspectMode.ZOOM)

        vm.navigateTo(AppDestination.HOME)
        assertFalse(vm.browserState.value.hasStartedSession)
        assertEquals("", vm.browserState.value.currentUrl)
        assertNull(vm.pendingHandoffSeek.value)
        assertEquals(VideoAspectMode.ZOOM, vm.browserState.value.videoAspectMode)
    }

    @Test
    fun `url utils and ad blocker handle redirects schemes scaling and allowlists`() {
        // Resolve input
        assertEquals("", UrlUtils.resolveInput("   ", SearchEngine.GOOGLE))
        assertEquals("https://example.com", UrlUtils.resolveInput("example.com", SearchEngine.GOOGLE))
        assertEquals("http://localhost:8080", UrlUtils.resolveInput("http://localhost:8080", SearchEngine.GOOGLE))
        assertTrue(UrlUtils.resolveInput("tata altroz", SearchEngine.YOUTUBE).startsWith("https://m.youtube.com/results?search_query="))
        assertTrue(UrlUtils.resolveInput("privacy", SearchEngine.DUCKDUCKGO).startsWith("https://duckduckgo.com/?q="))

        // External app redirects
        assertTrue(UrlUtils.isExternalAppRedirect("intent://watch?v=123#Intent;end"))
        assertTrue(UrlUtils.isExternalAppRedirect("vnd.youtube://dQw4w9WgXcQ"))
        assertTrue(UrlUtils.isExternalAppRedirect("youtube://watch?v=1"))
        assertTrue(UrlUtils.isExternalAppRedirect("market://details?id=com.example"))
        assertTrue(UrlUtils.isExternalAppRedirect("play.google.com/store/apps"))
        assertFalse(UrlUtils.isExternalAppRedirect("https://www.netflix.com/browse"))
        assertFalse(UrlUtils.isExternalAppRedirect("http://example.com"))

        // Desktop URL adaptation
        assertEquals("https://www.youtube.com/watch?v=1", UrlUtils.adaptUrlForDesktopMode("https://m.youtube.com/watch?v=1", true))
        assertEquals("https://m.youtube.com/watch?v=1", UrlUtils.adaptUrlForDesktopMode("https://www.youtube.com/watch?v=1", false))

        // Aspect scaling
        assertEquals(1.0f, UrlUtils.computeVideoScale(1920, 1080, 1920, 1080, VideoAspectMode.FIT), 0.01f)
        assertTrue(UrlUtils.computeVideoScale(2100, 900, 1600, 900, VideoAspectMode.FILL) > 1.0f)
        assertTrue(UrlUtils.computeVideoScale(1920, 1080, 1920, 1080, VideoAspectMode.ZOOM) > 1.2f)
        assertTrue(UrlUtils.computeVideoScale(1920, 1080, 1920, 1080, VideoAspectMode.MAX) > 1.5f)

        // Streaming & sign-in hosts must never be blocked
        listOf(
            "https://www.netflix.com/browse",
            "https://www.hotstar.com/in",
            "https://www.primevideo.com/",
            "https://tv.apple.com/",
            "https://m.youtube.com/",
            "https://music.youtube.com/",
            "https://accounts.google.com/signin"
        ).forEach { allowed ->
            assertFalse("Must allow $allowed", AdBlocker.shouldBlock(allowed))
        }

        // Ad trackers & YouTube ad endpoints must be blocked
        listOf(
            "https://doubleclick.net/ad.js",
            "https://googleads.g.doubleclick.net/pagead/view",
            "https://pagead2.googlesyndication.com/pagead/js/adsbygoogle.js",
            "https://www.youtube.com/api/stats/ads?foo=1",
            "https://www.youtube.com/pagead/interaction",
            "https://www.youtube.com/get_midroll_info"
        ).forEach { blocked ->
            assertTrue("Must block $blocked", AdBlocker.shouldBlock(blocked))
        }
    }

    @Test
    fun `handoff coordinator handles edge cases and emits source pause`() = runTest {
        val coord = PlaybackHandoffCoordinator()
        val pausedIds = mutableListOf<Int>()
        val job = launch { coord.pauseSourceDisplayId.collect { pausedIds.add(it) } }

        // Ignores blank and about:blank
        coord.updateActive("", 10.0, true, 0)
        coord.updateActive("about:blank", 10.0, true, 0)
        assertNull(coord.activeSnapshot.value)

        // Normalizes negative / NaN timestamps
        coord.updateActive("https://m.youtube.com/watch?v=1", -5.0, true, 0)
        assertEquals(0.0, coord.activeSnapshot.value!!.currentTimeSec, 0.01)
        coord.updateActive("https://m.youtube.com/watch?v=1", Double.NaN, true, 0)
        assertEquals(0.0, coord.activeSnapshot.value!!.currentTimeSec, 0.01)

        // Same display cannot consume its own snapshot
        coord.updateActive("https://m.youtube.com/watch?v=1", 95.0, true, 0)
        assertNull(coord.consumeForDisplay(0))

        // Different display consumes and triggers pause on source display
        val snap = coord.consumeForDisplay(2)
        assertNotNull(snap)
        assertEquals(95.0, snap!!.currentTimeSec, 0.01)
        assertEquals(0, snap.sourceDisplayId)
        assertNull(coord.activeSnapshot.value)
        assertTrue(coord.pauseSourceDisplayId.replayCache.isEmpty())

        // clearForDisplay only clears matching display
        coord.updateActive("https://m.youtube.com/watch?v=2", 20.0, true, 2)
        coord.clearForDisplay(0)
        assertNotNull(coord.activeSnapshot.value)
        coord.clearForDisplay(2)
        assertNull(coord.activeSnapshot.value)
        job.cancel()
    }

    @Test
    fun `local media ui state filters folders search queries and sorts continue watching`() {
        val v1 = LocalVideoItem(
            uri = android.net.Uri.parse("content://1"),
            title = "Inception 4K",
            fileName = "inception.mkv",
            folderName = "Movies",
            durationMs = 7_200_000L,
            sizeBytes = 10_000_000_000L,
            width = 3840,
            height = 2160,
            mimeType = "video/x-matroska",
            dateAddedSec = 100L,
            savedPositionMs = 1_200_000L,
            lastPlayedAt = 200L
        )
        val v2 = LocalVideoItem(
            uri = android.net.Uri.parse("content://2"),
            title = "Altroz Drive",
            fileName = "altroz.mp4",
            folderName = "Dashcam",
            durationMs = 600_000L,
            sizeBytes = 500_000_000L,
            width = 1920,
            height = 1080,
            mimeType = "video/mp4",
            dateAddedSec = 200L,
            savedPositionMs = 90_000L,
            lastPlayedAt = 500L
        )
        val v3 = LocalVideoItem(
            uri = android.net.Uri.parse("content://3"),
            title = "Unplayed Clip",
            fileName = "clip.mp4",
            folderName = "Movies",
            durationMs = 300_000L,
            sizeBytes = 100_000_000L,
            width = 1280,
            height = 720,
            mimeType = "video/mp4",
            dateAddedSec = 300L,
            savedPositionMs = 0L,
            lastPlayedAt = 0L
        )

        assertEquals("MKV", v1.formatLabel)
        assertEquals("4K", v1.resolutionLabel)
        assertEquals("MP4", v2.formatLabel)
        assertEquals("1080p", v2.resolutionLabel)
        assertEquals("720p", v3.resolutionLabel)

        val state = LocalMediaUiState(videos = listOf(v1, v2, v3), folders = listOf("Dashcam", "Movies"))
        assertEquals(listOf("content://2", "content://1"), state.continueWatching.map { it.uriString })
        assertEquals(2, state.copy(selectedFolder = "Movies").filteredVideos.size)
        assertEquals(1, state.copy(searchQuery = "mkv").filteredVideos.size)
        assertEquals(1, state.copy(selectedFolder = "Dashcam", searchQuery = "altroz").filteredVideos.size)
        assertTrue(state.copy(selectedFolder = "Dashcam", searchQuery = "inception").filteredVideos.isEmpty())
    }
}

package com.example

import android.app.Notification
import android.content.Intent
import android.os.Build
import androidx.test.core.app.ApplicationProvider
import com.example.service.MediaControlCallback
import com.example.service.MediaPlaybackBridge
import com.example.service.MediaPlaybackService
import com.example.util.AdBlocker
import com.example.util.BackgroundAudioKeepAlive
import com.example.util.PlaybackHandoffCoordinator
import com.example.util.UrlUtils
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class YouTubeMusicDeepTest {

    @After
    fun tearDown() {
        MediaPlaybackBridge.callback = null
        MediaPlaybackBridge.isServiceRunning = false
    }

    @Test
    fun `ad blocker does not break YouTube Music attestation browse or overlays`() {
        assertFalse(AdBlocker.shouldBlock("https://music.youtube.com/"))
        assertFalse(AdBlocker.shouldBlock("https://music.youtube.com/youtubei/v1/att/get?prettyPrint=false"))
        assertFalse(AdBlocker.shouldBlock("https://music.youtube.com/youtubei/v1/browse"))
        assertFalse(AdBlocker.shouldBlock("https://music.youtube.com/ptracking?ei=123"))
        assertFalse(AdBlocker.shouldBlock("https://music.youtube.com/watch?v=abc&adformat=0"))
        assertFalse(AdBlocker.shouldBlock("https://lh3.googleusercontent.com/abc=w544-h544-l90-rj"))
        assertFalse(AdBlocker.shouldBlock("https://i.ytimg.com/vi/dQw4w9WgXcQ/hqdefault.jpg"))
        assertFalse(AdBlocker.shouldBlock("https://rr1---sn-abc.googlevideo.com/videoplayback"))
        assertFalse(AdBlocker.shouldBlock("https://jnn-pa.googleapis.com/\$rpc/google.internal.waa.v1.Waa/Create"))
        assertFalse(AdBlocker.shouldBlock("https://youtubei.googleapis.com/youtubei/v1/player"))

        // Blocked responses must include CORS header so YouTube/YT Music don't stall on CORS retries
        val emptyResp = AdBlocker.emptyResponse("https://googleads.g.doubleclick.net/pagead/id")
        assertEquals("*", emptyResp.responseHeaders["Access-Control-Allow-Origin"])

        // Real ads remain blocked
        assertTrue(AdBlocker.shouldBlock("https://googleads.g.doubleclick.net/pagead/id"))
        assertTrue(AdBlocker.shouldBlock("https://pagead2.googlesyndication.com/pagead/js/adsbygoogle.js"))
        assertTrue(AdBlocker.shouldBlock("https://music.youtube.com/api/stats/ads?adformat=1"))

        val docStart = AdBlocker.buildDocumentStartYouTubeScript()
        assertTrue(docStart.contains("music.youtube.com"))
        assertFalse("Should not bail out completely on music.youtube.com", docStart.contains("if (host.indexOf('music.youtube.com') !== -1) return;"))
        assertTrue("Should guard ytInitialData away from music.youtube.com", docStart.contains("if (!isMusic)"))
        assertTrue(docStart.contains("/youtubei/v1/player"))
        assertTrue(docStart.contains("/youtubei/v1/next"))
        assertFalse("Should not prune /youtubei/v1/browse", docStart.contains("/youtubei/v1/browse"))
        assertFalse("Should not delete ptrackingUrl", docStart.contains("ptrackingUrl"))

        val cosmetic = AdBlocker.buildCosmeticAndSkipScript()
        assertFalse("Should run safe class-only skip/mute fallback on music.youtube.com", cosmetic.contains("MUSIC_PASSIVE_CSS"))
        assertFalse("Should not hide tp-yt-iron-overlay-backdrop", cosmetic.contains("tp-yt-iron-overlay-backdrop"))
        assertFalse("Should not hide ytmusic-mealbar-promo-renderer", cosmetic.contains("ytmusic-mealbar-promo-renderer"))
        assertFalse("Should not match generic Skip aria-label buttons", cosmetic.contains("button[aria-label*=\"Skip\" i].ytp-button"))
        assertFalse("Should not use expensive wildcard ad-banner CSS selector", cosmetic.contains("div[class*=\"ad-banner\"]"))
        assertFalse("Should not force playbackRate = 16", cosmetic.contains("playbackRate = 16"))
        assertFalse("Should not force currentTime seek jump", cosmetic.contains("video.currentTime = Math.max"))
    }

    @Test
    fun `visibility keep alive captures MediaSession handlers and preserves pagehide`() {
        assertTrue(BackgroundAudioKeepAlive.isYouTubeOrMusicUrl("https://music.youtube.com/watch?v=abc"))
        assertTrue(BackgroundAudioKeepAlive.isYouTubeOrMusicUrl("https://m.youtube.com"))
        assertTrue(BackgroundAudioKeepAlive.isYouTubeOrMusicUrl("https://youtu.be/xyz"))
        assertFalse(BackgroundAudioKeepAlive.isYouTubeOrMusicUrl("https://www.netflix.com"))

        val script = BackgroundAudioKeepAlive.buildVisibilityKeepAliveScript()
        assertTrue(script.contains("setActionHandler"))
        assertTrue(script.contains("__krypticMediaHandlers"))
        assertTrue(script.contains("visibilitychange"))
        assertFalse("pagehide should not be suppressed", script.contains("'pagehide'"))
    }

    @Test
    fun `transport scripts prioritize captured handlers and filter generic YT Music logo`() {
        val nextJs = UrlUtils.buildSkipNextScript()
        val prevJs = UrlUtils.buildSkipPreviousScript()
        val playJs = UrlUtils.buildPlayScript()
        val pauseJs = UrlUtils.buildPauseScript()
        val seekJs = UrlUtils.buildSeekToScript(42.5)
        val pollJs = UrlUtils.buildMediaStatePollScript()

        assertTrue(nextJs.contains("__krypticMediaHandlers.nexttrack"))
        assertTrue(nextJs.contains("ytmusic-player-bar tp-yt-paper-icon-button#next-button"))
        assertTrue(prevJs.contains("__krypticMediaHandlers.previoustrack"))
        assertTrue(prevJs.contains("ytmusic-player-bar tp-yt-paper-icon-button#previous-button"))
        assertTrue(playJs.contains("__krypticMediaHandlers.play"))
        assertTrue(pauseJs.contains("__krypticMediaHandlers.pause"))
        assertTrue(seekJs.contains("__krypticMediaHandlers.seekto"))
        assertTrue(pollJs.contains("music.youtube.com/img/"))
        assertTrue(pollJs.contains("=w544-h544-l90-rj"))
    }

    @Test
    fun `MediaPlaybackService dispatches prev next play pause stop and deduplicates updates`() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val events = mutableListOf<String>()
        MediaPlaybackBridge.callback = object : MediaControlCallback {
            override fun onPlayFromNotification() { events.add("play") }
            override fun onPauseFromNotification() { events.add("pause") }
            override fun onSkipNextFromNotification() { events.add("next") }
            override fun onSkipPreviousFromNotification() { events.add("prev") }
            override fun onSeekToFromNotification(positionMs: Long) { events.add("seek:$positionMs") }
            override fun onStopFromNotification() { events.add("stop") }
        }

        val controller = Robolectric.buildService(MediaPlaybackService::class.java).create()
        val service = controller.get()

        val updateIntent = Intent(context, MediaPlaybackService::class.java).apply {
            action = MediaPlaybackService.ACTION_UPDATE
            putExtra(MediaPlaybackService.EXTRA_TITLE, "The Wild Theme")
            putExtra(MediaPlaybackService.EXTRA_SUBTITLE, "Santhosh Narayanan")
            putExtra(MediaPlaybackService.EXTRA_ALBUM, "O.M")
            putExtra(MediaPlaybackService.EXTRA_ARTWORK_URL, "")
            putExtra(MediaPlaybackService.EXTRA_POSITION_MS, 10_000L)
            putExtra(MediaPlaybackService.EXTRA_DURATION_MS, 180_000L)
            putExtra(MediaPlaybackService.EXTRA_PLAYBACK_RATE, 1f)
            putExtra(MediaPlaybackService.EXTRA_IS_PLAYING, true)
        }
        service.onStartCommand(updateIntent, 0, 1)
        assertTrue(MediaPlaybackBridge.isServiceRunning)

        val shadowService = shadowOf(service)
        val notification = shadowService.lastForegroundNotification
        assertNotNull(notification)
        assertEquals(R.drawable.ic_stat_kryptic, notification.smallIcon.resId)
        assertEquals(Notification.CATEGORY_TRANSPORT, notification.category)
        assertEquals(Notification.VISIBILITY_PUBLIC, notification.visibility)
        assertEquals(4, notification.actions.size)
        assertEquals(R.drawable.ic_media_prev_bold, notification.actions[0].getIcon().resId)
        assertEquals(R.drawable.ic_media_pause_bold, notification.actions[1].getIcon().resId)
        assertEquals(R.drawable.ic_media_next_bold, notification.actions[2].getIcon().resId)

        // Check icon resources are sized cleanly (28dp rounded solid icons matching SystemUI media card)
        val prevDrawable = context.getDrawable(R.drawable.ic_media_prev_bold)!!
        val nextDrawable = context.getDrawable(R.drawable.ic_media_next_bold)!!
        assertTrue("Prev icon should be balanced 24-32dp", prevDrawable.intrinsicWidth in 24..32)
        assertTrue("Next icon should be balanced 24-32dp", nextDrawable.intrinsicWidth in 24..32)

        // Verify Android 13+ PlaybackState uses CustomActions with our bold solid icons
        // (so SystemUI renders our drawables instead of overriding with thin hollow icons)
        val field = MediaPlaybackService::class.java.getDeclaredField("mediaSession").apply {
            isAccessible = true
        }
        val session = field.get(service) as android.media.session.MediaSession
        val playbackState = session.controller.playbackState
            ?: org.robolectric.util.ReflectionHelpers.getField<android.media.session.PlaybackState?>(
                service.let { session },
                "mPlaybackState"
            )
            ?: shadowOf(session).let {
                runCatching {
                    it.javaClass.getMethod("getPlaybackState").invoke(it) as? android.media.session.PlaybackState
                }.getOrNull()
            }
        assertNotNull("PlaybackState should be published on MediaSession", playbackState)
        assertEquals(
            0L,
            playbackState!!.actions and android.media.session.PlaybackState.ACTION_SKIP_TO_PREVIOUS
        )
        assertEquals(
            0L,
            playbackState.actions and android.media.session.PlaybackState.ACTION_SKIP_TO_NEXT
        )
        assertEquals(2, playbackState.customActions.size)
        assertEquals(MediaPlaybackService.ACTION_CUSTOM_PREV, playbackState.customActions[0].action)
        assertEquals(R.drawable.ic_media_prev_bold, playbackState.customActions[0].icon)
        assertEquals(MediaPlaybackService.ACTION_CUSTOM_NEXT, playbackState.customActions[1].action)
        assertEquals(R.drawable.ic_media_next_bold, playbackState.customActions[1].icon)

        // Trigger Next, Prev, Toggle Pause, Toggle Play via service intents
        service.onStartCommand(Intent(context, MediaPlaybackService::class.java).apply {
            action = MediaPlaybackService.ACTION_NEXT
        }, 0, 2)
        service.onStartCommand(Intent(context, MediaPlaybackService::class.java).apply {
            action = MediaPlaybackService.ACTION_PREV
        }, 0, 3)
        service.onStartCommand(Intent(context, MediaPlaybackService::class.java).apply {
            action = MediaPlaybackService.ACTION_TOGGLE_PLAY_PAUSE
        }, 0, 4)
        service.onStartCommand(Intent(context, MediaPlaybackService::class.java).apply {
            action = MediaPlaybackService.ACTION_TOGGLE_PLAY_PAUSE
        }, 0, 5)
        assertEquals(listOf("next", "prev", "pause", "play"), events)

        // Verify steering-wheel / Bluetooth media keys still trigger next & prev
        val nextKeyIntent = Intent(Intent.ACTION_MEDIA_BUTTON).apply {
            putExtra(
                Intent.EXTRA_KEY_EVENT,
                android.view.KeyEvent(android.view.KeyEvent.ACTION_DOWN, android.view.KeyEvent.KEYCODE_MEDIA_NEXT)
            )
        }
        val prevKeyIntent = Intent(Intent.ACTION_MEDIA_BUTTON).apply {
            putExtra(
                Intent.EXTRA_KEY_EVENT,
                android.view.KeyEvent(android.view.KeyEvent.ACTION_DOWN, android.view.KeyEvent.KEYCODE_MEDIA_PREVIOUS)
            )
        }
        val cbField = android.media.session.MediaSession::class.java.getDeclaredField("mCallback").apply {
            isAccessible = true
        }
        val callback = (cbField.get(session) as? android.media.session.MediaSession.Callback)
        if (callback != null) {
            callback.onCustomAction(MediaPlaybackService.ACTION_CUSTOM_NEXT, null)
            callback.onCustomAction(MediaPlaybackService.ACTION_CUSTOM_PREV, null)
            assertTrue(callback.onMediaButtonEvent(nextKeyIntent))
            assertTrue(callback.onMediaButtonEvent(prevKeyIntent))
            assertEquals(listOf("next", "prev", "pause", "play", "next", "prev", "next", "prev"), events)
        }

        // Duplicate notification updates with identical metadata should NOT spam notify()
        val notifManager = context.getSystemService(android.app.NotificationManager::class.java)
        val beforeCount = shadowOf(notifManager).allNotifications.size
        service.onStartCommand(updateIntent.apply {
            putExtra(MediaPlaybackService.EXTRA_POSITION_MS, 10_500L)
        }, 0, 6)
        assertEquals(beforeCount, shadowOf(notifManager).allNotifications.size)

        // Stop clears service running state and fires callback
        service.onStartCommand(Intent(context, MediaPlaybackService::class.java).apply {
            action = MediaPlaybackService.ACTION_STOP
        }, 0, 7)
        assertFalse(MediaPlaybackBridge.isServiceRunning)
        assertEquals("stop", events.last())
        controller.destroy()
    }

    @Test
    fun `handoff coordinator prevents paused phone copy from overwriting active car tab`() {
        val coord = PlaybackHandoffCoordinator()
        coord.updateActive("https://music.youtube.com/watch?v=123", 45.0, true, displayId = 0)
        val snap = coord.consumeForDisplay(targetDisplayId = 2)
        assertNotNull(snap)
        assertEquals(45.0, snap!!.currentTimeSec, 0.01)

        coord.updateActive("https://music.youtube.com/watch?v=123", 50.0, true, displayId = 2)
        // Phone emits paused update -> must NOT overwrite active car snapshot
        coord.updateActive("https://music.youtube.com/watch?v=123", 46.0, false, displayId = 0)
        assertEquals(2, coord.activeSnapshot.value?.sourceDisplayId)
        assertNull(coord.consumeForDisplay(targetDisplayId = 2))
    }
}

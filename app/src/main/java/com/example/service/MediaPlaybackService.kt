package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.view.KeyEvent
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

interface MediaControlCallback {
    fun onPlayFromNotification()
    fun onPauseFromNotification()
    fun onSkipNextFromNotification()
    fun onSkipPreviousFromNotification()
    fun onSeekToFromNotification(positionMs: Long)
    fun onStopFromNotification()
}

object MediaPlaybackBridge {
    @Volatile
    var callback: MediaControlCallback? = null

    @Volatile
    var isServiceRunning: Boolean = false

    fun startOrUpdate(
        context: Context,
        title: String,
        subtitle: String,
        album: String = "",
        artworkUrl: String = "",
        positionMs: Long = 0L,
        durationMs: Long = 0L,
        playbackRate: Float = 1f,
        isPlaying: Boolean
    ) {
        val intent = Intent(context, MediaPlaybackService::class.java).apply {
            action = MediaPlaybackService.ACTION_UPDATE
            putExtra(
                MediaPlaybackService.EXTRA_TITLE,
                title.ifBlank { context.getString(R.string.app_name) }
            )
            putExtra(MediaPlaybackService.EXTRA_SUBTITLE, subtitle)
            putExtra(MediaPlaybackService.EXTRA_ALBUM, album)
            putExtra(MediaPlaybackService.EXTRA_ARTWORK_URL, artworkUrl)
            putExtra(MediaPlaybackService.EXTRA_POSITION_MS, positionMs.coerceAtLeast(0L))
            putExtra(MediaPlaybackService.EXTRA_DURATION_MS, durationMs.coerceAtLeast(0L))
            putExtra(
                MediaPlaybackService.EXTRA_PLAYBACK_RATE,
                if (playbackRate.isFinite() && playbackRate > 0f) playbackRate else 1f
            )
            putExtra(MediaPlaybackService.EXTRA_IS_PLAYING, isPlaying)
        }
        runCatching {
            // Only promote via startForegroundService on initial start; avoid Android 12+ background FGS exceptions on updates
            if (isServiceRunning || Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
                context.startService(intent)
            } else {
                context.startForegroundService(intent)
            }
        }
    }

    fun stop(context: Context) {
        isServiceRunning = false
        runCatching {
            context.stopService(Intent(context, MediaPlaybackService::class.java))
        }
    }
}

/**
 * Foreground media service matching Brave/Chromium's Android MediaSession architecture:
 * fetches and caches album/video cover art, publishes duration + position + seek/skip actions,
 * and posts a PUBLIC transport notification for the Android lock screen and Media Carousel.
 */
class MediaPlaybackService : Service() {

    private var mediaSession: MediaSession? = null
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var artworkFetchJob: Job? = null

    private var currentTitle: String = "Kryptic CarPlay"
    private var currentSubtitle: String = ""
    private var currentAlbum: String = ""
    private var currentArtworkUrl: String = ""
    private var cachedArtworkUrl: String = ""
    private var cachedArtworkBitmap: Bitmap? = null
    private var fallbackArtworkBitmap: Bitmap? = null
    private var currentPositionMs: Long = 0L
    private var currentDurationMs: Long = 0L
    private var currentPlaybackRate: Float = 1f
    private var isPlaying: Boolean = true
    private var isInForeground: Boolean = false
    private var lastMetadataKey: String? = null
    private var lastNotificationKey: String? = null
    private var lastStateIsPlaying: Boolean? = null
    private var lastStateDurationMs: Long = -1L
    private var lastStateRate: Float = -1f
    private var lastStatePositionMs: Long = -1L
    private var lastStateElapsedMs: Long = 0L

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        fallbackArtworkBitmap = runCatching {
            BitmapFactory.decodeResource(resources, R.mipmap.ic_launcher)
        }.getOrNull()

        mediaSession = MediaSession(this, "KrypticCarPlayMedia").apply {
            setCallback(object : MediaSession.Callback() {
                override fun onPlay() {
                    isPlaying = true
                    MediaPlaybackBridge.callback?.onPlayFromNotification()
                    updateSessionAndNotification()
                }

                override fun onPause() {
                    isPlaying = false
                    MediaPlaybackBridge.callback?.onPauseFromNotification()
                    updateSessionAndNotification()
                }

                override fun onSkipToNext() {
                    MediaPlaybackBridge.callback?.onSkipNextFromNotification()
                }

                override fun onSkipToPrevious() {
                    MediaPlaybackBridge.callback?.onSkipPreviousFromNotification()
                }

                override fun onCustomAction(action: String, extras: Bundle?) {
                    when (action) {
                        ACTION_CUSTOM_PREV -> MediaPlaybackBridge.callback?.onSkipPreviousFromNotification()
                        ACTION_CUSTOM_NEXT -> MediaPlaybackBridge.callback?.onSkipNextFromNotification()
                    }
                }

                override fun onMediaButtonEvent(mediaButtonIntent: Intent): Boolean {
                    val keyEvent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        mediaButtonIntent.getParcelableExtra(Intent.EXTRA_KEY_EVENT, KeyEvent::class.java)
                    } else {
                        @Suppress("DEPRECATION")
                        mediaButtonIntent.getParcelableExtra(Intent.EXTRA_KEY_EVENT)
                    }
                    if (keyEvent != null && keyEvent.action == KeyEvent.ACTION_DOWN && keyEvent.repeatCount == 0) {
                        when (keyEvent.keyCode) {
                            KeyEvent.KEYCODE_MEDIA_PREVIOUS -> {
                                MediaPlaybackBridge.callback?.onSkipPreviousFromNotification()
                                return true
                            }
                            KeyEvent.KEYCODE_MEDIA_NEXT -> {
                                MediaPlaybackBridge.callback?.onSkipNextFromNotification()
                                return true
                            }
                        }
                    }
                    return super.onMediaButtonEvent(mediaButtonIntent)
                }

                override fun onSeekTo(pos: Long) {
                    currentPositionMs = pos.coerceAtLeast(0L)
                    MediaPlaybackBridge.callback?.onSeekToFromNotification(currentPositionMs)
                    updateSessionAndNotification()
                }

                override fun onStop() {
                    MediaPlaybackBridge.isServiceRunning = false
                    MediaPlaybackBridge.callback?.onStopFromNotification()
                    stopForegroundCompat()
                    stopSelf()
                }
            })
            isActive = true
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_TOGGLE_PLAY_PAUSE -> {
                if (isPlaying) {
                    isPlaying = false
                    MediaPlaybackBridge.callback?.onPauseFromNotification()
                } else {
                    isPlaying = true
                    MediaPlaybackBridge.callback?.onPlayFromNotification()
                }
                updateSessionAndNotification()
            }
            ACTION_PREV -> {
                MediaPlaybackBridge.callback?.onSkipPreviousFromNotification()
            }
            ACTION_NEXT -> {
                MediaPlaybackBridge.callback?.onSkipNextFromNotification()
            }
            ACTION_STOP -> {
                MediaPlaybackBridge.isServiceRunning = false
                MediaPlaybackBridge.callback?.onStopFromNotification()
                stopForegroundCompat()
                stopSelf()
                return START_NOT_STICKY
            }
            else -> {
                currentTitle = intent?.getStringExtra(EXTRA_TITLE)
                    ?.takeIf { it.isNotBlank() } ?: getString(R.string.app_name)
                currentSubtitle = intent?.getStringExtra(EXTRA_SUBTITLE).orEmpty()
                currentAlbum = intent?.getStringExtra(EXTRA_ALBUM).orEmpty()
                val incomingArtworkUrl = intent?.getStringExtra(EXTRA_ARTWORK_URL).orEmpty()
                currentPositionMs = intent?.getLongExtra(EXTRA_POSITION_MS, 0L)?.coerceAtLeast(0L) ?: 0L
                currentDurationMs = intent?.getLongExtra(EXTRA_DURATION_MS, 0L)?.coerceAtLeast(0L) ?: 0L
                currentPlaybackRate = intent?.getFloatExtra(EXTRA_PLAYBACK_RATE, 1f)
                    ?.takeIf { it.isFinite() && it > 0f } ?: 1f
                isPlaying = intent?.getBooleanExtra(EXTRA_IS_PLAYING, true) ?: true

                if (incomingArtworkUrl != currentArtworkUrl) {
                    currentArtworkUrl = incomingArtworkUrl
                    fetchArtworkIfNeeded(incomingArtworkUrl)
                }

                MediaPlaybackBridge.isServiceRunning = true
                updateSessionAndNotification()
            }
        }
        return START_NOT_STICKY
    }

    private fun fetchArtworkIfNeeded(url: String) {
        if (url.isBlank()) {
            artworkFetchJob?.cancel()
            cachedArtworkUrl = ""
            cachedArtworkBitmap = null
            return
        }
        if (url == cachedArtworkUrl && cachedArtworkBitmap != null) return

        artworkFetchJob?.cancel()
        artworkFetchJob = serviceScope.launch {
            val fetched = withContext(Dispatchers.IO) {
                downloadDownsampledBitmap(url, MAX_ARTWORK_PX)
            }
            if (url == currentArtworkUrl && fetched != null) {
                cachedArtworkUrl = url
                cachedArtworkBitmap = fetched
                updateSessionAndNotification()
            }
        }
    }

    private fun downloadDownsampledBitmap(rawUrl: String, maxDimPx: Int): Bitmap? {
        if (!rawUrl.startsWith("http://", ignoreCase = true) &&
            !rawUrl.startsWith("https://", ignoreCase = true)
        ) {
            return null
        }
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(rawUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 6_000
                readTimeout = 8_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "KrypticCarPlay-Media/1.0")
            }
            if (conn.responseCode !in 200..299) return null
            val bytes = conn.inputStream.use { it.readBytes() }
            if (bytes.isEmpty() || bytes.size > 6 * 1024 * 1024) return null

            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            var sampleSize = 1
            while (bounds.outWidth / sampleSize > maxDimPx * 2 ||
                bounds.outHeight / sampleSize > maxDimPx * 2
            ) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
                ?: return null
            // Strip 4:3 black top/bottom letterbox bars from i.ytimg.com hqdefault thumbnails
            val cropped = if (rawUrl.contains("i.ytimg.com", ignoreCase = true) &&
                rawUrl.contains("hqdefault", ignoreCase = true) &&
                decoded.height > 100 && decoded.width > decoded.height
            ) {
                val cropH = (decoded.width * 9) / 16
                if (cropH in 60 until decoded.height) {
                    val yOffset = (decoded.height - cropH) / 2
                    Bitmap.createBitmap(decoded, 0, yOffset, decoded.width, cropH).also {
                        if (it != decoded) decoded.recycle()
                    }
                } else {
                    decoded
                }
            } else {
                decoded
            }
            if (cropped.width > maxDimPx || cropped.height > maxDimPx) {
                val scale = maxDimPx.toFloat() / maxOf(cropped.width, cropped.height).toFloat()
                val scaledW = (cropped.width * scale).toInt().coerceAtLeast(1)
                val scaledH = (cropped.height * scale).toInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(cropped, scaledW, scaledH, true).also {
                    if (it != cropped) cropped.recycle()
                }
            } else {
                cropped
            }
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    private fun activeArtworkBitmap(): Bitmap? {
        return if (currentArtworkUrl.isNotBlank() && cachedArtworkUrl == currentArtworkUrl) {
            cachedArtworkBitmap ?: fallbackArtworkBitmap
        } else {
            fallbackArtworkBitmap
        }
    }

    private fun updateSessionAndNotification(forceRefresh: Boolean = false) {
        val artwork = activeArtworkBitmap()
        val session = mediaSession
        val nowElapsed = android.os.SystemClock.elapsedRealtime()
        var metadataChanged = false
        var notificationChanged = false
        var stateChanged = false

        if (session != null) {
            val stateCode = if (isPlaying) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED
            val speed = if (isPlaying) currentPlaybackRate else 0f
            val predictedPos = if (lastStateIsPlaying == true && lastStateElapsedMs > 0L) {
                lastStatePositionMs + ((nowElapsed - lastStateElapsedMs) * lastStateRate).toLong()
            } else {
                lastStatePositionMs
            }
            val positionDrifted = lastStatePositionMs < 0L || kotlin.math.abs(currentPositionMs - predictedPos) > 2_000L
            if (forceRefresh ||
                lastStateIsPlaying != isPlaying ||
                lastStateRate != speed ||
                lastStateDurationMs != currentDurationMs ||
                positionDrifted
            ) {
                var actions = PlaybackState.ACTION_PLAY or
                    PlaybackState.ACTION_PAUSE or
                    PlaybackState.ACTION_PLAY_PAUSE or
                    PlaybackState.ACTION_STOP
                if (currentDurationMs > 0L) {
                    actions = actions or PlaybackState.ACTION_SEEK_TO
                }
                val stateBuilder = PlaybackState.Builder()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    // On Android 13–16, SystemUI ignores Notification.Action drawables when
                    // ACTION_SKIP_TO_PREVIOUS / ACTION_SKIP_TO_NEXT are set and substitutes its
                    // own thin hollow outlined icons. Placing CustomActions in slots 2 & 3 makes
                    // SystemUI render our bold solid icons while onMediaButtonEvent keeps steering
                    // wheel and Bluetooth next/prev keys working.
                    stateBuilder.addCustomAction(
                        PlaybackState.CustomAction.Builder(
                            ACTION_CUSTOM_PREV,
                            "Previous",
                            R.drawable.ic_media_prev_bold
                        ).build()
                    )
                    stateBuilder.addCustomAction(
                        PlaybackState.CustomAction.Builder(
                            ACTION_CUSTOM_NEXT,
                            "Next",
                            R.drawable.ic_media_next_bold
                        ).build()
                    )
                } else {
                    actions = actions or
                        PlaybackState.ACTION_SKIP_TO_PREVIOUS or
                        PlaybackState.ACTION_SKIP_TO_NEXT
                }
                stateBuilder
                    .setActions(actions)
                    .setState(stateCode, currentPositionMs, speed)
                session.setPlaybackState(stateBuilder.build())
                lastStateIsPlaying = isPlaying
                lastStateRate = speed
                lastStateDurationMs = currentDurationMs
                lastStatePositionMs = currentPositionMs
                lastStateElapsedMs = nowElapsed
                stateChanged = true
            }

            val artworkId = artwork?.let { System.identityHashCode(it) } ?: 0
            val metadataKey = "$currentTitle|$currentSubtitle|$currentAlbum|$currentDurationMs|$artworkId"
            if (forceRefresh || metadataKey != lastMetadataKey) {
                val metaBuilder = MediaMetadata.Builder()
                    .putString(MediaMetadata.METADATA_KEY_TITLE, currentTitle)
                    .putString(MediaMetadata.METADATA_KEY_ARTIST, currentSubtitle)
                if (currentAlbum.isNotBlank()) {
                    metaBuilder.putString(MediaMetadata.METADATA_KEY_ALBUM, currentAlbum)
                }
                if (currentDurationMs > 0L) {
                    metaBuilder.putLong(MediaMetadata.METADATA_KEY_DURATION, currentDurationMs)
                }
                if (artwork != null) {
                    metaBuilder.putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, artwork)
                    metaBuilder.putBitmap(MediaMetadata.METADATA_KEY_ART, artwork)
                    metaBuilder.putBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON, artwork)
                }
                session.setMetadata(metaBuilder.build())
                lastMetadataKey = metadataKey
                metadataChanged = true
            }
        }

        val notifArtworkId = artwork?.let { System.identityHashCode(it) } ?: 0
        val notificationKey = "$currentTitle|$currentSubtitle|$isPlaying|$notifArtworkId"
        notificationChanged = forceRefresh || !isInForeground || notificationKey != lastNotificationKey
        if (!notificationChanged && !metadataChanged && !stateChanged) return
        if (!notificationChanged) return

        val notification = buildNotification(session, artwork)
        runCatching {
            if (!isInForeground) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    startForeground(
                        NOTIFICATION_ID,
                        notification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                    )
                } else {
                    startForeground(NOTIFICATION_ID, notification)
                }
                isInForeground = true
            } else {
                val manager = getSystemService(NotificationManager::class.java)
                manager?.notify(NOTIFICATION_ID, notification)
            }
            lastNotificationKey = notificationKey
        }
    }

    private fun buildNotification(session: MediaSession?, artwork: Bitmap?): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val prevIntent = serviceActionIntent(1, ACTION_PREV)
        val toggleIntent = serviceActionIntent(2, ACTION_TOGGLE_PLAY_PAUSE)
        val nextIntent = serviceActionIntent(3, ACTION_NEXT)
        val stopIntent = serviceActionIntent(4, ACTION_STOP)

        val playPauseIcon = if (isPlaying) {
            R.drawable.ic_media_pause_bold
        } else {
            R.drawable.ic_media_play_bold
        }
        val playPauseLabel = if (isPlaying) {
            getString(R.string.player_pause)
        } else {
            getString(R.string.player_play)
        }

        val mediaStyle = Notification.MediaStyle()
            .setShowActionsInCompactView(0, 1, 2)
        if (session != null) {
            mediaStyle.setMediaSession(session.sessionToken)
        }

        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }

        builder
            .setSmallIcon(R.drawable.ic_stat_kryptic)
            .setContentTitle(currentTitle)
            .setContentText(currentSubtitle.ifBlank { getString(R.string.app_name) })
            .setContentIntent(openAppIntent)
            .setCategory(Notification.CATEGORY_TRANSPORT)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setOngoing(isPlaying)
            .setShowWhen(false)
            .setOnlyAlertOnce(true)
            .addAction(
                Notification.Action.Builder(
                    R.drawable.ic_media_prev_bold,
                    "Previous",
                    prevIntent
                ).build()
            )
            .addAction(
                Notification.Action.Builder(
                    playPauseIcon,
                    playPauseLabel,
                    toggleIntent
                ).build()
            )
            .addAction(
                Notification.Action.Builder(
                    R.drawable.ic_media_next_bold,
                    "Next",
                    nextIntent
                ).build()
            )
            .addAction(
                Notification.Action.Builder(
                    android.R.drawable.ic_menu_close_clear_cancel,
                    getString(R.string.browser_stop),
                    stopIntent
                ).build()
            )
            .setStyle(mediaStyle)

        if (artwork != null) {
            builder.setLargeIcon(artwork)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            builder.setColorized(true)
        }
        return builder.build()
    }

    private fun serviceActionIntent(requestCode: Int, action: String): PendingIntent {
        return PendingIntent.getService(
            this,
            requestCode,
            Intent(this, MediaPlaybackService::class.java).apply { this.action = action },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java) ?: return
            if (manager.getNotificationChannel(CHANNEL_ID) != null) return
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Background Audio",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Lock-screen media controls and cover art for YouTube and YouTube Music"
                setShowBadge(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            manager.createNotificationChannel(channel)
        }
    }

    private fun stopForegroundCompat() {
        isInForeground = false
        lastMetadataKey = null
        lastNotificationKey = null
        lastStateIsPlaying = null
        lastStatePositionMs = -1L
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
    }

    override fun onDestroy() {
        MediaPlaybackBridge.isServiceRunning = false
        artworkFetchJob?.cancel()
        serviceScope.cancel()
        stopForegroundCompat()
        mediaSession?.isActive = false
        mediaSession?.release()
        mediaSession = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val MAX_ARTWORK_PX = 512
        const val CHANNEL_ID = "media_playback_channel"
        const val NOTIFICATION_ID = 4102
        const val ACTION_UPDATE = "com.example.action.MEDIA_UPDATE"
        const val ACTION_TOGGLE_PLAY_PAUSE = "com.example.action.MEDIA_TOGGLE"
        const val ACTION_PREV = "com.example.action.MEDIA_PREV"
        const val ACTION_NEXT = "com.example.action.MEDIA_NEXT"
        const val ACTION_CUSTOM_PREV = "com.example.action.MEDIA_CUSTOM_PREV"
        const val ACTION_CUSTOM_NEXT = "com.example.action.MEDIA_CUSTOM_NEXT"
        const val ACTION_STOP = "com.example.action.MEDIA_STOP"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_SUBTITLE = "extra_subtitle"
        const val EXTRA_ALBUM = "extra_album"
        const val EXTRA_ARTWORK_URL = "extra_artwork_url"
        const val EXTRA_POSITION_MS = "extra_position_ms"
        const val EXTRA_DURATION_MS = "extra_duration_ms"
        const val EXTRA_PLAYBACK_RATE = "extra_playback_rate"
        const val EXTRA_IS_PLAYING = "extra_is_playing"
    }
}

package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.IBinder
import com.example.MainActivity
import com.example.R

interface MediaControlCallback {
    fun onPlayPauseFromNotification()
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
        isPlaying: Boolean
    ) {
        val intent = Intent(context, MediaPlaybackService::class.java).apply {
            action = MediaPlaybackService.ACTION_UPDATE
            putExtra(MediaPlaybackService.EXTRA_TITLE, title.ifBlank { context.getString(R.string.app_name) })
            putExtra(MediaPlaybackService.EXTRA_SUBTITLE, subtitle)
            putExtra(MediaPlaybackService.EXTRA_IS_PLAYING, isPlaying)
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }
    }

    fun stop(context: Context) {
        runCatching {
            context.stopService(Intent(context, MediaPlaybackService::class.java))
        }
    }
}

/**
 * Lightweight foreground media service with platform MediaSession & lock-screen controls
 * so web audio (YouTube / YouTube Music) keeps playing reliably when the phone screen locks.
 */
class MediaPlaybackService : Service() {

    private var mediaSession: MediaSession? = null
    private var currentTitle: String = "Kryptic CarPlay"
    private var currentSubtitle: String = ""
    private var isPlaying: Boolean = true

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        mediaSession = MediaSession(this, "KrypticCarPlayMedia").apply {
            setCallback(object : MediaSession.Callback() {
                override fun onPlay() {
                    MediaPlaybackBridge.callback?.onPlayPauseFromNotification()
                }

                override fun onPause() {
                    MediaPlaybackBridge.callback?.onPlayPauseFromNotification()
                }

                override fun onStop() {
                    MediaPlaybackBridge.callback?.onStopFromNotification()
                    stopSelf()
                }
            })
            isActive = true
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_TOGGLE_PLAY_PAUSE -> {
                MediaPlaybackBridge.callback?.onPlayPauseFromNotification()
                isPlaying = !isPlaying
                updateSessionAndNotification()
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
                isPlaying = intent?.getBooleanExtra(EXTRA_IS_PLAYING, true) ?: true
                MediaPlaybackBridge.isServiceRunning = true
                updateSessionAndNotification()
            }
        }
        return START_NOT_STICKY
    }

    private fun updateSessionAndNotification() {
        val session = mediaSession
        if (session != null) {
            val stateCode = if (isPlaying) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED
            val actions = PlaybackState.ACTION_PLAY or
                PlaybackState.ACTION_PAUSE or
                PlaybackState.ACTION_PLAY_PAUSE or
                PlaybackState.ACTION_STOP
            session.setPlaybackState(
                PlaybackState.Builder()
                    .setActions(actions)
                    .setState(stateCode, PlaybackState.PLAYBACK_POSITION_UNKNOWN, if (isPlaying) 1f else 0f)
                    .build()
            )
            session.setMetadata(
                MediaMetadata.Builder()
                    .putString(MediaMetadata.METADATA_KEY_TITLE, currentTitle)
                    .putString(MediaMetadata.METADATA_KEY_ARTIST, currentSubtitle)
                    .build()
            )
        }

        val notification = buildNotification(session)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        }
    }

    private fun buildNotification(session: MediaSession?): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val toggleIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, MediaPlaybackService::class.java).apply { action = ACTION_TOGGLE_PLAY_PAUSE },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, MediaPlaybackService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val playPauseIcon = if (isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play
        val playPauseLabel = if (isPlaying) getString(R.string.player_pause) else getString(R.string.player_play)

        val mediaStyle = Notification.MediaStyle()
            .setShowActionsInCompactView(0, 1)
        if (session != null) {
            mediaStyle.setMediaSession(session.sessionToken)
        }

        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }

        return builder
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(currentTitle)
            .setContentText(currentSubtitle.ifBlank { getString(R.string.app_name) })
            .setContentIntent(openAppIntent)
            .setOngoing(isPlaying)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setOnlyAlertOnce(true)
            .addAction(Notification.Action.Builder(playPauseIcon, playPauseLabel, toggleIntent).build())
            .addAction(Notification.Action.Builder(android.R.drawable.ic_menu_close_clear_cancel, getString(R.string.browser_stop), stopIntent).build())
            .setStyle(mediaStyle)
            .build()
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
                description = "Lock-screen media controls for YouTube and YouTube Music"
                setShowBadge(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            manager.createNotificationChannel(channel)
        }
    }

    private fun stopForegroundCompat() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
    }

    override fun onDestroy() {
        MediaPlaybackBridge.isServiceRunning = false
        stopForegroundCompat()
        mediaSession?.isActive = false
        mediaSession?.release()
        mediaSession = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val CHANNEL_ID = "media_playback_channel"
        const val NOTIFICATION_ID = 4102
        const val ACTION_UPDATE = "com.example.action.MEDIA_UPDATE"
        const val ACTION_TOGGLE_PLAY_PAUSE = "com.example.action.MEDIA_TOGGLE"
        const val ACTION_STOP = "com.example.action.MEDIA_STOP"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_SUBTITLE = "extra_subtitle"
        const val EXTRA_IS_PLAYING = "extra_is_playing"
    }
}

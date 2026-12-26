package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Color as AndroidColor
import android.media.AudioManager
import android.net.Uri
import android.provider.Settings
import android.util.TypedValue
import android.view.ViewGroup
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.data.SubtitleBackgroundStyle
import com.example.data.SubtitleTextColor
import com.example.data.VideoDecoderMode
import com.example.ui.components.AudioTrackPickerMenu
import com.example.ui.components.DecoderModePickerMenu
import com.example.ui.components.DoubleTapSkipBadge
import com.example.ui.components.MediaTrackOption
import com.example.ui.components.PlaybackSpeedPickerMenu
import com.example.ui.components.SeekPreviewHud
import com.example.ui.components.SubtitleStyleSyncMenu
import com.example.ui.components.VerticalMeterHud
import com.example.ui.components.VideoAspectPickerMenu
import com.example.ui.components.aspectModeLabelRes
import com.example.ui.components.formatSpeedLabel
import com.example.ui.theme.AmberParked
import com.example.ui.theme.ObsidianBase
import com.example.ui.theme.OnTeal
import com.example.ui.theme.TealContainer
import com.example.ui.theme.TealPrimary
import com.example.util.LocalVideoItem
import com.example.util.LocalVideoScanner
import com.example.util.SubtitleOffsetRenderersFactory
import com.example.util.VideoAspectMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class ActivePlayerMenu { NONE, DECODER, AUDIO, SUBTITLES, ASPECT, SPEED }
private enum class GestureOverlayKind { NONE, BRIGHTNESS, VOLUME, SEEK }

@OptIn(UnstableApi::class)
@Composable
fun LocalVideoPlayerScreen(
    video: LocalVideoItem,
    decoderMode: VideoDecoderMode,
    subtitleFontSizeSp: Float,
    subtitleTextColor: SubtitleTextColor,
    subtitleBackgroundStyle: SubtitleBackgroundStyle,
    touchRecoveryTick: Int,
    onDecoderModeChange: (VideoDecoderMode) -> Unit,
    onSubtitleFontSizeChange: (Float) -> Unit,
    onSubtitleTextColorChange: (SubtitleTextColor) -> Unit,
    onSubtitleBackgroundStyleChange: (SubtitleBackgroundStyle) -> Unit,
    onSaveProgress: (positionMs: Long, durationMs: Long, subtitleUri: String?) -> Unit,
    onStartOver: () -> Unit,
    onToastMessage: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val audioManager = remember(context) { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxVolume = remember(audioManager) { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }

    val subtitleLoadedMsg = stringResource(R.string.player_subtitle_loaded)
    val subtitleErrorMsg = stringResource(R.string.player_subtitle_error)
    val unsupportedFormatBody = stringResource(R.string.player_error_unsupported_body)

    var activeMenu by remember { mutableStateOf(ActivePlayerMenu.NONE) }
    var hudVisible by remember { mutableStateOf(true) }
    var isLocked by remember { mutableStateOf(false) }
    var lockPillVisible by remember { mutableStateOf(false) }
    var interactionTick by remember { mutableIntStateOf(0) }
    var isDraggingSlider by remember { mutableStateOf(false) }
    var dragPositionMs by remember { mutableFloatStateOf(0f) }

    var isPlaying by remember { mutableStateOf(true) }
    var isBuffering by remember { mutableStateOf(true) }
    var hasRenderedFirstFrame by remember { mutableStateOf(false) }
    var bufferingElapsedSec by remember { mutableIntStateOf(0) }
    var playerStateLabel by remember { mutableStateOf("Preparing") }
    var isMuted by remember { mutableStateOf(false) }
    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }
    var aspectMode by remember { mutableStateOf(VideoAspectMode.FIT) }
    var currentPosMs by remember { mutableLongStateOf(video.savedPositionMs) }
    var durationMs by remember { mutableLongStateOf(video.durationMs) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var isLandscapeMode by remember { mutableStateOf(false) }

    // Gesture & zoom state
    var gestureKind by remember { mutableStateOf(GestureOverlayKind.NONE) }
    var brightnessLevel by remember {
        val winVal = activity?.window?.attributes?.screenBrightness ?: -1f
        val initial = if (winVal in 0f..1f) {
            winVal
        } else {
            runCatching {
                Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS) / 255f
            }.getOrDefault(0.5f)
        }
        mutableFloatStateOf(initial.coerceIn(0.02f, 1f))
    }
    var volumeLevel by remember {
        mutableFloatStateOf(audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVolume)
    }
    var seekPreviewTargetMs by remember { mutableLongStateOf(0L) }
    var seekPreviewDeltaMs by remember { mutableLongStateOf(0L) }
    var doubleTapSide by remember { mutableStateOf<Int?>(null) } // -1 left, +1 right
    var pinchZoom by remember { mutableFloatStateOf(1f) }
    var pinchOffset by remember { mutableStateOf(Offset.Zero) }
    var showZoomBadge by remember { mutableStateOf(false) }

    // Live subtitle sync offset (ms): positive delays subtitles, negative advances them
    var subtitleSyncOffsetMs by remember(video.uriString) { mutableLongStateOf(0L) }
    val subtitleOffsetAtomic = remember { AtomicLong(0L) }
    subtitleOffsetAtomic.set(subtitleSyncOffsetMs)

    var resumePlayWhenReady by remember(video.uriString) { mutableStateOf(true) }
    var retryNonce by remember(video.uriString) { mutableIntStateOf(0) }

    var externalSubtitleUri by remember(video.uriString) {
        mutableStateOf(video.savedSubtitleUri?.let { runCatching { Uri.parse(it) }.getOrNull() })
    }
    var audioTracks by remember { mutableStateOf<List<MediaTrackOption>>(emptyList()) }
    var subtitleTracks by remember { mutableStateOf<List<MediaTrackOption>>(emptyList()) }
    var isSubtitlesOff by remember { mutableStateOf(false) }
    var hasUnsupportedSelectedAudio by remember { mutableStateOf(false) }
    var showResumeBanner by remember(video.uriString) { mutableStateOf(video.hasResumePoint) }

    // Preserve and restore window brightness & orientation on exit
    DisposableEffect(activity) {
        val originalBrightness = activity?.window?.attributes?.screenBrightness
            ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        val originalOrientation = activity?.requestedOrientation
            ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        onDispose {
            activity?.window?.let { window ->
                val attrs = window.attributes
                attrs.screenBrightness = originalBrightness
                window.attributes = attrs
            }
            activity?.requestedOrientation = originalOrientation
        }
    }

    fun applyWindowBrightness(level: Float) {
        val clamped = level.coerceIn(0.01f, 1f)
        brightnessLevel = clamped
        activity?.window?.let { window ->
            val attrs = window.attributes
            attrs.screenBrightness = clamped
            window.attributes = attrs
        }
    }

    fun applyStreamVolume(level: Float) {
        val clamped = level.coerceIn(0f, 1f)
        volumeLevel = clamped
        val targetStep = (clamped * maxVolume).roundToInt().coerceIn(0, maxVolume)
        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetStep, 0)
        if (targetStep > 0 && isMuted) {
            isMuted = false
        }
    }

    fun bumpAutoHide() {
        hudVisible = true
        interactionTick++
    }

    val exoPlayer = remember(video.uriString, decoderMode, retryNonce) {
        val renderersFactory = SubtitleOffsetRenderersFactory(
            context = context,
            decoderMode = decoderMode,
            subtitleOffsetMs = subtitleOffsetAtomic
        )
        val trackSelector = DefaultTrackSelector(context).apply {
            parameters = buildUponParameters()
                .setExceedVideoConstraintsIfNecessary(true)
                .setExceedRendererCapabilitiesIfNecessary(true)
                .build()
        }
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(10_000, 30_000, 500, 1_000)
            .build()
        ExoPlayer.Builder(context, renderersFactory)
            .setTrackSelector(trackSelector)
            .setLoadControl(loadControl)
            .build()
            .apply {
                playWhenReady = resumePlayWhenReady
                volume = if (isMuted) 0f else 1f
                setPlaybackSpeed(playbackSpeed)
            }
    }

    fun buildMediaItem(subUri: Uri?): MediaItem {
        val builder = MediaItem.Builder().setUri(video.uri)
        if (subUri != null) {
            val mime = LocalVideoScanner.resolveSubtitleMimeType(context, subUri)
            val subConfig = MediaItem.SubtitleConfiguration.Builder(subUri)
                .setMimeType(mime)
                .setLabel("External")
                .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                .build()
            builder.setSubtitleConfigurations(listOf(subConfig))
        }
        return builder.build()
    }

    fun refreshTracksFromPlayer(player: Player) {
        val tracks = player.currentTracks
        audioTracks = extractTrackOptions(tracks, C.TRACK_TYPE_AUDIO, "Audio")
        subtitleTracks = extractTrackOptions(tracks, C.TRACK_TYPE_TEXT, "Subtitle")
        isSubtitlesOff = player.trackSelectionParameters.disabledTrackTypes.contains(C.TRACK_TYPE_TEXT) ||
            subtitleTracks.none { it.isSelected }
        hasUnsupportedSelectedAudio = audioTracks.isNotEmpty() && audioTracks.none { it.isSupported }
    }

    LaunchedEffect(exoPlayer, externalSubtitleUri) {
        val resumeTarget = if (currentPosMs > 0L) currentPosMs else video.savedPositionMs
        errorText = null
        hasRenderedFirstFrame = false
        bufferingElapsedSec = 0
        isBuffering = true
        playerStateLabel = "Preparing"
        val candidateSub = externalSubtitleUri
        val safeSubUri = if (candidateSub != null) {
            val readable = withContext(Dispatchers.IO) {
                LocalVideoScanner.canReadUri(context, candidateSub)
            }
            if (readable) candidateSub else {
                externalSubtitleUri = null
                null
            }
        } else {
            null
        }
        exoPlayer.setMediaItem(buildMediaItem(safeSubUri), resumeTarget.coerceAtLeast(0L))
        exoPlayer.prepare()
        if (safeSubUri != null) {
            exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                .buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                .build()
        }
    }

    LaunchedEffect(exoPlayer, isBuffering, hasRenderedFirstFrame, errorText) {
        if (isBuffering && !hasRenderedFirstFrame && errorText == null) {
            bufferingElapsedSec = 0
            while (isBuffering && !hasRenderedFirstFrame && errorText == null) {
                delay(1000L)
                bufferingElapsedSec++
            }
        } else {
            bufferingElapsedSec = 0
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
                if (!playing) {
                    onSaveProgress(
                        exoPlayer.currentPosition.coerceAtLeast(0L),
                        exoPlayer.duration.takeIf { it > 0L } ?: durationMs,
                        externalSubtitleUri?.toString()
                    )
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                playerStateLabel = when (playbackState) {
                    Player.STATE_IDLE -> "Idle"
                    Player.STATE_BUFFERING -> "Buffering"
                    Player.STATE_READY -> "Ready"
                    Player.STATE_ENDED -> "Ended"
                    else -> "Loading"
                }
                isBuffering = playbackState == Player.STATE_BUFFERING && !hasRenderedFirstFrame
                if (playbackState == Player.STATE_READY && exoPlayer.duration > 0L) {
                    durationMs = exoPlayer.duration
                }
                if (playbackState == Player.STATE_ENDED) {
                    onSaveProgress(0L, durationMs, externalSubtitleUri?.toString())
                    hudVisible = true
                }
            }

            override fun onRenderedFirstFrame() {
                hasRenderedFirstFrame = true
                isBuffering = false
                playerStateLabel = "Playing"
            }

            override fun onTracksChanged(tracks: Tracks) {
                refreshTracksFromPlayer(exoPlayer)
            }

            override fun onPlayerError(error: PlaybackException) {
                errorText = unsupportedFormatBody
                hudVisible = true
            }
        }
        exoPlayer.addListener(listener)

        onDispose {
            val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
            currentPosMs = pos
            resumePlayWhenReady = exoPlayer.playWhenReady
            onSaveProgress(
                pos,
                exoPlayer.duration.takeIf { it > 0L } ?: durationMs,
                externalSubtitleUri?.toString()
            )
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    LaunchedEffect(exoPlayer, isDraggingSlider) {
        var tickCount = 0
        while (true) {
            if (!isDraggingSlider) {
                val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
                currentPosMs = pos
                if (exoPlayer.duration > 0L) {
                    durationMs = exoPlayer.duration
                }
                tickCount++
                if (exoPlayer.isPlaying && tickCount % 10 == 0) {
                    onSaveProgress(pos, durationMs, externalSubtitleUri?.toString())
                }
            }
            delay(500L)
        }
    }

    LaunchedEffect(touchRecoveryTick) {
        if (touchRecoveryTick > 0) refreshTracksFromPlayer(exoPlayer)
    }

    LaunchedEffect(hudVisible, interactionTick, isDraggingSlider, activeMenu, isPlaying, isLocked) {
        if (hudVisible && !isLocked && !isDraggingSlider && activeMenu == ActivePlayerMenu.NONE && isPlaying) {
            delay(4000L)
            hudVisible = false
        }
    }

    LaunchedEffect(lockPillVisible, isLocked) {
        if (isLocked && lockPillVisible) {
            delay(3000L)
            lockPillVisible = false
        }
    }

    LaunchedEffect(doubleTapSide) {
        if (doubleTapSide != null) {
            delay(650L)
            doubleTapSide = null
        }
    }

    LaunchedEffect(showZoomBadge, pinchZoom) {
        if (showZoomBadge) {
            delay(1100L)
            showZoomBadge = false
        }
    }

    LaunchedEffect(showResumeBanner) {
        if (showResumeBanner) {
            delay(6000L)
            showResumeBanner = false
        }
    }

    val openSubtitleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val savedNow = exoPlayer.currentPosition.coerceAtLeast(0L)
            currentPosMs = savedNow
            externalSubtitleUri = uri
            isSubtitlesOff = false
            onSaveProgress(savedNow, durationMs, uri.toString())
            onToastMessage(subtitleLoadedMsg)
        }
    }

    BackHandler {
        when {
            isLocked -> lockPillVisible = true
            activeMenu != ActivePlayerMenu.NONE -> {
                activeMenu = ActivePlayerMenu.NONE
                bumpAutoHide()
            }
            else -> onClose()
        }
    }

    val baseScale = when (aspectMode) {
        VideoAspectMode.FIT -> 1.0f
        VideoAspectMode.FILL -> 1.0f
        VideoAspectMode.ZOOM -> 1.30f
        VideoAspectMode.MAX -> 1.60f
    }
    val effectiveScale = (baseScale * pinchZoom).coerceIn(1.0f, 3.6f)
    val resizeMode = if (aspectMode == VideoAspectMode.FIT) {
        AspectRatioFrameLayout.RESIZE_MODE_FIT
    } else {
        AspectRatioFrameLayout.RESIZE_MODE_ZOOM
    }

    val latestIsLocked by rememberUpdatedState(isLocked)
    val latestMenuOpen by rememberUpdatedState(activeMenu != ActivePlayerMenu.NONE)
    val latestDurationMs by rememberUpdatedState(durationMs)
    val latestExoPlayer by rememberUpdatedState(exoPlayer)
    val latestBrightness by rememberUpdatedState(brightnessLevel)
    val latestVolume by rememberUpdatedState(volumeLevel)
    val latestHudVisible by rememberUpdatedState(hudVisible)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .clipToBounds()
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = {
                        when {
                            latestIsLocked -> lockPillVisible = !lockPillVisible
                            latestMenuOpen -> {
                                activeMenu = ActivePlayerMenu.NONE
                                bumpAutoHide()
                            }
                            latestHudVisible -> hudVisible = false
                            else -> bumpAutoHide()
                        }
                    },
                    onDoubleTap = { offset ->
                        if (latestIsLocked || latestMenuOpen) return@detectTapGestures
                        val width = size.width.toFloat().coerceAtLeast(1f)
                        val xRatio = offset.x / width
                        when {
                            xRatio < 0.35f -> {
                                val target = (latestExoPlayer.currentPosition - 10_000L).coerceAtLeast(0L)
                                latestExoPlayer.seekTo(target)
                                currentPosMs = target
                                doubleTapSide = -1
                            }
                            xRatio > 0.65f -> {
                                val maxDur = if (latestDurationMs > 0L) latestDurationMs else Long.MAX_VALUE
                                val target = (latestExoPlayer.currentPosition + 10_000L).coerceAtMost(maxDur)
                                latestExoPlayer.seekTo(target)
                                currentPosMs = target
                                doubleTapSide = 1
                            }
                            else -> {
                                if (latestExoPlayer.isPlaying) {
                                    latestExoPlayer.pause()
                                } else {
                                    if (latestExoPlayer.playbackState == Player.STATE_ENDED) {
                                        latestExoPlayer.seekTo(0L)
                                    }
                                    latestExoPlayer.play()
                                }
                                bumpAutoHide()
                            }
                        }
                    }
                )
            }
            .pointerInput(Unit) {
                val touchSlop = viewConfiguration.touchSlop
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (latestIsLocked || latestMenuOpen) return@awaitEachGesture

                    val startX = down.position.x
                    val isLeftSide = startX < size.width / 2f
                    var totalDx = 0f
                    var totalDy = 0f
                    var activeGesture = GestureOverlayKind.NONE
                    var startBrightness = latestBrightness
                    var startVolume = latestVolume
                    var startSeekPos = latestExoPlayer.currentPosition.coerceAtLeast(0L)
                    var pinchActive = false

                    while (true) {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.isEmpty()) {
                            if (activeGesture == GestureOverlayKind.SEEK) {
                                latestExoPlayer.seekTo(seekPreviewTargetMs)
                                currentPosMs = seekPreviewTargetMs
                            }
                            gestureKind = GestureOverlayKind.NONE
                            break
                        }

                        if (pressed.size >= 2) {
                            pinchActive = true
                            activeGesture = GestureOverlayKind.NONE
                            gestureKind = GestureOverlayKind.NONE
                            val zoomChange = event.calculateZoom()
                            val panChange = event.calculatePan()
                            val nextZoom = (pinchZoom * zoomChange).coerceIn(1.0f, 3.0f)
                            pinchZoom = nextZoom
                            if (nextZoom <= 1.01f) {
                                pinchOffset = Offset.Zero
                            } else {
                                val maxX = (size.width * (nextZoom - 1f)) / 2f
                                val maxY = (size.height * (nextZoom - 1f)) / 2f
                                pinchOffset = Offset(
                                    x = (pinchOffset.x + panChange.x).coerceIn(-maxX, maxX),
                                    y = (pinchOffset.y + panChange.y).coerceIn(-maxY, maxY)
                                )
                            }
                            showZoomBadge = true
                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                            continue
                        }

                        if (pinchActive) continue

                        val change = pressed.first()
                        val dx = change.position.x - change.previousPosition.x
                        val dy = change.position.y - change.previousPosition.y
                        totalDx += dx
                        totalDy += dy

                        if (activeGesture == GestureOverlayKind.NONE) {
                            if (abs(totalDx) > touchSlop * 1.4f && abs(totalDx) > abs(totalDy) * 1.25f) {
                                activeGesture = GestureOverlayKind.SEEK
                                startSeekPos = latestExoPlayer.currentPosition.coerceAtLeast(0L)
                                seekPreviewTargetMs = startSeekPos
                                seekPreviewDeltaMs = 0L
                            } else if (abs(totalDy) > touchSlop * 1.4f && abs(totalDy) > abs(totalDx) * 1.25f) {
                                if (isLeftSide) {
                                    activeGesture = GestureOverlayKind.BRIGHTNESS
                                    startBrightness = latestBrightness
                                } else {
                                    activeGesture = GestureOverlayKind.VOLUME
                                    startVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVolume
                                }
                            }
                        }

                        when (activeGesture) {
                            GestureOverlayKind.BRIGHTNESS -> {
                                val heightPx = size.height.toFloat().coerceAtLeast(1f)
                                val deltaFrac = -totalDy / (heightPx * 0.72f)
                                applyWindowBrightness(startBrightness + deltaFrac)
                                gestureKind = GestureOverlayKind.BRIGHTNESS
                                change.consume()
                            }
                            GestureOverlayKind.VOLUME -> {
                                val heightPx = size.height.toFloat().coerceAtLeast(1f)
                                val deltaFrac = -totalDy / (heightPx * 0.72f)
                                applyStreamVolume(startVolume + deltaFrac)
                                gestureKind = GestureOverlayKind.VOLUME
                                change.consume()
                            }
                            GestureOverlayKind.SEEK -> {
                                val widthPx = size.width.toFloat().coerceAtLeast(1f)
                                val scrubSpanMs = 90_000f // full-width swipe = 90 seconds
                                val deltaMs = ((totalDx / widthPx) * scrubSpanMs).toLong()
                                val maxDur = if (latestDurationMs > 0L) latestDurationMs else Long.MAX_VALUE
                                val target = (startSeekPos + deltaMs).coerceIn(0L, maxDur)
                                seekPreviewTargetMs = target
                                seekPreviewDeltaMs = target - startSeekPos
                                gestureKind = GestureOverlayKind.SEEK
                                change.consume()
                            }
                            GestureOverlayKind.NONE -> Unit
                        }
                    }
                }
            }
            .testTag("local_player_root")
    ) {
        val compactTopBar = maxWidth < 520.dp

        // Media3 + NextLib FFmpeg PlayerView with live subtitle styling
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = false
                    setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                    setBackgroundColor(AndroidColor.BLACK)
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
            },
            update = { view ->
                if (view.player !== exoPlayer) {
                    view.player = exoPlayer
                }
                view.resizeMode = resizeMode
                view.scaleX = effectiveScale
                view.scaleY = effectiveScale
                view.translationX = pinchOffset.x
                view.translationY = pinchOffset.y
                view.subtitleView?.apply {
                    val (bgColor, edgeType) = when (subtitleBackgroundStyle) {
                        SubtitleBackgroundStyle.BOX ->
                            AndroidColor.argb(165, 0, 0, 0) to CaptionStyleCompat.EDGE_TYPE_NONE
                        SubtitleBackgroundStyle.OUTLINE ->
                            AndroidColor.TRANSPARENT to CaptionStyleCompat.EDGE_TYPE_OUTLINE
                        SubtitleBackgroundStyle.SHADOW ->
                            AndroidColor.TRANSPARENT to CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW
                    }
                    setStyle(
                        CaptionStyleCompat(
                            subtitleTextColor.argb,
                            bgColor,
                            AndroidColor.TRANSPARENT,
                            edgeType,
                            AndroidColor.BLACK,
                            null
                        )
                    )
                    setFixedTextSize(TypedValue.COMPLEX_UNIT_SP, subtitleFontSizeSp)
                    setApplyEmbeddedStyles(false)
                    setApplyEmbeddedFontSizes(false)
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .clipToBounds()
        )

        // Vertical gesture meters (placed on opposite side from thumb!)
        AnimatedVisibility(
            visible = gestureKind == GestureOverlayKind.BRIGHTNESS,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 28.dp)
        ) {
            VerticalMeterHud(isBrightness = true, fraction = brightnessLevel)
        }
        AnimatedVisibility(
            visible = gestureKind == GestureOverlayKind.VOLUME,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 28.dp)
        ) {
            VerticalMeterHud(isBrightness = false, fraction = volumeLevel)
        }

        // Horizontal seek preview overlay
        AnimatedVisibility(
            visible = gestureKind == GestureOverlayKind.SEEK,
            enter = fadeIn() + scaleIn(initialScale = 0.92f),
            exit = fadeOut() + scaleOut(targetScale = 0.92f),
            modifier = Modifier.align(Alignment.Center)
        ) {
            SeekPreviewHud(targetMs = seekPreviewTargetMs, deltaMs = seekPreviewDeltaMs)
        }

        // Pinch zoom live percentage chip
        AnimatedVisibility(
            visible = showZoomBadge && gestureKind == GestureOverlayKind.NONE,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(top = 68.dp)
        ) {
            Surface(
                color = ObsidianBase.copy(alpha = 0.86f),
                shape = CircleShape,
                modifier = Modifier.testTag("gesture_zoom_badge")
            ) {
                Text(
                    text = "${(effectiveScale * 100f).roundToInt()}%",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = TealPrimary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        }

        // Double-tap ±10s ripple badges
        AnimatedVisibility(
            visible = doubleTapSide == -1,
            enter = fadeIn() + scaleIn(initialScale = 0.85f),
            exit = fadeOut() + scaleOut(targetScale = 0.85f),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 40.dp)
        ) {
            DoubleTapSkipBadge(isForward = false)
        }
        AnimatedVisibility(
            visible = doubleTapSide == 1,
            enter = fadeIn() + scaleIn(initialScale = 0.85f),
            exit = fadeOut() + scaleOut(targetScale = 0.85f),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 40.dp)
        ) {
            DoubleTapSkipBadge(isForward = true)
        }

        // Buffering spinner + 8s recovery (with one-tap Try SW)
        if (isBuffering && errorText == null) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 24.dp)
            ) {
                CircularProgressIndicator(color = TealPrimary, modifier = Modifier.size(48.dp))
                if (bufferingElapsedSec >= 8 && !hasRenderedFirstFrame) {
                    val resText = video.resolutionLabel ?: "${video.width}×${video.height}"
                    Surface(
                        color = ObsidianBase.copy(alpha = 0.90f),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(16.dp)
                        ) {
                            Text(
                                text = "Still $playerStateLabel (${bufferingElapsedSec}s) · $resText · ${decoderMode.badge}",
                                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                color = AmberParked
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (decoderMode != VideoDecoderMode.SW) {
                                    Button(
                                        onClick = {
                                            currentPosMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                                            onDecoderModeChange(VideoDecoderMode.SW)
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = TealContainer, contentColor = TealPrimary),
                                        shape = CircleShape,
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Text(stringResource(R.string.player_decoder_try_sw))
                                    }
                                }
                                if (externalSubtitleUri != null) {
                                    Button(
                                        onClick = {
                                            externalSubtitleUri = null
                                            isSubtitlesOff = true
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = TealContainer, contentColor = TealPrimary),
                                        shape = CircleShape,
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Text("No subs")
                                    }
                                }
                                Button(
                                    onClick = {
                                        currentPosMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                                        resumePlayWhenReady = true
                                        retryNonce++
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = TealPrimary, contentColor = OnTeal),
                                    shape = CircleShape,
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text("Retry", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Unsupported audio warning banner
        if (hasUnsupportedSelectedAudio && errorText == null && !isLocked) {
            Surface(
                color = ObsidianBase.copy(alpha = 0.88f),
                shape = CircleShape,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(top = 72.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        tint = AmberParked,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.player_audio_unsupported_banner),
                        style = MaterialTheme.typography.labelMedium,
                        color = AmberParked
                    )
                }
            }
        }

        // Resume toast pill with one-tap Start Over
        AnimatedVisibility(
            visible = showResumeBanner && errorText == null && !isLocked,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(bottom = if (hudVisible) 118.dp else 28.dp)
        ) {
            Surface(
                color = ObsidianBase.copy(alpha = 0.90f),
                shape = CircleShape,
                modifier = Modifier.testTag("local_player_resume_banner")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp)
                ) {
                    Text(
                        text = stringResource(
                            R.string.videos_resumed_at,
                            LocalVideoScanner.formatDuration(video.savedPositionMs)
                        ),
                        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Surface(
                        color = TealContainer,
                        shape = CircleShape,
                        modifier = Modifier
                            .height(48.dp)
                            .clip(CircleShape)
                            .clickable {
                                exoPlayer.seekTo(0L)
                                currentPosMs = 0L
                                showResumeBanner = false
                                onStartOver()
                                bumpAutoHide()
                            }
                            .testTag("local_player_start_over_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 12.dp)
                        ) {
                            Icon(Icons.Rounded.Replay, null, tint = TealPrimary, modifier = Modifier.size(16.dp))
                            Text(
                                text = stringResource(R.string.videos_start_over),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = TealPrimary
                            )
                        }
                    }
                }
            }
        }

        // Playback error overlay with Try SW fallback
        if (errorText != null) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .background(ObsidianBase.copy(alpha = 0.92f))
                    .padding(24.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Rounded.WarningAmber, null, tint = AmberParked, modifier = Modifier.size(40.dp))
                    Text(
                        text = stringResource(R.string.player_error_title),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = errorText.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (decoderMode != VideoDecoderMode.SW) {
                            Button(
                                onClick = {
                                    errorText = null
                                    currentPosMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                                    onDecoderModeChange(VideoDecoderMode.SW)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = TealPrimary, contentColor = OnTeal),
                                shape = CircleShape,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("local_player_try_sw_button")
                            ) {
                                Text(stringResource(R.string.player_decoder_try_sw), fontWeight = FontWeight.Bold)
                            }
                        }
                        Button(
                            onClick = {
                                errorText = null
                                exoPlayer.prepare()
                                exoPlayer.playWhenReady = true
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = TealContainer, contentColor = TealPrimary),
                            shape = CircleShape,
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text(stringResource(R.string.player_error_retry), fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = onClose,
                            colors = ButtonDefaults.buttonColors(containerColor = ObsidianBase, contentColor = Color.White),
                            shape = CircleShape,
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text(stringResource(R.string.browser_exit_fullscreen))
                        }
                    }
                }
            }
        }

        // Screen-locked floating unlock pill
        AnimatedVisibility(
            visible = isLocked && lockPillVisible && errorText == null,
            enter = fadeIn() + scaleIn(initialScale = 0.9f),
            exit = fadeOut() + scaleOut(targetScale = 0.9f),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(start = 18.dp)
        ) {
            Surface(
                color = ObsidianBase.copy(alpha = 0.88f),
                shape = CircleShape,
                tonalElevation = 6.dp,
                modifier = Modifier
                    .height(52.dp)
                    .clip(CircleShape)
                    .clickable {
                        isLocked = false
                        lockPillVisible = false
                        bumpAutoHide()
                    }
                    .testTag("local_player_unlock_button")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = 18.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LockOpen,
                        contentDescription = stringResource(R.string.player_unlock),
                        tint = AmberParked,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = stringResource(R.string.player_unlock),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = AmberParked
                    )
                }
            }
        }

        // MX Player-style essential overlay HUD
        AnimatedVisibility(
            visible = hudVisible && !isLocked && errorText == null,
            enter = fadeIn(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)),
            exit = fadeOut(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(128.dp)
                        .align(Alignment.TopCenter)
                        .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.86f), Color.Transparent)))
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(168.dp)
                        .align(Alignment.BottomCenter)
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.90f))))
                )

                Column(
                    verticalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    // Top bar: Back · Title · HW+/HW/SW · Audio · Subs · Aspect
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        LocalHudCircleButton(
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.browser_exit_fullscreen),
                            containerColor = ObsidianBase.copy(alpha = 0.74f),
                            iconTint = Color.White,
                            buttonSize = 48.dp,
                            iconSize = 22.dp,
                            onClick = onClose,
                            testTag = "local_player_back_button"
                        )

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = video.title,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp
                                ),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val meta = listOfNotNull(video.resolutionLabel, video.formatLabel).joinToString(" · ")
                            if (meta.isNotBlank()) {
                                Text(
                                    text = meta,
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = TealPrimary,
                                    maxLines = 1
                                )
                            }
                        }

                        // Decoder badge (HW / HW+ / SW)
                        LocalHudPillButton(
                            label = decoderMode.badge,
                            icon = null,
                            isActive = activeMenu == ActivePlayerMenu.DECODER || decoderMode == VideoDecoderMode.SW,
                            accent = if (decoderMode == VideoDecoderMode.SW) AmberParked else TealPrimary,
                            onClick = {
                                bumpAutoHide()
                                activeMenu = if (activeMenu == ActivePlayerMenu.DECODER) ActivePlayerMenu.NONE else ActivePlayerMenu.DECODER
                            },
                            testTag = "local_player_decoder_button"
                        )

                        LocalHudPillButton(
                            label = if (compactTopBar) "" else stringResource(R.string.player_audio_tracks),
                            icon = Icons.Rounded.Audiotrack,
                            isActive = activeMenu == ActivePlayerMenu.AUDIO,
                            accent = TealPrimary,
                            onClick = {
                                bumpAutoHide()
                                activeMenu = if (activeMenu == ActivePlayerMenu.AUDIO) ActivePlayerMenu.NONE else ActivePlayerMenu.AUDIO
                            },
                            testTag = "local_player_audio_button"
                        )

                        LocalHudPillButton(
                            label = if (compactTopBar) "" else stringResource(R.string.player_subtitles),
                            icon = Icons.Rounded.ClosedCaption,
                            isActive = activeMenu == ActivePlayerMenu.SUBTITLES || (!isSubtitlesOff && subtitleTracks.isNotEmpty()),
                            accent = TealPrimary,
                            onClick = {
                                bumpAutoHide()
                                activeMenu = if (activeMenu == ActivePlayerMenu.SUBTITLES) ActivePlayerMenu.NONE else ActivePlayerMenu.SUBTITLES
                            },
                            testTag = "local_player_subtitles_button"
                        )

                        LocalHudPillButton(
                            label = if (compactTopBar) "" else stringResource(aspectModeLabelRes(aspectMode)),
                            icon = Icons.Rounded.AspectRatio,
                            isActive = activeMenu == ActivePlayerMenu.ASPECT,
                            accent = TealPrimary,
                            onClick = {
                                bumpAutoHide()
                                activeMenu = if (activeMenu == ActivePlayerMenu.ASPECT) ActivePlayerMenu.NONE else ActivePlayerMenu.ASPECT
                            },
                            testTag = "local_player_aspect_button"
                        )
                    }

                    // Center hero transport controls
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(28.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        LocalHudCircleButton(
                            icon = Icons.Rounded.Replay10,
                            contentDescription = stringResource(R.string.player_rewind_10),
                            containerColor = ObsidianBase.copy(alpha = 0.74f),
                            iconTint = Color.White,
                            buttonSize = 58.dp,
                            iconSize = 30.dp,
                            onClick = {
                                bumpAutoHide()
                                val target = (exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L)
                                exoPlayer.seekTo(target)
                                currentPosMs = target
                            },
                            testTag = "local_player_rewind_button"
                        )

                        LocalHudCircleButton(
                            icon = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = stringResource(if (isPlaying) R.string.player_pause else R.string.player_play),
                            containerColor = TealPrimary,
                            iconTint = OnTeal,
                            buttonSize = 72.dp,
                            iconSize = 38.dp,
                            onClick = {
                                bumpAutoHide()
                                if (exoPlayer.isPlaying) {
                                    exoPlayer.pause()
                                } else {
                                    if (exoPlayer.playbackState == Player.STATE_ENDED) exoPlayer.seekTo(0L)
                                    exoPlayer.play()
                                }
                            },
                            testTag = "local_player_play_pause_button"
                        )

                        LocalHudCircleButton(
                            icon = Icons.Rounded.Forward10,
                            contentDescription = stringResource(R.string.player_forward_10),
                            containerColor = ObsidianBase.copy(alpha = 0.74f),
                            iconTint = Color.White,
                            buttonSize = 58.dp,
                            iconSize = 30.dp,
                            onClick = {
                                bumpAutoHide()
                                val maxDur = if (durationMs > 0L) durationMs else Long.MAX_VALUE
                                val target = (exoPlayer.currentPosition + 10_000L).coerceAtMost(maxDur)
                                exoPlayer.seekTo(target)
                                currentPosMs = target
                            },
                            testTag = "local_player_forward_button"
                        )
                    }

                    // Bottom bar: seek slider + timestamps + Lock / Rotate / Mute / Speed
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        val effectivePosMs = if (isDraggingSlider) dragPositionMs.toLong() else currentPosMs
                        Slider(
                            value = if (durationMs > 0L) effectivePosMs.toFloat().coerceIn(0f, durationMs.toFloat()) else 0f,
                            onValueChange = { value ->
                                isDraggingSlider = true
                                dragPositionMs = value
                                interactionTick++
                            },
                            onValueChangeFinished = {
                                val target = dragPositionMs.toLong()
                                isDraggingSlider = false
                                exoPlayer.seekTo(target)
                                currentPosMs = target
                                bumpAutoHide()
                            },
                            valueRange = 0f..(if (durationMs > 0L) durationMs.toFloat() else 1f),
                            enabled = durationMs > 0L,
                            colors = SliderDefaults.colors(
                                thumbColor = TealPrimary,
                                activeTrackColor = TealPrimary,
                                inactiveTrackColor = Color.White.copy(alpha = 0.28f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("local_player_seek_slider")
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = LocalVideoScanner.formatDuration(effectivePosMs),
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = Color.White
                                )
                                Text("/", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.6f))
                                Text(
                                    text = LocalVideoScanner.formatDuration(durationMs),
                                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                    color = Color.White.copy(alpha = 0.72f)
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                LocalHudCircleButton(
                                    icon = Icons.Rounded.Lock,
                                    contentDescription = stringResource(R.string.player_lock),
                                    containerColor = ObsidianBase.copy(alpha = 0.74f),
                                    iconTint = Color.White,
                                    buttonSize = 48.dp,
                                    iconSize = 20.dp,
                                    onClick = {
                                        activeMenu = ActivePlayerMenu.NONE
                                        isLocked = true
                                        hudVisible = false
                                        lockPillVisible = true
                                    },
                                    testTag = "local_player_lock_button"
                                )

                                LocalHudCircleButton(
                                    icon = Icons.Rounded.ScreenRotation,
                                    contentDescription = stringResource(R.string.player_rotate),
                                    containerColor = if (isLandscapeMode) TealContainer.copy(alpha = 0.9f) else ObsidianBase.copy(alpha = 0.74f),
                                    iconTint = if (isLandscapeMode) TealPrimary else Color.White,
                                    buttonSize = 48.dp,
                                    iconSize = 20.dp,
                                    onClick = {
                                        bumpAutoHide()
                                        isLandscapeMode = !isLandscapeMode
                                        activity?.requestedOrientation = if (isLandscapeMode) {
                                            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                                        } else {
                                            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                                        }
                                    },
                                    testTag = "local_player_rotate_button"
                                )

                                LocalHudCircleButton(
                                    icon = if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                                    contentDescription = stringResource(if (isMuted) R.string.player_unmute else R.string.player_mute),
                                    containerColor = ObsidianBase.copy(alpha = 0.74f),
                                    iconTint = if (isMuted) AmberParked else Color.White,
                                    buttonSize = 48.dp,
                                    iconSize = 20.dp,
                                    onClick = {
                                        bumpAutoHide()
                                        isMuted = !isMuted
                                        exoPlayer.volume = if (isMuted) 0f else 1f
                                    },
                                    testTag = "local_player_mute_button"
                                )

                                LocalHudPillButton(
                                    label = formatSpeedLabel(playbackSpeed),
                                    icon = null,
                                    isActive = activeMenu == ActivePlayerMenu.SPEED || playbackSpeed != 1.0f,
                                    accent = TealPrimary,
                                    onClick = {
                                        bumpAutoHide()
                                        activeMenu = if (activeMenu == ActivePlayerMenu.SPEED) ActivePlayerMenu.NONE else ActivePlayerMenu.SPEED
                                    },
                                    testTag = "local_player_speed_button"
                                )
                            }
                        }
                    }
                }

                // Active popup menus
                AnimatedVisibility(
                    visible = activeMenu == ActivePlayerMenu.DECODER,
                    enter = fadeIn() + scaleIn(initialScale = 0.94f),
                    exit = fadeOut() + scaleOut(targetScale = 0.94f),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .padding(top = 64.dp, end = 14.dp)
                ) {
                    DecoderModePickerMenu(
                        selectedMode = decoderMode,
                        onSelectMode = { mode ->
                            activeMenu = ActivePlayerMenu.NONE
                            if (mode != decoderMode) {
                                currentPosMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                                resumePlayWhenReady = exoPlayer.isPlaying || exoPlayer.playWhenReady
                                onDecoderModeChange(mode)
                            }
                            bumpAutoHide()
                        }
                    )
                }

                AnimatedVisibility(
                    visible = activeMenu == ActivePlayerMenu.AUDIO,
                    enter = fadeIn() + scaleIn(initialScale = 0.94f),
                    exit = fadeOut() + scaleOut(targetScale = 0.94f),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .padding(top = 64.dp, end = 14.dp)
                ) {
                    AudioTrackPickerMenu(
                        tracks = audioTracks,
                        onSelectTrack = { track ->
                            applyTrackOverride(exoPlayer, C.TRACK_TYPE_AUDIO, track)
                            activeMenu = ActivePlayerMenu.NONE
                            bumpAutoHide()
                        }
                    )
                }

                AnimatedVisibility(
                    visible = activeMenu == ActivePlayerMenu.SUBTITLES,
                    enter = fadeIn() + scaleIn(initialScale = 0.94f),
                    exit = fadeOut() + scaleOut(targetScale = 0.94f),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .padding(top = 64.dp, end = 14.dp, bottom = 72.dp)
                ) {
                    SubtitleStyleSyncMenu(
                        tracks = subtitleTracks,
                        isSubtitlesOff = isSubtitlesOff,
                        fontSizeSp = subtitleFontSizeSp,
                        textColor = subtitleTextColor,
                        backgroundStyle = subtitleBackgroundStyle,
                        syncOffsetMs = subtitleSyncOffsetMs,
                        onSelectOff = {
                            exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                                .buildUpon()
                                .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                                .build()
                            isSubtitlesOff = true
                            activeMenu = ActivePlayerMenu.NONE
                            bumpAutoHide()
                        },
                        onSelectTrack = { track ->
                            applyTrackOverride(exoPlayer, C.TRACK_TYPE_TEXT, track)
                            isSubtitlesOff = false
                            activeMenu = ActivePlayerMenu.NONE
                            bumpAutoHide()
                        },
                        onLoadExternalFile = {
                            activeMenu = ActivePlayerMenu.NONE
                            runCatching {
                                openSubtitleLauncher.launch(
                                    arrayOf(
                                        "application/x-subrip",
                                        "text/x-ssa",
                                        "text/vtt",
                                        "text/plain",
                                        "application/octet-stream",
                                        "*/*"
                                    )
                                )
                            }.onFailure { onToastMessage(subtitleErrorMsg) }
                        },
                        onFontSizeChange = {
                            interactionTick++
                            onSubtitleFontSizeChange(it)
                        },
                        onTextColorChange = {
                            interactionTick++
                            onSubtitleTextColorChange(it)
                        },
                        onBackgroundStyleChange = {
                            interactionTick++
                            onSubtitleBackgroundStyleChange(it)
                        },
                        onSyncOffsetChange = { nextOffset ->
                            interactionTick++
                            subtitleSyncOffsetMs = nextOffset
                            subtitleOffsetAtomic.set(nextOffset)
                        }
                    )
                }

                AnimatedVisibility(
                    visible = activeMenu == ActivePlayerMenu.ASPECT,
                    enter = fadeIn() + scaleIn(initialScale = 0.94f),
                    exit = fadeOut() + scaleOut(targetScale = 0.94f),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .padding(top = 64.dp, end = 14.dp)
                ) {
                    VideoAspectPickerMenu(
                        selectedMode = aspectMode,
                        onSelectMode = { mode ->
                            aspectMode = mode
                            if (mode == VideoAspectMode.FIT) {
                                pinchZoom = 1f
                                pinchOffset = Offset.Zero
                            }
                            activeMenu = ActivePlayerMenu.NONE
                            bumpAutoHide()
                        }
                    )
                }

                AnimatedVisibility(
                    visible = activeMenu == ActivePlayerMenu.SPEED,
                    enter = fadeIn() + scaleIn(initialScale = 0.94f),
                    exit = fadeOut() + scaleOut(targetScale = 0.94f),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .padding(bottom = 64.dp, end = 14.dp)
                ) {
                    PlaybackSpeedPickerMenu(
                        selectedSpeed = playbackSpeed,
                        onSelectSpeed = { speed ->
                            playbackSpeed = speed
                            exoPlayer.setPlaybackSpeed(speed)
                            activeMenu = ActivePlayerMenu.NONE
                            bumpAutoHide()
                        }
                    )
                }
            }
        }
    }
}

private fun Context.findActivity(): Activity? {
    var cur: Context? = this
    while (cur is ContextWrapper) {
        if (cur is Activity) return cur
        cur = cur.baseContext
    }
    return null
}

private fun extractTrackOptions(
    tracks: Tracks,
    targetType: Int,
    fallbackPrefix: String
): List<MediaTrackOption> {
    val result = mutableListOf<MediaTrackOption>()
    var counter = 1
    tracks.groups.forEachIndexed { groupIdx, group ->
        if (group.type == targetType) {
            for (trackIdx in 0 until group.length) {
                val format = group.getTrackFormat(trackIdx)
                val lang = format.language?.takeIf { it.isNotBlank() && it != "und" }?.let { code ->
                    runCatching { Locale.forLanguageTag(code).displayLanguage }.getOrNull()
                        ?.takeIf { it.isNotBlank() } ?: code.uppercase(Locale.US)
                }
                val label = format.label?.takeIf { it.isNotBlank() }
                    ?: lang
                    ?: "$fallbackPrefix $counter"
                val detailParts = buildList {
                    if (format.label != null && lang != null && !format.label!!.contains(lang, ignoreCase = true)) {
                        add(lang)
                    }
                    format.sampleMimeType?.substringAfterLast('/')?.uppercase(Locale.US)?.let { add(it) }
                    if (targetType == C.TRACK_TYPE_AUDIO && format.channelCount > 0) {
                        add(
                            when (format.channelCount) {
                                1 -> "Mono"
                                2 -> "Stereo"
                                6 -> "5.1"
                                8 -> "7.1"
                                else -> "${format.channelCount}ch"
                            }
                        )
                    }
                }
                result.add(
                    MediaTrackOption(
                        groupIndex = groupIdx,
                        trackIndex = trackIdx,
                        label = label,
                        detail = detailParts.joinToString(" · "),
                        isSupported = group.isTrackSupported(trackIdx),
                        isSelected = group.isTrackSelected(trackIdx)
                    )
                )
                counter++
            }
        }
    }
    return result
}

private fun applyTrackOverride(player: Player, trackType: Int, option: MediaTrackOption) {
    val groups = player.currentTracks.groups
    if (option.groupIndex !in groups.indices) return
    val targetGroup = groups[option.groupIndex]
    player.trackSelectionParameters = player.trackSelectionParameters
        .buildUpon()
        .setTrackTypeDisabled(trackType, false)
        .clearOverridesOfType(trackType)
        .addOverride(TrackSelectionOverride(targetGroup.mediaTrackGroup, listOf(option.trackIndex)))
        .build()
}

@Composable
private fun LocalHudCircleButton(
    icon: ImageVector,
    contentDescription: String,
    containerColor: Color,
    iconTint: Color,
    buttonSize: Dp,
    iconSize: Dp,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        color = containerColor,
        shape = CircleShape,
        tonalElevation = 4.dp,
        modifier = Modifier
            .size(buttonSize)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = iconTint,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}

@Composable
private fun LocalHudPillButton(
    label: String,
    icon: ImageVector?,
    isActive: Boolean,
    accent: Color,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        color = if (isActive) TealContainer.copy(alpha = 0.94f) else ObsidianBase.copy(alpha = 0.74f),
        shape = CircleShape,
        tonalElevation = 4.dp,
        modifier = Modifier
            .height(48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.padding(horizontal = if (label.isEmpty()) 13.dp else 11.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = label.ifEmpty { testTag },
                    tint = if (isActive) accent else Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
            if (label.isNotEmpty()) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = if (isActive) accent else Color.White,
                    maxLines = 1
                )
            }
        }
    }
}

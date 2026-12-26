package com.example.ui.screens

import android.content.Intent
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.util.TypedValue
import android.view.ViewGroup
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
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Replay10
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.NextRenderersFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.example.R
import com.example.ui.components.AudioTrackPickerMenu
import com.example.ui.components.MediaTrackOption
import com.example.ui.components.PlaybackSpeedPickerMenu
import com.example.ui.components.SubtitleTrackPickerMenu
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
import com.example.util.VideoAspectMode
import kotlinx.coroutines.delay
import java.util.Locale

private enum class ActivePlayerMenu { NONE, AUDIO, SUBTITLES, ASPECT, SPEED }
private enum class VideoDecoderMode { HW_PLUS, SW }

private fun isHighResVideo(width: Int, height: Int): Boolean {
    return maxOf(width, height) >= 2500 || minOf(width, height) >= 1400
}

@OptIn(UnstableApi::class)
@Composable
fun LocalVideoPlayerScreen(
    video: LocalVideoItem,
    touchRecoveryTick: Int,
    onSaveProgress: (positionMs: Long, durationMs: Long, subtitleUri: String?) -> Unit,
    onStartOver: () -> Unit,
    onToastMessage: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val subtitleLoadedMsg = stringResource(R.string.player_subtitle_loaded)
    val subtitleErrorMsg = stringResource(R.string.player_subtitle_error)
    val switchedToSwMsg = stringResource(R.string.player_decoder_switched_sw)
    val switchedToHwMsg = stringResource(R.string.player_decoder_switched_hw)
    val auto4kSwMsg = stringResource(R.string.player_decoder_auto_4k_sw)
    val heavy4kTipMsg = stringResource(R.string.player_heavy_4k_tip)

    var activeMenu by remember { mutableStateOf(ActivePlayerMenu.NONE) }
    var hudVisible by remember { mutableStateOf(true) }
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

    // Snapdragon 695 & similar SoCs reject 4K in hardware MediaCodec: start 4K/2K straight in FFmpeg SW mode
    val initialDecoder = remember(video.uriString) {
        if (isHighResVideo(video.width, video.height)) VideoDecoderMode.SW else VideoDecoderMode.HW_PLUS
    }
    var decoderMode by remember(video.uriString) { mutableStateOf(initialDecoder) }
    var didAutoFallbackToSw by remember(video.uriString) { mutableStateOf(initialDecoder == VideoDecoderMode.SW) }
    var didShowHeavy4kTip by remember(video.uriString) { mutableStateOf(false) }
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

    fun bumpAutoHide() {
        hudVisible = true
        interactionTick++
    }

    LaunchedEffect(video.uriString) {
        if (initialDecoder == VideoDecoderMode.SW) {
            onToastMessage(auto4kSwMsg)
        }
    }

    val exoPlayer = remember(video.uriString, decoderMode, retryNonce) {
        val renderersFactory = NextRenderersFactory(context)
            .setExtensionRendererMode(
                if (decoderMode == VideoDecoderMode.SW) {
                    DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER
                } else {
                    DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON
                }
            )
            .setEnableDecoderFallback(true)
        val trackSelector = DefaultTrackSelector(context).apply {
            parameters = buildUponParameters()
                .setExceedVideoConstraintsIfNecessary(true)
                .setExceedRendererCapabilitiesIfNecessary(true)
                .build()
        }
        // Fast-start LoadControl so 4K SW decoding doesn't stall filling 2.5s before Frame 1
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                10_000,
                30_000,
                500,
                1_000
            )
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

    // Prepare media item initially and whenever an external subtitle is attached.
    // Validate sidecar subtitle readability first so denied scoped-storage URIs never hang ExoPlayer.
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
            if (readable) {
                candidateSub
            } else {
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

    // Count seconds spent buffering before first frame so user gets live status & recovery options after 8s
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

    // Listen to ExoPlayer events & dropped frames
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

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                // If an unknown-resolution file turns out to be 4K/2K in HW+, switch straight to SW
                if (decoderMode == VideoDecoderMode.HW_PLUS && !didAutoFallbackToSw &&
                    isHighResVideo(videoSize.width, videoSize.height)
                ) {
                    didAutoFallbackToSw = true
                    currentPosMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                    resumePlayWhenReady = exoPlayer.playWhenReady
                    decoderMode = VideoDecoderMode.SW
                    onToastMessage(auto4kSwMsg)
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                if (decoderMode == VideoDecoderMode.HW_PLUS && !didAutoFallbackToSw) {
                    didAutoFallbackToSw = true
                    currentPosMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                    resumePlayWhenReady = exoPlayer.playWhenReady
                    decoderMode = VideoDecoderMode.SW
                    onToastMessage(switchedToSwMsg)
                } else {
                    errorText = error.localizedMessage ?: "Unsupported video format or corrupted file"
                    hudVisible = true
                }
            }
        }
        val analyticsListener = object : AnalyticsListener {
            override fun onDroppedVideoFrames(
                eventTime: AnalyticsListener.EventTime,
                droppedFrames: Int,
                elapsedMs: Long
            ) {
                if (decoderMode == VideoDecoderMode.SW && !didShowHeavy4kTip && droppedFrames >= 25) {
                    didShowHeavy4kTip = true
                    onToastMessage(heavy4kTipMsg)
                }
            }
        }
        exoPlayer.addListener(listener)
        exoPlayer.addAnalyticsListener(analyticsListener)

        onDispose {
            val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
            currentPosMs = pos
            resumePlayWhenReady = exoPlayer.playWhenReady
            onSaveProgress(
                pos,
                exoPlayer.duration.takeIf { it > 0L } ?: durationMs,
                externalSubtitleUri?.toString()
            )
            exoPlayer.removeAnalyticsListener(analyticsListener)
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    // Periodically update position UI & persist progress every ~5s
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

    // Re-sync play state cleanly on phone lock/unlock focus recovery
    LaunchedEffect(touchRecoveryTick) {
        if (touchRecoveryTick > 0) {
            refreshTracksFromPlayer(exoPlayer)
        }
    }

    // Auto-hide HUD after 4s of inactivity (paused when any menu or slider drag is active)
    LaunchedEffect(hudVisible, interactionTick, isDraggingSlider, activeMenu, isPlaying) {
        if (hudVisible && !isDraggingSlider && activeMenu == ActivePlayerMenu.NONE && isPlaying) {
            delay(4000L)
            hudVisible = false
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
        } else {
            // Cancelled cleanly
        }
    }

    BackHandler {
        if (activeMenu != ActivePlayerMenu.NONE) {
            activeMenu = ActivePlayerMenu.NONE
            bumpAutoHide()
        } else {
            onClose()
        }
    }

    val videoScale = when (aspectMode) {
        VideoAspectMode.FIT -> 1.0f
        VideoAspectMode.FILL -> 1.0f
        VideoAspectMode.ZOOM -> 1.30f
        VideoAspectMode.MAX -> 1.60f
    }
    val resizeMode = if (aspectMode == VideoAspectMode.FIT) {
        AspectRatioFrameLayout.RESIZE_MODE_FIT
    } else {
        AspectRatioFrameLayout.RESIZE_MODE_ZOOM
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .clipToBounds()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                if (activeMenu != ActivePlayerMenu.NONE) {
                    activeMenu = ActivePlayerMenu.NONE
                    bumpAutoHide()
                } else if (hudVisible) {
                    hudVisible = false
                } else {
                    bumpAutoHide()
                }
            }
            .testTag("local_player_root")
    ) {
        // Media3 ExoPlayer surface + styled SubtitleView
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
                    subtitleView?.apply {
                        setStyle(
                            CaptionStyleCompat(
                                AndroidColor.WHITE,
                                AndroidColor.argb(150, 0, 0, 0),
                                AndroidColor.TRANSPARENT,
                                CaptionStyleCompat.EDGE_TYPE_OUTLINE,
                                AndroidColor.BLACK,
                                null
                            )
                        )
                        setFixedTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
                        setFractionalTextSize(0.055f)
                        setApplyEmbeddedStyles(true)
                        setApplyEmbeddedFontSizes(false)
                    }
                }
            },
            update = { view ->
                if (view.player !== exoPlayer) {
                    view.player = exoPlayer
                }
                view.resizeMode = resizeMode
                // Apply extra Zoom/Max scale on the PlayerView container instead of mutating the raw SurfaceView
                view.scaleX = videoScale
                view.scaleY = videoScale
            },
            modifier = Modifier
                .fillMaxSize()
                .clipToBounds()
        )

        if (isBuffering && errorText == null) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 24.dp)
            ) {
                CircularProgressIndicator(
                    color = TealPrimary,
                    modifier = Modifier.size(48.dp)
                )
                if (bufferingElapsedSec >= 8 && !hasRenderedFirstFrame) {
                    val modeText = if (decoderMode == VideoDecoderMode.SW) "SW" else "HW+"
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
                                text = "Still $playerStateLabel (${bufferingElapsedSec}s) · $resText · $modeText",
                                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                color = AmberParked
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Button(
                                    onClick = {
                                        currentPosMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                                        resumePlayWhenReady = true
                                        didAutoFallbackToSw = true
                                        decoderMode = if (decoderMode == VideoDecoderMode.SW) {
                                            VideoDecoderMode.HW_PLUS
                                        } else {
                                            VideoDecoderMode.SW
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = TealPrimary, contentColor = OnTeal),
                                    shape = CircleShape,
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text(
                                        text = if (decoderMode == VideoDecoderMode.SW) "Try HW+" else "Try SW",
                                        fontWeight = FontWeight.Bold
                                    )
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
                                    colors = ButtonDefaults.buttonColors(containerColor = ObsidianBase, contentColor = Color.White),
                                    shape = CircleShape,
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text("Retry")
                                }
                            }
                        }
                    }
                }
            }
        }

        // Unsupported audio warning banner
        if (hasUnsupportedSelectedAudio && errorText == null) {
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
            visible = showResumeBanner && errorText == null,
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
                            .height(40.dp)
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
                            Icon(
                                imageVector = Icons.Rounded.Replay,
                                contentDescription = null,
                                tint = TealPrimary,
                                modifier = Modifier.size(16.dp)
                            )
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

        // Playback error overlay
        if (errorText != null) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .background(ObsidianBase.copy(alpha = 0.90f))
                    .padding(24.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        tint = AmberParked,
                        modifier = Modifier.size(40.dp)
                    )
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
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button(
                            onClick = {
                                errorText = null
                                exoPlayer.prepare()
                                exoPlayer.playWhenReady = true
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = TealPrimary, contentColor = OnTeal),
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

        // Car-friendly overlay HUD
        AnimatedVisibility(
            visible = hudVisible && errorText == null,
            enter = fadeIn(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)),
            exit = fadeOut(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Top & bottom contrast scrims
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(128.dp)
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Black.copy(alpha = 0.84f), Color.Transparent)
                            )
                        )
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.88f))
                            )
                        )
                )

                Column(
                    verticalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    // Top bar
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        LocalHudCircleButton(
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.browser_exit_fullscreen),
                            containerColor = ObsidianBase.copy(alpha = 0.74f),
                            iconTint = Color.White,
                            buttonSize = 50.dp,
                            iconSize = 24.dp,
                            onClick = onClose,
                            testTag = "local_player_back_button"
                        )

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = video.title,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 17.sp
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
                                    color = TealPrimary
                                )
                            }
                        }

                        LocalHudPillButton(
                            label = stringResource(
                                if (decoderMode == VideoDecoderMode.SW) R.string.player_decoder_sw else R.string.player_decoder_hw
                            ),
                            icon = null,
                            isActive = decoderMode == VideoDecoderMode.SW,
                            accent = TealPrimary,
                            onClick = {
                                bumpAutoHide()
                                val posNow = exoPlayer.currentPosition.coerceAtLeast(0L)
                                currentPosMs = posNow
                                resumePlayWhenReady = exoPlayer.playWhenReady
                                didAutoFallbackToSw = true
                                val nextMode = if (decoderMode == VideoDecoderMode.SW) {
                                    VideoDecoderMode.HW_PLUS
                                } else {
                                    VideoDecoderMode.SW
                                }
                                decoderMode = nextMode
                                onToastMessage(
                                    if (nextMode == VideoDecoderMode.SW) switchedToSwMsg else switchedToHwMsg
                                )
                            },
                            testTag = "local_player_decoder_button"
                        )

                        LocalHudPillButton(
                            label = stringResource(R.string.player_audio_tracks),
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
                            label = stringResource(R.string.player_subtitles),
                            icon = Icons.Rounded.ClosedCaption,
                            isActive = activeMenu == ActivePlayerMenu.SUBTITLES || !isSubtitlesOff && subtitleTracks.isNotEmpty(),
                            accent = TealPrimary,
                            onClick = {
                                bumpAutoHide()
                                activeMenu = if (activeMenu == ActivePlayerMenu.SUBTITLES) ActivePlayerMenu.NONE else ActivePlayerMenu.SUBTITLES
                            },
                            testTag = "local_player_subtitles_button"
                        )

                        LocalHudPillButton(
                            label = stringResource(aspectModeLabelRes(aspectMode)),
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
                                    if (exoPlayer.playbackState == Player.STATE_ENDED) {
                                        exoPlayer.seekTo(0L)
                                    }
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

                    // Bottom bar: seek slider + timestamps + Mute + Speed
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        val effectivePosMs = if (isDraggingSlider) dragPositionMs.toLong() else currentPosMs
                        Slider(
                            value = if (durationMs > 0L) {
                                effectivePosMs.toFloat().coerceIn(0f, durationMs.toFloat())
                            } else {
                                0f
                            },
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
                                Text(text = "/", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.6f))
                                Text(
                                    text = LocalVideoScanner.formatDuration(durationMs),
                                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                    color = Color.White.copy(alpha = 0.72f)
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                LocalHudCircleButton(
                                    icon = if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                                    contentDescription = stringResource(if (isMuted) R.string.player_unmute else R.string.player_mute),
                                    containerColor = ObsidianBase.copy(alpha = 0.74f),
                                    iconTint = if (isMuted) AmberParked else Color.White,
                                    buttonSize = 48.dp,
                                    iconSize = 22.dp,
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
                    visible = activeMenu == ActivePlayerMenu.AUDIO,
                    enter = fadeIn() + scaleIn(initialScale = 0.94f),
                    exit = fadeOut() + scaleOut(targetScale = 0.94f),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .padding(top = 68.dp, end = 16.dp)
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
                        .padding(top = 68.dp, end = 16.dp)
                ) {
                    SubtitleTrackPickerMenu(
                        tracks = subtitleTracks,
                        isSubtitlesOff = isSubtitlesOff,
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
                            }.onFailure {
                                onToastMessage(subtitleErrorMsg)
                            }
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
                        .padding(top = 68.dp, end = 16.dp)
                ) {
                    VideoAspectPickerMenu(
                        selectedMode = aspectMode,
                        onSelectMode = { mode ->
                            aspectMode = mode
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
                        .padding(bottom = 68.dp, end = 16.dp)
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
                    if (targetType == C.TRACK_TYPE_AUDIO) {
                        format.sampleMimeType?.substringAfterLast('/')?.uppercase(Locale.US)?.let { codec ->
                            add(codec)
                        }
                        if (format.channelCount > 0) {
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
                    } else {
                        format.sampleMimeType?.substringAfterLast('/')?.uppercase(Locale.US)?.let { fmt ->
                            add(fmt)
                        }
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
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 12.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (isActive) accent else Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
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

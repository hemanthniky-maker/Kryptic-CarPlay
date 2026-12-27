package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.example.R
import com.example.browser.GeckoBridgeController
import com.example.browser.GeckoRuntimeHolder
import com.example.data.AppSettings
import com.example.data.BookmarkEntity
import com.example.service.MediaControlCallback
import com.example.service.MediaPlaybackBridge
import com.example.ui.components.BrowserFloatingMenuOverlay
import com.example.ui.components.CarTouchKeyboard
import com.example.ui.components.CarVideoPlayerHud
import com.example.ui.components.VideoAspectPickerMenu
import com.example.ui.components.aspectModeLabelRes
import com.example.ui.state.BrowserCommand
import com.example.ui.state.BrowserUiState
import com.example.ui.state.VideoPlayerState
import com.example.ui.theme.AmberParked
import com.example.ui.theme.ConsoleBorder
import com.example.ui.theme.ConsoleSurface
import com.example.ui.theme.ConsoleSurfaceHigh
import com.example.ui.theme.ObsidianBase
import com.example.ui.theme.TealPrimary
import com.example.util.BackgroundAudioKeepAlive
import com.example.util.CarKeyboardFieldKind
import com.example.util.CarKeyboardState
import com.example.util.CarKeyboardTarget
import com.example.util.PlaybackHandoffCoordinator
import com.example.util.UrlUtils
import com.example.util.VideoAspectMode
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharedFlow
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSessionSettings
import org.mozilla.geckoview.GeckoView
import org.mozilla.geckoview.MediaSession
import org.mozilla.geckoview.WebRequestError
import java.util.concurrent.atomic.AtomicBoolean

private class GeckoSessionHolder(
    val view: GeckoView,
    val session: GeckoSession
)

@Composable
fun BrowserScreen(
    isVisible: Boolean,
    isExternalCarDisplay: Boolean,
    displayId: Int = 0,
    handoffCoordinator: PlaybackHandoffCoordinator? = null,
    pendingHandoffSeek: Pair<Double, Boolean>? = null,
    onPendingHandoffSeekConsumed: () -> Unit = {},
    touchRecoveryTick: Int,
    state: BrowserUiState,
    settings: AppSettings,
    bookmarks: List<BookmarkEntity>,
    commands: SharedFlow<BrowserCommand>,
    isLandscapeLocked: Boolean,
    onNavigateHome: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onToggleDesktopMode: () -> Unit,
    onToggleExpandVideo: () -> Unit,
    onCinemaModeResult: (Boolean) -> Unit,
    onSelectVideoAspectMode: (VideoAspectMode) -> Unit,
    onSetToolbarCollapsed: (Boolean) -> Unit,
    onToggleLandscape: () -> Unit,
    onToggleBookmark: () -> Unit,
    onNativeFullscreenChanged: (Boolean) -> Unit,
    onPageStarted: (String) -> Unit,
    onPageCommitVisible: (String) -> Unit = {},
    onProgressChanged: (Int) -> Unit,
    onNavigationStateChanged: (Boolean, Boolean) -> Unit,
    onPageFinished: (String, String, Boolean, Boolean) -> Unit,
    onTitleReceived: (String) -> Unit,
    onPageError: (String?) -> Unit,
    onRedirectBlocked: (String) -> Unit,
    onAdBlocked: () -> Unit,
    onToggleAdShield: () -> Unit,
    onVideoPlayerStateUpdated: (VideoPlayerState) -> Unit,
    onPlayPauseVideo: () -> Unit,
    onSeekVideoTo: (Double) -> Unit,
    onSkipVideoBy: (Double) -> Unit,
    onToggleVideoMute: () -> Unit,
    onCycleVideoPlaybackRate: () -> Unit,
    onToastMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val blockedMsg = stringResource(R.string.browser_blocked_redirect)
    val cacheClearedMsg = stringResource(R.string.cache_cleared)
    val cookiesClearedMsg = stringResource(R.string.cookies_cleared)

    var urlBarText by remember { mutableStateOf(state.currentUrl) }
    var isEditingUrl by remember { mutableStateOf(false) }

    LaunchedEffect(state.currentUrl) {
        if (!isEditingUrl) {
            urlBarText = state.currentUrl
        }
    }

    // Track fullscreen UI state
    var showFullscreenPill by remember { mutableStateOf(true) }
    var showNativeAspectPicker by remember { mutableStateOf(false) }
    val latestAspectMode by rememberUpdatedState(state.videoAspectMode)
    val latestIsExternalDisplay by rememberUpdatedState(isExternalCarDisplay)
    val latestBlockRedirects = remember { AtomicBoolean(settings.blockExternalRedirects) }
    latestBlockRedirects.set(settings.blockExternalRedirects)

    // Keep native GeckoView ad blocker synced with persisted setting
    LaunchedEffect(settings.adBlockerEnabled) {
        GeckoRuntimeHolder.setAdBlockerEnabled(settings.adBlockerEnabled)
    }

    // Transient built-in Car Touch Keyboard & floating menu state
    var carKeyboardState by remember { mutableStateOf(CarKeyboardState()) }
    var showFloatingMenu by remember { mutableStateOf(false) }
    val pendingClearHistory = remember { AtomicBoolean(false) }
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val latestCurrentUrl by rememberUpdatedState(state.currentUrl)
    val latestPageTitle by rememberUpdatedState(state.pageTitle)
    val latestOnAdBlocked by rememberUpdatedState(onAdBlocked)
    val activeUrlRef = remember { java.util.concurrent.atomic.AtomicReference(state.currentUrl) }
    val activeTitleRef = remember { java.util.concurrent.atomic.AtomicReference(state.pageTitle) }
    val canGoBackRef = remember { AtomicBoolean(false) }
    val canGoForwardRef = remember { AtomicBoolean(false) }
    var historyListRef by remember { mutableStateOf<GeckoSession.HistoryDelegate.HistoryList?>(null) }
    var activeGeckoMediaSession by remember { mutableStateOf<MediaSession?>(null) }

    var requestedNotifPermission by remember { mutableStateOf(false) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* Playback continues normally whether notification permission is granted or denied */ }

    // Lazily initialize GeckoView + GeckoSession safely (handles non-native JVM unit tests gracefully)
    val holder = remember {
        runCatching {
            val runtime = GeckoRuntimeHolder.getOrCreate(context)
            GeckoRuntimeHolder.setAdBlockerEnabled(settings.adBlockerEnabled)

            val sessionSettings = GeckoSessionSettings.Builder()
                .usePrivateMode(false)
                .userAgentMode(
                    if (state.isDesktopMode) GeckoSessionSettings.USER_AGENT_MODE_DESKTOP
                    else GeckoSessionSettings.USER_AGENT_MODE_MOBILE
                )
                .viewportMode(
                    if (state.isDesktopMode) GeckoSessionSettings.VIEWPORT_MODE_DESKTOP
                    else GeckoSessionSettings.VIEWPORT_MODE_MOBILE
                )
                .build()

            val session = GeckoSession(sessionSettings)
            session.open(runtime)
            session.setActive(true)

            val view = GeckoView(context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                setBackgroundColor(android.graphics.Color.parseColor("#0A0B0E"))
                isFocusable = true
                isFocusableInTouchMode = true
                setSession(session)
            }
            GeckoSessionHolder(view, session)
        }.getOrNull()
    }

    // Wire GeckoSession delegates & bridge event listeners
    DisposableEffect(holder) {
        if (holder == null) {
            return@DisposableEffect onDispose { }
        }
        val session = holder.session
        val geckoView = holder.view

        GeckoRuntimeHolder.eventListener = object : GeckoRuntimeHolder.BridgeEventListener {
            override fun onInputFocused(kind: String, value: String) {
                mainHandler.post {
                    val fieldKind = CarKeyboardFieldKind.fromRaw(kind)
                    val shouldAutoShow = fieldKind == CarKeyboardFieldKind.PASSWORD && latestIsExternalDisplay
                    if (carKeyboardState.isVisible && carKeyboardState.target == CarKeyboardTarget.WEB_INPUT) {
                        carKeyboardState = carKeyboardState.copy(
                            fieldKind = fieldKind,
                            isFieldAttached = true,
                            currentText = value
                        )
                    } else if (shouldAutoShow) {
                        carKeyboardState = CarKeyboardState(
                            isVisible = true,
                            fieldKind = fieldKind,
                            isFieldAttached = true,
                            currentText = value,
                            isPasswordVisible = false,
                            target = CarKeyboardTarget.WEB_INPUT
                        )
                    }
                    if (!carKeyboardState.isVisible) {
                        requestSystemKeyboard(geckoView)
                    }
                }
            }

            override fun onInputTypeChanged(kind: String, value: String) {
                mainHandler.post {
                    if (carKeyboardState.isVisible && carKeyboardState.target == CarKeyboardTarget.WEB_INPUT) {
                        carKeyboardState = carKeyboardState.copy(
                            fieldKind = CarKeyboardFieldKind.fromRaw(kind),
                            isFieldAttached = true,
                            currentText = value.ifEmpty { carKeyboardState.currentText }
                        )
                    }
                }
            }

            override fun onSearchSubmitted() {
                mainHandler.post {
                    hideSystemKeyboard(geckoView)
                    keyboardController?.hide()
                    geckoView.clearFocus()
                    if (carKeyboardState.isVisible) {
                        carKeyboardState = CarKeyboardState()
                    }
                }
            }
        }

        session.navigationDelegate = object : GeckoSession.NavigationDelegate {
            override fun onLoadRequest(
                session: GeckoSession,
                request: GeckoSession.NavigationDelegate.LoadRequest
            ): GeckoResult<AllowOrDeny> {
                val uri = request.uri
                if (UrlUtils.isExternalAppRedirect(uri)) {
                    if (latestBlockRedirects.get()) {
                        mainHandler.post { onRedirectBlocked(blockedMsg) }
                    }
                    return GeckoResult.fromValue(AllowOrDeny.DENY)
                }
                return GeckoResult.fromValue(AllowOrDeny.ALLOW)
            }

            override fun onLocationChange(
                session: GeckoSession,
                url: String?,
                perms: MutableList<GeckoSession.PermissionDelegate.ContentPermission>,
                hasUserGesture: Boolean
            ) {
                if (!url.isNullOrBlank()) {
                    activeUrlRef.set(url)
                    if (!url.contains("accounts.google.com", ignoreCase = true) &&
                        carKeyboardState.target == CarKeyboardTarget.WEB_INPUT &&
                        carKeyboardState.fieldKind == CarKeyboardFieldKind.PASSWORD
                    ) {
                        carKeyboardState = CarKeyboardState()
                    }
                    if (UrlUtils.isSearchResultsUrl(url)) {
                        mainHandler.post {
                            GeckoBridgeController.blurActive()
                            hideSystemKeyboard(geckoView)
                            keyboardController?.hide()
                            geckoView.clearFocus()
                            if (carKeyboardState.isVisible) {
                                carKeyboardState = CarKeyboardState()
                            }
                        }
                    }
                }
            }

            override fun onCanGoBack(session: GeckoSession, canGoBack: Boolean) {
                canGoBackRef.set(canGoBack)
                onNavigationStateChanged(canGoBack, canGoForwardRef.get())
            }

            override fun onCanGoForward(session: GeckoSession, canGoForward: Boolean) {
                canGoForwardRef.set(canGoForward)
                onNavigationStateChanged(canGoBackRef.get(), canGoForward)
            }

            override fun onNewSession(
                session: GeckoSession,
                uri: String
            ): GeckoResult<GeckoSession>? {
                // Keep navigation inside single browser tab (blocks popups and opens intentional links inline)
                if (UrlUtils.isAllowedWebScheme(uri)) {
                    session.loadUri(uri)
                }
                return null
            }

            override fun onLoadError(
                session: GeckoSession,
                uri: String?,
                error: WebRequestError
            ): GeckoResult<String>? {
                if (error.code != WebRequestError.ERROR_UNKNOWN_PROTOCOL) {
                    val msg = when (error.category) {
                        WebRequestError.ERROR_CATEGORY_NETWORK -> "Network connection error. Check your internet."
                        WebRequestError.ERROR_CATEGORY_SECURITY -> "Secure connection failed."
                        else -> "Could not load page."
                    }
                    mainHandler.post { onPageError(msg) }
                }
                return null
            }
        }

        var lastReportedProgress = -1
        session.progressDelegate = object : GeckoSession.ProgressDelegate {
            override fun onPageStart(session: GeckoSession, url: String) {
                if (url.isNotBlank() && !url.equals("about:blank", ignoreCase = true)) {
                    activeUrlRef.set(url)
                    lastReportedProgress = -1
                    mainHandler.post { onPageStarted(url) }
                }
            }

            override fun onPageStop(session: GeckoSession, success: Boolean) {
                val url = activeUrlRef.get().orEmpty()
                if (url.isNotBlank() && !url.equals("about:blank", ignoreCase = true)) {
                    if (pendingClearHistory.compareAndSet(true, false)) {
                        session.purgeHistory()
                    }
                    mainHandler.post {
                        onPageFinished(
                            activeTitleRef.get().orEmpty(),
                            url,
                            canGoBackRef.get(),
                            canGoForwardRef.get()
                        )
                    }
                }
            }

            override fun onProgressChange(session: GeckoSession, progress: Int) {
                if (progress == 100 || progress < lastReportedProgress || progress - lastReportedProgress >= 8) {
                    lastReportedProgress = progress
                    mainHandler.post { onProgressChanged(progress) }
                }
            }
        }

        session.contentDelegate = object : GeckoSession.ContentDelegate {
            override fun onTitleChange(session: GeckoSession, title: String?) {
                if (!title.isNullOrBlank()) {
                    activeTitleRef.set(title)
                    mainHandler.post { onTitleReceived(title) }
                }
            }

            override fun onFirstComposite(session: GeckoSession) {
                val url = activeUrlRef.get().orEmpty()
                if (url.isNotBlank()) {
                    mainHandler.post { onPageCommitVisible(url) }
                }
            }

            override fun onFullScreen(session: GeckoSession, fullScreen: Boolean) {
                mainHandler.post {
                    showNativeAspectPicker = false
                    showFullscreenPill = fullScreen
                    onNativeFullscreenChanged(fullScreen)
                    if (fullScreen) {
                        GeckoBridgeController.applyAspectMode(latestAspectMode)
                        mainHandler.postDelayed({
                            GeckoBridgeController.applyAspectMode(latestAspectMode)
                        }, 300L)
                    } else {
                        GeckoBridgeController.clearAspectMode()
                    }
                }
            }
        }

        session.historyDelegate = object : GeckoSession.HistoryDelegate {
            override fun onHistoryStateChange(
                session: GeckoSession,
                historyList: GeckoSession.HistoryDelegate.HistoryList
            ) {
                historyListRef = historyList
            }
        }

        session.permissionDelegate = object : GeckoSession.PermissionDelegate {
            override fun onContentPermissionRequest(
                session: GeckoSession,
                perm: GeckoSession.PermissionDelegate.ContentPermission
            ): GeckoResult<Int> {
                val isHttps = perm.uri.startsWith("https://", ignoreCase = true)
                return if (isHttps && perm.permission == GeckoSession.PermissionDelegate.PERMISSION_MEDIA_KEY_SYSTEM_ACCESS) {
                    GeckoResult.fromValue(GeckoSession.PermissionDelegate.ContentPermission.VALUE_ALLOW)
                } else {
                    GeckoResult.fromValue(GeckoSession.PermissionDelegate.ContentPermission.VALUE_DENY)
                }
            }

            override fun onAndroidPermissionsRequest(
                session: GeckoSession,
                permissions: Array<out String>?,
                callback: GeckoSession.PermissionDelegate.Callback
            ) {
                callback.reject()
            }
        }

        session.mediaSessionDelegate = object : MediaSession.Delegate {
            override fun onActivated(session: GeckoSession, mediaSession: MediaSession) {
                activeGeckoMediaSession = mediaSession
            }

            override fun onDeactivated(session: GeckoSession, mediaSession: MediaSession) {
                if (activeGeckoMediaSession === mediaSession) {
                    activeGeckoMediaSession = null
                }
            }

            override fun onPlay(session: GeckoSession, mediaSession: MediaSession) {
                activeGeckoMediaSession = mediaSession
                mainHandler.post {
                    GeckoBridgeController.pollMediaState { onVideoPlayerStateUpdated(it) }
                }
            }

            override fun onPause(session: GeckoSession, mediaSession: MediaSession) {
                activeGeckoMediaSession = mediaSession
                mainHandler.post {
                    GeckoBridgeController.pollMediaState { onVideoPlayerStateUpdated(it) }
                }
            }

            override fun onStop(session: GeckoSession, mediaSession: MediaSession) {
                if (activeGeckoMediaSession === mediaSession) {
                    activeGeckoMediaSession = null
                }
            }
        }

        // Load initial target URL cleanly
        if (state.currentUrl.isNotBlank()) {
            session.loadUri(state.currentUrl)
        }

        // Connect lock-screen & Android Auto notification controls to GeckoView + bridge
        MediaPlaybackBridge.callback = object : MediaControlCallback {
            private fun pushRefreshedMediaState() {
                GeckoBridgeController.pollMediaState { media ->
                    onVideoPlayerStateUpdated(media)
                    if (media.hasActiveVideo) {
                        val title = media.videoTitle.ifBlank { latestPageTitle }
                        val subtitle = media.videoArtist.ifBlank { UrlUtils.extractHost(latestCurrentUrl) }
                        MediaPlaybackBridge.startOrUpdate(
                            context = context,
                            title = title,
                            subtitle = subtitle,
                            album = media.videoAlbum,
                            artworkUrl = media.artworkUrl,
                            positionMs = (media.currentTimeSec * 1000.0).toLong(),
                            durationMs = (media.durationSec * 1000.0).toLong(),
                            playbackRate = media.playbackRate,
                            isPlaying = media.isPlaying
                        )
                    }
                }
            }

            override fun onPlayFromNotification() {
                mainHandler.post {
                    activeGeckoMediaSession?.play()
                    GeckoBridgeController.play { pushRefreshedMediaState() }
                }
            }

            override fun onPauseFromNotification() {
                mainHandler.post {
                    activeGeckoMediaSession?.pause()
                    GeckoBridgeController.pause { pushRefreshedMediaState() }
                }
            }

            override fun onSkipNextFromNotification() {
                mainHandler.post {
                    activeGeckoMediaSession?.nextTrack()
                    GeckoBridgeController.skipNext {
                        mainHandler.postDelayed({ pushRefreshedMediaState() }, 750L)
                    }
                }
            }

            override fun onSkipPreviousFromNotification() {
                mainHandler.post {
                    activeGeckoMediaSession?.previousTrack()
                    GeckoBridgeController.skipPrevious {
                        mainHandler.postDelayed({ pushRefreshedMediaState() }, 750L)
                    }
                }
            }

            override fun onSeekToFromNotification(positionMs: Long) {
                mainHandler.post {
                    val sec = positionMs / 1000.0
                    activeGeckoMediaSession?.seekTo(sec, true)
                    GeckoBridgeController.seekTo(sec) { pushRefreshedMediaState() }
                }
            }

            override fun onStopFromNotification() {
                mainHandler.post {
                    activeGeckoMediaSession?.stop()
                    GeckoBridgeController.pauseAllMedia()
                }
            }
        }

        // Keep unused parameter reference clear without touching state needlessly
        @Suppress("UNUSED_EXPRESSION")
        latestOnAdBlocked

        onDispose {
            handoffCoordinator?.clearForDisplay(displayId)
            GeckoRuntimeHolder.eventListener = null
            MediaPlaybackBridge.callback = null
            MediaPlaybackBridge.stop(context)
            activeGeckoMediaSession = null
            runCatching {
                holder.view.releaseSession()
                session.close()
            }
        }
    }

    // Listen to ViewModel browser commands
    LaunchedEffect(holder, commands) {
        commands.collect { command ->
            val session = holder?.session
            when (command) {
                is BrowserCommand.LoadUrl -> {
                    if (session != null && command.url.isNotBlank() && activeUrlRef.get() != command.url) {
                        if (command.clearHistory) {
                            pendingClearHistory.set(true)
                        }
                        session.stop()
                        session.loadUri(command.url)
                    }
                }
                BrowserCommand.GoBack -> if (session != null && canGoBackRef.get()) session.goBack()
                BrowserCommand.GoForward -> if (session != null && canGoForwardRef.get()) session.goForward()
                BrowserCommand.Reload -> session?.reload()
                BrowserCommand.Stop -> session?.stop()
                is BrowserCommand.SetDesktopMode -> {
                    session?.settings?.userAgentMode = if (command.enabled) {
                        GeckoSessionSettings.USER_AGENT_MODE_DESKTOP
                    } else {
                        GeckoSessionSettings.USER_AGENT_MODE_MOBILE
                    }
                    session?.settings?.viewportMode = if (command.enabled) {
                        GeckoSessionSettings.VIEWPORT_MODE_DESKTOP
                    } else {
                        GeckoSessionSettings.VIEWPORT_MODE_MOBILE
                    }
                }
                is BrowserCommand.ToggleExpandVideo -> {
                    GeckoBridgeController.toggleExpandVideo(command.aspectMode) { result ->
                        when {
                            result.contains("EXPANDED") -> {
                                onCinemaModeResult(true)
                                GeckoBridgeController.pollMediaState(onVideoPlayerStateUpdated)
                            }
                            result.contains("EXITED") -> onCinemaModeResult(false)
                            result.contains("NO_VIDEO") -> {
                                onToastMessage("Start playing a video first to expand it fullscreen")
                            }
                        }
                    }
                }
                is BrowserCommand.SetVideoAspectMode -> {
                    GeckoBridgeController.applyAspectMode(command.aspectMode)
                }
                BrowserCommand.PlayPauseVideo -> {
                    GeckoBridgeController.playPause {
                        GeckoBridgeController.pollMediaState(onVideoPlayerStateUpdated)
                    }
                }
                is BrowserCommand.SeekTo -> {
                    GeckoBridgeController.seekTo(command.seconds) {
                        GeckoBridgeController.pollMediaState(onVideoPlayerStateUpdated)
                    }
                }
                is BrowserCommand.SkipBy -> {
                    GeckoBridgeController.skipBy(command.deltaSec) {
                        GeckoBridgeController.pollMediaState(onVideoPlayerStateUpdated)
                    }
                }
                BrowserCommand.ToggleMute -> {
                    GeckoBridgeController.toggleMute {
                        GeckoBridgeController.pollMediaState(onVideoPlayerStateUpdated)
                    }
                }
                is BrowserCommand.SetPlaybackRate -> {
                    GeckoBridgeController.setPlaybackRate(command.rate) {
                        GeckoBridgeController.pollMediaState(onVideoPlayerStateUpdated)
                    }
                }
                BrowserCommand.ClearCache -> {
                    GeckoRuntimeHolder.clearCache {
                        mainHandler.post { onToastMessage(cacheClearedMsg) }
                    }
                }
                BrowserCommand.ClearCookies -> {
                    GeckoRuntimeHolder.clearCookiesAndCache {
                        mainHandler.post { onToastMessage(cookiesClearedMsg) }
                    }
                }
            }
        }
    }

    // Restore GeckoView touch focus when phone unlocks or window refocuses
    LaunchedEffect(holder, touchRecoveryTick) {
        if (holder != null && touchRecoveryTick > 0) {
            holder.session.setActive(true)
            holder.view.isEnabled = true
            holder.view.isFocusableInTouchMode = true
            if (!state.isNativeFullscreen) {
                holder.view.requestFocus()
            }
        }
    }

    // Poll HTML5 <video> state in both Car Player and native fullscreen
    LaunchedEffect(holder, isVisible, state.isCinemaExpanded, state.isNativeFullscreen) {
        if (holder != null && isVisible && (state.isCinemaExpanded || state.isNativeFullscreen)) {
            while (true) {
                GeckoBridgeController.pollMediaState(onVideoPlayerStateUpdated)
                delay(750L)
            }
        }
    }

    // Publish current tab URL to handoff coordinator so car display can pull live tabs
    LaunchedEffect(state.currentUrl, displayId, handoffCoordinator) {
        if (state.currentUrl.isNotBlank() && !state.currentUrl.equals("about:blank", ignoreCase = true)) {
            handoffCoordinator?.updateActive(
                url = state.currentUrl,
                currentTimeSec = state.videoPlayerState.currentTimeSec,
                wasPlaying = state.videoPlayerState.isPlaying,
                displayId = displayId
            )
        }
    }

    // Pause phone audio/video immediately when Android Auto pulls this live tab
    LaunchedEffect(holder, handoffCoordinator, displayId) {
        handoffCoordinator?.pauseSourceDisplayId?.collect { sourceId ->
            if (sourceId == displayId) {
                activeGeckoMediaSession?.pause()
                GeckoBridgeController.pauseAllMedia()
                MediaPlaybackBridge.stop(context)
            }
        }
    }

    // Auto-seek and optionally resume playback once a handed-off video finishes initializing
    LaunchedEffect(holder, pendingHandoffSeek) {
        val pending = pendingHandoffSeek ?: return@LaunchedEffect
        val (targetSec, autoPlay) = pending
        var applied = false
        repeat(30) {
            if (applied) return@repeat
            GeckoBridgeController.pollMediaState { media ->
                if (media.hasActiveVideo && !applied) {
                    applied = true
                    if (targetSec >= 3.0) {
                        GeckoBridgeController.seekTo(targetSec)
                    }
                    if (autoPlay) {
                        GeckoBridgeController.play()
                    }
                    onPendingHandoffSeekConsumed()
                }
            }
            delay(400L)
        }
        if (!applied) {
            onPendingHandoffSeekConsumed()
        }
    }

    // Keep foreground MediaSession notification synced with cover art, seek bar, & controls
    LaunchedEffect(holder, state.currentUrl) {
        if (holder == null) return@LaunchedEffect
        if (!BackgroundAudioKeepAlive.isYouTubeOrMusicUrl(state.currentUrl)) {
            MediaPlaybackBridge.stop(context)
            return@LaunchedEffect
        }
        var lastIntentKey = ""
        var lastIntentSentAtMs = 0L
        var lastIntentPosMs = -1L
        while (true) {
            GeckoBridgeController.pollMediaState { media ->
                val activeTitle = media.videoTitle.ifBlank { latestPageTitle }
                val subtitle = media.videoArtist.ifBlank { UrlUtils.extractHost(latestCurrentUrl) }
                val posMs = (media.currentTimeSec * 1000.0).toLong()
                val durMs = (media.durationSec * 1000.0).toLong()
                val nowMs = android.os.SystemClock.elapsedRealtime()
                if (media.hasActiveVideo) {
                    handoffCoordinator?.updateActive(
                        url = latestCurrentUrl,
                        currentTimeSec = media.currentTimeSec,
                        wasPlaying = media.isPlaying,
                        displayId = displayId
                    )
                }
                val intentKey = "$activeTitle|$subtitle|${media.videoAlbum}|${media.artworkUrl}|$durMs|${media.playbackRate}|${media.isPlaying}"
                val expectedPosMs = if (media.isPlaying && lastIntentPosMs >= 0L) {
                    lastIntentPosMs + ((nowMs - lastIntentSentAtMs) * media.playbackRate).toLong()
                } else {
                    lastIntentPosMs
                }
                val posJumped = lastIntentPosMs < 0L || kotlin.math.abs(posMs - expectedPosMs) > 2_500L
                val shouldDispatch = !MediaPlaybackBridge.isServiceRunning ||
                    intentKey != lastIntentKey ||
                    posJumped ||
                    (media.isPlaying && nowMs - lastIntentSentAtMs > 15_000L)

                if (media.hasActiveVideo && media.isPlaying) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        !requestedNotifPermission &&
                        ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.POST_NOTIFICATIONS
                        ) != PackageManager.PERMISSION_GRANTED
                    ) {
                        requestedNotifPermission = true
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                    if (shouldDispatch) {
                        lastIntentKey = intentKey
                        lastIntentSentAtMs = nowMs
                        lastIntentPosMs = posMs
                        MediaPlaybackBridge.startOrUpdate(
                            context = context,
                            title = activeTitle,
                            subtitle = subtitle,
                            album = media.videoAlbum,
                            artworkUrl = media.artworkUrl,
                            positionMs = posMs,
                            durationMs = durMs,
                            playbackRate = media.playbackRate,
                            isPlaying = true
                        )
                    }
                } else if (MediaPlaybackBridge.isServiceRunning && media.hasActiveVideo && !media.isPlaying) {
                    if (shouldDispatch) {
                        lastIntentKey = intentKey
                        lastIntentSentAtMs = nowMs
                        lastIntentPosMs = posMs
                        MediaPlaybackBridge.startOrUpdate(
                            context = context,
                            title = activeTitle,
                            subtitle = subtitle,
                            album = media.videoAlbum,
                            artworkUrl = media.artworkUrl,
                            positionMs = posMs,
                            durationMs = durMs,
                            playbackRate = media.playbackRate,
                            isPlaying = false
                        )
                    }
                } else if (MediaPlaybackBridge.isServiceRunning && !media.hasActiveVideo) {
                    lastIntentKey = ""
                    lastIntentPosMs = -1L
                    MediaPlaybackBridge.stop(context)
                }
            }
            delay(2500L)
        }
    }

    // Optional auto-collapse toolbar while watching a page without editing URL
    LaunchedEffect(isVisible, settings.autoHideToolbar, state.isLoading, isEditingUrl, state.isCinemaExpanded) {
        if (isVisible && settings.autoHideToolbar && !state.isLoading && !isEditingUrl && state.hasStartedSession && !state.isNativeFullscreen && state.isCinemaExpanded) {
            delay(1500)
            onSetToolbarCollapsed(true)
        }
    }

    // Auto-collapse native fullscreen floating pill after a short idle window
    LaunchedEffect(state.isNativeFullscreen, showFullscreenPill, showNativeAspectPicker, state.videoAspectMode) {
        if (state.isNativeFullscreen && showFullscreenPill && !showNativeAspectPicker) {
            delay(4000L)
            showFullscreenPill = false
        }
    }

    // Handle Android Back cleanly only when Browser tab is visible
    BackHandler(enabled = isVisible) {
        when {
            carKeyboardState.isVisible -> {
                carKeyboardState = CarKeyboardState()
            }
            showFloatingMenu -> {
                showFloatingMenu = false
            }
            showNativeAspectPicker -> {
                showNativeAspectPicker = false
            }
            state.isNativeFullscreen -> {
                showNativeAspectPicker = false
                holder?.session?.exitFullScreen()
                GeckoBridgeController.clearAspectMode()
                onNativeFullscreenChanged(false)
            }
            state.isCinemaExpanded -> {
                onToggleExpandVideo()
            }
            !pendingClearHistory.get() && canGoBackWithinSameSite(historyListRef, canGoBackRef.get(), activeUrlRef.get().orEmpty()) -> {
                holder?.session?.goBack()
            }
            else -> {
                onNavigateHome()
            }
        }
    }

    val isBookmarked = remember(state.currentUrl, bookmarks) {
        val norm = UrlUtils.normalizeForComparison(state.currentUrl)
        bookmarks.any { UrlUtils.normalizeForComparison(it.url) == norm }
    }

    val showDrmBanner = remember(state.currentUrl) {
        UrlUtils.isDrmStreamingSite(state.currentUrl)
    }
    var dismissedDrmForUrl by remember { mutableStateOf("") }
    val showSlimBar = !state.isNativeFullscreen && !state.isCinemaExpanded

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBase)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (showSlimBar) {
                        Modifier.windowInsetsPadding(
                            WindowInsets.statusBars
                                .union(WindowInsets.navigationBars)
                                .union(WindowInsets.displayCutout)
                        )
                    } else {
                        Modifier
                    }
                )
        ) {
            if (showSlimBar) {
                Surface(
                    color = ConsoleSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("browser_slim_top_bar")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 4.dp)
                    ) {
                        IconButton(
                            onClick = onNavigateHome,
                            modifier = Modifier.testTag("browser_bar_home_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Home,
                                contentDescription = stringResource(R.string.browser_home),
                                tint = TealPrimary
                            )
                        }
                        IconButton(
                            onClick = {
                                if (!pendingClearHistory.get() && canGoBackWithinSameSite(historyListRef, canGoBackRef.get(), activeUrlRef.get().orEmpty())) {
                                    holder?.session?.goBack()
                                } else {
                                    onNavigateHome()
                                }
                            },
                            modifier = Modifier.testTag("browser_bar_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.browser_back),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Surface(
                            color = ConsoleSurfaceHigh,
                            shape = CircleShape,
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp)
                                .clip(CircleShape)
                                .clickable {
                                    isEditingUrl = true
                                    showFloatingMenu = true
                                }
                                .testTag("browser_bar_url_pill")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(horizontal = 14.dp)
                            ) {
                                Icon(
                                    imageVector = if (settings.adBlockerEnabled) Icons.Rounded.Shield else Icons.Rounded.Search,
                                    contentDescription = null,
                                    tint = if (settings.adBlockerEnabled) TealPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = state.currentUrl.takeIf { it.isNotBlank() }
                                        ?.let { UrlUtils.extractHost(it) }
                                        ?: stringResource(R.string.browser_url_hint),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        IconButton(
                            onClick = onToggleExpandVideo,
                            modifier = Modifier.testTag("browser_bar_fullscreen_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Fullscreen,
                                contentDescription = stringResource(R.string.browser_fullscreen_video),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        IconButton(
                            onClick = { showFloatingMenu = true },
                            modifier = Modifier.testTag("browser_floating_menu_dot")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = stringResource(R.string.browser_menu),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            if (state.isLoading && showSlimBar) {
                LinearProgressIndicator(
                    progress = { (state.progress / 100f).coerceIn(0.05f, 1f) },
                    color = TealPrimary,
                    trackColor = ConsoleSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.5.dp)
                )
            }

            if (showDrmBanner && !state.isDesktopMode && showSlimBar && dismissedDrmForUrl != state.currentUrl) {
                Surface(
                    color = ConsoleSurfaceHigh,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("browser_drm_notice")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.browser_drm_notice),
                            style = MaterialTheme.typography.bodySmall,
                            color = AmberParked,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { dismissedDrmForUrl = state.currentUrl }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.cancel),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // GeckoView viewport (Firefox engine + official uBlock Origin extension)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                if (holder != null) {
                    AndroidView(
                        factory = {
                            (holder.view.parent as? ViewGroup)?.removeView(holder.view)
                            holder.view
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                if (state.isSwitchingSite && state.errorMessage == null) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .background(ObsidianBase)
                            .testTag("browser_site_switch_overlay")
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            CircularProgressIndicator(
                                color = TealPrimary,
                                strokeWidth = 3.dp,
                                modifier = Modifier.size(34.dp)
                            )
                            Text(
                                text = state.currentUrl.takeIf { it.isNotBlank() }
                                    ?.let { stringResource(R.string.browser_opening_site, UrlUtils.extractHost(it)) }
                                    ?: stringResource(R.string.browser_loading_page),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                } else if (state.isLoading && state.progress < 35 && state.errorMessage == null) {
                    Surface(
                        color = ObsidianBase.copy(alpha = 0.85f),
                        shape = CircleShape,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .testTag("browser_loading_pill")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                        ) {
                            CircularProgressIndicator(
                                color = TealPrimary,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(R.string.browser_loading_page),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                if (state.errorMessage != null) {
                    BrowserErrorOverlay(
                        message = state.errorMessage,
                        onRetry = {
                            onPageStarted(state.currentUrl)
                            holder?.session?.reload()
                        },
                        onGoHome = onNavigateHome
                    )
                }
            }
        }

        // Dedicated Car Theatre Player HUD overlay when cinema mode is expanded
        if (state.isCinemaExpanded && !state.isNativeFullscreen) {
            CarVideoPlayerHud(
                playerState = state.videoPlayerState,
                fallbackTitle = state.pageTitle,
                aspectMode = state.videoAspectMode,
                isAdShieldEnabled = settings.adBlockerEnabled,
                blockedAdsCount = state.blockedAdsCount,
                onPlayPause = onPlayPauseVideo,
                onSeekTo = onSeekVideoTo,
                onSkipBy = onSkipVideoBy,
                onToggleMute = onToggleVideoMute,
                onCycleSpeed = onCycleVideoPlaybackRate,
                onSelectAspectMode = onSelectVideoAspectMode,
                onToggleAdShield = onToggleAdShield,
                onExit = onToggleExpandVideo
            )
        }

        // Expandable single-row address bar & tools popover
        BrowserFloatingMenuOverlay(
            visible = showFloatingMenu && !state.isNativeFullscreen && !state.isCinemaExpanded,
            urlText = urlBarText,
            canGoBack = state.canGoBack,
            canGoForward = state.canGoForward,
            isLoading = state.isLoading,
            isDesktopMode = state.isDesktopMode,
            isBookmarked = isBookmarked,
            isLandscapeLocked = isLandscapeLocked,
            isAdShieldEnabled = settings.adBlockerEnabled,
            blockedAdsCount = state.blockedAdsCount,
            isCarKeyboardOpen = carKeyboardState.isVisible,
            onUrlChange = {
                isEditingUrl = true
                urlBarText = it
            },
            onSubmitUrl = {
                isEditingUrl = false
                keyboardController?.hide()
                onOpenUrl(urlBarText)
            },
            onBack = { holder?.session?.goBack() },
            onForward = { holder?.session?.goForward() },
            onReloadOrStop = {
                if (state.isLoading) holder?.session?.stop() else holder?.session?.reload()
            },
            onOpenKeyboard = {
                if (isEditingUrl) {
                    keyboardController?.hide()
                    carKeyboardState = CarKeyboardState(
                        isVisible = true,
                        fieldKind = CarKeyboardFieldKind.URL,
                        isFieldAttached = true,
                        currentText = urlBarText,
                        target = CarKeyboardTarget.URL_BAR
                    )
                } else {
                    keyboardController?.hide()
                    carKeyboardState = CarKeyboardState(
                        isVisible = true,
                        fieldKind = CarKeyboardFieldKind.TEXT,
                        isFieldAttached = false,
                        currentText = "",
                        isPasswordVisible = false,
                        target = CarKeyboardTarget.WEB_INPUT
                    )
                    GeckoBridgeController.inspectInput { attached, kind, value ->
                        mainHandler.post {
                            if (carKeyboardState.isVisible && carKeyboardState.target == CarKeyboardTarget.WEB_INPUT) {
                                carKeyboardState = CarKeyboardState(
                                    isVisible = true,
                                    fieldKind = kind,
                                    isFieldAttached = attached,
                                    currentText = value,
                                    isPasswordVisible = false,
                                    target = CarKeyboardTarget.WEB_INPUT
                                )
                            }
                        }
                    }
                }
            },
            onOpenCarPlayer = onToggleExpandVideo,
            onToggleAdShield = onToggleAdShield,
            onToggleDesktop = onToggleDesktopMode,
            onToggleLandscape = onToggleLandscape,
            onToggleBookmark = onToggleBookmark,
            onHome = onNavigateHome,
            onDismiss = {
                showFloatingMenu = false
                isEditingUrl = false
                keyboardController?.hide()
            }
        )

        // Native fullscreen floating aspect & exit controls (GeckoView renders fullscreen video directly)
        if (state.isNativeFullscreen) {
            Box(modifier = Modifier.fillMaxSize()) {
                if (showNativeAspectPicker) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                showNativeAspectPicker = false
                            }
                            .testTag("native_fs_picker_dismiss_overlay")
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 10.dp)
                ) {
                    AnimatedVisibility(
                        visible = showFullscreenPill && showNativeAspectPicker,
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        VideoAspectPickerMenu(
                            selectedMode = state.videoAspectMode,
                            onSelectMode = { mode ->
                                showNativeAspectPicker = false
                                showFullscreenPill = true
                                onSelectVideoAspectMode(mode)
                            }
                        )
                    }

                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalAlignment = Alignment.End
                    ) {
                        if (showFullscreenPill) {
                            FloatingControlPill(
                                label = stringResource(aspectModeLabelRes(state.videoAspectMode)),
                                icon = Icons.Rounded.AspectRatio,
                                accent = TealPrimary,
                                onClick = {
                                    showFullscreenPill = true
                                    showNativeAspectPicker = !showNativeAspectPicker
                                },
                                testTag = "native_fs_aspect_button"
                            )
                            FloatingControlPill(
                                label = stringResource(R.string.browser_exit_fullscreen),
                                icon = Icons.Rounded.FullscreenExit,
                                accent = AmberParked,
                                onClick = {
                                    showNativeAspectPicker = false
                                    holder?.session?.exitFullScreen()
                                    GeckoBridgeController.clearAspectMode()
                                    onNativeFullscreenChanged(false)
                                },
                                testTag = "native_fs_exit_button"
                            )
                        } else {
                            Surface(
                                color = ObsidianBase.copy(alpha = 0.62f),
                                shape = CircleShape,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable { showFullscreenPill = true }
                                    .testTag("native_fs_restore_pill")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.AspectRatio,
                                        contentDescription = stringResource(aspectModeLabelRes(state.videoAspectMode)),
                                        tint = TealPrimary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Built-in privacy-safe Car Touch Keyboard
        AnimatedVisibility(
            visible = carKeyboardState.isVisible && !state.isNativeFullscreen,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            CarTouchKeyboard(
                state = carKeyboardState,
                onTextChange = { nextValue ->
                    carKeyboardState = carKeyboardState.copy(currentText = nextValue)
                    if (carKeyboardState.target == CarKeyboardTarget.URL_BAR) {
                        isEditingUrl = true
                        urlBarText = nextValue
                    } else {
                        GeckoBridgeController.applyInputValue(nextValue)
                    }
                },
                onSubmit = {
                    val target = carKeyboardState.target
                    carKeyboardState = CarKeyboardState()
                    if (target == CarKeyboardTarget.URL_BAR) {
                        isEditingUrl = false
                        onOpenUrl(urlBarText)
                    } else {
                        GeckoBridgeController.submitInput()
                    }
                },
                onRescanField = {
                    GeckoBridgeController.inspectInput { attached, kind, value ->
                        mainHandler.post {
                            carKeyboardState = carKeyboardState.copy(
                                isFieldAttached = attached,
                                fieldKind = kind,
                                currentText = if (attached) value else carKeyboardState.currentText
                            )
                        }
                    }
                },
                onTogglePasswordVisibility = {
                    carKeyboardState = carKeyboardState.copy(
                        isPasswordVisible = !carKeyboardState.isPasswordVisible
                    )
                },
                onUseSystemKeyboard = {
                    val target = carKeyboardState.target
                    carKeyboardState = CarKeyboardState()
                    if (target == CarKeyboardTarget.WEB_INPUT) {
                        GeckoBridgeController.focusInput {
                            holder?.view?.let { requestSystemKeyboard(it) }
                        }
                    } else {
                        keyboardController?.show()
                    }
                },
                onDismiss = {
                    carKeyboardState = CarKeyboardState()
                }
            )
        }
    }
}

private fun requestSystemKeyboard(view: View) {
    view.post {
        view.isFocusable = true
        view.isFocusableInTouchMode = true
        view.requestFocus(View.FOCUS_DOWN)
        val imm = view.context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.restartInput(view)
        imm?.showSoftInput(view, 0)
    }
    view.postDelayed({
        view.requestFocus(View.FOCUS_DOWN)
        val imm = view.context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.restartInput(view)
        imm?.showSoftInput(view, 0)
    }, 180L)
}

private fun hideSystemKeyboard(view: View) {
    val imm = view.context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
    imm?.hideSoftInputFromWindow(view.windowToken, 0)
    view.postDelayed({
        imm?.hideSoftInputFromWindow(view.windowToken, 0)
    }, 80L)
}

private fun canGoBackWithinSameSite(
    historyList: GeckoSession.HistoryDelegate.HistoryList?,
    canGoBack: Boolean,
    currentUrl: String
): Boolean {
    if (!canGoBack) return false
    if (historyList == null) return true
    val prevIndex = historyList.currentIndex - 1
    if (prevIndex < 0 || prevIndex >= historyList.size) return false
    val prevUrl = historyList[prevIndex].uri
    if (currentUrl.isBlank() || prevUrl.isBlank()) return false
    val currentHost = UrlUtils.extractHost(currentUrl)
    val prevHost = UrlUtils.extractHost(prevUrl)
    return currentHost.equals(prevHost, ignoreCase = true) ||
        currentHost.endsWith(".$prevHost", ignoreCase = true) ||
        prevHost.endsWith(".$currentHost", ignoreCase = true)
}

@Composable
private fun FloatingControlPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        color = ObsidianBase.copy(alpha = 0.80f),
        shape = CircleShape,
        tonalElevation = 6.dp,
        modifier = Modifier
            .height(48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 16.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = accent,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun BrowserErrorOverlay(
    message: String,
    onRetry: () -> Unit,
    onGoHome: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBase.copy(alpha = 0.96f))
            .padding(24.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(ConsoleSurfaceHigh)
                    .border(1.dp, ConsoleBorder, CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Rounded.WifiOff,
                    contentDescription = null,
                    tint = AmberParked,
                    modifier = Modifier.size(30.dp)
                )
            }
            Text(
                text = stringResource(R.string.browser_error_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = onRetry,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TealPrimary,
                        contentColor = ObsidianBase
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("browser_retry_button")
                ) {
                    Text(stringResource(R.string.browser_error_retry))
                }
                Button(
                    onClick = onGoHome,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ConsoleSurfaceHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.height(48.dp)
                ) {
                    Text(stringResource(R.string.browser_home))
                }
            }
        }
    }
}

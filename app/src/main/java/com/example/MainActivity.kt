package com.example

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.view.Display
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.BookmarkEntity
import com.example.ui.components.BookmarkEditorDialog
import com.example.ui.components.ParkPlayBottomBar
import com.example.ui.components.ParkPlayNavRail
import com.example.ui.components.ParkedSafetyDialog
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import com.example.util.PlaybackHandoffCoordinator
import com.example.ui.screens.BrowserScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LocalVideoPlayerScreen
import com.example.ui.screens.LocalVideosScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.state.AppDestination
import com.example.ui.state.BrowserCommand
import com.example.ui.state.LocalMediaViewModel
import com.example.ui.state.ParkPlayViewModel
import com.example.ui.theme.ConsoleBorder
import com.example.ui.theme.ConsoleSurfaceHigh
import com.example.ui.theme.ObsidianBase
import com.example.ui.theme.ParkPlayTheme
import com.example.ui.theme.TealPrimary

class MainActivity : ComponentActivity() {

    private var playbackWakeLock: PowerManager.WakeLock? = null
    private val touchRecoveryTick = mutableIntStateOf(0)
    private var screenStateReceiver: BroadcastReceiver? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val darkBar = ObsidianBase.toArgb()
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(darkBar),
            navigationBarStyle = SystemBarStyle.dark(darkBar)
        )

        registerScreenStateReceiver()

        val appContainer = (application as ParkPlayApp).container
        val factory = ParkPlayViewModel.Factory(
            repository = appContainer.repository,
            settingsRepository = appContainer.settingsRepository,
            isYouTubeSignedIn = {
                val cookies = runCatching {
                    android.webkit.CookieManager.getInstance().getCookie("https://m.youtube.com")
                }.getOrNull().orEmpty()
                cookies.contains("SAPISID=") || cookies.contains("LOGIN_INFO=") || cookies.contains("SID=")
            }
        )

        val localMediaFactory = LocalMediaViewModel.Factory(repository = appContainer.repository)

        setContent {
            ParkPlayTheme {
                val viewModel: ParkPlayViewModel = viewModel(factory = factory)
                val localMediaViewModel: LocalMediaViewModel = viewModel(factory = localMediaFactory)
                val isExternalCarDisplay = remember { isOnExternalDisplay() }
                ParkPlayRoot(
                    viewModel = viewModel,
                    localMediaViewModel = localMediaViewModel,
                    handoffCoordinator = appContainer.handoffCoordinator,
                    isExternalCarDisplay = isExternalCarDisplay,
                    touchRecoveryTick = touchRecoveryTick.intValue,
                    onPlaybackWakeLockChanged = { shouldHold ->
                        updatePlaybackWakeLock(shouldHold)
                    },
                    onKeepScreenOnChanged = { keepOn ->
                        if (keepOn && !isOnExternalDisplay()) {
                            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                        } else {
                            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                        }
                    },
                    onImmersiveModeChanged = { immersive ->
                        val controller = WindowCompat.getInsetsController(window, window.decorView)
                        if (immersive) {
                            controller.systemBarsBehavior =
                                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                            controller.hide(WindowInsetsCompat.Type.systemBars())
                        } else {
                            controller.show(WindowInsetsCompat.Type.systemBars())
                        }
                    },
                    onLandscapeLockChanged = { landscape ->
                        val isExternal = isOnExternalDisplay()
                        val supportsLandscape =
                            packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_SCREEN_LANDSCAPE)
                        val supportsPortrait =
                            packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_SCREEN_PORTRAIT)
                        if (!isExternal && supportsLandscape && supportsPortrait) {
                            requestedOrientation = if (landscape) {
                                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                            } else {
                                ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                            }
                        }
                    }
                )
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            touchRecoveryTick.intValue++
        }
    }

    override fun onResume() {
        super.onResume()
        touchRecoveryTick.intValue++
    }

    override fun onDestroy() {
        unregisterScreenStateReceiver()
        updatePlaybackWakeLock(false)
        super.onDestroy()
    }

    private fun isOnExternalDisplay(): Boolean {
        val dm = getSystemService(DisplayManager::class.java)
        val activeDisplay = window?.decorView?.display
            ?: runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) display
                else @Suppress("DEPRECATION") windowManager.defaultDisplay
            }.getOrNull()
            ?: dm?.getDisplay(Display.DEFAULT_DISPLAY)
        return activeDisplay != null && activeDisplay.displayId != Display.DEFAULT_DISPLAY
    }

    @SuppressLint("WakelockTimeout")
    private fun updatePlaybackWakeLock(shouldHold: Boolean) {
        if (shouldHold) {
            if (playbackWakeLock == null) {
                val pm = getSystemService(PowerManager::class.java)
                playbackWakeLock = pm?.newWakeLock(
                    PowerManager.PARTIAL_WAKE_LOCK,
                    "krypticplay:CarPlaybackWakeLock"
                )?.apply {
                    setReferenceCounted(false)
                }
            }
            if (playbackWakeLock?.isHeld == false) {
                playbackWakeLock?.acquire(6L * 60L * 60L * 1000L)
            }
        } else {
            if (playbackWakeLock?.isHeld == true) {
                runCatching { playbackWakeLock?.release() }
            }
        }
    }

    private fun registerScreenStateReceiver() {
        if (screenStateReceiver != null) return
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                when (intent?.action) {
                    Intent.ACTION_SCREEN_OFF,
                    Intent.ACTION_SCREEN_ON,
                    Intent.ACTION_USER_PRESENT -> {
                        touchRecoveryTick.intValue++
                    }
                }
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(receiver, filter)
        }
        screenStateReceiver = receiver
    }

    private fun unregisterScreenStateReceiver() {
        val receiver = screenStateReceiver ?: return
        runCatching { unregisterReceiver(receiver) }
        screenStateReceiver = null
    }
}

@Composable
private fun ParkPlayRoot(
    viewModel: ParkPlayViewModel,
    localMediaViewModel: LocalMediaViewModel,
    handoffCoordinator: PlaybackHandoffCoordinator,
    isExternalCarDisplay: Boolean,
    touchRecoveryTick: Int,
    onPlaybackWakeLockChanged: (Boolean) -> Unit,
    onKeepScreenOnChanged: (Boolean) -> Unit,
    onImmersiveModeChanged: (Boolean) -> Unit,
    onLandscapeLockChanged: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val currentView = LocalView.current
    val currentDisplayId = currentView.display?.displayId ?: Display.DEFAULT_DISPLAY
    val currentDest by viewModel.currentDestination.collectAsStateWithLifecycle()
    val browserState by viewModel.browserState.collectAsStateWithLifecycle()
    val pendingHandoffSeek by viewModel.pendingHandoffSeek.collectAsStateWithLifecycle()
    val localMediaState by localMediaViewModel.uiState.collectAsStateWithLifecycle()
    val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val showSafetyDialog by viewModel.showSafetyDialog.collectAsStateWithLifecycle()
    val isLandscapeLocked by viewModel.isLandscapeLocked.collectAsStateWithLifecycle()

    // On Android Auto launch, seamlessly resume the active phone tab at its live timestamp
    LaunchedEffect(isExternalCarDisplay, currentDisplayId) {
        if (isExternalCarDisplay && !browserState.hasStartedSession) {
            val snapshot = handoffCoordinator.consumeForDisplay(currentDisplayId)
            if (snapshot != null && snapshot.url.isNotBlank()) {
                viewModel.openHandoffUrl(
                    url = snapshot.url,
                    seekSec = snapshot.currentTimeSec,
                    autoPlay = snapshot.wasPlaying
                )
            }
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    val historyClearedMsg = stringResource(R.string.history_cleared)
    val shieldEnabledMsg = stringResource(R.string.browser_shield_enabled_msg)
    val shieldDisabledMsg = stringResource(R.string.browser_shield_disabled_msg)

    var showBookmarkDialog by remember { mutableStateOf(false) }
    var editingBookmark by remember { mutableStateOf<BookmarkEntity?>(null) }

    val isLocalVideoPlaying = currentDest == AppDestination.VIDEOS && localMediaState.activeVideo != null

    // Hold partial wake lock during active media session so playback continues with phone screen off
    LaunchedEffect(
        browserState.hasStartedSession,
        browserState.isNativeFullscreen,
        browserState.isCinemaExpanded,
        isLocalVideoPlaying,
        isExternalCarDisplay
    ) {
        val keepCpuAwake = browserState.hasStartedSession ||
            browserState.isNativeFullscreen ||
            browserState.isCinemaExpanded ||
            isLocalVideoPlaying ||
            isExternalCarDisplay
        onPlaybackWakeLockChanged(keepCpuAwake)
    }

    // Apply keep-screen-on window flag only on phone display (never force phone screen on in car)
    LaunchedEffect(
        settings.keepScreenOn,
        currentDest,
        browserState.isNativeFullscreen,
        browserState.isCinemaExpanded,
        isLocalVideoPlaying
    ) {
        val shouldStayAwake = settings.keepScreenOn && (
            currentDest == AppDestination.BROWSER ||
                browserState.isNativeFullscreen ||
                browserState.isCinemaExpanded ||
                isLocalVideoPlaying
            )
        onKeepScreenOnChanged(shouldStayAwake)
    }

    // Apply immersive system bar hiding during fullscreen video, cinema expand, or local video playback
    val isImmersive = isLocalVideoPlaying || (currentDest == AppDestination.BROWSER &&
        (browserState.isNativeFullscreen || browserState.isCinemaExpanded))
    LaunchedEffect(isImmersive) {
        onImmersiveModeChanged(isImmersive)
    }

    // Apply landscape orientation lock
    LaunchedEffect(isLandscapeLocked, isLocalVideoPlaying, settings.autoLandscapeFullscreen) {
        onLandscapeLockChanged(isLandscapeLocked || (isLocalVideoPlaying && settings.autoLandscapeFullscreen))
    }

    // Collect toast/snackbar notifications
    LaunchedEffect(viewModel.messages) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    // Back handler for secondary non-browser tabs to return to Home
    BackHandler(
        enabled = (currentDest == AppDestination.SETTINGS ||
            (currentDest == AppDestination.VIDEOS && localMediaState.activeVideo == null))
    ) {
        viewModel.navigateTo(AppDestination.HOME)
    }

    val hideChrome = isImmersive || (currentDest == AppDestination.BROWSER && browserState.isToolbarCollapsed)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBase)
    ) {
        val useNavRail = maxWidth >= 600.dp
        val showBottomDock = !useNavRail && !hideChrome && currentDest != AppDestination.BROWSER

        Scaffold(
            containerColor = ObsidianBase,
            snackbarHost = {
                SnackbarHost(hostState = snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = ConsoleSurfaceHigh,
                        contentColor = Color.White,
                        actionColor = TealPrimary,
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.padding(
                            start = 16.dp,
                            end = 16.dp,
                            bottom = if (showBottomDock) 86.dp else 12.dp
                        )
                    )
                }
            }
        ) { _ ->
            Box(modifier = Modifier.fillMaxSize()) {
                Row(modifier = Modifier.fillMaxSize()) {
                    if (useNavRail && !hideChrome) {
                        ParkPlayNavRail(
                            current = currentDest,
                            onSelect = { viewModel.navigateTo(it) }
                        )
                    }

                    // Content viewport — unmounts BrowserScreen when returning Home inside the app for a clean-slate session; stays mounted when locking the phone screen
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                    ) {
                        val mountBrowser = currentDest == AppDestination.BROWSER || browserState.hasStartedSession
                        if (mountBrowser) {
                            val isBrowserVisible = currentDest == AppDestination.BROWSER
                            BrowserScreen(
                                isVisible = isBrowserVisible,
                                isExternalCarDisplay = isExternalCarDisplay,
                                displayId = currentDisplayId,
                                handoffCoordinator = handoffCoordinator,
                                pendingHandoffSeek = pendingHandoffSeek,
                                onPendingHandoffSeekConsumed = { viewModel.consumePendingHandoffSeek() },
                                touchRecoveryTick = touchRecoveryTick,
                                state = browserState,
                                settings = settings,
                                bookmarks = bookmarks,
                                commands = viewModel.browserCommands,
                                isLandscapeLocked = isLandscapeLocked,
                                onNavigateHome = { viewModel.navigateTo(AppDestination.HOME) },
                                onOpenUrl = { viewModel.openUrlInBrowser(it) },
                                onToggleDesktopMode = { viewModel.toggleDesktopMode() },
                                onToggleExpandVideo = { viewModel.toggleExpandVideo() },
                                onCinemaModeResult = { viewModel.onCinemaModeResult(it) },
                                onSelectVideoAspectMode = { viewModel.setVideoAspectMode(it) },
                                onSetToolbarCollapsed = { viewModel.setToolbarCollapsed(it) },
                                onToggleLandscape = { viewModel.toggleLandscapeLock() },
                                onToggleBookmark = { viewModel.toggleBookmarkCurrentPage() },
                                onNativeFullscreenChanged = { viewModel.onNativeFullscreenChanged(it) },
                                onPageStarted = { viewModel.onPageStarted(it) },
                                onPageCommitVisible = { viewModel.onPageCommitVisible(it) },
                                onProgressChanged = { viewModel.onProgressChanged(it) },
                                onNavigationStateChanged = { back, fwd ->
                                    viewModel.onNavigationStateChanged(back, fwd)
                                },
                                onPageFinished = { title, url, back, fwd ->
                                    viewModel.onPageFinished(title, url, back, fwd)
                                },
                                onTitleReceived = { viewModel.onTitleReceived(it) },
                                onPageError = { viewModel.onPageError(it) },
                                onRedirectBlocked = { viewModel.onRedirectBlocked(it) },
                                onAdBlocked = { viewModel.onAdRequestBlocked() },
                                onToggleAdShield = {
                                    viewModel.toggleAdBlocker(shieldEnabledMsg, shieldDisabledMsg)
                                },
                                onVideoPlayerStateUpdated = { viewModel.onVideoPlayerStateUpdated(it) },
                                onPlayPauseVideo = { viewModel.playPauseVideo() },
                                onSeekVideoTo = { viewModel.seekVideoTo(it) },
                                onSkipVideoBy = { viewModel.skipVideoBy(it) },
                                onToggleVideoMute = { viewModel.toggleVideoMute() },
                                onCycleVideoPlaybackRate = { viewModel.cycleVideoPlaybackRate() },
                                onToastMessage = { viewModel.showToastMessage(it) },
                                modifier = Modifier
                                    .fillMaxSize()
                                    .zIndex(if (isBrowserVisible) 1f else 0f)
                                    .graphicsLayer {
                                        alpha = if (isBrowserVisible) 1f else 0f
                                    }
                            )
                        }

                        when (currentDest) {
                            AppDestination.HOME -> {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .zIndex(2f)
                                        .background(ObsidianBase)
                                ) {
                                    HomeScreen(
                                        bookmarks = bookmarks,
                                        activeSessionTitle = browserState.pageTitle.takeIf {
                                            browserState.hasStartedSession && browserState.currentUrl.isNotBlank()
                                        },
                                        activeSessionUrl = browserState.currentUrl.takeIf {
                                            browserState.hasStartedSession && browserState.currentUrl.isNotBlank()
                                        },
                                        onOpenUrl = { viewModel.openUrlInBrowser(it) },
                                        onResumeActive = { viewModel.resumeLastOrLaunchYouTube() },
                                        onAddBookmark = {
                                            editingBookmark = null
                                            showBookmarkDialog = true
                                        },
                                        onEditBookmark = {
                                            editingBookmark = it
                                            showBookmarkDialog = true
                                        }
                                    )
                                }
                            }

                            AppDestination.SETTINGS -> {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .zIndex(2f)
                                        .background(ObsidianBase)
                                ) {
                                    SettingsScreen(
                                        settings = settings,
                                        isWideLayout = useNavRail,
                                        onKeepScreenOnChange = { viewModel.updateKeepScreenOn(it) },
                                        onAutoLandscapeChange = { viewModel.updateAutoLandscape(it) },
                                        onDesktopModeDefaultChange = { viewModel.updateDesktopModeDefault(it) },
                                        onBlockRedirectsChange = { viewModel.updateBlockRedirects(it) },
                                        onAutoHideToolbarChange = { viewModel.updateAutoHideToolbar(it) },
                                        onAdBlockerChange = { viewModel.updateAdBlockerEnabled(it) },
                                        onSearchEngineChange = { viewModel.updateSearchEngine(it) },
                                        onClearCache = { viewModel.sendBrowserCommand(BrowserCommand.ClearCache) },
                                        onClearCookies = { viewModel.sendBrowserCommand(BrowserCommand.ClearCookies) },
                                        onClearHistory = { viewModel.clearHistory(historyClearedMsg) },
                                        onShowSafetyNotice = { viewModel.showSafetyNoticeAgain() },
                                        onNavigateHome = { viewModel.navigateTo(AppDestination.HOME) }
                                    )
                                }
                            }

                            AppDestination.VIDEOS -> {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .zIndex(2f)
                                        .background(ObsidianBase)
                                ) {
                                    val activeLocalVideo = localMediaState.activeVideo
                                    if (activeLocalVideo != null) {
                                        LocalVideoPlayerScreen(
                                            video = activeLocalVideo,
                                            decoderMode = settings.decoderMode,
                                            subtitleFontSizeSp = settings.subtitleFontSizeSp,
                                            subtitleTextColor = settings.subtitleTextColor,
                                            subtitleBackgroundStyle = settings.subtitleBackgroundStyle,
                                            touchRecoveryTick = touchRecoveryTick,
                                            onDecoderModeChange = { viewModel.updateDecoderMode(it) },
                                            onSubtitleFontSizeChange = { viewModel.updateSubtitleFontSizeSp(it) },
                                            onSubtitleTextColorChange = { viewModel.updateSubtitleTextColor(it) },
                                            onSubtitleBackgroundStyleChange = { viewModel.updateSubtitleBackgroundStyle(it) },
                                            onSaveProgress = { posMs, durMs, subUri ->
                                                localMediaViewModel.savePlaybackProgress(
                                                    item = activeLocalVideo,
                                                    positionMs = posMs,
                                                    durationMs = durMs,
                                                    externalSubtitleUri = subUri
                                                )
                                            },
                                            onStartOver = {
                                                localMediaViewModel.clearSavedPosition(activeLocalVideo)
                                            },
                                            onToastMessage = { viewModel.showToastMessage(it) },
                                            onClose = { localMediaViewModel.closeActiveVideo() }
                                        )
                                    } else {
                                        LocalVideosScreen(
                                            state = localMediaState,
                                            isWideLayout = useNavRail,
                                            onCheckPermissionAndScan = {
                                                localMediaViewModel.refreshPermissionAndScan(context)
                                            },
                                            onPermissionResult = { granted ->
                                                localMediaViewModel.onPermissionResult(context, granted)
                                            },
                                            onRefreshScan = {
                                                localMediaViewModel.scanVideos(context)
                                            },
                                            onSelectFolder = { localMediaViewModel.selectFolder(it) },
                                            onSearchQueryChange = { localMediaViewModel.updateSearchQuery(it) },
                                            onOpenVideo = { localMediaViewModel.openVideo(context, it) },
                                            onOpenDocumentUri = { localMediaViewModel.openPickedDocument(context, it) }
                                        )
                                    }
                                }
                            }

                            AppDestination.BROWSER -> Unit
                        }
                    }
                }

                // Floating Material 3 Expressive pill dock on compact portrait screens
                if (showBottomDock) {
                    ParkPlayBottomBar(
                        current = currentDest,
                        onSelect = { viewModel.navigateTo(it) },
                        modifier = Modifier.align(androidx.compose.ui.Alignment.BottomCenter)
                    )
                }
            }
        }
    }

    if (showSafetyDialog) {
        ParkedSafetyDialog(onConfirm = { viewModel.acknowledgeSafetyDialog() })
    }

    if (showBookmarkDialog) {
        BookmarkEditorDialog(
            existing = editingBookmark,
            onDismiss = { showBookmarkDialog = false },
            onSave = { id, title, url, category ->
                viewModel.saveBookmark(id, title, url, category)
                showBookmarkDialog = false
            },
            onDelete = { id ->
                viewModel.deleteBookmark(id)
                showBookmarkDialog = false
            }
        )
    }
}

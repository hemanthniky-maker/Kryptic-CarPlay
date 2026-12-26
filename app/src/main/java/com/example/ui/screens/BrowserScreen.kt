package com.example.ui.screens

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.data.AppSettings
import com.example.data.BookmarkEntity
import com.example.ui.components.CarTouchKeyboard
import com.example.ui.components.CarVideoPlayerHud
import com.example.ui.state.BrowserCommand
import com.example.ui.state.BrowserUiState
import com.example.ui.state.VideoPlayerState
import com.example.ui.theme.AmberParked
import com.example.ui.theme.ConsoleBorder
import com.example.ui.theme.ConsoleSurface
import com.example.ui.theme.ConsoleSurfaceHigh
import com.example.ui.theme.ObsidianBase
import com.example.ui.theme.TealContainer
import com.example.ui.theme.TealPrimary
import com.example.util.AdBlocker
import com.example.util.CarKeyboardFieldKind
import com.example.util.CarKeyboardState
import com.example.util.CarKeyboardTarget
import com.example.util.KrypticKeyboardJsBridge
import com.example.util.UrlUtils
import com.example.util.VideoAspectMode
import com.example.util.WebInputBridge
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharedFlow
import org.json.JSONObject
import org.json.JSONTokener
import java.util.concurrent.atomic.AtomicBoolean

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun BrowserScreen(
    isVisible: Boolean,
    isExternalCarDisplay: Boolean,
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
    onToggleVideoFillMode: () -> Unit,
    onSetToolbarCollapsed: (Boolean) -> Unit,
    onToggleLandscape: () -> Unit,
    onToggleBookmark: () -> Unit,
    onNativeFullscreenChanged: (Boolean) -> Unit,
    onPageStarted: (String) -> Unit,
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

    // Hold custom HTML5 fullscreen video view + callback
    var customVideoView by remember { mutableStateOf<View?>(null) }
    var customViewCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }
    var showFullscreenPill by remember { mutableStateOf(true) }
    var nativeFsWidth by remember { mutableIntStateOf(0) }
    var nativeFsHeight by remember { mutableIntStateOf(0) }
    val latestAspectMode by rememberUpdatedState(state.videoAspectMode)
    val latestIsExternalDisplay by rememberUpdatedState(isExternalCarDisplay)

    // Transient built-in Car Touch Keyboard state (never persisted or logged)
    var carKeyboardState by remember { mutableStateOf(CarKeyboardState()) }
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    // Retain single WebView instance across recompositions & tab switches
    val webView = remember {
        WebView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(android.graphics.Color.parseColor("#0A0B0E"))
            isFocusable = true
            isFocusableInTouchMode = true

            this.settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                mediaPlaybackRequiresUserGesture = false
                loadWithOverviewMode = true
                useWideViewPort = true
                builtInZoomControls = true
                displayZoomControls = false
                setSupportZoom(true)
                javaScriptCanOpenWindowsAutomatically = false
                setSupportMultipleWindows(true)
                mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                allowFileAccess = false
                allowContentAccess = false
                cacheMode = WebSettings.LOAD_DEFAULT
                userAgentString = if (state.isDesktopMode) {
                    UrlUtils.DESKTOP_USER_AGENT
                } else {
                    UrlUtils.MOBILE_USER_AGENT
                }
            }

            val webViewRef = this
            CookieManager.getInstance().apply {
                setAcceptCookie(true)
                setAcceptThirdPartyCookies(webViewRef, true)
            }
        }
    }

    // Keep latest settings accessible safely from WebViewClient threads
    val latestBlockRedirects = remember { AtomicBoolean(settings.blockExternalRedirects) }
    val latestAdShieldEnabled = remember { AtomicBoolean(settings.adBlockerEnabled) }
    latestBlockRedirects.set(settings.blockExternalRedirects)
    latestAdShieldEnabled.set(settings.adBlockerEnabled)

    // Configure WebView clients & SPA Google Sign-In input bridge
    DisposableEffect(webView) {
        val jsBridge = KrypticKeyboardJsBridge(
            onInputFocused = { kind, currentVal, isAutoSpawn ->
                mainHandler.post {
                    val shouldOpenCarKb = kind == CarKeyboardFieldKind.PASSWORD ||
                        latestIsExternalDisplay ||
                        (isAutoSpawn && kind == CarKeyboardFieldKind.PASSWORD)
                    if (shouldOpenCarKb) {
                        carKeyboardState = CarKeyboardState(
                            isVisible = true,
                            fieldKind = kind,
                            currentText = currentVal,
                            isPasswordVisible = false,
                            target = CarKeyboardTarget.WEB_INPUT
                        )
                    } else if (carKeyboardState.isVisible && carKeyboardState.target == CarKeyboardTarget.WEB_INPUT) {
                        carKeyboardState = carKeyboardState.copy(
                            fieldKind = kind,
                            currentText = currentVal
                        )
                    }
                    // Also trigger system IME fix for phone/tablet non-password use
                    if (!shouldOpenCarKb) {
                        requestSystemKeyboard(webView)
                    }
                }
            },
            onInputTypeChanged = { kind, currentVal ->
                mainHandler.post {
                    if (carKeyboardState.isVisible && carKeyboardState.target == CarKeyboardTarget.WEB_INPUT) {
                        carKeyboardState = carKeyboardState.copy(
                            fieldKind = kind,
                            currentText = currentVal.ifEmpty { carKeyboardState.currentText }
                        )
                    }
                }
            }
        )
        webView.addJavascriptInterface(jsBridge, WebInputBridge.JS_INTERFACE_NAME)

        webView.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(
                view: WebView?,
                request: WebResourceRequest?
            ): WebResourceResponse? {
                if (latestAdShieldEnabled.get()) {
                    val reqUrl = request?.url?.toString()
                    if (!reqUrl.isNullOrBlank() && request.isForMainFrame.not() && AdBlocker.shouldBlock(reqUrl)) {
                        onAdBlocked()
                        return AdBlocker.emptyResponse()
                    }
                }
                return super.shouldInterceptRequest(view, request)
            }

            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?
            ): Boolean {
                val url = request?.url?.toString() ?: return false
                if (UrlUtils.isExternalAppRedirect(url)) {
                    if (latestBlockRedirects.get()) {
                        onRedirectBlocked(blockedMsg)
                    }
                    return true
                }
                return false
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                super.onPageStarted(view, url, favicon)
                if (!url.isNullOrBlank()) {
                    onPageStarted(url)
                    if (!url.contains("accounts.google.com", ignoreCase = true) &&
                        carKeyboardState.target == CarKeyboardTarget.WEB_INPUT &&
                        carKeyboardState.fieldKind == CarKeyboardFieldKind.PASSWORD
                    ) {
                        carKeyboardState = CarKeyboardState()
                    }
                }
                view?.evaluateJavascript(WebInputBridge.buildInputBridgeScript(), null)
                if (latestAdShieldEnabled.get()) {
                    view?.evaluateJavascript(AdBlocker.buildCosmeticAndSkipScript(), null)
                }
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                if (view != null && !url.isNullOrBlank()) {
                    view.evaluateJavascript(WebInputBridge.buildInputBridgeScript(), null)
                    if (latestAdShieldEnabled.get()) {
                        view.evaluateJavascript(AdBlocker.buildCosmeticAndSkipScript(), null)
                    } else {
                        view.evaluateJavascript(AdBlocker.buildRemoveShieldCssScript(), null)
                    }
                    onPageFinished(
                        view.title ?: "",
                        url,
                        view.canGoBack(),
                        view.canGoForward()
                    )
                }
            }

            override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
                super.doUpdateVisitedHistory(view, url, isReload)
                view?.evaluateJavascript(WebInputBridge.buildInputBridgeScript(), null)
            }

            override fun onReceivedError(
                view: WebView?,
                request: WebResourceRequest?,
                error: WebResourceError?
            ) {
                super.onReceivedError(view, request, error)
                if (request?.isForMainFrame == true) {
                    onPageError(error?.description?.toString())
                }
            }
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                onProgressChanged(newProgress)
                if (view != null) {
                    onNavigationStateChanged(view.canGoBack(), view.canGoForward())
                }
            }

            override fun onReceivedTitle(view: WebView?, title: String?) {
                if (!title.isNullOrBlank()) {
                    onTitleReceived(title)
                }
            }

            override fun onCreateWindow(
                view: WebView?,
                isDialog: Boolean,
                isUserGesture: Boolean,
                resultMsg: Message?
            ): Boolean {
                // Keep navigation inside single browser tab (blocks popups and opens intentional _blank links inline)
                if (!isUserGesture) return false
                val hitResult = view?.hitTestResult
                val targetUrl = hitResult?.extra
                if (!targetUrl.isNullOrBlank() && UrlUtils.isAllowedWebScheme(targetUrl)) {
                    view.loadUrl(targetUrl)
                }
                return false
            }

            override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                if (customVideoView != null) {
                    callback?.onCustomViewHidden()
                    return
                }
                customVideoView = view
                customViewCallback = callback
                showFullscreenPill = true
                onNativeFullscreenChanged(true)
                val mode = latestAspectMode
                val aspectScript = UrlUtils.buildApplyAspectScript(mode)
                webView.evaluateJavascript(aspectScript, null)
                // Re-apply shortly after YouTube's fullscreen JS finishes resizing the <video> tag
                webView.postDelayed({
                    if (customVideoView != null) {
                        webView.evaluateJavascript(UrlUtils.buildApplyAspectScript(latestAspectMode), null)
                    }
                }, 300L)
            }

            override fun onHideCustomView() {
                customVideoView = null
                customViewCallback?.onCustomViewHidden()
                customViewCallback = null
                webView.evaluateJavascript(UrlUtils.buildClearAspectScript(), null)
                onNativeFullscreenChanged(false)
            }
        }

        // Load initial URL once
        if (webView.url == null) {
            webView.loadUrl(state.currentUrl)
        }

        onDispose {
            // Do NOT destroy WebView on minor recomposition; clean up only when truly leaving composition
            webView.removeJavascriptInterface(WebInputBridge.JS_INTERFACE_NAME)
            customViewCallback?.onCustomViewHidden()
            customVideoView = null
            webView.stopLoading()
            webView.destroy()
        }
    }

    // Listen to ViewModel browser commands
    LaunchedEffect(webView, commands) {
        commands.collect { command ->
            when (command) {
                is BrowserCommand.LoadUrl -> {
                    webView.loadUrl(command.url)
                }
                BrowserCommand.GoBack -> if (webView.canGoBack()) webView.goBack()
                BrowserCommand.GoForward -> if (webView.canGoForward()) webView.goForward()
                BrowserCommand.Reload -> webView.reload()
                BrowserCommand.Stop -> webView.stopLoading()
                is BrowserCommand.SetDesktopMode -> {
                    webView.settings.userAgentString = if (command.enabled) {
                        UrlUtils.DESKTOP_USER_AGENT
                    } else {
                        UrlUtils.MOBILE_USER_AGENT
                    }
                }
                is BrowserCommand.ToggleExpandVideo -> {
                    val script = UrlUtils.buildExpandVideoScript(command.aspectMode)
                    webView.evaluateJavascript(script) { result ->
                        when {
                            result?.contains("EXPANDED") == true -> {
                                onCinemaModeResult(true)
                                pollMediaState(webView, onVideoPlayerStateUpdated)
                            }
                            result?.contains("EXITED") == true -> onCinemaModeResult(false)
                            result?.contains("CLICKED_FS") == true -> onCinemaModeResult(false)
                            result?.contains("NO_VIDEO") == true -> {
                                onToastMessage("Start playing a video first to expand it fullscreen")
                            }
                        }
                    }
                }
                is BrowserCommand.SetVideoAspectMode -> {
                    webView.evaluateJavascript(UrlUtils.buildApplyAspectScript(command.aspectMode), null)
                }
                BrowserCommand.PlayPauseVideo -> {
                    webView.evaluateJavascript(UrlUtils.buildPlayPauseScript()) {
                        pollMediaState(webView, onVideoPlayerStateUpdated)
                    }
                }
                is BrowserCommand.SeekTo -> {
                    webView.evaluateJavascript(UrlUtils.buildSeekToScript(command.seconds)) {
                        pollMediaState(webView, onVideoPlayerStateUpdated)
                    }
                }
                is BrowserCommand.SkipBy -> {
                    webView.evaluateJavascript(UrlUtils.buildSkipByScript(command.deltaSec)) {
                        pollMediaState(webView, onVideoPlayerStateUpdated)
                    }
                }
                BrowserCommand.ToggleMute -> {
                    webView.evaluateJavascript(UrlUtils.buildToggleMuteScript()) {
                        pollMediaState(webView, onVideoPlayerStateUpdated)
                    }
                }
                is BrowserCommand.SetPlaybackRate -> {
                    webView.evaluateJavascript(UrlUtils.buildSetPlaybackRateScript(command.rate)) {
                        pollMediaState(webView, onVideoPlayerStateUpdated)
                    }
                }
                BrowserCommand.ClearCache -> {
                    webView.clearCache(true)
                    onToastMessage(cacheClearedMsg)
                }
                BrowserCommand.ClearCookies -> {
                    CookieManager.getInstance().removeAllCookies(null)
                    CookieManager.getInstance().flush()
                    webView.clearCache(true)
                    onToastMessage(cookiesClearedMsg)
                }
            }
        }
    }

    // Restore WebView touch focus & JS timers when phone locks/unlocks or window refocuses
    LaunchedEffect(webView, touchRecoveryTick) {
        if (touchRecoveryTick > 0) {
            webView.onResume()
            webView.resumeTimers()
            webView.isEnabled = true
            webView.isFocusableInTouchMode = true
            if (customVideoView == null) {
                webView.requestFocus()
            }
        }
    }

    // Poll HTML5 <video> state (including videoWidth/videoHeight) in both Car Player and native fullscreen
    LaunchedEffect(webView, isVisible, state.isCinemaExpanded, state.isNativeFullscreen) {
        if (isVisible && (state.isCinemaExpanded || state.isNativeFullscreen)) {
            while (true) {
                pollMediaState(webView, onVideoPlayerStateUpdated)
                delay(450L)
            }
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
    LaunchedEffect(customVideoView, showFullscreenPill, state.videoAspectMode) {
        if (customVideoView != null && showFullscreenPill) {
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
            customVideoView != null -> {
                customVideoView?.apply {
                    scaleX = 1f
                    scaleY = 1f
                }
                val cb = customViewCallback
                customVideoView = null
                customViewCallback = null
                cb?.onCustomViewHidden()
                webView.evaluateJavascript(UrlUtils.buildClearAspectScript(), null)
                onNativeFullscreenChanged(false)
            }
            state.isCinemaExpanded -> {
                onToggleExpandVideo()
            }
            webView.canGoBack() -> {
                webView.goBack()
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

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBase)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Auto-collapsible Automotive Browser Control Bar
            AnimatedVisibility(
                visible = !state.isNativeFullscreen && !state.isToolbarCollapsed && !state.isCinemaExpanded,
                enter = slideInVertically { -it } + fadeIn(),
                exit = slideOutVertically { -it } + fadeOut()
            ) {
                BrowserTopControls(
                    urlText = urlBarText,
                    canGoBack = state.canGoBack,
                    canGoForward = state.canGoForward,
                    isLoading = state.isLoading,
                    isDesktopMode = state.isDesktopMode,
                    isBookmarked = isBookmarked,
                    isCinemaExpanded = state.isCinemaExpanded,
                    videoAspectMode = state.videoAspectMode,
                    isLandscapeLocked = isLandscapeLocked,
                    isAdShieldEnabled = settings.adBlockerEnabled,
                    blockedAdsCount = state.blockedAdsCount,
                    onUrlChange = {
                        isEditingUrl = true
                        urlBarText = it
                    },
                    onSubmitUrl = {
                        isEditingUrl = false
                        keyboardController?.hide()
                        onOpenUrl(urlBarText)
                    },
                    onBack = { webView.goBack() },
                    onForward = { webView.goForward() },
                    onReloadOrStop = {
                        if (state.isLoading) webView.stopLoading() else webView.reload()
                    },
                    onHome = onNavigateHome,
                    onBookmark = onToggleBookmark,
                    onToggleDesktop = onToggleDesktopMode,
                    onToggleLandscape = onToggleLandscape,
                    onToggleExpandVideo = onToggleExpandVideo,
                    onToggleFillMode = onToggleVideoFillMode,
                    onToggleAdShield = onToggleAdShield,
                    onOpenCarKeyboard = {
                        if (carKeyboardState.isVisible) {
                            carKeyboardState = CarKeyboardState()
                        } else if (isEditingUrl) {
                            keyboardController?.hide()
                            carKeyboardState = CarKeyboardState(
                                isVisible = true,
                                fieldKind = CarKeyboardFieldKind.URL,
                                currentText = urlBarText,
                                target = CarKeyboardTarget.URL_BAR
                            )
                        } else {
                            webView.evaluateJavascript(WebInputBridge.buildInputBridgeScript(), null)
                            carKeyboardState = CarKeyboardState(
                                isVisible = true,
                                fieldKind = if (state.currentUrl.contains("challenge/pwd", ignoreCase = true)) {
                                    CarKeyboardFieldKind.PASSWORD
                                } else if (state.currentUrl.contains("accounts.google.com", ignoreCase = true)) {
                                    CarKeyboardFieldKind.EMAIL
                                } else {
                                    CarKeyboardFieldKind.TEXT
                                },
                                currentText = "",
                                target = CarKeyboardTarget.WEB_INPUT
                            )
                        }
                    },
                    isCarKeyboardOpen = carKeyboardState.isVisible,
                    onCollapse = { onSetToolbarCollapsed(true) }
                )
            }

            // Thin teal progress indicator during page loads
            if (state.isLoading && !state.isNativeFullscreen) {
                LinearProgressIndicator(
                    progress = { (state.progress / 100f).coerceIn(0f, 1f) },
                    color = TealPrimary,
                    trackColor = ConsoleSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.5.dp)
                )
            }

            // Main WebView viewport
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                AndroidView(
                    factory = {
                        (webView.parent as? ViewGroup)?.removeView(webView)
                        webView
                    },
                    modifier = Modifier.fillMaxSize()
                )

                // Error overlay when offline or host unreachable
                if (state.errorMessage != null) {
                    BrowserErrorOverlay(
                        message = state.errorMessage,
                        onRetry = {
                            onPageStarted(state.currentUrl)
                            webView.reload()
                        },
                        onGoHome = onNavigateHome
                    )
                }
            }
        }

        // Dedicated Car YouTube Theatre Player HUD overlay when cinema mode is expanded
        if (state.isCinemaExpanded && !state.isNativeFullscreen && customVideoView == null) {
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
                onCycleAspect = onToggleVideoFillMode,
                onToggleAdShield = onToggleAdShield,
                onExit = onToggleExpandVideo
            )
        }

        // Minimal floating restore pill when toolbar is collapsed (maximizes car display area!)
        AnimatedVisibility(
            visible = !state.isNativeFullscreen && state.isToolbarCollapsed && !state.isCinemaExpanded,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(12.dp)
        ) {
            FloatingControlPill(
                label = stringResource(R.string.browser_show_controls),
                icon = Icons.Rounded.ExpandMore,
                accent = TealPrimary,
                onClick = { onSetToolbarCollapsed(false) },
                testTag = "floating_expand_controls_button"
            )
        }

        // Native HTML5 Fullscreen Video Overlay (used by YouTube fullscreen button)
        if (customVideoView != null) {
            val nativeScale = UrlUtils.computeVideoScale(
                containerWidth = nativeFsWidth,
                containerHeight = nativeFsHeight,
                videoWidth = state.videoPlayerState.videoWidth,
                videoHeight = state.videoPlayerState.videoHeight,
                mode = state.videoAspectMode
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .clipToBounds()
                    .onSizeChanged { size ->
                        nativeFsWidth = size.width
                        nativeFsHeight = size.height
                    }
            ) {
                AndroidView(
                    factory = { ctx ->
                        FrameLayout(ctx).apply {
                            setBackgroundColor(android.graphics.Color.BLACK)
                            clipChildren = true
                            clipToPadding = true
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                        }
                    },
                    update = { container ->
                        val video = customVideoView
                        if (video != null) {
                            if (video.parent !== container) {
                                container.removeAllViews()
                                (video.parent as? ViewGroup)?.removeView(video)
                                container.addView(
                                    video,
                                    FrameLayout.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT
                                    )
                                )
                            }
                            video.pivotX = (container.width / 2f).takeIf { it > 0f } ?: (nativeFsWidth / 2f)
                            video.pivotY = (container.height / 2f).takeIf { it > 0f } ?: (nativeFsHeight / 2f)
                            video.scaleX = nativeScale
                            video.scaleY = nativeScale
                            video.requestLayout()
                        } else {
                            container.removeAllViews()
                        }
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .clipToBounds()
                )

                // Unobstructed middle-right edge pill (CenterEnd) — completely clear of YouTube's
                // top-right Settings/quality gear, top-left title, and bottom scrub bar.
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalAlignment = Alignment.End,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 10.dp)
                ) {
                    if (showFullscreenPill) {
                        FloatingControlPill(
                            label = stringResource(aspectLabelRes(state.videoAspectMode)),
                            icon = Icons.Rounded.AspectRatio,
                            accent = TealPrimary,
                            onClick = {
                                showFullscreenPill = true
                                onToggleVideoFillMode()
                            },
                            testTag = "native_fs_aspect_button"
                        )
                        FloatingControlPill(
                            label = stringResource(R.string.browser_exit_fullscreen),
                            icon = Icons.Rounded.FullscreenExit,
                            accent = AmberParked,
                            onClick = {
                                customVideoView?.apply {
                                    scaleX = 1f
                                    scaleY = 1f
                                }
                                val cb = customViewCallback
                                customVideoView = null
                                customViewCallback = null
                                cb?.onCustomViewHidden()
                                webView.evaluateJavascript(UrlUtils.buildClearAspectScript(), null)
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
                                    contentDescription = stringResource(aspectLabelRes(state.videoAspectMode)),
                                    tint = TealPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Built-in privacy-safe Car Touch Keyboard (auto-opens on Google Sign-In password steps & car display)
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
                        webView.evaluateJavascript(WebInputBridge.buildApplyInputValueScript(nextValue), null)
                    }
                },
                onSubmit = {
                    val target = carKeyboardState.target
                    carKeyboardState = CarKeyboardState()
                    if (target == CarKeyboardTarget.URL_BAR) {
                        isEditingUrl = false
                        onOpenUrl(urlBarText)
                    } else {
                        webView.evaluateJavascript(WebInputBridge.buildSubmitInputScript(), null)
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
                        webView.evaluateJavascript(WebInputBridge.buildFocusActiveInputScript()) {
                            requestSystemKeyboard(webView)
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

private fun requestSystemKeyboard(webView: WebView) {
    webView.post {
        webView.isFocusable = true
        webView.isFocusableInTouchMode = true
        webView.requestFocus(View.FOCUS_DOWN)
        val imm = webView.context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.showSoftInput(webView, InputMethodManager.SHOW_IMPLICIT)
    }
    webView.postDelayed({
        webView.requestFocus(View.FOCUS_DOWN)
        val imm = webView.context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.showSoftInput(webView, InputMethodManager.SHOW_IMPLICIT)
    }, 180L)
}

private fun pollMediaState(
    webView: WebView,
    onUpdate: (VideoPlayerState) -> Unit
) {
    webView.evaluateJavascript(UrlUtils.buildMediaStatePollScript()) { raw ->
        if (raw.isNullOrBlank() || raw == "null") return@evaluateJavascript
        runCatching {
            val unwrapped = when (val parsed = JSONTokener(raw).nextValue()) {
                is String -> JSONObject(parsed)
                is JSONObject -> parsed
                else -> return@runCatching
            }
            onUpdate(
                VideoPlayerState(
                    hasActiveVideo = unwrapped.optBoolean("hasVideo", false),
                    isPlaying = unwrapped.optBoolean("playing", false),
                    currentTimeSec = unwrapped.optDouble("currentTime", 0.0).takeIf { it.isFinite() } ?: 0.0,
                    durationSec = unwrapped.optDouble("duration", 0.0).takeIf { it.isFinite() } ?: 0.0,
                    isMuted = unwrapped.optBoolean("muted", false),
                    playbackRate = unwrapped.optDouble("rate", 1.0).toFloat().takeIf { it.isFinite() } ?: 1.0f,
                    videoWidth = unwrapped.optInt("videoWidth", 0),
                    videoHeight = unwrapped.optInt("videoHeight", 0),
                    videoTitle = unwrapped.optString("title", "")
                )
            )
        }
    }
}

private fun aspectLabelRes(mode: VideoAspectMode): Int = when (mode) {
    VideoAspectMode.FIT -> R.string.browser_aspect_fit
    VideoAspectMode.FILL -> R.string.browser_aspect_fill
    VideoAspectMode.ZOOM -> R.string.browser_aspect_zoom
    VideoAspectMode.MAX -> R.string.browser_aspect_max
}

@Composable
private fun BrowserTopControls(
    urlText: String,
    canGoBack: Boolean,
    canGoForward: Boolean,
    isLoading: Boolean,
    isDesktopMode: Boolean,
    isBookmarked: Boolean,
    isCinemaExpanded: Boolean,
    videoAspectMode: VideoAspectMode,
    isLandscapeLocked: Boolean,
    isAdShieldEnabled: Boolean,
    blockedAdsCount: Int,
    onUrlChange: (String) -> Unit,
    onSubmitUrl: () -> Unit,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onReloadOrStop: () -> Unit,
    onHome: () -> Unit,
    onBookmark: () -> Unit,
    onToggleDesktop: () -> Unit,
    onToggleLandscape: () -> Unit,
    onToggleExpandVideo: () -> Unit,
    onToggleFillMode: () -> Unit,
    onToggleAdShield: () -> Unit,
    onOpenCarKeyboard: () -> Unit,
    isCarKeyboardOpen: Boolean,
    onCollapse: () -> Unit
) {
    Surface(
        color = ConsoleSurface,
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                IconButton(
                    onClick = onBack,
                    enabled = canGoBack,
                    modifier = Modifier.testTag("browser_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.browser_back),
                        tint = if (canGoBack) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                    )
                }

                IconButton(
                    onClick = onForward,
                    enabled = canGoForward,
                    modifier = Modifier.testTag("browser_forward_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = stringResource(R.string.browser_forward),
                        tint = if (canGoForward) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                    )
                }

                // Minimal borderless pill address bar
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clip(CircleShape)
                        .background(ConsoleSurfaceHigh)
                        .padding(horizontal = 16.dp)
                ) {
                    BasicTextField(
                        value = urlText,
                        onValueChange = onUrlChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        cursorBrush = SolidColor(TealPrimary),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(onGo = { onSubmitUrl() }),
                        decorationBox = { inner ->
                            if (urlText.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.browser_url_hint),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            inner()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("browser_url_input")
                    )
                }

                IconButton(
                    onClick = onReloadOrStop,
                    modifier = Modifier.testTag("browser_reload_button")
                ) {
                    Icon(
                        imageVector = if (isLoading) Icons.Rounded.Close else Icons.Rounded.Refresh,
                        contentDescription = stringResource(
                            if (isLoading) R.string.browser_stop else R.string.browser_reload
                        ),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }

                IconButton(
                    onClick = onCollapse,
                    modifier = Modifier.testTag("browser_collapse_bar_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ExpandLess,
                        contentDescription = stringResource(R.string.browser_hide_controls),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                ToolbarChip(
                    label = when {
                        !isAdShieldEnabled -> stringResource(R.string.browser_shield_off)
                        blockedAdsCount > 0 -> "${stringResource(R.string.browser_shield_on)} · $blockedAdsCount"
                        else -> stringResource(R.string.browser_shield_on)
                    },
                    icon = Icons.Rounded.Shield,
                    isActive = isAdShieldEnabled,
                    onClick = onToggleAdShield,
                    testTag = "browser_shield_chip"
                )
                ToolbarChip(
                    label = stringResource(
                        if (isCinemaExpanded) R.string.browser_exit_fullscreen else R.string.browser_fullscreen_video
                    ),
                    icon = if (isCinemaExpanded) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                    isActive = isCinemaExpanded,
                    onClick = onToggleExpandVideo,
                    testTag = "browser_expand_video_chip"
                )
                ToolbarChip(
                    label = stringResource(
                        if (isDesktopMode) R.string.browser_desktop_on else R.string.browser_mobile_on
                    ),
                    icon = if (isDesktopMode) Icons.Rounded.Computer else Icons.Rounded.Smartphone,
                    isActive = isDesktopMode,
                    onClick = onToggleDesktop,
                    testTag = "browser_desktop_chip"
                )
                ToolbarChip(
                    label = stringResource(
                        if (isLandscapeLocked) R.string.browser_rotate_landscape else R.string.browser_rotate_portrait
                    ),
                    icon = Icons.Rounded.ScreenRotation,
                    isActive = isLandscapeLocked,
                    onClick = onToggleLandscape,
                    testTag = "browser_rotate_chip"
                )
                if (isCinemaExpanded) {
                    ToolbarChip(
                        label = stringResource(aspectLabelRes(videoAspectMode)),
                        icon = Icons.Rounded.AspectRatio,
                        isActive = videoAspectMode != VideoAspectMode.FIT,
                        onClick = onToggleFillMode,
                        testTag = "browser_aspect_chip"
                    )
                }
                ToolbarChip(
                    label = stringResource(R.string.browser_keyboard),
                    icon = Icons.Rounded.Keyboard,
                    isActive = isCarKeyboardOpen,
                    onClick = onOpenCarKeyboard,
                    testTag = "browser_keyboard_chip"
                )
                ToolbarChip(
                    label = stringResource(
                        if (isBookmarked) R.string.browser_bookmarked else R.string.browser_bookmark
                    ),
                    icon = if (isBookmarked) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                    isActive = isBookmarked,
                    onClick = onBookmark,
                    testTag = "browser_bookmark_chip"
                )
                ToolbarChip(
                    label = stringResource(R.string.browser_home),
                    icon = Icons.Rounded.Home,
                    isActive = false,
                    onClick = onHome,
                    testTag = "browser_home_chip"
                )
            }
        }
    }
}

@Composable
private fun ToolbarChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    isActive: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        color = if (isActive) TealContainer else ConsoleSurfaceHigh,
        shape = CircleShape,
        modifier = Modifier
            .height(48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 14.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isActive) TealPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (isActive) TealPrimary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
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

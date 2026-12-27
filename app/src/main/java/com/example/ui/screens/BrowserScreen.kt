package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.webkit.CookieManager
import android.webkit.PermissionRequest
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.webkit.ScriptHandler
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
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
import androidx.compose.ui.text.style.TextOverflow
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
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.data.AppSettings
import com.example.data.BookmarkEntity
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
import com.example.service.MediaControlCallback
import com.example.service.MediaPlaybackBridge
import com.example.util.AdBlocker
import com.example.util.BackgroundAudioKeepAlive
import com.example.util.BackgroundAwareWebView
import com.example.util.CarKeyboardFieldKind
import com.example.util.CarKeyboardState
import com.example.util.CarKeyboardTarget
import com.example.util.KrypticKeyboardJsBridge
import com.example.util.PlaybackHandoffCoordinator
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

    // Hold custom HTML5 fullscreen video view + callback
    var customVideoView by remember { mutableStateOf<View?>(null) }
    var customViewCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }
    var showFullscreenPill by remember { mutableStateOf(true) }
    var showNativeAspectPicker by remember { mutableStateOf(false) }
    var nativeFsWidth by remember { mutableIntStateOf(0) }
    var nativeFsHeight by remember { mutableIntStateOf(0) }
    val latestAspectMode by rememberUpdatedState(state.videoAspectMode)
    val latestIsExternalDisplay by rememberUpdatedState(isExternalCarDisplay)

    // Transient built-in Car Touch Keyboard & floating menu state
    var carKeyboardState by remember { mutableStateOf(CarKeyboardState()) }
    var showFloatingMenu by remember { mutableStateOf(false) }
    val pendingClearHistory = remember { AtomicBoolean(false) }
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val latestCurrentUrl by rememberUpdatedState(state.currentUrl)
    val latestPageTitle by rememberUpdatedState(state.pageTitle)
    var requestedNotifPermission by remember { mutableStateOf(false) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* Playback continues normally whether notification permission is granted or denied */ }

    // Retain single WebView instance across recompositions & tab switches
    val webView = remember {
        BackgroundAwareWebView(context).apply {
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
                loadWithOverviewMode = state.isDesktopMode
                useWideViewPort = state.isDesktopMode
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
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                runCatching {
                    setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, false)
                }
            }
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

    // Register Brave-style document-start json-prune scriptlet on YouTube & YouTube Music
    DisposableEffect(webView, settings.adBlockerEnabled) {
        var handler: ScriptHandler? = null
        if (settings.adBlockerEnabled &&
            WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)
        ) {
            runCatching {
                handler = WebViewCompat.addDocumentStartJavaScript(
                    webView,
                    AdBlocker.buildDocumentStartYouTubeScript(),
                    setOf(
                        "https://*.youtube.com",
                        "https://youtube.com",
                        "https://m.youtube.com",
                        "https://music.youtube.com"
                    )
                )
            }
        }
        onDispose {
            runCatching { handler?.remove() }
        }
    }

    // Keep YouTube & YouTube Music Page Visibility active so phone lock-screen doesn't auto-pause audio
    DisposableEffect(webView) {
        var visibilityHandler: ScriptHandler? = null
        if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
            runCatching {
                visibilityHandler = WebViewCompat.addDocumentStartJavaScript(
                    webView,
                    BackgroundAudioKeepAlive.buildVisibilityKeepAliveScript(),
                    setOf(
                        "https://*.youtube.com",
                        "https://youtube.com",
                        "https://m.youtube.com",
                        "https://music.youtube.com"
                    )
                )
            }
        }
        onDispose {
            runCatching { visibilityHandler?.remove() }
        }
    }

    // Only keep WebView window visibility forced VISIBLE for YouTube / YouTube Music
    LaunchedEffect(webView, state.currentUrl) {
        webView.keepAudioAliveInBackground = BackgroundAudioKeepAlive.isYouTubeOrMusicUrl(state.currentUrl)
    }

    // Configure WebView clients & SPA Google Sign-In input bridge
    DisposableEffect(webView) {
        val jsBridge = KrypticKeyboardJsBridge(
            onInputFocused = { kind, currentVal ->
                mainHandler.post {
                    val shouldAutoShow = kind == CarKeyboardFieldKind.PASSWORD && latestIsExternalDisplay
                    if (carKeyboardState.isVisible && carKeyboardState.target == CarKeyboardTarget.WEB_INPUT) {
                        carKeyboardState = carKeyboardState.copy(
                            fieldKind = kind,
                            isFieldAttached = true,
                            currentText = currentVal
                        )
                    } else if (shouldAutoShow) {
                        carKeyboardState = CarKeyboardState(
                            isVisible = true,
                            fieldKind = kind,
                            isFieldAttached = true,
                            currentText = currentVal,
                            isPasswordVisible = false,
                            target = CarKeyboardTarget.WEB_INPUT
                        )
                    }
                    // Refresh Android InputConnection so SPA Email -> Password transitions re-bind cleanly
                    if (!carKeyboardState.isVisible) {
                        requestSystemKeyboard(webView)
                    }
                }
            },
            onInputTypeChanged = { kind, currentVal ->
                mainHandler.post {
                    if (carKeyboardState.isVisible && carKeyboardState.target == CarKeyboardTarget.WEB_INPUT) {
                        carKeyboardState = carKeyboardState.copy(
                            fieldKind = kind,
                            isFieldAttached = true,
                            currentText = currentVal.ifEmpty { carKeyboardState.currentText }
                        )
                    }
                }
            },
            onSearchSubmitted = {
                mainHandler.post {
                    hideSystemKeyboard(webView)
                    keyboardController?.hide()
                    webView.clearFocus()
                    if (carKeyboardState.isVisible) {
                        carKeyboardState = CarKeyboardState()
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
                        return AdBlocker.emptyResponse(reqUrl)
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
                if (BackgroundAudioKeepAlive.isYouTubeOrMusicUrl(url)) {
                    view?.evaluateJavascript(BackgroundAudioKeepAlive.buildVisibilityKeepAliveScript(), null)
                }
            }

            override fun onPageCommitVisible(view: WebView?, url: String?) {
                super.onPageCommitVisible(view, url)
                if (view != null && pendingClearHistory.get()) {
                    view.clearHistory()
                }
                if (!url.isNullOrBlank()) {
                    onPageCommitVisible(url)
                }
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                if (view != null && !url.isNullOrBlank()) {
                    if (pendingClearHistory.compareAndSet(true, false)) {
                        view.clearHistory()
                    }
                    view.evaluateJavascript(WebInputBridge.buildInputBridgeScript(), null)
                    if (BackgroundAudioKeepAlive.isYouTubeOrMusicUrl(url)) {
                        view.evaluateJavascript(BackgroundAudioKeepAlive.buildVisibilityKeepAliveScript(), null)
                    }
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
                if (view != null && !url.isNullOrBlank() && UrlUtils.isSearchResultsUrl(url)) {
                    mainHandler.post {
                        view.evaluateJavascript(
                            "if(document.activeElement&&document.activeElement.blur){document.activeElement.blur();}",
                            null
                        )
                        hideSystemKeyboard(view)
                        keyboardController?.hide()
                        view.clearFocus()
                        if (carKeyboardState.isVisible) {
                            carKeyboardState = CarKeyboardState()
                        }
                    }
                }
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
            private var lastReportedProgress = -1
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                if (newProgress == 100 || newProgress < lastReportedProgress || newProgress - lastReportedProgress >= 8) {
                    lastReportedProgress = newProgress
                    onProgressChanged(newProgress)
                    if (view != null && (newProgress == 100 || newProgress <= 10)) {
                        onNavigationStateChanged(view.canGoBack(), view.canGoForward())
                    }
                }
            }

            override fun onReceivedTitle(view: WebView?, title: String?) {
                if (!title.isNullOrBlank()) {
                    onTitleReceived(title)
                }
            }

            override fun onPermissionRequest(request: PermissionRequest?) {
                if (request == null) return
                val origin = request.origin
                val isHttps = origin?.scheme.equals("https", ignoreCase = true)
                val drmResources = request.resources.filter {
                    it == PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID
                }.toTypedArray()
                if (isHttps && drmResources.isNotEmpty()) {
                    request.grant(drmResources)
                } else {
                    request.deny()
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
                showNativeAspectPicker = false
                customVideoView = null
                customViewCallback?.onCustomViewHidden()
                customViewCallback = null
                webView.evaluateJavascript(UrlUtils.buildClearAspectScript(), null)
                onNativeFullscreenChanged(false)
            }
        }

        // Apply smart per-site User-Agent BEFORE loading the initial target URL directly
        webView.settings.userAgentString = if (state.isDesktopMode) {
            UrlUtils.DESKTOP_USER_AGENT
        } else {
            UrlUtils.MOBILE_USER_AGENT
        }
        if (webView.url == null && state.currentUrl.isNotBlank()) {
            webView.loadUrl(state.currentUrl)
        }

        MediaPlaybackBridge.callback = object : MediaControlCallback {
            private fun pushRefreshedMediaState() {
                pollMediaState(webView) { media ->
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
                    webView.evaluateJavascript(UrlUtils.buildPlayScript()) { pushRefreshedMediaState() }
                }
            }

            override fun onPauseFromNotification() {
                mainHandler.post {
                    webView.evaluateJavascript(UrlUtils.buildPauseScript()) { pushRefreshedMediaState() }
                }
            }

            override fun onSkipNextFromNotification() {
                mainHandler.post {
                    webView.evaluateJavascript(UrlUtils.buildSkipNextScript()) {
                        mainHandler.postDelayed({ pushRefreshedMediaState() }, 750L)
                    }
                }
            }

            override fun onSkipPreviousFromNotification() {
                mainHandler.post {
                    webView.evaluateJavascript(UrlUtils.buildSkipPreviousScript()) {
                        mainHandler.postDelayed({ pushRefreshedMediaState() }, 750L)
                    }
                }
            }

            override fun onSeekToFromNotification(positionMs: Long) {
                mainHandler.post {
                    webView.evaluateJavascript(UrlUtils.buildSeekToScript(positionMs / 1000.0)) {
                        pushRefreshedMediaState()
                    }
                }
            }

            override fun onStopFromNotification() {
                mainHandler.post {
                    webView.evaluateJavascript(
                        "(function(){document.querySelectorAll('video,audio').forEach(function(m){try{m.pause();}catch(e){}});})();",
                        null
                    )
                }
            }
        }

        onDispose {
            handoffCoordinator?.clearForDisplay(displayId)
            MediaPlaybackBridge.callback = null
            MediaPlaybackBridge.stop(context)
            // Do NOT destroy WebView on minor recomposition; clean up only when truly leaving composition
            webView.removeJavascriptInterface(WebInputBridge.JS_INTERFACE_NAME)
            webView.webViewClient = WebViewClient()
            webView.webChromeClient = null
            customViewCallback?.onCustomViewHidden()
            customVideoView = null
            webView.keepAudioAliveInBackground = false
            webView.onPause()
            webView.stopLoading()
            webView.loadUrl("about:blank")
            webView.clearHistory()
            webView.destroy()
        }
    }

    // Listen to ViewModel browser commands
    LaunchedEffect(webView, commands) {
        commands.collect { command ->
            when (command) {
                is BrowserCommand.LoadUrl -> {
                    if (command.url.isNotBlank() && webView.url != command.url) {
                        if (command.clearHistory) {
                            pendingClearHistory.set(true)
                        }
                        webView.stopLoading()
                        webView.loadUrl(command.url)
                    }
                }
                BrowserCommand.GoBack -> if (webView.canGoBack()) webView.goBack()
                BrowserCommand.GoForward -> if (webView.canGoForward()) webView.goForward()
                BrowserCommand.Reload -> webView.reload()
                BrowserCommand.Stop -> webView.stopLoading()
                is BrowserCommand.SetDesktopMode -> {
                    webView.settings.useWideViewPort = command.enabled
                    webView.settings.loadWithOverviewMode = command.enabled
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
                delay(750L)
            }
        }
    }

    // Publish current tab URL to handoff coordinator so car display can pull non-media pages too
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
    LaunchedEffect(webView, handoffCoordinator, displayId) {
        handoffCoordinator?.pauseSourceDisplayId?.collect { sourceId ->
            if (sourceId == displayId) {
                webView.evaluateJavascript(
                    "(function(){document.querySelectorAll('video,audio').forEach(function(m){try{m.pause();}catch(e){}});})();",
                    null
                )
                MediaPlaybackBridge.stop(context)
            }
        }
    }

    // Auto-seek and optionally resume playback once a handed-off video finishes initializing
    LaunchedEffect(webView, pendingHandoffSeek) {
        val pending = pendingHandoffSeek ?: return@LaunchedEffect
        val (targetSec, autoPlay) = pending
        var applied = false
        repeat(30) {
            if (applied) return@repeat
            pollMediaState(webView) { media ->
                if (media.hasActiveVideo && !applied) {
                    applied = true
                    if (targetSec >= 3.0) {
                        webView.evaluateJavascript(UrlUtils.buildSeekToScript(targetSec), null)
                    }
                    if (autoPlay) {
                        webView.evaluateJavascript(UrlUtils.buildPlayScript(), null)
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

    // Keep foreground MediaSession notification synced with cover art, seek bar, & controls without Binder/Intent spam
    LaunchedEffect(webView, state.currentUrl) {
        if (!BackgroundAudioKeepAlive.isYouTubeOrMusicUrl(state.currentUrl)) {
            MediaPlaybackBridge.stop(context)
            return@LaunchedEffect
        }
        var lastIntentKey = ""
        var lastIntentSentAtMs = 0L
        var lastIntentPosMs = -1L
        while (true) {
            pollMediaState(webView) { media ->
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

    // Auto-collapse native fullscreen floating pill after a short idle window (paused while picker is open)
    LaunchedEffect(customVideoView, showFullscreenPill, showNativeAspectPicker, state.videoAspectMode) {
        if (customVideoView != null && showFullscreenPill && !showNativeAspectPicker) {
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
            customVideoView != null -> {
                showNativeAspectPicker = false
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
            !pendingClearHistory.get() && canGoBackWithinSameSite(webView) -> {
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
            // Always-visible slim browser top bar while browsing (never overlaps YouTube logo/menu!)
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
                                if (!pendingClearHistory.get() && canGoBackWithinSameSite(webView)) {
                                    webView.goBack()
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

            // Thin accent progress indicator during page loads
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

            // Short dismissible hint only if a streaming site is somehow in Mobile view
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

            // WebView viewport safely padded inside system bars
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

                // Opaque site-switch curtain so stale YouTube frames never bleed behind a newly tapped site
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
                onSelectAspectMode = onSelectVideoAspectMode,
                onToggleAdShield = onToggleAdShield,
                onExit = onToggleExpandVideo
            )
        }

        // Expandable single-row address bar & tools popover (opened from slim bar URL pill or Menu icon)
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
            onBack = { webView.goBack() },
            onForward = { webView.goForward() },
            onReloadOrStop = {
                if (state.isLoading) webView.stopLoading() else webView.reload()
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
                    webView.evaluateJavascript(WebInputBridge.buildInputBridgeScript(), null)
                    inspectAndBindWebInput(webView) { attached, kind, value ->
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

                // Dismiss picker when tapping anywhere outside the popup on the fullscreen video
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

                // Unobstructed middle-right edge pill (CenterEnd) — completely clear of YouTube's
                // top-right Settings/quality gear, top-left title, and bottom scrub bar.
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
                onRescanField = {
                    inspectAndBindWebInput(webView) { attached, kind, value ->
                        carKeyboardState = carKeyboardState.copy(
                            isFieldAttached = attached,
                            fieldKind = kind,
                            currentText = if (attached) value else carKeyboardState.currentText
                        )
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

private fun inspectAndBindWebInput(
    webView: WebView,
    onResult: (attached: Boolean, kind: CarKeyboardFieldKind, value: String) -> Unit
) {
    webView.evaluateJavascript(WebInputBridge.buildInspectAndBindActiveScript()) { raw ->
        if (raw.isNullOrBlank() || raw == "null") {
            onResult(false, CarKeyboardFieldKind.TEXT, "")
            return@evaluateJavascript
        }
        val parsed = runCatching {
            val unwrapped = when (val token = JSONTokener(raw).nextValue()) {
                is String -> JSONObject(token)
                is JSONObject -> token
                else -> null
            }
            if (unwrapped != null) {
                Triple(
                    unwrapped.optBoolean("attached", false),
                    CarKeyboardFieldKind.fromRaw(unwrapped.optString("kind", "text")),
                    unwrapped.optString("value", "")
                )
            } else {
                null
            }
        }.getOrNull()
        if (parsed != null) {
            onResult(parsed.first, parsed.second, parsed.third)
        } else {
            onResult(false, CarKeyboardFieldKind.TEXT, "")
        }
    }
}

private fun requestSystemKeyboard(webView: WebView) {
    webView.post {
        webView.isFocusable = true
        webView.isFocusableInTouchMode = true
        webView.requestFocus(View.FOCUS_DOWN)
        val imm = webView.context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.restartInput(webView)
        imm?.showSoftInput(webView, InputMethodManager.SHOW_IMPLICIT)
    }
    webView.postDelayed({
        webView.requestFocus(View.FOCUS_DOWN)
        val imm = webView.context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.restartInput(webView)
        imm?.showSoftInput(webView, InputMethodManager.SHOW_IMPLICIT)
    }, 180L)
}

private fun canGoBackWithinSameSite(webView: WebView): Boolean {
    if (!webView.canGoBack()) return false
    val list = webView.copyBackForwardList()
    val prevIndex = list.currentIndex - 1
    if (prevIndex < 0) return false
    val currentUrl = webView.url ?: list.currentItem?.url.orEmpty()
    val prevUrl = list.getItemAtIndex(prevIndex)?.url.orEmpty()
    if (currentUrl.isBlank() || prevUrl.isBlank()) return false
    val currentHost = UrlUtils.extractHost(currentUrl)
    val prevHost = UrlUtils.extractHost(prevUrl)
    return currentHost.equals(prevHost, ignoreCase = true) ||
        currentHost.endsWith(".$prevHost", ignoreCase = true) ||
        prevHost.endsWith(".$currentHost", ignoreCase = true)
}

private fun hideSystemKeyboard(webView: WebView) {
    val imm = webView.context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
    imm?.hideSoftInputFromWindow(webView.windowToken, 0)
    webView.postDelayed({
        imm?.hideSoftInputFromWindow(webView.windowToken, 0)
    }, 80L)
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
                    videoTitle = unwrapped.optString("title", ""),
                    videoArtist = unwrapped.optString("artist", ""),
                    videoAlbum = unwrapped.optString("album", ""),
                    artworkUrl = unwrapped.optString("artworkUrl", "")
                )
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

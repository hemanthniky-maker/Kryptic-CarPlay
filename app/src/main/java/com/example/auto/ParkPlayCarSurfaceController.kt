package com.example.auto

import android.annotation.SuppressLint
import android.app.Presentation
import android.graphics.Bitmap
import android.graphics.Color
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.car.app.AppManager
import androidx.car.app.CarContext
import androidx.car.app.SurfaceCallback
import androidx.car.app.SurfaceContainer
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import com.example.ParkPlayApp
import com.example.util.AdBlocker
import com.example.util.UrlUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/**
 * Projects a hardware-accelerated, ad-shielded WebView directly onto the Android Auto
 * NavigationTemplate surface via VirtualDisplay + Presentation, forwarding touch clicks
 * and scrolls from the car head unit screen.
 */
class ParkPlayCarSurfaceController(
    private val carContext: CarContext,
    private val lifecycle: Lifecycle
) : SurfaceCallback, DefaultLifecycleObserver {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var virtualDisplay: VirtualDisplay? = null
    private var presentation: Presentation? = null
    private var rootContainer: FrameLayout? = null
    private var webView: WebView? = null
    private var customVideoView: View? = null
    private var customViewCallback: WebChromeClient.CustomViewCallback? = null

    private var currentUrl: String = UrlUtils.YOUTUBE_MOBILE_URL
    private var isDesktopMode: Boolean = false
    private val adShieldEnabled = AtomicBoolean(true)
    private val blockRedirects = AtomicBoolean(true)
    private val blockedCount = AtomicInteger(0)

    var onStateChanged: (() -> Unit)? = null

    val isAdShieldOn: Boolean get() = adShieldEnabled.get()
    val blockedAds: Int get() = blockedCount.get()
    val isDesktop: Boolean get() = isDesktopMode

    init {
        lifecycle.addObserver(this)
    }

    override fun onCreate(owner: LifecycleOwner) {
        carContext.getCarService(AppManager::class.java).setSurfaceCallback(this)
        val app = carContext.applicationContext as? ParkPlayApp
        if (app != null) {
            scope.launch {
                val settings = app.container.settingsRepository.settings.first()
                adShieldEnabled.set(settings.adBlockerEnabled)
                blockRedirects.set(settings.blockExternalRedirects)
                isDesktopMode = settings.desktopModeDefault
                if (settings.lastUrl.isNotBlank()) {
                    currentUrl = settings.lastUrl
                }
                webView?.let { wv ->
                    wv.settings.userAgentString = if (isDesktopMode) {
                        UrlUtils.DESKTOP_USER_AGENT
                    } else {
                        UrlUtils.MOBILE_USER_AGENT
                    }
                    if (wv.url == null) {
                        wv.loadUrl(currentUrl)
                    }
                }
                onStateChanged?.invoke()
            }
        }
    }

    override fun onResume(owner: LifecycleOwner) {
        mainHandler.post { webView?.onResume() }
    }

    override fun onPause(owner: LifecycleOwner) {
        mainHandler.post { webView?.onPause() }
    }

    override fun onDestroy(owner: LifecycleOwner) {
        scope.cancel()
        tearDownSurface()
        lifecycle.removeObserver(this)
    }

    override fun onSurfaceAvailable(surfaceContainer: SurfaceContainer) {
        mainHandler.post {
            val surface = surfaceContainer.surface ?: return@post
            val width = surfaceContainer.width.coerceAtLeast(1)
            val height = surfaceContainer.height.coerceAtLeast(1)
            val dpi = surfaceContainer.dpi.coerceAtLeast(120)

            tearDownSurface()

            val displayManager = carContext.getSystemService(DisplayManager::class.java) ?: return@post
            val vDisplay = displayManager.createVirtualDisplay(
                "ParkPlayCarDisplay",
                width,
                height,
                dpi,
                surface,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY
            )
            virtualDisplay = vDisplay

            val container = FrameLayout(carContext).apply {
                setBackgroundColor(Color.parseColor("#0E1116"))
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            }
            rootContainer = container

            val wv = createCarWebView(container)
            webView = wv
            container.addView(
                wv,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            )

            presentation = Presentation(carContext, vDisplay.display).apply {
                setContentView(container)
                show()
            }

            wv.loadUrl(currentUrl)
        }
    }

    override fun onSurfaceDestroyed(surfaceContainer: SurfaceContainer) {
        mainHandler.post { tearDownSurface() }
    }

    override fun onClick(x: Float, y: Float) {
        mainHandler.post {
            val target: View = customVideoView ?: webView ?: return@post
            val downTime = SystemClock.uptimeMillis()
            val downEvent = MotionEvent.obtain(downTime, downTime, MotionEvent.ACTION_DOWN, x, y, 0)
            val upEvent = MotionEvent.obtain(downTime, downTime + 45L, MotionEvent.ACTION_UP, x, y, 0)
            target.dispatchTouchEvent(downEvent)
            target.dispatchTouchEvent(upEvent)
            downEvent.recycle()
            upEvent.recycle()
        }
    }

    override fun onScroll(distanceX: Float, distanceY: Float) {
        mainHandler.post {
            val wv = webView ?: return@post
            wv.scrollBy(distanceX.toInt(), distanceY.toInt())
        }
    }

    override fun onScale(focusX: Float, focusY: Float, scaleFactor: Float) {
        mainHandler.post {
            val wv = webView ?: return@post
            if (scaleFactor > 1.05f) {
                wv.zoomIn()
            } else if (scaleFactor < 0.95f) {
                wv.zoomOut()
            }
        }
    }

    fun onConfigurationUpdated() {
        mainHandler.post {
            if (adShieldEnabled.get()) {
                webView?.evaluateJavascript(AdBlocker.buildCosmeticAndSkipScript(), null)
            }
        }
    }

    fun loadUrl(rawInput: String) {
        val resolved = UrlUtils.resolveInput(rawInput, com.example.data.SearchEngine.YOUTUBE)
        val adapted = UrlUtils.adaptUrlForDesktopMode(resolved, isDesktopMode)
        currentUrl = adapted
        mainHandler.post {
            exitNativeFullscreenIfNeeded()
            webView?.loadUrl(adapted)
        }
    }

    fun goBack() {
        mainHandler.post {
            when {
                customVideoView != null -> exitNativeFullscreenIfNeeded()
                webView?.canGoBack() == true -> webView?.goBack()
                else -> webView?.loadUrl(UrlUtils.YOUTUBE_MOBILE_URL)
            }
        }
    }

    fun reload() {
        mainHandler.post { webView?.reload() }
    }

    fun toggleAdShield() {
        val next = !adShieldEnabled.get()
        adShieldEnabled.set(next)
        val app = carContext.applicationContext as? ParkPlayApp
        if (app != null) {
            scope.launch { app.container.settingsRepository.setAdBlockerEnabled(next) }
        }
        mainHandler.post {
            if (!next) {
                webView?.evaluateJavascript(AdBlocker.buildRemoveShieldCssScript(), null)
            }
            webView?.reload()
        }
        onStateChanged?.invoke()
    }

    fun toggleDesktopMode() {
        isDesktopMode = !isDesktopMode
        currentUrl = UrlUtils.adaptUrlForDesktopMode(currentUrl, isDesktopMode)
        val app = carContext.applicationContext as? ParkPlayApp
        if (app != null) {
            scope.launch { app.container.settingsRepository.setDesktopModeDefault(isDesktopMode) }
        }
        mainHandler.post {
            webView?.settings?.userAgentString = if (isDesktopMode) {
                UrlUtils.DESKTOP_USER_AGENT
            } else {
                UrlUtils.MOBILE_USER_AGENT
            }
            webView?.loadUrl(currentUrl)
        }
        onStateChanged?.invoke()
    }

    fun toggleExpandVideo() {
        mainHandler.post {
            webView?.evaluateJavascript(UrlUtils.buildExpandVideoScript(objectFitCover = false), null)
        }
    }

    private fun exitNativeFullscreenIfNeeded() {
        val video = customVideoView ?: return
        rootContainer?.removeView(video)
        customVideoView = null
        customViewCallback?.onCustomViewHidden()
        customViewCallback = null
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun createCarWebView(container: FrameLayout): WebView {
        return WebView(carContext).apply {
            setBackgroundColor(Color.parseColor("#0E1116"))
            isFocusable = true
            isFocusableInTouchMode = true

            settings.apply {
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
                userAgentString = if (isDesktopMode) {
                    UrlUtils.DESKTOP_USER_AGENT
                } else {
                    UrlUtils.MOBILE_USER_AGENT
                }
            }

            val ref = this
            CookieManager.getInstance().apply {
                setAcceptCookie(true)
                setAcceptThirdPartyCookies(ref, true)
            }

            webViewClient = object : WebViewClient() {
                override fun shouldInterceptRequest(
                    view: WebView?,
                    request: WebResourceRequest?
                ): WebResourceResponse? {
                    if (adShieldEnabled.get()) {
                        val reqUrl = request?.url?.toString()
                        if (!reqUrl.isNullOrBlank() && !request.isForMainFrame && AdBlocker.shouldBlock(reqUrl)) {
                            blockedCount.incrementAndGet()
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
                        return blockRedirects.get()
                    }
                    return false
                }

                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                    super.onPageStarted(view, url, favicon)
                    if (!url.isNullOrBlank()) currentUrl = url
                    if (adShieldEnabled.get()) {
                        view?.evaluateJavascript(AdBlocker.buildCosmeticAndSkipScript(), null)
                    }
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    if (view != null && !url.isNullOrBlank()) {
                        currentUrl = url
                        if (adShieldEnabled.get()) {
                            view.evaluateJavascript(AdBlocker.buildCosmeticAndSkipScript(), null)
                        }
                        val app = carContext.applicationContext as? ParkPlayApp
                        if (app != null) {
                            val title = view.title?.ifBlank { UrlUtils.extractHost(url) } ?: url
                            scope.launch {
                                app.container.settingsRepository.setLastUrl(url)
                                app.container.repository.recordHistory(title, url)
                            }
                        }
                    }
                }
            }

            webChromeClient = object : WebChromeClient() {
                override fun onCreateWindow(
                    view: WebView?,
                    isDialog: Boolean,
                    isUserGesture: Boolean,
                    resultMsg: Message?
                ): Boolean {
                    if (!isUserGesture) return false
                    val target = view?.hitTestResult?.extra
                    if (!target.isNullOrBlank() && UrlUtils.isAllowedWebScheme(target)) {
                        view.loadUrl(target)
                    }
                    return false
                }

                override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                    if (view == null || customVideoView != null) {
                        callback?.onCustomViewHidden()
                        return
                    }
                    customVideoView = view
                    customViewCallback = callback
                    container.addView(
                        view,
                        FrameLayout.LayoutParams(
                            FrameLayout.LayoutParams.MATCH_PARENT,
                            FrameLayout.LayoutParams.MATCH_PARENT
                        )
                    )
                }

                override fun onHideCustomView() {
                    exitNativeFullscreenIfNeeded()
                }
            }
        }
    }

    private fun tearDownSurface() {
        exitNativeFullscreenIfNeeded()
        webView?.stopLoading()
        webView?.destroy()
        webView = null
        presentation?.dismiss()
        presentation = null
        virtualDisplay?.release()
        virtualDisplay = null
        rootContainer = null
    }
}

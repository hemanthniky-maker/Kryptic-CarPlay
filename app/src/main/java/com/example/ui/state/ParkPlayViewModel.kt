package com.example.ui.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.AppSettings
import com.example.data.BookmarkCategory
import com.example.data.BookmarkEntity
import com.example.data.HistoryEntity
import com.example.data.ParkPlayRepository
import com.example.data.SearchEngine
import com.example.data.SettingsRepository
import com.example.data.SubtitleBackgroundStyle
import com.example.data.SubtitleTextColor
import com.example.data.VideoDecoderMode
import com.example.util.UrlUtils
import com.example.util.VideoAspectMode
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

sealed interface BrowserCommand {
    data class LoadUrl(val url: String, val clearHistory: Boolean = false) : BrowserCommand
    data object GoBack : BrowserCommand
    data object GoForward : BrowserCommand
    data object Reload : BrowserCommand
    data object Stop : BrowserCommand
    data class SetDesktopMode(val enabled: Boolean) : BrowserCommand
    data class ToggleExpandVideo(val aspectMode: VideoAspectMode) : BrowserCommand
    data class SetVideoAspectMode(val aspectMode: VideoAspectMode) : BrowserCommand
    data object PlayPauseVideo : BrowserCommand
    data class SeekTo(val seconds: Double) : BrowserCommand
    data class SkipBy(val deltaSec: Double) : BrowserCommand
    data object ToggleMute : BrowserCommand
    data class SetPlaybackRate(val rate: Float) : BrowserCommand
    data object ClearCache : BrowserCommand
    data object ClearCookies : BrowserCommand
}

data class VideoPlayerState(
    val isPlaying: Boolean = false,
    val currentTimeSec: Double = 0.0,
    val durationSec: Double = 0.0,
    val isMuted: Boolean = false,
    val playbackRate: Float = 1.0f,
    val videoWidth: Int = 0,
    val videoHeight: Int = 0,
    val videoTitle: String = "",
    val videoArtist: String = "",
    val videoAlbum: String = "",
    val artworkUrl: String = "",
    val hasActiveVideo: Boolean = false
)

data class BrowserUiState(
    val currentUrl: String = "",
    val pageTitle: String = "",
    val progress: Int = 0,
    val isLoading: Boolean = false,
    val isSwitchingSite: Boolean = false,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val isDesktopMode: Boolean = false,
    val isNativeFullscreen: Boolean = false,
    val isCinemaExpanded: Boolean = false,
    val videoAspectMode: VideoAspectMode = VideoAspectMode.FIT,
    val videoPlayerState: VideoPlayerState = VideoPlayerState(),
    val isToolbarCollapsed: Boolean = false,
    val blockedAdsCount: Int = 0,
    val errorMessage: String? = null,
    val hasStartedSession: Boolean = false
)

enum class AppDestination(val route: String) {
    HOME("home"),
    BROWSER("browser"),
    VIDEOS("videos"),
    SETTINGS("settings")
}

class ParkPlayViewModel(
    private val repository: ParkPlayRepository,
    private val settingsRepository: SettingsRepository,
    private val isYouTubeSignedIn: () -> Boolean = { false }
) : ViewModel() {

    val bookmarks: StateFlow<List<BookmarkEntity>> = repository.bookmarks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val history: StateFlow<List<HistoryEntity>> = repository.history
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val settings: StateFlow<AppSettings> = settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    private val _browserState = MutableStateFlow(BrowserUiState())
    val browserState: StateFlow<BrowserUiState> = _browserState.asStateFlow()

    private val _currentDestination = MutableStateFlow(AppDestination.HOME)
    val currentDestination: StateFlow<AppDestination> = _currentDestination.asStateFlow()

    private val _showSafetyDialog = MutableStateFlow(false)
    val showSafetyDialog: StateFlow<Boolean> = _showSafetyDialog.asStateFlow()

    private val _isLandscapeLocked = MutableStateFlow(false)
    val isLandscapeLocked: StateFlow<Boolean> = _isLandscapeLocked.asStateFlow()

    private val _browserCommands = MutableSharedFlow<BrowserCommand>(extraBufferCapacity = 16)
    val browserCommands: SharedFlow<BrowserCommand> = _browserCommands.asSharedFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private val pendingBlockedAdsCount = AtomicInteger(0)
    private val lastBlockedAdsFlushMs = AtomicLong(0L)

    private val _pendingHandoffSeek = MutableStateFlow<Pair<Double, Boolean>?>(null)
    val pendingHandoffSeek: StateFlow<Pair<Double, Boolean>?> = _pendingHandoffSeek.asStateFlow()

    init {
        viewModelScope.launch {
            repository.seedDefaultsIfEmpty()
            val currentSettings = settingsRepository.settings.first()
            _browserState.update { state ->
                state.copy(
                    isDesktopMode = currentSettings.desktopModeDefault
                )
            }
            if (!currentSettings.safetyAcknowledged) {
                _showSafetyDialog.value = true
            }
        }
    }

    fun navigateTo(destination: AppDestination) {
        if (destination == AppDestination.HOME && _browserState.value.hasStartedSession) {
            closeBrowserTabSession()
        }
        _currentDestination.value = destination
    }

    private fun closeBrowserTabSession() {
        _pendingHandoffSeek.value = null
        val currentAspect = _browserState.value.videoAspectMode
        val defaultDesktop = settings.value.desktopModeDefault
        _browserState.value = BrowserUiState(
            isDesktopMode = defaultDesktop,
            videoAspectMode = currentAspect,
            hasStartedSession = false
        )
    }

    fun openHandoffUrl(url: String, seekSec: Double, autoPlay: Boolean) {
        if (seekSec >= 3.0 || autoPlay) {
            _pendingHandoffSeek.value = seekSec.coerceAtLeast(0.0) to autoPlay
        }
        openUrlInBrowser(url)
    }

    fun consumePendingHandoffSeek() {
        _pendingHandoffSeek.value = null
    }

    fun openUrlInBrowser(rawInput: String) {
        val currentSettings = settings.value
        val resolved = UrlUtils.resolveInput(rawInput, currentSettings.searchEngine)
        if (resolved.isBlank()) return
        val baseHost = UrlUtils.extractHost(resolved).lowercase()
        val smartDesktop = when {
            currentSettings.desktopHosts.contains(baseHost) -> true
            currentSettings.mobileHosts.contains(baseHost) -> false
            else -> UrlUtils.smartDesktopModeForUrl(resolved, currentSettings.desktopModeDefault)
        }
        val adapted = UrlUtils.adaptUrlForDesktopMode(resolved, smartDesktop)
        val previousHost = _browserState.value.currentUrl.takeIf { it.isNotBlank() }?.let { UrlUtils.extractHost(it) }
        val nextHost = UrlUtils.extractHost(adapted)
        val switchingSite = previousHost == null || !previousHost.equals(nextHost, ignoreCase = true)
        val sameUrlAlreadyLoaded = _browserState.value.hasStartedSession &&
            UrlUtils.normalizeForComparison(_browserState.value.currentUrl) == UrlUtils.normalizeForComparison(adapted)
        _browserState.update {
            it.copy(
                currentUrl = adapted,
                pageTitle = nextHost,
                isDesktopMode = smartDesktop,
                errorMessage = null,
                isLoading = !sameUrlAlreadyLoaded,
                isSwitchingSite = switchingSite && !sameUrlAlreadyLoaded,
                progress = if (sameUrlAlreadyLoaded) 100 else 10,
                isToolbarCollapsed = false,
                isCinemaExpanded = false,
                hasStartedSession = true
            )
        }
        if (switchingSite && _browserState.value.hasStartedSession) {
            _browserCommands.tryEmit(BrowserCommand.Stop)
        }
        _browserCommands.tryEmit(BrowserCommand.SetDesktopMode(smartDesktop))
        if (!sameUrlAlreadyLoaded) {
            _browserCommands.tryEmit(BrowserCommand.LoadUrl(adapted, clearHistory = switchingSite))
        }
        _currentDestination.value = AppDestination.BROWSER
    }

    fun resumeLastOrLaunchYouTube() {
        if (_browserState.value.hasStartedSession && _browserState.value.currentUrl.isNotBlank()) {
            _browserState.update { it.copy(isToolbarCollapsed = false) }
            _currentDestination.value = AppDestination.BROWSER
            return
        }
        val last = settings.value.lastUrl
        if (last.isNotBlank()) {
            openUrlInBrowser(last)
        }
    }

    fun sendBrowserCommand(command: BrowserCommand) {
        _browserCommands.tryEmit(command)
    }

    fun toggleDesktopMode() {
        val nextDesktop = !_browserState.value.isDesktopMode
        val currentUrl = _browserState.value.currentUrl
        val adaptedUrl = UrlUtils.adaptUrlForDesktopMode(currentUrl, nextDesktop)
        _browserState.update {
            it.copy(
                isDesktopMode = nextDesktop,
                currentUrl = adaptedUrl,
                isCinemaExpanded = false,
                errorMessage = null
            )
        }
        val host = currentUrl.takeIf { it.isNotBlank() }?.let { UrlUtils.extractHost(it).lowercase() }
        if (!host.isNullOrBlank()) {
            viewModelScope.launch {
                settingsRepository.setSiteDesktopMode(host, nextDesktop)
            }
        }
        _browserCommands.tryEmit(BrowserCommand.SetDesktopMode(nextDesktop))
        _browserCommands.tryEmit(BrowserCommand.LoadUrl(adaptedUrl))
    }

    fun toggleExpandVideo() {
        _browserCommands.tryEmit(BrowserCommand.ToggleExpandVideo(_browserState.value.videoAspectMode))
    }

    fun onCinemaModeResult(expanded: Boolean) {
        _browserState.update {
            it.copy(
                isCinemaExpanded = expanded,
                isToolbarCollapsed = expanded
            )
        }
        if (expanded && settings.value.autoLandscapeFullscreen) {
            _isLandscapeLocked.value = true
        } else if (!expanded && !_browserState.value.isNativeFullscreen) {
            _isLandscapeLocked.value = false
        }
    }

    fun setVideoAspectMode(mode: VideoAspectMode) {
        _browserState.update { it.copy(videoAspectMode = mode) }
        _browserCommands.tryEmit(BrowserCommand.SetVideoAspectMode(mode))
    }

    fun toggleVideoFillMode() {
        setVideoAspectMode(_browserState.value.videoAspectMode.next())
    }

    fun onVideoPlayerStateUpdated(newState: VideoPlayerState) {
        _browserState.update { it.copy(videoPlayerState = newState) }
    }

    fun playPauseVideo() {
        _browserState.update {
            it.copy(
                videoPlayerState = it.videoPlayerState.copy(
                    isPlaying = !it.videoPlayerState.isPlaying
                )
            )
        }
        _browserCommands.tryEmit(BrowserCommand.PlayPauseVideo)
    }

    fun seekVideoTo(seconds: Double) {
        val duration = _browserState.value.videoPlayerState.durationSec
        val clamped = if (duration > 0.0) seconds.coerceIn(0.0, duration) else seconds.coerceAtLeast(0.0)
        _browserState.update {
            it.copy(
                videoPlayerState = it.videoPlayerState.copy(currentTimeSec = clamped)
            )
        }
        _browserCommands.tryEmit(BrowserCommand.SeekTo(clamped))
    }

    fun skipVideoBy(deltaSec: Double) {
        val current = _browserState.value.videoPlayerState
        val target = (current.currentTimeSec + deltaSec).let {
            if (current.durationSec > 0.0) it.coerceIn(0.0, current.durationSec) else it.coerceAtLeast(0.0)
        }
        _browserState.update {
            it.copy(
                videoPlayerState = it.videoPlayerState.copy(currentTimeSec = target)
            )
        }
        _browserCommands.tryEmit(BrowserCommand.SkipBy(deltaSec))
    }

    fun toggleVideoMute() {
        _browserState.update {
            it.copy(
                videoPlayerState = it.videoPlayerState.copy(
                    isMuted = !it.videoPlayerState.isMuted
                )
            )
        }
        _browserCommands.tryEmit(BrowserCommand.ToggleMute)
    }

    fun cycleVideoPlaybackRate() {
        val currentRate = _browserState.value.videoPlayerState.playbackRate
        val nextRate = when {
            currentRate < 1.15f -> 1.25f
            currentRate < 1.4f -> 1.5f
            currentRate < 1.8f -> 2.0f
            else -> 1.0f
        }
        _browserState.update {
            it.copy(
                videoPlayerState = it.videoPlayerState.copy(playbackRate = nextRate)
            )
        }
        _browserCommands.tryEmit(BrowserCommand.SetPlaybackRate(nextRate))
    }

    fun setToolbarCollapsed(collapsed: Boolean) {
        _browserState.update { it.copy(isToolbarCollapsed = collapsed) }
    }

    fun toggleLandscapeLock() {
        _isLandscapeLocked.update { !it }
    }

    fun onNativeFullscreenChanged(isFullscreen: Boolean) {
        _browserState.update { it.copy(isNativeFullscreen = isFullscreen) }
        if (isFullscreen && settings.value.autoLandscapeFullscreen) {
            _isLandscapeLocked.value = true
        } else if (!isFullscreen && !_browserState.value.isCinemaExpanded) {
            _isLandscapeLocked.value = false
        }
    }

    fun onPageStarted(url: String) {
        val host = UrlUtils.extractHost(url).lowercase()
        val autoDesktopForStream = UrlUtils.isDrmStreamingSite(url) &&
            !_browserState.value.isDesktopMode &&
            !settings.value.mobileHosts.contains(host)
        _browserState.update {
            it.copy(
                currentUrl = url,
                isDesktopMode = if (autoDesktopForStream) true else it.isDesktopMode,
                isLoading = true,
                errorMessage = null,
                hasStartedSession = true
            )
        }
        if (autoDesktopForStream) {
            _browserCommands.tryEmit(BrowserCommand.SetDesktopMode(true))
            _browserCommands.tryEmit(BrowserCommand.Reload)
        }
    }

    fun onProgressChanged(progress: Int) {
        _browserState.update { it.copy(progress = progress, isLoading = progress in 1..99) }
    }

    fun onNavigationStateChanged(canGoBack: Boolean, canGoForward: Boolean) {
        _browserState.update { it.copy(canGoBack = canGoBack, canGoForward = canGoForward) }
    }

    fun onPageCommitVisible(url: String) {
        val committedHost = UrlUtils.extractHost(url)
        val targetHost = _browserState.value.currentUrl.takeIf { it.isNotBlank() }?.let { UrlUtils.extractHost(it) }
        val matchesTarget = targetHost == null ||
            committedHost.equals(targetHost, ignoreCase = true) ||
            committedHost.endsWith(".$targetHost", ignoreCase = true) ||
            targetHost.endsWith(".$committedHost", ignoreCase = true)
        if (matchesTarget) {
            _browserState.update { it.copy(isSwitchingSite = false) }
        }
    }

    fun onPageFinished(title: String, url: String, canGoBack: Boolean, canGoForward: Boolean) {
        val cleanTitle = title.ifBlank { UrlUtils.extractHost(url) }
        val pendingAds = pendingBlockedAdsCount.getAndSet(0)
        _browserState.update {
            it.copy(
                currentUrl = url,
                pageTitle = cleanTitle,
                isLoading = false,
                isSwitchingSite = false,
                progress = 100,
                canGoBack = canGoBack,
                canGoForward = canGoForward,
                blockedAdsCount = it.blockedAdsCount + pendingAds,
                errorMessage = null
            )
        }
        viewModelScope.launch {
            settingsRepository.setLastUrl(url)
            repository.recordHistory(cleanTitle, url)
        }
    }

    fun onTitleReceived(title: String) {
        if (title.isNotBlank()) {
            _browserState.update { it.copy(pageTitle = title) }
        }
    }

    fun onPageError(description: String?) {
        _browserState.update {
            it.copy(
                isLoading = false,
                isSwitchingSite = false,
                errorMessage = description ?: "Could not connect to the page."
            )
        }
    }

    fun onRedirectBlocked(message: String) {
        _messages.tryEmit(message)
    }

    fun showToastMessage(message: String) {
        _messages.tryEmit(message)
    }

    fun isUrlBookmarked(url: String, list: List<BookmarkEntity>): Boolean {
        val normalized = UrlUtils.normalizeForComparison(url)
        return list.any { UrlUtils.normalizeForComparison(it.url) == normalized }
    }

    fun toggleBookmarkCurrentPage() {
        val state = _browserState.value
        val url = state.currentUrl
        if (url.isBlank()) return
        val normalized = UrlUtils.normalizeForComparison(url)
        val existing = bookmarks.value.firstOrNull { UrlUtils.normalizeForComparison(it.url) == normalized }
        viewModelScope.launch {
            if (existing != null) {
                repository.deleteBookmarkById(existing.id)
                _messages.tryEmit("Removed from bookmarks")
            } else {
                val category = when {
                    url.contains("music.", ignoreCase = true) -> BookmarkCategory.MUSIC.name
                    url.contains("twitch", ignoreCase = true) -> BookmarkCategory.LIVE.name
                    url.contains("ted.com", ignoreCase = true) -> BookmarkCategory.EDUCATION.name
                    url.contains("youtube", ignoreCase = true) ||
                        url.contains("vimeo", ignoreCase = true) ||
                        url.contains("dailymotion", ignoreCase = true) ||
                        url.contains("archive.org", ignoreCase = true) -> BookmarkCategory.VIDEO.name
                    else -> BookmarkCategory.WEB.name
                }
                repository.saveBookmark(
                    BookmarkEntity(
                        title = state.pageTitle.ifBlank { UrlUtils.extractHost(url) }.take(40),
                        url = url,
                        category = category,
                        isPinned = true
                    )
                )
                _messages.tryEmit("Saved to bookmarks")
            }
        }
    }

    fun saveBookmark(id: Int, title: String, rawUrl: String, category: BookmarkCategory) {
        val cleanUrl = UrlUtils.resolveInput(rawUrl, SearchEngine.GOOGLE)
        val cleanTitle = title.trim().ifBlank { UrlUtils.extractHost(cleanUrl) }
        viewModelScope.launch {
            repository.saveBookmark(
                BookmarkEntity(
                    id = id,
                    title = cleanTitle,
                    url = cleanUrl,
                    category = category.name,
                    isPinned = true
                )
            )
            _messages.tryEmit(if (id == 0) "Bookmark added" else "Bookmark updated")
        }
    }

    fun deleteBookmark(id: Int) {
        viewModelScope.launch {
            repository.deleteBookmarkById(id)
            _messages.tryEmit("Bookmark removed")
        }
    }

    fun deleteHistoryItem(id: Int) {
        viewModelScope.launch {
            repository.deleteHistoryById(id)
        }
    }

    fun clearHistory(confirmMessage: String) {
        viewModelScope.launch {
            repository.clearHistory()
            _messages.tryEmit(confirmMessage)
        }
    }

    fun acknowledgeSafetyDialog() {
        _showSafetyDialog.value = false
        viewModelScope.launch {
            settingsRepository.setSafetyAcknowledged(true)
        }
    }

    fun showSafetyNoticeAgain() {
        _showSafetyDialog.value = true
    }

    fun updateKeepScreenOn(value: Boolean) = viewModelScope.launch {
        settingsRepository.setKeepScreenOn(value)
    }

    fun updateAutoLandscape(value: Boolean) = viewModelScope.launch {
        settingsRepository.setAutoLandscapeFullscreen(value)
    }

    fun updateDesktopModeDefault(value: Boolean) = viewModelScope.launch {
        settingsRepository.setDesktopModeDefault(value)
    }

    fun updateBlockRedirects(value: Boolean) = viewModelScope.launch {
        settingsRepository.setBlockExternalRedirects(value)
    }

    fun updateAutoHideToolbar(value: Boolean) = viewModelScope.launch {
        settingsRepository.setAutoHideToolbar(value)
    }

    fun updateAdBlockerEnabled(value: Boolean) = viewModelScope.launch {
        settingsRepository.setAdBlockerEnabled(value)
        com.example.browser.GeckoRuntimeHolder.setAdBlockerEnabled(value)
        _browserCommands.tryEmit(BrowserCommand.Reload)
    }

    fun toggleAdBlocker(enabledMessage: String, disabledMessage: String) {
        val nextEnabled = !settings.value.adBlockerEnabled
        viewModelScope.launch {
            settingsRepository.setAdBlockerEnabled(nextEnabled)
            com.example.browser.GeckoRuntimeHolder.setAdBlockerEnabled(nextEnabled)
            _messages.tryEmit(if (nextEnabled) enabledMessage else disabledMessage)
            _browserCommands.tryEmit(BrowserCommand.Reload)
        }
    }

    fun onAdRequestBlocked() {
        pendingBlockedAdsCount.incrementAndGet()
        val now = System.currentTimeMillis()
        val lastFlush = lastBlockedAdsFlushMs.get()
        if (now - lastFlush >= 750L && lastBlockedAdsFlushMs.compareAndSet(lastFlush, now)) {
            val flushed = pendingBlockedAdsCount.getAndSet(0)
            if (flushed > 0) {
                _browserState.update { it.copy(blockedAdsCount = it.blockedAdsCount + flushed) }
            }
        }
    }

    fun updateSearchEngine(engine: SearchEngine) = viewModelScope.launch {
        settingsRepository.setSearchEngine(engine)
    }

    fun updateDecoderMode(mode: VideoDecoderMode) = viewModelScope.launch {
        settingsRepository.setDecoderMode(mode)
    }

    fun updateSubtitleFontSizeSp(sizeSp: Float) = viewModelScope.launch {
        settingsRepository.setSubtitleFontSizeSp(sizeSp)
    }

    fun updateSubtitleTextColor(color: SubtitleTextColor) = viewModelScope.launch {
        settingsRepository.setSubtitleTextColor(color)
    }

    fun updateSubtitleBackgroundStyle(style: SubtitleBackgroundStyle) = viewModelScope.launch {
        settingsRepository.setSubtitleBackgroundStyle(style)
    }

    class Factory(
        private val repository: ParkPlayRepository,
        private val settingsRepository: SettingsRepository,
        private val isYouTubeSignedIn: () -> Boolean = { false }
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ParkPlayViewModel(repository, settingsRepository, isYouTubeSignedIn) as T
        }
    }
}

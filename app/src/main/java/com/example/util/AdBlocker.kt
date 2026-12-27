package com.example.util

import android.content.Context
import android.net.Uri
import android.webkit.WebResourceResponse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Auto-updating host blocker and Brave-inspired YouTube / YouTube Music ad-defuser for WebView.
 * Ships a fast built-in baseline and refreshes Peter Lowe + AdAway host lists into app storage
 * once every 24 hours in the background without blocking app startup or video playback.
 */
object AdBlocker {

    private const val CACHE_FILE_NAME = "adblock_hosts_v1.txt"
    private const val PREFS_NAME = "kryptic_adblock_prefs"
    private const val KEY_LAST_UPDATE_MS = "last_update_ms"
    private const val REFRESH_INTERVAL_MS = 24L * 60L * 60L * 1000L
    private const val MAX_DYNAMIC_HOSTS = 60_000

    private val FILTER_LIST_URLS = listOf(
        "https://pgl.yoyo.org/adservers/serverlist.php?hostformat=hosts&showintro=0&mimetype=plaintext",
        "https://adaway.org/hosts.txt"
    )

    private val isRefreshing = AtomicBoolean(false)

    @Volatile
    private var dynamicBlockedHosts: Set<String> = emptySet()

    private val builtInBlockedHosts = setOf(
        "doubleclick.net",
        "ad.doubleclick.net",
        "static.doubleclick.net",
        "googleads.g.doubleclick.net",
        "stats.g.doubleclick.net",
        "pubads.g.doubleclick.net",
        "cm.g.doubleclick.net",
        "googlesyndication.com",
        "pagead2.googlesyndication.com",
        "tpc.googlesyndication.com",
        "googleadservices.com",
        "adservice.google.com",
        "adservice.google.co.in",
        "googletagservices.com",
        "googletagmanager.com",
        "google-analytics.com",
        "ssl.google-analytics.com",
        "analytics.google.com",
        "2mdn.net",
        "s0.2mdn.net",
        "adnxs.com",
        "adsrvr.org",
        "advertising.com",
        "adroll.com",
        "criteo.com",
        "criteo.net",
        "outbrain.com",
        "taboola.com",
        "scorecardresearch.com",
        "zedo.com",
        "media.net",
        "moatads.com",
        "adsafeprotected.com",
        "popads.net",
        "popcash.net",
        "propellerads.com",
        "amazon-adsystem.com",
        "app-measurement.com",
        "admob.com",
        "inmobi.com",
        "unityads.unity3d.com",
        "applovin.com"
    )

    private val blockedYouTubePaths = listOf(
        "/api/stats/ads",
        "/pagead/",
        "/get_midroll_info",
        "/pcs/activeview"
    )

    /**
     * Loads cached hosts immediately and refreshes filter lists in the background if stale (>24h).
     */
    suspend fun initializeAndRefreshInBackground(context: Context) {
        val appCtx = context.applicationContext
        withContext(Dispatchers.IO) {
            loadCachedHosts(appCtx)
            val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val lastUpdate = prefs.getLong(KEY_LAST_UPDATE_MS, 0L)
            val ageMs = System.currentTimeMillis() - lastUpdate
            if (dynamicBlockedHosts.isEmpty() || ageMs > REFRESH_INTERVAL_MS) {
                refreshFilterLists(appCtx, prefs)
            }
        }
    }

    private fun loadCachedHosts(context: Context) {
        runCatching {
            val file = File(context.filesDir, CACHE_FILE_NAME)
            if (!file.exists()) return
            val parsed = HashSet<String>(minOf(MAX_DYNAMIC_HOSTS, 16_384))
            file.bufferedReader().useLines { lines ->
                for (line in lines) {
                    val host = line.trim()
                    if (host.isNotEmpty() && host.contains('.')) {
                        parsed.add(host)
                        if (parsed.size >= MAX_DYNAMIC_HOSTS) break
                    }
                }
            }
            if (parsed.isNotEmpty()) {
                dynamicBlockedHosts = parsed
            }
        }
    }

    private fun refreshFilterLists(
        context: Context,
        prefs: android.content.SharedPreferences
    ) {
        if (!isRefreshing.compareAndSet(false, true)) return
        try {
            val collected = HashSet<String>(16_384)
            for (listUrl in FILTER_LIST_URLS) {
                if (collected.size >= MAX_DYNAMIC_HOSTS) break
                fetchHostsFromUrl(listUrl, collected)
            }
            if (collected.size >= 500) {
                val targetFile = File(context.filesDir, CACHE_FILE_NAME)
                val tempFile = File(context.filesDir, "$CACHE_FILE_NAME.tmp")
                tempFile.bufferedWriter().use { writer ->
                    for (host in collected) {
                        writer.write(host)
                        writer.newLine()
                    }
                }
                if (tempFile.renameTo(targetFile)) {
                    dynamicBlockedHosts = collected
                    prefs.edit().putLong(KEY_LAST_UPDATE_MS, System.currentTimeMillis()).apply()
                } else {
                    tempFile.delete()
                }
            }
        } catch (_: Exception) {
            // Stay safely on cached / built-in hosts when offline
        } finally {
            isRefreshing.set(false)
        }
    }

    private fun fetchHostsFromUrl(listUrl: String, out: MutableSet<String>) {
        var conn: HttpURLConnection? = null
        try {
            conn = (URL(listUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8_000
                readTimeout = 12_000
                requestMethod = "GET"
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "KrypticCarPlay-Shield/1.0")
            }
            if (conn.responseCode !in 200..299) return
            conn.inputStream.bufferedReader().useLines { lines ->
                for (raw in lines) {
                    if (out.size >= MAX_DYNAMIC_HOSTS) break
                    val line = raw.substringBefore('#').trim()
                    if (line.isEmpty()) continue
                    val parts = line.split(Regex("\\s+"))
                    val candidate = when {
                        parts.size >= 2 && (parts[0] == "0.0.0.0" || parts[0] == "127.0.0.1") -> parts[1]
                        parts.size == 1 -> parts[0]
                        else -> continue
                    }.lowercase(Locale.ROOT)
                    if (isValidBlockedHost(candidate)) {
                        out.add(candidate)
                    }
                }
            }
        } catch (_: Exception) {
            // Skip unreachable list source cleanly
        } finally {
            conn?.disconnect()
        }
    }

    private fun isValidBlockedHost(host: String): Boolean {
        if (host.length < 4 || host.length > 253) return false
        if (!host.contains('.') || host == "localhost") return false
        // Never block core video/playback/CDN/auth domains
        if (host == "youtube.com" || host.endsWith(".youtube.com") ||
            host == "youtu.be" || host.endsWith(".youtu.be") ||
            host == "youtube-nocookie.com" || host.endsWith(".youtube-nocookie.com") ||
            host == "googlevideo.com" || host.endsWith(".googlevideo.com") ||
            host == "ytimg.com" || host.endsWith(".ytimg.com") ||
            host == "ggpht.com" || host.endsWith(".ggpht.com") ||
            host == "gstatic.com" || host.endsWith(".gstatic.com") ||
            host == "googleusercontent.com" || host.endsWith(".googleusercontent.com") ||
            host == "youtubei.googleapis.com" ||
            host == "jnn-pa.googleapis.com" ||
            host == "play.google.com" ||
            host == "play.googleapis.com" ||
            host == "accounts.google.com" || host == "google.com" ||
            host == "netflix.com" || host.endsWith(".netflix.com") ||
            host == "nflxvideo.net" || host.endsWith(".nflxvideo.net") ||
            host == "hotstar.com" || host.endsWith(".hotstar.com") ||
            host == "primevideo.com" || host.endsWith(".primevideo.com") ||
            host == "tv.apple.com"
        ) {
            return false
        }
        return host.all { it.isLetterOrDigit() || it == '.' || it == '-' }
    }

    fun loadedDynamicRuleCount(): Int = dynamicBlockedHosts.size

    fun shouldBlock(url: String): Boolean {
        val parsed = runCatching { Uri.parse(url) }.getOrNull() ?: return false
        val host = parsed.host?.lowercase(Locale.ROOT) ?: return false

        // Fast-path high-volume video/audio/thumbnail CDN & player integrity hosts
        if (host.endsWith(".googlevideo.com") || host == "googlevideo.com" ||
            host.endsWith(".ytimg.com") || host == "ytimg.com" ||
            host.endsWith(".googleusercontent.com") || host.endsWith(".ggpht.com") ||
            host.endsWith(".gstatic.com") || host == "gstatic.com" ||
            host == "jnn-pa.googleapis.com" || host == "youtubei.googleapis.com"
        ) {
            return false
        }

        if (isHostBlocked(host)) return true

        if (host.contains("youtube.com") || host.contains("youtu.be") || host.contains("youtube-nocookie.com")) {
            val path = parsed.path?.lowercase(Locale.ROOT) ?: ""
            if (blockedYouTubePaths.any { path.startsWith(it) }) return true
            if (host != "music.youtube.com") {
                val query = parsed.encodedQuery?.lowercase(Locale.ROOT) ?: ""
                if (query.contains("ad_type=") || query.contains("adformat=") || query.contains("&ad_break")) {
                    return true
                }
            }
        }

        val lowerPath = parsed.path?.lowercase(Locale.ROOT) ?: ""
        if (host.contains("google.") && (lowerPath.startsWith("/pagead/") || lowerPath.startsWith("/aclk"))) {
            return true
        }

        return false
    }

    private fun isHostBlocked(host: String): Boolean {
        val dynamic = dynamicBlockedHosts
        if (builtInBlockedHosts.contains(host) || dynamic.contains(host)) return true
        var dotIndex = host.indexOf('.')
        while (dotIndex != -1 && dotIndex + 1 < host.length) {
            val parent = host.substring(dotIndex + 1)
            if (builtInBlockedHosts.contains(parent) || dynamic.contains(parent)) return true
            dotIndex = host.indexOf('.', dotIndex + 1)
        }
        return false
    }

    fun isYouTubeHost(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val lower = url.lowercase(Locale.ROOT)
        return lower.contains("youtube.com") || lower.contains("youtu.be")
    }

    fun emptyResponse(url: String = ""): WebResourceResponse {
        val lower = url.lowercase(Locale.ROOT)
        val isJsonEndpoint = lower.contains("/youtubei/") ||
            lower.contains("get_midroll_info") ||
            lower.contains("format=json")
        val headers = mapOf(
            "Cache-Control" to "no-store",
            "Access-Control-Allow-Origin" to "*"
        )
        return if (isJsonEndpoint) {
            WebResourceResponse(
                "application/json",
                "utf-8",
                200,
                "OK",
                headers,
                ByteArrayInputStream("{}".toByteArray(Charsets.UTF_8))
            )
        } else {
            WebResourceResponse(
                "text/javascript",
                "utf-8",
                200,
                "OK",
                headers,
                ByteArrayInputStream(ByteArray(0))
            )
        }
    }

    /**
     * Lightweight, Brave-inspired document-start scriptlet (`ytInitialPlayerResponse` property trap
     * plus targeted `/youtubei/v1/player` and `/next` JSON pruning) for YouTube & YouTube Music.
     */
    fun buildDocumentStartYouTubeScript(): String {
        return """
            (function() {
                var host = (window.location.hostname || '').toLowerCase();
                var isMusic = host.indexOf('music.youtube.com') !== -1;
                if (window.__krypticDocStartActive) return;
                window.__krypticDocStartActive = true;

                function pruneAdKeys(obj, depth) {
                    if (!obj || typeof obj !== 'object' || depth > 3) return obj;
                    try {
                        if ('adPlacements' in obj) obj.adPlacements = [];
                        if ('playerAds' in obj) obj.playerAds = [];
                        if ('adSlots' in obj) obj.adSlots = [];
                        if ('adBreakHeartbeatParams' in obj) delete obj.adBreakHeartbeatParams;
                        if ('adBreakParams' in obj) delete obj.adBreakParams;
                        if ('masthead' in obj) delete obj.masthead;
                        if (obj.videoDetails && obj.adParams) delete obj.adParams;
                        if (obj.playerResponse && typeof obj.playerResponse === 'object') {
                            pruneAdKeys(obj.playerResponse, depth + 1);
                        }
                    } catch (e) {}
                    return obj;
                }

                try {
                    var _ytResp = window.ytInitialPlayerResponse;
                    if (_ytResp) pruneAdKeys(_ytResp, 0);
                    Object.defineProperty(window, 'ytInitialPlayerResponse', {
                        configurable: true,
                        get: function() { return _ytResp; },
                        set: function(val) { _ytResp = pruneAdKeys(val, 0); }
                    });
                } catch (e) {}

                // Never trap ytInitialData on music.youtube.com (it drives library/navigation UI state)
                if (!isMusic) {
                    try {
                        var _ytData = window.ytInitialData;
                        if (_ytData) pruneAdKeys(_ytData, 0);
                        Object.defineProperty(window, 'ytInitialData', {
                            configurable: true,
                            get: function() { return _ytData; },
                            set: function(val) { _ytData = pruneAdKeys(val, 0); }
                        });
                    } catch (e) {}
                }

                try {
                    if (typeof Response !== 'undefined' && Response.prototype && Response.prototype.json) {
                        var origJson = Response.prototype.json;
                        Response.prototype.json = function() {
                            var respUrl = (this && this.url) ? String(this.url) : '';
                            if (respUrl.indexOf('/youtubei/v1/player') !== -1 ||
                                respUrl.indexOf('/youtubei/v1/next') !== -1) {
                                return origJson.apply(this, arguments).then(function(data) {
                                    return pruneAdKeys(data, 0);
                                });
                            }
                            return origJson.apply(this, arguments);
                        };
                    }
                } catch (e) {}
            })();
        """.trimIndent()
    }

    /**
     * Injects cosmetic ad-hiding CSS on all sites, strips YouTube / YouTube Music ad payloads,
     * and runs a lightweight debounced fallback skip/fast-forward handler for server-side ad slots.
     */
    fun buildCosmeticAndSkipScript(): String {
        return """
            (function() {
                var styleId = 'parkplay-shield-css';
                if (!document.getElementById(styleId)) {
                    var style = document.createElement('style');
                    style.id = styleId;
                    style.textContent = [
                        'ytd-ad-slot-renderer,',
                        'ytd-in-feed-ad-layout-renderer,',
                        'ytd-banner-promo-renderer,',
                        'ytd-display-ad-renderer,',
                        'ytd-promoted-sparkles-web-renderer,',
                        'ytd-promoted-sparkles-text-search-renderer,',
                        'ytd-action-companion-ad-renderer,',
                        'ytd-companion-slot-renderer,',
                        'ytd-video-masthead-ad-v3-renderer,',
                        'ytd-statement-banner-renderer,',
                        'ytm-promoted-sparkles-web-renderer,',
                        'ytm-promoted-video-renderer,',
                        'ytm-companion-ad-renderer,',
                        'ytm-statement-banner-renderer,',
                        'ytm-mealbar-promo-renderer,',
                        'ytd-mealbar-promo-renderer,',
                        'ytd-enforcement-message-view-model,',
                        '.ytp-ad-overlay-container,',
                        '.ytp-ad-image-overlay,',
                        '.ytp-ad-text-overlay,',
                        '.ytp-ad-player-overlay-flyout-cta,',
                        '.ytp-featured-product,',
                        '.ytd-merch-shelf-renderer,',
                        '#masthead-ad,',
                        '#player-ads,',
                        'ad-slot-renderer,',
                        'ins.adsbygoogle,',
                        'iframe[src*="doubleclick.net"],',
                        'iframe[src*="googlesyndication.com"],',
                        'div[id^="google_ads_iframe"]',
                        '{ display: none !important; visibility: hidden !important; height: 0 !important; min-height: 0 !important; pointer-events: none !important; }'
                    ].join('\n');
                    (document.head || document.documentElement).appendChild(style);
                }

                var host = (window.location.hostname || '').toLowerCase();
                if (host.indexOf('youtube.com') === -1) return 'CSS_ONLY';
                if (window.__parkPlayShieldActive) return 'ALREADY_ACTIVE';
                window.__parkPlayShieldActive = true;

                if (!window.__krypticDocStartActive) {
                    function stripAdKeys(obj) {
                        if (!obj || typeof obj !== 'object') return obj;
                        try {
                            if ('adPlacements' in obj) obj.adPlacements = [];
                            if ('playerAds' in obj) obj.playerAds = [];
                            if ('adSlots' in obj) obj.adSlots = [];
                            if ('adBreakHeartbeatParams' in obj) delete obj.adBreakHeartbeatParams;
                            if ('adBreakParams' in obj) delete obj.adBreakParams;
                            if (obj.playerResponse && typeof obj.playerResponse === 'object') {
                                stripAdKeys(obj.playerResponse);
                            }
                            if (obj.videoDetails && obj.adParams) {
                                delete obj.adParams;
                            }
                        } catch (e) {}
                        return obj;
                    }

                    try {
                        if (window.ytInitialPlayerResponse) {
                            stripAdKeys(window.ytInitialPlayerResponse);
                        }
                        if (typeof Response !== 'undefined' && Response.prototype && Response.prototype.json) {
                            var origJson = Response.prototype.json;
                            Response.prototype.json = function() {
                                var respUrl = (this && this.url) ? String(this.url) : '';
                                if (respUrl.indexOf('/youtubei/v1/player') !== -1 ||
                                    respUrl.indexOf('/youtubei/v1/next') !== -1) {
                                    return origJson.apply(this, arguments).then(function(data) {
                                        return stripAdKeys(data);
                                    });
                                }
                                return origJson.apply(this, arguments);
                            };
                        }
                    } catch (e) {}
                }

                var savedMuted = null;
                var pending = false;

                var skipSelectors = [
                    '.ytp-skip-ad-button',
                    '.ytp-ad-skip-button',
                    '.ytp-ad-skip-button-modern',
                    '.ytp-ad-skip-button-slot button',
                    '.ytp-ad-skip-button-text',
                    'button.ytp-skip-ad-button',
                    'button.ytp-skip-ad-button-modern',
                    'button[class*="skip-ad"]',
                    '[id^="skip-button"] button',
                    'button[aria-label*="Skip ad" i]'
                ].join(',');

                function handleYouTubeAds() {
                    pending = false;
                    try {
                        var player = document.getElementById('movie_player') || document.querySelector('.html5-video-player');
                        var adShowing = !!(player && (
                            player.classList.contains('ad-showing') ||
                            player.classList.contains('ad-interrupting')
                        ));
                        if (adShowing) {
                            var skipBtn = document.querySelector(skipSelectors);
                            if (skipBtn && skipBtn.offsetParent !== null) {
                                skipBtn.click();
                            }
                        }

                        var closeBtn = document.querySelector('.ytp-ad-overlay-close-button');
                        if (closeBtn) closeBtn.click();

                        var video = player ? player.querySelector('video') : document.querySelector('video');
                        if (adShowing && video) {
                            // Mute server-side ad slots without forcing playbackRate=16 or seeking currentTime,
                            // which causes WebView decoder stutter, black flashes, and A/V desync.
                            if (savedMuted === null) savedMuted = video.muted;
                            video.muted = true;
                        } else if (!adShowing && video && savedMuted !== null) {
                            video.muted = savedMuted;
                            savedMuted = null;
                        }
                    } catch (err) {}
                }

                function scheduleCheck() {
                    if (pending) return;
                    pending = true;
                    setTimeout(handleYouTubeAds, 120);
                }

                var playerObserver = null;
                var attachTimer = null;
                var attachAttempts = 0;
                function attachPlayerObserver() {
                    var player = document.getElementById('movie_player');
                    if (player && !playerObserver) {
                        playerObserver = new MutationObserver(scheduleCheck);
                        playerObserver.observe(player, { attributes: true, attributeFilter: ['class'] });
                        if (attachTimer) {
                            clearInterval(attachTimer);
                            attachTimer = null;
                        }
                        scheduleCheck();
                    }
                }

                attachPlayerObserver();
                if (!playerObserver) {
                    attachTimer = setInterval(function() {
                        attachAttempts++;
                        attachPlayerObserver();
                        if (playerObserver || attachAttempts > 12) {
                            clearInterval(attachTimer);
                            attachTimer = null;
                        }
                    }, 1500);
                }
                return 'SHIELD_ACTIVE';
            })();
        """.trimIndent()
    }

    fun buildRemoveShieldCssScript(): String {
        return """
            (function() {
                var style = document.getElementById('parkplay-shield-css');
                if (style) style.remove();
            })();
        """.trimIndent()
    }
}

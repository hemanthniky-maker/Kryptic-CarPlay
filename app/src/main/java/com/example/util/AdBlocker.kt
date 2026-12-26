package com.example.util

import android.net.Uri
import android.webkit.WebResourceResponse
import java.io.ByteArrayInputStream
import java.util.Locale

/**
 * Lightweight, Brave-inspired request blocker and YouTube ad-defuser for WebView.
 * Runs network checks in O(1) host-suffix lookup without blocking video stream segments
 * (googlevideo.com) or main player API requests.
 */
object AdBlocker {

    private val blockedHosts = setOf(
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
        "propellerads.com"
    )

    private val blockedYouTubePaths = listOf(
        "/api/stats/ads",
        "/api/stats/atr",
        "/pagead/",
        "/ptracking",
        "/get_midroll_info",
        "/youtubei/v1/log_event",
        "/pcs/activeview"
    )

    fun shouldBlock(url: String): Boolean {
        val parsed = runCatching { Uri.parse(url) }.getOrNull() ?: return false
        val host = parsed.host?.lowercase(Locale.ROOT) ?: return false

        // Match exact host or parent domain suffix
        if (isHostBlocked(host)) return true

        // YouTube-specific ad/tracking endpoints (never touch videoplayback, generate_204, or player API)
        if (host.contains("youtube.com") || host.contains("youtu.be") || host.contains("youtube-nocookie.com")) {
            val path = parsed.path?.lowercase(Locale.ROOT) ?: ""
            if (blockedYouTubePaths.any { path.startsWith(it) }) return true
            val query = parsed.encodedQuery?.lowercase(Locale.ROOT) ?: ""
            if (query.contains("ad_type=") || query.contains("adformat=") || query.contains("&ad_break")) {
                return true
            }
        }

        // General ad path heuristics for third-party web pages
        val lowerPath = parsed.path?.lowercase(Locale.ROOT) ?: ""
        if (host.contains("google.") && (lowerPath.startsWith("/pagead/") || lowerPath.startsWith("/aclk"))) {
            return true
        }

        return false
    }

    private fun isHostBlocked(host: String): Boolean {
        if (blockedHosts.contains(host)) return true
        var dotIndex = host.indexOf('.')
        while (dotIndex != -1 && dotIndex + 1 < host.length) {
            val parent = host.substring(dotIndex + 1)
            if (blockedHosts.contains(parent)) return true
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
        return if (isJsonEndpoint) {
            WebResourceResponse(
                "application/json",
                "utf-8",
                200,
                "OK",
                mapOf("Cache-Control" to "no-store"),
                ByteArrayInputStream("{}".toByteArray(Charsets.UTF_8))
            )
        } else {
            WebResourceResponse(
                "text/javascript",
                "utf-8",
                200,
                "OK",
                mapOf("Cache-Control" to "no-store"),
                ByteArrayInputStream(ByteArray(0))
            )
        }
    }

    /**
     * Brave-inspired document-start scriptlet (`json-prune` + `ytInitialPlayerResponse` property trap)
     * injected via WebViewCompat.addDocumentStartJavaScript so it executes BEFORE YouTube's inline
     * player initialization script — eliminating the 10-15s first-video ad-timeout stall.
     */
    fun buildDocumentStartYouTubeScript(): String {
        return """
            (function() {
                if (window.__krypticDocStartActive) return;
                window.__krypticDocStartActive = true;

                function hasAdString(str) {
                    return typeof str === 'string' && (
                        str.indexOf('adPlacements') !== -1 ||
                        str.indexOf('playerAds') !== -1 ||
                        str.indexOf('adSlots') !== -1 ||
                        str.indexOf('adBreakHeartbeatParams') !== -1
                    );
                }

                function pruneAdKeys(obj, depth) {
                    if (!obj || typeof obj !== 'object' || depth > 5) return obj;
                    try {
                        if ('adPlacements' in obj) obj.adPlacements = [];
                        if ('playerAds' in obj) obj.playerAds = [];
                        if ('adSlots' in obj) obj.adSlots = [];
                        if ('adBreakHeartbeatParams' in obj) delete obj.adBreakHeartbeatParams;
                        if ('adBreakParams' in obj) delete obj.adBreakParams;
                        if (obj.videoDetails && obj.adParams) delete obj.adParams;
                        if (obj.playerResponse && typeof obj.playerResponse === 'object') {
                            pruneAdKeys(obj.playerResponse, depth + 1);
                        }
                        if (Array.isArray(obj.onResponseReceivedEndpoints)) {
                            for (var i = 0; i < obj.onResponseReceivedEndpoints.length; i++) {
                                pruneAdKeys(obj.onResponseReceivedEndpoints[i], depth + 1);
                            }
                        }
                        if (Array.isArray(obj)) {
                            for (var j = 0; j < obj.length && j < 40; j++) {
                                if (obj[j] && typeof obj[j] === 'object' && obj[j].playerResponse) {
                                    pruneAdKeys(obj[j].playerResponse, depth + 1);
                                }
                            }
                        }
                    } catch (e) {}
                    return obj;
                }

                // 1) Trap ytInitialPlayerResponse BEFORE inline <script> writes it
                try {
                    var _ytResp = window.ytInitialPlayerResponse;
                    if (_ytResp) pruneAdKeys(_ytResp, 0);
                    Object.defineProperty(window, 'ytInitialPlayerResponse', {
                        configurable: true,
                        get: function() { return _ytResp; },
                        set: function(val) { _ytResp = pruneAdKeys(val, 0); }
                    });
                } catch (e) {}

                // 2) Hook JSON.parse for inline & SPA player payloads
                try {
                    var origParse = JSON.parse;
                    JSON.parse = function(text, reviver) {
                        var res = origParse.apply(this, arguments);
                        if (hasAdString(text)) {
                            return pruneAdKeys(res, 0);
                        }
                        return res;
                    };
                } catch (e) {}

                // 3) Hook fetch Response.prototype.json and .text for /youtubei/v1/player & /next
                try {
                    if (typeof Response !== 'undefined' && Response.prototype) {
                        if (Response.prototype.json) {
                            var origJson = Response.prototype.json;
                            Response.prototype.json = function() {
                                return origJson.apply(this, arguments).then(function(data) {
                                    return pruneAdKeys(data, 0);
                                });
                            };
                        }
                        if (Response.prototype.text) {
                            var origText = Response.prototype.text;
                            Response.prototype.text = function() {
                                var respUrl = (this && this.url) ? String(this.url) : '';
                                return origText.apply(this, arguments).then(function(txt) {
                                    if (hasAdString(txt) && (respUrl.indexOf('/youtubei/') !== -1 || respUrl.indexOf('youtube.com') !== -1 || !respUrl)) {
                                        try {
                                            return JSON.stringify(pruneAdKeys(JSON.parse(txt), 0));
                                        } catch (e) {}
                                    }
                                    return txt;
                                });
                            };
                        }
                    }
                } catch (e) {}

                // 4) Hook XMLHttpRequest.prototype.responseText for legacy player calls
                try {
                    var desc = Object.getOwnPropertyDescriptor(XMLHttpRequest.prototype, 'responseText');
                    if (desc && desc.get) {
                        Object.defineProperty(XMLHttpRequest.prototype, 'responseText', {
                            configurable: true,
                            get: function() {
                                var raw = desc.get.call(this);
                                if (hasAdString(raw)) {
                                    try {
                                        var reqUrl = String(this.responseURL || '');
                                        if (!reqUrl || reqUrl.indexOf('/youtubei/') !== -1 || reqUrl.indexOf('youtube.com') !== -1) {
                                            return JSON.stringify(pruneAdKeys(JSON.parse(raw), 0));
                                        }
                                    } catch (e) {}
                                }
                                return raw;
                            }
                        });
                    }
                } catch (e) {}
            })();
        """.trimIndent()
    }

    /**
     * Injects cosmetic ad-hiding CSS on all sites, strips YouTube pre-roll/mid-roll ad payloads
     * directly from JSON responses (preventing 5-6s ad-load waits), and runs a lightweight debounced
     * fallback skip/fast-forward handler for any remaining server-side ad slots.
     */
    fun buildCosmeticAndSkipScript(): String {
        return """
            (function() {
                var styleId = 'parkplay-shield-css';
                if (!document.getElementById(styleId)) {
                    var style = document.createElement('style');
                    style.id = styleId;
                    style.textContent = [
                        /* YouTube feed, banner, companion, and overlay ads */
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
                        'tp-yt-iron-overlay-backdrop,',
                        '.ytp-ad-overlay-container,',
                        '.ytp-ad-image-overlay,',
                        '.ytp-ad-text-overlay,',
                        '.ytp-ad-player-overlay-flyout-cta,',
                        '.ytp-featured-product,',
                        '.ytd-merch-shelf-renderer,',
                        '#masthead-ad,',
                        '#player-ads,',
                        'ad-slot-renderer,',
                        /* Common third-party web ad containers */
                        'ins.adsbygoogle,',
                        'iframe[src*="doubleclick.net"],',
                        'iframe[src*="googlesyndication.com"],',
                        'div[id^="google_ads_iframe"],',
                        'div[class*="ad-banner"]:not([class*="header"]):not([class*="upload"])',
                        '{ display: none !important; visibility: hidden !important; height: 0 !important; min-height: 0 !important; pointer-events: none !important; }'
                    ].join('\n');
                    (document.head || document.documentElement).appendChild(style);
                }

                var host = (window.location.hostname || '').toLowerCase();
                if (host.indexOf('youtube.com') === -1) return 'CSS_ONLY';

                if (window.__parkPlayShieldActive) return 'ALREADY_ACTIVE';
                window.__parkPlayShieldActive = true;

                // 1) Fallback ad-key stripper when document-start scriptlet is unavailable on older WebViews
                if (!window.__krypticDocStartActive) {
                    function stripAdKeys(obj) {
                        if (!obj || typeof obj !== 'object') return obj;
                        try {
                            if ('adPlacements' in obj) obj.adPlacements = [];
                            if ('playerAds' in obj) obj.playerAds = [];
                            if ('adSlots' in obj) obj.adSlots = [];
                            if ('adBreakHeartbeatParams' in obj) delete obj.adBreakHeartbeatParams;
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
                        var origParse = JSON.parse;
                        JSON.parse = function() {
                            var res = origParse.apply(this, arguments);
                            if (res && typeof res === 'object' && ('adPlacements' in res || 'playerAds' in res || 'adSlots' in res)) {
                                stripAdKeys(res);
                            }
                            return res;
                        };
                        if (typeof Response !== 'undefined' && Response.prototype && Response.prototype.json) {
                            var origJson = Response.prototype.json;
                            Response.prototype.json = function() {
                                return origJson.apply(this, arguments).then(function(data) {
                                    return stripAdKeys(data);
                                });
                            };
                        }
                    } catch (e) {}
                }

                // 2) Lightweight debounced fallback skipper for any server-side ad slots
                var savedMuted = null;
                var savedRate = null;
                var pending = false;

                var skipSelectors = [
                    '.ytp-skip-ad-button',
                    '.ytp-ad-skip-button',
                    '.ytp-ad-skip-button-modern',
                    '.ytp-ad-skip-button-slot button',
                    '.ytp-ad-skip-button-text',
                    'button.ytp-skip-ad-button',
                    '[id^="skip-button"] button',
                    'button[aria-label*="Skip ad" i]',
                    'button[aria-label*="Skip" i].ytp-button'
                ].join(',');

                function handleYouTubeAds() {
                    pending = false;
                    try {
                        var player = document.getElementById('movie_player') || document.querySelector('.html5-video-player');
                        var adShowing = !!(player && (
                            player.classList.contains('ad-showing') ||
                            player.classList.contains('ad-interrupting')
                        ));
                        var skipBtn = document.querySelector(skipSelectors);
                        if (skipBtn && skipBtn.offsetParent !== null) {
                            skipBtn.click();
                        }

                        var closeBtn = document.querySelector('.ytp-ad-overlay-close-button');
                        if (closeBtn) closeBtn.click();

                        var video = player ? player.querySelector('video') : document.querySelector('video');
                        if (adShowing && video) {
                            if (savedMuted === null) savedMuted = video.muted;
                            if (savedRate === null) savedRate = (video.playbackRate && video.playbackRate < 4) ? video.playbackRate : 1;
                            video.muted = true;
                            try {
                                video.playbackRate = 16;
                                if (video.readyState >= 1 && isFinite(video.duration) && video.duration > 0.5 && video.duration < 600) {
                                    video.currentTime = Math.max(0, video.duration - 0.05);
                                }
                            } catch (e) {}
                        } else if (!adShowing && video && (savedMuted !== null || savedRate !== null)) {
                            if (savedMuted !== null) {
                                video.muted = savedMuted;
                                savedMuted = null;
                            }
                            if (savedRate !== null) {
                                video.playbackRate = savedRate;
                                savedRate = null;
                            }
                        }
                    } catch (err) {}
                }

                function scheduleCheck() {
                    if (pending) return;
                    pending = true;
                    setTimeout(handleYouTubeAds, 120);
                }

                // Target #movie_player once mounted instead of thrashing document.documentElement on every class tick
                var playerObserver = null;
                function attachPlayerObserver() {
                    var player = document.getElementById('movie_player');
                    if (player && !playerObserver) {
                        playerObserver = new MutationObserver(scheduleCheck);
                        playerObserver.observe(player, { attributes: true, attributeFilter: ['class'], childList: true });
                        scheduleCheck();
                    }
                }

                setInterval(function() {
                    attachPlayerObserver();
                    handleYouTubeAds();
                }, 400);
                attachPlayerObserver();
                handleYouTubeAds();
                return 'SHIELD_ACTIVE';
            })();
        """.trimIndent()
    }

    /**
     * Removes the cosmetic CSS if the user turns Shields OFF for the current session.
     */
    fun buildRemoveShieldCssScript(): String {
        return """
            (function() {
                var style = document.getElementById('parkplay-shield-css');
                if (style) style.remove();
            })();
        """.trimIndent()
    }
}

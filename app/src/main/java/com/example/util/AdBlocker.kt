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
        "/pcs/activeview",
        "/generate_204"
    )

    fun shouldBlock(url: String): Boolean {
        val parsed = runCatching { Uri.parse(url) }.getOrNull() ?: return false
        val host = parsed.host?.lowercase(Locale.ROOT) ?: return false

        // Match exact host or parent domain suffix
        if (isHostBlocked(host)) return true

        // YouTube-specific ad/tracking endpoints (never touch videoplayback or player API)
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

    fun emptyResponse(): WebResourceResponse {
        return WebResourceResponse(
            "text/plain",
            "utf-8",
            204,
            "No Content",
            emptyMap(),
            ByteArrayInputStream(ByteArray(0))
        )
    }

    /**
     * Injects cosmetic ad-hiding CSS on all sites, plus a lightweight MutationObserver
     * on YouTube that auto-skips, mutes, and fast-forwards video ads while restoring
     * normal speed and audio immediately when the real video resumes.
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

                var savedMuted = null;
                var savedRate = null;

                function handleYouTubeAds() {
                    try {
                        // Click any visible skip button immediately
                        var skipSelectors = [
                            '.ytp-skip-ad-button',
                            '.ytp-ad-skip-button',
                            '.ytp-ad-skip-button-modern',
                            '.ytp-ad-skip-button-text',
                            'button.ytp-skip-ad-button',
                            '[id^="skip-button"] button'
                        ];
                        for (var i = 0; i < skipSelectors.length; i++) {
                            var btn = document.querySelector(skipSelectors[i]);
                            if (btn && btn.offsetParent !== null) {
                                btn.click();
                            }
                        }

                        // Dismiss overlay close buttons
                        var closeBtn = document.querySelector('.ytp-ad-overlay-close-button');
                        if (closeBtn) closeBtn.click();

                        // Detect active video ad slot
                        var player = document.querySelector('#movie_player, .html5-video-player');
                        var adShowing = player && (
                            player.classList.contains('ad-showing') ||
                            player.classList.contains('ad-interrupting')
                        );
                        var video = document.querySelector('video');

                        if (adShowing && video) {
                            if (savedMuted === null) savedMuted = video.muted;
                            if (savedRate === null) savedRate = video.playbackRate || 1;
                            video.muted = true;
                            try {
                                video.playbackRate = 16;
                                if (isFinite(video.duration) && video.duration > 0.5) {
                                    video.currentTime = Math.max(0, video.duration - 0.1);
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

                        // Auto-remove empty ad slot placeholders
                        var slots = document.querySelectorAll('ytd-ad-slot-renderer, ytm-promoted-video-renderer, ytm-promoted-sparkles-web-renderer');
                        slots.forEach(function(el) { el.remove(); });
                    } catch (err) {}
                }

                // Periodic light check + MutationObserver for instant skip
                setInterval(handleYouTubeAds, 450);
                var observer = new MutationObserver(handleYouTubeAds);
                observer.observe(document.documentElement, { childList: true, subtree: true, attributes: true, attributeFilter: ['class'] });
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

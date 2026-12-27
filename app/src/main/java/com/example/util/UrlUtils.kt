package com.example.util

import android.net.Uri
import com.example.data.SearchEngine
import java.net.URI
import java.net.URLEncoder

enum class VideoAspectMode {
    FIT,
    FILL,
    ZOOM,
    MAX;

    fun next(): VideoAspectMode = when (this) {
        FILL -> ZOOM
        ZOOM -> MAX
        MAX -> FIT
        FIT -> FILL
    }
}

object UrlUtils {

    const val YOUTUBE_MOBILE_URL = "https://m.youtube.com"
    const val YOUTUBE_EXPLORE_URL = "https://m.youtube.com/feed/explore"
    const val YOUTUBE_DESKTOP_URL = "https://www.youtube.com"

    const val MOBILE_USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

    const val DESKTOP_USER_AGENT =
        "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

    fun resolveInput(raw: String, searchEngine: SearchEngine): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""

        val lower = trimmed.lowercase()
        if (lower.startsWith("http://") || lower.startsWith("https://")) {
            return trimmed
        }

        val hasDot = trimmed.contains('.')
        val hasSpaces = trimmed.contains(' ')
        if (hasDot && !hasSpaces) {
            return "https://$trimmed"
        }

        val encoded = URLEncoder.encode(trimmed, "UTF-8")
        return "${searchEngine.searchPrefix}$encoded"
    }

    fun isDrmStreamingSite(url: String): Boolean {
        val lower = url.lowercase()
        return lower.contains("netflix.com") ||
            lower.contains("tv.apple.com") ||
            lower.contains("primevideo.com") ||
            lower.contains("hotstar.com")
    }

    fun smartDesktopModeForUrl(url: String, defaultDesktop: Boolean): Boolean {
        // Streaming sites (Netflix, JioHotstar, Apple TV+, Prime Video) require Desktop view.
        // All other sites keep their current default (mobile unless toggled by the user).
        if (isDrmStreamingSite(url)) return true
        return defaultDesktop
    }

    fun isYouTubeBareHome(url: String): Boolean {
        val parsed = runCatching { Uri.parse(url) }.getOrNull() ?: return false
        val host = parsed.host?.lowercase() ?: return false
        val isYt = host == "m.youtube.com" || host == "www.youtube.com" || host == "youtube.com"
        val path = parsed.path?.trimEnd('/').orEmpty()
        return isYt && path.isEmpty() && parsed.encodedQuery.isNullOrEmpty()
    }

    fun isSearchResultsUrl(url: String): Boolean {
        val lower = url.lowercase()
        return lower.contains("youtube.com/results") ||
            lower.contains("google.com/search") ||
            lower.contains("bing.com/search") ||
            lower.contains("duckduckgo.com/?q=")
    }

    fun faviconUrl(siteUrl: String): String {
        val host = runCatching {
            URI(siteUrl).host?.removePrefix("www.")?.removePrefix("m.")
        }.getOrNull().orEmpty().ifBlank { extractHost(siteUrl) }
        val encoded = URLEncoder.encode(host, "UTF-8")
        return "https://www.google.com/s2/favicons?sz=128&domain=$encoded"
    }

    fun isAllowedWebScheme(url: String): Boolean {
        val scheme = runCatching { Uri.parse(url).scheme?.lowercase() }.getOrNull() ?: return false
        return scheme == "http" || scheme == "https" || scheme == "about" || scheme == "blob" || scheme == "data"
    }

    fun isExternalAppRedirect(url: String): Boolean {
        val lower = url.lowercase()
        return lower.startsWith("intent:") ||
            lower.startsWith("vnd.youtube:") ||
            lower.startsWith("youtube:") ||
            lower.startsWith("market:") ||
            lower.startsWith("play.google.com") ||
            (!isAllowedWebScheme(url))
    }

    fun extractHost(url: String): String {
        return runCatching {
            val host = URI(url).host ?: return@runCatching url
            host.removePrefix("www.").removePrefix("m.")
        }.getOrDefault(url)
    }

    fun normalizeForComparison(url: String): String {
        return url.trim().trimEnd('/').lowercase()
    }

    /**
     * Converts YouTube mobile/desktop URL when toggling Desktop mode so the user gets
     * the right player layout immediately.
     */
    fun adaptUrlForDesktopMode(currentUrl: String, enableDesktop: Boolean): String {
        return if (enableDesktop) {
            currentUrl.replace("://m.youtube.com", "://www.youtube.com")
        } else {
            currentUrl.replace("://www.youtube.com", "://m.youtube.com")
        }
    }

    fun computeVideoScale(
        containerWidth: Int,
        containerHeight: Int,
        videoWidth: Int,
        videoHeight: Int,
        mode: VideoAspectMode
    ): Float {
        if (mode == VideoAspectMode.FIT) return 1.0f
        if (containerWidth <= 0 || containerHeight <= 0) return 1.0f
        val containerRatio = containerWidth.toFloat() / containerHeight.toFloat()
        val videoRatio = if (videoWidth > 0 && videoHeight > 0) {
            videoWidth.toFloat() / videoHeight.toFloat()
        } else {
            16f / 9f
        }
        val fillScale = maxOf(containerRatio / videoRatio, videoRatio / containerRatio)
            .coerceIn(1.0f, 3.0f)
        return when (mode) {
            VideoAspectMode.FIT -> 1.0f
            VideoAspectMode.FILL -> fillScale
            VideoAspectMode.ZOOM -> (fillScale * 1.30f).coerceAtMost(3.2f)
            VideoAspectMode.MAX -> (fillScale * 1.60f).coerceAtMost(3.6f)
        }
    }

    private fun aspectCssRule(mode: VideoAspectMode): String = when (mode) {
        VideoAspectMode.FIT ->
            "object-fit: contain !important; transform: none !important; transform-origin: center center !important;"
        VideoAspectMode.FILL ->
            "object-fit: cover !important; width: 100vw !important; height: 100vh !important; max-width: none !important; max-height: none !important; top: 0 !important; left: 0 !important; transform: none !important; transform-origin: center center !important;"
        VideoAspectMode.ZOOM ->
            "object-fit: cover !important; width: 100vw !important; height: 100vh !important; max-width: none !important; max-height: none !important; top: 0 !important; left: 0 !important; transform: scale(1.30) !important; transform-origin: center center !important;"
        VideoAspectMode.MAX ->
            "object-fit: cover !important; width: 100vw !important; height: 100vh !important; max-width: none !important; max-height: none !important; top: 0 !important; left: 0 !important; transform: scale(1.60) !important; transform-origin: center center !important;"
    }

    /**
     * Applies Fit / Fill / Zoom / Max directly onto active HTML5 <video> elements
     * (without scaling YouTube's player controls off-screen!).
     */
    fun buildApplyAspectScript(mode: VideoAspectMode): String {
        val videoRule = aspectCssRule(mode)
        val cssTransform = when (mode) {
            VideoAspectMode.ZOOM -> "scale(1.30)"
            VideoAspectMode.MAX -> "scale(1.60)"
            else -> "none"
        }
        val fitCinemaRule = if (mode == VideoAspectMode.FIT) {
            "width: 100vw !important; height: 100vh !important; top: 0 !important; left: 0 !important; max-width: none !important; max-height: none !important;"
        } else {
            ""
        }
        return """
            (function() {
                var styleId = 'kryptic-aspect-style';
                var existing = document.getElementById(styleId);
                if (!existing) {
                    existing = document.createElement('style');
                    existing.id = styleId;
                    document.head.appendChild(existing);
                }
                existing.innerHTML =
                    'video.kryptic-fs-video, .html5-video-player.ytp-fullscreen video, .html5-main-video { $videoRule } ' +
                    'video.parkplay-cinema-video { position: fixed !important; inset: 0 !important; z-index: 2147483647 !important; background: #000 !important; $videoRule $fitCinemaRule } ' +
                    '.html5-video-player.ytp-fullscreen .html5-video-container { width: 100vw !important; height: 100vh !important; top: 0 !important; left: 0 !important; overflow: hidden !important; } ' +
                    'video:fullscreen, video:-webkit-full-screen { $videoRule }';
                var videos = document.querySelectorAll('video');
                videos.forEach(function(v) {
                    var isCinema = v.classList.contains('parkplay-cinema-video');
                    v.classList.add('kryptic-fs-video');
                    v.style.setProperty('object-fit', '${if (mode == VideoAspectMode.FIT) "contain" else "cover"}', 'important');
                    v.style.setProperty('transform', '$cssTransform', 'important');
                    v.style.setProperty('transform-origin', 'center center', 'important');
                    if ('${mode.name}' !== 'FIT' || isCinema) {
                        v.style.setProperty('width', '100vw', 'important');
                        v.style.setProperty('height', '100vh', 'important');
                        v.style.setProperty('top', '0', 'important');
                        v.style.setProperty('left', '0', 'important');
                        v.style.setProperty('max-width', 'none', 'important');
                        v.style.setProperty('max-height', 'none', 'important');
                    } else {
                        v.style.removeProperty('width');
                        v.style.removeProperty('height');
                        v.style.removeProperty('top');
                        v.style.removeProperty('left');
                        v.style.removeProperty('max-width');
                        v.style.removeProperty('max-height');
                    }
                });
            })();
        """.trimIndent()
    }

    /**
     * Clears forced fullscreen aspect overrides when exiting fullscreen cleanly.
     */
    fun buildClearAspectScript(): String = """
        (function() {
            var style = document.getElementById('kryptic-aspect-style');
            if (style) style.remove();
            document.querySelectorAll('video').forEach(function(v) {
                v.classList.remove('kryptic-fs-video');
                ['object-fit','transform','transform-origin','width','height','top','left','max-width','max-height'].forEach(function(prop) {
                    v.style.removeProperty(prop);
                });
            });
        })();
    """.trimIndent()

    /**
     * Expands the currently playing HTML5 video element to fill the entire viewport,
     * hiding distracting related-video shelves and applying Fit / Fill / Zoom.
     */
    fun buildExpandVideoScript(mode: VideoAspectMode): String {
        val videoRule = aspectCssRule(mode)
        val fitCinemaRule = if (mode == VideoAspectMode.FIT) {
            "width: 100vw !important; height: 100vh !important; top: 0 !important; left: 0 !important; max-width: none !important; max-height: none !important;"
        } else {
            ""
        }
        return """
            (function() {
                var styleId = 'parkplay-cinema-style';
                var existing = document.getElementById(styleId);
                if (existing) {
                    existing.remove();
                    var aspectStyle = document.getElementById('kryptic-aspect-style');
                    if (aspectStyle) aspectStyle.remove();
                    var vids = document.querySelectorAll('video');
                    vids.forEach(function(v) {
                        v.classList.remove('parkplay-cinema-video');
                        v.classList.remove('kryptic-fs-video');
                        ['object-fit','transform','transform-origin','width','height','top','left','max-width','max-height'].forEach(function(prop) {
                            v.style.removeProperty(prop);
                        });
                    });
                    return 'EXITED';
                }
                var style = document.createElement('style');
                style.id = styleId;
                style.innerHTML =
                    'video.parkplay-cinema-video { position: fixed !important; inset: 0 !important; z-index: 2147483647 !important; background: #000 !important; $videoRule $fitCinemaRule } ' +
                    'body { overflow: hidden !important; background: #000 !important; } ' +
                    '.ytp-ce-element, .fullscreen-recommendations-container, .ytm-fullscreen-recommendations-wrapper { display: none !important; }';
                document.head.appendChild(style);
                var videos = document.querySelectorAll('video');
                if (videos.length > 0) {
                    var target = videos[0];
                    videos.forEach(function(v) {
                        if (!v.paused || v.currentTime > target.currentTime) target = v;
                    });
                    target.classList.add('parkplay-cinema-video');
                    target.play().catch(function(){});
                    return 'EXPANDED';
                }
                var fsBtn = document.querySelector('.ytp-fullscreen-button, button[aria-label*="Full screen" i], button[aria-label*="fullscreen" i]');
                if (fsBtn) {
                    fsBtn.click();
                    return 'CLICKED_FS';
                }
                return 'NO_VIDEO';
            })();
        """.trimIndent()
    }

    private const val ACTIVE_VIDEO_JS = """
        (function() {
            var v = document.querySelector('video.parkplay-cinema-video') || document.querySelector('video.kryptic-fs-video');
            if (v) return v;
            var all = document.querySelectorAll('video');
            if (!all.length) return null;
            var best = all[0];
            all.forEach(function(cand) {
                if (!cand.paused || cand.currentTime > best.currentTime) best = cand;
            });
            return best;
        })()
    """

    private val MEDIA_STATE_POLL_SCRIPT: String = """
        (function() {
            var v = $ACTIVE_VIDEO_JS;
            var ms = (navigator && navigator.mediaSession && navigator.mediaSession.metadata) ? navigator.mediaSession.metadata : null;
            var isYtMusic = /music\.youtube\.com/i.test(location.hostname || '');
            var isYouTube = /youtube\.com|youtu\.be/i.test(location.hostname || '');

            var titleEl = document.querySelector('ytmusic-player-bar .title, ytmusic-player-bar yt-formatted-string.title, .slim-video-information-title, .ytm-slim-video-information-title, h1.ytd-watch-metadata, h1.title');
            var rawTitle = (ms && ms.title) ? String(ms.title).trim() : ((titleEl && titleEl.textContent) ? titleEl.textContent.trim() : (document.title || ''));
            rawTitle = rawTitle.replace(/\s*-\s*YouTube(\s*Music)?\s*$/i, '').trim();

            var artist = (ms && ms.artist) ? String(ms.artist).trim() : '';
            var album = (ms && ms.album) ? String(ms.album).trim() : '';
            if (!artist) {
                var bylineEl = document.querySelector('ytmusic-player-bar .byline, ytmusic-player-bar .subtitle, .slim-owner-icon-and-title .ytm-slim-owner-name, ytd-video-owner-renderer #channel-name a, .ytm-channel-name');
                if (bylineEl && bylineEl.textContent) {
                    var parts = bylineEl.textContent.trim().split('•').map(function(s) { return s.trim(); }).filter(Boolean);
                    if (parts.length > 0) artist = parts[0];
                    if (!album && parts.length > 1 && !/^\d{4}$/.test(parts[1]) && !/views|likes|plays/i.test(parts[1])) {
                        album = parts[1];
                    }
                }
            }

            function isGenericLogoUrl(u) {
                if (!u || typeof u !== 'string') return true;
                var l = u.toLowerCase();
                if (l.indexOf('http') !== 0) return true;
                if (l.indexOf('music.youtube.com/img/') !== -1) return true;
                if (l.indexOf('favicon') !== -1 || l.indexOf('logo') !== -1 || l.indexOf('ytm_logo') !== -1) return true;
                if (l.indexOf('youtube_music') !== -1 || l.indexOf('default_banner') !== -1 || l.indexOf('on_platform') !== -1) return true;
                if (l.indexOf('transparent') !== -1 || l.indexOf('pixel') !== -1) return true;
                return false;
            }

            var artworkUrl = '';
            try {
                // 1) Web MediaSession API artwork (highest priority, filtering generic logos)
                if (ms && ms.artwork && ms.artwork.length) {
                    var bestScore = -1;
                    for (var i = 0; i < ms.artwork.length; i++) {
                        var art = ms.artwork[i];
                        if (!art || !art.src || isGenericLogoUrl(String(art.src))) continue;
                        var src = String(art.src);
                        var sizeMatch = String(art.sizes || '').match(/(\d+)\s*x\s*(\d+)/i);
                        var area = sizeMatch ? (parseInt(sizeMatch[1], 10) * parseInt(sizeMatch[2], 10)) : 250000;
                        var score = (area <= 1024 * 1024) ? area : (1024 * 1024 - 1);
                        if (score >= bestScore) {
                            bestScore = score;
                            artworkUrl = src;
                        }
                    }
                }

                // 2) Active YouTube Music DOM player artwork (crisp square album art from lh3.googleusercontent.com / ytimg)
                if (!artworkUrl && isYtMusic) {
                    var imgs = document.querySelectorAll('ytmusic-player-bar img.image, ytmusic-player-bar img, #song-image img, ytmusic-player #thumbnail img, #thumbnail img');
                    var bestW = 0;
                    for (var j = 0; j < imgs.length; j++) {
                        var im = imgs[j];
                        var isrc = im && (im.currentSrc || im.src || '');
                        if (!isrc || isGenericLogoUrl(isrc)) continue;
                        var w = im.naturalWidth || im.width || 0;
                        if (w >= 48 && w >= bestW) {
                            bestW = w;
                            artworkUrl = isrc;
                        }
                    }
                }

                // 3) Direct YouTube video thumbnail derived from active video ID
                if (!artworkUrl && isYouTube) {
                    var vid = '';
                    try {
                        var params = new URLSearchParams(location.search || '');
                        vid = params.get('v') || '';
                        if (!vid && location.pathname.indexOf('/shorts/') === 0) {
                            vid = location.pathname.split('/')[2] || '';
                        }
                        if (!vid && isYtMusic) {
                            var aLink = document.querySelector('ytmusic-player-bar a[href*="watch?v="]');
                            if (aLink && aLink.href) {
                                var lp = new URL(aLink.href, location.origin).searchParams;
                                vid = lp.get('v') || '';
                            }
                        }
                    } catch (e) {}
                    if (vid) artworkUrl = 'https://i.ytimg.com/vi/' + vid + '/hqdefault.jpg';
                }

                // 4) Upgrade small Google album art thumbnails (e.g. w60-h60 -> w544-h544) for razor-sharp lock screen art
                if (artworkUrl && /googleusercontent\.com/i.test(artworkUrl)) {
                    artworkUrl = artworkUrl.replace(/=w\d+-h\d+[^&]*/i, '=w544-h544-l90-rj');
                }

                // 5) Non-YouTube fallback: og:image (never use YouTube Music's static logo banner)
                if (!artworkUrl && !isYtMusic) {
                    var og = document.querySelector('meta[property="og:image"], meta[name="twitter:image"]');
                    if (og && og.content && !isGenericLogoUrl(og.content)) artworkUrl = og.content;
                }

                if (!artworkUrl && v && v.poster && !isGenericLogoUrl(v.poster)) {
                    artworkUrl = v.poster;
                }
            } catch (e) {}

            if (!v) {
                return JSON.stringify({ hasVideo: false, playing: false, currentTime: 0, duration: 0, muted: false, rate: 1, videoWidth: 0, videoHeight: 0, title: rawTitle, artist: artist, album: album, artworkUrl: artworkUrl });
            }
            var dur = (typeof v.duration === 'number' && isFinite(v.duration) && v.duration > 0) ? v.duration : 0;
            var cur = (typeof v.currentTime === 'number' && isFinite(v.currentTime) && v.currentTime >= 0) ? v.currentTime : 0;
            return JSON.stringify({
                hasVideo: true,
                playing: !v.paused && !v.ended,
                currentTime: cur,
                duration: dur,
                muted: !!v.muted,
                rate: (typeof v.playbackRate === 'number' && isFinite(v.playbackRate)) ? v.playbackRate : 1,
                videoWidth: v.videoWidth || 0,
                videoHeight: v.videoHeight || 0,
                title: rawTitle,
                artist: artist,
                album: album,
                artworkUrl: artworkUrl
            });
        })();
    """.trimIndent()

    fun buildMediaStatePollScript(): String = MEDIA_STATE_POLL_SCRIPT

    fun buildPlayPauseScript(): String = """
        (function() {
            var v = $ACTIVE_VIDEO_JS;
            if (!v) return 'NO_VIDEO';
            if (v.paused || v.ended) {
                v.play().catch(function(){});
                return 'PLAYING';
            } else {
                v.pause();
                return 'PAUSED';
            }
        })();
    """.trimIndent()

    fun buildPlayScript(): String = """
        (function() {
            var h = window.__krypticMediaHandlers && window.__krypticMediaHandlers.play;
            if (typeof h === 'function') {
                try { h({ action: 'play' }); return 'HANDLER_PLAY'; } catch (e) {}
            }
            var v = $ACTIVE_VIDEO_JS;
            if (!v) return 'NO_VIDEO';
            if (v.paused || v.ended) {
                v.play().catch(function(){});
            }
            return 'PLAYING';
        })();
    """.trimIndent()

    fun buildPauseScript(): String = """
        (function() {
            var h = window.__krypticMediaHandlers && window.__krypticMediaHandlers.pause;
            if (typeof h === 'function') {
                try { h({ action: 'pause' }); return 'HANDLER_PAUSE'; } catch (e) {}
            }
            var v = $ACTIVE_VIDEO_JS;
            if (!v) return 'NO_VIDEO';
            v.pause();
            return 'PAUSED';
        })();
    """.trimIndent()

    fun buildSkipNextScript(): String = """
        (function() {
            var h = window.__krypticMediaHandlers && window.__krypticMediaHandlers.nexttrack;
            if (typeof h === 'function') {
                try { h({ action: 'nexttrack' }); return 'HANDLER_NEXT'; } catch (e) {}
            }
            var selectors = [
                'ytmusic-player-bar tp-yt-paper-icon-button#next-button',
                'ytmusic-player-bar tp-yt-paper-icon-button.next-button',
                'ytmusic-player-bar button.next-button',
                'ytmusic-player-bar .next-button',
                '.ytp-next-button',
                'button[aria-label*="Next song" i]',
                'button[aria-label*="Next track" i]',
                'button[aria-label*="Next video" i]',
                'tp-yt-paper-icon-button[aria-label*="Next" i]',
                'button[aria-label="Next" i]',
                'button[title*="Next" i]'
            ];
            for (var i = 0; i < selectors.length; i++) {
                var nodes = document.querySelectorAll(selectors[i]);
                for (var j = 0; j < nodes.length; j++) {
                    var el = nodes[j];
                    if (!el || el.disabled || el.hidden || el.getAttribute('aria-disabled') === 'true') continue;
                    var target = el.querySelector && el.querySelector('button') ? el.querySelector('button') : el;
                    if (target.disabled || target.getAttribute('aria-disabled') === 'true') continue;
                    var rect = (typeof el.getBoundingClientRect === 'function') ? el.getBoundingClientRect() : { width: 1, height: 1 };
                    if (rect.width === 0 && rect.height === 0) continue;
                    try {
                        target.dispatchEvent(new MouseEvent('click', { bubbles: true, cancelable: true, view: window }));
                    } catch (e) {
                        if (typeof target.click === 'function') target.click();
                    }
                    return 'CLICKED_NEXT';
                }
            }
            var v = $ACTIVE_VIDEO_JS;
            if (v) {
                var dur = (typeof v.duration === 'number' && isFinite(v.duration) && v.duration > 0) ? v.duration : Number.MAX_SAFE_INTEGER;
                v.currentTime = Math.max(0, Math.min(dur, (v.currentTime || 0) + 10));
                return 'SEEK_FWD';
            }
            return 'NO_VIDEO';
        })();
    """.trimIndent()

    fun buildSkipPreviousScript(): String = """
        (function() {
            var h = window.__krypticMediaHandlers && window.__krypticMediaHandlers.previoustrack;
            if (typeof h === 'function') {
                try { h({ action: 'previoustrack' }); return 'HANDLER_PREV'; } catch (e) {}
            }
            var selectors = [
                'ytmusic-player-bar tp-yt-paper-icon-button#previous-button',
                'ytmusic-player-bar tp-yt-paper-icon-button.previous-button',
                'ytmusic-player-bar button.previous-button',
                'ytmusic-player-bar .previous-button',
                '.ytp-prev-button',
                'button[aria-label*="Previous song" i]',
                'button[aria-label*="Previous track" i]',
                'button[aria-label*="Previous video" i]',
                'tp-yt-paper-icon-button[aria-label*="Previous" i]',
                'button[aria-label="Previous" i]',
                'button[title*="Previous" i]'
            ];
            for (var i = 0; i < selectors.length; i++) {
                var nodes = document.querySelectorAll(selectors[i]);
                for (var j = 0; j < nodes.length; j++) {
                    var el = nodes[j];
                    if (!el || el.disabled || el.hidden || el.getAttribute('aria-disabled') === 'true') continue;
                    var target = el.querySelector && el.querySelector('button') ? el.querySelector('button') : el;
                    if (target.disabled || target.getAttribute('aria-disabled') === 'true') continue;
                    var rect = (typeof el.getBoundingClientRect === 'function') ? el.getBoundingClientRect() : { width: 1, height: 1 };
                    if (rect.width === 0 && rect.height === 0) continue;
                    try {
                        target.dispatchEvent(new MouseEvent('click', { bubbles: true, cancelable: true, view: window }));
                    } catch (e) {
                        if (typeof target.click === 'function') target.click();
                    }
                    return 'CLICKED_PREV';
                }
            }
            var v = $ACTIVE_VIDEO_JS;
            if (v) {
                v.currentTime = Math.max(0, (v.currentTime || 0) - 10);
                return 'SEEK_BACK';
            }
            return 'NO_VIDEO';
        })();
    """.trimIndent()

    fun buildSeekToScript(seconds: Double): String {
        val safeSec = seconds.coerceAtLeast(0.0)
        return """
            (function() {
                var h = window.__krypticMediaHandlers && window.__krypticMediaHandlers.seekto;
                if (typeof h === 'function') {
                    try { h({ action: 'seekto', seekTime: $safeSec }); return 'HANDLER_SEEK'; } catch (e) {}
                }
                var v = $ACTIVE_VIDEO_JS;
                if (!v) return 'NO_VIDEO';
                var dur = (typeof v.duration === 'number' && isFinite(v.duration) && v.duration > 0) ? v.duration : $safeSec;
                v.currentTime = Math.max(0, Math.min(dur, $safeSec));
                return 'SEEKED';
            })();
        """.trimIndent()
    }

    fun buildSkipByScript(deltaSec: Double): String = """
        (function() {
            var v = $ACTIVE_VIDEO_JS;
            if (!v) return;
            var dur = (typeof v.duration === 'number' && isFinite(v.duration) && v.duration > 0) ? v.duration : Number.MAX_SAFE_INTEGER;
            v.currentTime = Math.max(0, Math.min(dur, (v.currentTime || 0) + ($deltaSec)));
        })();
    """.trimIndent()

    fun buildToggleMuteScript(): String = """
        (function() {
            var v = $ACTIVE_VIDEO_JS;
            if (!v) return;
            v.muted = !v.muted;
        })();
    """.trimIndent()

    fun buildSetPlaybackRateScript(rate: Float): String {
        val safeRate = rate.coerceIn(0.5f, 2.5f)
        return """
            (function() {
                var v = $ACTIVE_VIDEO_JS;
                if (!v) return;
                v.playbackRate = $safeRate;
            })();
        """.trimIndent()
    }

    fun formatRelativeTime(timestampMs: Long): String {
        val diff = (System.currentTimeMillis() - timestampMs).coerceAtLeast(0L)
        val minutes = diff / 60_000L
        val hours = minutes / 60L
        val days = hours / 24L
        return when {
            minutes < 1 -> "Just now"
            minutes < 60 -> "${minutes}m ago"
            hours < 24 -> "${hours}h ago"
            days == 1L -> "Yesterday"
            days < 7 -> "${days}d ago"
            else -> "${days / 7}w ago"
        }
    }
}

package com.example.util

import android.net.Uri
import com.example.data.SearchEngine
import java.net.URI
import java.net.URLEncoder

enum class VideoAspectMode {
    FIT,
    FILL,
    ZOOM;

    fun next(): VideoAspectMode = when (this) {
        FILL -> ZOOM
        ZOOM -> FIT
        FIT -> FILL
    }
}

object UrlUtils {

    const val YOUTUBE_MOBILE_URL = "https://m.youtube.com"
    const val YOUTUBE_DESKTOP_URL = "https://www.youtube.com"

    const val MOBILE_USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

    const val DESKTOP_USER_AGENT =
        "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

    fun resolveInput(raw: String, searchEngine: SearchEngine): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return YOUTUBE_MOBILE_URL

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

    private fun aspectCssRule(mode: VideoAspectMode): String = when (mode) {
        VideoAspectMode.FIT ->
            "object-fit: contain !important; transform: none !important; transform-origin: center center !important;"
        VideoAspectMode.FILL ->
            "object-fit: cover !important; width: 100vw !important; height: 100vh !important; max-width: none !important; max-height: none !important; top: 0 !important; left: 0 !important; transform: none !important; transform-origin: center center !important;"
        VideoAspectMode.ZOOM ->
            "object-fit: cover !important; width: 100vw !important; height: 100vh !important; max-width: none !important; max-height: none !important; top: 0 !important; left: 0 !important; transform: scale(1.34) !important; transform-origin: center center !important;"
    }

    /**
     * Applies Fit / Fill / Zoom directly onto active HTML5 <video> elements inside native
     * fullscreen (without scaling YouTube's player controls off-screen!).
     */
    fun buildApplyAspectScript(mode: VideoAspectMode): String {
        val videoRule = aspectCssRule(mode)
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
                    '.html5-video-player.ytp-fullscreen .html5-video-container { width: 100vw !important; height: 100vh !important; top: 0 !important; left: 0 !important; overflow: hidden !important; } ' +
                    'video:fullscreen, video:-webkit-full-screen { $videoRule }';
                var videos = document.querySelectorAll('video');
                videos.forEach(function(v) {
                    v.classList.add('kryptic-fs-video');
                    v.style.setProperty('object-fit', '${if (mode == VideoAspectMode.FIT) "contain" else "cover"}', 'important');
                    v.style.setProperty('transform', '${if (mode == VideoAspectMode.ZOOM) "scale(1.34)" else "none"}', 'important');
                    v.style.setProperty('transform-origin', 'center center', 'important');
                    if ('${mode.name}' !== 'FIT') {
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
        return """
            (function() {
                var styleId = 'parkplay-cinema-style';
                var existing = document.getElementById(styleId);
                if (existing) {
                    existing.remove();
                    var vids = document.querySelectorAll('video');
                    vids.forEach(function(v) {
                        v.classList.remove('parkplay-cinema-video');
                        ['object-fit','transform','transform-origin','width','height','top','left','max-width','max-height'].forEach(function(prop) {
                            v.style.removeProperty(prop);
                        });
                    });
                    return 'EXITED';
                }
                var style = document.createElement('style');
                style.id = styleId;
                style.innerHTML =
                    'video.parkplay-cinema-video { position: fixed !important; inset: 0 !important; z-index: 2147483647 !important; background: #000 !important; $videoRule } ' +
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

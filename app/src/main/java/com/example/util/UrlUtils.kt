package com.example.util

import android.net.Uri
import com.example.data.SearchEngine
import java.net.URI
import java.net.URLEncoder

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

        // Treat as URL if it looks like a domain (contains dot, no spaces)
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

    /**
     * Expands the currently playing HTML5 video element to fill the entire viewport,
     * useful on sites or mobile YouTube layouts where the native fullscreen button is small.
     */
    fun buildExpandVideoScript(objectFitCover: Boolean): String {
        val fitMode = if (objectFitCover) "cover" else "contain"
        return """
            (function() {
                var styleId = 'parkplay-cinema-style';
                var existing = document.getElementById(styleId);
                if (existing) {
                    existing.remove();
                    var vids = document.querySelectorAll('video');
                    vids.forEach(function(v) {
                        v.style.objectFit = 'contain';
                        v.classList.remove('parkplay-cinema-video');
                    });
                    return 'EXITED';
                }
                var style = document.createElement('style');
                style.id = styleId;
                style.innerHTML = 'video.parkplay-cinema-video { position: fixed !important; top: 0 !important; left: 0 !important; width: 100vw !important; height: 100vh !important; z-index: 2147483647 !important; background: #000 !important; object-fit: $fitMode !important; } body { overflow: hidden !important; background: #000 !important; }';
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
                // Fallback: try YouTube fullscreen button
                var fsBtn = document.querySelector('.ytp-fullscreen-button, button[aria-label*="Full screen" i], button[aria-label*="fullscreen" i]');
                if (fsBtn) {
                    fsBtn.click();
                    return 'CLICKED_FS';
                }
                return 'NO_VIDEO';
            })();
        """.trimIndent()
    }

    fun buildUpdateFitScript(objectFitCover: Boolean): String {
        val fitMode = if (objectFitCover) "cover" else "contain"
        return """
            (function() {
                var v = document.querySelector('video.parkplay-cinema-video') || document.querySelector('video');
                if (v) { v.style.objectFit = '$fitMode'; }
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

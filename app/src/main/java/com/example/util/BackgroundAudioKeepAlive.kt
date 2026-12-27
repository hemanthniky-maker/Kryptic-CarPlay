package com.example.util

import android.content.Context
import android.view.View
import android.webkit.WebView

/**
 * WebView subclass that keeps YouTube / YouTube Music audio pipelines active when the phone
 * screen locks instead of signaling window-hidden pause to Chromium's media renderer.
 */
class BackgroundAwareWebView(context: Context) : WebView(context) {
    @Volatile
    var keepAudioAliveInBackground: Boolean = false

    override fun onWindowVisibilityChanged(visibility: Int) {
        if (keepAudioAliveInBackground && visibility != View.VISIBLE) {
            super.onWindowVisibilityChanged(View.VISIBLE)
        } else {
            super.onWindowVisibilityChanged(visibility)
        }
    }
}

object BackgroundAudioKeepAlive {

    fun isYouTubeOrMusicUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val lower = url.lowercase()
        return lower.contains("youtube.com") || lower.contains("youtu.be")
    }

    /**
     * Document-start Page Visibility API override scoped strictly to YouTube & YouTube Music
     * so they do not auto-pause when the phone screen locks or switches away.
     */
    fun buildVisibilityKeepAliveScript(): String = """
        (function() {
            if (window.__krypticVisibilityPatched) return;
            window.__krypticVisibilityPatched = true;
            try {
                Object.defineProperty(document, 'hidden', { get: function() { return false; }, configurable: true });
                Object.defineProperty(document, 'webkitHidden', { get: function() { return false; }, configurable: true });
                Object.defineProperty(document, 'visibilityState', { get: function() { return 'visible'; }, configurable: true });
                Object.defineProperty(document, 'webkitVisibilityState', { get: function() { return 'visible'; }, configurable: true });
            } catch (e) {}
            ['visibilitychange', 'webkitvisibilitychange', 'pagehide'].forEach(function(evt) {
                try {
                    window.addEventListener(evt, function(e) {
                        e.stopImmediatePropagation();
                    }, true);
                    document.addEventListener(evt, function(e) {
                        e.stopImmediatePropagation();
                    }, true);
                } catch (e) {}
            });
        })();
    """.trimIndent()
}

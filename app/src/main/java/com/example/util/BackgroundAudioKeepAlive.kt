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
     * Document-start Page Visibility keep-alive + official Web MediaSession handler capture
     * scoped strictly to YouTube & YouTube Music so lock-screen audio stays active and
     * Next / Previous / Play / Pause / Seek trigger the site's native internal handlers.
     */
    fun buildVisibilityKeepAliveScript(): String = """
        (function() {
            if (!window.__krypticVisibilityPatched) {
                window.__krypticVisibilityPatched = true;
                try {
                    Object.defineProperty(document, 'hidden', { get: function() { return false; }, configurable: true });
                    Object.defineProperty(document, 'webkitHidden', { get: function() { return false; }, configurable: true });
                    Object.defineProperty(document, 'visibilityState', { get: function() { return 'visible'; }, configurable: true });
                    Object.defineProperty(document, 'webkitVisibilityState', { get: function() { return 'visible'; }, configurable: true });
                } catch (e) {}
                ['visibilitychange', 'webkitvisibilitychange'].forEach(function(evt) {
                    try {
                        window.addEventListener(evt, function(e) {
                            e.stopImmediatePropagation();
                        }, true);
                        document.addEventListener(evt, function(e) {
                            e.stopImmediatePropagation();
                        }, true);
                    } catch (e) {}
                });
            }

            if (!window.__krypticMediaSessionHooked) {
                window.__krypticMediaSessionHooked = true;
                window.__krypticMediaHandlers = window.__krypticMediaHandlers || {};
                try {
                    var ms = navigator && navigator.mediaSession;
                    if (ms && typeof ms.setActionHandler === 'function') {
                        var origSetHandler = ms.setActionHandler.bind(ms);
                        ms.setActionHandler = function(action, handler) {
                            if (action) {
                                if (typeof handler === 'function') {
                                    window.__krypticMediaHandlers[action] = handler;
                                } else {
                                    delete window.__krypticMediaHandlers[action];
                                }
                            }
                            return origSetHandler(action, handler);
                        };
                    }
                } catch (e) {}
            }
        })();
    """.trimIndent()
}

package com.example.util

import android.webkit.JavascriptInterface
import org.json.JSONObject

enum class CarKeyboardFieldKind {
    TEXT,
    EMAIL,
    PASSWORD,
    NUMBER,
    URL,
    SEARCH;

    companion object {
        fun fromRaw(raw: String?): CarKeyboardFieldKind = when (raw?.lowercase()) {
            "email" -> EMAIL
            "password" -> PASSWORD
            "number", "tel" -> NUMBER
            "url" -> URL
            "search" -> SEARCH
            else -> TEXT
        }
    }
}

enum class CarKeyboardTarget {
    WEB_INPUT,
    URL_BAR
}

data class CarKeyboardState(
    val isVisible: Boolean = false,
    val fieldKind: CarKeyboardFieldKind = CarKeyboardFieldKind.TEXT,
    val currentText: String = "",
    val isPasswordVisible: Boolean = false,
    val target: CarKeyboardTarget = CarKeyboardTarget.WEB_INPUT
)

/**
 * Privacy-safe WebView JavascriptInterface bridge for notifying Compose when editable inputs
 * (including Google Sign-In's animated SPA password step) gain focus or change type.
 * Never logs or persists any input text.
 */
class KrypticKeyboardJsBridge(
    private val onInputFocused: (kind: CarKeyboardFieldKind, currentValue: String, isAutoSpawn: Boolean) -> Unit,
    private val onInputTypeChanged: (kind: CarKeyboardFieldKind, currentValue: String) -> Unit
) {
    @JavascriptInterface
    fun notifyInputFocused(rawKind: String?, currentValue: String?, isAutoSpawn: Boolean) {
        val kind = CarKeyboardFieldKind.fromRaw(rawKind)
        onInputFocused(kind, currentValue ?: "", isAutoSpawn)
    }

    @JavascriptInterface
    fun notifyInputTypeChanged(rawKind: String?, currentValue: String?) {
        val kind = CarKeyboardFieldKind.fromRaw(rawKind)
        onInputTypeChanged(kind, currentValue ?: "")
    }
}

object WebInputBridge {

    const val JS_INTERFACE_NAME = "krypticKeyboardBridge"

    /**
     * Installs an SPA-aware capture-phase input & password watcher (with MutationObserver,
     * Shadow DOM composedPath, same-origin iframe scanning, and history hooks) so Google Sign-In's
     * Email -> Password transition and "Show password" toggles are caught immediately.
     */
    fun buildInputBridgeScript(): String = """
        (function() {
            if (window.__krypticInputBridgeInstalled) {
                if (typeof window.__krypticCheckActive === 'function') window.__krypticCheckActive(false);
                return;
            }
            window.__krypticInputBridgeInstalled = true;
            window.__krypticActiveEl = null;
            window.__krypticLastType = '';
            window.__krypticLastPwdNotified = null;

            function isEditable(el) {
                if (!el || !el.tagName) return false;
                var tag = el.tagName.toUpperCase();
                if (tag === 'TEXTAREA') return !el.disabled && !el.readOnly;
                if (tag === 'INPUT') {
                    var t = (el.getAttribute('type') || 'text').toLowerCase();
                    var blocked = ['button','submit','reset','checkbox','radio','hidden','file','range','color','image'];
                    return blocked.indexOf(t) === -1 && !el.disabled && !el.readOnly;
                }
                if (el.isContentEditable) return true;
                return false;
            }

            function classifyField(el) {
                if (!el) return 'text';
                var tag = (el.tagName || '').toUpperCase();
                var rawType = (el.getAttribute && (el.getAttribute('type') || '')).toLowerCase();
                var name = (el.getAttribute && (el.getAttribute('name') || '')).toLowerCase();
                var auto = (el.getAttribute && (el.getAttribute('autocomplete') || '')).toLowerCase();
                var id = (el.getAttribute && (el.getAttribute('id') || '')).toLowerCase();

                if (rawType === 'password' || name === 'passwd' || name === 'password' ||
                    auto.indexOf('password') !== -1 || id.indexOf('passwd') !== -1) {
                    return 'password';
                }
                if (rawType === 'email' || name === 'identifier' || name === 'email' ||
                    auto === 'username' || auto === 'email') {
                    return 'email';
                }
                if (rawType === 'search' || name === 'search_query' || name === 'q' ||
                    (el.getAttribute && (el.getAttribute('role') || '').toLowerCase() === 'combobox')) {
                    return 'search';
                }
                if (rawType === 'url') return 'url';
                if (rawType === 'number' || rawType === 'tel' || name === 'totppin' || auto === 'one-time-code') {
                    return 'number';
                }
                if (tag === 'INPUT' || tag === 'TEXTAREA' || el.isContentEditable) return 'text';
                return 'text';
            }

            function readValue(el) {
                if (!el) return '';
                if (el.isContentEditable && el.tagName !== 'INPUT' && el.tagName !== 'TEXTAREA') {
                    return el.textContent || '';
                }
                return typeof el.value === 'string' ? el.value : '';
            }

            function isVisible(el) {
                if (!el || !el.getBoundingClientRect) return false;
                var r = el.getBoundingClientRect();
                if (r.width <= 0 || r.height <= 0) return false;
                var cs = window.getComputedStyle(el);
                return cs.visibility !== 'hidden' && cs.display !== 'none' && parseFloat(cs.opacity || '1') > 0.05;
            }

            function observeActiveType(el) {
                if (window.__krypticTypeObserver) {
                    try { window.__krypticTypeObserver.disconnect(); } catch (e) {}
                }
                if (!el || !window.MutationObserver) return;
                window.__krypticTypeObserver = new MutationObserver(function() {
                    if (window.__krypticActiveEl !== el) return;
                    var nextKind = classifyField(el);
                    if (nextKind !== window.__krypticLastType) {
                        window.__krypticLastType = nextKind;
                        try {
                            window.$JS_INTERFACE_NAME.notifyInputTypeChanged(nextKind, readValue(el));
                        } catch (e) {}
                    }
                });
                try {
                    window.__krypticTypeObserver.observe(el, { attributes: true, attributeFilter: ['type', 'aria-label'] });
                } catch (e) {}
            }

            function handleEditable(el, isAutoSpawn) {
                if (!isEditable(el)) return;
                window.__krypticActiveEl = el;
                var kind = classifyField(el);
                window.__krypticLastType = kind;
                observeActiveType(el);
                try {
                    window.$JS_INTERFACE_NAME.notifyInputFocused(kind, readValue(el), !!isAutoSpawn);
                } catch (e) {}
            }

            function extractEditableFromEvent(ev) {
                var path = (typeof ev.composedPath === 'function') ? ev.composedPath() : [ev.target];
                for (var i = 0; i < path.length; i++) {
                    var node = path[i];
                    if (isEditable(node)) return node;
                }
                return null;
            }

            function attachDocListeners(doc) {
                if (!doc || doc.__krypticListenersAttached) return;
                doc.__krypticListenersAttached = true;

                doc.addEventListener('focusin', function(ev) {
                    var el = extractEditableFromEvent(ev);
                    if (el) handleEditable(el, false);
                }, true);

                doc.addEventListener('pointerup', function(ev) {
                    var el = extractEditableFromEvent(ev);
                    if (el) handleEditable(el, false);
                }, true);

                doc.addEventListener('click', function(ev) {
                    var el = extractEditableFromEvent(ev);
                    if (el) handleEditable(el, false);
                }, true);
            }

            function scanForPasswordAndFrames(isAutoSpawn) {
                var docs = [document];
                try {
                    document.querySelectorAll('iframe').forEach(function(frame) {
                        try {
                            if (frame.contentDocument) {
                                attachDocListeners(frame.contentDocument);
                                docs.push(frame.contentDocument);
                            }
                        } catch (e) {}
                    });
                } catch (e) {}

                var active = document.activeElement;
                if (isEditable(active) && isVisible(active)) {
                    var ak = classifyField(active);
                    if (ak === 'password' && window.__krypticLastPwdNotified !== active) {
                        window.__krypticLastPwdNotified = active;
                        handleEditable(active, true);
                        return;
                    }
                }

                for (var d = 0; d < docs.length; d++) {
                    var pwds = docs[d].querySelectorAll(
                        'input[type="password"], input[name="Passwd"], input[name="password"], input[autocomplete="current-password"], input[autocomplete="new-password"]'
                    );
                    for (var i = 0; i < pwds.length; i++) {
                        var p = pwds[i];
                        if (isEditable(p) && isVisible(p)) {
                            if (isAutoSpawn && window.__krypticLastPwdNotified === p) continue;
                            window.__krypticLastPwdNotified = p;
                            handleEditable(p, true);
                            return;
                        }
                    }
                }
            }

            window.__krypticCheckActive = function(autoSpawn) {
                scanForPasswordAndFrames(autoSpawn);
            };

            attachDocListeners(document);

            var timer = null;
            var domObserver = new MutationObserver(function() {
                if (timer) clearTimeout(timer);
                timer = setTimeout(function() {
                    scanForPasswordAndFrames(true);
                }, 180);
            });
            try {
                domObserver.observe(document.documentElement || document, {
                    childList: true,
                    subtree: true,
                    attributes: true,
                    attributeFilter: ['type', 'style', 'class', 'hidden']
                });
            } catch (e) {}

            ['pushState', 'replaceState'].forEach(function(method) {
                var orig = history[method];
                if (typeof orig === 'function') {
                    history[method] = function() {
                        var res = orig.apply(this, arguments);
                        setTimeout(function() {
                            window.__krypticLastPwdNotified = null;
                            scanForPasswordAndFrames(true);
                        }, 220);
                        return res;
                    };
                }
            });
            window.addEventListener('popstate', function() {
                setTimeout(function() {
                    window.__krypticLastPwdNotified = null;
                    scanForPasswordAndFrames(true);
                }, 220);
            });

            // Immediate check for password screens already mounted on initial load
            setTimeout(function() { scanForPasswordAndFrames(true); }, 250);
        })();
    """.trimIndent()

    /**
     * Writes text directly into the active DOM input via native setter + bubbling Input/Change
     * events so Google Sign-In (Wiz/Polymer) and YouTube accept the value cleanly.
     */
    fun buildApplyInputValueScript(value: String): String {
        val quoted = JSONObject.quote(value)
        return """
            (function() {
                var el = window.__krypticActiveEl || document.activeElement;
                if (!el || (!el.tagName)) return;
                if (el.isContentEditable && el.tagName !== 'INPUT' && el.tagName !== 'TEXTAREA') {
                    el.focus();
                    el.textContent = $quoted;
                    el.dispatchEvent(new InputEvent('input', { bubbles: true, cancelable: true, data: $quoted }));
                    el.dispatchEvent(new Event('change', { bubbles: true }));
                    return;
                }
                var proto = el.tagName.toUpperCase() === 'TEXTAREA'
                    ? window.HTMLTextAreaElement.prototype
                    : window.HTMLInputElement.prototype;
                var setter = Object.getOwnPropertyDescriptor(proto, 'value');
                try { el.focus(); } catch (e) {}
                if (setter && setter.set) {
                    setter.set.call(el, $quoted);
                } else {
                    el.value = $quoted;
                }
                try {
                    var len = ($quoted).length;
                    if (typeof el.setSelectionRange === 'function') {
                        el.setSelectionRange(len, len);
                    }
                } catch (e) {}
                try {
                    el.dispatchEvent(new InputEvent('input', { bubbles: true, cancelable: true, inputType: 'insertText' }));
                } catch (e) {
                    el.dispatchEvent(new Event('input', { bubbles: true }));
                }
                el.dispatchEvent(new Event('change', { bubbles: true }));
            })();
        """.trimIndent()
    }

    /**
     * Dispatches Enter key events and clicks Google's #passwordNext / #identifierNext or active submit button.
     */
    fun buildSubmitInputScript(): String = """
        (function() {
            var el = window.__krypticActiveEl || document.activeElement;
            if (el) {
                ['keydown', 'keypress', 'keyup'].forEach(function(type) {
                    el.dispatchEvent(new KeyboardEvent(type, {
                        key: 'Enter',
                        code: 'Enter',
                        keyCode: 13,
                        which: 13,
                        bubbles: true,
                        cancelable: true
                    }));
                });
            }
            var nextBtn = document.querySelector('#passwordNext button, #identifierNext button, button[jsname="LgbsSe"][type="button"], input[type="submit"], button[type="submit"]');
            if (nextBtn) {
                nextBtn.click();
                return 'CLICKED';
            }
            var form = (el && el.form) ? el.form : document.querySelector('form');
            if (form) {
                if (typeof form.requestSubmit === 'function') {
                    form.requestSubmit();
                } else {
                    form.submit();
                }
                return 'SUBMITTED';
            }
            return 'ENTER_ONLY';
        })();
    """.trimIndent()

    fun buildFocusActiveInputScript(): String = """
        (function() {
            var el = window.__krypticActiveEl;
            if (el && typeof el.focus === 'function') {
                el.focus();
                return true;
            }
            var cand = document.querySelector('input[type="password"], input[name="Passwd"], input[type="email"], input[name="identifier"], input[type="search"], input[type="text"], textarea');
            if (cand && typeof cand.focus === 'function') {
                window.__krypticActiveEl = cand;
                cand.focus();
                return true;
            }
            return false;
        })();
    """.trimIndent()
}

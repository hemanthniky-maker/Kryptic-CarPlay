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
    val isFieldAttached: Boolean = false,
    val currentText: String = "",
    val isPasswordVisible: Boolean = false,
    val target: CarKeyboardTarget = CarKeyboardTarget.WEB_INPUT
)

/**
 * Privacy-safe WebView JavascriptInterface bridge for notifying Compose when REAL visible
 * editable inputs gain focus or change type (strictly ignoring Google's hidden decoy inputs).
 * Never logs or persists any input text.
 */
class KrypticKeyboardJsBridge(
    private val onInputFocused: (kind: CarKeyboardFieldKind, currentValue: String) -> Unit,
    private val onInputTypeChanged: (kind: CarKeyboardFieldKind, currentValue: String) -> Unit,
    private val onSearchSubmitted: () -> Unit = {}
) {
    @JavascriptInterface
    fun notifyInputFocused(rawKind: String?, currentValue: String?) {
        val kind = CarKeyboardFieldKind.fromRaw(rawKind)
        onInputFocused(kind, currentValue ?: "")
    }

    @JavascriptInterface
    fun notifyInputTypeChanged(rawKind: String?, currentValue: String?) {
        val kind = CarKeyboardFieldKind.fromRaw(rawKind)
        onInputTypeChanged(kind, currentValue ?: "")
    }

    @JavascriptInterface
    fun notifySearchSubmitted() {
        onSearchSubmitted()
    }
}

object WebInputBridge {

    const val JS_INTERFACE_NAME = "krypticKeyboardBridge"

    private const val SHARED_HELPERS_JS = """
        function __kIsDecoyOrBlocked(el) {
            if (!el || !el.tagName) return true;
            var tag = el.tagName.toUpperCase();
            if (el.disabled || el.readOnly) return true;
            var name = ((el.getAttribute && el.getAttribute('name')) || '').toLowerCase();
            var id = ((el.getAttribute && el.getAttribute('id')) || '').toLowerCase();
            var ariaHidden = ((el.getAttribute && el.getAttribute('aria-hidden')) || '').toLowerCase();
            var tabIndexAttr = el.getAttribute ? el.getAttribute('tabindex') : null;
            if (name === 'hiddenpassword' || name.indexOf('hidden') !== -1) return true;
            if (id.indexOf('hidden') !== -1) return true;
            if (ariaHidden === 'true') return true;
            if (tabIndexAttr === '-1' && el !== document.activeElement) return true;
            if (tag === 'INPUT') {
                var t = ((el.getAttribute && el.getAttribute('type')) || 'text').toLowerCase();
                var blocked = ['button','submit','reset','checkbox','radio','hidden','file','range','color','image'];
                if (blocked.indexOf(t) !== -1) return true;
                return false;
            }
            if (tag === 'TEXTAREA') return false;
            if (el.isContentEditable) return false;
            return true;
        }

        function __kIsVisibleOnScreen(el) {
            if (!el || !el.getBoundingClientRect) return false;
            if (!document.contains(el) && el.ownerDocument === document) return false;
            var r = el.getBoundingClientRect();
            if (r.width < 24 || r.height < 14) return false;
            var win = el.ownerDocument ? (el.ownerDocument.defaultView || window) : window;
            if (r.right <= 4 || r.bottom <= 4 || r.left >= win.innerWidth - 4 || r.top >= win.innerHeight - 4) {
                return false;
            }
            var cur = el;
            while (cur && cur.nodeType === 1) {
                var cs = win.getComputedStyle(cur);
                if (cs.display === 'none' || cs.visibility === 'hidden' || parseFloat(cs.opacity || '1') <= 0.05) {
                    return false;
                }
                cur = cur.parentElement;
            }
            return true;
        }

        function __kClassify(el) {
            if (!el) return 'text';
            var rawType = ((el.getAttribute && el.getAttribute('type')) || '').toLowerCase();
            var name = ((el.getAttribute && el.getAttribute('name')) || '').toLowerCase();
            var auto = ((el.getAttribute && el.getAttribute('autocomplete')) || '').toLowerCase();
            var id = ((el.getAttribute && el.getAttribute('id')) || '').toLowerCase();
            if (rawType === 'password' || name === 'passwd' || name === 'password' ||
                auto.indexOf('password') !== -1 || id.indexOf('passwd') !== -1) {
                return 'password';
            }
            if (rawType === 'email' || name === 'identifier' || name === 'email' ||
                auto === 'username' || auto === 'email') {
                return 'email';
            }
            if (rawType === 'search' || name === 'search_query' || name === 'q' ||
                ((el.getAttribute && el.getAttribute('role')) || '').toLowerCase() === 'combobox') {
                return 'search';
            }
            if (rawType === 'url') return 'url';
            if (rawType === 'number' || rawType === 'tel' || name === 'totppin' || auto === 'one-time-code') {
                return 'number';
            }
            return 'text';
        }

        function __kReadValue(el) {
            if (!el) return '';
            if (el.isContentEditable && el.tagName !== 'INPUT' && el.tagName !== 'TEXTAREA') {
                return el.textContent || '';
            }
            return typeof el.value === 'string' ? el.value : '';
        }

        function __kCollectDocs() {
            var docs = [document];
            try {
                document.querySelectorAll('iframe').forEach(function(frame) {
                    try {
                        if (frame.contentDocument) docs.push(frame.contentDocument);
                    } catch (e) {}
                });
            } catch (e) {}
            return docs;
        }

        function __kResolveTarget() {
            var docs = __kCollectDocs();
            // 1. Currently focused truly visible input
            for (var d = 0; d < docs.length; d++) {
                var act = docs[d].activeElement;
                if (act && !__kIsDecoyOrBlocked(act) && __kIsVisibleOnScreen(act)) {
                    window.__krypticActiveEl = act;
                    return act;
                }
            }
            // 2. Last user-tapped truly visible input (never a hidden decoy!)
            var last = window.__krypticActiveEl;
            if (last && !__kIsDecoyOrBlocked(last) && __kIsVisibleOnScreen(last)) {
                return last;
            }
            // 3. Best visible on-screen editable fallback
            var selectors = [
                'input[name="Passwd"]',
                'input[autocomplete="current-password"]',
                'input[type="password"]',
                'input[type="email"]',
                'input[name="identifier"]',
                'input[type="search"]',
                'input[name="search_query"]',
                'input[type="text"]',
                'textarea',
                '[contenteditable="true"]'
            ];
            for (var s = 0; s < selectors.length; s++) {
                for (var j = 0; j < docs.length; j++) {
                    var list = docs[j].querySelectorAll(selectors[s]);
                    for (var i = 0; i < list.length; i++) {
                        var cand = list[i];
                        if (!__kIsDecoyOrBlocked(cand) && __kIsVisibleOnScreen(cand)) {
                            window.__krypticActiveEl = cand;
                            return cand;
                        }
                    }
                }
            }
            return null;
        }
    """

    /**
     * Installs capture-phase focusin/pointerup/click listeners across the page and same-origin
     * iframes. Strictly ignores Google's hiddenPassword decoy and never overwrites focus in the
     * background.
     */
    fun buildInputBridgeScript(): String = """
        (function() {
            if (window.__krypticInputBridgeInstalled) return;
            window.__krypticInputBridgeInstalled = true;
            window.__krypticActiveEl = null;
            window.__krypticLastType = '';

            $SHARED_HELPERS_JS

            function observeActiveType(el) {
                if (window.__krypticTypeObserver) {
                    try { window.__krypticTypeObserver.disconnect(); } catch (e) {}
                }
                if (!el || !window.MutationObserver) return;
                window.__krypticTypeObserver = new MutationObserver(function() {
                    if (window.__krypticActiveEl !== el) return;
                    var nextKind = __kClassify(el);
                    if (nextKind !== window.__krypticLastType) {
                        window.__krypticLastType = nextKind;
                        try {
                            window.$JS_INTERFACE_NAME.notifyInputTypeChanged(nextKind, __kReadValue(el));
                        } catch (e) {}
                    }
                });
                try {
                    window.__krypticTypeObserver.observe(el, { attributes: true, attributeFilter: ['type'] });
                } catch (e) {}
            }

            function handleUserFocus(ev) {
                var t = ev && ev.target;
                if (t && t.tagName && ev.type !== 'focusin') {
                    var fastTag = t.tagName.toUpperCase();
                    if (fastTag !== 'INPUT' && fastTag !== 'TEXTAREA' && !t.isContentEditable) return;
                }
                var path = (typeof ev.composedPath === 'function') ? ev.composedPath() : [t];
                for (var i = 0; i < path.length; i++) {
                    var el = path[i];
                    if (!el || !el.tagName) continue;
                    var tag = el.tagName.toUpperCase();
                    if (tag !== 'INPUT' && tag !== 'TEXTAREA' && !el.isContentEditable) continue;
                    if (!__kIsDecoyOrBlocked(el) && __kIsVisibleOnScreen(el)) {
                        window.__krypticActiveEl = el;
                        var kind = __kClassify(el);
                        window.__krypticLastType = kind;
                        observeActiveType(el);
                        try {
                            window.$JS_INTERFACE_NAME.notifyInputFocused(kind, __kReadValue(el));
                        } catch (e) {}
                        return;
                    }
                }
            }

            function dismissKeyboardAfterSubmit(el) {
                try {
                    if (el && typeof el.blur === 'function') el.blur();
                    if (document.activeElement && typeof document.activeElement.blur === 'function') {
                        document.activeElement.blur();
                    }
                } catch (e) {}
                try {
                    window.$JS_INTERFACE_NAME.notifySearchSubmitted();
                } catch (e) {}
            }

            function handleSearchSubmit(ev) {
                dismissKeyboardAfterSubmit(ev.target);
            }

            function handleEnterKey(ev) {
                if (ev.key === 'Enter' || ev.keyCode === 13) {
                    var target = ev.target;
                    var kind = __kClassify(target);
                    if (kind === 'search' || (target && target.form)) {
                        setTimeout(function() { dismissKeyboardAfterSubmit(target); }, 60);
                    }
                }
            }

            function attachDocListeners(doc) {
                if (!doc || doc.__krypticListenersAttached) return;
                doc.__krypticListenersAttached = true;
                doc.addEventListener('focusin', handleUserFocus, true);
                doc.addEventListener('click', handleUserFocus, { capture: true, passive: true });
                doc.addEventListener('submit', handleSearchSubmit, true);
                doc.addEventListener('keydown', handleEnterKey, true);
            }

            attachDocListeners(document);

            // Attach listeners lazily to same-origin iframes (never run a subtree MutationObserver on SPAs like YouTube)
            setTimeout(function() {
                __kCollectDocs().forEach(attachDocListeners);
            }, 1500);
        })();
    """.trimIndent()

    /**
     * Resolves and binds the real visible input (strictly ignoring hiddenPassword decoys),
     * returning JSON { attached, kind, value } for the keyboard's Ready / Tap a box badge.
     */
    fun buildInspectAndBindActiveScript(): String = """
        (function() {
            $SHARED_HELPERS_JS
            var target = __kResolveTarget();
            if (!target) {
                return JSON.stringify({ attached: false, kind: 'text', value: '' });
            }
            try { target.focus(); } catch (e) {}
            return JSON.stringify({
                attached: true,
                kind: __kClassify(target),
                value: __kReadValue(target)
            });
        })();
    """.trimIndent()

    /**
     * Writes text directly into the real visible DOM input via native value setter + bubbling
     * Input/Change events so Google Sign-In (Wiz/Polymer) and YouTube accept the value cleanly.
     */
    fun buildApplyInputValueScript(value: String): String {
        val quoted = JSONObject.quote(value)
        return """
            (function() {
                $SHARED_HELPERS_JS
                var el = __kResolveTarget();
                if (!el || !el.tagName) return false;
                var win = el.ownerDocument ? (el.ownerDocument.defaultView || window) : window;
                try { el.focus(); } catch (e) {}
                if (el.isContentEditable && el.tagName !== 'INPUT' && el.tagName !== 'TEXTAREA') {
                    el.textContent = $quoted;
                    el.dispatchEvent(new win.InputEvent('input', { bubbles: true, cancelable: true, data: $quoted }));
                    el.dispatchEvent(new win.Event('change', { bubbles: true }));
                    return true;
                }
                var proto = el.tagName.toUpperCase() === 'TEXTAREA'
                    ? win.HTMLTextAreaElement.prototype
                    : win.HTMLInputElement.prototype;
                var setter = Object.getOwnPropertyDescriptor(proto, 'value');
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
                    el.dispatchEvent(new win.InputEvent('input', { bubbles: true, cancelable: true, inputType: 'insertText', data: $quoted }));
                } catch (e) {
                    el.dispatchEvent(new win.Event('input', { bubbles: true }));
                }
                el.dispatchEvent(new win.Event('change', { bubbles: true }));
                return true;
            })();
        """.trimIndent()
    }

    /**
     * Dispatches Enter key events and clicks only VISIBLE Google #passwordNext / #identifierNext
     * or submit buttons.
     */
    fun buildSubmitInputScript(): String = """
        (function() {
            $SHARED_HELPERS_JS
            var el = __kResolveTarget();
            var win = (el && el.ownerDocument && el.ownerDocument.defaultView) ? el.ownerDocument.defaultView : window;
            if (el) {
                ['keydown', 'keypress', 'keyup'].forEach(function(type) {
                    el.dispatchEvent(new win.KeyboardEvent(type, {
                        key: 'Enter',
                        code: 'Enter',
                        keyCode: 13,
                        which: 13,
                        bubbles: true,
                        cancelable: true
                    }));
                });
            }
            var btns = document.querySelectorAll('#passwordNext button, #identifierNext button, button[type="submit"], input[type="submit"]');
            for (var i = 0; i < btns.length; i++) {
                var b = btns[i];
                if (__kIsVisibleOnScreen(b)) {
                    b.click();
                    return 'CLICKED';
                }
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
            $SHARED_HELPERS_JS
            var el = __kResolveTarget();
            if (el && typeof el.focus === 'function') {
                el.focus();
                return true;
            }
            return false;
        })();
    """.trimIndent()
}

package com.example.browser

import android.content.Context
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import org.mozilla.geckoview.ContentBlocking
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoRuntimeSettings
import org.mozilla.geckoview.StorageController
import org.mozilla.geckoview.WebExtension
import org.mozilla.geckoview.WebExtensionController
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/**
 * Process-wide GeckoView runtime owning the official bundled uBlock Origin extension
 * and the lightweight Kryptic CarPlay native messaging bridge extension.
 */
object GeckoRuntimeHolder {

    private const val TAG = "GeckoRuntimeHolder"
    private const val UBLOCK_ID = "uBlock0@raymondhill.net"
    private const val UBLOCK_URI = "resource://android/assets/ublock_origin/"
    private const val BRIDGE_ID = "kryptic-bridge@krypticcarplay.app"
    private const val BRIDGE_URI = "resource://android/assets/kryptic_bridge/"
    private const val BRIDGE_NATIVE_APP = "kryptic_bridge"

    @Volatile
    private var runtime: GeckoRuntime? = null

    @Volatile
    private var uBlockExtension: WebExtension? = null

    @Volatile
    private var bridgePort: WebExtension.Port? = null

    @Volatile
    private var desiredAdBlockerEnabled: Boolean = true

    private val requestIdGen = AtomicInteger(1)
    private val pendingCallbacks = ConcurrentHashMap<Int, (JSONObject?) -> Unit>()

    private val _isUBlockReady = MutableStateFlow(false)
    val isUBlockReady: StateFlow<Boolean> = _isUBlockReady.asStateFlow()

    private val _isUBlockEnabled = MutableStateFlow(true)
    val isUBlockEnabled: StateFlow<Boolean> = _isUBlockEnabled.asStateFlow()

    interface BridgeEventListener {
        fun onInputFocused(kind: String, value: String)
        fun onInputTypeChanged(kind: String, value: String)
        fun onSearchSubmitted()
    }

    @Volatile
    var eventListener: BridgeEventListener? = null

    @Synchronized
    fun getOrCreate(context: Context): GeckoRuntime {
        runtime?.let { return it }

        val appContext = context.applicationContext
        val contentBlocking = ContentBlocking.Settings.Builder()
            // Let the real uBlock Origin extension handle all network/cosmetic/scriptlet blocking cleanly
            .antiTracking(ContentBlocking.AntiTracking.NONE)
            .safeBrowsing(ContentBlocking.SafeBrowsing.NONE)
            .build()

        val settings = GeckoRuntimeSettings.Builder()
            .javaScriptEnabled(true)
            .aboutConfigEnabled(false)
            .consoleOutput(false)
            .automaticFontSizeAdjustment(true)
            .contentBlocking(contentBlocking)
            .build()

        val created = GeckoRuntime.create(appContext, settings)
        runtime = created

        installUBlockOrigin(created)
        installBridgeExtension(created)

        return created
    }

    private fun installUBlockOrigin(geckoRuntime: GeckoRuntime) {
        runCatching {
            geckoRuntime.webExtensionController
                .ensureBuiltIn(UBLOCK_URI, UBLOCK_ID)
                .accept(
                    { ext ->
                        uBlockExtension = ext
                        _isUBlockReady.value = ext != null
                        Log.i(TAG, "uBlock Origin ready: ${ext?.id} v${ext?.metaData?.version}")
                        applyUBlockEnabledState(geckoRuntime, ext, desiredAdBlockerEnabled)
                    },
                    { err ->
                        _isUBlockReady.value = false
                        Log.e(TAG, "Failed to install uBlock Origin", err)
                    }
                )
        }.onFailure { err ->
            Log.e(TAG, "Exception installing uBlock Origin", err)
        }
    }

    private fun installBridgeExtension(geckoRuntime: GeckoRuntime) {
        runCatching {
            geckoRuntime.webExtensionController
                .ensureBuiltIn(BRIDGE_URI, BRIDGE_ID)
                .accept(
                    { ext ->
                        if (ext == null) return@accept
                        ext.setMessageDelegate(object : WebExtension.MessageDelegate {
                            override fun onConnect(port: WebExtension.Port) {
                                bridgePort = port
                                port.setDelegate(object : WebExtension.PortDelegate {
                                    override fun onPortMessage(
                                        message: Any,
                                        port: WebExtension.Port
                                    ) {
                                        handleIncomingMessage(message)
                                    }

                                    override fun onDisconnect(port: WebExtension.Port) {
                                        if (bridgePort === port) {
                                            bridgePort = null
                                        }
                                        failPendingCallbacks()
                                    }
                                })
                            }
                        }, BRIDGE_NATIVE_APP)
                        Log.i(TAG, "Kryptic bridge extension ready: ${ext.id}")
                    },
                    { err ->
                        Log.e(TAG, "Failed to install Kryptic bridge extension", err)
                    }
                )
        }.onFailure { err ->
            Log.e(TAG, "Exception installing Kryptic bridge extension", err)
        }
    }

    private fun handleIncomingMessage(message: Any) {
        val json = when (message) {
            is JSONObject -> message
            is String -> runCatching { JSONObject(message) }.getOrNull()
            else -> null
        } ?: return

        val eventName = json.optString("event", "")
        if (eventName.isNotEmpty()) {
            val listener = eventListener ?: return
            when (eventName) {
                "inputFocused" -> listener.onInputFocused(
                    json.optString("kind", "text"),
                    json.optString("value", "")
                )
                "inputTypeChanged" -> listener.onInputTypeChanged(
                    json.optString("kind", "text"),
                    json.optString("value", "")
                )
                "searchSubmitted" -> listener.onSearchSubmitted()
            }
            return
        }

        val id = json.optInt("id", -1)
        if (id > 0) {
            pendingCallbacks.remove(id)?.invoke(json)
        }
    }

    private fun failPendingCallbacks() {
        val entries = pendingCallbacks.entries.toList()
        entries.forEach { (id, cb) ->
            pendingCallbacks.remove(id)
            cb(null)
        }
    }

    fun sendCommand(
        action: String,
        args: JSONObject? = null,
        onResult: ((JSONObject?) -> Unit)? = null
    ) {
        val port = bridgePort
        if (port == null) {
            onResult?.invoke(null)
            return
        }
        val id = requestIdGen.getAndIncrement()
        if (onResult != null) {
            pendingCallbacks[id] = onResult
        }
        val payload = JSONObject().apply {
            put("id", id)
            put("action", action)
            if (args != null) put("args", args)
        }
        runCatching {
            port.postMessage(payload)
        }.onFailure {
            pendingCallbacks.remove(id)?.invoke(null)
        }
    }

    fun setAdBlockerEnabled(enabled: Boolean) {
        desiredAdBlockerEnabled = enabled
        _isUBlockEnabled.value = enabled
        val geckoRuntime = runtime ?: return
        val ext = uBlockExtension ?: return
        applyUBlockEnabledState(geckoRuntime, ext, enabled)
    }

    private fun applyUBlockEnabledState(
        geckoRuntime: GeckoRuntime,
        ext: WebExtension?,
        enabled: Boolean
    ) {
        if (ext == null) return
        runCatching {
            val task = if (enabled) {
                geckoRuntime.webExtensionController.enable(
                    ext,
                    WebExtensionController.EnableSource.USER
                )
            } else {
                geckoRuntime.webExtensionController.disable(
                    ext,
                    WebExtensionController.EnableSource.USER
                )
            }
            task.accept(
                { _isUBlockEnabled.value = enabled },
                { err -> Log.e(TAG, "Failed to toggle uBlock Origin=$enabled", err) }
            )
        }
    }

    fun clearCache(onDone: (() -> Unit)? = null) {
        val geckoRuntime = runtime
        if (geckoRuntime == null) {
            onDone?.invoke()
            return
        }
        runCatching {
            geckoRuntime.storageController
                .clearData(StorageController.ClearFlags.ALL_CACHES)
                .accept({ onDone?.invoke() }, { onDone?.invoke() })
        }.onFailure { onDone?.invoke() }
    }

    fun clearCookiesAndCache(onDone: (() -> Unit)? = null) {
        val geckoRuntime = runtime
        if (geckoRuntime == null) {
            onDone?.invoke()
            return
        }
        runCatching {
            geckoRuntime.storageController
                .clearData(
                    StorageController.ClearFlags.COOKIES or
                        StorageController.ClearFlags.SITE_DATA or
                        StorageController.ClearFlags.ALL_CACHES
                )
                .accept({ onDone?.invoke() }, { onDone?.invoke() })
        }.onFailure { onDone?.invoke() }
    }
}

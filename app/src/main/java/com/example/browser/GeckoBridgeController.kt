package com.example.browser

import com.example.ui.state.VideoPlayerState
import com.example.util.CarKeyboardFieldKind
import com.example.util.VideoAspectMode
import org.json.JSONObject

/**
 * Typed Kotlin helpers over the GeckoView kryptic_bridge native messaging port.
 */
object GeckoBridgeController {

    fun pollMediaState(onUpdate: (VideoPlayerState) -> Unit) {
        GeckoRuntimeHolder.sendCommand("pollMedia") { response ->
            if (response == null || !response.optBoolean("ok", false)) return@sendCommand
            val data = response.optJSONObject("result") ?: return@sendCommand
            onUpdate(
                VideoPlayerState(
                    hasActiveVideo = data.optBoolean("hasVideo", false),
                    isPlaying = data.optBoolean("playing", false),
                    currentTimeSec = data.optDouble("currentTime", 0.0).takeIf { it.isFinite() } ?: 0.0,
                    durationSec = data.optDouble("duration", 0.0).takeIf { it.isFinite() } ?: 0.0,
                    isMuted = data.optBoolean("muted", false),
                    playbackRate = data.optDouble("rate", 1.0).toFloat().takeIf { it.isFinite() } ?: 1.0f,
                    videoWidth = data.optInt("videoWidth", 0),
                    videoHeight = data.optInt("videoHeight", 0),
                    videoTitle = data.optString("title", ""),
                    videoArtist = data.optString("artist", ""),
                    videoAlbum = data.optString("album", ""),
                    artworkUrl = data.optString("artworkUrl", "")
                )
            )
        }
    }

    fun play(onDone: (() -> Unit)? = null) {
        GeckoRuntimeHolder.sendCommand("play") { onDone?.invoke() }
    }

    fun pause(onDone: (() -> Unit)? = null) {
        GeckoRuntimeHolder.sendCommand("pause") { onDone?.invoke() }
    }

    fun playPause(onDone: (() -> Unit)? = null) {
        GeckoRuntimeHolder.sendCommand("playPause") { onDone?.invoke() }
    }

    fun skipNext(onDone: (() -> Unit)? = null) {
        GeckoRuntimeHolder.sendCommand("skipNext") { onDone?.invoke() }
    }

    fun skipPrevious(onDone: (() -> Unit)? = null) {
        GeckoRuntimeHolder.sendCommand("skipPrev") { onDone?.invoke() }
    }

    fun seekTo(seconds: Double, onDone: (() -> Unit)? = null) {
        GeckoRuntimeHolder.sendCommand(
            "seekTo",
            JSONObject().put("seconds", seconds.coerceAtLeast(0.0))
        ) { onDone?.invoke() }
    }

    fun skipBy(deltaSec: Double, onDone: (() -> Unit)? = null) {
        GeckoRuntimeHolder.sendCommand(
            "skipBy",
            JSONObject().put("deltaSec", deltaSec)
        ) { onDone?.invoke() }
    }

    fun toggleMute(onDone: (() -> Unit)? = null) {
        GeckoRuntimeHolder.sendCommand("toggleMute") { onDone?.invoke() }
    }

    fun setPlaybackRate(rate: Float, onDone: (() -> Unit)? = null) {
        GeckoRuntimeHolder.sendCommand(
            "setRate",
            JSONObject().put("rate", rate.coerceIn(0.5f, 2.5f).toDouble())
        ) { onDone?.invoke() }
    }

    fun applyAspectMode(mode: VideoAspectMode) {
        GeckoRuntimeHolder.sendCommand(
            "applyAspect",
            JSONObject().put("mode", mode.name)
        )
    }

    fun clearAspectMode() {
        GeckoRuntimeHolder.sendCommand("clearAspect")
    }

    fun toggleExpandVideo(mode: VideoAspectMode, onResult: (String) -> Unit) {
        GeckoRuntimeHolder.sendCommand(
            "expandVideo",
            JSONObject().put("mode", mode.name)
        ) { response ->
            onResult(response?.optString("result", "") ?: "")
        }
    }

    fun pauseAllMedia() {
        GeckoRuntimeHolder.sendCommand("pauseAll")
    }

    fun blurActive() {
        GeckoRuntimeHolder.sendCommand("blurActive")
    }

    fun inspectInput(
        onResult: (attached: Boolean, kind: CarKeyboardFieldKind, value: String) -> Unit
    ) {
        GeckoRuntimeHolder.sendCommand("inspectInput") { response ->
            val data = response?.optJSONObject("result")
            if (data == null) {
                onResult(false, CarKeyboardFieldKind.TEXT, "")
            } else {
                onResult(
                    data.optBoolean("attached", false),
                    CarKeyboardFieldKind.fromRaw(data.optString("kind", "text")),
                    data.optString("value", "")
                )
            }
        }
    }

    fun applyInputValue(value: String) {
        GeckoRuntimeHolder.sendCommand(
            "applyInput",
            JSONObject().put("value", value)
        )
    }

    fun submitInput() {
        GeckoRuntimeHolder.sendCommand("submitInput")
    }

    fun focusInput(onDone: (() -> Unit)? = null) {
        GeckoRuntimeHolder.sendCommand("focusInput") { onDone?.invoke() }
    }
}

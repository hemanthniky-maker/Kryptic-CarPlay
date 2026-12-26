package com.example.util

import android.content.Context
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.text.TextOutput
import com.example.data.VideoDecoderMode
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.NextRenderersFactory
import java.util.ArrayList
import java.util.concurrent.atomic.AtomicLong

/**
 * Custom NextLib FFmpeg renderers factory that supports MX Player-style HW / HW+ / SW modes
 * and live subtitle timestamp shifting (works for both embedded MKV/ASS/SRT and external files).
 */
@OptIn(UnstableApi::class)
class SubtitleOffsetRenderersFactory(
    context: Context,
    decoderMode: VideoDecoderMode,
    private val subtitleOffsetMs: AtomicLong
) : NextRenderersFactory(context) {

    init {
        val extMode = when (decoderMode) {
            VideoDecoderMode.HW -> DefaultRenderersFactory.EXTENSION_RENDERER_MODE_OFF
            VideoDecoderMode.HW_PLUS -> DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON
            VideoDecoderMode.SW -> DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER
        }
        setExtensionRendererMode(extMode)
        setEnableDecoderFallback(true)
    }

    override fun buildTextRenderers(
        context: Context,
        output: TextOutput,
        outputLooper: Looper,
        extensionRendererMode: Int,
        out: ArrayList<Renderer>
    ) {
        val startIndex = out.size
        super.buildTextRenderers(context, output, outputLooper, extensionRendererMode, out)
        for (i in startIndex until out.size) {
            out[i] = OffsetTextRenderer(out[i], subtitleOffsetMs)
        }
    }
}

@OptIn(UnstableApi::class)
private class OffsetTextRenderer(
    private val delegate: Renderer,
    private val offsetMs: AtomicLong
) : Renderer by delegate {

    override fun render(positionUs: Long, elapsedRealtimeUs: Long) {
        val shiftUs = offsetMs.get() * 1000L
        delegate.render((positionUs - shiftUs).coerceAtLeast(0L), elapsedRealtimeUs)
    }

    override fun resetPosition(positionUs: Long, joining: Boolean) {
        val shiftUs = offsetMs.get() * 1000L
        delegate.resetPosition((positionUs - shiftUs).coerceAtLeast(0L), joining)
    }
}

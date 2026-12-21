package com.zplayer.offline.media

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.media3.exoplayer.ForwardingRenderer
import androidx.media3.exoplayer.text.TextOutput
import java.util.concurrent.atomic.AtomicLong
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.audio.AudioRendererEventListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.video.VideoRendererEventListener
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.FfmpegAudioRenderer
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.FfmpegVideoRenderer

@androidx.annotation.OptIn(UnstableApi::class)
internal fun playbackRenderers(context: Context, mode: DecoderMode, subtitleOffset: AtomicLong): DefaultRenderersFactory {
    val codecSelector = when (mode) {
        DecoderMode.HW -> object : MediaCodecSelector {
            override fun getDecoderInfos(
                mimeType: String,
                requiresSecureDecoder: Boolean,
                requiresTunnelingDecoder: Boolean,
            ) = MediaCodecSelector.DEFAULT
                .getDecoderInfos(mimeType, requiresSecureDecoder, requiresTunnelingDecoder)
                .sortedByDescending { it.hardwareAccelerated }
        }
        DecoderMode.HW_PLUS -> MediaCodecSelector.DEFAULT
        DecoderMode.SOFTWARE -> MediaCodecSelector.PREFER_SOFTWARE
    }
    val factory = PlaybackRenderersFactory(context, mode == DecoderMode.SOFTWARE, subtitleOffset)
    // Media3 already queues asynchronously on Android 12+. Use the same pipeline
    // for older MediaCodec devices, especially for high frame rate recordings.
    if (mode != DecoderMode.SOFTWARE && android.os.Build.VERSION.SDK_INT < 31) {
        factory.forceEnableMediaCodecAsynchronousQueueing()
    }
    return factory
        .setMediaCodecSelector(codecSelector)
        .setEnableDecoderFallback(true)
}

@androidx.annotation.OptIn(UnstableApi::class)
private class PlaybackRenderersFactory(context: Context, private val software: Boolean,
    private val subtitleOffset: AtomicLong) : DefaultRenderersFactory(context) {
    override fun buildTextRenderers(context: Context, output: TextOutput, outputLooper: Looper,
        extensionRendererMode: Int, out: ArrayList<Renderer>) {
        val first = out.size
        super.buildTextRenderers(context, output, outputLooper, extensionRendererMode, out)
        // Change only the caption clock. A positive offset displays cues later.
        for (index in first until out.size) {
            out[index] = object : ForwardingRenderer(out[index]) {
                override fun render(positionUs: Long, elapsedRealtimeUs: Long) {
                    super.render(positionUs - subtitleOffset.get(), elapsedRealtimeUs)
                }
            }
        }
    }

    override fun buildVideoRenderers(
        context: Context, extensionRendererMode: Int, mediaCodecSelector: MediaCodecSelector,
        enableDecoderFallback: Boolean, eventHandler: Handler, eventListener: VideoRendererEventListener,
        allowedVideoJoiningTimeMs: Long, out: ArrayList<Renderer>,
    ) {
        if (software) out.add(FfmpegVideoRenderer(allowedVideoJoiningTimeMs, eventHandler, eventListener, MAX_DROPPED_VIDEO_FRAME_COUNT_TO_NOTIFY))
        super.buildVideoRenderers(context, extensionRendererMode, mediaCodecSelector, enableDecoderFallback,
            eventHandler, eventListener, allowedVideoJoiningTimeMs, out)
    }

    override fun buildAudioRenderers(
        context: Context, extensionRendererMode: Int, mediaCodecSelector: MediaCodecSelector,
        enableDecoderFallback: Boolean, audioSink: AudioSink, eventHandler: Handler,
        eventListener: AudioRendererEventListener, out: ArrayList<Renderer>,
    ) {
        if (software) out.add(FfmpegAudioRenderer(eventHandler, eventListener, audioSink))
        super.buildAudioRenderers(context, extensionRendererMode, mediaCodecSelector, enableDecoderFallback,
            audioSink, eventHandler, eventListener, out)
    }
}

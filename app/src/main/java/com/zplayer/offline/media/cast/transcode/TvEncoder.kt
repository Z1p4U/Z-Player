package com.zplayer.offline.media.cast.transcode

import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import androidx.media3.common.Format
import androidx.media3.common.util.UnstableApi
import androidx.media3.decoder.VideoDecoderOutputBuffer
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.Closeable
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.roundToInt

/** MediaCodec is used only for the outgoing TV stream. No phone playback settings change. */
@androidx.annotation.OptIn(UnstableApi::class)
internal class TvEncoder private constructor(format: MediaFormat, private val width: Int = 0,
    private val height: Int = 0, private val sampleRate: Int = 0, private val channels: Int = 0) : Closeable {
    private val codec = MediaCodec.createEncoderByType(requireNotNull(format.getString(MediaFormat.KEY_MIME)))
    private val info = MediaCodec.BufferInfo()
    private var headers = byteArrayOf()
    private var lastUs = 0L
    private val scaler = YuvScaler()

    init {
        try {
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            codec.start()
        } catch (failure: Exception) {
            codec.release()
            throw failure
        }
    }

    suspend fun videoFrame(frame: VideoDecoderOutputBuffer, time: Long, send: suspend (EncodedSample) -> Unit) {
        val index = input(send)
        val image = checkNotNull(codec.getInputImage(index))
        scaler.copy(frame, image)
        codec.queueInputBuffer(index, 0, width * height * 3 / 2, time, 0)
        lastUs = time
        drain(false, send)
    }

    suspend fun audioFrame(pcm: ByteBuffer, time: Long, sourceChannels: Int, send: suspend (EncodedSample) -> Unit) {
        pcm.order(ByteOrder.nativeOrder())
        var samples = 0
        while (pcm.remaining() >= 2 * sourceChannels) {
            val index = input(send)
            val out = checkNotNull(codec.getInputBuffer(index)).order(ByteOrder.nativeOrder())
            out.clear()
            val count = minOf(out.remaining() / (2 * channels), pcm.remaining() / (2 * sourceChannels))
            require(count > 0)
            if (sourceChannels == channels) {
                val limit = pcm.limit()
                pcm.limit(pcm.position() + count * channels * 2)
                out.put(pcm)
                pcm.limit(limit)
            } else {
                // Mix the center (usually dialogue) and surround channels into front left and right.
                repeat(count) {
                    val left = pcm.short.toInt()
                    val right = pcm.short.toInt()
                    val center = if (sourceChannels != 4) pcm.short.toInt() else 0
                    if (sourceChannels >= 6) pcm.short // LFE
                    val backL = if (sourceChannels >= 4) pcm.short.toInt() else 0
                    val backR = if (sourceChannels >= 4) pcm.short.toInt() else 0
                    if (sourceChannels > 6) pcm.position(pcm.position() + 2 * (sourceChannels - 6))
                    out.putShort(((left * 2 + center * 2 + backL) / 5).toShort())
                    out.putShort(((right * 2 + center * 2 + backR) / 5).toShort())
                }
            }
            lastUs = time + samples * 1_000_000L / sampleRate
            codec.queueInputBuffer(index, 0, out.position(), lastUs, 0)
            samples += count
            drain(false, send)
        }
    }

    private suspend fun input(send: suspend (EncodedSample) -> Unit): Int {
        repeat(800) {
            currentCoroutineContext().ensureActive()
            val index = codec.dequeueInputBuffer(5_000)
            if (index >= 0) return index
            drain(false, send)
        }
        error("Encoder stopped accepting frames")
    }

    suspend fun finish(send: suspend (EncodedSample) -> Unit) {
        codec.queueInputBuffer(input(send), 0, 0, lastUs + 1, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
        drain(true, send)
    }

    private suspend fun drain(finishing: Boolean, send: suspend (EncodedSample) -> Unit) {
        repeat(1000) {
            currentCoroutineContext().ensureActive()
            val index = codec.dequeueOutputBuffer(info, if (finishing) 5_000 else 0)
            when {
                index == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED && width > 0 -> {
                    val fmt = codec.outputFormat
                    headers = listOf("csd-0", "csd-1").mapNotNull { fmt.getByteBuffer(it)?.duplicate()?.bytes() }
                        .fold(byteArrayOf()) { all, part -> all + part }
                }
                index == MediaCodec.INFO_TRY_AGAIN_LATER -> if (!finishing) return
                index >= 0 -> {
                    val data = try {
                        if (info.size > 0) checkNotNull(codec.getOutputBuffer(index)).bytes() else null
                    } finally { codec.releaseOutputBuffer(index, false) }
                    if (data != null) {
                        if (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0) {
                            if (width > 0) headers = data
                        } else {
                            val key = width > 0 && info.flags and MediaCodec.BUFFER_FLAG_KEY_FRAME != 0
                            val bytes = when {
                                width == 0 -> adts(data.size, sampleRate, channels) + data
                                key -> headers + data
                                else -> data
                            }
                            send(EncodedSample(info.presentationTimeUs.coerceAtLeast(0), width > 0, key, bytes))
                        }
                    }
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) return
                }
            }
        }
        error("Encoder did not finish")
    }

    private fun ByteBuffer.bytes() = ByteArray(remaining()).also { get(it) }
    override fun close() = codec.release()

    companion object {
        fun video(source: Format): TvEncoder {
            val swap = source.rotationDegrees == 90 || source.rotationDegrees == 270
            val w = if (swap) source.height else source.width
            val h = if (swap) source.width else source.height
            require(w in 1..8192 && h in 1..8192 && w * h <= 4096 * 2160)
            val scale = minOf(1.0, 1280.0 / w, 720.0 / h)
            val width = ((w * scale / 16).roundToInt() * 16).coerceIn(96, 1280)
            val height = ((h * scale / 16).roundToInt() * 16).coerceIn(96, 720)
            return TvEncoder(MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible)
                setInteger(MediaFormat.KEY_BIT_RATE, (width * height * 3).coerceIn(500_000, 2_500_000))
                setInteger(MediaFormat.KEY_FRAME_RATE, (source.frameRate.takeIf { it > 0 } ?: 30f).roundToInt().coerceIn(1, 30))
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
                setInteger(MediaFormat.KEY_PROFILE, MediaCodecInfo.CodecProfileLevel.AVCProfileBaseline)
            }, width, height)
        }

        fun audio(source: Format): TvEncoder {
            val rate = source.sampleRate
            require(rate in aacRates && source.channelCount in 1..8)
            val channels = minOf(source.channelCount, 2)
            return TvEncoder(MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, rate, channels).apply {
                setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                setInteger(MediaFormat.KEY_BIT_RATE, channels * 64_000)
            }, sampleRate = rate, channels = channels)
        }
    }
}

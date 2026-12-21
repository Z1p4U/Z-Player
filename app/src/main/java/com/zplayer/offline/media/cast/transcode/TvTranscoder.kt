package com.zplayer.offline.media.cast.transcode

import android.content.Context
import android.media.MediaExtractor
import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.util.MediaFormatUtil
import androidx.media3.common.util.UnstableApi
import androidx.media3.decoder.Decoder
import androidx.media3.decoder.DecoderInputBuffer
import androidx.media3.decoder.DecoderOutputBuffer
import androidx.media3.inspector.MediaExtractorCompat
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.TvDecoders
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

/** Independent track readers avoid starving the video codec when audio packets arrive in bursts. */
@androidx.annotation.OptIn(UnstableApi::class)
internal class TvTranscoder(private val context: Context, private val uri: Uri, private val startMs: Long,
    private val audioLanguage: String?) {
    private val startUs = startMs * 1000

    suspend fun run(onSegment: suspend (Segment) -> Unit) = coroutineScope {
        // A small, bounded lead per track. Backpressure reaches both codecs if the TV is paused.
        val video = track(true).buffer(4).produceIn(this)
        val audio = track(false).buffer(8).produceIn(this)
        var v = video.receive()
        var a = audio.receiveCatching().getOrNull()
        val mux = TransportStream(a != null)
        while (true) {
            ensureActive()
            while (a != null && a.timeUs < v.timeUs) {
                mux.write(a)
                a = audio.receiveCatching().getOrNull()
            }
            mux.write(v)?.let { onSegment(it) }
            v = video.receiveCatching().getOrNull() ?: break
        }
        while (a != null && a.timeUs <= v.timeUs + 100_000L) {
            mux.write(a)
            a = audio.receiveCatching().getOrNull()
        }
        audio.cancel()
        onSegment(mux.finish())
    }

    private fun track(video: Boolean) = flow {
        val reader = MediaExtractorCompat(context)
        try {
            reader.setDataSource(uri, 0L)
            val tracks = (0 until reader.trackCount).map { index ->
                index to MediaFormatUtil.createFormatFromMediaFormat(reader.getTrackFormat(index))
            }.filter { it.second.sampleMimeType?.startsWith(if (video) "video/" else "audio/") == true }
            if (!video && tracks.isEmpty()) return@flow
            val (index, format) = (if (!video && audioLanguage != null)
                tracks.find { it.second.language == audioLanguage } else null) ?: tracks.first()
            reader.selectTrack(index)
            if (startUs > 0) reader.seekTo(startUs, MediaExtractorCompat.SEEK_TO_PREVIOUS_SYNC)
            val encoder = if (video) TvEncoder.video(format) else TvEncoder.audio(format)
            encoder.use {
                if (video) {
                    var nextFrameUs = 0L
                    decode(reader, TvDecoders.video(format)) { output ->
                        val time = output.timeUs - startUs
                        // Limit only converted TV output. Retain the original timestamps for variable frame rates.
                        if (time >= 0 && time + 2_000 >= nextFrameUs) {
                            encoder.videoFrame(output, time) { emit(it) }
                            nextFrameUs = time + 33_333
                        }
                    }
                } else {
                    decode(reader, TvDecoders.audio(format)) { output ->
                        if (output.timeUs >= startUs) encoder.audioFrame(checkNotNull(output.data),
                            output.timeUs - startUs, format.channelCount) { emit(it) }
                    }
                }
                encoder.finish { emit(it) }
            }
        } finally {
            reader.release()
        }
    }.flowOn(Dispatchers.IO)

    private suspend fun <T : DecoderOutputBuffer> decode(reader: MediaExtractorCompat,
        decoder: Decoder<DecoderInputBuffer, T, *>, frame: suspend (T) -> Unit) {
        try {
            var done = false
            var first = true
            var idleSince = System.nanoTime()
            while (true) {
                currentCoroutineContext().ensureActive()
                var progress = false
                if (!done) decoder.dequeueInputBuffer()?.let { input ->
                    input.clear()
                    val size = reader.sampleSize
                    if (size < 0L) {
                        input.addFlag(C.BUFFER_FLAG_END_OF_STREAM)
                        done = true
                    } else {
                        require(size <= 16L * 1024 * 1024)
                        val flags = reader.sampleFlags
                        require(flags and MediaExtractor.SAMPLE_FLAG_ENCRYPTED == 0)
                        input.ensureSpaceForWrite(size.toInt())
                        val data = checkNotNull(input.data)
                        check(reader.readSampleData(data, 0) == size.toInt())
                        data.position(size.toInt())
                        input.flip()
                        input.timeUs = reader.sampleTime
                        if (flags and MediaExtractor.SAMPLE_FLAG_SYNC != 0) input.addFlag(C.BUFFER_FLAG_KEY_FRAME)
                        if (first) input.addFlag(C.BUFFER_FLAG_FIRST_SAMPLE)
                        first = false
                        reader.advance()
                    }
                    decoder.queueInputBuffer(input)
                    progress = true
                }
                decoder.dequeueOutputBuffer()?.let { output ->
                    try {
                        if (output.isEndOfStream) return
                        frame(output)
                    } finally { output.release() }
                    progress = true
                }
                if (progress) idleSince = System.nanoTime()
                else {
                    check(System.nanoTime() - idleSince < 8_000_000_000L)
                    delay(1)
                }
            }
        } finally { decoder.release() }
    }
}

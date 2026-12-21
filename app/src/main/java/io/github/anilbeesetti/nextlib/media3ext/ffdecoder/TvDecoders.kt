package io.github.anilbeesetti.nextlib.media3ext.ffdecoder

import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.util.UnstableApi
import androidx.media3.decoder.*

/** Adapter for NextLib 0.19's package-private decoders. Keep library internals isolated here. */
@androidx.annotation.OptIn(UnstableApi::class)
internal object TvDecoders {
    fun video(format: Format): Decoder<DecoderInputBuffer, VideoDecoderOutputBuffer, *> {
        require(FfmpegLibrary.supportsFormat(requireNotNull(format.sampleMimeType)))
        return FfmpegVideoDecoder(5, 3, 256 * 1024, minOf(Runtime.getRuntime().availableProcessors(), 4), format)
            .apply { setOutputMode(C.VIDEO_OUTPUT_MODE_YUV) }
    }

    fun audio(format: Format): Decoder<DecoderInputBuffer, SimpleDecoderOutputBuffer, *> {
        require(FfmpegLibrary.supportsFormat(requireNotNull(format.sampleMimeType)))
        return FfmpegAudioDecoder(format, 6, 6, 32 * 1024, false)
    }
}

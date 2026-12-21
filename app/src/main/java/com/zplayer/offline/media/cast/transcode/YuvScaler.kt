package com.zplayer.offline.media.cast.transcode

import android.media.Image
import androidx.media3.common.util.UnstableApi
import androidx.media3.decoder.VideoDecoderOutputBuffer

/** Reuse scanlines and respect both planar and interleaved Android encoder strides. */
@androidx.annotation.OptIn(UnstableApi::class)
internal class YuvScaler {
    private val input = ByteArray(8192)
    private val columns = Array(3) { IntArray(1280) }
    private var sourceWidth = 0

    fun copy(frame: VideoDecoderOutputBuffer, destination: Image) {
        val data = checkNotNull(frame.yuvPlanes)
        val strides = checkNotNull(frame.yuvStrides)
        require(frame.width in 1..8192 && frame.height in 1..8192)
        for ((i, plane) in destination.planes.withIndex()) {
            val divisor = if (i == 0) 1 else 2
            val srcWidth = (frame.width + divisor - 1) / divisor
            val srcHeight = (frame.height + divisor - 1) / divisor
            val w = destination.width / divisor
            val h = destination.height / divisor
            val src = data[i].duplicate()
            val dst = plane.buffer
            val offset = dst.position()
            val step = plane.pixelStride
            val stride = plane.rowStride
            val xMap = columns[i]
            if (sourceWidth != frame.width) for (x in 0 until w) xMap[x] = x * srcWidth / w
            for (y in 0 until h) {
                val row = offset + y * stride
                src.position(y * srcHeight / h * strides[i])
                src.get(input, 0, srcWidth)
                if (step == 1) {
                    if (srcWidth > w) for (x in 0 until w) input[x] = input[xMap[x]]
                    if (srcWidth < w) for (x in w - 1 downTo 0) input[x] = input[xMap[x]]
                    dst.position(row)
                    dst.put(input, 0, w)
                } else {
                    for (x in 0 until w) dst.put(row + x * step, input[xMap[x]])
                }
            }
        }
        sourceWidth = frame.width
    }
}

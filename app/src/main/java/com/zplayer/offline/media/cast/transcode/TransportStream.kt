package com.zplayer.offline.media.cast.transcode

import java.io.ByteArrayOutputStream

internal data class EncodedSample(val timeUs: Long, val video: Boolean, val key: Boolean, val bytes: ByteArray)
internal data class Segment(val index: Int, val durationUs: Long, val bytes: ByteArray)
internal val aacRates = intArrayOf(96000, 88200, 64000, 48000, 44100, 32000, 24000, 22050, 16000, 12000, 11025, 8000, 7350)

internal fun adts(size: Int, rate: Int, channels: Int): ByteArray {
    val frequency = aacRates.indexOf(rate)
    val length = size + 7
    require(frequency >= 0 && length in 8..8191 && channels in 1..2)
    return byteArrayOf(0xff.toByte(), 0xf1.toByte(), (0x40 or (frequency shl 2)).toByte(),
        ((channels shl 6) or (length shr 11)).toByte(), (length shr 3).toByte(),
        ((length shl 5) or 31).toByte(), 0xfc.toByte())
}

/** One H.264 video and optional AAC-LC. Baseline has no B-frames, so DTS equals PTS.
 * Each segment starts on an IDR with PAT, PMT and decoder configuration. */
internal class TransportStream(audio: Boolean) {
    private val out = ByteArrayOutputStream(384 * 1024)
    private val packet = ByteArray(188)
    private val counters = IntArray(0x103)
    private var index = 0
    private var first = -1L
    private var last = 0L
    private var tablesAt = -1L
    private val pat = section(0, 0xb0, 13, 0, 1, 0xc1, 0, 0, 0, 1, 0xe1, 0)
    private val pmt = section(2, 0xb0, if (audio) 23 else 18, 0, 1, 0xc1, 0, 0, 0xe1, 1, 0xf0, 0,
        0x1b, 0xe1, 1, 0xf0, 0, *(if (audio) intArrayOf(0x0f, 0xe1, 2, 0xf0, 0) else intArrayOf()))

    private fun section(vararg values: Int): ByteArray {
        var crc = -1
        for (value in values) {
            crc = crc xor (value shl 24)
            repeat(8) { crc = (crc shl 1) xor if (crc < 0) 0x04c11db7 else 0 }
        }
        return byteArrayOf(0) + ByteArray(values.size) { values[it].toByte() } +
            ByteArray(4) { (crc ushr (24 - 8 * it)).toByte() }
    }

    fun write(sample: EncodedSample): Segment? {
        val time = sample.timeUs
        if (first < 0 && !sample.key) return null
        var ready: Segment? = null
        if (sample.key && (first < 0 || time - first >= 900_000)) {
            if (first >= 0) ready = segment(time)
            first = time
            tablesAt = -1L
        }
        if (tablesAt < 0 || time - tablesAt >= 100_000) {
            packets(0, pat)
            packets(0x100, pmt)
            tablesAt = time
        }
        last = maxOf(last, time)
        val pts = 90_000L + time * 9 / 100
        val size = if (sample.video) 0 else sample.bytes.size + 8
        val header = byteArrayOf(0, 0, 1, (if (sample.video) 0xe0 else 0xc0).toByte(),
            (size shr 8).toByte(), size.toByte(), 0x80.toByte(), 0x80.toByte(), 5,
            (0x21 or ((pts shr 29).toInt() and 14)).toByte(), (pts shr 22).toByte(),
            ((pts shr 14).toInt() or 1).toByte(), (pts shr 7).toByte(), ((pts.toInt() shl 1) or 1).toByte())
        if (sample.video) {
            // Access unit delimiter followed by Annex B NAL units from MediaCodec.
            packets(0x101, header + byteArrayOf(0,0,0,1,9,0xf0.toByte()) + sample.bytes, pts - 45_000L, sample.key)
        } else packets(0x102, header + sample.bytes)
        check(out.size() <= 4 * 1024 * 1024) { "Missing video keyframes" }
        return ready
    }

    private fun packets(pid: Int, data: ByteArray, clock: Long? = null, key: Boolean = false) {
        var offset = 0
        while (offset < data.size) {
            val pcr = clock != null && offset == 0
            val count = minOf(if (pcr) 176 else 184, data.size - offset)
            val padding = 184 - count
            packet[0] = 0x47
            packet[1] = ((pid shr 8) or if (offset == 0) 0x40 else 0).toByte()
            packet[2] = pid.toByte()
            packet[3] = ((if (padding > 0) 0x30 else 0x10) or (counters[pid]++ and 15)).toByte()
            if (padding > 0) packet[4] = (padding - 1).toByte()
            if (padding >= 2) {
                packet[5] = 0
                packet.fill((-1).toByte(), 6, 4 + padding)
                if (pcr) {
                    packet[5] = if (key) 0x50 else 0x10
                    for (i in 0..3) packet[6+i] = (clock shr (25 - i * 8)).toByte()
                    packet[10] = ((clock.toInt() shl 7) or 0x7e).toByte()
                    packet[11] = 0
                }
            }
            data.copyInto(packet, 4 + padding, offset, offset + count)
            out.write(packet)
            offset += count
        }
    }

    fun finish(): Segment {
        check(first >= 0)
        return segment(last + 33_333)
    }

    private fun segment(end: Long): Segment {
        val part = Segment(index++, end - first, out.toByteArray())
        out.reset()
        return part
    }
}

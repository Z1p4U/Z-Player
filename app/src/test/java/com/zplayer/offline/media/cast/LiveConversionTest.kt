package com.zplayer.offline.media.cast

import com.zplayer.offline.media.cast.transcode.*
import org.junit.Assert.*
import org.junit.Test

class LiveConversionTest {
    @Test fun retriesOnlyAPlaybackFailureAndOnlyOnce() {
        for (mode in StreamMode.entries) for (failure in TvFailure.entries) {
            assertEquals(mode == StreamMode.AUTO && failure == TvFailure.FORMAT,
                mode.shouldConvert(failure, false))
            assertFalse(mode.shouldConvert(failure, true))
        }
    }

    @Test fun playlistSlidesWithoutAnUnboundedMovieCache() {
        val window = SegmentWindow()
        assertNull(window.playlist(false))
        for (id in 0..21) window.publish(Segment(id, 1_250_000, byteArrayOf(42)))
        assertEquals(14, window.size())
        assertEquals(8, window.first())
        assertNull(window.read(7))
        assertNull(window.read(22))
        assertEquals(21, window.read(21)?.index)
        val list = String(window.playlist(false)!!)
        assertTrue(list.contains("#EXT-X-MEDIA-SEQUENCE:8\n"))
        assertTrue(list.contains("#EXTINF:1.2500,\n8.ts\n"))
        assertFalse(list.contains("#EXT-X-ENDLIST"))
        assertTrue(String(window.playlist(true)!!).endsWith("#EXT-X-ENDLIST\n"))
    }

    @Test fun mpegTransportHasProgramsKeyFramesAndFixedPackets() {
        val mux = TransportStream(true)
        val data = byteArrayOf(0, 0, 0, 1, 0x65) + ByteArray(450)
        assertNull(mux.write(EncodedSample(0, true, true, data)))
        mux.write(EncodedSample(10_000, false, false, adts(10, 48000, 2) + ByteArray(10)))
        val first = checkNotNull(mux.write(EncodedSample(1_000_000, true, true, data)))
        assertEquals(1_000_000L, first.durationUs)
        val last = mux.finish()
        for (segment in listOf(first, last)) {
            val bytes = segment.bytes
            assertEquals(0, bytes.size % 188)
            val packets = (bytes.indices step 188).map { i ->
                assertEquals(0x47, bytes[i].toInt())
                (bytes[i + 1].toInt() and 31) * 256 + (bytes[i + 2].toInt() and 255)
            }
            assertEquals(listOf(0, 256, 257), packets.take(3))
            if (segment.index == 0) assertEquals(258, packets.last())
        }
    }

    @Test fun aacHeadersMatchPayloadAndChannels() {
        val header = adts(1024, 48_000, 2)
        assertEquals(0x4c, header[2].toInt())
        assertEquals(2, (header[3].toInt() and 0xc0) shr 6)
        assertEquals(1031, ((header[3].toInt() and 3) shl 11) or
            ((header[4].toInt() and 255) shl 3) or ((header[5].toInt() and 255) shr 5))
        assertThrows(IllegalArgumentException::class.java) { adts(500, 123, 2) }
    }
}

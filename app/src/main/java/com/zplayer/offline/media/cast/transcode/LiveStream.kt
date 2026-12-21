package com.zplayer.offline.media.cast.transcode

import android.content.Context
import android.net.Uri
import android.util.Log
import kotlinx.coroutines.*
import java.io.Closeable
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger

/** One short, bounded window shared by repeat requests and probes. Encoding starts on GET. */
internal class LiveStream(context: Context, uri: Uri, startMs: Long, audioLanguage: String?) : Closeable {
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val window = SegmentWindow()
    @Volatile var failed = false
        private set
    @Volatile private var finished = false
    private val requested = AtomicInteger(-1)
    private val job = scope.launch(start = CoroutineStart.LAZY) {
        try {
            TvTranscoder(context, uri, startMs, audioLanguage).run { segment ->
                // Stop reading ahead when the receiver pauses or only probes the first few seconds.
                while (segment.index > requested.get() + 5) delay(80)
                window.publish(segment)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            failed = true
            Log.w("ZPlayerTV", "Conversion failed (${failure.javaClass.simpleName})", if (android.util.Log.isLoggable("ZPlayerTV", Log.DEBUG)) failure else null)
        } finally {
            finished = true
        }
    }

    fun playlist(): ByteArray? {
        job.start()
        while (!finished && scope.isActive && window.size() < 3) Thread.sleep(40)
        return if (failed) null else window.playlist(finished)
    }

    fun segment(id: Int): Segment? {
        if (id < 0 || id > window.next()) return null
        job.start()
        while (!finished && scope.isActive && id == window.next()) Thread.sleep(30)
        return window.read(id)?.also { requested.accumulateAndGet(id) { old, new -> maxOf(old, new) } }
    }

    fun first() = window.first()

    override fun close() {
        scope.cancel()
    }
}

internal class SegmentWindow {
    private val parts = ArrayDeque<Segment>()
    private var bytes = 0
    @Synchronized fun size() = parts.size
    @Synchronized fun first() = parts.firstOrNull()?.index ?: 0
    @Synchronized fun next() = (parts.lastOrNull()?.index ?: -1) + 1
    @Synchronized fun read(index: Int) = parts.getOrNull(index - first())

    @Synchronized fun publish(part: Segment) {
        require(part.index == next())
        parts.addLast(part)
        bytes += part.bytes.size
        while (parts.size > 14 || bytes > 12 * 1024 * 1024) bytes -= parts.removeFirst().bytes.size
    }

    @Synchronized fun playlist(finished: Boolean): ByteArray? {
        if (parts.isEmpty()) return null
        val sequence = first()
        return buildString {
            appendLine("#EXTM3U")
            appendLine("#EXT-X-VERSION:3")
            appendLine("#EXT-X-TARGETDURATION:3")
            appendLine("#EXT-X-MEDIA-SEQUENCE:$sequence")
            appendLine("#EXT-X-INDEPENDENT-SEGMENTS")
            if (sequence == 0) appendLine("#EXT-X-START:TIME-OFFSET=0.0")
            for (part in parts) {
                appendLine(String.format(Locale.US, "#EXTINF:%.4f,", part.durationUs / 1_000_000.0))
                appendLine("${part.index}.ts")
            }
            if (finished) appendLine("#EXT-X-ENDLIST")
        }.toByteArray()
    }
}

package com.zplayer.offline.media.cast

import android.content.Context
import com.zplayer.offline.media.cast.transcode.LiveStream
import android.net.Uri
import android.webkit.MimeTypeMap
import java.io.Closeable
import java.io.EOFException
import java.io.InputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.SynchronousQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/** A temporary, read-only URL for one video on the active local network. */
internal class LocalVideoServer private constructor(
    private val context: Context,
    private val uri: Uri,
    val length: Long,
    private val link: TvLink,
    private val target: InetAddress?,
    val mime: String,
    private val browser: Boolean,
    private val startMs: Long,
    private val live: LiveStream?,
) : Closeable {
    val converting get() = live != null
    val conversionFailed get() = live?.failed == true
    private val address = link.address
    @Volatile var contacted = false
        private set
    private val server = ServerSocket()
    private val clients = ConcurrentHashMap.newKeySet<Socket>()
    private val readers = ThreadPoolExecutor(0, 4, 15, TimeUnit.SECONDS, SynchronousQueue())
    private val token = buildString {
        val random = SecureRandom()
        val letters = "abcdefghijkmnpqrstuvwxyz23456789"
        repeat(if (browser) 12 else 28) { append(letters[random.nextInt(letters.length)]) }
    }
    private val path = "/$token"
    val url: String get() = "http://${address.hostAddress}:${server.localPort}$path"
    private val filePath = "$path/video" + when (mime) {
        "application/x-mpegURL" -> ".m3u8"
        "video/mp2t" -> ".ts"
        "video/mp4" -> ".mp4"
        "video/x-matroska" -> ".mkv"
        "video/webm" -> ".webm"
        "video/x-msvideo" -> ".avi"
        "video/quicktime" -> ".mov"
        else -> ""
    }
    val mediaUrl: String get() = url + filePath.removePrefix(path)

    private fun start() {
        server.bind(InetSocketAddress(address, 0), 6)
        thread(name = "ZPlayer TV", isDaemon = true) {
            while (!server.isClosed) {
                val socket = try { server.accept() } catch (_: java.io.IOException) { break }
                clients.add(socket)
                try {
                    readers.execute {
                        try {
                            socket.use { if (!server.isClosed && link.contains(it.inetAddress) && (target == null || target == it.inetAddress)) serve(it) }
                        } catch (_: java.io.IOException) {
                            // A receiver routinely closes a range when the user seeks.
                        } catch (_: RuntimeException) {
                            // Document providers can disappear or revoke access during playback.
                        } finally { clients.remove(socket) }
                    }
                } catch (_: java.util.concurrent.RejectedExecutionException) {
                    clients.remove(socket)
                    socket.closeSocket()
                }
            }
        }
    }

    private fun serve(socket: Socket) {
        socket.soTimeout = 5_000
        val input = socket.getInputStream().buffered()
        val out = socket.getOutputStream()
        val header = StringBuilder()
        while (header.length < 16_384 && !header.endsWith("\r\n\r\n")) {
            val byte = input.read()
            if (byte < 0) return
            header.append(byte.toChar())
        }
        if (!header.endsWith("\r\n\r\n")) return
        val lines = header.toString().split("\r\n")
        val parts = lines.first().split(' ')
        if (parts.size != 3) return
        val method = parts[0]
        val target = parts[1]
        val segment = if (live != null && mime == HLS && target.startsWith("$path/"))
            segmentName.matchEntire(target.removePrefix("$path/"))?.groupValues?.get(1)?.toIntOrNull() else null
        if (method !in listOf("GET", "HEAD", "OPTIONS") ||
            (target != filePath && segment == null && !(browser && target == path))) {
            out.headers("404 Not Found", 0)
            return
        }
        if (method == "OPTIONS") {
            out.headers("204 No Content", 0)
            return
        }
        if (target == path) {
            val source = if (live != null) filePath else "$filePath#t=${startMs / 1000.0}"
            val page = """<!doctype html><meta name="viewport" content="width=device-width">
                <title>Z Player</title><style>body{margin:0;background:black}video{width:100%;height:100vh}</style>
                <video controls autoplay playsinline src="$source"></video>""".toByteArray()
            out.headers("200 OK", page.size.toLong(), "Content-Type: text/html; charset=utf-8\r\n")
            if (method == "GET") out.write(page)
            return
        }
        if (live != null) {
            serveLive(live, method, segment, out)
            return
        }
        val requested = lines.firstOrNull { it.startsWith("Range:", true) }?.substringAfter(':')?.trim()
        val range = if (requested == null) 0L until length else parseRange(requested, length)
        if (range == null) {
            out.headers("416 Range Not Satisfiable", 0, "Content-Range: bytes */$length\r\n")
            return
        }
        val size = range.last - range.first + 1
        val partial = requested != null
        val extra = "transferMode.dlna.org: Streaming\r\n" +
            "contentFeatures.dlna.org: DLNA.ORG_OP=01;DLNA.ORG_CI=0;DLNA.ORG_FLAGS=01700000000000000000000000000000\r\n" +
            "Content-Type: $mime\r\nAccept-Ranges: bytes\r\n" +
            if (partial) "Content-Range: bytes ${range.first}-${range.last}/$length\r\n" else ""
        out.headers(if (partial) "206 Partial Content" else "200 OK", size, extra)
        if (method == "HEAD") return
        contacted = true
        context.contentResolver.openInputStream(uri)?.use { source ->
            source.skipFully(range.first)
            var remaining = size
            val buffer = ByteArray(64 * 1024)
            while (remaining > 0 && !socket.isClosed) {
                val n = source.read(buffer, 0, minOf(remaining, buffer.size.toLong()).toInt())
                if (n <= 0) break
                out.write(buffer, 0, n)
                remaining -= n
            }
        }
    }

    private fun serveLive(stream: LiveStream, method: String, id: Int?, out: OutputStream) {
        val type = if (id != null) "video/mp2t" else mime
        val content = "Content-Type: $type\r\nAccept-Ranges: none\r\n"
        if (method == "HEAD") {
            out.headers("200 OK", -1, content)
            return
        }
        contacted = true
        if (mime == HLS) {
            val bytes = if (id == null) stream.playlist() else stream.segment(id)?.bytes
            if (bytes == null) out.headers(if (stream.failed) "503 Service Unavailable" else "404 Not Found", 0)
            else {
                out.headers("200 OK", bytes.size.toLong(), content)
                out.write(bytes)
            }
        } else {
            var index = stream.first()
            var data = stream.segment(index)
            if (data == null) {
                out.headers("503 Service Unavailable", 0)
                return
            }
            // Live DLNA is delimited by connection close. Its final length is unknown.
            out.headers("200 OK", -1, content + "transferMode.dlna.org: Streaming\r\n" +
                "contentFeatures.dlna.org: DLNA.ORG_OP=00;DLNA.ORG_CI=1;DLNA.ORG_FLAGS=01700000000000000000000000000000\r\n")
            while (data != null && !server.isClosed) {
                out.write(data.bytes)
                data = stream.segment(++index)
            }
        }
    }

    private fun InputStream.skipFully(bytes: Long) {
        var remaining = bytes
        while (remaining > 0) {
            val skipped = skip(remaining)
            if (skipped > 0) remaining -= skipped
            else {
                val buffer = ByteArray(32 * 1024)
                while (remaining > 0 && !server.isClosed) {
                    val count = read(buffer, 0, minOf(buffer.size.toLong(), remaining).toInt())
                    if (count < 0) throw EOFException()
                    remaining -= count
                }
                if (server.isClosed) throw EOFException()
            }
        }
    }

    private fun OutputStream.headers(status: String, length: Long, extra: String = "") {
        val size = if (length < 0) "" else "Content-Length: $length\r\n"
        write(("HTTP/1.1 $status\r\nConnection: close\r\nCache-Control: no-store\r\n" +
            "Access-Control-Allow-Origin: *\r\nAccess-Control-Allow-Methods: GET, HEAD, OPTIONS\r\n" +
            "Access-Control-Allow-Headers: Range, Content-Type, Accept, Origin, X-Requested-With\r\n" +
            "Access-Control-Allow-Private-Network: true\r\n" +
            "Access-Control-Expose-Headers: Content-Length, Content-Range, Accept-Ranges\r\n" +
            "Referrer-Policy: no-referrer\r\n${extra}$size\r\n").toByteArray())
    }

    private fun Closeable.closeSocket() {
        try {
            close()
        } catch (_: java.io.IOException) {
            // A TV can disconnect while the local stream is shutting down.
        }
    }

    override fun close() {
        server.closeSocket()
        clients.forEach { it.closeSocket() }
        live?.close()
        readers.shutdownNow()
    }

    companion object {
        private const val HLS = "application/x-mpegURL"
        private val segmentName = Regex("""([0-9]{1,8})\.ts""")

        fun open(context: Context, uri: Uri, title: String, browser: Boolean, startMs: Long,
            link: TvLink, target: InetAddress?, convert: Boolean = false, audioLanguage: String? = null): LocalVideoServer {
            require(uri.scheme == "content")
            require(target == null || link.contains(target))
            val resolver = context.contentResolver
            val size = resolver.openAssetFileDescriptor(uri, "r")?.use { it.length }?.takeIf { it > 0 }
                ?: resolver.query(uri, arrayOf(android.provider.OpenableColumns.SIZE), null, null, null)?.use {
                    if (it.moveToFirst() && !it.isNull(0)) it.getLong(0) else -1L
                } ?: -1L
            require(size > 0 || convert)
            val mime = listOfNotNull(resolver.getType(uri),
                MimeTypeMap.getSingleton().getMimeTypeFromExtension(title.substringAfterLast('.').lowercase()))
                .firstOrNull { it.matches(Regex("video/[A-Za-z0-9.+_-]+")) } ?: "application/octet-stream"
            val live = if (convert) LiveStream(context.applicationContext, uri, startMs, audioLanguage) else null
            val type = if (!convert) mime else if (target == null) HLS else "video/mp2t"
            val server = LocalVideoServer(context.applicationContext, uri, if (convert) -1L else size, link, target,
                type, browser, startMs, live)
            try { server.start() } catch (failure: Exception) { server.close(); throw failure }
            return server
        }

        private fun parseRange(header: String, length: Long): LongRange? {
            val match = Regex("bytes=(\\d*)-(\\d*)", RegexOption.IGNORE_CASE).matchEntire(header) ?: return null
            val (left, right) = match.destructured
            if (left.isEmpty()) {
                val count = right.toLongOrNull()?.takeIf { it > 0 } ?: return null
                return (length - minOf(count, length)) until length
            }
            val start = left.toLongOrNull() ?: return null
            val end = if (right.isEmpty()) length - 1 else right.toLongOrNull() ?: return null
            if (start >= length || end < start) return null
            return start..minOf(end, length - 1)
        }
    }
}

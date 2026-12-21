package com.zplayer.offline.media.cast

import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URI

/** UPnP control uses HTTP. Pin all requests to the responding local IP, with no DNS or redirects. */
internal class DlnaHttp(val peer: InetAddress, private val socket: () -> Socket) {
    fun validate(uri: URI): URI {
        require(uri.scheme.equals("http", true) && uri.host == peer.hostAddress &&
            uri.userInfo == null && uri.fragment == null && (uri.port == -1 || uri.port in 1..65535))
        return uri
    }

    fun request(uri: URI, action: String? = null, xml: String = ""): String {
        validate(uri)
        val path = uri.rawPath.ifEmpty { "/" } + (uri.rawQuery?.let { "?$it" } ?: "")
        val body = xml.toByteArray()
        val headers = buildString {
            append(if (action == null) "GET " else "POST ")
            append("$path HTTP/1.1\r\nHost: ${uri.rawAuthority}\r\nConnection: close\r\n")
            if (action != null) {
                append("Content-Type: text/xml; charset=\"utf-8\"\r\n")
                append("SOAPACTION: \"$action\"\r\nContent-Length: ${body.size}\r\n")
            }
            append("\r\n")
        }
        return socket().use { connection ->
            connection.soTimeout = 3200
            connection.connect(InetSocketAddress(peer, if (uri.port > 0) uri.port else 80), 2300)
            val output = connection.getOutputStream()
            output.write(headers.toByteArray())
            output.write(body)
            readResponse(connection.getInputStream().buffered())
        }
    }

    private fun readResponse(input: BufferedInputStream): String {
        val deadline = System.nanoTime() + 5_000_000_000L
        var budget = 16384
        fun line() = buildString {
            while (true) {
                require(--budget > 0 && System.nanoTime() < deadline)
                val c = input.read()
                if (c == -1) throw EOFException()
                if (c == 10) break
                if (c != 13) append(c.toChar())
            }
        }
        val code = line().substringAfter(' ').substringBefore(' ').toInt()
        var length: Int? = null
        var chunked = false
        while (true) {
            val header = line()
            if (header.isEmpty()) break
            val value = header.substringAfter(':').trim()
            when (header.substringBefore(':').lowercase()) {
                "content-length" -> length = value.toInt().also { require(it >= 0) }
                "transfer-encoding" -> chunked = value.equals("chunked", true)
            }
        }
        val data = ByteArrayOutputStream()
        val buffer = ByteArray(4096)
        fun read(count: Int?) {
            var left = count ?: Int.MAX_VALUE
            while (left > 0) {
                require(System.nanoTime() < deadline)
                val n = input.read(buffer, 0, minOf(left, buffer.size))
                if (n < 0) {
                    if (count != null) throw EOFException()
                    break
                }
                require(data.size() + n <= 256 * 1024)
                data.write(buffer, 0, n)
                left -= n
            }
        }
        if (chunked) {
            while (true) {
                val size = line().substringBefore(';').trim().toInt(16)
                require(size >= 0)
                if (size == 0) break
                read(size)
                require(line().isEmpty())
            }
        } else if (code != 204) read(length)
        if (code !in 200..299) {
            val upnp = Regex("""<errorCode>\s*(\d{3})\s*</errorCode>""").find(data.toString("UTF-8"))
            throw DlnaRejected(code, upnp?.groupValues?.get(1)?.toIntOrNull())
        }
        return data.toString("UTF-8").removePrefix("\uFEFF")
    }
}

internal class DlnaRejected(code: Int, val mediaError: Int? = null) : java.io.IOException("TV response $code")

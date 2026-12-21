package com.zplayer.offline.media.cast

import org.junit.Assert.*
import org.junit.Test
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URI
import java.util.concurrent.FutureTask
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

class DlnaRendererTest {
    private val loopback = InetAddress.getByName("127.0.0.1")
    private val http = DlnaHttp(loopback) { Socket() }

    @Test fun rejectOffDeviceAndNonHttpAddresses() {
        for (address in listOf("http://127.0.0.2/device", "http://example.com/ctrl",
            "http://user@127.0.0.1/device", "https://127.0.0.1/", "file:///root", "/relative")) {
            assertThrows(IllegalArgumentException::class.java) { http.validate(URI(address)) }
        }
    }

    @Test fun formatPosition() {
        assertEquals("00:00:00", dlnaTime(-5000))
        assertEquals("01:02:48", dlnaTime(3768999))
    }

    private val description = """<root xmlns="urn:schemas-upnp-org:device-1-0"><device>
        <deviceType>urn:schemas-upnp-org:device:MediaRenderer:1</deviceType>
        <friendlyName>Living Room</friendlyName><serviceList><service>
        <serviceType>urn:schemas-upnp-org:service:AVTransport:1</serviceType>
        <controlURL>/av/control</controlURL></service></serviceList></device></root>"""

    // A loopback receiver records SOAP requests and serves chunked and fixed-length responses.
    private fun receiver(responses: List<Pair<Int,String>>, test: (URI) -> Unit): List<String> {
        ServerSocket(0, 5, loopback).use { server ->
            server.soTimeout = 4000
            val task = FutureTask {
                responses.mapIndexed { index, (code, body) ->
                    server.accept().use { connection ->
                        connection.soTimeout = 3000
                        val input = connection.getInputStream().bufferedReader()
                        val header = generateSequence { input.readLine() }.takeWhile { it.isNotEmpty() }.toList()
                        val count = header.find { it.startsWith("Content-Length:") }?.substringAfter(": ")?.toInt() ?: 0
                        val request = header.joinToString("\n") + buildString { repeat(count) { append(input.read().toChar()) } }
                        val size = body.toByteArray().size
                        val content = if (index == 0)
                            "Transfer-Encoding: chunked\r\n\r\n${size.toString(16)}\r\n$body\r\n0\r\n\r\n"
                        else "Content-Length: $size\r\n\r\n$body"
                        connection.getOutputStream().write("HTTP/1.1 $code TV\r\n$content".toByteArray())
                        request
                    }
                }
            }
            thread(isDaemon = true) { task.run() }
            test(URI("http://127.0.0.1:${server.localPort}/device/description.xml"))
            return task.get(5, TimeUnit.SECONDS)
        }
    }

    @Test fun transferAndControl() {
        val url = "http://127.0.0.1:12345/token/video.mp4"
        val ok = 200 to "<ok/>"
        val requests = receiver(listOf(200 to description, ok, ok, ok, ok,
            200 to "<r><CurrentTransportState>PAUSED_PLAYBACK</CurrentTransportState></r>",
            200 to "<r><RelTime>01:20:10.0</RelTime><TrackURI>$url</TrackURI></r>", ok, ok)) { uri ->
            val tv = requireNotNull(DlnaRenderer.describe(http, uri))
            assertEquals("Living Room", tv.name)
            tv.start(url, "A & B", "video/mp4", 4096, 5000000)
            tv.seek(4810000)
            tv.pause()
            assertEquals(TvStatus(4810000, true, false), tv.status())
            tv.play()
            tv.stop()
        }
        assertTrue(requests.first().startsWith("GET /device/description.xml HTTP/1.1"))
        assertTrue(requests[1].startsWith("POST /av/control HTTP/1.1"))
        assertTrue(requests[1].contains("<CurrentURI>$url</CurrentURI>"))
        assertTrue(requests[1].contains("A &amp;amp; B"))
        assertTrue(requests[3].contains("<Target>01:20:10</Target>"))
        assertEquals(listOf("SetAVTransportURI","Play","Seek","Pause","GetTransportInfo","GetPositionInfo","Play","Stop"),
            requests.drop(1).map { it.substringAfter("#").substringBefore('"') })
    }

    @Test fun receiverRejectsOriginalThenAcceptsLiveMpegTs() {
        val ok = 200 to "<ok/>"
        val incompatible = 500 to "<UPnPError><errorCode>714</errorCode></UPnPError>"
        val requests = receiver(listOf(200 to description, incompatible, incompatible, ok, ok,
            200 to "<r><CurrentTransportState>PLAYING</CurrentTransportState></r>",
            200 to "<r><RelTime>00:00:02</RelTime></r>", ok)) { uri ->
            val tv = requireNotNull(DlnaRenderer.describe(http, uri))
            val error = assertThrows(DlnaRejected::class.java) {
                tv.start("http://127.0.0.1/test.mkv", "Test", "video/x-matroska", 1234, 4096)
            }
            assertEquals(714, error.mediaError)
            tv.start("http://127.0.0.1/test.ts", "Test", "video/mp2t", -1, 0)
            assertEquals(2000L, tv.status().position)
            tv.stop()
        }
        assertTrue(requests[3].contains("video/mp2t"))
        assertFalse(requests[3].contains("size="))
        assertFalse(requests[3].contains("duration="))
    }

    @Test fun rejectsUnsafeDescriptions() {
        for (xml in listOf("<!DOCTYPE root>$description",
                description.replace("/av/control", "http://127.0.0.2/control"))) {
            receiver(listOf(200 to xml)) { uri ->
                assertThrows(IllegalArgumentException::class.java) { DlnaRenderer.describe(http, uri) }
            }
        }
    }

    @Test fun supportsBareUrlAndDoesNotStopAnotherSender() {
        val requests = receiver(listOf(200 to description, 500 to "", 200 to "", 200 to "",
            200 to "<r><CurrentTransportState>PLAYING</CurrentTransportState></r>",
            200 to "<r><TrackURI>other-video</TrackURI></r>")) { uri ->
            val tv = requireNotNull(DlnaRenderer.describe(http, uri))
            tv.start("http://127.0.0.1/a.mp4", "A", "video/mp4", 100, 0)
            assertTrue(tv.status().finished)
            tv.stop()
        }
        assertTrue(requests[2].contains("<CurrentURIMetaData></CurrentURIMetaData>"))
    }
}

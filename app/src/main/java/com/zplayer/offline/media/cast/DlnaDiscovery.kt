package com.zplayer.offline.media.cast

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.SocketTimeoutException
import java.net.URI

/** Only request UPnP media renderers while the user is choosing a TV. */
internal fun discoverRenderers(link: TvLink) = channelFlow {
    val pending = mutableSetOf<String>()
    val slots = Semaphore(4)
    DatagramSocket(null).use { socket ->
        link.network.bindSocket(socket)
        socket.bind(InetSocketAddress(link.address, 0))
        socket.soTimeout = 350
        val group = InetAddress.getByName("239.255.255.250")
        val bytes = ByteArray(8192)
        repeat(2) {
            for (kind in listOf("device:MediaRenderer:1", "service:AVTransport:1")) {
                val query = ("M-SEARCH * HTTP/1.1\r\nHOST: 239.255.255.250:1900\r\n" +
                    "MAN: \"ssdp:discover\"\r\nMX: 2\r\nST: urn:schemas-upnp-org:$kind\r\n\r\n").toByteArray()
                socket.send(DatagramPacket(query, query.size, group, 1900))
            }
            val end = System.nanoTime() + 2_500_000_000L
            while (System.nanoTime() < end && pending.size < 24) {
                currentCoroutineContext().ensureActive()
                val packet = DatagramPacket(bytes, bytes.size)
                try { socket.receive(packet) } catch (_: SocketTimeoutException) { continue }
                val peer = packet.address
                if (peer == link.address || !link.contains(peer)) continue
                val message = String(bytes, 0, packet.length, Charsets.ISO_8859_1)
                if (!message.startsWith("HTTP/1.1 200", true)) continue
                val location = message.lineSequence().firstOrNull { it.startsWith("location:", true) }
                    ?.substringAfter(':')?.trim() ?: continue
                val http = DlnaHttp(peer) { link.network.socketFactory.createSocket() }
                val uri = runCatching { http.validate(URI(location)) }.getOrNull() ?: continue
                if (!pending.add(location)) continue
                launch {
                    val device = slots.withPermit {
                        runCatching { DlnaRenderer.describe(http, uri) }.getOrNull()
                    }
                    if (device != null) send(device)
                }
            }
        }
    }
}.flowOn(Dispatchers.IO)

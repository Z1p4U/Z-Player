package com.zplayer.offline.media.cast

import org.w3c.dom.Element
import org.xml.sax.InputSource
import java.io.StringReader
import java.net.URI
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory

private fun document(xml: String): Element {
    require(!xml.contains("<!DOCTYPE", true) && !xml.contains("<!ENTITY", true))
    val parser = DocumentBuilderFactory.newInstance().apply {
        isNamespaceAware = true
        isExpandEntityReferences = false
    }.newDocumentBuilder()
    parser.setEntityResolver { _, _ -> throw IllegalArgumentException("External entity") }
    return parser.parse(InputSource(StringReader(xml))).documentElement
}

private fun Element.value(tag: String) =
    getElementsByTagNameNS("*", tag).item(0)?.textContent?.trim().orEmpty()

private fun String.asXml() = replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
    .replace("\"", "&quot;").replace("'", "&apos;")

internal fun dlnaTime(ms: Long): String {
    val seconds = ms.coerceAtLeast(0) / 1000
    return String.format(Locale.US, "%02d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60)
}

internal data class TvStatus(val position: Long?, val paused: Boolean, val finished: Boolean, val started: Boolean = true, val formatError: Boolean = false)

/** Called serially from the TV connection's IO coroutine. */
internal class DlnaRenderer private constructor(
    val name: String, private val http: DlnaHttp, private val control: URI, private val service: String,
) {
    val id: String get() = control.toString()
    val address get() = http.peer
    private var ownUrl: String? = null
    private var playing = false

    private fun call(action: String, args: String = ""): String {
        val xml = """<?xml version="1.0" encoding="utf-8"?>
            <s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/" s:encodingStyle="http://schemas.xmlsoap.org/soap/encoding/">
            <s:Body><u:$action xmlns:u="$service"><InstanceID>0</InstanceID>$args</u:$action></s:Body></s:Envelope>"""
        return http.request(control, "$service#$action", xml)
    }

    fun start(url: String, title: String, mime: String, size: Long, duration: Long) {
        playing = false
        val sizeAttr = if (size > 0) " size=\"$size\"" else ""
        val durationAttr = if (duration > 0L) " duration=\"${dlnaTime(duration)}.000\"" else ""
        val metadata = """<DIDL-Lite xmlns="urn:schemas-upnp-org:metadata-1-0/DIDL-Lite/" xmlns:dc="http://purl.org/dc/elements/1.1/" xmlns:upnp="urn:schemas-upnp-org:metadata-1-0/upnp/">
            <item id="1" parentID="0" restricted="1"><dc:title>${title.asXml()}</dc:title>
            <upnp:class>object.item.videoItem</upnp:class>
            <res protocolInfo="http-get:*:$mime:*"${sizeAttr}$durationAttr>${url.asXml()}</res></item></DIDL-Lite>"""
        val current = "<CurrentURI>${url.asXml()}</CurrentURI>"
        try {
            call("SetAVTransportURI", current + "<CurrentURIMetaData>${metadata.asXml()}</CurrentURIMetaData>")
        } catch (_: DlnaRejected) {
            // Some renderers accept a bare URL only.
            call("SetAVTransportURI", current + "<CurrentURIMetaData></CurrentURIMetaData>")
        }
        ownUrl = url
        play()
    }

    fun play() { call("Play", "<Speed>1</Speed>") }
    fun pause() { call("Pause") }
    fun seek(time: Long) { call("Seek", "<Unit>REL_TIME</Unit><Target>${dlnaTime(time)}</Target>") }

    fun status(): TvStatus {
        val transport = document(call("GetTransportInfo"))
        val state = transport.value("CurrentTransportState")
        if (state == "PLAYING" || state == "PAUSED_PLAYBACK") playing = true
        val info = try { document(call("GetPositionInfo")) } catch (_: DlnaRejected) { null }
        val track = info?.value("TrackURI").orEmpty()
        if (track.isNotBlank() && track != "NOT_IMPLEMENTED" && track != ownUrl) {
            ownUrl = null
            return TvStatus(null, false, true)
        }
        val clock = info?.value("RelTime")?.substringBefore('.')?.split(':')
        val position = clock?.takeIf { parts -> parts.size == 3 && parts.all { it.toLongOrNull() in 0L..9999L } }
            ?.fold(0L) { total, token -> total * 60 + token.toLong() }?.times(1000)
        return TvStatus(position, state == "PAUSED_PLAYBACK", playing && state in listOf("STOPPED", "NO_MEDIA_PRESENT"), playing,
            transport.value("CurrentTransportStatus") == "ERROR_OCCURRED")
    }

    fun stop() {
        if (ownUrl == null) return
        ownUrl = null
        call("Stop")
    }

    companion object {
        fun describe(http: DlnaHttp, location: URI): DlnaRenderer? {
            val root = document(http.request(location))
            val base = root.value("URLBase").takeIf { it.isNotEmpty() }?.let { http.validate(URI(it)) } ?: location
            val devices = root.getElementsByTagNameNS("*", "device")
            for (index in 0 until devices.length) {
                val device = devices.item(index) as Element
                if (!device.value("deviceType").contains(":device:MediaRenderer:")) continue
                val name = device.value("friendlyName").take(80).ifBlank { "DLNA TV" }
                val services = device.getElementsByTagNameNS("*", "service")
                for (i in 0 until services.length) {
                    val entry = services.item(i) as Element
                    val type = entry.value("serviceType")
                    if (!type.matches(Regex("urn:schemas-upnp-org:service:AVTransport:[0-9]+"))) continue
                    val path = entry.value("controlURL")
                    if (path.isBlank()) continue
                    return DlnaRenderer(name, http, http.validate(base.resolve(path)), type)
                }
            }
            return null
        }
    }
}

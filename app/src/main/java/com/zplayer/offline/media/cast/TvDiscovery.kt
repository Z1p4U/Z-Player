package com.zplayer.offline.media.cast

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.mediarouter.media.MediaRouteSelector
import androidx.mediarouter.media.MediaRouter
import com.google.android.gms.cast.CastDevice
import com.google.android.gms.cast.CastStatusCodes
import com.google.android.gms.cast.MediaInfo
import com.google.android.gms.cast.MediaLoadRequestData
import com.google.android.gms.cast.MediaMetadata
import com.google.android.gms.cast.MediaSeekOptions
import com.google.android.gms.cast.MediaStatus
import com.google.android.gms.cast.framework.CastContext
import com.google.android.gms.cast.framework.SessionManager
import com.google.android.gms.cast.framework.media.RemoteMediaClient
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asExecutor
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

internal data class TvReceiver(val id: String, val name: String, val route: MediaRouter.RouteInfo)

/** Main-thread Cast and media router access, scoped to the visible TV panel. */
internal class TvDiscovery(private val context: Context) {
    private var router: MediaRouter? = null
    private var selector: MediaRouteSelector? = null
    private var manager: SessionManager? = null
    var connected by mutableStateOf(false)
        private set
    var receiverRejected = false
        private set
    private var closed = false
    private var selected: TvReceiver? = null
    private var client: RemoteMediaClient? = null
    private var contentId: String? = null

    var receivers by mutableStateOf(emptyList<TvReceiver>())
        private set
    var unavailable by mutableStateOf(false)
        private set

    private val callback = object : MediaRouter.Callback() {
        override fun onRouteAdded(router: MediaRouter, route: MediaRouter.RouteInfo) = refresh()
        override fun onRouteChanged(router: MediaRouter, route: MediaRouter.RouteInfo) = refresh()
        override fun onRouteRemoved(router: MediaRouter, route: MediaRouter.RouteInfo) = refresh()
    }

    fun start() {
        runCatching {
            if (GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context) != ConnectionResult.SUCCESS) {
                unavailable = true
                return
            }
            CastContext.getSharedInstance(context, Dispatchers.IO.asExecutor())
                .addOnSuccessListener { cast ->
                    if (closed) return@addOnSuccessListener
                    runCatching {
                        manager = cast.sessionManager
                        selector = cast.mergedSelector
                        router = MediaRouter.getInstance(context)
                        if (!scanPaused) startScan()
                    }.onFailure { unavailable = true }
                }.addOnFailureListener { if (!closed) unavailable = true }
        }.onFailure { unavailable = true }
    }

    private fun refresh() {
        val filter = selector ?: return
        receivers = router?.routes.orEmpty().mapNotNull { route ->
            if (!route.isEnabled || !route.matchesSelector(filter)) return@mapNotNull null
            val device = CastDevice.getFromBundle(route.extras) ?: return@mapNotNull null
            if (!device.hasCapability(CastDevice.CAPABILITY_VIDEO_OUT)) return@mapNotNull null
            TvReceiver(device.deviceId, route.name, route)
        }.distinctBy { it.id }.sortedBy { it.name.lowercase() }
    }

    fun refreshScan() {
        if (unavailable) {
            unavailable = false
            start()
        } else {
            pauseScan()
            startScan()
        }
    }

    private var scanPaused = false

    fun startScan() {
        scanPaused = false
        if (closed || selected != null) return
        val filter = selector ?: return
        router?.addCallback(filter, callback, MediaRouter.CALLBACK_FLAG_PERFORM_ACTIVE_SCAN)
        refresh()
    }

    fun pauseScan() {
        scanPaused = true
        router?.removeCallback(callback)
    }

    suspend fun load(receiver: TvReceiver, server: LocalVideoServer, title: String, position: Long, duration: Long): Boolean {
        receiverRejected = false
        val sessions = manager ?: return false
        if (closed || !receiver.route.isEnabled) return false
        selected = receiver
        if (!sessionMatches(receiver)) router?.selectRoute(receiver.route) ?: return false
        return withTimeoutOrNull(35_000L) {
            // Route selection is asynchronous. Only load on the explicitly chosen TV.
            while (true) {
                val session = sessions.currentCastSession
                if (session?.isConnected == true && session.castDevice?.deviceId == receiver.id) {
                    client = session.remoteMediaClient
                    if (client != null) break
                }
                delay(200)
            }
            val remote = client ?: return@withTimeoutOrNull false
            connected = true
            val metadata = MediaMetadata(MediaMetadata.MEDIA_TYPE_MOVIE).apply {
                putString(MediaMetadata.KEY_TITLE, title)
            }
            val info = MediaInfo.Builder(server.mediaUrl)
                .setContentUrl(server.mediaUrl)
                .apply { if (!server.converting && duration > 0) setStreamDuration(duration) }
                .setContentType(server.mime)
                .setStreamType(if (server.converting) MediaInfo.STREAM_TYPE_LIVE else MediaInfo.STREAM_TYPE_BUFFERED)
                .setMetadata(metadata).build()
            val request = MediaLoadRequestData.Builder().setMediaInfo(info)
                .apply { if (!server.converting) setCurrentTime(position) }.setAutoplay(true).build()
            contentId = server.mediaUrl
            val loadStatus = suspendCancellableCoroutine<Int> { continuation ->
                remote.load(request).setResultCallback { result ->
                    if (continuation.isActive) continuation.resume(result.status.statusCode)
                }
            }
            if (loadStatus != CastStatusCodes.SUCCESS) {
                receiverRejected = sessionMatches(receiver) && (loadStatus == CastStatusCodes.MEDIA_ERROR ||
                    remote.mediaStatus?.idleReason == MediaStatus.IDLE_REASON_ERROR)
                return@withTimeoutOrNull false
            }
            // The result callback can precede the first media status, especially on a cold receiver.
            while (sessionMatches(receiver) && !server.conversionFailed) {
                val active = currentMedia()
                when (active?.playerState) {
                    MediaStatus.PLAYER_STATE_PLAYING, MediaStatus.PLAYER_STATE_PAUSED -> break
                    MediaStatus.PLAYER_STATE_IDLE -> if (active.idleReason == MediaStatus.IDLE_REASON_ERROR) {
                        receiverRejected = true
                        return@withTimeoutOrNull false
                    }
                }
                delay(250)
            }
            if (server.conversionFailed || !sessionMatches(receiver)) return@withTimeoutOrNull false
            true
        } == true
    }

    private fun sessionMatches(receiver: TvReceiver): Boolean {
        val session = manager?.currentCastSession ?: return false
        return session.isConnected && session.castDevice?.deviceId == receiver.id
    }

    fun currentMedia(): RemoteMediaClient? {
        val session = manager?.currentCastSession ?: return null
        if (!session.isConnected || session.castDevice?.deviceId != selected?.id) return null
        return client?.takeIf { remote -> contentId != null && (remote.mediaInfo?.contentId == contentId || remote.mediaInfo?.contentUrl == contentId) }
    }

    fun toggle() { currentMedia()?.togglePlayback() }

    fun jump(delta: Long) {
        val remote = currentMedia() ?: return
        val end = remote.streamDuration.takeIf { it > 0 } ?: Long.MAX_VALUE
        val target = (remote.approximateStreamPosition + delta).coerceIn(0L, end)
        remote.seek(MediaSeekOptions.Builder().setPosition(target).build())
    }

    fun stop() {
        val target = selected ?: return
        try {
            val session = manager?.currentCastSession
            if (session?.castDevice?.deviceId == target.id) {
                val id = client?.mediaInfo?.contentId
                // A different sender may have taken over the TV.
                if (id == null || id == contentId) manager?.endCurrentSession(true)
                else manager?.endCurrentSession(false)
            } else if (target.route.isSelected && session?.isConnected != true) {
                router?.unselect(MediaRouter.UNSELECT_REASON_DISCONNECTED)
            }
        } catch (_: RuntimeException) {
            // Play services can disconnect before the route callback arrives.
        } finally {
            connected = false
            selected = null
            client = null
            contentId = null
        }
    }

    fun close() {
        closed = true
        pauseScan()
        stop()
    }
}

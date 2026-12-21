package com.zplayer.offline.media.cast

import android.os.SystemClock
import com.google.android.gms.cast.MediaStatus
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.ReceiveChannel

internal enum class RemoteAction { BACK, TOGGLE, FORWARD }
internal enum class StreamMode(val label: String) { AUTO("Auto"), CONVERT("Convert"), DIRECT("Original") }
internal enum class TvFailure { FORMAT, UNREACHABLE, CONNECTION, CONVERSION, REJECTED }

internal class TvPlaybackError(val reason: TvFailure) : Exception()
internal fun StreamMode.shouldConvert(failure: TvFailure, alreadyConverted: Boolean) =
    this == StreamMode.AUTO && failure == TvFailure.FORMAT && !alreadyConverted

private fun LocalVideoServer.checkConverter() {
    if (conversionFailed) throw TvPlaybackError(TvFailure.CONVERSION)
}

internal suspend fun playCast(discovery: TvDiscovery, cast: TvReceiver, stream: LocalVideoServer,
    title: String, start: Long, duration: Long, update: (Long, Boolean) -> Unit): String {
    if (!discovery.load(cast, stream, title, start, duration)) {
        stream.checkConverter()
        throw TvPlaybackError(when {
            !discovery.connected -> TvFailure.CONNECTION
            stream.contacted || discovery.receiverRejected -> TvFailure.FORMAT
            else -> TvFailure.UNREACHABLE
        })
    }
    discovery.pauseScan()
    var missingSince = 0L
    while (true) {
        currentCoroutineContext().ensureActive()
        stream.checkConverter()
        val remote = discovery.currentMedia()
        if (remote == null) {
            val now = SystemClock.elapsedRealtime()
            if (missingSince == 0L) missingSince = now
            if (now - missingSince < 3000) { delay(250); continue }
            throw TvPlaybackError(TvFailure.CONNECTION)
        }
        missingSince = 0
        if (remote.playerState == MediaStatus.PLAYER_STATE_IDLE) {
            when (remote.idleReason) {
                MediaStatus.IDLE_REASON_ERROR -> throw TvPlaybackError(TvFailure.FORMAT)
                MediaStatus.IDLE_REASON_FINISHED -> return "Playback finished on TV."
                else -> return "TV playback stopped."
            }
        }
        val time = remote.approximateStreamPosition.coerceAtLeast(0)
        update(if (stream.converting) start + time else time, remote.isPaused)
        delay(500)
    }
}

internal suspend fun playDlna(dlna: DlnaRenderer, stream: LocalVideoServer, title: String,
    start: Long, duration: Long, commands: ReceiveChannel<RemoteAction>,
    update: (Long, Boolean) -> Unit, notice: (String) -> Unit): String {
    try {
        withContext(Dispatchers.IO) {
            dlna.start(stream.mediaUrl, title, stream.mime, stream.length, if (stream.converting) 0 else duration)
        }
    } catch (error: DlnaRejected) {
        stream.checkConverter()
        throw TvPlaybackError(if (error.mediaError == 714 || stream.contacted) TvFailure.FORMAT else TvFailure.REJECTED)
    }
    val offset = if (stream.converting) start else 0L
    var resumeFrom = start - offset
    val deadline = SystemClock.elapsedRealtime() + if (stream.converting) 35_000L else 20_000L
    var time = start
    while (true) {
        currentCoroutineContext().ensureActive()
        stream.checkConverter()
        val status = withContext(Dispatchers.IO) { dlna.status() }
        if (status.formatError && stream.contacted) throw TvPlaybackError(TvFailure.FORMAT)
        if (status.finished) return "TV playback ended."
        if ((!stream.contacted || !status.started) && SystemClock.elapsedRealtime() >= deadline) {
            throw TvPlaybackError(if (stream.contacted) TvFailure.FORMAT else TvFailure.UNREACHABLE)
        }
        if (stream.contacted && status.started) {
            status.position?.let { time = it + offset }
            if (resumeFrom >= 1_000L) {
                try {
                    withContext(Dispatchers.IO) { dlna.seek(resumeFrom) }
                    time = resumeFrom
                } catch (_: DlnaRejected) {
                    notice("This TV starts videos from the beginning.")
                }
                resumeFrom = 0L
            }
            update(time, status.paused)
        }
        val command = withTimeoutOrNull(900L) { commands.receive() } ?: continue
        try {
            withContext(Dispatchers.IO) {
                when (command) {
                    RemoteAction.TOGGLE -> if (status.paused) dlna.play() else dlna.pause()
                    RemoteAction.BACK -> if (!stream.converting) dlna.seek(time - 10_000)
                    RemoteAction.FORWARD -> if (!stream.converting) dlna.seek((time + 10_000).coerceAtMost(
                        duration.takeIf { it > 0 } ?: Long.MAX_VALUE))
                }
            }
        } catch (_: DlnaRejected) {
            notice("This TV doesn't support that control.")
        }
    }
}

package com.zplayer.offline.ui.screens.player

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ScreenShare
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.media3.common.Player
import com.zplayer.offline.media.cast.TvFailure
import com.zplayer.offline.media.cast.TvPlaybackError
import com.zplayer.offline.media.cast.StreamMode
import com.zplayer.offline.media.cast.RemoteAction
import com.zplayer.offline.media.cast.playCast
import com.zplayer.offline.media.cast.playDlna
import com.zplayer.offline.media.cast.shouldConvert
import com.zplayer.offline.media.cast.LocalVideoServer
import com.zplayer.offline.media.cast.TvDiscovery
import com.zplayer.offline.media.cast.TvReceiver
import com.zplayer.offline.media.cast.DlnaRenderer
import com.zplayer.offline.media.cast.TvLink
import com.zplayer.offline.media.cast.discoverRenderers
import com.zplayer.offline.media.cast.tvLinks
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.catch

private data class Destination(val cast: TvReceiver? = null, val dlna: DlnaRenderer? = null) {
    val name get() = cast?.name ?: dlna?.name
}

@Composable
internal fun TvMenu(uri: String, title: String, player: Player, resumeAllowed: () -> Boolean) {
    val activity = LocalContext.current
    val lifecycle = (activity as LifecycleOwner).lifecycle
    if (Build.VERSION.SDK_INT >= 37) {
        val permission = Manifest.permission.ACCESS_LOCAL_NETWORK
        fun hasAccess() = ContextCompat.checkSelfPermission(activity, permission) == PackageManager.PERMISSION_GRANTED
        var granted by remember { mutableStateOf(hasAccess()) }
        var denied by remember { mutableStateOf(false) }
        val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
            granted = it
            denied = !it
        }
        DisposableEffect(lifecycle) {
            val observer = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) granted = hasAccess()
            }
            lifecycle.addObserver(observer)
            onDispose { lifecycle.removeObserver(observer) }
        }
        if (!granted) {
            PlayerMenuText("Allow nearby devices so your TV can connect to this phone and play the video. Watching on your phone works without this permission.")
            PlayerMenuRow("Allow TV access", icon = Icons.Default.Cast) { request.launch(permission) }
            if (denied) PlayerMenuRow("App permissions", icon = Icons.Default.Settings,
                detail = "If prompted, enable Nearby devices under Permissions.") {
                activity.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    "package:${activity.packageName}".toUri()))
            }
            return
        }
    }
    val links = remember(activity) { tvLinks(activity.applicationContext).catch { emit(null) } }
    val local by links.collectAsState(initial = null)
    val link = local
    if (link == null) {
        PlayerMenuText("Connect this phone and your TV to the same Wi-Fi. Guest networks may block TV playback.")
        PlayerMenuRow("Wi-Fi settings", icon = Icons.Default.Wifi) {
            activity.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS))
        }
        return
    }
    key(link, player) { TvConnection(link, uri, title, player, lifecycle, resumeAllowed) }
}

@Composable
private fun TvConnection(link: TvLink, uri: String, title: String, player: Player,
    lifecycle: Lifecycle, resumeAllowed: () -> Boolean) {
    val activity = LocalContext.current
    val discovery = remember { TvDiscovery(activity.applicationContext) }
    var destination by remember { mutableStateOf<Destination?>(null) }
    var url by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var position by remember { mutableLongStateOf(-1L) }
    var paused by remember { mutableStateOf(false) }
    var mode by remember { mutableStateOf(StreamMode.AUTO) }
    var converting by remember { mutableStateOf(false) }
    var retrying by remember { mutableStateOf(false) }
    var scanning by remember { mutableStateOf(true) }
    var scan by remember { mutableIntStateOf(0) }
    val renderers = remember { mutableStateListOf<DlnaRenderer>() }
    val commands = remember(destination) { Channel<RemoteAction>(Channel.CONFLATED) }

    DisposableEffect(discovery) {
        discovery.start()
        onDispose { discovery.close() }
    }

    LaunchedEffect(destination, scan) {
        if (destination != null) return@LaunchedEffect
        scanning = true
        renderers.clear()
        if (scan == 0) discovery.startScan() else discovery.refreshScan()
        try {
            withTimeoutOrNull(9_000L) {
                discoverRenderers(link).collect { tv ->
                    if (renderers.none { it.address == tv.address }) renderers.add(tv)
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            message = "DLNA search failed. Check local network access and try again."
        } finally {
            scanning = false
        }
    }

    LaunchedEffect(destination) {
        val target = destination ?: return@LaunchedEffect
        val cast = target.cast
        val dlna = target.dlna
        val resume = player.playWhenReady
        val start = player.currentPosition.coerceAtLeast(0)
        val duration = player.duration
        var server: LocalVideoServer? = null
        message = null
        position = -1L
        paused = false
        player.pause()
        if (cast == null) discovery.pauseScan()
        val language = player.currentTracks.groups.firstOrNull { it.type == androidx.media3.common.C.TRACK_TYPE_AUDIO && it.isSelected }
            ?.let { group -> (0 until group.length).firstOrNull { group.isTrackSelected(it) }?.let { group.getTrackFormat(it).language } }
        converting = mode == StreamMode.CONVERT
        retrying = false
        try {
            while (isActive) {
                val from = position.takeIf { it >= 0L } ?: start
                position = -1L
                withContext(Dispatchers.IO) {
                    server = LocalVideoServer.open(activity, uri.toUri(), title, target.name == null, from, link,
                        dlna?.address, converting, language)
                }
                val stream = checkNotNull(server)
                fun update(time: Long, isPaused: Boolean) {
                    position = time.coerceIn(0, duration.takeIf { it > 0 } ?: Long.MAX_VALUE)
                    paused = isPaused
                    retrying = false
                }
                try {
                    message = when {
                        dlna != null -> playDlna(dlna, stream, title, from, duration, commands, ::update) { message = it }
                        cast != null -> playCast(discovery, cast, stream, title, from, duration, ::update)
                        else -> {
                            url = stream.url
                            while (!stream.contacted) delay(500)
                            message = "Your browser requested the video."
                            if (!converting) awaitCancellation()
                            while (!stream.conversionFailed) delay(500)
                            throw TvPlaybackError(TvFailure.CONVERSION)
                        }
                    }
                    break
                } catch (failure: TvPlaybackError) {
                    if (!mode.shouldConvert(failure.reason, converting)) throw failure
                    // Keep the selected Cast session. Swap only this video's temporary URL, once.
                    stream.close()
                    if (dlna != null) withContext(Dispatchers.IO) { runCatching { dlna.stop() } }
                    converting = true
                    retrying = true
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: TvPlaybackError) {
            message = when (failure.reason) {
                TvFailure.CONNECTION -> "Google Cast couldn't connect to ${cast?.name}. Check the TV's connection or try DLNA."
                TvFailure.UNREACHABLE -> "The TV couldn’t reach this phone. Check Wi-Fi, guest isolation or VPN."
                TvFailure.REJECTED -> "The TV rejected the command. Enable media playback on the TV or try Convert."
                TvFailure.CONVERSION -> "This phone couldn’t convert the video or audio. Try screen mirroring."
                TvFailure.FORMAT -> if (converting) "The TV couldn’t play the converted stream. Try screen mirroring."
                    else "The TV couldn’t play the original file. Try Convert."
            }
        } catch (_: Exception) {
            message = if (server == null) "Couldn't open this file for sharing. Choose a local video."
                else if (server.conversionFailed) "Couldn’t convert this video. Try screen mirroring."
                else "Lost the TV connection. Check Wi-Fi, then try again."
        } finally {
            server?.close()
            discovery.stop()
            url = null
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED) && player.availableCommands.contains(Player.COMMAND_PLAY_PAUSE)) {
                if (position >= 0 && player.isCurrentMediaItemSeekable) player.seekTo(position)
                if (resume && resumeAllowed() && (message == null || position < 0)) player.play()
            }
            position = -1
            converting = false
            destination = null
            if (dlna != null) withContext(NonCancellable + Dispatchers.IO) {
                runCatching { dlna.stop() }
            }
        }
    }

    Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        val current = destination
        val linkText = url
        message?.let { PlayerMenuText(it, MaterialTheme.typography.bodySmall) }
        if (current == null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    PlayerMenuText(if (scanning) "Looking for TVs…" else "On this network")
                }
                PlayerControlButton(Icons.Default.Refresh, "Search for TVs again", {
                    message = null
                    scan++
                }, iconSize = 22.dp)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StreamMode.entries.forEach { option ->
                    FilterChip(selected = option == mode, onClick = { mode = option },
                        label = { Text(option.label) }, colors = FilterChipDefaults.filterChipColors(
                            labelColor = Color.White, selectedContainerColor = Color(0xFF93CBFF),
                            selectedLabelColor = Color(0xFF102238), containerColor = Color.Black.copy(.36f)))
                }
            }
            PlayerMenuText(when (mode) {
                StreamMode.AUTO -> "Try the original first. Retry with conversion on a Cast or DLNA playback error."
                StreamMode.CONVERT -> "Convert on this phone to H.264 and AAC. Uses more battery and disables seeking."
                StreamMode.DIRECT -> "Send the original file with no conversion."
            }, MaterialTheme.typography.bodySmall)
            discovery.receivers.forEach { tv ->
                PlayerMenuRow(tv.name, icon = Icons.Default.Cast, detail = "Google Cast") { destination = Destination(cast = tv) }
            }
            renderers.forEach { tv ->
                PlayerMenuRow(tv.name, icon = Icons.Default.Tv, detail = "DLNA") { destination = Destination(dlna = tv) }
            }
            if (!scanning && discovery.receivers.isEmpty() && renderers.isEmpty()) {
                PlayerMenuText("No TVs found. Connect both devices to the same Wi-Fi and enable Cast or DLNA on your TV.",
                    MaterialTheme.typography.bodySmall)
            }
            if (discovery.unavailable) PlayerMenuText("Google Cast needs Google Play services. DLNA and the browser still work.",
                MaterialTheme.typography.bodySmall)
            HorizontalDivider(color = Color.White.copy(alpha = .22f))
            PlayerMenuRow("Use TV browser", icon = Icons.Default.OpenInBrowser, detail = if (mode == StreamMode.CONVERT) "Requires a browser with HLS playback" else "Get a temporary video link") {
                destination = Destination()
            }
            PlayerMenuRow("Mirror screen", icon = Icons.AutoMirrored.Filled.ScreenShare,
                detail = "Open Android Cast settings. Your whole screen may be visible.") {
                try {
                    activity.startActivity(Intent(Settings.ACTION_CAST_SETTINGS))
                } catch (_: android.content.ActivityNotFoundException) {
                    message = "Use your phone's screen mirroring or Smart View shortcut, if available."
                }
            }
            PlayerMenuText("Use trusted Wi-Fi. People on this network with the link can read the video until sharing stops.",
                MaterialTheme.typography.bodySmall)
        } else {
            if (converting) PlayerMenuText("Live conversion · H.264 · up to 720p", MaterialTheme.typography.labelLarge)
            if (linkText != null) {
                PlayerMenuText("Enter this full address in the TV browser.")
                SelectionContainer {
                    Text(linkText, modifier = Modifier.fillMaxWidth().background(Color.Black.copy(.62f),
                        RoundedCornerShape(10.dp)).padding(12.dp), color = Color.White, fontFamily = FontFamily.Monospace)
                }
                PlayerMenuText("Press Play on the TV if needed.", MaterialTheme.typography.bodySmall)
            } else if (position >= 0L) {
                PlayerMenuText(current.name.orEmpty(), MaterialTheme.typography.titleMedium)
                fun send(action: RemoteAction) {
                    if (current.dlna != null) commands.trySend(action)
                    else when (action) {
                        RemoteAction.BACK -> discovery.jump(-10_000L)
                        RemoteAction.FORWARD -> discovery.jump(10_000L)
                        RemoteAction.TOGGLE -> discovery.toggle()
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    if (!converting) PlayerControlButton(Icons.Default.Replay10, "Rewind TV 10 seconds", { send(RemoteAction.BACK) })
                    PlayerControlButton(if (paused) Icons.Default.PlayArrow else Icons.Default.Pause,
                        if (paused) "Play on TV" else "Pause TV", { send(RemoteAction.TOGGLE) }, iconSize = 32.dp)
                    if (!converting) PlayerControlButton(Icons.Default.Forward10, "Forward TV 10 seconds", { send(RemoteAction.FORWARD) })
                    PlayerMenuText(position.toPlayerTime())
                }
            } else {
                LinearProgressIndicator(Modifier.fillMaxWidth())
                PlayerMenuText(when {
                    retrying -> "Original video couldn't play. Retrying with conversion…"
                    discovery.connected -> "Connected. Waiting for the TV to play the video…"
                    current.name != null -> "Connecting to ${current.name}…"
                    else -> "Preparing video link…"
                })
            }
            Button(onClick = { destination = null }, modifier = Modifier.fillMaxWidth()) {
                Text(if (linkText == null && position < 0) "Cancel" else "Stop sharing")
            }
            PlayerMenuText("Keep this panel open. Closing it stops sharing.", MaterialTheme.typography.bodySmall)
        }
    }
}

package com.zplayer.offline.ui.screens.player

import android.content.Context
import android.media.AudioManager
import androidx.core.net.toUri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util
import com.zplayer.offline.media.PlayOrder
import com.zplayer.offline.media.playbackRenderers
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.ui.AspectRatioFrameLayout
import com.zplayer.offline.MainActivity
import com.zplayer.offline.media.DecoderMode
import com.zplayer.offline.media.LocalOptions
import com.zplayer.offline.media.seekFromControls
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import java.util.concurrent.atomic.AtomicLong

@OptIn(ExperimentalMaterial3Api::class)
@androidx.annotation.OptIn(UnstableApi::class)
@Composable
internal fun PlayerScreen(
    order: PlayOrder,
    queueSize: Int,
    onOrderChange: (PlayOrder) -> Unit,
    onEnded: (() -> Unit)?,
    previous: (() -> Unit)?,
    next: (() -> Unit)?,
    uri: String,
    title: String,
    initialPositionMs: Long,
    decoderMode: DecoderMode,
    onDecoderModeChange: (DecoderMode) -> Unit,
    onBack: () -> Unit,
    onSavePosition: (positionMs: Long, durationMs: Long) -> Unit,
) {
    val context = LocalContext.current
    val activity = context as MainActivity
    val options = LocalOptions.current
    val pip = activity.inPicture
    val currentEndAction by rememberUpdatedState(onEnded)
    val subtitleOffset = remember(uri) { AtomicLong() }
    var subtitle by remember(uri) { mutableStateOf<MediaItem.SubtitleConfiguration?>(null) }
    var locked by remember(uri) { mutableStateOf(false) }
    var speed by remember(uri) { mutableFloatStateOf(options.speed.toFloatOrNull() ?: 1f) }
    var heldSpeed by remember(uri) { mutableStateOf<Float?>(null) }
    var fingerDown by remember(uri) { mutableStateOf(false) }
    val repeatVideo = order.repeatSingle(queueSize)
    var sliderActive by remember(uri) { mutableStateOf(false) }
    DisposableEffect(activity) {
        val bars = WindowCompat.getInsetsController(activity.window, activity.window.decorView)
        val behavior = bars.systemBarsBehavior
        bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        bars.hide(WindowInsetsCompat.Type.systemBars())
        onDispose { bars.systemBarsBehavior = behavior; bars.show(WindowInsetsCompat.Type.systemBars()) }
    }
    var brightness by remember { mutableFloatStateOf(activity.window.attributes.screenBrightness.takeIf { it >= 0f } ?: (android.provider.Settings.System.getInt(context.contentResolver, android.provider.Settings.System.SCREEN_BRIGHTNESS, 128) / 255f).coerceIn(.05f, 1f)) }
    var changedBrightness by remember { mutableStateOf(false) }
    DisposableEffect(activity) {
        val original = activity.window.attributes.screenBrightness
        onDispose { if (changedBrightness) activity.window.attributes = activity.window.attributes.apply { screenBrightness = original } }
    }
    fun applyBrightness(value: Float) {
        brightness = value.coerceIn(.05f, 1f)
        changedBrightness = true
        activity.window.attributes = activity.window.attributes.apply { screenBrightness = brightness }
    }
    val audioManager = remember(context) { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val currentSave by rememberUpdatedState(onSavePosition)
    var showResumePrompt by remember(uri) { mutableStateOf(initialPositionMs > 0L && !options.autoResume) }
    var restartPositionMs by remember(uri) { mutableLongStateOf(initialPositionMs.coerceAtLeast(0L)) }
    var shouldResumeAfterDecoderChange by remember(uri) { mutableStateOf(true) }
    var softwareFallback by remember(uri, decoderMode) { mutableStateOf(false) }
    val activeMode = if (softwareFallback) DecoderMode.SOFTWARE else decoderMode
    val player = remember(uri, activeMode, subtitle) {
        createPlayer(context, uri, restartPositionMs, activeMode, shouldResumeAfterDecoderChange && !showResumePrompt, subtitle, subtitleOffset)
    }
    var activeCodec by remember(player) { mutableStateOf<String?>(null) }
    var isPlaying by remember(player) { mutableStateOf(player.isPlaying) }
    var showPlay by remember(player) { mutableStateOf(Util.shouldShowPlayButton(player)) }
    var buffering by remember(player) { mutableStateOf(player.playbackState == Player.STATE_BUFFERING) }
    var currentPositionMs by remember(uri) { mutableLongStateOf(initialPositionMs.coerceAtLeast(0L)) }
    var durationMs by remember(uri) { mutableLongStateOf(0L) }
    var errorMessage by remember(uri) { mutableStateOf<String?>(null) }
    var gestureMode by remember(uri) { mutableStateOf(GestureMode.NONE) }
    var gestureFeedback by remember(uri) { mutableStateOf<String?>(null) }
    var tool by remember(uri) { mutableStateOf<PlayerTool?>(null) }
    var trackRevision by remember(uri) { mutableIntStateOf(0) }
    var resizeMode by remember(uri) { mutableIntStateOf(when (options.fit) {
        "Fill" -> AspectRatioFrameLayout.RESIZE_MODE_FILL
        "Zoom" -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
        else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
    }) }
    var pictureScale by androidx.compose.runtime.saveable.rememberSaveable(uri) { mutableFloatStateOf(1f) }
    var shortcutsExpanded by remember(uri) { mutableStateOf(false) }
    var nightMode by remember(uri) { mutableStateOf(false) }
    var muted by remember(uri) { mutableStateOf(false) }
    var sleepTimerMinutes by remember(uri) { mutableIntStateOf(0) }
    var resumeAfterCast by remember(player) { mutableStateOf(true) }
    var loopStartMs by remember(uri) { mutableStateOf<Long?>(null) }
    var loopEndMs by remember(uri) { mutableStateOf<Long?>(null) }
    var showControls by remember(uri) { mutableStateOf(true) }

    val importSubtitle = rememberLauncherForActivityResult(com.zplayer.offline.media.OpenLocalDocument()) { doc ->
        if (doc != null) {
            val filename = runCatching { context.contentResolver.query(doc, arrayOf("_display_name"), null, null, null)?.use {
                if (it.moveToFirst()) it.getString(0) else null
            } }.getOrNull().orEmpty()
            val mime = when (filename.substringAfterLast('.').lowercase()) {
                "vtt" -> MimeTypes.TEXT_VTT
                "srt" -> MimeTypes.APPLICATION_SUBRIP
                "ass", "ssa" -> MimeTypes.TEXT_SSA
                else -> null
            }
            if (mime == null) gestureFeedback = "Choose an SRT, VTT, SSA or ASS subtitle file"
            else {
                restartPositionMs = player.currentPosition.coerceAtLeast(0L)
                shouldResumeAfterDecoderChange = player.playWhenReady
                subtitleOffset.set(0L)
                subtitle = MediaItem.SubtitleConfiguration.Builder(doc).setMimeType(mime).setLabel(filename)
                    .setSelectionFlags(C.SELECTION_FLAG_DEFAULT).build()
                errorMessage = null
            }
            tool = null
        }
    }

    fun savePosition() {
        if (!showResumePrompt && player.playerError == null && player.playbackState != Player.STATE_IDLE) {
            currentSave(player.currentPosition.coerceAtLeast(0L), player.duration.coerceAtLeast(0L))
        }
    }

    fun closePlayer() {
        savePosition()
        onBack()
    }

    fun dismissMenu() {
        if (showResumePrompt) closePlayer() else { tool = null; showControls = true }
    }
    BackHandler {
        when {
            tool != null || showResumePrompt -> dismissMenu()
            locked -> gestureFeedback = "Tap the lock to unlock"
            else -> closePlayer()
        }
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onEvents(player: Player, events: Player.Events) {
                showPlay = Util.shouldShowPlayButton(player)
                buffering = player.playbackState == Player.STATE_BUFFERING
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPositionDiscontinuity(oldPosition: Player.PositionInfo, newPosition: Player.PositionInfo, reason: Int) {
                if (!sliderActive && gestureMode != GestureMode.SEEK) currentPositionMs = newPosition.positionMs.coerceAtLeast(0)
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) { showControls = true; currentEndAction?.invoke() }
                if (playbackState == Player.STATE_READY || playbackState == Player.STATE_ENDED) {
                    durationMs = player.duration.takeIf { it > 0L } ?: 0L
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                showControls = true
                // Media3 can try other codecs at initialization, but a codec may fail on its first buffer.
                val decoderFailed = error.errorCode == PlaybackException.ERROR_CODE_DECODER_INIT_FAILED ||
                    error.errorCode == PlaybackException.ERROR_CODE_DECODING_FAILED
                if (options.retrySoftware && activeMode != DecoderMode.SOFTWARE && decoderFailed) {
                    restartPositionMs = player.currentPosition.coerceAtLeast(0L)
                    shouldResumeAfterDecoderChange = player.playWhenReady
                    softwareFallback = true
                    gestureFeedback = "${activeMode.title} unavailable · Using SW"
                    return
                }
                errorMessage = if (error.errorCode == PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND || error.errorCode == PlaybackException.ERROR_CODE_IO_NO_PERMISSION) "This file is unavailable. Open it again from the library." else "Try a different decoder or open another video."
            }

            override fun onTracksChanged(tracks: Tracks) {
                trackRevision++
            }
        }
        val analytics = object : AnalyticsListener {
            override fun onVideoDecoderInitialized(eventTime: AnalyticsListener.EventTime, decoderName: String,
                initializedTimestampMs: Long, initializationDurationMs: Long) {
                activeCodec = decoderName
            }

            override fun onVideoDecoderReleased(eventTime: AnalyticsListener.EventTime, decoderName: String) {
                if (activeCodec == decoderName) activeCodec = null
            }
        }
        player.addAnalyticsListener(analytics)
        player.addListener(listener)
        onDispose {
            savePosition()
            com.zplayer.offline.media.PlaybackService.detach(context, player)
            player.removeAnalyticsListener(analytics)
            player.removeListener(listener)
            player.release()
        }
    }

    var backgroundActive by remember(player) { mutableStateOf(false) }
    DisposableEffect(player, options.backgroundAudio) {
        if (options.backgroundAudio) backgroundActive = com.zplayer.offline.media.PlaybackService.attach(context, player, title)
        onDispose {
            com.zplayer.offline.media.PlaybackService.detach(context, player)
            backgroundActive = false
        }
    }
    val lifecycleOwner = context as? LifecycleOwner
    DisposableEffect(lifecycleOwner, player) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                if (tool == PlayerTool.CAST) {
                    resumeAfterCast = false
                    tool = null
                }
                savePosition()
                if (!backgroundActive) player.pause()
            }
        }
        lifecycleOwner?.lifecycle?.addObserver(observer)
        onDispose { lifecycleOwner?.lifecycle?.removeObserver(observer) }
    }

    val clockVisible = !pip && !locked && (tool == PlayerTool.LOOP || (tool == null && showControls))
    LaunchedEffect(player, clockVisible, isPlaying, sliderActive, gestureMode) {
        if (clockVisible && !sliderActive && gestureMode != GestureMode.SEEK) {
            do {
                currentPositionMs = player.currentPosition.coerceAtLeast(0L)
                if (isPlaying) delay(250)
            } while (isPlaying)
        }
    }
    LaunchedEffect(player, isPlaying) {
        while (isPlaying) {
            delay(10_000)
            savePosition()
        }
    }

    LaunchedEffect(gestureFeedback) {
        if (gestureFeedback != null) {
            delay(1100L)
            gestureFeedback = null
        }
    }

    LaunchedEffect(isPlaying, showControls, showResumePrompt, tool, sliderActive, gestureMode, shortcutsExpanded, fingerDown) {
        if (isPlaying && showControls && !fingerDown && !shortcutsExpanded && !showResumePrompt && tool == null && !sliderActive && gestureMode == GestureMode.NONE) {
            val seconds = options.controlsDelay.substringBefore(' ').toLongOrNull() ?: return@LaunchedEffect
            delay(seconds * 1_000L)
            showControls = false
        }
    }

    LaunchedEffect(player, speed, heldSpeed, repeatVideo) {
        player.setPlaybackSpeed(heldSpeed ?: speed)
        player.repeatMode = if (repeatVideo) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
    }
    LaunchedEffect(player) {
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setPreferredAudioLanguage(trackLanguage(options.audioLanguage))
            .setPreferredTextLanguage(trackLanguage(options.subtitleLanguage))
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !options.subtitles && subtitle == null)
            .build()
    }
    LaunchedEffect(player, muted) {
        player.volume = if (muted) 0f else 1f
    }

    LaunchedEffect(player, sleepTimerMinutes) {
        if (sleepTimerMinutes > 0) {
            delay(sleepTimerMinutes * 60_000L)
            if (tool == PlayerTool.CAST) {
                resumeAfterCast = false
                tool = null
            }
            player.pause()
            sleepTimerMinutes = 0
            gestureFeedback = "Sleep timer finished"
        }
    }

    LaunchedEffect(player, loopStartMs, loopEndMs) {
        val start = loopStartMs
        val end = loopEndMs
        if (start != null && end != null && end > start) {
            while (true) {
                if (player.currentPosition >= end) player.seekTo(start)
                delay(200L)
            }
        }
    }


    fun activateTool(item: PlayerTool) {
        when (item) {
            PlayerTool.NIGHT -> nightMode = !nightMode
            PlayerTool.MUTE -> muted = !muted
            PlayerTool.CAST -> {
                resumeAfterCast = true
                tool = item
            }
            else -> tool = item
        }
    }
    val menu = if (showResumePrompt) PlayerTool.RESUME else tool
    val pictureInPicture = rememberPlayerPip(activity,
        options.autoPictureInPicture && isPlaying && menu == null && !locked && errorMessage == null)
    var controlsHeight by remember { mutableIntStateOf(0) }
    val controlsVisible = showControls && !locked && menu == null && gestureMode == GestureMode.NONE
    val waitingForVideo = buffering && !showPlay && !pip && !locked && menu == null &&
        gestureMode == GestureMode.NONE && !sliderActive && errorMessage == null
    var showBuffering by remember(player) { mutableStateOf(false) }
    LaunchedEffect(player, waitingForVideo) {
        showBuffering = false
        if (waitingForVideo) {
            delay(450L)
            showBuffering = true
        }
    }
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(player) {
                try {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        fingerDown = true
                        do {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                        } while (event.changes.any { it.pressed })
                        fingerDown = false
                    }
                } finally { fingerDown = false }
            }
    ) {
        PlayerVideo(player, resizeMode, if (pip) 1f else pictureScale,
            tool == PlayerTool.CAST || (options.keepAwake && !showPlay), pictureInPicture,
            if (controlsVisible && !pip) controlsHeight else 0,
            matchCadence = isPlaying && !pip && (heldSpeed ?: speed) == 1f)
        if (nightMode) Box(Modifier.fillMaxSize().background(Color(0x55000000)))
        ControlShading(!pip && controlsVisible)
        Box(Modifier.fillMaxSize()
            .pointerInput(locked, options.gestures, player, menu, options.doubleTapJump) {
                if (locked || menu != null) return@pointerInput
                detectTapGestures(onTap = { showControls = !showControls }, onDoubleTap = { point ->
                    if (!locked && options.gestures && player.isCurrentMediaItemSeekable) {
                        val seconds = options.doubleTapJump.substringBefore(' ').toLongOrNull() ?: 10L
                        val delta = seconds * if (point.x < size.width / 2) -1000L else 1000L
                        player.seekFromControls(player.currentPosition + delta, options.fastSeeking)
                        gestureFeedback = if (delta > 0) "+$seconds s" else "−$seconds s"
                    }
                })
            }
            .pointerInput(player, durationMs, locked, pip, menu, options.gestures, options.leftSwipe, options.rightSwipe) {
                if (locked || pip || menu != null || !options.gestures) return@pointerInput
                try {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        val startPosition = player.currentPosition.coerceAtLeast(0L)
                        val startBrightness = brightness
                        val initialHoldSpeed = startingSpeed(options.holdSpeed)
                        val rangeMs = (options.swipeRange.substringBefore(' ').toLongOrNull() ?: 60L) * 1_000
                        var startVolume = -1
                        var maxVolume = 1
                        val assignment = if (down.position.x < size.width / 2f) options.leftSwipe else options.rightSwipe
                        var lastVolume = startVolume
                        val holdDeadline = down.uptimeMillis + viewConfiguration.longPressTimeoutMillis
                        val stepPx = minOf(44.dp.toPx(), size.width / 12f).coerceAtLeast(1f)
                        while (true) {
                            val event = if (gestureMode == GestureMode.NONE) {
                                withTimeoutOrNull((holdDeadline - android.os.SystemClock.uptimeMillis()).coerceAtLeast(0L)) {
                                    awaitPointerEvent(PointerEventPass.Initial)
                                }
                            } else awaitPointerEvent(PointerEventPass.Initial)
                            if (event == null) {
                                gestureMode = GestureMode.SPEED
                                heldSpeed = initialHoldSpeed
                                continue
                            }
                            if (event.changes.count { it.pressed } >= 2) {
                                if (gestureMode == GestureMode.SEEK) currentPositionMs = player.currentPosition.coerceAtLeast(0L)
                                heldSpeed = null
                                gestureMode = GestureMode.ZOOM
                            }
                            if (gestureMode == GestureMode.ZOOM) {
                                val factor = event.calculateZoom()
                                if (factor.isFinite() && factor > 0f && factor != 1f) {
                                    pictureScale = (pictureScale * factor).coerceIn(.5f, 4f)
                                    gestureFeedback = "Zoom ${(pictureScale * 100).roundToInt()}%"
                                }
                                event.changes.forEach { it.consume() }
                            } else {
                                val first = event.changes.firstOrNull { it.id == down.id } ?: break
                                val drag = first.position - down.position
                                if (gestureMode == GestureMode.NONE && drag.getDistance() > viewConfiguration.touchSlop) {
                                    gestureMode = when {
                                        abs(drag.x) >= abs(drag.y) -> if (player.isCurrentMediaItemSeekable && durationMs > 0) GestureMode.SEEK else GestureMode.NONE
                                        assignment == "Brightness" -> GestureMode.BRIGHTNESS
                                        else -> GestureMode.VOLUME
                                    }
                                }
                                when (gestureMode) {
                                    GestureMode.SPEED -> heldSpeed = holdSpeedForDrag(drag.x, stepPx, initialHoldSpeed)
                                    GestureMode.SEEK -> {
                                        val delta = (drag.x / size.width.coerceAtLeast(1) * rangeMs).toLong()
                                        currentPositionMs = (startPosition + delta).coerceIn(0L, durationMs)
                                        gestureFeedback = "${if (delta >= 0) "+" else "−"}${abs(delta).toPlayerTime()}"
                                    }
                                    GestureMode.BRIGHTNESS -> {
                                        applyBrightness(startBrightness - drag.y / size.height.coerceAtLeast(1))
                                        gestureFeedback = "Brightness ${(brightness * 100).roundToInt()}%"
                                    }
                                    GestureMode.VOLUME -> {
                                        if (startVolume < 0) {
                                            startVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                                            maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                                            lastVolume = startVolume
                                        }
                                        val volume = (startVolume - drag.y / size.height.coerceAtLeast(1) * maxVolume).roundToInt().coerceIn(0, maxVolume)
                                        if (volume != lastVolume) {
                                            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, volume, 0)
                                            lastVolume = volume
                                        }
                                        gestureFeedback = "Volume ${volume * 100 / maxVolume}%"
                                    }
                                    else -> Unit
                                }
                                if (gestureMode != GestureMode.NONE) first.consume()
                            }
                            if (event.changes.none { it.pressed }) break
                        }
                        if (gestureMode == GestureMode.SEEK) player.seekFromControls(currentPositionMs, options.fastSeeking)
                        heldSpeed = null
                        gestureMode = GestureMode.NONE
                    }
                } finally { heldSpeed = null; gestureMode = GestureMode.NONE }
            }
        )
        if (!pip && locked) {
            PlayerControlButton(Icons.Default.Lock, "Unlock controls", { showControls = true; locked = false },
                modifier = Modifier.align(Alignment.TopStart).windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(start = 10.dp, top = 4.dp).background(Color.Black.copy(alpha = .42f), CircleShape)
                    .semantics { stateDescription = "Locked" })
        }
        if (!pip) AnimatedVisibility(controlsVisible, enter = fadeIn(tween(140)), exit = fadeOut(tween(160))) {
            Column(Modifier.fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                .padding(horizontal = 10.dp)) {
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                  val toolbarWidth = maxWidth
                  Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    PlayerHintButton("Back", ::closePlayer) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = Color.White) }
                    if (options.showPlayerTitle) Text(title, modifier = Modifier.weight(1f), color = Color.White,
                        style = MaterialTheme.typography.titleMedium.copy(shadow = androidx.compose.ui.graphics.Shadow(Color.Black, blurRadius = 6f)), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    else Spacer(Modifier.weight(1f))
                    PlayerHintButton(if (shortcutsExpanded) "Collapse player tools" else "Expand player tools", onClick = { shortcutsExpanded = !shortcutsExpanded }) {
                        Icon(if (shortcutsExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            if (shortcutsExpanded) "Collapse player tools" else "Expand player tools", tint = Color.White)
                    }
                    PlayerControlButton(Icons.Default.Cast, "Cast to TV", { activateTool(PlayerTool.CAST) }, iconSize = 23.dp)
                    if (toolbarWidth >= 400.dp) PlayerHintButton("Decoder mode", { tool = PlayerTool.DECODER }) {
                        Text(if (activeMode == DecoderMode.SOFTWARE) "SW" else activeMode.title,
                            color = Color.White, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    }
                    if (toolbarWidth >= 560.dp) PlayerControlButton(Icons.Default.Audiotrack, "Audio track", { tool = PlayerTool.AUDIO }, iconSize = 23.dp)
                    if (toolbarWidth >= 460.dp) PlayerControlButton(Icons.Default.Subtitles, "Subtitles", { tool = PlayerTool.SUBTITLES }, iconSize = 23.dp)
                    PlayerControlButton(Icons.Default.MoreVert, "Player options", { tool = PlayerTool.HOME }, iconSize = 23.dp)
                  }
                }

                if (shortcutsExpanded) PlayerShortcuts(speed, nightMode, muted, order != PlayOrder.NORMAL,
                    sleepTimerMinutes > 0, loopStartMs != null, ::activateTool)
            }
        }

        if (!pip && gestureMode == GestureMode.SEEK) {
            SwipeTimeline(currentPositionMs, durationMs, Modifier.align(Alignment.BottomCenter))
        }

        if (!pip && gestureMode == GestureMode.SPEED) {
            heldSpeed?.let { HoldSpeedBar(it, Modifier.align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing).padding(top = 12.dp)) }
        } else if ((gestureMode == GestureMode.SEEK || sliderActive) && !pip) Box(Modifier.align(Alignment.Center)) {
            SeekPreview(context, uri, currentPositionMs, currentPositionMs.toPlayerTime(), options.seekPreviews,
                (player.videoFormat?.frameRate ?: 0f) > 45 || player.videoSize.width > 1920 || player.videoSize.height > 1920)
        } else if (waitingForVideo && showBuffering) {
            CircularProgressIndicator(
                modifier = Modifier.align(Alignment.Center).size(32.dp).semantics { contentDescription = "Buffering video" },
                color = Color.White,
                strokeWidth = 3.dp,
            )
        } else gestureFeedback?.let { feedback ->
            Surface(
                modifier = Modifier.align(Alignment.Center).padding(top = 120.dp),
                color = Color(0xCC17191D),
                contentColor = Color.White,
                shape = RoundedCornerShape(18.dp),
            ) {
                Text(feedback, modifier = Modifier.padding(horizontal = 18.dp, vertical = 11.dp), fontWeight = FontWeight.SemiBold)
            }
        }

        if (errorMessage != null && !pip) {
            Surface(
                modifier = Modifier.align(Alignment.Center).padding(horizontal = 28.dp),
                color = Color(0xF01B1D22),
                shape = RoundedCornerShape(22.dp),
            ) {
                Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Couldn't play this video", color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Text(errorMessage.orEmpty(), color = Color.LightGray, style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(14.dp))
                    Button(onClick = {
                        errorMessage = null
                        player.prepare()
                        player.play()
                    }) { Text("Try again") }
                }
            }
        }

        if (!pip) AnimatedVisibility(controlsVisible, Modifier.align(Alignment.BottomCenter),
            enter = fadeIn(tween(140)), exit = fadeOut(tween(160))) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .onSizeChanged { controlsHeight = it.height }
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
                    .padding(horizontal = 16.dp, vertical = 2.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(currentPositionMs.toPlayerTime(), color = Color.White, style = MaterialTheme.typography.labelMedium)
                    val timeline = remember(player) { SliderState() }
                    timeline.value = if (durationMs > 0L) (currentPositionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
                    Slider(
                        modifier = Modifier.weight(1f).semantics { contentDescription = "Video position" },
                        state = timeline,
                        onValueChange = { fraction: Float ->
                            if (durationMs > 0L) {
                                val nextPosition = (fraction * durationMs).toLong()
                                currentPositionMs = nextPosition
                                restartPositionMs = nextPosition
                                sliderActive = true
                            }
                        },
                        onValueChangeFinished = {
                            player.seekFromControls(currentPositionMs, options.fastSeeking)
                            sliderActive = false
                        },
                        enabled = durationMs > 0L && player.isCurrentMediaItemSeekable,
                        track = { state: SliderState -> PositionTrack(Modifier.fillMaxWidth()) { state.value } },
                        thumb = { Spacer(Modifier.size(10.dp)) },
                    )
                    Text(if (options.showRemaining) "−${(durationMs - currentPositionMs).coerceAtLeast(0L).toPlayerTime()}"
                        else durationMs.toPlayerTime(), color = Color.White, style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.clickable(onClickLabel = "Toggle remaining time") {
                            options.showRemaining = !options.showRemaining
                        }.padding(vertical = 12.dp))
                }
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    PlayerControlButton(Icons.Default.Lock, "Lock controls", { shortcutsExpanded = false; locked = true },
                        modifier = Modifier.align(Alignment.CenterStart))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        PlayerControlButton(Icons.Default.SkipPrevious, "Previous video", { previous?.invoke() },
                            enabled = previous != null, iconSize = 30.dp)
                        PlayerControlButton(if (showPlay) Icons.Default.PlayArrow else Icons.Default.Pause,
                            if (showPlay) "Play" else "Pause", { Util.handlePlayPauseButtonAction(player) }, iconSize = 40.dp)
                        PlayerControlButton(Icons.Default.SkipNext, "Next video", {
                            if (next != null) next() else gestureFeedback = "End of queue · Hold Next for playback order"
                        }, iconSize = 30.dp, onHold = { tool = PlayerTool.REPEAT })
                    }
                    Row(Modifier.align(Alignment.CenterEnd)) {
                        if (pictureInPicture.supported) PlayerHintButton("Picture-in-picture", {
                            if (!pictureInPicture.enter())
                                gestureFeedback = "Picture-in-picture is unavailable"
                        }) { Icon(Icons.Default.PictureInPictureAlt, "Picture-in-picture", tint = Color.White) }
                        PlayerHintButton("Screen fit", { tool = PlayerTool.FIT }) { Icon(Icons.Default.AspectRatio, "Screen fit", tint = Color.White) }
                    }
                }
            }
        }
        if (!pip) PlayerSideMenu(menu, ::dismissMenu) { opened ->
            val fitModes = listOf("Fit" to AspectRatioFrameLayout.RESIZE_MODE_FIT,
                "Fill" to AspectRatioFrameLayout.RESIZE_MODE_FILL, "Zoom" to AspectRatioFrameLayout.RESIZE_MODE_ZOOM)
            when (opened) {
                PlayerTool.CAST -> if (menu == PlayerTool.CAST) TvMenu(uri, title, player) { resumeAfterCast }
                PlayerTool.CUSTOMIZE -> CustomizeControls()
                PlayerTool.HOME -> PlayerTool.entries.filter { it != PlayerTool.HOME && it != PlayerTool.RESUME }.forEach { item ->
                    val detail = when (item) {
                        PlayerTool.DECODER -> activeMode.title
                        PlayerTool.REPEAT -> order.label
                        PlayerTool.SPEED -> speed.speedLabel()
                        PlayerTool.FIT -> fitModes.first { it.second == resizeMode }.first
                        PlayerTool.TIMER -> if (sleepTimerMinutes == 0) "Off" else "$sleepTimerMinutes min"
                        PlayerTool.LOOP -> if (loopStartMs != null) "A set" else "Off"
                        PlayerTool.BRIGHTNESS -> "${(brightness * 100).roundToInt()}%"
                        else -> null
                    }
                    val active = when (item) {
                        PlayerTool.NIGHT -> nightMode
                        PlayerTool.MUTE -> muted
                        PlayerTool.REPEAT -> order != PlayOrder.NORMAL
                        else -> null
                    }
                    PlayerMenuRow(item.label, active, icon = item.icon, detail = detail) { activateTool(item) }
                }
                PlayerTool.DECODER -> {
                    if (menu == PlayerTool.DECODER) VideoFrameStats(player)
                    if (softwareFallback) PlayerMenuText(
                        "${decoderMode.title} couldn’t decode this video. Using SW for this video only.",
                        MaterialTheme.typography.bodySmall)
                    activeCodec?.let { PlayerMenuText("Active decoder · $it", MaterialTheme.typography.bodySmall) }
                    DecoderMode.entries.forEach { mode ->
                        PlayerMenuRow(if (mode == DecoderMode.SOFTWARE) "SW · Software" else mode.title,
                            checked = mode == activeMode, detail = mode.description) {
                            if (activeMode != mode || softwareFallback) {
                                restartPositionMs = player.currentPosition.coerceAtLeast(0L)
                                shouldResumeAfterDecoderChange = player.playWhenReady
                                savePosition()
                                errorMessage = null
                                softwareFallback = false
                                if (mode != decoderMode) onDecoderModeChange(mode)
                            }
                            tool = null
                        }
                    }
                }
                PlayerTool.BOOKMARKS -> BookmarksMenu(uri, player, ::dismissMenu)
                PlayerTool.SPEED -> SpeedOptions(speed, { speed = it }, ::dismissMenu)
                PlayerTool.FIT -> fitModes.forEach { (name, mode) ->
                    PlayerMenuRow(name, resizeMode == mode) { resizeMode = mode; pictureScale = 1f; tool = null }
                }
                PlayerTool.TIMER -> listOf(0, 15, 30, 60).forEach { minutes ->
                    PlayerMenuRow(if (minutes == 0) "Off" else "$minutes min", sleepTimerMinutes == minutes) {
                        sleepTimerMinutes = minutes; tool = null
                    }
                }
                PlayerTool.BRIGHTNESS -> {
                    val level = remember { SliderState(brightness, 0, .05f..1f) }
                    level.value = brightness
                    Slider(state = level, onValueChange = ::applyBrightness,
                        modifier = Modifier.padding(horizontal = 12.dp))
                }
                PlayerTool.LOOP -> {
                    PlayerMenuRow(loopStartMs?.let { "A · ${it.toPlayerTime()}" } ?: "Set A") {
                        loopStartMs = player.currentPosition; loopEndMs = null
                    }
                    PlayerMenuRow(loopEndMs?.let { "B · ${it.toPlayerTime()}" } ?: "Set B",
                        enabled = loopStartMs?.let { currentPositionMs > it } == true) { loopEndMs = player.currentPosition }
                    PlayerMenuRow("Clear") { loopStartMs = null; loopEndMs = null }
                }
                PlayerTool.AUDIO, PlayerTool.SUBTITLES -> {
                    val isAudio = opened == PlayerTool.AUDIO
                    val type = if (isAudio) C.TRACK_TYPE_AUDIO else C.TRACK_TYPE_TEXT
                    val groups = remember(player, trackRevision, type) { player.currentTracks.groups.filter { it.type == type } }
                    if (!isAudio) PlayerMenuRow("Open subtitle file…", icon = Icons.Default.FolderOpen) {
                        importSubtitle.launch(arrayOf("*/*"))
                    }
                    var number = 0
                    groups.forEach { group ->
                        repeat(group.length) { index ->
                            number++
                            val format = group.getTrackFormat(index)
                            val language = format.language?.takeUnless { it == "und" }?.let {
                                java.util.Locale.forLanguageTag(it).displayLanguage
                            }
                            val name = format.label ?: listOfNotNull(if (isAudio) "Audio track #$number" else "Subtitle #$number", language).joinToString(" · ")
                            PlayerMenuRow(name, group.isTrackSelected(index), enabled = group.isTrackSupported(index)) {
                                selectTrack(player, group, index, type)
                            }
                        }
                    }
                    PlayerMenuRow(if (isAudio) "Disable audio" else "Off", groups.none { it.isSelected }) {
                        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                            .clearOverridesOfType(type).setTrackTypeDisabled(type, true).build()
                    }
                    if (!isAudio && groups.isNotEmpty()) SubtitleTiming(subtitleOffset)
                    if (groups.isEmpty()) PlayerMenuText(if (isAudio) "No audio tracks found." else "No embedded subtitles found.",
                        MaterialTheme.typography.bodySmall)
                }
                PlayerTool.RESUME -> {
                    PlayerMenuRow("Resume", icon = Icons.Default.PlayArrow, detail = initialPositionMs.toPlayerTime()) {
                        showResumePrompt = false
                        restartPositionMs = initialPositionMs.coerceAtLeast(0L)
                        shouldResumeAfterDecoderChange = true
                        player.seekTo(restartPositionMs)
                        player.play()
                    }
                    PlayerMenuRow("Start over", icon = Icons.Default.Replay) {
                        showResumePrompt = false
                        restartPositionMs = 0L
                        currentPositionMs = 0L
                        player.seekTo(0L)
                        currentSave(0L, player.duration.takeIf { it > 0L } ?: 0L)
                        shouldResumeAfterDecoderChange = true
                        player.play()
                    }
                }
                PlayerTool.REPEAT -> PlayOrderMenu(order, queueSize) { selected ->
                    onOrderChange(selected)
                    gestureFeedback = selected.label
                    dismissMenu()
                }
                PlayerTool.NIGHT, PlayerTool.MUTE -> Unit
            }
        }
    }
}

private fun selectTrack(player: ExoPlayer, group: Tracks.Group, index: Int, trackType: Int) {
    player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
        .clearOverridesOfType(trackType)
        .setTrackTypeDisabled(trackType, false)
        .addOverride(TrackSelectionOverride(group.mediaTrackGroup, index))
        .build()
}

@androidx.annotation.OptIn(UnstableApi::class)
private fun createPlayer(context: Context, uri: String, positionMs: Long, mode: DecoderMode, playWhenReady: Boolean, subtitle: MediaItem.SubtitleConfiguration?, subtitleOffset: AtomicLong): ExoPlayer {
    val renderersFactory = playbackRenderers(context, mode, subtitleOffset)
    // Keep a few seconds ready, with a byte limit for high-bitrate camera files.
    val loadControl = androidx.media3.exoplayer.DefaultLoadControl.Builder()
        .setBufferDurationsMsForLocalPlayback(3_000, 8_000, 500, 1_000)
        .setPrioritizeTimeOverSizeThresholdsForLocalPlayback(false)
        .build()
    return ExoPlayer.Builder(context, renderersFactory).setLoadControl(loadControl).build().apply {
        setAudioAttributes(androidx.media3.common.AudioAttributes.DEFAULT, true)
        setHandleAudioBecomingNoisy(true)
        val item = MediaItem.Builder().setUri(uri.toUri()).setSubtitleConfigurations(listOfNotNull(subtitle)).build()
        setMediaItem(item, positionMs.coerceAtLeast(0L))
        this.playWhenReady = playWhenReady
        prepare()
    }
}

internal enum class PlayerTool(val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector) {
    HOME("Player options", Icons.Default.MoreVert),
    CUSTOMIZE("Customize controls", Icons.Default.Tune), CAST("Cast to TV", Icons.Default.Cast),
    BOOKMARKS("Bookmarks", Icons.Default.Bookmark),
    SPEED("Playback speed", Icons.Default.Speed),
    DECODER("Decoder mode", Icons.Default.Memory), FIT("Screen fit", Icons.Default.AspectRatio),
    BRIGHTNESS("Brightness", Icons.Default.Brightness6), TIMER("Sleep timer", Icons.Default.Timer),
    LOOP("A–B repeat", Icons.Default.Loop), MUTE("Mute", Icons.AutoMirrored.Filled.VolumeOff),
    NIGHT("Night mode", Icons.Default.DarkMode), REPEAT("Playback order", Icons.Default.Repeat),
    AUDIO("Audio track", Icons.Default.Audiotrack), SUBTITLES("Subtitles", Icons.Default.Subtitles),
    RESUME("Continue watching?", Icons.Default.PlayArrow)
}

internal fun Float.speedLabel() = "${toString().removeSuffix(".0")}×"

private enum class GestureMode { NONE, SEEK, VOLUME, BRIGHTNESS, ZOOM, SPEED }

internal fun Long.toPlayerTime(): String {
    val seconds = (this / 1_000L).coerceAtLeast(0L)
    val hours = seconds / 3_600L
    val minutes = (seconds % 3_600L) / 60L
    val remainingSeconds = seconds % 60L
    val prefix = if (hours > 0L) "$hours:" else ""
    return prefix + minutes.toString().padStart(2, '0') + ":" + remainingSeconds.toString().padStart(2, '0')
}

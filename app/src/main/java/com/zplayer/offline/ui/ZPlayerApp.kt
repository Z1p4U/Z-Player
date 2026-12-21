package com.zplayer.offline.ui

import android.app.Activity
import android.content.pm.ActivityInfo
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.core.net.toUri
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.zplayer.offline.media.DecoderMode
import com.zplayer.offline.media.LocalOptions
import com.zplayer.offline.media.MediaRepository
import com.zplayer.offline.media.PlaybackProgressStore
import com.zplayer.offline.media.PlayOrder
import com.zplayer.offline.media.PlayerPreferences
import com.zplayer.offline.media.VideoFile
import com.zplayer.offline.ui.components.ArtworkCache
import com.zplayer.offline.ui.components.LocalArtworkCache
import com.zplayer.offline.ui.screens.folders.FoldersScreen
import com.zplayer.offline.ui.screens.history.HistoryScreen
import com.zplayer.offline.ui.screens.library.DeviceCapacity
import com.zplayer.offline.ui.screens.library.LibraryScreen
import com.zplayer.offline.ui.screens.player.PlayerScreen
import com.zplayer.offline.ui.screens.settings.SettingsScreen
import com.zplayer.offline.ui.selection.BrowserActions
import com.zplayer.offline.ui.selection.BrowserSelection
import com.zplayer.offline.ui.selection.LocalActiveSelection
import com.zplayer.offline.ui.selection.LocalSelection
import com.zplayer.offline.ui.selection.SelectionFooter
import com.zplayer.offline.ui.selection.SelectionHeader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private enum class MainTab(val label: String) {
    Library("Library"), Folders("Folders"), History("History"), Settings("Settings")
}

@Composable
fun ZPlayerApp(
    darkTheme: Boolean,
    onDarkThemeChange: (Boolean) -> Unit,
    libraryAccessGranted: Boolean,
    onRequestLibraryAccess: () -> Unit,
    onOpenVideo: () -> Unit,
    activeVideoUri: String?,
    activeVideoTitle: String,
    activeVideoPositionMs: Long,
    onStartVideo: (String, String, Long) -> Unit,
    onCloseVideo: () -> Unit,
) {
    val context = LocalContext.current
    val progressStore = remember(context) { PlaybackProgressStore(context) }
    val preferences = remember(context) { PlayerPreferences(context) }
    var decoderModeName by rememberSaveable { mutableStateOf(preferences.decoderMode().name) }
    val decoderMode = DecoderMode.valueOf(decoderModeName)
    var rememberPosition by rememberSaveable { mutableStateOf(preferences.rememberPosition()) }
    var refreshing by remember { mutableStateOf(false) }
    var refreshCounter by remember { mutableIntStateOf(0) }
    DisposableEffect(context, libraryAccessGranted, activeVideoUri == null) {
        val handler = android.os.Handler(android.os.Looper.getMainLooper())
        val refresh = Runnable { refreshCounter++ }
        val observer = object : android.database.ContentObserver(handler) {
            override fun onChange(selfChange: Boolean) {
                handler.removeCallbacks(refresh)
                handler.postDelayed(refresh, 250)
            }
        }
        val registered = activeVideoUri == null && libraryAccessGranted && runCatching {
            context.contentResolver.registerContentObserver(android.provider.MediaStore.Video.Media.EXTERNAL_CONTENT_URI, true, observer)
        }.isSuccess
        onDispose {
            handler.removeCallbacks(refresh)
            if (registered) context.contentResolver.unregisterContentObserver(observer)
        }
    }
    val options = LocalOptions.current
    val scan by key(libraryAccessGranted) {
        produceState<List<VideoFile>?>(null, refreshCounter, rememberPosition) {
            value = withContext(Dispatchers.IO) {
                MediaRepository.loadVideos(context, libraryAccessGranted).map { progressStore.withPosition(it, rememberPosition) }
            }
            if (refreshing) kotlinx.coroutines.delay(350)
            refreshing = false
        }
    }
    val scanned = scan.orEmpty()
    val capacity by produceState<DeviceCapacity?>(null, refreshCounter) {
        value = withContext(Dispatchers.IO) {
            try {
                val disk = android.os.StatFs(android.os.Environment.getDataDirectory().absolutePath)
                DeviceCapacity(disk.totalBytes, disk.availableBytes).takeIf { it.total > 0 }
            } catch (_: IllegalArgumentException) {
                null
            }
        }
    }
    val artworkCache = remember(libraryAccessGranted) { ArtworkCache() }
    var selectedTabName by rememberSaveable { mutableStateOf(MainTab.Folders.name) }
    val selectedTab = MainTab.valueOf(selectedTabName)

    val videoFiles = remember(scanned, options.showHidden, options.hidden) { scanned.filter { options.showHidden || it.uri.toString() !in options.hidden } }
    val tabState = rememberSaveableStateHolder()
    var actionRequest by remember { mutableStateOf<BrowserSelection?>(null) }
    // File operations keep their input stable while Android's consent UI is open.
    androidx.compose.runtime.LaunchedEffect(videoFiles) {
        if (actionRequest?.action == "") actionRequest = null
    }
    var explicitQueue by rememberSaveable { mutableStateOf(false) }
    var chosenDecoder by rememberSaveable { mutableStateOf<String?>(null) }
    var queue by remember { mutableStateOf(if (explicitQueue) options.savedQueue() else emptyList()) }
    fun play(video: VideoFile, visible: List<VideoFile>) {
        chosenDecoder = null
        explicitQueue = false
        queue = visible.map { it.uri.toString() }
        onStartVideo(video.uri.toString(), video.name, video.positionMs)
    }
    fun playSelection(files: List<VideoFile>, mode: DecoderMode?) {
        val first = files.firstOrNull() ?: return
        play(first, files)
        chosenDecoder = mode?.name
        options.saveQueue(queue)
        explicitQueue = true
        actionRequest = null
    }
    val isPlayingVideo = activeVideoUri != null
    DisposableEffect(context, isPlayingVideo) {
        val activity = context as? Activity
        if (isPlayingVideo) activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        onDispose {
            if (isPlayingVideo) activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    if (activeVideoUri != null) {
        // Keep one order for this viewing session so Previous retraces the shuffled queue.
        var order by remember { mutableStateOf(if (options.repeat) PlayOrder.ONE else PlayOrder.NORMAL) }
        val available = remember(videoFiles) { videoFiles.associateBy { it.uri.toString() } }
        val playlist = remember(queue, available, order) {
            val ids = if (queue.isEmpty()) available.keys.toList() else queue.filter { it in available }
            order.arrange(ids, activeVideoUri)
        }
        fun adjacent(step: Int, automatic: Boolean = false): (() -> Unit)? {
            val id = order.neighbor(playlist, activeVideoUri, step) ?: return null
            val file = available[id] ?: return null
            return { onStartVideo(id, file.name, if (automatic) -1L else file.positionMs) }
        }
        key(activeVideoUri) { PlayerScreen(
            order = order, queueSize = if (activeVideoUri in available) playlist.size else 1,
            onOrderChange = { order = it },
            onEnded = if (order.advance(explicitQueue || options.nextVideo)) adjacent(1, automatic = true) else null,
            previous = adjacent(-1),
            next = adjacent(1),
            uri = activeVideoUri,
            title = activeVideoTitle,
            initialPositionMs = activeVideoPositionMs,
            decoderMode = chosenDecoder?.let(DecoderMode::valueOf) ?: decoderMode,
            onDecoderModeChange = { mode ->
                chosenDecoder = null
                decoderModeName = mode.name
                preferences.setDecoderMode(mode)
            },
            onBack = {
                chosenDecoder = null
                explicitQueue = false
                options.clearQueue()
                onCloseVideo()
                refreshCounter++
            },
            onSavePosition = { position, duration ->
                progressStore.save(
                    activeVideoUri.toUri(),
                    position,
                    duration,
                    rememberPosition = rememberPosition,
                    recordHistory = options.saveHistory,
                )
            },
        ) }
        return
    }

    CompositionLocalProvider(LocalArtworkCache provides artworkCache, LocalSelection provides { actionRequest = it }, LocalActiveSelection provides actionRequest) {
        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = { actionRequest?.let { SelectionHeader(it) { actionRequest = null } } },
            bottomBar = {
                Column {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface,
                        windowInsets = if (actionRequest == null) androidx.compose.material3.NavigationBarDefaults.windowInsets
                            else WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)) {
                        MainTab.entries.forEach { item ->
                            val icon = when (item) {
                                MainTab.Library -> Icons.Default.VideoLibrary
                                MainTab.Folders -> Icons.Default.FolderOpen
                                MainTab.History -> Icons.Default.History
                                MainTab.Settings -> Icons.Default.Settings
                            }
                            NavigationBarItem(
                                selected = selectedTab == item,
                                onClick = { actionRequest = null; selectedTabName = item.name },
                                icon = { Icon(icon, contentDescription = null) },
                                label = { Text(item.label) },
                            )
                        }
                    }
                    actionRequest?.let { SelectionFooter(it) }
                }
            },
        ) { innerPadding ->
            if (scan == null && selectedTab != MainTab.Settings) {
                Box(Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
                    androidx.compose.material3.CircularProgressIndicator(Modifier.size(30.dp))
                }
                return@Scaffold
            }
            val content: @Composable () -> Unit = {
                tabState.SaveableStateProvider(selectedTab.name) {
                    when (selectedTab) {
                        MainTab.Library -> LibraryScreen(
                            modifier = Modifier.fillMaxSize(),
                            onThemeClick = { onDarkThemeChange(!darkTheme) },
                            videos = videoFiles,
                            libraryAccessGranted = libraryAccessGranted,
                            onRequestLibraryAccess = onRequestLibraryAccess,
                            onOpenVideo = onOpenVideo,
                            onRefresh = { refreshCounter++ },
                            lastPlayedVideo = remember(videoFiles) { videoFiles.maxByOrNull { it.lastPlayedAtMs }?.takeIf { it.lastPlayedAtMs > 0 } },
                            playPlaylist = { playSelection(it, null) },
                            openHistory = { selectedTabName = MainTab.History.name },
                            openFolders = { selectedTabName = MainTab.Folders.name },
                            capacity = capacity,
                            onVideoClick = ::play,
                        )
                        MainTab.Folders -> FoldersScreen(
                            modifier = Modifier.fillMaxSize(),
                            videos = videoFiles,
                            libraryAccessGranted = libraryAccessGranted,
                            onVideoClick = ::play,
                            onOpenVideo = onOpenVideo,
                            onRequestLibraryAccess = onRequestLibraryAccess,
                        )
                        MainTab.History -> HistoryScreen(
                            modifier = Modifier.fillMaxSize(),
                            videos = videoFiles,
                            clearHistory = { progressStore.clearHistory(); refreshCounter++ },
                            onVideoClick = ::play,
                        )
                        MainTab.Settings -> SettingsScreen(
                            modifier = Modifier.fillMaxSize(),
                            darkTheme = darkTheme,
                            onDarkThemeChange = onDarkThemeChange,
                            decoderMode = decoderMode,
                            rememberPosition = rememberPosition,
                            onRememberPositionChange = { enabled ->
                                rememberPosition = enabled
                                preferences.setRememberPosition(enabled)
                                if (!enabled) progressStore.clearSavedPositions()
                                refreshCounter++
                            },
                            onDecoderModeChange = { mode ->
                                decoderModeName = mode.name
                                preferences.setDecoderMode(mode)
                            },
                        )
                    }
                }
            }
            val contentBounds = Modifier.fillMaxSize().padding(innerPadding).consumeWindowInsets(innerPadding)
            if (selectedTab == MainTab.Settings) Box(contentBounds) { content() }
            else androidx.compose.material3.pulltorefresh.PullToRefreshBox(
                isRefreshing = refreshing,
                onRefresh = { if (actionRequest == null) { refreshing = true; refreshCounter++ } },
                modifier = contentBounds,
            ) { content() }
        }
        actionRequest?.let { request ->
            key(request) {
                BrowserActions(request, close = { actionRequest = null }, refresh = { refreshCounter++ },
                    play = ::playSelection, rebuild = { artworkCache.rebuild(context, it) })
            }
        }
    }
}

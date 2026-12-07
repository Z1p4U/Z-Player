package com.zplayer.offline.ui.screens.library

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zplayer.offline.media.LocalOptions
import com.zplayer.offline.media.VideoFile
import com.zplayer.offline.ui.browser.VideoSort
import com.zplayer.offline.ui.browser.sortedForDisplay
import com.zplayer.offline.ui.components.EmptyState
import com.zplayer.offline.ui.components.VideoFields
import com.zplayer.offline.ui.screens.playlists.PlaylistsScreen
import com.zplayer.offline.ui.selection.BrowserSelection
import com.zplayer.offline.ui.selection.LocalActiveSelection
import com.zplayer.offline.ui.selection.LocalSelection
import com.zplayer.offline.ui.selection.videoEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LibraryScreen(
    modifier: Modifier = Modifier,
    onThemeClick: () -> Unit,
    videos: List<VideoFile>,
    libraryAccessGranted: Boolean,
    onRequestLibraryAccess: () -> Unit,
    onOpenVideo: () -> Unit,
    onRefresh: () -> Unit,
    lastPlayedVideo: VideoFile?,
    playPlaylist: (List<VideoFile>) -> Unit,
    openHistory: () -> Unit,
    openFolders: () -> Unit,
    capacity: DeviceCapacity?,
    onVideoClick: (VideoFile, List<VideoFile>) -> Unit,
) {
    val options = LocalOptions.current
    var search by rememberSaveable { mutableStateOf(false) }
    val selection = LocalActiveSelection.current
    val selecting = selection != null
    var playlistsOpen by rememberSaveable { mutableStateOf(false) }
    val manage = LocalSelection.current
    var allVideos by rememberSaveable { mutableStateOf(false) }
    var overflow by remember { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var selectedFilter by rememberSaveable { mutableStateOf("All videos") }
    val overview = !allVideos && !search && !selecting
    fun leaveList() {
        when {
            search -> { search = false; query = "" }
            else -> { allVideos = false; selectedFilter = "All videos" }
        }
    }
    fun openList(filter: String) {
        selectedFilter = filter
        allVideos = true
    }
    BackHandler(!overview && !selecting, onBack = ::leaveList)
    val gridMode = options.grid
    var sortName by rememberSaveable { mutableStateOf(VideoSort.DATE.name) }
    var ascending by rememberSaveable { mutableStateOf(false) }
    var showFilterSheet by remember { mutableStateOf(false) }
    var showDuration by rememberSaveable { mutableStateOf(true) }
    var showResolution by rememberSaveable { mutableStateOf(true) }
    var showSize by rememberSaveable { mutableStateOf(true) }
    var showFolder by rememberSaveable { mutableStateOf(false) }
    var showDate by rememberSaveable { mutableStateOf(false) }
    var showDurationOnThumbnail by rememberSaveable { mutableStateOf(true) }
    val sortOption = VideoSort.valueOf(sortName)
    val favorites = options.favorites
    // MediaStore supplies newest first, and picker-only entries have no indexed date.
    val useLibraryOrder = query.isBlank() && selectedFilter == "All videos" && sortOption == VideoSort.DATE && !ascending
    val filteredVideos by produceState<List<VideoFile>?>(null, videos, query, selectedFilter, favorites, sortOption, ascending, overview) {
        if (overview || useLibraryOrder) return@produceState
        value = withContext(Dispatchers.Default) {
            videos.filter { file ->
                (query.isBlank() || file.name.contains(query, true) || file.folderName.contains(query, true)) &&
                    when (selectedFilter) {
                        "Favorites" -> file.uri.toString() in favorites
                        "4K" -> file.resolutionLabel == "4K"
                        "Continue watching" -> file.positionMs > 0L
                        else -> true
                    }
            }.sortedForDisplay(sortOption, ascending)
        }
    }
    val visible = if (selection != null) remember(selection) { selection.entries.map { it.files.first() } }
        else if (useLibraryOrder) videos else filteredVideos.orEmpty()

    if (playlistsOpen) {
        PlaylistsScreen(videos, close = { playlistsOpen = false }, play = playPlaylist)
        return
    }
    Column(modifier = modifier.fillMaxSize()) {
        if (!selecting) TopAppBar(
            title = {
                Text(when { search -> "Search videos"; allVideos -> selectedFilter; else -> "Z Player" },
                    style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            },
            navigationIcon = {
                if (!overview) IconButton(onClick = ::leaveList) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
            },
            actions = {
                IconButton(onClick = { search = !search; if (!search) query = "" }) { Icon(Icons.Default.Search, "Search library") }
                IconButton(onClick = { options.grid = !gridMode; allVideos = true }) { Icon(if (gridMode) Icons.AutoMirrored.Filled.ViewList else Icons.Default.GridView, "Change layout") }
                Box {
                    IconButton(onClick = { overflow = true }) { Icon(Icons.Default.MoreVert, "Library options") }
                    DropdownMenu(overflow, { overflow = false }) {
                        listOf("View options", "Playlists", "Select videos", "Choose a video", "Scan library", "Switch theme").forEach { item ->
                            DropdownMenuItem(text = { Text(item) }, onClick = {
                                overflow = false
                                when (item) {
                                    "Playlists" -> playlistsOpen = true
                                    "Select videos" -> manage(BrowserSelection((if (overview) videos else visible).map(::videoEntry), emptySet()))
                                    "View options" -> showFilterSheet = true
                                    "Choose a video" -> onOpenVideo()
                                    "Scan library" -> if (libraryAccessGranted) onRefresh() else onRequestLibraryAccess()
                                    else -> onThemeClick()
                                }
                            })
                        }
                    }
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
        )

        if (!libraryAccessGranted && videos.isEmpty()) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                androidx.compose.foundation.Image(painterResource(com.zplayer.offline.R.drawable.welcome_coast), null,
                    modifier = Modifier.fillMaxWidth().aspectRatio(1.85f).clip(RoundedCornerShape(20.dp)),
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                Text("Your collection.\nOne great player.", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text("Allow access to browse videos on this device, or choose a single video to play.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Button(onClick = onRequestLibraryAccess, modifier = Modifier.fillMaxWidth()) { Text("Grant video access") }
                TextButton(onClick = onOpenVideo) { Text("Choose a video") }
            }
            return@Column
        }

        if (videos.isEmpty()) {
            EmptyState(
                modifier = Modifier.fillMaxSize(),
                icon = Icons.Default.VideoLibrary,
                title = "No videos found",
                description = "Videos stored on this device will appear here.",
                primaryAction = "Scan media",
                onPrimary = onRefresh,
                secondaryAction = "Choose a video",
                onSecondary = onOpenVideo,
            )
            return@Column
        }

        val fields = VideoFields(
            showDuration = showDuration, showResolution = showResolution, showSize = showSize,
            showFolder = showFolder, showDate = showDate, durationOnThumbnail = showDurationOnThumbnail,
        )
        if (overview) {
            LibraryOverviewScreen(
                videos = videos, lastPlayedVideo = lastPlayedVideo, capacity = capacity,
                openList = ::openList, openFolders = openFolders, openHistory = openHistory,
                openPlaylists = { playlistsOpen = true }, onRefresh = onRefresh, onVideoClick = onVideoClick,
                fields = fields,
            )
            return@Column
        }

        LibraryVideosScreen(
            visible = visible, search = search, query = query, onQueryChange = { query = it },
            selectedFilter = selectedFilter, onFilterChange = { selectedFilter = it },
            sortLabel = "${sortOption.label} ${if (ascending) "↑" else "↓"}",
            filterReady = filteredVideos != null, fields = fields, openFilter = { showFilterSheet = true },
            playLastVideo = lastPlayedVideo?.let { last -> { onVideoClick(last, videos) } },
            onVideoClick = onVideoClick,
        )
    }

    if (showFilterSheet) {
        LibraryFilterDialog(
            gridMode = gridMode,
            onGridModeChange = { options.grid = it; allVideos = true },
            selectedFilter = selectedFilter,
            onFilterChange = ::openList,
            sortOption = sortOption,
            onSortChange = { sortName = it.name; allVideos = true },
            ascending = ascending,
            onAscendingChange = { ascending = it; allVideos = true },
            showDuration = showDuration,
            onShowDurationChange = { showDuration = it },
            showResolution = showResolution,
            onShowResolutionChange = { showResolution = it },
            showSize = showSize,
            onShowSizeChange = { showSize = it },
            showFolder = showFolder,
            onShowFolderChange = { showFolder = it },
            showDate = showDate,
            onShowDateChange = { showDate = it },
            showDurationOnThumbnail = showDurationOnThumbnail,
            onShowDurationOnThumbnailChange = { showDurationOnThumbnail = it },
            onDismiss = { showFilterSheet = false },
        )
    }
}

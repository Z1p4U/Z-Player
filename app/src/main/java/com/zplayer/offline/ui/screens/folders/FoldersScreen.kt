package com.zplayer.offline.ui.screens.folders

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zplayer.offline.media.LocalOptions
import com.zplayer.offline.media.VideoFile
import com.zplayer.offline.ui.browser.VideoSort
import com.zplayer.offline.media.toSizeLabel
import com.zplayer.offline.ui.components.EmptyState
import com.zplayer.offline.ui.selection.BrowserEntry
import com.zplayer.offline.ui.selection.BrowserSelection
import com.zplayer.offline.ui.selection.LocalActiveSelection
import com.zplayer.offline.ui.selection.LocalSelection

@Composable
internal fun FoldersScreen(
    modifier: Modifier = Modifier,
    videos: List<VideoFile>,
    libraryAccessGranted: Boolean,
    onVideoClick: (VideoFile, List<VideoFile>) -> Unit,
    onOpenVideo: () -> Unit,
    onRequestLibraryAccess: () -> Unit,
) {
    var search by rememberSaveable { mutableStateOf(false) }
    var selectedFolder by rememberSaveable { mutableStateOf<String?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    var showFiles by rememberSaveable { mutableStateOf(false) }
    val selection = LocalActiveSelection.current
    val options = LocalOptions.current
    val gridMode = options.folderGrid
    var sortName by rememberSaveable { mutableStateOf(VideoSort.TITLE.name) }
    var ascending by rememberSaveable { mutableStateOf(true) }
    var showVideoCount by rememberSaveable { mutableStateOf(true) }
    var showFolderSize by rememberSaveable { mutableStateOf(true) }
    var showFilterSheet by remember { mutableStateOf(false) }
    val sortOption = VideoSort.valueOf(sortName)
    BackHandler(selection == null && (selectedFolder != null || showFiles)) {
        if (selectedFolder != null) selectedFolder = null else showFiles = false
    }

    if (videos.isEmpty()) {
        EmptyState(
            modifier = modifier.fillMaxSize(),
            icon = Icons.Default.FolderOpen,
            title = if (libraryAccessGranted) "No folders yet" else "Your folders are waiting",
            description = if (libraryAccessGranted) "Folders containing local videos will appear here." else "Grant video access to browse videos by folder, or choose one video to play.",
            primaryAction = if (libraryAccessGranted) null else "Grant video access",
            onPrimary = if (libraryAccessGranted) null else onRequestLibraryAccess,
            secondaryAction = "Choose a video",
            onSecondary = onOpenVideo,
        )
        return
    }
    BackHandler(selection == null && (search || selectedFolder != null || showFiles)) {
        if (search) { search = false; query = "" }
        else { selectedFolder = null; showFiles = false }
    }
    val folders = remember(videos) { videos.groupBy { it.folderId } }
    val browsingFolders = selectedFolder == null && !showFiles
    val displayedVideos = remember(folders, selectedFolder, browsingFolders, query, sortOption, ascending) {
        if (browsingFolders) emptyList() else {
            val files = selectedFolder?.let { folders[it].orEmpty() } ?: videos
            filterFolderVideos(files, query, sortOption, ascending)
        }
    }
    val openActions = LocalSelection.current
    val summaries = remember(folders) { folders.mapValues { (_, files) -> FolderSummary(files) } }
    val folderEntries = remember(summaries, browsingFolders, query, sortOption, ascending) {
        if (!browsingFolders) emptyList() else summaries.entries.filter { it.value.cover.folderName.contains(query, ignoreCase = true) }.let { entries ->
            val sorted = when (sortOption) {
                VideoSort.TITLE -> entries.sortedBy { it.value.name }
                VideoSort.PATH -> entries.sortedBy { it.value.cover.path.lowercase() }
                VideoSort.DATE -> entries.sortedBy { it.value.date }
                VideoSort.PLAYED -> entries.sortedBy { it.value.played }
                VideoSort.STATUS -> entries.sortedBy { it.value.inProgress }
                VideoSort.LENGTH -> entries.sortedBy { it.value.duration }
                VideoSort.SIZE -> entries.sortedBy { it.value.bytes }
                VideoSort.RESOLUTION -> entries.sortedBy { it.value.resolution }
                VideoSort.FRAME_RATE -> entries.sortedBy { it.value.frameRate }
                VideoSort.TYPE -> entries.sortedBy { it.value.type }
            }
            if (ascending) sorted else sorted.reversed()
        }
    }
    val duplicateFolderNames = remember(summaries) {
        summaries.values.groupingBy { it.cover.folderName }.eachCount().filterValues { it > 1 }.keys
    }
    Column(modifier = modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        if (selection == null) Row(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            if (selectedFolder != null || showFiles) {
                IconButton(onClick = { selectedFolder = null; showFiles = false }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back to folders")
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(folders[selectedFolder]?.firstOrNull()?.folderName ?: if (showFiles) "Files" else "Folders", maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)

            }
            val last = remember(videos) { videos.maxByOrNull { it.lastPlayedAtMs }?.takeIf { it.lastPlayedAtMs > 0 } }
            if (last != null) IconButton(onClick = { onVideoClick(last, videos) }) { Icon(Icons.Default.PlayArrow, "Play last video") }
            IconButton(onClick = { search = !search; if (!search) query = "" }) { Icon(Icons.Default.Search, "Search folders or files") }
            IconButton(onClick = { showFilterSheet = true }) { Icon(Icons.Default.Tune, "Folder view and sort") }
        }
        if (selection == null && search) OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
            singleLine = true,
            placeholder = { Text(if (selectedFolder == null && !showFiles) "Search folders" else "Search videos") },
            leadingIcon = { Icon(Icons.Default.Search, null) },
            shape = RoundedCornerShape(16.dp),
        )
        LazyVerticalGrid(
            columns = if (gridMode) GridCells.Adaptive(148.dp) else GridCells.Fixed(1),
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(if (gridMode) 8.dp else 3.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (selectedFolder == null && !showFiles) {
                if (selection == null) item(span = { GridItemSpan(maxLineSpan) }) {
                    val bytes = remember(summaries) { summaries.values.sumOf { it.bytes }.toSizeLabel() }
                    Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(14.dp)) {
                        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Storage, null, tint = MaterialTheme.colorScheme.primary)
                            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                                Text("Local storage", fontWeight = FontWeight.SemiBold)
                                Text("${videos.size} ${if (videos.size == 1) "video" else "videos"} · $bytes",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                            }
                            Text(if (folders.size == 1) "1 folder" else "${folders.size} folders", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
                gridItems(folderEntries, key = { it.key }) { entry ->
                    val manage = {
                        if (selection != null) selection.toggle(entry.key) else {
                            val scope = folderEntries.map { BrowserEntry(it.key, it.value.cover.folderName, folders.getValue(it.key), true) }
                            openActions(BrowserSelection(scope, setOf(entry.key)))
                        }
                    }
                    FolderCard(entry.value, gridMode, showVideoCount, showFolderSize,
                        distinguishPath = entry.value.cover.folderName in duplicateFolderNames,
                        checked = selection?.let { entry.key in it.chosen }, onLongClick = manage) {
                        if (selection != null) selection.toggle(entry.key)
                        else { selectedFolder = entry.key; query = "" }
                    }
                }
            } else {
                folderVideoItems(displayedVideos, gridMode, onVideoClick)
            }
        }
    }

    if (showFilterSheet) {
        FolderFilterDialog(
            showFiles = showFiles,
            onShowFilesChange = { showFiles = it; selectedFolder = null },
            gridMode = gridMode,
            onGridModeChange = { options.folderGrid = it },
            sortOption = sortOption,
            onSortChange = { sortName = it.name },
            ascending = ascending,
            onAscendingChange = { ascending = it },
            showVideoCount = showVideoCount,
            onShowVideoCountChange = { showVideoCount = it },
            showFolderSize = showFolderSize,
            onShowFolderSizeChange = { showFolderSize = it },
            onDismiss = { showFilterSheet = false },
        )
    }
}

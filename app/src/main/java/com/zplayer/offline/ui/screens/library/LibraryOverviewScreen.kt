package com.zplayer.offline.ui.screens.library

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zplayer.offline.media.VideoFile
import com.zplayer.offline.media.toSizeLabel
import com.zplayer.offline.ui.components.VideoArtwork
import com.zplayer.offline.ui.components.VideoFields
import com.zplayer.offline.ui.components.VideoRow
import com.zplayer.offline.ui.selection.BrowserSelection
import com.zplayer.offline.ui.selection.LocalSelection
import com.zplayer.offline.ui.selection.videoEntry

@Composable
internal fun LibraryOverviewScreen(
    videos: List<VideoFile>,
    lastPlayedVideo: VideoFile?,
    capacity: DeviceCapacity?,
    openList: (String) -> Unit,
    openFolders: () -> Unit,
    openHistory: () -> Unit,
    openPlaylists: () -> Unit,
    onRefresh: () -> Unit,
    onVideoClick: (VideoFile, List<VideoFile>) -> Unit,
    fields: VideoFields,
) {
    val manage = LocalSelection.current
    val folderCount = remember(videos) { videos.distinctBy { it.folderId }.size }
    val preview = remember(videos, lastPlayedVideo) { videos.take(if (lastPlayedVideo == null) 5 else 2) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (lastPlayedVideo != null) item {
            LastPlayedCard(lastPlayedVideo, openHistory, onLongClick = {
                manage(BrowserSelection(videos.map(::videoEntry), setOf(lastPlayedVideo.uri.toString())))
            }) { onVideoClick(lastPlayedVideo, videos) }
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { LibraryPill("All videos · ${videos.size}", true) { openList("All videos") } }
                item { LibraryPill("Folders · $folderCount", false, openFolders) }
                item { LibraryPill("Playlists", false, openPlaylists) }
                item { LibraryPill("Favorites", false) { openList("Favorites") } }
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Recently added", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                TextButton(onClick = { openList("All videos") }) { Text("View all") }
            }
        }
        items(preview, key = { it.uri.toString() }, contentType = { "video" }) { video ->
            VideoRow(video, videos, fields) { onVideoClick(video, videos) }
        }
        if (capacity != null) item { StorageMeter(capacity, onRefresh) }
    }
}

internal data class DeviceCapacity(val total: Long, val available: Long)

@Composable
private fun LibraryPill(label: String, selected: Boolean, action: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(onClick = action, shape = androidx.compose.foundation.shape.CircleShape,
        color = if (selected) colors.primary else colors.surfaceVariant,
        contentColor = if (selected) colors.onPrimary else colors.onSurfaceVariant) {
        Text(label, Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun StorageMeter(capacity: DeviceCapacity, refresh: () -> Unit) {
    val used = (capacity.total - capacity.available).coerceIn(0, capacity.total)
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
        Column(Modifier.padding(start = 16.dp, end = 8.dp, bottom = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Storage, "Internal storage", Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
                Text("${used.toSizeLabel()} of ${capacity.total.toSizeLabel()} used", Modifier.weight(1f).padding(start = 10.dp),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                IconButton(onClick = refresh) { Icon(Icons.Default.Refresh, "Refresh library and storage", tint = MaterialTheme.colorScheme.primary) }
            }
            LinearProgressIndicator(progress = { used.toFloat() / capacity.total }, modifier = Modifier.fillMaxWidth().padding(end = 8.dp).height(3.dp),
                drawStopIndicator = {})
        }
    }
}

@Composable
private fun LastPlayedCard(video: VideoFile, openHistory: () -> Unit, onLongClick: () -> Unit, onClick: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Continue watching", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            TextButton(onClick = openHistory) { Text("See history") }
        }
        Box(Modifier.fillMaxWidth().aspectRatio(2.15f).clip(RoundedCornerShape(16.dp)).combinedClickable(onClick = onClick, onLongClick = onLongClick)) {
            VideoArtwork(video, Modifier.fillMaxSize(), showDuration = false, widthPx = 768, showProgress = false)
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC000000)))))
            Row(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(video.name, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val progress = when {
                        video.durationMs > 0 && video.positionMs > 0 -> "${video.positionLabel()} of ${video.durationLabel}"
                        video.positionMs > 0 -> "Resume at ${video.positionLabel()}"
                        video.durationMs > 0 -> video.durationLabel
                        else -> "Last played"
                    }
                    Text(if (video.width > 0 && video.height > 0) "$progress · ${video.resolutionLabel}" else progress,
                        color = Color.White, style = MaterialTheme.typography.bodySmall)
                }
                Surface(color = Color.White, shape = androidx.compose.foundation.shape.CircleShape) {
                    Icon(Icons.Default.PlayArrow, "Play last video", Modifier.padding(8.dp).size(22.dp), tint = Color(0xFF121212))
                }
            }
        }
    }
}

private fun VideoFile.positionLabel(): String {
    val seconds = (positionMs / 1_000L).coerceAtLeast(0L)
    return "%d:%02d".format(seconds / 60L, seconds % 60L)
}

package com.zplayer.offline.ui.screens.playlists

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zplayer.offline.media.*
import com.zplayer.offline.ui.selection.BrowserSelection
import com.zplayer.offline.ui.selection.LocalActiveSelection
import com.zplayer.offline.ui.selection.LocalSelection
import com.zplayer.offline.ui.selection.SelectionMark
import com.zplayer.offline.ui.selection.selectionHighlight
import com.zplayer.offline.ui.selection.videoEntry

@Composable
internal fun PlaylistDetailScreen(list: VideoPlaylist, videos: List<VideoFile>, play: (List<VideoFile>) -> Unit) {
    val options = LocalOptions.current
    val selection = LocalActiveSelection.current
    val showActions = LocalSelection.current
    val lookup = remember(videos) { videos.associateBy { it.uri.toString() } }
    val playable = remember(list, lookup) { list.videos.mapNotNull(lookup::get) }
    if (selection == null) TextButton(onClick = { play(playable) }, enabled = playable.isNotEmpty()) {
        Icon(Icons.Default.PlayArrow, null); Text("Play all")
    }
    LazyColumn {
        if (list.videos.isEmpty()) item { Text("Long-press a video or folder to add it.", Modifier.padding(16.dp)) }
        items(list.videos, key = { it }) { id ->
            val video = lookup[id]
            val checked = selection?.let { id in it.chosen }
            ListItem(
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                modifier = Modifier.selectionHighlight(checked).combinedClickable(
                    enabled = video != null,
                    onLongClick = {
                        if (selection != null) selection.toggle(id)
                        else showActions(BrowserSelection(playable.map(::videoEntry), setOf(id)))
                    },
                    onClick = {
                        if (selection != null) selection.toggle(id)
                        else if (video != null) play(playable.dropWhile { it.uri != video.uri })
                    },
                ),
                headlineContent = {
                    Text(video?.name ?: "Unavailable video", maxLines = 2, overflow = TextOverflow.Ellipsis)
                },
                trailingContent = {
                    if (checked == true) SelectionMark()
                    else if (selection == null) {
                        IconButton(onClick = { options.savePlaylist(list.copy(videos = list.videos - id)) }) {
                            Icon(Icons.Default.RemoveCircleOutline, "Remove from playlist")
                        }
                    }
                },
            )
        }
    }
}

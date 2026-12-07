package com.zplayer.offline.ui.screens.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.zplayer.offline.media.LocalOptions
import com.zplayer.offline.media.VideoFile
import com.zplayer.offline.ui.components.EmptyState
import com.zplayer.offline.ui.components.VideoRow
import com.zplayer.offline.ui.selection.LocalActiveSelection

@Composable
internal fun HistoryScreen(modifier: Modifier, videos: List<VideoFile>, clearHistory: () -> Unit, onVideoClick: (VideoFile, List<VideoFile>) -> Unit) {
    val selecting = LocalActiveSelection.current != null
    val options = LocalOptions.current
    var favorites by rememberSaveable { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    val visible = remember(videos, favorites, options.favorites) {
        if (favorites) videos.filter { it.uri.toString() in options.favorites }
        else videos.filter { it.lastPlayedAtMs > 0L }.sortedByDescending { it.lastPlayedAtMs }
    }
    Column(modifier.fillMaxSize().padding(horizontal = 18.dp)) {
        if (!selecting) Row(verticalAlignment = Alignment.CenterVertically) {
            Text("History", Modifier.weight(1f).padding(vertical = 14.dp), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            if (!favorites && visible.isNotEmpty()) TextButton(onClick = { confirmClear = true }) { Text("Clear history") }
        }
        if (!selecting) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(!favorites, { favorites = false }, { Text("History") })
            FilterChip(favorites, { favorites = true }, { Text("Favorites") })
        }
        if (visible.isEmpty()) EmptyState(Modifier.fillMaxSize(), if (favorites) Icons.Default.Favorite else Icons.Default.History,
            if (favorites) "No favorites yet" else "Nothing played yet",
            if (favorites) "Open a video's menu and choose Add to favorites." else "Videos you play appear here.")
        else LazyColumn(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            items(visible, key = { it.uri.toString() }) { video -> VideoRow(video, visible) { onVideoClick(video, visible) } }
        }
    }
    if (confirmClear) androidx.compose.material3.AlertDialog(onDismissRequest = { confirmClear = false },
        title = { Text("Clear playback history?") }, text = { Text("Saved resume positions and favorites are kept.") },
        confirmButton = { TextButton({ clearHistory(); confirmClear = false }) { Text("Clear history") } },
        dismissButton = { TextButton({ confirmClear = false }) { Text("Cancel") } })
}

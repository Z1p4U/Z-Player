package com.zplayer.offline.ui.screens.playlists

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zplayer.offline.media.*
import com.zplayer.offline.ui.components.PlaylistNameDialog
import com.zplayer.offline.ui.selection.LocalActiveSelection

@Composable
internal fun PlaylistsScreen(videos: List<VideoFile>, close: () -> Unit, play: (List<VideoFile>) -> Unit) {
    val options = LocalOptions.current
    val selection = LocalActiveSelection.current
    var playlistId by rememberSaveable { mutableStateOf<String?>(null) }
    var dialog by rememberSaveable { mutableStateOf("") }
    val list = options.playlists.firstOrNull { it.id == playlistId }
    val back = { if (list == null) close() else playlistId = null }
    BackHandler(enabled = selection == null, onBack = back)
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        if (selection == null) Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
            Text(list?.name ?: "Playlists", Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (list == null) IconButton({ dialog = "Create playlist" }) { Icon(Icons.Default.Add, "Create playlist") }
            else {
                IconButton({ dialog = "Rename playlist" }) { Icon(Icons.Default.Edit, "Rename playlist") }
                IconButton({ dialog = "Delete playlist" }) { Icon(Icons.Default.Delete, "Delete playlist") }
            }
        }
        if (list == null) LazyColumn {
            if (options.playlists.isEmpty()) item { Text("No playlists yet", Modifier.padding(16.dp)) }
            items(options.playlists, key = { it.id }) { entry ->
                ListItem(modifier = Modifier.clickable { playlistId = entry.id }, headlineContent = { Text(entry.name) },
                    supportingContent = { Text("${entry.videos.size} videos") },
                    leadingContent = { Icon(Icons.AutoMirrored.Filled.QueueMusic, null) })
            }
        } else {
            PlaylistDetailScreen(list, videos, play)
        }
    }
    when (dialog) {
        "Create playlist", "Rename playlist" -> PlaylistNameDialog(list?.name.orEmpty(),
            options.playlists.filterNot { it.id == list?.id }.map { it.name }, dialog, { dialog = "" }) { name ->
            options.savePlaylist(list?.copy(name = name) ?: VideoPlaylist(name, emptyList()))
            dialog = ""
        }
        "Delete playlist" -> AlertDialog(onDismissRequest = { dialog = "" }, title = { Text("Delete playlist?") },
            text = { Text("Remove “${list?.name}” from your playlists? The videos stay on your device.") },
            confirmButton = { TextButton({ list?.let { options.deletePlaylist(it.id) }; playlistId = null; dialog = "" }) { Text("Delete") } },
            dismissButton = { TextButton({ dialog = "" }) { Text("Cancel") } })
    }
}

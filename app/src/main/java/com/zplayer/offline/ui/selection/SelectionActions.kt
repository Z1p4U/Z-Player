package com.zplayer.offline.ui.selection

import android.content.ClipData
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zplayer.offline.media.*
import com.zplayer.offline.ui.components.PlaylistNameDialog
import com.zplayer.offline.ui.components.PopupPanel

internal data class BrowserEntry(val id: String, val title: String, val files: List<VideoFile>, val folder: Boolean)
internal class BrowserSelection(val entries: List<BrowserEntry>, initial: Set<String>) {
    private val ids = entries.mapTo(linkedSetOf()) { it.id }
    var chosen by mutableStateOf(initial.intersect(ids))
        private set
    var action by mutableStateOf("")
    val single get() = chosen.size == 1
    fun toggle(id: String) {
        if (id in ids && action.isEmpty()) chosen = if (id in chosen) chosen - id else chosen + id
    }
    fun selectAll() { chosen = if (chosen.size == ids.size) emptySet() else ids }
}

internal val LocalActiveSelection = compositionLocalOf<BrowserSelection?> { null }

@Composable
internal fun Modifier.selectionHighlight(checked: Boolean?): Modifier = if (checked == null) this else
    background(if (checked) MaterialTheme.colorScheme.primary.copy(alpha = .17f) else Color.Transparent)
        .semantics { selected = checked }

@Composable
internal fun SelectionMark() {
    Icon(Icons.Default.Check, null, Modifier.size(24.dp).background(MaterialTheme.colorScheme.onSurface, CircleShape)
        .padding(3.dp), tint = MaterialTheme.colorScheme.surface)
}

@Composable
internal fun SelectionHeader(request: BrowserSelection, close: () -> Unit) {
    val options = LocalOptions.current
    var more by remember { mutableStateOf(false) }
    val ready = request.action.isEmpty()
    Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 4.dp).heightIn(min = 56.dp),
        verticalAlignment = Alignment.CenterVertically) {
        IconButton(close, enabled = ready) { Icon(Icons.Default.Close, "Exit selection") }
        Text("${request.chosen.size} / ${request.entries.size} Selected", Modifier.weight(1f),
            style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        IconButton({ request.action = "Play" }, enabled = ready && request.single) { Icon(Icons.Default.PlayArrow, "Play selected items") }
        IconButton({ request.action = "Details" }, enabled = ready && request.single) { Icon(Icons.Default.Info, "Details") }
        Box {
            IconButton({ more = true }, enabled = ready && request.single) { Icon(Icons.Default.MoreVert, "More actions") }
            if (more && request.single) {
                val files = request.entries.first { it.id in request.chosen }.files
                DropdownMenu(true, { more = false }) {
                    listOf("Play using", "Share", "Rebuild thumbnail",
                        if (files.all { it.uri.toString() in options.favorites }) "Remove from favorites" else "Add to favorites",
                        if (files.all { it.uri.toString() in options.hidden }) "Unhide" else "Hide from library").forEach { action ->
                        DropdownMenuItem(text = { Text(action) }, onClick = { more = false; request.action = action })
                    }
                }
            }
        }
    }
}

@Composable
internal fun SelectionFooter(request: BrowserSelection) {
    val actions = listOf("Select all" to Icons.Default.SelectAll, "Move" to Icons.AutoMirrored.Filled.DriveFileMove,
        "Copy" to Icons.Default.ContentCopy, "Add to playlist" to Icons.AutoMirrored.Filled.PlaylistAdd,
        "Rename" to Icons.Default.Edit, "Delete" to Icons.Default.Delete)
    Surface {
        Column {
            if (request.action == "Rebuild thumbnail") LinearProgressIndicator(Modifier.fillMaxWidth())
            Row(Modifier.fillMaxWidth().navigationBarsPadding(), horizontalArrangement = Arrangement.SpaceEvenly) {
                for ((label, icon) in actions) {
                    val enabled = request.action.isEmpty() && when (label) {
                        "Select all" -> request.entries.isNotEmpty()
                        "Delete" -> request.chosen.isNotEmpty()
                        else -> request.single
                    }
                    IconButton(enabled = enabled, onClick = {
                        if (label == "Select all") request.selectAll() else request.action = label
                    }) { Icon(icon, label) }
                }
            }
        }
    }
}

internal fun videoEntry(file: VideoFile) = BrowserEntry(file.uri.toString(), file.name, listOf(file), false)
internal val LocalSelection = staticCompositionLocalOf<(BrowserSelection) -> Unit> { error("Missing item actions") }

@Composable
internal fun BrowserActions(request: BrowserSelection, close: () -> Unit, refresh: () -> Unit,
    play: (List<VideoFile>, DecoderMode?) -> Unit, rebuild: suspend (List<VideoFile>) -> Int) {
    val options = LocalOptions.current
    val context = LocalContext.current
    val panel = request.action
    BackHandler(enabled = panel.isEmpty()) { close() }
    if (panel.isEmpty()) return
    val selected = remember(request, request.chosen) { request.entries.filter { it.id in request.chosen } }
    val videos = remember(selected) { selected.flatMap { it.files }.distinctBy { it.uri } }
    val folders = selected.firstOrNull()?.folder == true
    val back = { request.action = "" }
    fun message(text: String) = Toast.makeText(context, text, Toast.LENGTH_LONG).show()
    fun share() {
        val uris = ArrayList(videos.map { it.uri })
        if (uris.isEmpty()) return
        val send = if (uris.size == 1) Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, uris.first())
            else Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
        send.type = "video/*"
        send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        send.clipData = ClipData.newRawUri("Video", uris.first()).apply { uris.drop(1).forEach { addItem(ClipData.Item(it)) } }
        runCatching { context.startActivity(Intent.createChooser(send, "Share videos")) }.onFailure { message("Could not share this selection.") }
    }
    when (panel) {
        "Move", "Copy", "Rename", "Delete" -> {
            if (folders) {
                val roots = remember(selected) {
                    val paths = selected.mapNotNull { folderDocumentId(it.files.first()) }.toSet()
                    selected.filter { entry ->
                        val path = folderDocumentId(entry.files.first())
                        path == null || paths.none { it != path && path.startsWith("$it/") }
                    }
                }
                FolderOperation(panel, roots, close, refresh)
            } else VideoOperation(panel, videos, close, refresh)
        }
        "Details" -> PopupPanel(back, title = "Details") {
            selected.singleOrNull()?.let { Text(it.title, style = MaterialTheme.typography.titleMedium) }
            Text("${videos.size} videos · ${android.text.format.Formatter.formatFileSize(context, videos.sumOf { it.sizeBytes })}")
            if (folders) selected.forEach { Text(it.files.first().path) }
            else videos.singleOrNull()?.let {
                Text(it.path); Text("${it.durationLabel} · ${it.resolutionLabel}")
                if (it.width > 0) Text("${it.width} × ${it.height}")
                if (it.frameRate > 0) Text("${it.frameRate} fps")
            }
        }
        "Play using" -> PopupPanel(back, title = panel) {
            DecoderMode.entries.forEach { mode -> MenuAction(if (mode == DecoderMode.SOFTWARE) "SW" else mode.title) { play(videos, mode) } }
        }
        "Add to playlist" -> PopupPanel(back, title = panel) {
            MenuAction("Create playlist") { request.action = "Create playlist" }
            options.playlists.forEach { list -> MenuAction(list.name) {
                options.savePlaylist(list.copy(videos = (list.videos + videos.map { it.uri.toString() }).distinct()))
                message("Added to ${list.name}"); close()
            } }
        }
        "Create playlist" -> PlaylistNameDialog("", options.playlists.map { it.name }, panel, { request.action = "Add to playlist" }) { name ->
            options.savePlaylist(VideoPlaylist(name, videos.map { it.uri.toString() })); close()
        }
        else -> LaunchedEffect(panel) {
            when (panel) {
                "Play" -> play(videos, null)
                "Share" -> { share(); back() }
                "Rebuild thumbnail" -> { message("Rebuilt ${rebuild(videos)} of ${videos.size} thumbnails"); close() }
                "Add to favorites", "Remove from favorites" -> {
                    val remove = panel == "Remove from favorites"
                    videos.map { it.uri.toString() }.filter { (it in options.favorites) == remove }.forEach(options::toggleFavorite)
                    close()
                }
                "Unhide", "Hide from library" -> {
                    val unhide = panel == "Unhide"
                    videos.map { it.uri.toString() }.filter { (it in options.hidden) == unhide }.forEach(options::toggleHidden)
                    close()
                }
            }
        }
    }
}

@Composable
private fun MenuAction(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    DropdownMenuItem(text = { Text(text) }, enabled = enabled, onClick = onClick)
}

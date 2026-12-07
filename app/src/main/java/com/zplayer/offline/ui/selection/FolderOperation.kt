package com.zplayer.offline.ui.selection

import android.net.Uri
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.zplayer.offline.media.*
import com.zplayer.offline.ui.components.PopupPanel
import kotlinx.coroutines.*

internal fun folderLocation(file: VideoFile): String {
    val id = folderDocumentId(file) ?: return file.path
    val volume = id.substringBefore(':')
    return (if (volume == "primary") "Internal storage" else volume) + " · " + id.substringAfter(':')
}

@Composable
internal fun FolderOperation(operation: String, entries: List<BrowserEntry>, back: () -> Unit, refresh: () -> Unit) {
    val resolver = LocalContext.current.contentResolver
    val ids = remember(entries) { entries.map { folderDocumentId(it.files.first()) } }
    var cursor by rememberSaveable { mutableIntStateOf(0) }
    var destination by rememberSaveable { mutableStateOf<Uri?>(null) }
    var grants by rememberSaveable { mutableStateOf<List<String>>(emptyList()) }
    var name by rememberSaveable { mutableStateOf(entries.first().title) }
    var error by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val sourceId = ids.getOrNull(cursor)
    val parentId = sourceId?.let { it.substringBefore(':') + ":" + it.substringAfter(':').substringBeforeLast('/', "") }
    val requestedId = if (operation == "Move") parentId else sourceId
    val grant = requestedId?.let { id -> grants.map(Uri::parse).firstOrNull { coversFolder(it, id) } }
    val destinationPicker = rememberLauncherForActivityResult(OpenLocalFolder()) { uri ->
        if (uri != null) {
            val id = DocumentsContract.getTreeDocumentId(uri)
            if (uri.authority == storageProvider && ids.filterNotNull().any { id == it || id.startsWith("$it/") }) {
                error = "Choose a destination outside all selected folders."
            } else { destination = uri; error = "" }
        }
    }
    val sourcePicker = rememberLauncherForActivityResult(OpenLocalFolder()) { picked ->
        if (picked != null && requestedId != null) {
            if (coversFolder(picked, requestedId)) { grants = grants + picked.toString(); error = "" }
            else error = "Choose $requestedId or a containing folder."
        }
    }
    val overlapping = ids.filterNotNull().any { id -> ids.filterNotNull().any { other -> other != id && other.startsWith("$id/") } }
    val needsDestination = operation == "Move" || operation == "Copy"
    PopupPanel(onDismiss = { if (!busy) back() }, title = operation) {
        Text(if (entries.size == 1) entries.first().title else "${entries.size} folders")
        entries.getOrNull(cursor)?.let { Text(folderLocation(it.files.first()), style = MaterialTheme.typography.bodySmall) }
        if (operation == "Delete") Text("This deletes each selected folder and everything inside it, including non-video files.",
            Modifier.padding(vertical = 8.dp))
        if (operation == "Rename") OutlinedTextField(name, { name = it }, label = { Text("Folder name") }, singleLine = true)
        when {
            ids.any { it == null } -> Text("This virtual folder has no directory on disk. Open it to manage its videos.")
            overlapping -> Text("Select the parent folder alone. It already includes the selected subfolder.")
            busy -> LinearProgressIndicator(Modifier.fillMaxWidth())
            needsDestination && destination == null -> Button({ destinationPicker.launch(null) }) { Text("Choose destination folder") }
            cursor == entries.size -> Text("Completed ${entries.size} folders.")
            grant == null -> {
                Text("Allow access to $requestedId", Modifier.padding(vertical = 8.dp))
                Button({ sourcePicker.launch(DocumentsContract.buildDocumentUri(storageProvider, requestedId)) }) { Text("Choose source folder") }
            }
            else -> {
                if (entries.size > 1) Text("${cursor + 1} of ${entries.size} · ${entries[cursor].title}")
                Button(enabled = operation != "Rename" || (validFileName(name.trim()) && name.trim() != entries.first().title),
                    onClick = {
                        busy = true; error = ""
                        scope.launch {
                            try {
                                while (cursor < entries.size) {
                                    val id = ids[cursor] ?: break
                                    val needed = if (operation == "Move") id.substringBefore(':') + ":" + id.substringAfter(':').substringBeforeLast('/', "") else id
                                    val access = grants.map(Uri::parse).firstOrNull { coversFolder(it, needed) } ?: break
                                    withContext(Dispatchers.IO) { changeDirectory(resolver, operation, id, access, destination, name.trim()) }
                                    cursor++
                                }
                                if (cursor == entries.size) back()
                            } catch (e: Exception) {
                                if (e is CancellationException) throw e
                                error = e.localizedMessage ?: "The storage provider could not complete this action."
                            } finally { busy = false; refresh() }
                        }
                    }) { Text("$operation folder" + if (entries.size > 1) "s" else "") }
            }
        }
        if (error.isNotEmpty()) Text(error, color = MaterialTheme.colorScheme.error)
    }
}

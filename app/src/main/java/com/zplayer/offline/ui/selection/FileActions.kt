package com.zplayer.offline.ui.selection

import android.Manifest
import android.app.Activity
import android.app.RecoverableSecurityException
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.zplayer.offline.media.*
import com.zplayer.offline.ui.components.PopupPanel
import java.io.File
import kotlinx.coroutines.*

private fun movePath(file: VideoFile, target: Uri): String {
    require(target.authority == storageProvider) { "Choose a local media folder." }
    val location = DocumentsContract.getTreeDocumentId(target).split(':', limit = 2)
    val source = requireNotNull(folderDocumentId(file)) { "Source folder unavailable." }.substringBefore(':')
    require(location.size == 2 && source.equals(location[0], true)) { "Use a folder on the same storage volume for Move." }
    return location[1].trim('/').takeIf { it.isNotBlank() && it.split('/').all(::validFileName) }
        ?.plus("/") ?: error("Choose a media folder inside this volume.")
}

private fun editVideo(context: Context, file: VideoFile, operation: String, destination: Uri?, name: String, parent: Uri?): Uri? {
    val resolver = context.contentResolver
    if (file.uri.authority != MediaStore.AUTHORITY) {
        return when (operation) {
            "Delete" -> { check(DocumentsContract.deleteDocument(resolver, file.uri)); null }
            "Rename" -> checkNotNull(DocumentsContract.renameDocument(resolver, file.uri, name))
            "Move" -> {
                val tree = requireNotNull(parent)
                val parentDoc = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
                val targetTree = requireNotNull(destination)
                require(tree.authority == file.uri.authority && tree.authority == targetTree.authority) {
                    "Choose folders from the same document provider."
                }
                val docId = DocumentsContract.getDocumentId(file.uri)
                val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, DocumentsContract.getDocumentId(parentDoc))
                val contains = resolver.query(children, arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID), null, null, null)?.use {
                    var found = false
                    while (it.moveToNext() && !found) found = it.getString(0) == docId
                    found
                } ?: false
                require(contains) { "Choose the folder containing ${file.name}." }
                val doc = DocumentsContract.buildDocumentUriUsingTree(tree, docId)
                val target = DocumentsContract.buildDocumentUriUsingTree(targetTree, DocumentsContract.getTreeDocumentId(targetTree))
                val moved = checkNotNull(DocumentsContract.moveDocument(resolver, doc, parentDoc, target))
                DocumentsContract.buildDocumentUriUsingTree(targetTree, DocumentsContract.getDocumentId(moved))
            }
            else -> error("Unknown file action")
        }
    }
    if (operation == "Delete") { check(resolver.delete(file.uri, null, null) == 1); return null }
    if (Build.VERSION.SDK_INT >= 29) {
        val values = ContentValues()
        if (operation == "Rename") values.put(MediaStore.MediaColumns.DISPLAY_NAME, name)
        else values.put(MediaStore.MediaColumns.RELATIVE_PATH, movePath(file, requireNotNull(destination)))
        check(resolver.update(file.uri, values, null, null) == 1) { "Video unavailable." }
    } else {
        val source = resolver.query(file.uri, arrayOf("_data"), null, null, null)?.use {
            if (it.moveToFirst()) File(it.getString(0)) else null
        } ?: error("File unavailable.")
        val target = if (operation == "Rename") File(source.parentFile, name) else {
            val relative = movePath(file, requireNotNull(destination))
            val sourceRelative = requireNotNull(folderDocumentId(file)).substringAfter(':')
            val root = source.parent.orEmpty().removeSuffix(sourceRelative)
            File(File(root, relative), source.name)
        }
        check(!target.exists() && source.renameTo(target)) { "Check the name and destination." }
        MediaScannerConnection.scanFile(context, arrayOf(source.path, target.path), null, null)
    }
    return null
}

@Composable
internal fun VideoOperation(operation: String, files: List<VideoFile>, close: () -> Unit, refresh: () -> Unit) {
    val context = LocalContext.current
    val resolver = context.contentResolver
    val options = LocalOptions.current
    var parent by rememberSaveable { mutableStateOf<Uri?>(null) }
    var cursor by rememberSaveable { mutableIntStateOf(0) }
    var grantedUntil by rememberSaveable { mutableIntStateOf(0) }
    var pendingUntil by rememberSaveable { mutableIntStateOf(0) }
    var destination by rememberSaveable { mutableStateOf<Uri?>(null) }
    var name by rememberSaveable { mutableStateOf(files.first().name) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var run by remember { mutableIntStateOf(0) }
    val consent = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            if (operation == "Delete" && Build.VERSION.SDK_INT >= 30) {
                options.bookmarks.forget(files.subList(cursor, pendingUntil).map { it.uri.toString() })
                cursor = pendingUntil
            }
            grantedUntil = pendingUntil
            run++
        } else busy = false
    }
    val legacyAccess = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) run++ else { busy = false; error = "Storage access was declined." }
    }
    val parentPicker = rememberLauncherForActivityResult(OpenLocalFolder()) { uri ->
        if (uri != null) { parent = uri; run++ }
    }
    val writeAccess = rememberLauncherForActivityResult(OpenLocalDocument()) { uri ->
        if (uri == files.getOrNull(cursor)?.uri && uri != null) {
            resolver.persistIfSupported(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            if (context.checkUriPermission(uri, android.os.Process.myPid(), android.os.Process.myUid(), Intent.FLAG_GRANT_WRITE_URI_PERMISSION) ==
                PackageManager.PERMISSION_GRANTED) run++ else { busy = false; error = "The selected provider only grants read access." }
        } else { busy = false; if (uri != null) error = "Choose the selected video to grant access." }
    }
    val destinationPicker = rememberLauncherForActivityResult(OpenLocalFolder()) { uri ->
        if (uri != null) { destination = uri; run++ }
    }
    LaunchedEffect(run) {
        if (run == 0) return@LaunchedEffect
        busy = true; error = ""
        try {
            if (operation == "Move") for (file in files.filter { it.uri.authority == MediaStore.AUTHORITY }) movePath(file, requireNotNull(destination))
            while (cursor < files.size) {
                val file = files[cursor]
                val indexed = file.uri.authority == MediaStore.AUTHORITY
                if (operation != "Copy" && indexed && Build.VERSION.SDK_INT >= 30 && cursor >= grantedUntil) {
                    val batch = files.subList(cursor, minOf(cursor + 2000, files.size)).takeWhile { it.uri.authority == MediaStore.AUTHORITY }
                    pendingUntil = cursor + batch.size
                    val uris = batch.map { it.uri }
                    val intent = if (operation == "Delete") MediaStore.createDeleteRequest(resolver, uris)
                        else MediaStore.createWriteRequest(resolver, uris)
                    consent.launch(IntentSenderRequest.Builder(intent).build())
                    return@LaunchedEffect
                }
                if (operation != "Copy" && indexed && Build.VERSION.SDK_INT < 29 &&
                    context.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
                    legacyAccess.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                    return@LaunchedEffect
                }
                if (!indexed && operation == "Move" && parent == null) {
                    busy = false
                    return@LaunchedEffect
                }
                if (!indexed && operation in listOf("Delete", "Rename") &&
                    context.checkUriPermission(file.uri, android.os.Process.myPid(), android.os.Process.myUid(),
                        Intent.FLAG_GRANT_WRITE_URI_PERMISSION) != PackageManager.PERMISSION_GRANTED) {
                    writeAccess.launch(arrayOf("video/*"))
                    return@LaunchedEffect
                }
                try {
                    val changedUri = withContext(Dispatchers.IO) {
                        if (operation == "Copy") { copyToFolder(resolver, file, requireNotNull(destination)); null }
                        else editVideo(context, file, operation, destination, name.trim(), parent)
                    }
                    if (changedUri != null) {
                        resolver.persistIfSupported(changedUri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        options.replaceVideoUri(file.uri.toString(), changedUri.toString())
                    }
                    if (operation == "Delete") options.bookmarks.forget(listOf(file.uri.toString()))
                    parent = null
                } catch (e: SecurityException) {
                    if (Build.VERSION.SDK_INT == 29 && e is RecoverableSecurityException && cursor >= grantedUntil) {
                        pendingUntil = cursor + 1
                        consent.launch(IntentSenderRequest.Builder(e.userAction.actionIntent).build())
                        return@LaunchedEffect
                    }
                    throw e
                }
                cursor++
            }
            refresh(); close()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            error = "${cursor} of ${files.size} completed. " + (e.localizedMessage ?: "The storage provider declined this change.")
            parent = null; busy = false; refresh()
        }
    }
    PopupPanel(onDismiss = { if (!busy) close() }, title = operation) {
        Text(if (files.size == 1) files.first().name else "${files.size} videos", Modifier.padding(bottom = 8.dp))
        if (operation == "Rename") OutlinedTextField(name, { name = it }, label = { Text("Filename") }, singleLine = true)
        if (operation == "Delete") Text("Delete the selected videos from device storage?")
        if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        else if (operation == "Move" && destination != null && files.getOrNull(cursor)?.uri?.authority != MediaStore.AUTHORITY && parent == null) {
            Text("Choose the folder containing ${files[cursor].name}.")
            Button({ parentPicker.launch(null) }) { Text("Choose source folder") }
        } else if (operation == "Copy" || operation == "Move") {
            Button({ destinationPicker.launch(destination) }) { Text("Choose destination folder") }
        } else Button(onClick = { run++ }, enabled = operation != "Rename" || (validFileName(name.trim()) && name.trim() != files.first().name)) {
            Text(operation)
        }
    }
}

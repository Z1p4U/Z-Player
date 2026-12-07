package com.zplayer.offline.media

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import androidx.activity.result.contract.ActivityResultContracts
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

internal const val storageProvider = "com.android.externalstorage.documents"

internal class OpenLocalFolder : ActivityResultContracts.OpenDocumentTree() {
    override fun createIntent(context: Context, input: Uri?) = super.createIntent(context, input).putExtra(Intent.EXTRA_LOCAL_ONLY, true)
}

// ExternalStorageProvider identifies directories by storage volume and relative path.
internal fun folderDocumentId(file: VideoFile): String? {
    if (file.uri.authority != "media") return null
    val volume = file.uri.pathSegments.firstOrNull() ?: return null
    val path = file.path.trimEnd('/')
    if (volume == "external" && path.startsWith("/")) {
        val primary = android.os.Environment.getExternalStorageDirectory().absolutePath + "/"
        if (path.startsWith(primary)) return "primary:" + path.removePrefix(primary)
        val mount = Regex("^/storage/([^/]+)/(.+)$").matchEntire(path) ?: return null
        return mount.groupValues[1].uppercase(java.util.Locale.ROOT) + ":" + mount.groupValues[2]
    }
    if (path.isEmpty() || path.startsWith("/") || path.split('/').any { it == ".." || it == "." }) return null
    return (if (volume == "external_primary") "primary" else volume.uppercase(java.util.Locale.ROOT)) + ":" + path
}

internal fun coversFolder(tree: Uri, documentId: String): Boolean {
    if (tree.authority != storageProvider) return false
    val root = DocumentsContract.getTreeDocumentId(tree)
    return root == documentId || documentId.startsWith(if (root.endsWith(':')) root else "$root/")
}

internal fun validFileName(name: String) = name.isNotBlank() && name !in listOf(".", "..") &&
    name.none { it == '/' || it == '\\' || it.isISOControl() }

private data class Child(val uri: Uri, val name: String, val mime: String)
private fun children(resolver: ContentResolver, parent: Uri): List<Child> {
    val listing = DocumentsContract.buildChildDocumentsUriUsingTree(parent, DocumentsContract.getDocumentId(parent))
    return requireNotNull(resolver.query(listing, arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME,
        Document.COLUMN_MIME_TYPE), null, null, null)).use { cursor ->
        buildList { while (cursor.moveToNext()) add(Child(DocumentsContract.buildDocumentUriUsingTree(parent, cursor.getString(0)),
            cursor.getString(1), cursor.getString(2))) }
    }
}

private suspend fun copyDirectory(resolver: ContentResolver, source: Uri, destination: Uri) {
    for (child in children(resolver, source)) {
        currentCoroutineContext().ensureActive()
        val copy = requireNotNull(DocumentsContract.createDocument(resolver, destination, child.mime, child.name))
        if (child.mime == Document.MIME_TYPE_DIR) copyDirectory(resolver, child.uri, copy)
        else writeCopy(resolver, child.uri, copy)
    }
}

internal suspend fun changeDirectory(resolver: ContentResolver, operation: String, id: String, grant: Uri,
    destination: Uri?, name: String) {
    require(coversFolder(grant, id) && id.substringAfter(':').isNotBlank()) { "Choose the indicated folder." }
    val source = DocumentsContract.buildDocumentUriUsingTree(grant, id)
    check(resolver.getType(source) == Document.MIME_TYPE_DIR) { "This folder is unavailable." }
    when (operation) {
        "Delete" -> check(DocumentsContract.deleteDocument(resolver, source)) { "The provider declined deletion." }
        "Rename" -> {
            require(validFileName(name))
            checkNotNull(DocumentsContract.renameDocument(resolver, source, name))
        }
        "Copy", "Move" -> {
            val tree = requireNotNull(destination)
            val destId = DocumentsContract.getTreeDocumentId(tree)
            val target = DocumentsContract.buildDocumentUriUsingTree(tree, destId)
            require(tree.authority != storageProvider || (destId != id && !destId.startsWith("$id/"))) {
                "Choose a destination outside the source folder."
            }
            val dirname = id.substringAfter(':').substringAfterLast('/')
            require(children(resolver, target).none { it.name.equals(dirname, true) }) { "A folder or file with that name already exists." }
            if (operation == "Move") {
                val parentId = id.substringBefore(':') + ":" + id.substringAfter(':').substringBeforeLast('/', "")
                require(coversFolder(grant, parentId)) { "Grant access to the parent folder to move this directory." }
                require(tree.authority == storageProvider && id.substringBefore(':') == destId.substringBefore(':')) {
                    "Choose a destination on the same storage volume to move this folder."
                }
                val parent = DocumentsContract.buildDocumentUriUsingTree(grant, parentId)
                checkNotNull(DocumentsContract.moveDocument(resolver, source, parent, target))
            } else {
                val copy = requireNotNull(DocumentsContract.createDocument(resolver, target, Document.MIME_TYPE_DIR, dirname))
                var complete = false
                try {
                    copyDirectory(resolver, source, copy)
                    complete = true
                } finally {
                    if (!complete) runCatching { DocumentsContract.deleteDocument(resolver, copy) }
                }
            }
        }
    }
}

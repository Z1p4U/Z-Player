package com.zplayer.offline.media

import android.content.ContentResolver
import android.net.Uri
import android.provider.DocumentsContract
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/** Some providers grant access for the current session only. */
internal fun ContentResolver.persistIfSupported(uri: Uri, flags: Int) {
    try {
        takePersistableUriPermission(uri, flags)
    } catch (_: SecurityException) {
        // The temporary grant still works. The caller checks write access separately.
    }
}

internal fun ContentResolver.discardPartialCopy(uri: Uri) {
    // Cleanup must not replace the original copy failure or cancellation.
    val deleted = try {
        DocumentsContract.deleteDocument(this, uri)
    } catch (_: Exception) {
        false
    }
    if (!deleted) android.util.Log.w("ZPlayer", "The document provider could not remove a partial copy.")
}

/** Always creates a new document. A failed transfer removes only its own partial copy. */
internal suspend fun copyToFolder(resolver: ContentResolver, video: VideoFile, tree: Uri) {
    val parent = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
    val target = requireNotNull(DocumentsContract.createDocument(resolver, parent,
        resolver.getType(video.uri) ?: "application/octet-stream", video.name))
    var complete = false
    try {
        writeCopy(resolver, video.uri, target)
        complete = true
    } finally {
        if (!complete) resolver.discardPartialCopy(target)
    }
}

internal suspend fun writeCopy(resolver: ContentResolver, source: Uri, target: Uri) {
    requireNotNull(resolver.openInputStream(source)).use { input ->
        requireNotNull(resolver.openOutputStream(target)).use { output ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                currentCoroutineContext().ensureActive()
                val count = input.read(buffer)
                if (count < 0) break
                output.write(buffer, 0, count)
            }
        }
    }
}

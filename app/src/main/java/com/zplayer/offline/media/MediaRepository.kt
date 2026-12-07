package com.zplayer.offline.media

import android.content.ContentResolver
import android.content.ContentUris
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.OpenableColumns

object MediaRepository {
    fun loadVideos(context: android.content.Context, canScan: Boolean): List<VideoFile> {
        val resolver = context.contentResolver
        val indexed = if (canScan) indexedVideos(resolver) else emptyList()
        val fromPicker = resolver.persistedUriPermissions.filter { it.isReadPermission }.mapNotNull { permission ->
            val uri = permission.uri
            runCatching {
                if (resolver.getType(uri)?.startsWith("video/") != true) return@runCatching null
                val mediaUri = if (Build.VERSION.SDK_INT >= 29) runCatching { MediaStore.getMediaUri(context, uri) }.getOrNull() else null
                if (indexed.any { it.uri == mediaUri }) return@runCatching null
                resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use {
                    if (!it.moveToFirst()) null else VideoFile(uri, it.getString(0) ?: "Selected video",
                        it.getLong(1), 0, 0, 0, "Opened files")
                }
            }.getOrNull()
        }
        return indexed + fromPicker
    }

    private fun indexedVideos(resolver: ContentResolver): List<VideoFile> {
        val table = MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        val columns = mutableListOf("_id", "_display_name", "_size", "duration", "width", "height",
            "bucket_display_name", "date_added", "bucket_id")
        if (Build.VERSION.SDK_INT >= 29) columns.addAll(listOf("volume_name", "relative_path"))
        else columns.add("_data")
        columns.add(MediaStore.Video.VideoColumns.CAPTURE_FRAMERATE)
        return try {
            resolver.query(table, columns.toTypedArray(), null, null, "date_added DESC")?.use { c ->
                buildList {
                    while (c.moveToNext()) {
                        val volume = if (Build.VERSION.SDK_INT >= 29) c.getString(9) ?: "external" else "external"
                        val uri = ContentUris.withAppendedId(MediaStore.Video.Media.getContentUri(volume), c.getLong(0))
                        add(VideoFile(uri, c.getString(1) ?: "Untitled video", c.getLong(2), c.getLong(3),
                            c.getInt(4), c.getInt(5), c.getString(6) ?: "Videos", c.getLong(7) * 1000L,
                            folderId = volume + ":" + c.getString(8),
                            frameRate = c.getFloat(columns.lastIndex),
                            path = if (Build.VERSION.SDK_INT >= 29) c.getString(10).orEmpty() else c.getString(9).orEmpty().substringBeforeLast('/', "")))
                    }
                }
            }.orEmpty()
        } catch (_: SecurityException) { emptyList() }
    }
}

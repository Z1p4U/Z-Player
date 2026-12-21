package com.zplayer.offline.media

import android.content.Context
import androidx.core.content.edit

internal class VideoBookmarks(context: Context) {
    private val disk = context.getSharedPreferences("video_bookmarks", Context.MODE_PRIVATE)

    fun positions(uri: String): List<Long> = disk.getStringSet(uri, emptySet()).orEmpty()
        .mapNotNull(String::toLongOrNull).filter { it >= 0 }.sorted()

    fun add(uri: String, position: Long): List<Long> {
        val saved = positions(uri)
        if (position < 0 || saved.any { it / 1_000 == position / 1_000 }) return saved
        return save(uri, (saved + position).sorted())
    }

    fun remove(uri: String, position: Long): List<Long> = save(uri, positions(uri) - position)

    fun forget(uris: List<String>) {
        disk.edit { uris.forEach { remove(it) } }
    }

    fun move(before: String, after: String) {
        if (before == after || !disk.contains(before)) return
        val merged = (positions(after) + positions(before)).sorted().distinctBy { it / 1_000 }
        disk.edit {
            remove(before)
            putStringSet(after, merged.map(Long::toString).toSet())
        }
    }

    private fun save(uri: String, positions: List<Long>): List<Long> {
        disk.edit {
            if (positions.isEmpty()) remove(uri)
            else putStringSet(uri, positions.map(Long::toString).toSet())
        }
        return positions
    }
}

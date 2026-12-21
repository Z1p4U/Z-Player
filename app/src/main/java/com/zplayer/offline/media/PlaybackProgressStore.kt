package com.zplayer.offline.media

import android.content.Context
import androidx.core.content.edit
import android.net.Uri

class PlaybackProgressStore(context: Context) {
    private val preferences = context.getSharedPreferences("playback_positions", Context.MODE_PRIVATE)

    fun position(uri: Uri): Long = read("resume:", uri)

    fun lastPlayedAt(uri: Uri): Long = read("history:", uri)

    fun withPosition(video: VideoFile, rememberPosition: Boolean = true): VideoFile = video.copy(
        positionMs = if (rememberPosition) position(video.uri) else 0L,
        lastPlayedAtMs = lastPlayedAt(video.uri),
    )

    fun save(uri: Uri, positionMs: Long, durationMs: Long, rememberPosition: Boolean = true, recordHistory: Boolean = true) {
        val safePosition = positionMs.coerceAtLeast(0L)
        val isNearEnd = durationMs > 0L && safePosition >= (durationMs - 1_000L).coerceAtLeast(0L)
        preferences.edit {
            if (recordHistory) putLong(historyKey(uri), System.currentTimeMillis())
            if (!rememberPosition || safePosition < 1_000L || isNearEnd) remove(key(uri))
            else putLong(key(uri), safePosition)
        }
    }

    fun clearSavedPositions() {
        preferences.edit {
            preferences.all.keys.filter { it.startsWith("resume:") }.forEach(::remove)
        }
    }

    fun clearHistory() {
        preferences.edit {
            preferences.all.keys.filter { it.startsWith("history:") }.forEach(::remove)
        }
    }

    // Older builds indexed all volumes through the aggregate external collection.
    private fun read(prefix: String, uri: Uri): Long {
        val current = prefix + uri
        if (preferences.contains(current)) return preferences.getLong(current, 0L)
        if (uri.authority == "media" && uri.pathSegments.firstOrNull() == "external_primary") {
            val old = prefix + uri.toString().replace("/external_primary/", "/external/")
            if (preferences.contains(old)) {
                val value = preferences.getLong(old, 0L)
                preferences.edit {
                    putLong(current, value)
                    remove(old)
                }
                return value
            }
        }
        return 0L
    }

    private fun key(uri: Uri): String = "resume:${uri}"
    private fun historyKey(uri: Uri): String = "history:${uri}"
}

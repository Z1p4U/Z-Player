package com.zplayer.offline.media

import android.net.Uri

@androidx.compose.runtime.Immutable
data class VideoFile(
    val uri: Uri,
    val name: String,
    val sizeBytes: Long,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val folderName: String,
    val dateAddedMs: Long = 0L,
    val positionMs: Long = 0L,
    val lastPlayedAtMs: Long = 0L,
    val frameRate: Float = 0f,
    val folderId: String = folderName,
    val path: String = folderName,
) {
    val durationLabel: String
        get() {
            val totalSeconds = (durationMs / 1_000L).coerceAtLeast(0L)
            val hours = totalSeconds / 3_600L
            val minutes = (totalSeconds % 3_600L) / 60L
            val seconds = totalSeconds % 60L
            return if (hours > 0) "%d:%02d:%02d".format(hours, minutes, seconds)
            else "%d:%02d".format(minutes, seconds)
        }

    val resolutionLabel: String
        get() = when {
            maxOf(width, height) >= 3840 -> "4K"
            width > 0 && height > 0 -> "${minOf(width, height)}p"
            else -> "Video"
        }

    val sizeLabel: String
        get() = sizeBytes.toSizeLabel()

    val detailLabel: String
        get() = "$resolutionLabel · $sizeLabel"
}

internal fun Long.toSizeLabel(): String = when {
    this >= 1_000_000_000L -> "%.1f GB".format(this / 1_000_000_000.0)
    this >= 1_000_000L -> "%.0f MB".format(this / 1_000_000.0)
    else -> "%.0f KB".format(this / 1_000.0)
}

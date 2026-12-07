package com.zplayer.offline.ui.browser

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import com.zplayer.offline.media.VideoFile

internal enum class VideoSort(val label: String) {
    TITLE("Title"), DATE("Date"), PLAYED("Played time"), STATUS("Status"), LENGTH("Length"),
    SIZE("Size"), RESOLUTION("Resolution"), PATH("Path"), FRAME_RATE("Frame rate"), TYPE("Type"),
}

internal fun List<VideoFile>.sortedForDisplay(sort: VideoSort, ascending: Boolean): List<VideoFile> {
    val comparison: Comparator<VideoFile> = when (sort) {
        VideoSort.TITLE -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.name }
        VideoSort.DATE -> compareBy { it.dateAddedMs }
        VideoSort.PLAYED -> compareBy { it.lastPlayedAtMs }
        VideoSort.STATUS -> compareBy { it.positionMs > 0L }
        VideoSort.LENGTH -> compareBy { it.durationMs }
        VideoSort.SIZE -> compareBy { it.sizeBytes }
        VideoSort.RESOLUTION -> compareBy { it.width.toLong() * it.height }
        VideoSort.PATH -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.path }
        VideoSort.FRAME_RATE -> compareBy { it.frameRate }
        VideoSort.TYPE -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.name.substringAfterLast('.', "") }
    }
    return sortedWith(if (ascending) comparison else comparison.reversed())
}

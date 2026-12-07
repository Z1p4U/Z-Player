package com.zplayer.offline.ui.screens.folders

import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.items as gridItems
import com.zplayer.offline.media.VideoFile
import com.zplayer.offline.ui.browser.VideoSort
import com.zplayer.offline.ui.browser.sortedForDisplay
import com.zplayer.offline.ui.components.VideoGridCard
import com.zplayer.offline.ui.components.VideoRow

internal fun filterFolderVideos(files: List<VideoFile>, query: String, sort: VideoSort, ascending: Boolean) =
    files.filter { it.name.contains(query, ignoreCase = true) }.sortedForDisplay(sort, ascending)

internal fun LazyGridScope.folderVideoItems(
    videos: List<VideoFile>,
    gridMode: Boolean,
    onVideoClick: (VideoFile, List<VideoFile>) -> Unit,
) {
    gridItems(videos, key = { it.uri.toString() }) { video ->
        if (gridMode) {
            VideoGridCard(video, videos) { onVideoClick(video, videos) }
        } else {
            VideoRow(video, videos) { onVideoClick(video, videos) }
        }
    }
}

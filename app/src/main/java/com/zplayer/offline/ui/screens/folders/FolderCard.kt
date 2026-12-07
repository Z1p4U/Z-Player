package com.zplayer.offline.ui.screens.folders

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zplayer.offline.media.VideoFile
import com.zplayer.offline.media.toSizeLabel
import com.zplayer.offline.ui.selection.SelectionMark
import com.zplayer.offline.ui.selection.folderLocation
import com.zplayer.offline.ui.selection.selectionHighlight

internal class FolderSummary(files: List<VideoFile>) {
    val cover = files.first()
    val name = cover.folderName.lowercase()
    val count = files.size
    val bytes = files.sumOf { it.sizeBytes }
    val duration = files.sumOf { it.durationMs }
    val date = files.maxOf { it.dateAddedMs }
    val played = files.maxOf { it.lastPlayedAtMs }
    val inProgress = files.any { it.positionMs > 0 }
    val resolution = files.maxOf { it.width.toLong() * it.height }
    val frameRate = files.maxOf { it.frameRate }
    val type = cover.name.substringAfterLast('.', "").lowercase()
}

@Composable
internal fun FolderCard(folder: FolderSummary, gridMode: Boolean, showVideoCount: Boolean,
    showFolderSize: Boolean, distinguishPath: Boolean, checked: Boolean?, onLongClick: () -> Unit, onClick: () -> Unit) {
    val details = remember(folder, showVideoCount, showFolderSize) {
        buildList {
            if (showVideoCount) add(if (folder.count == 1) "1 video" else "${folder.count} videos")
            if (showFolderSize) add(folder.bytes.toSizeLabel())
        }.joinToString(" · ")
    }
    val artwork: @Composable (Modifier) -> Unit = { modifier ->
        Box(modifier, contentAlignment = Alignment.Center) {
            Icon(Icons.Default.Folder, null, Modifier.size(if (gridMode) 72.dp else 48.dp), tint = MaterialTheme.colorScheme.primary)
            if (checked == true) SelectionMark()
        }
    }
    val label: @Composable () -> Unit = {
        Text(folder.cover.folderName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (details.isNotBlank()) Text(details, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        if (distinguishPath) Text(folderLocation(folder.cover), maxLines = 2, overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (gridMode) {
        Column(Modifier.fillMaxWidth().selectionHighlight(checked).combinedClickable(onClick = onClick, onLongClick = onLongClick), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            artwork(Modifier.fillMaxWidth().aspectRatio(1.7f))
            label()
        }
    } else {
        Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).selectionHighlight(checked).combinedClickable(onClick = onClick, onLongClick = onLongClick), verticalAlignment = Alignment.CenterVertically) {
            artwork(Modifier.size(56.dp, 48.dp))
            Column(Modifier.weight(1f).padding(start = 14.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) { label() }
            if (checked == null) Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
        }
    }
}

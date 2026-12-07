package com.zplayer.offline.ui.components

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zplayer.offline.media.LocalOptions
import com.zplayer.offline.media.VideoFile
import com.zplayer.offline.ui.selection.BrowserSelection
import com.zplayer.offline.ui.selection.LocalActiveSelection
import com.zplayer.offline.ui.selection.LocalSelection
import com.zplayer.offline.ui.selection.SelectionMark
import com.zplayer.offline.ui.selection.selectionHighlight
import com.zplayer.offline.ui.selection.videoEntry

internal data class VideoFields(
    val showDuration: Boolean = true,
    val showResolution: Boolean = true,
    val showSize: Boolean = true,
    val showFolder: Boolean = false,
    val showDate: Boolean = false,
    val durationOnThumbnail: Boolean = true,
)

@Composable
internal fun VideoRow(
    video: VideoFile,
    scope: List<VideoFile>,
    fields: VideoFields = VideoFields(),
    onClick: () -> Unit,
) {
    val options = LocalOptions.current
    val open = LocalSelection.current
    val selection = LocalActiveSelection.current
    val id = video.uri.toString()
    val checked = selection?.let { id in it.chosen }
    val manage = { if (selection == null) open(BrowserSelection(scope.map(::videoEntry), setOf(id))) else selection.toggle(id) }
    val click = { if (selection == null) onClick() else selection.toggle(id) }
    Row(Modifier.fillMaxWidth().selectionHighlight(checked).combinedClickable(onClick = click, onLongClick = manage).heightIn(min = 72.dp).padding(vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically) {
        if (options.thumbnails) {
            val width = when (options.thumbnail) { "Small" -> 76.dp; "Large" -> 112.dp; else -> 96.dp }
            Box(Modifier.width(width).aspectRatio(16f / 9f), contentAlignment = Alignment.Center) {
                VideoArtwork(video, Modifier.fillMaxSize(), fields.showDuration && fields.durationOnThumbnail)
                if (checked == true) SelectionMark()
            }
        } else if (checked == true) SelectionMark()
        Column(modifier = Modifier.weight(1f).padding(start = 10.dp, top = 2.dp, bottom = 2.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(if (options.extensions) video.name else video.name.substringBeforeLast('.', video.name), fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val details = buildList {
                if (fields.showResolution) add(video.resolutionLabel)
                if (fields.showSize) add(video.sizeLabel)
            }.joinToString(" · ")
            if (details.isNotBlank()) Text(details, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            if (fields.showDuration && (!options.thumbnails || !fields.durationOnThumbnail)) Text(video.durationLabel, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
            if (fields.showFolder) Text(video.path, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (fields.showDate && video.dateAddedMs > 0L) Text(video.dateAddedMs.dateLabel(), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
        }
        if (selection == null) IconButton(onClick = manage) { Icon(Icons.Default.MoreVert, "Manage ${video.name}", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

@Composable
internal fun VideoGridCard(
    video: VideoFile,
    scope: List<VideoFile>,
    fields: VideoFields = VideoFields(),
    onClick: () -> Unit,
) {
    val options = LocalOptions.current
    val open = LocalSelection.current
    val selection = LocalActiveSelection.current
    val id = video.uri.toString()
    val checked = selection?.let { id in it.chosen }
    val manage = { if (selection == null) open(BrowserSelection(scope.map(::videoEntry), setOf(id))) else selection.toggle(id) }
    val click = { if (selection == null) onClick() else selection.toggle(id) }
    Column(Modifier.fillMaxWidth().selectionHighlight(checked).combinedClickable(onClick = click, onLongClick = manage)) {
        if (options.thumbnails) {
            Box(Modifier.fillMaxWidth().aspectRatio(1.65f), contentAlignment = Alignment.Center) {
                VideoArtwork(video, Modifier.fillMaxSize(), fields.showDuration && fields.durationOnThumbnail, widthPx = 384)
                if (checked == true) SelectionMark()
            }
        } else if (checked == true) SelectionMark()
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                val title = if (options.extensions) video.name else video.name.substringBeforeLast('.', video.name)
                Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                val details = buildList {
                    if (fields.showResolution) add(video.resolutionLabel)
                    if (fields.showSize) add(video.sizeLabel)
                    if (fields.showDuration && (!fields.durationOnThumbnail || !options.thumbnails)) add(video.durationLabel)
                }.joinToString(" · ")
                if (details.isNotBlank()) Text(details, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall)
                if (fields.showFolder) Text(video.path, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (fields.showDate && video.dateAddedMs > 0L) Text(video.dateAddedMs.dateLabel(), style = MaterialTheme.typography.labelSmall)
            }
            if (selection == null) IconButton(onClick = manage, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Default.MoreVert, "Manage ${video.name}", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

private fun Long.dateLabel(): String = java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM).format(java.util.Date(this))

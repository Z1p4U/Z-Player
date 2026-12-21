package com.zplayer.offline.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.filled.SortByAlpha
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Timelapse
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.zplayer.offline.ui.browser.VideoSort

@Composable
internal fun Disclosure(title: String, content: @Composable ColumnScope.() -> Unit) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Column {
        Row(Modifier.fillMaxWidth().clickable { expanded = !expanded }.heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            Icon(if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                if (expanded) "Collapse $title" else "Expand $title")
        }
        if (expanded) content()
    }
}

@Composable
internal fun SortChoices(selected: VideoSort, choose: (VideoSort) -> Unit) {
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = (maxWidth / 64.dp).toInt().coerceIn(2, 5)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            VideoSort.entries.chunked(columns).forEach { options ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    options.forEach { option ->
                        val icon = when (option) {
                            VideoSort.TITLE -> Icons.Default.SortByAlpha
                            VideoSort.DATE -> Icons.Default.CalendarToday
                            VideoSort.PLAYED -> Icons.Default.History
                            VideoSort.STATUS -> Icons.Default.Timelapse
                            VideoSort.LENGTH -> Icons.Default.Timer
                            VideoSort.SIZE -> Icons.Default.Storage
                            VideoSort.RESOLUTION -> Icons.Default.HighQuality
                            VideoSort.PATH -> Icons.Default.FolderOpen
                            VideoSort.FRAME_RATE -> Icons.Default.Speed
                            VideoSort.TYPE -> Icons.AutoMirrored.Filled.InsertDriveFile
                        }
                        val active = selected == option
                        Column(Modifier.weight(1f).clip(RoundedCornerShape(10.dp))
                            .background(if (active) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
                            .selectable(active, role = Role.RadioButton) { choose(option) }
                            .heightIn(min = 56.dp).padding(vertical = 5.dp),
                            verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                            val tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            Icon(icon, null, Modifier.size(20.dp), tint = tint)
                            Spacer(Modifier.height(4.dp))
                            Text(option.label, style = MaterialTheme.typography.labelSmall, color = tint,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                        }
                    }
                    repeat(columns - options.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

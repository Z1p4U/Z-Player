package com.zplayer.offline.ui.screens.folders

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.zplayer.offline.ui.browser.VideoSort
import com.zplayer.offline.ui.components.Disclosure
import com.zplayer.offline.ui.components.PopupPanel
import com.zplayer.offline.ui.components.SortChoices

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FolderFilterDialog(
    showFiles: Boolean,
    onShowFilesChange: (Boolean) -> Unit,
    gridMode: Boolean,
    onGridModeChange: (Boolean) -> Unit,
    sortOption: VideoSort,
    onSortChange: (VideoSort) -> Unit,
    ascending: Boolean,
    onAscendingChange: (Boolean) -> Unit,
    showVideoCount: Boolean,
    onShowVideoCountChange: (Boolean) -> Unit,
    showFolderSize: Boolean,
    onShowFolderSizeChange: (Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var draftShowFiles by remember { mutableStateOf(showFiles) }
    var draftGridMode by remember { mutableStateOf(gridMode) }
    var draftSortOption by remember { mutableStateOf(sortOption) }
    var draftAscending by remember { mutableStateOf(ascending) }
    var draftShowVideoCount by remember { mutableStateOf(showVideoCount) }
    var draftShowFolderSize by remember { mutableStateOf(showFolderSize) }
    PopupPanel(onDismiss = onDismiss, title = "View options", actions = {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) { Text("Cancel") }
                TextButton(onClick = {
                    if (showFiles != draftShowFiles) onShowFilesChange(draftShowFiles)
                    if (gridMode != draftGridMode) onGridModeChange(draftGridMode)
                    if (sortOption != draftSortOption) onSortChange(draftSortOption)
                    if (ascending != draftAscending) onAscendingChange(draftAscending)
                    if (showVideoCount != draftShowVideoCount) onShowVideoCountChange(draftShowVideoCount)
                    if (showFolderSize != draftShowFolderSize) onShowFolderSizeChange(draftShowFolderSize)
                    onDismiss()
                }) { Text("Done") }
            }
    }) {
        Column(
            Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("View mode", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = !draftShowFiles, onClick = { draftShowFiles = false }, label = { Text("Folders") })
                FilterChip(selected = draftShowFiles, onClick = { draftShowFiles = true }, label = { Text("Files") })
            }
            Text("Layout", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = !draftGridMode, onClick = { draftGridMode = false }, label = { Text("List") })
                FilterChip(selected = draftGridMode, onClick = { draftGridMode = true }, label = { Text("Grid") })
            }
            Text("Sort", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            SortChoices(draftSortOption) { draftSortOption = it }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = draftAscending, onClick = { draftAscending = true }, label = { Text("↑ Ascending") })
                FilterChip(selected = !draftAscending, onClick = { draftAscending = false }, label = { Text("↓ Descending") })
            }
            Spacer(Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)))
            Disclosure("Fields") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = draftShowVideoCount, onClick = { draftShowVideoCount = !draftShowVideoCount }, label = { Text("Video count") })
                    FilterChip(selected = draftShowFolderSize, onClick = { draftShowFolderSize = !draftShowFolderSize }, label = { Text("Size") })
                }
            }
        }
    }
}

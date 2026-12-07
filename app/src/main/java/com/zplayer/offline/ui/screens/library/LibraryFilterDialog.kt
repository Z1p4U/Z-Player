package com.zplayer.offline.ui.screens.library

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.zplayer.offline.ui.browser.VideoSort
import com.zplayer.offline.ui.components.Disclosure
import com.zplayer.offline.ui.components.PopupPanel
import com.zplayer.offline.ui.components.SortChoices

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LibraryFilterDialog(
    gridMode: Boolean,
    onGridModeChange: (Boolean) -> Unit,
    selectedFilter: String,
    onFilterChange: (String) -> Unit,
    sortOption: VideoSort,
    onSortChange: (VideoSort) -> Unit,
    ascending: Boolean,
    onAscendingChange: (Boolean) -> Unit,
    showDuration: Boolean,
    onShowDurationChange: (Boolean) -> Unit,
    showResolution: Boolean,
    onShowResolutionChange: (Boolean) -> Unit,
    showSize: Boolean,
    onShowSizeChange: (Boolean) -> Unit,
    showFolder: Boolean,
    onShowFolderChange: (Boolean) -> Unit,
    showDate: Boolean,
    onShowDateChange: (Boolean) -> Unit,
    showDurationOnThumbnail: Boolean,
    onShowDurationOnThumbnailChange: (Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var draftGridMode by remember { mutableStateOf(gridMode) }
    var draftSelectedFilter by remember { mutableStateOf(selectedFilter) }
    var draftSortOption by remember { mutableStateOf(sortOption) }
    var draftAscending by remember { mutableStateOf(ascending) }
    var draftShowDuration by remember { mutableStateOf(showDuration) }
    var draftShowResolution by remember { mutableStateOf(showResolution) }
    var draftShowSize by remember { mutableStateOf(showSize) }
    var draftShowFolder by remember { mutableStateOf(showFolder) }
    var draftShowDate by remember { mutableStateOf(showDate) }
    var draftShowDurationOnThumbnail by remember { mutableStateOf(showDurationOnThumbnail) }
    PopupPanel(onDismiss = onDismiss, title = "View options", actions = {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onDismiss) { Text("Cancel") }
                TextButton(onClick = {
                    if (gridMode != draftGridMode) onGridModeChange(draftGridMode)
                    if (selectedFilter != draftSelectedFilter) onFilterChange(draftSelectedFilter)
                    if (sortOption != draftSortOption) onSortChange(draftSortOption)
                    if (ascending != draftAscending) onAscendingChange(draftAscending)
                    if (showDuration != draftShowDuration) onShowDurationChange(draftShowDuration)
                    if (showResolution != draftShowResolution) onShowResolutionChange(draftShowResolution)
                    if (showSize != draftShowSize) onShowSizeChange(draftShowSize)
                    if (showFolder != draftShowFolder) onShowFolderChange(draftShowFolder)
                    if (showDate != draftShowDate) onShowDateChange(draftShowDate)
                    if (showDurationOnThumbnail != draftShowDurationOnThumbnail) onShowDurationOnThumbnailChange(draftShowDurationOnThumbnail)
                    onDismiss()
                }) { Text("Done") }
            }
    }) {
        Column(
            Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("View mode", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("All videos", "Favorites", "Continue watching", "4K").forEach { mode ->
                    FilterChip(selected = draftSelectedFilter == mode, onClick = { draftSelectedFilter = mode }, label = { Text(mode) })
                }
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
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = draftShowDuration, onClick = { draftShowDuration = !draftShowDuration }, label = { Text("Length") })
                    FilterChip(selected = draftShowResolution, onClick = { draftShowResolution = !draftShowResolution }, label = { Text("Resolution") })
                    FilterChip(selected = draftShowSize, onClick = { draftShowSize = !draftShowSize }, label = { Text("Size") })
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = draftShowFolder, onClick = { draftShowFolder = !draftShowFolder }, label = { Text("Path") })
                    FilterChip(selected = draftShowDate, onClick = { draftShowDate = !draftShowDate }, label = { Text("Date") })
                }
            }
            Disclosure("Advanced") {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Show length on thumbnail", modifier = Modifier.weight(1f))
                    Switch(checked = draftShowDurationOnThumbnail, onCheckedChange = { draftShowDurationOnThumbnail = it })
                }
            }
        }
    }
}

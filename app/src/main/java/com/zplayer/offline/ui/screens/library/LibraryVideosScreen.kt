package com.zplayer.offline.ui.screens.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.zplayer.offline.media.LocalOptions
import com.zplayer.offline.media.VideoFile
import com.zplayer.offline.ui.components.VideoFields
import com.zplayer.offline.ui.components.VideoGridCard
import com.zplayer.offline.ui.components.VideoRow
import com.zplayer.offline.ui.selection.LocalActiveSelection

@Composable
internal fun LibraryVideosScreen(
    visible: List<VideoFile>,
    search: Boolean,
    query: String,
    onQueryChange: (String) -> Unit,
    selectedFilter: String,
    onFilterChange: (String) -> Unit,
    sortLabel: String,
    filterReady: Boolean,
    fields: VideoFields,
    openFilter: () -> Unit,
    playLastVideo: (() -> Unit)?,
    onVideoClick: (VideoFile, List<VideoFile>) -> Unit,
) {
    val options = LocalOptions.current
    val gridMode = options.grid
    val selecting = LocalActiveSelection.current != null
    LazyVerticalGrid(
        columns = if (gridMode) GridCells.Adaptive(148.dp) else GridCells.Fixed(1),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(if (gridMode) 8.dp else 3.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (!selecting && search) item(span = { GridItemSpan(maxLineSpan) }) {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Search),
                keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSearch = { options.recordSearch(query); defaultKeyboardAction(androidx.compose.ui.text.input.ImeAction.Search) }),
                placeholder = { Text("Search videos and folders") },
                leadingIcon = { Icon(Icons.Default.Search, null) },
                shape = RoundedCornerShape(16.dp),
            )
        }
        if (!selecting && search && query.isBlank() && options.searches.isNotEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Recent searches", Modifier.weight(1f))
                    TextButton(onClick = options::clearSearches) { Text("Clear") }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(options.searches) { term -> FilterChip(false, { onQueryChange(term) }, { Text(term) }) }
                }
            }
        }
        if (!selecting) item(span = { GridItemSpan(maxLineSpan) }) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf("All videos", "Favorites", "Continue watching", "4K")) { filter ->
                    FilterChip(
                        shape = androidx.compose.foundation.shape.CircleShape,
                        selected = selectedFilter == filter,
                        onClick = { onFilterChange(filter) },
                        label = { Text(when (filter) { "All videos" -> "All"; "Continue watching" -> "In progress"; else -> filter }) },
                    )
                }
            }
        }
        if (!selecting) item(span = { GridItemSpan(maxLineSpan) }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (visible.size == 1) "1 video" else "${visible.size} videos", Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (playLastVideo != null) {
                    IconButton(onClick = playLastVideo) {
                        Icon(Icons.Default.PlayCircle, "Play last video", tint = MaterialTheme.colorScheme.primary)
                    }
                }
                TextButton(onClick = openFilter) { Text(sortLabel) }
            }
            if (filterReady && visible.isEmpty()) Text("No matching videos", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        gridItems(visible, key = { it.uri.toString() }, contentType = { if (gridMode) "tile" else "row" }) { video ->
            if (gridMode) {
                VideoGridCard(video, visible, fields) { options.recordSearch(query); onVideoClick(video, visible) }
            } else {
                VideoRow(video, visible, fields) { options.recordSearch(query); onVideoClick(video, visible) }
            }
        }
    }
}

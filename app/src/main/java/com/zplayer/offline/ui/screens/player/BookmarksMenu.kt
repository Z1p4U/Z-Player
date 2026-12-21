package com.zplayer.offline.ui.screens.player

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.media3.common.Player
import com.zplayer.offline.media.LocalOptions

@Composable
internal fun BookmarksMenu(uri: String, player: Player, close: () -> Unit) {
    val store = LocalOptions.current.bookmarks
    var positions by remember(uri, store) { mutableStateOf(store.positions(uri)) }
    PlayerMenuRow("Bookmark this moment", icon = Icons.Default.BookmarkAdd, enabled = player.isCurrentMediaItemSeekable) {
        positions = store.add(uri, player.currentPosition)
    }
    if (positions.isEmpty()) PlayerMenuText("No bookmarks in this video yet.", MaterialTheme.typography.bodySmall)
    for (position in positions) {
        val timestamp = position.toPlayerTime()
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) {
                PlayerMenuRow(timestamp, icon = Icons.Default.Bookmark, enabled = player.isCurrentMediaItemSeekable) {
                    player.seekTo(position)
                    close()
                }
            }
            PlayerHintButton("Remove bookmark at $timestamp", { positions = store.remove(uri, position) }) {
                Icon(Icons.Default.DeleteOutline, "Remove bookmark at $timestamp")
            }
        }
    }
}

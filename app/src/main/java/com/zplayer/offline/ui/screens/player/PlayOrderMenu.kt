package com.zplayer.offline.ui.screens.player

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.runtime.Composable
import com.zplayer.offline.media.PlayOrder

@Composable
internal fun PlayOrderMenu(current: PlayOrder, size: Int, choose: (PlayOrder) -> Unit) {
    val single = size <= 1
    PlayOrder.entries.forEach { order ->
        val (icon, description) = when (order) {
            PlayOrder.NORMAL -> Icons.Default.PlayArrow to "Use your usual playback settings"
            PlayOrder.ONE -> Icons.Default.RepeatOne to "Replay the current video"
            PlayOrder.ALL -> Icons.Default.Repeat to if (single) "Replay this video" else "Repeat all $size videos in order"
            PlayOrder.SHUFFLE -> Icons.Default.Shuffle to if (single) "Open a list with more videos" else "Play each video once in random order"
        }
        PlayerMenuRow(order.label, order == current, icon, description, enabled = !single || order != PlayOrder.SHUFFLE) {
            choose(order)
        }
    }
}

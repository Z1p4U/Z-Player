package com.zplayer.offline.ui.screens.player

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.delay
import java.util.Locale

// Poll only while the decoder panel is open. These are decoder counts, not display refresh rate.
@androidx.annotation.OptIn(UnstableApi::class)
@Composable
internal fun VideoFrameStats(player: ExoPlayer) {
    var info by remember(player) { mutableStateOf("") }
    LaunchedEffect(player) {
        while (true) {
            val format = player.videoFormat
            val counters = player.videoDecoderCounters
            counters?.ensureUpdated()
            info = buildList {
                if (format != null && format.width > 0) {
                    add("${format.width} × ${format.height}")
                    if (format.frameRate > 0) add(String.format(Locale.US, "%.2f fps", format.frameRate))
                }
                if (counters != null) add("${counters.renderedOutputBufferCount} rendered · ${counters.droppedBufferCount} dropped")
            }.joinToString(" · ")
            delay(1000)
        }
    }
    if (info.isNotEmpty()) PlayerMenuText(info, MaterialTheme.typography.bodySmall)
}

package com.zplayer.offline.ui.screens.player

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import androidx.core.net.toUri
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.withContext

@Composable
internal fun SeekPreview(context: Context, uri: String, position: Long, label: String, showThumbnail: Boolean, demanding: Boolean) {
    val latest by rememberUpdatedState(position)
    var frame by remember(uri, showThumbnail) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(uri, showThumbnail, demanding) {
        if (!showThumbnail || Build.VERSION.SDK_INT < 27) return@LaunchedEffect
        // A quick swipe needs only the timestamp. Open a second decoder for sustained scrubbing.
        delay(if (demanding) 450L else 180L)
        withContext(Dispatchers.IO) {
            val reader = MediaMetadataRetriever()
            try {
                reader.setDataSource(context, uri.toUri())
                val width = reader.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 160
                val height = reader.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 90
                val scale = minOf(1.0, 240.0 / maxOf(width, height, 1))
                snapshotFlow { latest / 500 }.conflate().collect { halfSecond ->
                    val bitmap = reader.getScaledFrameAtTime(halfSecond * 500_000L,
                        MediaMetadataRetriever.OPTION_CLOSEST_SYNC, (width * scale).toInt().coerceAtLeast(1),
                        (height * scale).toInt().coerceAtLeast(1))
                    withContext(Dispatchers.Main) { frame = bitmap }
                    delay(if (demanding) 350L else 150L)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: RuntimeException) {
                // Providers without frame access still show the seek timestamp.
            } finally {
                try { reader.release() } catch (_: java.io.IOException) { /* Provider already closed. */ }
            }
        }
    }
    Surface(shape = RoundedCornerShape(12.dp), color = Color(0xDD15171C)) {
        Column(Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            frame?.let { Image(it.asImageBitmap(), null, Modifier.size(132.dp, 72.dp).clip(RoundedCornerShape(6.dp))) }
            Text(label, color = Color.White, style = MaterialTheme.typography.labelLarge)
        }
    }
}

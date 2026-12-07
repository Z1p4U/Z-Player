package com.zplayer.offline.ui.screens.player

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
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
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.withContext

@Composable
internal fun SeekPreview(context: Context, uri: String, position: Long, label: String) {
    val latest by rememberUpdatedState(position)
    var frame by remember(uri) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(uri) {
        if (Build.VERSION.SDK_INT >= 27) withContext(Dispatchers.IO) {
            val reader = MediaMetadataRetriever()
            try {
                reader.setDataSource(context, Uri.parse(uri))
                val width = reader.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 160
                val height = reader.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 90
                val scale = 240.0 / maxOf(width, height, 1)
                snapshotFlow { latest / 500 }.conflate().collect { halfSecond ->
                    val bitmap = reader.getScaledFrameAtTime(halfSecond * 500_000L,
                        MediaMetadataRetriever.OPTION_CLOSEST_SYNC, (width * scale).toInt().coerceAtLeast(1),
                        (height * scale).toInt().coerceAtLeast(1))
                    withContext(Dispatchers.Main) { frame = bitmap }
                }
            } catch (_: RuntimeException) {
                // Providers without frame access still show the seek timestamp.
            } finally { reader.release() }
        }
    }
    Surface(shape = RoundedCornerShape(12.dp), color = Color(0xDD15171C)) {
        Column(Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            frame?.let { Image(it.asImageBitmap(), null, Modifier.size(132.dp, 72.dp).clip(RoundedCornerShape(6.dp))) }
            Text(label, color = Color.White, style = MaterialTheme.typography.labelLarge)
        }
    }
}

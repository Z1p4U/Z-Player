package com.zplayer.offline.ui.components

import android.content.ContentResolver
import android.content.ContentUris
import android.graphics.Bitmap
import android.os.Build
import android.os.CancellationSignal
import android.provider.MediaStore
import android.util.LruCache
import android.util.Size
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.zplayer.offline.media.VideoFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal data class ArtworkKey(val uri: android.net.Uri, val width: Int, val size: Long, val added: Long, val revision: Int = 0)

internal class ArtworkCache {
    val images = object : LruCache<ArtworkKey, Bitmap>(12 * 1024 * 1024) {
        override fun sizeOf(key: ArtworkKey, value: Bitmap) = value.allocationByteCount
    }
    val workers = Dispatchers.IO.limitedParallelism(2)
    val revisions = mutableStateMapOf<android.net.Uri, Int>()

    suspend fun rebuild(context: android.content.Context, files: List<VideoFile>): Int {
        var count = 0
        for (file in files) {
            val bitmap = withContext(workers) { videoFrame(context, file.uri, 384) } ?: continue
            val revision = (revisions[file.uri] ?: 0) + 1
            images.put(ArtworkKey(file.uri, 384, file.sizeBytes, file.dateAddedMs, revision), bitmap)
            revisions[file.uri] = revision
            count++
        }
        return count
    }
}

internal val LocalArtworkCache = staticCompositionLocalOf<ArtworkCache> { error("Missing artwork cache") }

private fun videoFrame(context: android.content.Context, uri: android.net.Uri, width: Int): Bitmap? {
    val reader = android.media.MediaMetadataRetriever()
    return try {
        reader.setDataSource(context, uri)
        if (Build.VERSION.SDK_INT >= 27) {
            val w = reader.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: width
            val h = reader.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: width
            val scale = width.toDouble() / maxOf(w, h, width)
            reader.getScaledFrameAtTime(-1, android.media.MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                (w * scale).toInt().coerceAtLeast(1), (h * scale).toInt().coerceAtLeast(1))
        } else reader.frameAtTime?.let { android.media.ThumbnailUtils.extractThumbnail(it, width, width * 9 / 16,
            android.media.ThumbnailUtils.OPTIONS_RECYCLE_INPUT) }
    } catch (_: RuntimeException) {
        null
    } finally {
        try { reader.release() } catch (_: java.io.IOException) { /* Provider already closed. */ }
    }
}

@Suppress("DEPRECATION")
private fun readThumbnail(resolver: ContentResolver, key: ArtworkKey, signal: CancellationSignal): Bitmap? {
    return try {
        if (Build.VERSION.SDK_INT >= 29) {
            resolver.loadThumbnail(key.uri, Size(key.width, key.width * 9 / 16), signal)
        } else if (key.uri.authority == MediaStore.AUTHORITY) {
            MediaStore.Video.Thumbnails.getThumbnail(resolver, ContentUris.parseId(key.uri),
                MediaStore.Video.Thumbnails.MINI_KIND, null)
        } else null
    } catch (_: java.io.IOException) {
        null
    } catch (_: RuntimeException) {
        null
    }
}

@Composable
fun VideoArtwork(
    video: VideoFile,
    modifier: Modifier = Modifier,
    showDuration: Boolean = true,
    widthPx: Int = 272,
    showProgress: Boolean = true,
) {
    val context = LocalContext.current
    val resolver = context.contentResolver
    val cache = LocalArtworkCache.current
    val revision = cache.revisions[video.uri] ?: 0
    val request = remember(video.uri, widthPx, video.sizeBytes, video.dateAddedMs, revision) {
        ArtworkKey(video.uri, widthPx, video.sizeBytes, video.dateAddedMs, revision)
    }
    var thumbnail by remember(cache, request) { mutableStateOf(cache.images.get(request)) }
    val scope = rememberCoroutineScope()
    DisposableEffect(cache, request) {
        val signal = CancellationSignal()
        val job = if (thumbnail == null) scope.launch {
                val result = withContext(cache.workers) { cache.images.get(request) ?: if (revision > 0)
                        cache.images.get(request.copy(width = 384)) ?: videoFrame(context, request.uri, widthPx)
                    else readThumbnail(resolver, request, signal) }
                if (result != null) {
                    cache.images.put(request, result)
                    thumbnail = result
                }
        } else null
        onDispose {
            if (job?.isActive == true) {
                job.cancel()
                signal.cancel()
            }
        }
    }
    Box(modifier.clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
        val frame = thumbnail
        if (frame != null) {
            Image(frame.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            Icon(Icons.Outlined.Movie, null, Modifier.align(Alignment.Center).size(24.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (showDuration && video.durationMs > 0) {
            Surface(Modifier.align(Alignment.BottomEnd).padding(4.dp), color = Color.Black.copy(alpha = .75f),
                contentColor = Color.White, shape = RoundedCornerShape(4.dp)) {
                Text(video.durationLabel, Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                    style = MaterialTheme.typography.labelSmall)
            }
        }
        if (showProgress && video.durationMs > 0 && video.positionMs > 0) {
            Spacer(Modifier.align(Alignment.BottomStart).fillMaxWidth((video.positionMs.toFloat() / video.durationMs).coerceIn(0f, 1f))
                .height(2.dp).background(MaterialTheme.colorScheme.primary))
        }
    }
}

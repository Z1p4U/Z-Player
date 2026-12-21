package com.zplayer.offline.ui.screens.player

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

@Composable
internal fun PositionTrack(modifier: Modifier, value: () -> Float) {
    val accent = MaterialTheme.colorScheme.primary
    Canvas(modifier.height(10.dp)) {
        val start = Offset(0f, center.y)
        val thumb = Offset(size.width * value().coerceIn(0f, 1f), center.y)
        drawLine(Color.White.copy(alpha = .4f), start, Offset(size.width, center.y), 3.dp.toPx())
        drawLine(accent, start, thumb, 3.dp.toPx())
        drawCircle(accent, 5.dp.toPx(), thumb)
    }
}

// This is a read-only preview. The original swipe owns the only seek, on release.
@Composable
internal fun SwipeTimeline(position: Long, duration: Long, modifier: Modifier) {
    val fraction = (position.toFloat() / duration.coerceAtLeast(1L)).coerceIn(0f, 1f)
    Row(modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(.74f))))
        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
        .padding(start = 16.dp, end = 16.dp, top = 32.dp, bottom = 20.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(13.dp)) {
        PlayerMenuText(position.toPlayerTime(), MaterialTheme.typography.labelMedium)
        PositionTrack(Modifier.weight(1f).semantics {
            contentDescription = "Swipe position"
            progressBarRangeInfo = ProgressBarRangeInfo(fraction, 0f..1f)
        }) { fraction }
        PlayerMenuText(duration.toPlayerTime(), MaterialTheme.typography.labelMedium)
    }
}

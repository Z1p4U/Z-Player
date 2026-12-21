package com.zplayer.offline.ui.screens.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

private val speeds = listOf(.5f, .75f, 1f, 1.5f, 2f, 3f, 4f)
internal fun startingSpeed(option: String) = option.removeSuffix("×").toFloatOrNull()?.takeIf { it in speeds } ?: 1.5f

internal fun holdSpeedForDrag(dx: Float, stepPx: Float, initialHoldSpeed: Float): Float {
    val index = speeds.indexOf(initialHoldSpeed) + (dx / stepPx).roundToInt()
    return speeds[index.coerceIn(speeds.indices)]
}

@Composable
internal fun HoldSpeedBar(current: Float, modifier: Modifier = Modifier) {
    Row(modifier.clearAndSetSemantics { contentDescription = "Hold speed ${current.speedLabel()}" }
        .background(Color.Black.copy(alpha = .8f), CircleShape).padding(4.dp)) {
        for (speed in speeds) {
            val active = speed == current
            Text(speed.speedLabel(), modifier = Modifier
                .background(if (active) Color.White else Color.Transparent, CircleShape)
                .padding(horizontal = 7.dp, vertical = 4.dp),
                color = if (active) Color.Black else Color.White,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Normal)
        }
    }
}

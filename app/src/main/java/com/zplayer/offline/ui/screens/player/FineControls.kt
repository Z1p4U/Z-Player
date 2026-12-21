package com.zplayer.offline.ui.screens.player

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.roundToInt

@Composable
private fun Adjustment(label: String, value: String, decrease: () -> Unit, increase: () -> Unit, reset: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        PlayerControlButton(Icons.Default.Remove, "Decrease $label", decrease, iconSize = 22.dp)
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            PlayerMenuText(value, MaterialTheme.typography.titleMedium)
        }
        PlayerControlButton(Icons.Default.Add, "Increase $label", increase, iconSize = 22.dp)
        PlayerControlButton(Icons.Default.Restore, "Reset $label", reset, iconSize = 22.dp)
    }
}

@Composable
internal fun SpeedOptions(speed: Float, change: (Float) -> Unit, close: () -> Unit) {
    fun step(delta: Int) = change(((speed * 100).roundToInt() + delta).coerceIn(50, 400) / 100f)
    Adjustment("playback speed", speed.speedLabel(), { step(-5) }, { step(5) }, { change(1f) })
    HorizontalDivider(color = Color.White.copy(.2f))
    for (choice in listOf(.5f, .75f, 1f, 1.25f, 1.5f, 1.75f, 2f, 2.5f, 3f, 4f)) {
        PlayerMenuRow(choice.speedLabel(), speed == choice) { change(choice); close() }
    }
}

@Composable
internal fun SubtitleTiming(offset: AtomicLong) {
    var ms by remember(offset) { mutableIntStateOf((offset.get() / 1000).toInt()) }
    fun set(value: Int) {
        ms = value.coerceIn(-10_000, 10_000)
        offset.set(ms * 1_000L)
    }
    HorizontalDivider(color = Color.White.copy(.2f))
    Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
        PlayerMenuText("Subtitle timing")
        PlayerMenuText("− earlier    + later", MaterialTheme.typography.bodySmall)
    }
    Adjustment("subtitle delay", String.format(Locale.US, "%+.1f s", ms / 1000f),
        { set(ms - 100) }, { set(ms + 100) }, { set(0) })
}

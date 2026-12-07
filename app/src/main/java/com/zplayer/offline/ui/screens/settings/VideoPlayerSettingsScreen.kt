package com.zplayer.offline.ui.screens.settings

import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontWeight
import com.zplayer.offline.media.DecoderMode
import com.zplayer.offline.media.LocalOptions

@Composable
internal fun VideoPlayerSettingsScreen(decoderMode: DecoderMode, onDecoderModeChange: (DecoderMode) -> Unit) {
    val options = LocalOptions.current
    SettingsDetailColumn {
        Text("Decoder", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        DecoderMode.entries.forEach { mode ->
            FilterChip(
                selected = decoderMode == mode,
                onClick = { onDecoderModeChange(mode) },
                label = { Text("${mode.title} · ${mode.description}") },
            )
        }
        ToggleSetting("Swipe and double-tap gestures", options.gestures) { options.gestures = it }
        ChoiceSetting("Left vertical swipe", options.leftSwipe, listOf("Volume", "Brightness")) { options.leftSwipe = it }
        ChoiceSetting("Right vertical swipe", options.rightSwipe, listOf("Volume", "Brightness")) { options.rightSwipe = it }
        ToggleSetting("Keep screen on during playback", options.keepAwake) { options.keepAwake = it }
        ChoiceSetting("Screen fit", options.fit, listOf("Fit", "Fill", "Zoom")) { options.fit = it }
        SettingsInfo("Orientation", "Videos open in landscape.")
        SettingsInfo("Gestures", "Pinch to zoom. Swipe horizontally to seek. Swipe up to increase the assigned control or down to decrease it.")
    }
}

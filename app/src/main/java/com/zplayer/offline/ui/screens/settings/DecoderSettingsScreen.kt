package com.zplayer.offline.ui.screens.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.zplayer.offline.media.DecoderMode
import com.zplayer.offline.media.LocalOptions

@Composable
internal fun DecoderSettingsScreen(selected: DecoderMode, change: (DecoderMode) -> Unit) {
    val options = LocalOptions.current
    SettingsDetailColumn {
        SettingsHeading("Preferred decoder")
        Column(Modifier.selectableGroup()) {
            DecoderMode.entries.forEach { mode ->
                Row(Modifier.fillMaxWidth().selectable(mode == selected, role = Role.RadioButton) { change(mode) }
                    .padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(mode == selected, null)
                    Column(Modifier.padding(start = 16.dp)) {
                        Text(if (mode == DecoderMode.SOFTWARE) "SW" else mode.title)
                        Text(mode.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        SettingsHeading("Compatibility")
        ToggleSetting("Retry with SW", options.retrySoftware,
            "If HW or HW+ fails, try FFmpeg for just that video.") { options.retrySoftware = it }
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            ToggleSetting("Steady refresh rate", options.steadyRefresh,
                "Keep a stable display rate when camera recordings switch between fast and slow frames. May use more battery.") {
                options.steadyRefresh = it
            }
        }
        SettingsInfo("Active decoder", "Tap the decoder name while watching to see the codec, source frame rate and dropped frames.")
    }
}

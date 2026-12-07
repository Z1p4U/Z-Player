package com.zplayer.offline.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.zplayer.offline.media.LocalOptions

@Composable
internal fun PlaybackSettingsScreen(rememberPosition: Boolean, onRememberPositionChange: (Boolean) -> Unit) {
    val options = LocalOptions.current
    SettingsDetailColumn {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Remember playback position", fontWeight = FontWeight.SemiBold)
                Text("Ask whether to resume or start over when a saved position exists.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
            Switch(checked = rememberPosition, onCheckedChange = onRememberPositionChange)
        }
        ChoiceSetting("Default speed", options.speed, listOf("0.75", "1", "1.25", "1.5", "2")) { options.speed = it }
        ToggleSetting("Play the next video automatically", options.nextVideo) { options.nextVideo = it }
        ToggleSetting("Repeat current video", options.repeat) { options.repeat = it }
        SettingsInfo("Sleep timer", "Pause playback after a chosen time from the player options.")
    }
}

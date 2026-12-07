package com.zplayer.offline.ui.screens.settings

import androidx.compose.runtime.Composable
import com.zplayer.offline.media.LocalOptions

@Composable
internal fun NotificationsSettingsScreen() {
    val options = LocalOptions.current
    SettingsDetailColumn {
        ToggleSetting("Background playback and media controls", options.backgroundAudio) { options.backgroundAudio = it }
        SettingsInfo("Playback controls", "Keep playing outside the app and control playback from the notification or lock screen.")
    }
}

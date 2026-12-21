package com.zplayer.offline.ui.screens.settings

import androidx.compose.runtime.Composable
import com.zplayer.offline.media.LocalOptions

@Composable
internal fun NotificationControls() {
    val options = LocalOptions.current
    ToggleSetting("Background playback", options.backgroundAudio,
        "Keep playing with notification and lock screen controls.") { options.backgroundAudio = it }
}

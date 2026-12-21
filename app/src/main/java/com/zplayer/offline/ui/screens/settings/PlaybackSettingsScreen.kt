package com.zplayer.offline.ui.screens.settings

import androidx.compose.runtime.Composable
import com.zplayer.offline.media.LocalOptions

@Composable
internal fun PlaybackSettingsScreen(rememberPosition: Boolean, onRememberPositionChange: (Boolean) -> Unit) {
    val options = LocalOptions.current
    SettingsDetailColumn {
        SettingsHeading("Resume")
        ToggleSetting("Remember playback position", rememberPosition,
            "Turning this off clears saved positions.", onRememberPositionChange)
        if (rememberPosition) {
            ToggleSetting("Resume without asking", options.autoResume,
                "Continue from the saved time without showing a prompt.") { options.autoResume = it }
        }
        SettingsHeading("Playback")
        ChoiceSetting("Default speed", options.speed, listOf("0.5", "0.75", "1", "1.25", "1.5", "2", "3", "4")) { options.speed = it }
        ToggleSetting("Play the next video automatically", options.nextVideo) { options.nextVideo = it }
        ToggleSetting("Repeat current video", options.repeat) { options.repeat = it }
        SettingsInfo("Sleep timer", "Choose when to pause from the player toolbar.")
    }
}

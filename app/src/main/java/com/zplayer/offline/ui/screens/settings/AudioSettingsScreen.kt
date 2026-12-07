package com.zplayer.offline.ui.screens.settings

import androidx.compose.runtime.Composable
import com.zplayer.offline.media.LocalOptions

@Composable
internal fun AudioSettingsScreen() {
    val options = LocalOptions.current
    SettingsDetailColumn {
        ToggleSetting("Background playback", options.backgroundAudio) { options.backgroundAudio = it }
        ChoiceSetting("Preferred audio language", options.audioLanguage, listOf("System", "English", "Burmese")) { options.audioLanguage = it }
        SettingsInfo("Audio tracks", "Choose an audio track embedded in the current video from the player controls.")
        SettingsInfo("Volume", "Swipe vertically in the player to change media volume. Mute is available in player options.")
    }
}

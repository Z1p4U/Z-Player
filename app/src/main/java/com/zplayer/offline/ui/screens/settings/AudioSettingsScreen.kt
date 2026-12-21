package com.zplayer.offline.ui.screens.settings

import androidx.compose.runtime.Composable
import com.zplayer.offline.media.LocalOptions

@Composable
internal fun AudioSettingsScreen() {
    val options = LocalOptions.current
    SettingsDetailColumn {
        SettingsHeading("Listening")
        NotificationControls()
        ChoiceSetting("Preferred audio language", options.audioLanguage, listOf("System", "English", "Burmese", "Japanese", "Korean", "Chinese")) { options.audioLanguage = it }
        SettingsInfo("Audio tracks", "Choose an audio track embedded in the current video from the player controls.")
        SettingsInfo("Volume", "Choose which side controls volume under Player. Use Mute in the toolbar to silence just this video.")
    }
}

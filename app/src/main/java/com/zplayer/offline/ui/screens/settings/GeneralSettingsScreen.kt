package com.zplayer.offline.ui.screens.settings

import androidx.compose.runtime.Composable

@Composable
internal fun GeneralSettingsScreen() {
    SettingsDetailColumn {
        SettingsInfo("Your library", "Browse videos stored on this device. Z Player does not upload or share your media.")
        SettingsInfo("Last played", "Use the Library tab to quickly return to your most recently played video.")
    }
}

package com.zplayer.offline.ui.screens.settings

import androidx.compose.runtime.Composable

@Composable
internal fun GeneralSettingsScreen(darkTheme: Boolean, onDarkThemeChange: (Boolean) -> Unit) {
    SettingsDetailColumn {
        AppearanceControls(darkTheme, onDarkThemeChange)
        SettingsHeading("Watch on TV")
        SettingsInfo("Cast or DLNA", "Open a video and tap Cast to TV. Connect both devices to the same Wi-Fi. The TV must support the original file.")
        SettingsInfo("Screen mirroring", "If your TV cannot decode the video, use Mirror screen on supported phones. Your whole screen can be visible.")
    }
}

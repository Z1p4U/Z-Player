package com.zplayer.offline.ui.screens.settings

import androidx.compose.runtime.Composable
import com.zplayer.offline.media.LocalOptions

@Composable
internal fun FileManagementSettingsScreen() {
    val options = LocalOptions.current
    SettingsDetailColumn {
        ToggleSetting("Show files hidden in Z Player", options.showHidden) { options.showHidden = it }
        ToggleSetting("Show thumbnails", options.thumbnails) { options.thumbnails = it }
        ToggleSetting("Show file extensions", options.extensions) { options.extensions = it }
        SettingsInfo("Local videos", "Browse videos by folder or scan the device library. You can also open one video using Android's file picker.")
        SettingsInfo("Access", "Video access is requested only when you choose to scan your library.")
    }
}

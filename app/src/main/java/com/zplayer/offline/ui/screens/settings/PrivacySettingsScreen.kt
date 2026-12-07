package com.zplayer.offline.ui.screens.settings

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import com.zplayer.offline.media.LocalOptions

@Composable
internal fun PrivacySettingsScreen() {
    val options = LocalOptions.current
    SettingsDetailColumn {
        ToggleSetting("Save playback history", options.saveHistory) { options.saveHistory = it }
        if (options.searches.isNotEmpty()) TextButton(options::clearSearches) { Text("Clear recent searches") }
        SettingsInfo("Offline by design", "The app has no internet permission, ads, or analytics. Playback history stays on this device.")
    }
}

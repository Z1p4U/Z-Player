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
        SettingsInfo("Local playback", "Your library and playback history stay on this device. Playing a video on your phone works offline.")
        SettingsInfo("Cast to TV", "Casting uses network access. Only share on trusted Wi-Fi. Anyone on the same subnet with the temporary link can read the chosen video until you stop sharing. Google Cast uses Google Play services.")
    }
}

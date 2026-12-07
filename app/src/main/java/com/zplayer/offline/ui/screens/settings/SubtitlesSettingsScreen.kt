package com.zplayer.offline.ui.screens.settings

import androidx.compose.runtime.Composable
import com.zplayer.offline.media.LocalOptions

@Composable
internal fun SubtitlesSettingsScreen() {
    val options = LocalOptions.current
    SettingsDetailColumn {
        ToggleSetting("Show subtitles when available", options.subtitles) { options.subtitles = it }
        ChoiceSetting("Subtitle size", options.subtitleSize, listOf("Small", "Medium", "Large")) { options.subtitleSize = it }
        SettingsInfo("Embedded subtitles", "Choose an embedded subtitle track or turn subtitles off from the player controls.")
        SettingsInfo("External subtitle files", "Open Audio and subtitles during playback to load an SRT, VTT, SSA or ASS file.")
    }
}

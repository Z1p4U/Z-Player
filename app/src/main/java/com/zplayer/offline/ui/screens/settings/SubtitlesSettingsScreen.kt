package com.zplayer.offline.ui.screens.settings

import androidx.compose.runtime.Composable
import com.zplayer.offline.media.LocalOptions

@Composable
internal fun SubtitlesSettingsScreen() {
    val options = LocalOptions.current
    SettingsDetailColumn {
        SettingsHeading("Tracks")
        ToggleSetting("Show subtitles when available", options.subtitles) { options.subtitles = it }
        ChoiceSetting("Preferred language", options.subtitleLanguage, listOf("Default", "English", "Burmese", "Japanese", "Korean", "Chinese")) { options.subtitleLanguage = it }
        SettingsHeading("Text")
        ChoiceSetting("Size", options.subtitleSize, listOf("Small", "Medium", "Large", "Extra large")) { options.subtitleSize = it }
        ChoiceSetting("Color", options.subtitleColor, listOf("White", "Yellow", "Cyan", "Green")) { options.subtitleColor = it }
        ChoiceSetting("Background", options.subtitleBackground, listOf("None", "Translucent", "Black")) { options.subtitleBackground = it }
        ChoiceSetting("Position", options.subtitlePosition, listOf("Low", "Normal", "Raised")) { options.subtitlePosition = it }
        ToggleSetting("Keep embedded styles", options.embeddedStyles, "Styled subtitles may override your text preferences.") { options.embeddedStyles = it }
        SettingsInfo("Local subtitles", "Tap Subtitle in the player to open an SRT, VTT, SSA or ASS file.")
    }
}

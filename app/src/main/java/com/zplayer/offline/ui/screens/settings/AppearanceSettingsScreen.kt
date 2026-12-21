package com.zplayer.offline.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.zplayer.offline.media.LocalOptions

@Composable
internal fun AppearanceControls(darkTheme: Boolean, onDarkThemeChange: (Boolean) -> Unit) {
    val options = LocalOptions.current
    androidx.compose.foundation.layout.Column {
        SettingsHeading("Theme")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = !darkTheme, onClick = { onDarkThemeChange(false) }, label = { Text("Light") }, leadingIcon = { Icon(Icons.Default.LightMode, null) })
            FilterChip(selected = darkTheme, onClick = { onDarkThemeChange(true) }, label = { Text("Dark") }, leadingIcon = { Icon(Icons.Default.DarkMode, null) })
        }
        ToggleSetting("Follow system theme", options.followSystem) { options.followSystem = it }
        ChoiceSetting("Accent color", options.accent, listOf("Blue", "Indigo", "Teal", "Coral", "Violet")) { options.accent = it }
        ChoiceSetting("Text size", options.fontSize, listOf("Small", "Default", "Large")) { options.fontSize = it }
    }
}

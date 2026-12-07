package com.zplayer.offline.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.zplayer.offline.media.LocalOptions

@Composable
internal fun AppearanceSettingsScreen(darkTheme: Boolean, onDarkThemeChange: (Boolean) -> Unit) {
    val options = LocalOptions.current
    SettingsDetailColumn {
        Text("Theme", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = !darkTheme, onClick = { onDarkThemeChange(false) }, label = { Text("Light") }, leadingIcon = { Icon(Icons.Default.LightMode, null) })
            FilterChip(selected = darkTheme, onClick = { onDarkThemeChange(true) }, label = { Text("Dark") }, leadingIcon = { Icon(Icons.Default.DarkMode, null) })
        }
        ToggleSetting("Follow system theme", options.followSystem) { options.followSystem = it }
        ChoiceSetting("Accent color", options.accent, listOf("Blue", "Indigo", "Teal", "Coral", "Violet")) { options.accent = it }
        ChoiceSetting("Thumbnail size", options.thumbnail, listOf("Small", "Medium", "Large")) { options.thumbnail = it }
        ChoiceSetting("Default library view", if (options.grid) "Grid" else "List", listOf("List", "Grid")) { options.grid = it == "Grid" }
        ChoiceSetting("Text size", options.fontSize, listOf("Small", "Default", "Large")) { options.fontSize = it }
    }
}

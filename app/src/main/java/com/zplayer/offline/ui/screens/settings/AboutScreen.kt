package com.zplayer.offline.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp

@Composable
internal fun AboutScreen() {
    SettingsDetailColumn {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.size(48.dp).background(Color(0xFF1685FF), RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                Icon(painterResource(com.zplayer.offline.R.drawable.ic_player_mark), null, Modifier.size(38.dp), tint = Color.White)
            }
            Column {
                Text("Z Player", style = MaterialTheme.typography.titleLarge)
                Text("Version 0.3.1", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        SettingsInfo("Built for Android", "Offline video playback with Kotlin, Jetpack Compose, and Media3.")
    }
}

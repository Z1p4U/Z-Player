package com.zplayer.offline.ui.screens.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.zplayer.offline.media.DecoderMode

private enum class SettingsPage(val title: String, val icon: ImageVector) {
    HOME("Settings", Icons.Default.Settings),
    GENERAL("General", Icons.Default.Info),
    APPEARANCE("Appearance", Icons.Default.LightMode),
    VIDEO_PLAYER("Video Player", Icons.Default.VideoLibrary),
    AUDIO("Audio", Icons.Default.MusicNote),
    SUBTITLES("Subtitles", Icons.Default.Subtitles),
    PLAYBACK("Playback", Icons.Default.PlayArrow),
    FILE_MANAGEMENT("File Management", Icons.Default.FolderOpen),
    PRIVACY("Privacy", Icons.Default.Lock),
    NOTIFICATIONS("Notifications", Icons.Default.Notifications),
    ABOUT("About Z Player", Icons.Default.Info),
}

@Composable
internal fun SettingsScreen(
    modifier: Modifier = Modifier,
    darkTheme: Boolean,
    onDarkThemeChange: (Boolean) -> Unit,
    decoderMode: DecoderMode,
    rememberPosition: Boolean,
    onRememberPositionChange: (Boolean) -> Unit,
    onDecoderModeChange: (DecoderMode) -> Unit,
) {
    var pageName by rememberSaveable { mutableStateOf(SettingsPage.HOME.name) }
    val page = SettingsPage.entries.firstOrNull { it.name == pageName } ?: SettingsPage.HOME
    BackHandler(page != SettingsPage.HOME) { pageName = SettingsPage.HOME.name }

    Column(modifier = modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            if (page != SettingsPage.HOME) {
                IconButton(onClick = { pageName = SettingsPage.HOME.name }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back to settings")
                }
            }
            Text(page.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }
        when (page) {
            SettingsPage.HOME -> LazyColumn(contentPadding = PaddingValues(bottom = 16.dp)) {
                items(SettingsPage.entries.drop(1), key = { it.name }) { category ->
                    SettingsCategoryRow(category.icon, category.title) { pageName = category.name }
                }
            }
            SettingsPage.GENERAL -> GeneralSettingsScreen()
            SettingsPage.APPEARANCE -> AppearanceSettingsScreen(darkTheme, onDarkThemeChange)
            SettingsPage.VIDEO_PLAYER -> VideoPlayerSettingsScreen(decoderMode, onDecoderModeChange)
            SettingsPage.PLAYBACK -> PlaybackSettingsScreen(rememberPosition, onRememberPositionChange)
            SettingsPage.AUDIO -> AudioSettingsScreen()
            SettingsPage.SUBTITLES -> SubtitlesSettingsScreen()
            SettingsPage.FILE_MANAGEMENT -> FileManagementSettingsScreen()
            SettingsPage.PRIVACY -> PrivacySettingsScreen()
            SettingsPage.NOTIFICATIONS -> NotificationsSettingsScreen()
            SettingsPage.ABOUT -> AboutScreen()
        }
    }
}

@Composable
private fun SettingsCategoryRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 58.dp).padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
        Text(title, Modifier.weight(1f).padding(start = 18.dp), style = MaterialTheme.typography.bodyLarge)
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
    }
}

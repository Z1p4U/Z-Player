package com.zplayer.offline.ui.screens.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.zplayer.offline.media.DecoderMode

private enum class SettingsPage(val title: String, val icon: ImageVector) {
    HOME("Settings", Icons.Outlined.Settings),
    LIST("List", Icons.AutoMirrored.Outlined.ViewList),
    PLAYER("Player", Icons.Outlined.SmartDisplay),
    DECODER("Decoder", Icons.Outlined.Memory),
    AUDIO("Audio", Icons.Outlined.Audiotrack),
    SUBTITLES("Subtitle", Icons.Outlined.Subtitles),
    GENERAL("General", Icons.Outlined.Settings),
    PLAYBACK("Playback", Icons.Outlined.History),
    PRIVACY("Privacy", Icons.Outlined.Lock),
    ABOUT("About Z Player", Icons.Outlined.Info),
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
    val home = page == SettingsPage.HOME
    fun back() { pageName = SettingsPage.HOME.name }
    BackHandler(!home, ::back)
    val menuState = androidx.compose.foundation.lazy.rememberLazyListState()
    Column(modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(start = if (home) 20.dp else 6.dp),
            verticalAlignment = Alignment.CenterVertically) {
            if (!home) IconButton(onClick = ::back) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back to settings")
            }
            Text(page.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        }
        if (home) {
            LazyColumn(state = menuState, contentPadding = PaddingValues(bottom = 16.dp)) {
                items(SettingsPage.entries.drop(1), key = { it.name }) { category ->
                    if (category == SettingsPage.PRIVACY) HorizontalDivider(Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                        color = MaterialTheme.colorScheme.outline.copy(.55f))
                    Row(Modifier.fillMaxWidth().clickable { pageName = category.name }
                        .heightIn(min = 54.dp).padding(horizontal = 22.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(category.icon, null, Modifier.size(23.dp), tint = MaterialTheme.colorScheme.primary)
                        Text(category.title, Modifier.padding(start = 18.dp), style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        } else key(page) {
            Box(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
                when (page) {
                    SettingsPage.LIST -> FileManagementSettingsScreen()
                    SettingsPage.PLAYER -> VideoPlayerSettingsScreen()
                    SettingsPage.DECODER -> DecoderSettingsScreen(decoderMode, onDecoderModeChange)
                    SettingsPage.AUDIO -> AudioSettingsScreen()
                    SettingsPage.SUBTITLES -> SubtitlesSettingsScreen()
                    SettingsPage.GENERAL -> GeneralSettingsScreen(darkTheme, onDarkThemeChange)
                    SettingsPage.PLAYBACK -> PlaybackSettingsScreen(rememberPosition, onRememberPositionChange)
                    SettingsPage.PRIVACY -> PrivacySettingsScreen()
                    SettingsPage.ABOUT -> AboutScreen()
                    SettingsPage.HOME -> Unit
                }
            }
        }
    }
}

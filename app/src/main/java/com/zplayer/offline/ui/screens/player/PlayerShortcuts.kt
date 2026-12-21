package com.zplayer.offline.ui.screens.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zplayer.offline.media.LibraryOptions
import com.zplayer.offline.media.LocalOptions

private val defaults = listOf(PlayerTool.NIGHT, PlayerTool.MUTE, PlayerTool.BRIGHTNESS,
    PlayerTool.SPEED, PlayerTool.TIMER, PlayerTool.LOOP, PlayerTool.REPEAT, PlayerTool.FIT)
private val available = defaults + listOf(PlayerTool.BOOKMARKS, PlayerTool.AUDIO, PlayerTool.SUBTITLES,
    PlayerTool.DECODER, PlayerTool.CAST)

private fun LibraryOptions.shortcuts(): List<PlayerTool> {
    if (playerShortcuts == "default") return defaults
    return playerShortcuts.split(',').mapNotNull { name -> available.find { it.name == name } }.distinct()
}

private val PlayerTool.shortName get() = when (this) {
    PlayerTool.CUSTOMIZE -> "Customize"
    PlayerTool.DECODER -> "Decoder"
    PlayerTool.AUDIO -> "Audio"
    PlayerTool.REPEAT -> "Repeat"
    PlayerTool.CAST -> "Cast"
    else -> label
}

@Composable
internal fun PlayerShortcuts(speed: Float, night: Boolean, muted: Boolean, repeat: Boolean,
    timer: Boolean, loop: Boolean, activate: (PlayerTool) -> Unit) {
    val options = LocalOptions.current
    val labels = options.shortcutLabels
    val tools = remember(options.playerShortcuts) { listOf(PlayerTool.CUSTOMIZE) + options.shortcuts() }
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)) {
        tools.forEach { item ->
            key(item) {
                val active = when (item) {
                    PlayerTool.NIGHT -> night
                    PlayerTool.MUTE -> muted
                    PlayerTool.REPEAT -> repeat
                    PlayerTool.TIMER -> timer
                    PlayerTool.LOOP -> loop
                    PlayerTool.SPEED -> speed != 1f
                    else -> false
                }
                PlayerHintButton(item.label, { activate(item) }) {
                    Column(Modifier.width(if (labels) 78.dp else 52.dp).padding(vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.size(40.dp).background(if (active) Color(0xFF95CFFF)
                            else Color.Black.copy(.58f), CircleShape), contentAlignment = Alignment.Center) {
                            val foreground = if (active) Color(0xFF092E50) else Color.White
                            if (item == PlayerTool.SPEED) Text(speed.speedLabel(), color = foreground,
                                style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            else Icon(item.icon, if (labels) null else item.label, Modifier.size(22.dp), tint = foreground)
                        }
                        if (labels) Text(if (item == PlayerTool.SPEED) "Speed" else item.shortName, Modifier.padding(top = 4.dp),
                            color = Color.White, style = MaterialTheme.typography.labelSmall.copy(
                                shadow = Shadow(Color.Black, blurRadius = 6f)), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
internal fun CustomizeControls() {
    val options = LocalOptions.current
    val tools = remember(options.playerShortcuts) { options.shortcuts() }
    fun save(items: List<PlayerTool>) { options.playerShortcuts = items.joinToString(",") { it.name } }
    fun move(from: Int, to: Int) {
        if (to in tools.indices) save(tools.toMutableList().apply { add(to, removeAt(from)) })
    }

    PlayerMenuRow("Shortcut labels", options.shortcutLabels, Icons.AutoMirrored.Filled.Label) {
        options.shortcutLabels = !options.shortcutLabels
    }
    PlayerMenuRow("Video title", options.showPlayerTitle, Icons.Default.Title) {
        options.showPlayerTitle = !options.showPlayerTitle
    }
    PlayerMenuRow("Control shading", icon = Icons.Default.Tonality, detail = options.shading) {
        val choices = listOf("Off", "Light", "Balanced", "Strong")
        options.shading = choices[(choices.indexOf(options.shading) + 1) % choices.size]
    }
    PlayerMenuRow("Restore default shortcuts", icon = Icons.Default.Restore) { options.playerShortcuts = "default" }
    ShortcutHeading("On toolbar")
    tools.forEachIndexed { index, item ->
        key(item) {
            Row(Modifier.fillMaxWidth().padding(start = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(item.icon, null, Modifier.size(19.dp), tint = Color.White)
                Column(Modifier.weight(1f).padding(start = 8.dp)) {
                    PlayerMenuText(item.shortName, MaterialTheme.typography.bodyMedium)
                }
                PlayerControlButton(Icons.Default.KeyboardArrowUp, "Move ${item.label} up",
                    { move(index, index - 1) }, enabled = index > 0, iconSize = 22.dp)
                PlayerControlButton(Icons.Default.KeyboardArrowDown, "Move ${item.label} down",
                    { move(index, index + 1) }, enabled = index < tools.lastIndex, iconSize = 22.dp)
                PlayerControlButton(Icons.Default.RemoveCircleOutline, "Remove ${item.label}",
                    { save(tools - item) }, iconSize = 20.dp)
            }
        }
    }
    if (tools.isEmpty()) PlayerMenuText("Only Customize is pinned.", MaterialTheme.typography.bodySmall)
    val others = available - tools.toSet()
    if (others.isNotEmpty()) ShortcutHeading("Add shortcuts")
    others.forEach { item ->
        Row(Modifier.fillMaxWidth().clickable(role = Role.Button, onClickLabel = "Add ${item.label}") { save(tools + item) }
            .heightIn(min = 48.dp).padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(item.icon, null, Modifier.size(20.dp), tint = Color.White)
            Column(Modifier.weight(1f).padding(start = 10.dp)) { PlayerMenuText(item.label, MaterialTheme.typography.bodyMedium) }
            Icon(Icons.Default.Add, "Add ${item.label}", tint = Color(0xFF95CFFF))
        }
    }
}

@Composable
private fun ShortcutHeading(text: String) {
    HorizontalDivider(color = Color.White.copy(.18f))
    Text(text, modifier = Modifier.padding(start = 8.dp, top = 10.dp, bottom = 4.dp),
        style = MaterialTheme.typography.labelLarge.copy(shadow = Shadow(Color.Black, blurRadius = 5f)),
        color = Color(0xFFB8DDFF))
}

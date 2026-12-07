package com.zplayer.offline.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import com.zplayer.offline.media.*

@Composable
internal fun PlaylistNameDialog(initial: String, existing: List<String>, title: String, close: () -> Unit, save: (String) -> Unit) {
    var name by rememberSaveable { mutableStateOf(initial) }
    val value = name.trim()
    val valid = value.isNotEmpty() && existing.none { it.equals(value, true) }
    PopupPanel(onDismiss = close, title = title, actions = {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(close) { Text("Cancel") }
            TextButton(onClick = { save(value) }, enabled = valid) { Text("Save") }
        }
    }) {
        OutlinedTextField(name, { name = it.take(100) }, singleLine = true, label = { Text("Playlist name") },
            isError = value.isNotEmpty() && !valid, modifier = Modifier.fillMaxWidth())
    }
}

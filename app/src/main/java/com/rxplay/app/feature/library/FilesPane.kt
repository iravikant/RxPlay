package com.rxplay.app.feature.library

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rxplay.app.core.util.formatDuration
import com.rxplay.app.feature.player.PlayerViewModel

/** Files opened through the system document picker. No storage permission is needed for these. */
@Composable
fun FilesPane(padding: PaddingValues, vm: FilesViewModel = hiltViewModel(), playerVm: PlayerViewModel = hiltViewModel()) {
    val files by vm.files.collectAsStateWithLifecycle()
    val player by playerVm.state.collectAsStateWithLifecycle()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let(vm::open) }

    LazyColumn(contentPadding = PaddingValues(bottom = padding.calculateBottomPadding() + 8.dp)) {
        item {
            Row(Modifier.fillMaxWidth().clickable { picker.launch(arrayOf("audio/*")) }.padding(horizontal = 20.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.FolderOpen, null, tint = MaterialTheme.colorScheme.secondary)
                Text("Open an audio file…", Modifier.padding(start = 14.dp), style = MaterialTheme.typography.titleSmall)
            }
        }
        player.error?.let { item { Text(it, Modifier.padding(horizontal = 20.dp), color = MaterialTheme.colorScheme.tertiary, style = MaterialTheme.typography.bodySmall) } }
        if (files.isEmpty()) item { Text("Files you open stay here, even if they live outside your music library.", Modifier.padding(horizontal = 20.dp), color = MaterialTheme.colorScheme.onSurfaceVariant) }
        items(files, key = { it.uri }) { d ->
            Row(Modifier.fillMaxWidth().clickable { vm.play(d) }.padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(d.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(d.artist + if (d.durationMs > 0) " · ${formatDuration(d.durationMs)}" else "", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
                IconButton(onClick = { vm.remove(d) }) { Icon(Icons.Rounded.Close, "Remove from list") }
            }
        }
    }
}

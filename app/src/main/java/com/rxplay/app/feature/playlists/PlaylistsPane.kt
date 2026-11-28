package com.rxplay.app.feature.playlists

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.ui.text.font.FontWeight
import com.rxplay.app.core.designsystem.EmptyState
import com.rxplay.app.core.designsystem.IconTile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rxplay.app.core.designsystem.Artwork
import com.rxplay.app.core.designsystem.PlayShuffleRow
import com.rxplay.app.data.local.PlaylistWithCount

@Composable
fun NameDialog(title: String, initial: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss, title = { Text(title) },
        text = { OutlinedTextField(text, { text = it.take(60) }, singleLine = true, label = { Text("Name") }) },
        confirmButton = { TextButton(enabled = text.isNotBlank(), onClick = { onConfirm(text.trim()) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun PlaylistsPane(padding: PaddingValues, vm: PlaylistViewModel = hiltViewModel()) {
    val playlists by vm.playlists.collectAsStateWithLifecycle()
    var openId by rememberSaveable { mutableStateOf<Long?>(null) }
    var creating by remember { mutableStateOf(false) }
    val open = playlists.firstOrNull { it.id == openId }
    BackHandler(open != null) { openId = null }

    if (open != null) { PlaylistDetail(open, vm, padding) { openId = null }; return }

    LazyColumn(contentPadding = PaddingValues(bottom = padding.calculateBottomPadding() + 8.dp)) {
        item {
            Row(
                Modifier.fillMaxWidth().clickable { creating = true }.padding(horizontal = 20.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconTile(Icons.Rounded.Add, tint = MaterialTheme.colorScheme.onSurface)
                Text("New playlist", Modifier.padding(start = 14.dp), style = MaterialTheme.typography.titleSmall)
            }
        }
        if (playlists.isEmpty()) item {
            EmptyState(Icons.AutoMirrored.Rounded.PlaylistPlay, "No playlists yet", "Use ⋮ on any song to add it to a playlist.", Modifier.fillMaxWidth().padding(top = 24.dp))
        }
        items(playlists, key = { it.id }) { pl ->
            Row(Modifier.fillMaxWidth().clickable { openId = pl.id }.padding(horizontal = 20.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                IconTile(Icons.AutoMirrored.Rounded.PlaylistPlay)
                Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                    Text(pl.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${pl.count} song" + if (pl.count == 1) "" else "s", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    if (creating) NameDialog("New playlist", "", { creating = false }) { vm.create(it); creating = false }
}

@Composable
private fun PlaylistDetail(pl: PlaylistWithCount, vm: PlaylistViewModel, padding: PaddingValues, onBack: () -> Unit) {
    val rows by remember(pl.id) { vm.detail(pl.id) }.collectAsStateWithLifecycle(emptyList())
    var renaming by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    val playable = rows.mapNotNull { it.track }

    Column(Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
            Text(pl.name, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            IconButton(onClick = { renaming = true }) { Icon(Icons.Rounded.Edit, "Rename playlist") }
            IconButton(onClick = { deleting = true }) { Icon(Icons.Rounded.Delete, "Delete playlist") }
        }
        PlayShuffleRow(enabled = playable.isNotEmpty(), onPlay = { vm.play(playable, false) }, onShuffle = { vm.play(playable, true) })
        if (rows.isEmpty()) Text("This playlist is empty.", Modifier.padding(20.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        LazyColumn(contentPadding = PaddingValues(bottom = padding.calculateBottomPadding() + 8.dp)) {
            itemsIndexed(rows, key = { _, r -> r.entryId }) { i, r ->
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (r.track != null) {
                        Artwork(r.track.artworkUri, Modifier.size(44.dp), corner = 10.dp)
                        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                            Text(r.track.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(r.track.artist, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    } else {
                        Text("Unavailable file", Modifier.weight(1f).padding(start = 8.dp), color = MaterialTheme.colorScheme.tertiary)
                    }
                    IconButton(onClick = { vm.move(pl.id, i, i - 1) }, enabled = i > 0) { Icon(Icons.Rounded.KeyboardArrowUp, "Move up") }
                    IconButton(onClick = { vm.move(pl.id, i, i + 1) }, enabled = i < rows.lastIndex) { Icon(Icons.Rounded.KeyboardArrowDown, "Move down") }
                    IconButton(onClick = { vm.removeEntry(r.entryId) }) { Icon(Icons.Rounded.Close, "Remove from playlist") }
                }
            }
        }
    }
    if (renaming) NameDialog("Rename playlist", pl.name, { renaming = false }) { vm.rename(pl.id, it); renaming = false }
    if (deleting) AlertDialog(
        onDismissRequest = { deleting = false }, title = { Text("Delete “${pl.name}”?") },
        text = { Text("The songs stay on your device; only the playlist is removed.") },
        confirmButton = { TextButton(onClick = { vm.delete(pl.id); deleting = false }) { Text("Delete") } },
        dismissButton = { TextButton(onClick = { deleting = false }) { Text("Cancel") } },
    )
}

package com.rxplay.app.feature.library

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rxplay.app.domain.Track
import com.rxplay.app.feature.playlists.NameDialog
import com.rxplay.app.feature.playlists.PlaylistViewModel

@Composable
fun TrackActionsDialog(track: Track, libVm: LibraryViewModel, plVm: PlaylistViewModel, onDismiss: () -> Unit) {
    val playlists by plVm.playlists.collectAsStateWithLifecycle()
    var creating by remember { mutableStateOf(false) }
    if (creating) {
        NameDialog("New playlist", "", onDismiss = { creating = false }) { plVm.create(it, thenAdd = track.id); onDismiss() }
        return
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(track.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        text = {
            Column {
                TextButton(onClick = { libVm.addToQueue(track); onDismiss() }) { Text("Add to queue") }
                HorizontalDivider()
                Text("Add to playlist", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Column(Modifier.heightIn(max = 220.dp).verticalScroll(rememberScrollState())) {
                    playlists.forEach { pl -> TextButton(onClick = { plVm.addTrack(pl.id, track.id); onDismiss() }) { Text(pl.name) } }
                }
                TextButton(onClick = { creating = true }) { Text("New playlist…") }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

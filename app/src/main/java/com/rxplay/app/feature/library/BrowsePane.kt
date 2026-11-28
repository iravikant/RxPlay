package com.rxplay.app.feature.library

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.MusicNote
import com.rxplay.app.core.designsystem.EmptyState
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rxplay.app.core.designsystem.Artwork
import com.rxplay.app.core.designsystem.PlayShuffleRow
import com.rxplay.app.domain.BrowseKind
import com.rxplay.app.domain.Track
import com.rxplay.app.domain.TrackGroup

/** Albums / Artists / Genres / Folders: a grouped list that drills into a group's songs. */
@Composable
fun BrowsePane(kind: BrowseKind, vm: LibraryViewModel, padding: PaddingValues, onMore: (Track) -> Unit) {
    val groups by vm.groups.collectAsStateWithLifecycle()
    val list = groups[kind].orEmpty()
    var openKey by rememberSaveable(kind) { mutableStateOf<String?>(null) }
    val open = list.firstOrNull { it.key == openKey }
    BackHandler(open != null) { openKey = null }
    val bottom = padding.calculateBottomPadding() + 8.dp

    if (open == null) {
        if (list.isEmpty()) EmptyState(Icons.Rounded.MusicNote, "Nothing here yet", "Groups appear as soon as your library is scanned.")
        LazyColumn(contentPadding = PaddingValues(bottom = bottom)) {
            items(list, key = { it.key }, contentType = { "group" }) { g ->
                Row(Modifier.fillMaxWidth().clickable { openKey = g.key }.padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Artwork(g.artwork, Modifier.size(56.dp), corner = 14.dp)
                    Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                        Text(g.title, style = MaterialTheme.typography.bodyLarge, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(g.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    } else {
        GroupDetail(open, vm, bottom, onBack = { openKey = null }, onMore = onMore)
    }
}

@Composable
private fun GroupDetail(g: TrackGroup, vm: LibraryViewModel, bottom: Dp, onBack: () -> Unit, onMore: (Track) -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
            Column(Modifier.weight(1f)) {
                Text(g.title, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(g.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        PlayShuffleRow(true, onPlay = { vm.play(g.tracks, 0) }, onShuffle = { vm.play(g.tracks.shuffled(), 0) })
        LazyColumn(contentPadding = PaddingValues(bottom = bottom)) {
            itemsIndexed(g.tracks, key = { _, t -> t.id }) { i, t -> TrackRow(t, onClick = { vm.play(g.tracks, i) }, onMore = { onMore(t) }) }
        }
    }
}

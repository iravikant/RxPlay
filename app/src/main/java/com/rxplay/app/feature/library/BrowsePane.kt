package com.rxplay.app.feature.library

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import com.rxplay.app.core.designsystem.rememberRxReduceMotion
import com.rxplay.app.core.designsystem.rxDrillTransition
import com.rxplay.app.core.designsystem.rxPressable
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.ViewList
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rxplay.app.core.designsystem.Artwork
import com.rxplay.app.core.designsystem.EmptyState
import com.rxplay.app.core.designsystem.PlayShuffleRow
import com.rxplay.app.core.designsystem.ScreenGutter
import com.rxplay.app.domain.BrowseKind
import com.rxplay.app.domain.Track
import com.rxplay.app.domain.TrackGroup

/** Albums / Artists / Genres / Folders: grid or list of groups (albums default to a grid) that drill into a group's songs. */
@Composable
fun BrowsePane(kind: BrowseKind, vm: LibraryViewModel, padding: PaddingValues, onMore: (Track) -> Unit) {
    val groups by vm.groups.collectAsStateWithLifecycle()
    val list = groups[kind].orEmpty()
    var openKey by rememberSaveable(kind) { mutableStateOf<String?>(null) }
    var grid by rememberSaveable(kind) { mutableStateOf(kind == BrowseKind.Albums) }
    val open = list.firstOrNull { it.key == openKey }
    BackHandler(open != null) { openKey = null }
    val bottom = padding.calculateBottomPadding() + 8.dp

    val reduceMotion = rememberRxReduceMotion()

    AnimatedContent(targetState = openKey, label = "browse-drill", transitionSpec = { rxDrillTransition(forward = targetState != null, reduce = reduceMotion) }) { key ->
    val group = list.firstOrNull { it.key == key }
    if (group != null) { GroupDetail(group, vm, bottom, onBack = { openKey = null }, onMore = onMore) }
    else if (list.isEmpty()) { EmptyState(Icons.Rounded.MusicNote, "Nothing here yet", "Groups appear as soon as your library is scanned.") }
    else Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(start = ScreenGutter, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("${list.size} ${kind.label.lowercase()}", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            IconButton(onClick = { grid = !grid }) {
                Icon(if (grid) Icons.Rounded.ViewList else Icons.Rounded.GridView, if (grid) "Switch to list" else "Switch to grid")
            }
        }
        if (grid) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2), modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(start = ScreenGutter, end = ScreenGutter, top = 4.dp, bottom = bottom),
                horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                items(list, key = { it.key }, contentType = { "group-card" }) { g -> GroupCard(g, Modifier.animateItem()) { openKey = g.key } }
            }
        } else {
            LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = bottom)) {
                items(list, key = { it.key }, contentType = { "group" }) { g ->
                    Row(Modifier.animateItem().fillMaxWidth().clickable { openKey = g.key }.padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Artwork(g.artwork, Modifier.size(56.dp), corner = 14.dp)
                        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                            Text(g.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(g.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun GroupCard(g: TrackGroup, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(modifier.fillMaxWidth().rxPressable(RoundedCornerShape(22.dp), onClick)) {
        Artwork(
            g.artwork,
            Modifier.fillMaxWidth().aspectRatio(1f).border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f), RoundedCornerShape(22.dp)),
            corner = 22.dp,
        )
        Spacer(Modifier.height(10.dp))
        Text(g.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 4.dp))
        Text(g.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp))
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
            itemsIndexed(g.tracks, key = { _, t -> t.id }) { i, t -> TrackRow(t, onClick = { vm.play(g.tracks, i) }, modifier = Modifier.animateItem(), onMore = { onMore(t) }) }
        }
    }
}

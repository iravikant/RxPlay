package com.rxplay.app.feature.library

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rxplay.app.core.permissions.AudioPermissionGate
import com.rxplay.app.domain.BrowseKind
import com.rxplay.app.domain.SortOrder
import com.rxplay.app.domain.Track
import com.rxplay.app.feature.playlists.PlaylistViewModel
import com.rxplay.app.feature.playlists.PlaylistsPane

private enum class Section(val label: String) { Songs("Songs"), Albums("Albums"), Artists("Artists"), Genres("Genres"), Folders("Folders"), Playlists("Playlists"), Files("Files") }

@Composable
fun LibraryScreen(padding: PaddingValues, vm: LibraryViewModel = hiltViewModel(), plVm: PlaylistViewModel = hiltViewModel()) {
    AudioPermissionGate {
        LaunchedEffect(Unit) { vm.ensureLoaded() }
        val sort by vm.sortOrder.collectAsStateWithLifecycle()
        val refreshing by vm.isRefreshing.collectAsStateWithLifecycle()
        var section by rememberSaveable { mutableStateOf(Section.Songs) }
        var sortMenu by remember { mutableStateOf(false) }
        var actionTrack by remember { mutableStateOf<Track?>(null) }

        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Library", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
                IconButton(onClick = vm::refresh, enabled = !refreshing) { Icon(Icons.Rounded.Refresh, "Refresh library") }
                if (section == Section.Songs) Box {
                    IconButton(onClick = { sortMenu = true }) { Icon(Icons.Rounded.Sort, "Sort") }
                    DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                        SortOrder.entries.forEach {
                            DropdownMenuItem(text = { Text(it.label + if (it == sort) "  ✓" else "") }, onClick = { vm.sortOrder.value = it; sortMenu = false })
                        }
                    }
                }
            }
            LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 6.dp)) {
                items(Section.entries) { s -> FilterChip(selected = section == s, onClick = { section = s }, label = { Text(s.label) }) }
            }
            when (section) {
                Section.Songs -> SongsPane(vm, padding) { actionTrack = it }
                Section.Albums -> BrowsePane(BrowseKind.Albums, vm, padding) { actionTrack = it }
                Section.Artists -> BrowsePane(BrowseKind.Artists, vm, padding) { actionTrack = it }
                Section.Genres -> BrowsePane(BrowseKind.Genres, vm, padding) { actionTrack = it }
                Section.Folders -> BrowsePane(BrowseKind.Folders, vm, padding) { actionTrack = it }
                Section.Playlists -> PlaylistsPane(padding, plVm)
                Section.Files -> FilesPane(padding)
            }
        }
        actionTrack?.let { TrackActionsDialog(it, vm, plVm) { actionTrack = null } }
    }
}

@Composable
private fun SongsPane(vm: LibraryViewModel, padding: PaddingValues, onMore: (Track) -> Unit) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    val query by vm.query.collectAsStateWithLifecycle()
    val filter by vm.filter.collectAsStateWithLifecycle()

    OutlinedTextField(
        value = query, onValueChange = { vm.query.value = it }, singleLine = true,
        placeholder = { Text("Search songs, artists, albums") },
        leadingIcon = { Icon(Icons.Rounded.Search, null) },
        shape = RoundedCornerShape(28.dp),
        colors = OutlinedTextFieldDefaults.colors(unfocusedContainerColor = MaterialTheme.colorScheme.surface, focusedContainerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
    )
    LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 4.dp)) {
        items(LibraryFilter.entries) { f -> FilterChip(selected = filter == f, onClick = { vm.filter.value = f }, label = { Text(f.label) }) }
    }
    when (val s = state) {
        LibraryUiState.Loading -> Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator(color = MaterialTheme.colorScheme.secondary) }
        LibraryUiState.Empty -> Box(Modifier.fillMaxSize(), Alignment.Center) { Text("No music found on this device yet.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        is LibraryUiState.Ready -> if (s.tracks.isEmpty()) Box(Modifier.fillMaxSize().padding(32.dp), Alignment.TopCenter) {
            Text(if (filter == LibraryFilter.All) "No matches" else "Nothing here yet — play or favorite some songs.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else LazyColumn(contentPadding = PaddingValues(bottom = padding.calculateBottomPadding() + 8.dp)) {
            itemsIndexed(s.tracks, key = { _, t -> t.id }, contentType = { _, _ -> "track" }) { index, track ->
                TrackRow(track, onClick = { vm.play(s.tracks, index) }, onMore = { onMore(track) })
            }
        }
    }
}

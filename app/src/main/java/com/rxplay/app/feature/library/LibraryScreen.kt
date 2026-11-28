package com.rxplay.app.feature.library

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rxplay.app.core.designsystem.EmptyState
import com.rxplay.app.core.designsystem.RxChip
import com.rxplay.app.core.designsystem.RxTonalIconButton
import com.rxplay.app.core.designsystem.ScreenGutter
import com.rxplay.app.core.designsystem.ScreenHeader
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
        val ui by vm.uiState.collectAsStateWithLifecycle()
        val sort by vm.sortOrder.collectAsStateWithLifecycle()
        val refreshing by vm.isRefreshing.collectAsStateWithLifecycle()
        var section by rememberSaveable { mutableStateOf(Section.Songs) }
        var sortMenu by remember { mutableStateOf(false) }
        var actionTrack by remember { mutableStateOf<Track?>(null) }

        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            ScreenHeader(
                "Library",
                subtitle = when {
                    refreshing -> "Scanning your music…"
                    ui is LibraryUiState.Ready -> "${(ui as LibraryUiState.Ready).totalCount} songs on this device"
                    else -> "Browse everything on your device"
                },
            ) {
                RxTonalIconButton(onClick = vm::refresh, enabled = !refreshing) { Icon(Icons.Rounded.Refresh, "Refresh library") }
                if (section == Section.Songs) Box {
                    RxTonalIconButton(onClick = { sortMenu = true }) { Icon(Icons.AutoMirrored.Rounded.Sort, "Sort") }
                    DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                        SortOrder.entries.forEach {
                            DropdownMenuItem(
                                text = { Text(it.label) }, onClick = { vm.sortOrder.value = it; sortMenu = false },
                                trailingIcon = { if (it == sort) Text("✓", color = MaterialTheme.colorScheme.secondary) },
                            )
                        }
                    }
                }
            }

            LazyRow(
                contentPadding = PaddingValues(horizontal = ScreenGutter),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(top = 6.dp, bottom = 12.dp),
            ) {
                items(Section.entries) { s -> RxChip(s.label, selected = section == s, onClick = { section = s }) }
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
private fun ColumnScope.SongsPane(vm: LibraryViewModel, padding: PaddingValues, onMore: (Track) -> Unit) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    val query by vm.query.collectAsStateWithLifecycle()
    val filter by vm.filter.collectAsStateWithLifecycle()

    TextField(
        value = query, onValueChange = { vm.query.value = it }, singleLine = true,
        placeholder = { Text("Search songs, artists, albums") },
        leadingIcon = { Icon(Icons.Rounded.Search, null) },
        trailingIcon = { if (query.isNotEmpty()) IconButton(onClick = { vm.query.value = "" }) { Icon(Icons.Rounded.Close, "Clear search") } },
        shape = RoundedCornerShape(20.dp),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh, unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent, disabledIndicatorColor = Color.Transparent,
            focusedLeadingIconColor = MaterialTheme.colorScheme.onSurface, unfocusedLeadingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
        modifier = Modifier.fillMaxWidth().padding(horizontal = ScreenGutter),
    )

    LazyRow(
        contentPadding = PaddingValues(horizontal = ScreenGutter), horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(top = 12.dp, bottom = 6.dp),
    ) {
        items(LibraryFilter.entries) { f -> RxChip(f.label, selected = filter == f, onClick = { vm.filter.value = f }, compact = true) }
    }

    when (val s = state) {
        LibraryUiState.Loading -> Box(Modifier.fillMaxWidth().weight(1f), Alignment.Center) { CircularProgressIndicator(color = MaterialTheme.colorScheme.secondary) }
        LibraryUiState.Empty -> EmptyState(Icons.Rounded.MusicNote, "No music yet", "We couldn't find any songs on this device.", Modifier.fillMaxWidth().weight(1f))
        is LibraryUiState.Ready -> if (s.tracks.isEmpty()) {
            if (filter == LibraryFilter.All) EmptyState(Icons.Rounded.Search, "No matches", "Try a different search term.", Modifier.fillMaxWidth().weight(1f))
            else EmptyState(Icons.Rounded.MusicNote, "Nothing here yet", "Play or favorite some songs and they'll show up here.", Modifier.fillMaxWidth().weight(1f))
        } else LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(top = 4.dp, bottom = padding.calculateBottomPadding() + 8.dp),
        ) {
            itemsIndexed(s.tracks, key = { _, t -> t.id }, contentType = { _, _ -> "track" }) { index, track ->
                TrackRow(track, onClick = { vm.play(s.tracks, index) }, onMore = { onMore(track) })
            }
        }
    }
}

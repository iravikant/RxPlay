package com.rxplay.app.feature.library

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import com.rxplay.app.core.designsystem.RxSkeletonList
import com.rxplay.app.core.designsystem.rememberRxReduceMotion
import com.rxplay.app.core.designsystem.rxFadeThrough
import com.rxplay.app.core.designsystem.rxSwapTransition
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddToQueue
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueuePlayNext
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rxplay.app.core.designsystem.EmptyState
import com.rxplay.app.core.designsystem.IconTile
import com.rxplay.app.core.designsystem.RxChip
import com.rxplay.app.core.designsystem.RxTonalIconButton
import com.rxplay.app.core.designsystem.ScreenGutter
import com.rxplay.app.core.designsystem.ScreenHeader
import com.rxplay.app.core.permissions.AudioPermissionGate
import com.rxplay.app.data.local.PlaylistWithCount
import com.rxplay.app.domain.BrowseKind
import com.rxplay.app.domain.SortOrder
import com.rxplay.app.domain.Track
import com.rxplay.app.feature.playlists.NameDialog
import com.rxplay.app.feature.playlists.PlaylistViewModel
import com.rxplay.app.feature.playlists.PlaylistsPane

enum class LibrarySection(val label: String) { Songs("Songs"), Albums("Albums"), Artists("Artists"), Genres("Genres"), Folders("Folders"), Playlists("Playlists"), Files("Files") }

/** Lets other screens (Home quick access) open the Library on a specific section/filter. */
/** [focusSearch] opens the keyboard in the search field (Home's search icon). */
data class LibraryRequest(val section: LibrarySection, val filter: LibraryFilter? = null, val focusSearch: Boolean = false)

@Composable
fun LibraryScreen(
    padding: PaddingValues,
    request: LibraryRequest? = null, onRequestHandled: () -> Unit = {},
    vm: LibraryViewModel = hiltViewModel(), plVm: PlaylistViewModel = hiltViewModel(),
) {
    AudioPermissionGate {
        LaunchedEffect(Unit) { vm.ensureLoaded() }
        val ui by vm.uiState.collectAsStateWithLifecycle()
        val sort by vm.sortOrder.collectAsStateWithLifecycle()
        val refreshing by vm.isRefreshing.collectAsStateWithLifecycle()
        var section by rememberSaveable { mutableStateOf(LibrarySection.Songs) }
        var sortMenu by remember { mutableStateOf(false) }
        var actionTrack by remember { mutableStateOf<Track?>(null) }

        var focusSearch by remember { mutableStateOf(false) }
        LaunchedEffect(request) {
            request?.let { section = it.section; vm.filter.value = it.filter ?: LibraryFilter.All; focusSearch = it.focusSearch; onRequestHandled() }
        }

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
                if (section == LibrarySection.Songs) Box {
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
                contentPadding = PaddingValues(horizontal = ScreenGutter), horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(top = 6.dp, bottom = 12.dp),
            ) {
                items(LibrarySection.entries) { s -> RxChip(s.label, selected = section == s, onClick = { section = s }) }
            }

            val reduceMotion = rememberRxReduceMotion()
            AnimatedContent(
                targetState = section, modifier = Modifier.weight(1f).fillMaxWidth(), label = "library-section",
                transitionSpec = { rxFadeThrough(reduceMotion) },
            ) { sec ->
            Column(Modifier.fillMaxSize()) {
            when (sec) {
                LibrarySection.Songs -> SongsPane(vm, plVm, padding, focusSearch, onSearchFocused = { focusSearch = false }) { actionTrack = it }
                LibrarySection.Albums -> BrowsePane(BrowseKind.Albums, vm, padding) { actionTrack = it }
                LibrarySection.Artists -> BrowsePane(BrowseKind.Artists, vm, padding) { actionTrack = it }
                LibrarySection.Genres -> BrowsePane(BrowseKind.Genres, vm, padding) { actionTrack = it }
                LibrarySection.Folders -> BrowsePane(BrowseKind.Folders, vm, padding) { actionTrack = it }
                LibrarySection.Playlists -> PlaylistsPane(padding, plVm)
                LibrarySection.Files -> FilesPane(padding)
            }
            }
            }
        }
        actionTrack?.let { TrackActionsDialog(it, vm, plVm) { actionTrack = null } }
    }
}

@Composable
private fun ColumnScope.SongsPane(
    vm: LibraryViewModel, plVm: PlaylistViewModel, padding: PaddingValues,
    focusSearch: Boolean, onSearchFocused: () -> Unit, onMore: (Track) -> Unit,
) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    val query by vm.query.collectAsStateWithLifecycle()
    val filter by vm.filter.collectAsStateWithLifecycle()
    val playlists by plVm.playlists.collectAsStateWithLifecycle()
    val favorites by vm.favoriteIds.collectAsStateWithLifecycle()
    val reduceMotion = rememberRxReduceMotion()

    // Multi-select: long-press a song to start; tap toggles while selecting.
    var selection by remember { mutableStateOf(emptySet<Long>()) }
    var pickPlaylist by remember { mutableStateOf(false) }
    val visible = (state as? LibraryUiState.Ready)?.tracks.orEmpty()
    val selectedTracks = remember(selection, visible) { visible.filter { it.id in selection } } // keeps list order
    BackHandler(selection.isNotEmpty()) { selection = emptySet() }
    // Drop selections that disappeared (search changed, file deleted).
    LaunchedEffect(visible) { val ids = visible.mapTo(HashSet()) { it.id }; if (!ids.containsAll(selection)) selection = selection.filterTo(HashSet()) { it in ids } }

    if (pickPlaylist) BulkPlaylistDialog(
        playlists, count = selectedTracks.size,
        onPick = { pl -> selectedTracks.forEach { plVm.addTrack(pl.id, it.id) }; pickPlaylist = false; selection = emptySet() },
        onCreate = { name -> plVm.createWith(name, selectedTracks.map { it.id }); pickPlaylist = false; selection = emptySet() },
        onDismiss = { pickPlaylist = false },
    )

    AnimatedContent(selection.isEmpty(), transitionSpec = { rxSwapTransition(reduceMotion) }, label = "search-or-selection") { notSelecting ->
    if (notSelecting) Column {
        // Asked to open search (e.g. from Home): focus the field and raise the keyboard once it is on screen.
        val focusRequester = remember { FocusRequester() }
        val keyboard = LocalSoftwareKeyboardController.current
        LaunchedEffect(focusSearch) {
            if (focusSearch) {
                runCatching { focusRequester.requestFocus(); keyboard?.show() }
                onSearchFocused()
            }
        }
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
            modifier = Modifier.fillMaxWidth().padding(horizontal = ScreenGutter).focusRequester(focusRequester),
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = ScreenGutter), horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(top = 12.dp, bottom = 6.dp),
        ) {
            items(LibraryFilter.entries) { f -> RxChip(f.label, selected = filter == f, onClick = { vm.filter.value = f }, compact = true) }
        }
    } else {
        SelectionBar(
            count = selection.size, allSelected = selection.size == visible.size,
            onClear = { selection = emptySet() },
            onSelectAll = { selection = visible.mapTo(HashSet()) { it.id } },
            actions = listOf(
                BulkAction(Icons.Rounded.PlayArrow, "Play") { vm.play(selectedTracks, 0); selection = emptySet() },
                BulkAction(Icons.Rounded.QueuePlayNext, "Play next") { vm.playNext(selectedTracks); selection = emptySet() },
                BulkAction(Icons.Rounded.AddToQueue, "Queue") { vm.addAllToQueue(selectedTracks); selection = emptySet() },
                BulkAction(Icons.Rounded.Favorite, "Favorite") { vm.setFavorites(selection, favorite = !selection.all { it in favorites }); selection = emptySet() },
                BulkAction(Icons.AutoMirrored.Rounded.PlaylistAdd, "Playlist") { pickPlaylist = true },
            ),
        )
    }
    }

    when (val s = state) {
        LibraryUiState.Loading -> RxSkeletonList(Modifier.weight(1f))
        LibraryUiState.Empty -> EmptyState(Icons.Rounded.MusicNote, "No music yet", "We couldn't find any songs on this device.", Modifier.fillMaxWidth().weight(1f))
        is LibraryUiState.Ready -> if (s.tracks.isEmpty()) {
            if (filter == LibraryFilter.All) EmptyState(Icons.Rounded.Search, "No matches", "Try a different search term.", Modifier.fillMaxWidth().weight(1f))
            else EmptyState(Icons.Rounded.MusicNote, "Nothing here yet", "Play or favorite some songs and they'll show up here.", Modifier.fillMaxWidth().weight(1f))
        } else LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(top = 4.dp, bottom = padding.calculateBottomPadding() + 8.dp),
        ) {
            itemsIndexed(s.tracks, key = { _, t -> t.id }, contentType = { _, _ -> "track" }) { index, track ->
                val selecting = selection.isNotEmpty()
                TrackRow(
                    track,
                    modifier = Modifier.animateItem(),
                    onClick = { if (selecting) selection = selection.toggle(track.id) else vm.play(s.tracks, index) },
                    onMore = if (selecting) null else ({ onMore(track) }),
                    selectionMode = selecting, selected = track.id in selection,
                    onLongClick = { selection = selection.toggle(track.id) },
                )
            }
        }
    }
}

private fun Set<Long>.toggle(id: Long): Set<Long> = if (id in this) this - id else this + id

private data class BulkAction(val icon: ImageVector, val label: String, val onClick: () -> Unit)

@Composable
private fun SelectionBar(count: Int, allSelected: Boolean, onClear: () -> Unit, onSelectAll: () -> Unit, actions: List<BulkAction>) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = RoundedCornerShape(24.dp), modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
        Column(Modifier.padding(bottom = 10.dp)) {
            Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClear) { Icon(Icons.Rounded.Close, "Cancel selection") }
                Text("$count selected", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = onSelectAll, enabled = !allSelected) { Icon(Icons.Rounded.SelectAll, null, Modifier.size(18.dp)); Text("  All") }
            }
            LazyRow(contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(actions) { a ->
                    AssistChip(onClick = a.onClick, label = { Text(a.label) }, leadingIcon = { Icon(a.icon, null, Modifier.size(18.dp)) })
                }
            }
        }
    }
}

@Composable
private fun BulkPlaylistDialog(playlists: List<PlaylistWithCount>, count: Int, onPick: (PlaylistWithCount) -> Unit, onCreate: (String) -> Unit, onDismiss: () -> Unit) {
    var creating by remember { mutableStateOf(false) }
    if (creating) { NameDialog("New playlist", "", onDismiss = { creating = false }) { onCreate(it) }; return }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add $count song" + (if (count == 1) "" else "s") + " to…") },
        text = {
            LazyColumn(Modifier.heightIn(max = 320.dp)) {
                item { TextButton(onClick = { creating = true }) { Icon(Icons.Rounded.Add, null, Modifier.size(18.dp)); Text("  New playlist…") } }
                items(playlists, key = { it.id }) { pl ->
                    Row(Modifier.fillMaxWidth().clickable { onPick(pl) }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconTile(Icons.AutoMirrored.Rounded.PlaylistPlay, size = 40.dp)
                        Text("${pl.name}  ·  ${pl.count}", Modifier.padding(start = 12.dp), style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
        confirmButton = {}, dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

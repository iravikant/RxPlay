package com.rxplay.app.feature.library

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import com.rxplay.app.core.util.UiMessenger
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import androidx.lifecycle.viewModelScope
import com.rxplay.app.data.LibraryRepository
import com.rxplay.app.data.UserDataRepository
import com.rxplay.app.domain.BrowseKind
import com.rxplay.app.domain.SortOrder
import com.rxplay.app.domain.TrackGroup
import com.rxplay.app.domain.groupFor
import com.rxplay.app.domain.Track
import com.rxplay.app.domain.filterByQuery
import com.rxplay.app.domain.sortedWith
import com.rxplay.app.playback.PlayerController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class LibraryFilter(val label: String) { All("All songs"), Favorites("Favorites"), Recent("Recently played"), MostPlayed("Most played") }

sealed interface LibraryUiState {
    data object Loading : LibraryUiState
    data object Empty : LibraryUiState
    data class Ready(val tracks: List<Track>, val totalCount: Int) : LibraryUiState
}

@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val repository: LibraryRepository,
    private val userData: UserDataRepository,
    private val player: PlayerController,
    private val messenger: UiMessenger,
    private val savedState: SavedStateHandle,
) : ViewModel() {

    // Search text, sort and filter survive process death (SavedStateHandle) as well as rotation.
    val query = MutableStateFlow(savedState.get<String>("query").orEmpty())
    val sortOrder = MutableStateFlow(savedState.get<String>("sort")?.let { runCatching { SortOrder.valueOf(it) }.getOrNull() } ?: SortOrder.Title)
    val filter = MutableStateFlow(savedState.get<String>("filter")?.let { runCatching { LibraryFilter.valueOf(it) }.getOrNull() } ?: LibraryFilter.All)
    val isRefreshing = MutableStateFlow(false)

    init {
        viewModelScope.launch { query.collect { savedState["query"] = it } }
        viewModelScope.launch { sortOrder.collect { savedState["sort"] = it.name } }
        viewModelScope.launch { filter.collect { savedState["filter"] = it.name } }
    }

    private val prefs = combine(userData.favoriteIds, userData.history) { f, h -> f to h }

    val uiState: StateFlow<LibraryUiState> =
        combine(repository.tracks, query, sortOrder, filter, prefs) { all, q, sort, flt, (favs, hist) ->
            when {
                all == null -> LibraryUiState.Loading
                all.isEmpty() -> LibraryUiState.Empty
                else -> {
                    val byId = all.associateBy { it.id }
                    val base = when (flt) {
                        LibraryFilter.All -> all
                        LibraryFilter.Favorites -> all.filter { it.id in favs }
                        LibraryFilter.Recent -> hist.sortedByDescending { it.lastPlayedAt }.mapNotNull { byId[it.trackId] }
                        LibraryFilter.MostPlayed -> hist.sortedByDescending { it.playCount }.mapNotNull { byId[it.trackId] }
                    }
                    val searched = base.filterByQuery(q)
                    val ordered = if (flt == LibraryFilter.All || flt == LibraryFilter.Favorites) searched.sortedWith(sort) else searched
                    LibraryUiState.Ready(ordered, all.size)
                }
            }
        }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LibraryUiState.Loading)

    val recentlyAdded: StateFlow<List<Track>> = repository.tracks.combine(sortOrder) { all, _ ->
        all.orEmpty().sortedWith(SortOrder.DateAdded).take(20)
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val allTracks: StateFlow<List<Track>> = repository.tracks.map { it.orEmpty().sortedWith(SortOrder.Title) }
        .flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val groups: StateFlow<Map<BrowseKind, List<TrackGroup>>> = repository.tracks.map { all ->
        val tracks = all.orEmpty()
        BrowseKind.entries.associateWith { tracks.groupFor(it) }
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    val favoriteIds: StateFlow<Set<Long>> = userData.favoriteIds.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    /** Newest favorites first (by date added to the device). */
    val favorites: StateFlow<List<Track>> = combine(repository.tracks, userData.favoriteIds) { all, favs ->
        all.orEmpty().filter { it.id in favs }.sortedWith(SortOrder.DateAdded).take(30)
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Most recently played first; files that no longer exist are dropped. */
    val recentlyPlayed: StateFlow<List<Track>> = combine(repository.tracks, userData.history) { all, hist ->
        val byId = all.orEmpty().associateBy { it.id }
        hist.sortedByDescending { it.lastPlayedAt }.mapNotNull { byId[it.trackId] }.take(20)
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun addToQueue(track: Track) { player.addToQueue(track); messenger.show("Added to queue") }
    fun addAllToQueue(tracks: List<Track>) { player.addAllToQueue(tracks); messenger.show(if (tracks.size == 1) "Added to queue" else "Added ${tracks.size} songs to queue") }
    fun playNext(tracks: List<Track>) { player.playNext(tracks); messenger.show(if (tracks.size == 1) "Playing next" else "${tracks.size} songs will play next") }

    /** Flips the favorite flag and tells the user what happened, with Undo. */
    fun toggleFavorite(id: Long) {
        viewModelScope.launch {
            val nowFavorite = userData.toggleFavorite(id)
            messenger.show(if (nowFavorite) "Added to favorites" else "Removed from favorites", "Undo") { viewModelScope.launch { userData.toggleFavorite(id) } }
        }
    }

    /** "Shuffle all" from an app shortcut: waits for the library, then plays everything shuffled. */
    fun shuffleAll() {
        viewModelScope.launch {
            ensureLoaded()
            val all = repository.tracks.filterNotNull().first()
            if (all.isEmpty()) messenger.show("No music found yet. Check audio access in Settings.")
            else { player.playTracks(all.shuffled(), 0); messenger.show("Shuffling ${all.size} songs") }
        }
    }

    /** Sets favorite state for many tracks at once, only touching the ones that need to change. */
    fun setFavorites(ids: Collection<Long>, favorite: Boolean) {
        val current = favoriteIds.value
        viewModelScope.launch {
            val changed = ids.filter { (it in current) != favorite }
            changed.forEach { userData.toggleFavorite(it) }
            if (changed.isNotEmpty()) messenger.show(if (favorite) "Added ${changed.size} to favorites" else "Removed ${changed.size} from favorites")
        }
    }

    fun ensureLoaded() { if (repository.tracks.value == null) refresh() }

    fun refresh() {
        if (isRefreshing.value) return
        viewModelScope.launch { isRefreshing.value = true; repository.refresh(); isRefreshing.value = false; player.restoreQueueIfNeeded() }
    }

    fun play(tracks: List<Track>, index: Int) = player.playTracks(tracks, index)
}

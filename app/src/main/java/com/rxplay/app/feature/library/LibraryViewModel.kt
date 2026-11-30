package com.rxplay.app.feature.library

import androidx.lifecycle.ViewModel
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
) : ViewModel() {

    val query = MutableStateFlow("")
    val sortOrder = MutableStateFlow(SortOrder.Title)
    val filter = MutableStateFlow(LibraryFilter.All)
    val isRefreshing = MutableStateFlow(false)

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

    fun addToQueue(track: Track) = player.addToQueue(track)
    fun addAllToQueue(tracks: List<Track>) = player.addAllToQueue(tracks)
    fun playNext(tracks: List<Track>) = player.playNext(tracks)
    fun toggleFavorite(id: Long) { viewModelScope.launch { userData.toggleFavorite(id) } }

    /** Sets favorite state for many tracks at once, only touching the ones that need to change. */
    fun setFavorites(ids: Collection<Long>, favorite: Boolean) {
        val current = favoriteIds.value
        viewModelScope.launch { ids.filter { (it in current) != favorite }.forEach { userData.toggleFavorite(it) } }
    }

    fun ensureLoaded() { if (repository.tracks.value == null) refresh() }

    fun refresh() {
        if (isRefreshing.value) return
        viewModelScope.launch { isRefreshing.value = true; repository.refresh(); isRefreshing.value = false; player.restoreQueueIfNeeded() }
    }

    fun play(tracks: List<Track>, index: Int) = player.playTracks(tracks, index)
}

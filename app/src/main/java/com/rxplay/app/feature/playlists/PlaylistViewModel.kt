package com.rxplay.app.feature.playlists

import androidx.lifecycle.ViewModel
import com.rxplay.app.core.util.UiMessenger
import androidx.lifecycle.viewModelScope
import com.rxplay.app.data.LibraryRepository
import com.rxplay.app.data.PlaylistRepository
import com.rxplay.app.data.local.PlaylistWithCount
import com.rxplay.app.domain.Track
import com.rxplay.app.playback.PlayerController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** [track] is null when the file was deleted or is inaccessible. */
data class PlaylistRow(val entryId: Long, val track: Track?)

@HiltViewModel
class PlaylistViewModel @Inject constructor(
    private val repo: PlaylistRepository,
    private val library: LibraryRepository,
    private val player: PlayerController,
    private val messenger: UiMessenger,
) : ViewModel() {
    val playlists: StateFlow<List<PlaylistWithCount>> =
        repo.playlists.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun detail(id: Long): Flow<List<PlaylistRow>> = combine(repo.entries(id), library.tracks) { entries, tracks ->
        val byId = tracks.orEmpty().associateBy { it.id }
        entries.map { PlaylistRow(it.id, byId[it.trackId]) }
    }

    fun create(name: String, thenAdd: Long? = null) {
        viewModelScope.launch {
            val id = repo.create(name); thenAdd?.let { repo.add(id, listOf(it)) }
            messenger.show(if (thenAdd != null) "Added to “$name”" else "Created “$name”")
        }
    }
    fun createWith(name: String, trackIds: List<Long>) {
        viewModelScope.launch {
            val id = repo.create(name); if (trackIds.isNotEmpty()) repo.add(id, trackIds)
            messenger.show("Created “$name” with ${trackIds.size} song" + if (trackIds.size == 1) "" else "s")
        }
    }
    fun rename(id: Long, name: String) { viewModelScope.launch { repo.rename(id, name) } }
    fun delete(id: Long) { viewModelScope.launch { repo.delete(id); messenger.show("Playlist deleted") } }
    fun addTrack(playlistId: Long, trackId: Long) {
        val name = playlists.value.firstOrNull { it.id == playlistId }?.name
        viewModelScope.launch { repo.add(playlistId, listOf(trackId)); messenger.show(if (name != null) "Added to “$name”" else "Added to playlist") }
    }
    fun removeEntry(entryId: Long) { viewModelScope.launch { repo.remove(entryId) } }
    fun move(id: Long, from: Int, to: Int) { viewModelScope.launch { repo.move(id, from, to) } }
    fun play(tracks: List<Track>, shuffle: Boolean) { if (tracks.isNotEmpty()) player.playTracks(if (shuffle) tracks.shuffled() else tracks, 0) }
}
